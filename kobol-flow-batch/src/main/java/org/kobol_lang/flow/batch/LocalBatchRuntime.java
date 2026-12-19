package org.kobol_lang.flow.batch;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Java 8 local chunk runner with checkpoint and restart.
 *
 * <p>Items are read, processed, and collected into chunks. A chunk becomes
 * durable when the writer returns normally. Only then does the runtime capture
 * the reader checkpoint and save the execution state. A crash between the
 * writer and the state save replays the last chunk, so the writer must be
 * idempotent or share a transaction with its own deduplication marker.
 *
 * <p>The runner has no XML job language, no CDI container, and no external
 * runtime dependency. Use {@link FileBatchExecutionStore} to survive JVM
 * restarts.
 */
public final class LocalBatchRuntime implements BatchRuntime {
    public static final String ADAPTER_ID = "local-batch";
    private static final int LOCK_COUNT = 64;

    private final BatchExecutionStore store;
    private final Object[] locks = new Object[LOCK_COUNT];

    /** Creates a runtime with process-local state. */
    public LocalBatchRuntime() {
        this(new InMemoryBatchExecutionStore());
    }

    public LocalBatchRuntime(BatchExecutionStore store) {
        if (store == null) {
            throw new IllegalArgumentException("Batch execution store is required");
        }
        this.store = store;
        for (int index = 0; index < locks.length; index++) {
            locks[index] = new Object();
        }
    }

    @Override
    public String id() {
        return ADAPTER_ID;
    }

    public BatchExecutionStore getStore() {
        return store;
    }

    /** Requests a stop at the next chunk boundary for a running execution. */
    public void requestStop(String executionId) {
        store.requestStop(executionId);
    }

    /** Returns the saved state, or {@code null} when the execution is unknown. */
    public BatchExecutionState state(String executionId) {
        return store.load(executionId);
    }

    /** Resumes a saved execution from its last committed checkpoint. */
    public <T> BatchResult resume(
        BatchJob<T> job,
        String executionId,
        Map<String, String> input
    ) {
        return run(
            job,
            input,
            BatchOptions.builder().executionId(executionId).resume(true).build()
        );
    }

    @Override
    public <T> BatchResult run(BatchJob<T> job, Map<String, String> input) {
        return run(job, input, BatchOptions.defaults());
    }

    @Override
    public <T> BatchResult run(
        BatchJob<T> job,
        Map<String, String> input,
        BatchOptions options
    ) {
        if (job == null) {
            throw new IllegalArgumentException("Batch job is required");
        }
        if (options == null) {
            throw new IllegalArgumentException("Batch options are required");
        }
        String executionId = options.getExecutionId() == null
            ? UUID.randomUUID().toString()
            : options.getExecutionId();

        Object lock = locks[(executionId.hashCode() & Integer.MAX_VALUE) % LOCK_COUNT];
        synchronized (lock) {
            return execute(job, input, options, executionId);
        }
    }

    private <T> BatchResult execute(
        BatchJob<T> job,
        Map<String, String> input,
        BatchOptions options,
        String executionId
    ) {
        BatchExecutionState previous = prepare(job, options, executionId);
        store.clearStop(executionId);

        BatchContext context = new BatchContext(job.getName(), executionId, input);
        Progress progress = new Progress();
        if (previous != null) {
            progress.counters.copyFrom(previous);
            progress.committed.copyFrom(previous);
            progress.checkpoint = previous.getCheckpoint();
        }

        CheckpointedReader<T> checkpointed = checkpointed(job.getReader());
        validateResume(previous, checkpointed, progress.checkpoint);
        RuntimeException failure = null;
        try {
            open(checkpointed, context, progress.checkpoint, executionId);
            save(
                executionId,
                job.getName(),
                BatchStatus.STARTED,
                progress.committed,
                progress.checkpoint
            );
            return loop(job, context, options, executionId, checkpointed, progress);
        } catch (RuntimeException error) {
            failure = error;
            try {
                save(
                    executionId,
                    job.getName(),
                    BatchStatus.FAILED,
                    progress.committed,
                    progress.checkpoint
                );
            } catch (RuntimeException saveError) {
                error.addSuppressed(saveError);
            }
            throw error;
        } finally {
            try {
                close(job.getReader(), executionId);
            } catch (BatchException closeError) {
                if (failure != null) {
                    failure.addSuppressed(closeError);
                } else {
                    try {
                        save(
                            executionId,
                            job.getName(),
                            BatchStatus.FAILED,
                            progress.committed,
                            progress.checkpoint
                        );
                    } catch (RuntimeException saveError) {
                        closeError.addSuppressed(saveError);
                    }
                    throw closeError;
                }
            }
        }
    }

