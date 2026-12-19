package org.kobol_lang.flow.batch;

import java.util.Map;

/** Immutable chunk-job definition. */
public final class BatchJob<T> {
    private final String name;
    private final int chunkSize;
    private final ChunkReader<T> reader;
    private final ChunkProcessor<T> processor;
    private final ChunkWriter<T> writer;

    public BatchJob(
        String name,
        int chunkSize,
        ChunkReader<T> reader,
        ChunkProcessor<T> processor,
        ChunkWriter<T> writer
    ) {
        this.name = BatchContext.require(name, "Job name is required");
        if (chunkSize < 1) {
            throw new IllegalArgumentException("Chunk size must be at least 1");
        }
        if (reader == null) {
            throw new IllegalArgumentException("Chunk reader is required");
        }
        if (processor == null) {
            throw new IllegalArgumentException("Chunk processor is required");
        }
        if (writer == null) {
            throw new IllegalArgumentException("Chunk writer is required");
        }
        this.chunkSize = chunkSize;
        this.reader = reader;
        this.processor = processor;
        this.writer = writer;
    }

    public String getName() {
        return name;
    }

    public int getChunkSize() {
        return chunkSize;
    }

    public ChunkReader<T> getReader() {
        return reader;
    }

    public ChunkProcessor<T> getProcessor() {
        return processor;
    }

    public ChunkWriter<T> getWriter() {
        return writer;
    }

    /** Convenience overload for jobs without input. */
    public BatchResult run(BatchRuntime runtime) {
        return runtime.run(this, null);
    }

    /** Convenience overload for jobs with input. */
    public BatchResult run(BatchRuntime runtime, Map<String, String> input) {
        return runtime.run(this, input);
    }

    /** Convenience overload with explicit run options. */
    public BatchResult run(
        BatchRuntime runtime,
        Map<String, String> input,
        BatchOptions options
    ) {
        return runtime.run(this, input, options);
    }

    /** Resumes a saved execution from its last committed checkpoint. */
    public BatchResult resume(
        BatchRuntime runtime,
        String executionId,
        Map<String, String> input
    ) {
        return runtime.run(
            this,
            input,
            BatchOptions.builder().executionId(executionId).resume(true).build()
        );
    }
}