    private <T> BatchResult loop(
        BatchJob<T> job,
        BatchContext context,
        BatchOptions options,
        String executionId,
        CheckpointedReader<T> checkpointed,
        Progress progress
    ) {
        List<T> chunk = new ArrayList<T>(job.getChunkSize());
        boolean stopped = false;

        while (true) {
            if (chunk.isEmpty() && store.isStopRequested(executionId)) {
                stopped = true;
                break;
            }

            T item;
            try {
                item = readWithRetry(
                    job.getReader(),
                    context,
                    options,
                    progress.counters
                );
            } catch (Exception error) {
                if (progress.counters.skipped < options.getSkipLimit()) {
                    progress.counters.skipped++;
                    continue;
                }
                throw new BatchException(
                    "Batch job failed while reading: " + job.getName(),
                    error,
                    executionId
                );
            }
            if (item == null) {
                break;
            }
            progress.counters.read++;

            T processed;
            try {
                processed = processWithRetry(
                    job.getProcessor(),
                    item,
                    context,
                    options,
                    progress.counters
                );
            } catch (Exception error) {
                if (progress.counters.skipped < options.getSkipLimit()) {
                    progress.counters.skipped++;
                    continue;
                }
                throw new BatchException(
                    "Batch job failed while processing: " + job.getName(),
                    error,
                    executionId
                );
            }
            if (processed == null) {
                progress.counters.filtered++;
                continue;
            }
            progress.counters.processed++;
            chunk.add(processed);

            if (chunk.size() >= job.getChunkSize()) {
                commitChunk(
                    job,
                    chunk,
                    context,
                    options,
                    checkpointed,
                    executionId,
                    progress
                );
                chunk.clear();
            }
        }

        if (!stopped && !chunk.isEmpty()) {
            commitChunk(
                job,
                chunk,
                context,
                options,
                checkpointed,
                executionId,
                progress
            );
        }

        if (stopped) {
            save(
                executionId,
                job.getName(),
                BatchStatus.STOPPED,
                progress.committed,
                progress.checkpoint
            );
            return result(job, executionId, BatchStatus.STOPPED, progress.committed);
        }

        progress.checkpoint = finalCheckpoint(
            checkpointed,
            progress.checkpoint,
            executionId
        );
        progress.committed.copyFrom(progress.counters);
        save(
            executionId,
            job.getName(),
            BatchStatus.COMPLETED,
            progress.committed,
            progress.checkpoint
        );
        return result(job, executionId, BatchStatus.COMPLETED, progress.committed);
    }

    private <T> void commitChunk(
        BatchJob<T> job,
        List<T> chunk,
        BatchContext context,
        BatchOptions options,
        CheckpointedReader<T> checkpointed,
        String executionId,
        Progress progress
    ) {
        writeWithRetry(
            job.getWriter(),
            chunk,
            context,
            options,
            progress.counters,
            executionId
        );
        progress.counters.written += chunk.size();
        progress.counters.chunkCount++;

        progress.checkpoint = finalCheckpoint(
            checkpointed,
            progress.checkpoint,
            executionId
        );
        progress.committed.copyFrom(progress.counters);
        save(
            executionId,
            job.getName(),
            BatchStatus.STARTED,
            progress.committed,
            progress.checkpoint
        );
    }

    private BatchExecutionState prepare(
        BatchJob<?> job,
        BatchOptions options,
        String executionId
    ) {
        BatchExecutionState previous = store.load(executionId);
        if (previous != null && !options.isResume()) {
            store.delete(executionId);
            previous = null;
        }
        if (options.isResume() && previous == null) {
            throw new IllegalStateException(
                "No saved batch execution for id '" + executionId + "'"
            );
        }
        if (previous != null) {
            if (!previous.getJobName().equals(job.getName())) {
                throw new IllegalArgumentException(
                    "Execution '" + executionId + "' belongs to job '"
                        + previous.getJobName() + "', not '" + job.getName() + "'"
                );
            }
            if (previous.getStatus() == BatchStatus.COMPLETED) {
                throw new IllegalStateException(
                    "Execution '" + executionId + "' already completed"
                );
            }
        }
        return previous;
    }

    private static void validateResume(
        BatchExecutionState previous,
        CheckpointedReader<?> checkpointed,
        String checkpoint
    ) {
        if (previous == null || previous.getWrittenCount() == 0L) {
            return;
        }
        if (checkpointed == null) {
            throw new IllegalArgumentException(
                "Reader must implement CheckpointedReader to resume committed work"
            );
        }
        if (checkpoint == null) {
            throw new IllegalArgumentException(
                "Cannot resume: the last committed chunk has no reader checkpoint"
            );
        }
    }

    private static <T> void open(
        CheckpointedReader<T> checkpointed,
        BatchContext context,
        String checkpoint,
        String executionId
    ) {
        if (checkpointed == null) {
            return;
        }
        try {
            checkpointed.open(context, checkpoint);
        } catch (Exception error) {
            throw new BatchException(
                "Cannot open checkpointed reader for execution " + executionId,
                error,
                executionId
            );
        }
    }

    private static <T> T readWithRetry(
        ChunkReader<T> reader,
        BatchContext context,
        BatchOptions options,
        Counters counters
    ) throws Exception {
        int attempt = 0;
        while (true) {
            try {
                return reader.read(context);
            } catch (Exception error) {
                if (attempt >= options.getRetryLimit()) {
                    throw error;
                }
                attempt++;
                counters.retried++;
            }
        }
    }

    private static <T> T processWithRetry(
        ChunkProcessor<T> processor,
        T item,
        BatchContext context,
        BatchOptions options,
        Counters counters
    ) throws Exception {
        int attempt = 0;
        while (true) {
            try {
                return processor.process(item, context);
            } catch (Exception error) {
                if (attempt >= options.getRetryLimit()) {
                    throw error;
                }
                attempt++;
                counters.retried++;
            }
        }
    }

    private static <T> void writeWithRetry(
        ChunkWriter<T> writer,
        List<T> chunk,
        BatchContext context,
        BatchOptions options,
        Counters counters,
        String executionId
    ) {
        int attempt = 0;
        while (true) {
            try {
                writer.write(chunk, context);
                return;
            } catch (Exception error) {
                if (attempt >= options.getRetryLimit()) {
                    throw new BatchException(
                        "Batch job failed while writing: " + context.getJobName(),
                        error,
                        executionId
                    );
                }
                attempt++;
                counters.retried++;
            }
        }
    }

    private static String finalCheckpoint(
        CheckpointedReader<?> checkpointed,
        String current,
        String executionId
    ) {
        if (checkpointed == null) {
            return current;
        }
        try {
            return checkpointed.checkpoint();
        } catch (Exception error) {
            throw new BatchException(
                "Cannot capture reader checkpoint for execution " + executionId,
                error,
                executionId
            );
        }
    }

    private static void close(ChunkReader<?> reader, String executionId) {
        try {
            reader.close();
        } catch (Exception error) {
            throw new BatchException(
                "Cannot close reader for execution " + executionId,
                error,
                executionId
            );
        }
    }

    private void save(
        String executionId,
        String jobName,
        BatchStatus status,
        Counters counters,
        String checkpoint
    ) {
        store.save(
            BatchExecutionState.builder(executionId, jobName)
                .status(status)
                .readCount(counters.read)
                .processedCount(counters.processed)
                .writtenCount(counters.written)
                .skippedCount(counters.skipped)
                .filteredCount(counters.filtered)
                .retriedCount(counters.retried)
                .chunkCount(counters.chunkCount)
                .checkpoint(checkpoint)
                .build()
        );
    }

    private static BatchResult result(
        BatchJob<?> job,
        String executionId,
        BatchStatus status,
        Counters counters
    ) {
        return new BatchResult(
            job.getName(),
            executionId,
            status,
            counters.read,
            counters.processed,
            counters.written,
            counters.skipped,
            counters.filtered,
            counters.retried,
            counters.chunkCount
        );
    }

    @SuppressWarnings("unchecked")
    private static <T> CheckpointedReader<T> checkpointed(ChunkReader<T> reader) {
        return reader instanceof CheckpointedReader
            ? (CheckpointedReader<T>) reader
            : null;
    }

    private static final class Progress {
        private final Counters counters = new Counters();
        private final Counters committed = new Counters();
        private String checkpoint;
    }

    private static final class Counters {
        private long read;
        private long processed;
        private long written;
        private long skipped;
        private long filtered;
        private long retried;
        private long chunkCount;

        private void copyFrom(BatchExecutionState state) {
            this.read = state.getReadCount();
            this.processed = state.getProcessedCount();
            this.written = state.getWrittenCount();
            this.skipped = state.getSkippedCount();
            this.filtered = state.getFilteredCount();
            this.retried = state.getRetriedCount();
            this.chunkCount = state.getChunkCount();
        }

        private void copyFrom(Counters other) {
            this.read = other.read;
            this.processed = other.processed;
            this.written = other.written;
            this.skipped = other.skipped;
            this.filtered = other.filtered;
            this.retried = other.retried;
            this.chunkCount = other.chunkCount;
        }
    }
}
