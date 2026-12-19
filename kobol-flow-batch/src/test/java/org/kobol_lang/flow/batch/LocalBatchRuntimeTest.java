package org.kobol_lang.flow.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.kobol_lang.flow.KobolFlow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalBatchRuntimeTest {

    @TempDir
    Path tempDirectory;

    @Test
    void facadeDiscoversLocalBatchRuntime() {
        assertEquals("local-batch", KobolFlow.batchRuntime("local-batch").id());
    }

    @Test
    void runsChunksInOrderAndSkipsNulls() {
        List<Integer> input = Arrays.asList(1, 2, 3, 4, 5);
        AtomicInteger index = new AtomicInteger();
        List<List<Integer>> chunks = new ArrayList<List<Integer>>();

        BatchJob<Integer> job = new BatchJob<Integer>(
            "numbers",
            2,
            context -> {
                int next = index.getAndIncrement();
                return next < input.size() ? input.get(next) : null;
            },
            (item, context) -> item == 3 ? null : item * 2,
            (items, context) -> chunks.add(new ArrayList<Integer>(items))
        );

        BatchResult result = new LocalBatchRuntime().run(
            job,
            Collections.<String, String>emptyMap()
        );

        assertEquals(BatchStatus.COMPLETED, result.getStatus());
        assertEquals(5L, result.getReadCount());
        assertEquals(4L, result.getProcessedCount());
        assertEquals(4L, result.getWrittenCount());
        assertEquals(1L, result.getFilteredCount());
        assertEquals(0L, result.getSkippedCount());
        assertEquals(2L, result.getChunkCount());
        assertEquals(Arrays.asList(2, 4), chunks.get(0));
        assertEquals(Arrays.asList(8, 10), chunks.get(1));
        assertEquals(2, chunks.size());
    }

    @Test
    void closesReaderAfterRun() {
        AtomicBoolean closed = new AtomicBoolean(false);
        BatchJob<Integer> job = new BatchJob<Integer>(
            "close",
            2,
            new ChunkReader<Integer>() {
                @Override
                public Integer read(BatchContext context) {
                    return null;
                }

                @Override
                public void close() {
                    closed.set(true);
                }
            },
            (item, context) -> item,
            (items, context) -> {
            }
        );

        new LocalBatchRuntime().run(job, null);

        assertTrue(closed.get());
    }

    @Test
    void marksExecutionFailedWhenReaderCloseFails() {
        InMemoryBatchExecutionStore store = new InMemoryBatchExecutionStore();
        BatchJob<Integer> job = new BatchJob<Integer>(
            "close",
            2,
            new ChunkReader<Integer>() {
                @Override
                public Integer read(BatchContext context) {
                    return null;
                }

                @Override
                public void close() {
                    throw new IllegalStateException("close failed");
                }
            },
            (item, context) -> item,
            (items, context) -> {
            }
        );
        LocalBatchRuntime runtime = new LocalBatchRuntime(store);

        BatchException failure = assertThrows(
            BatchException.class,
            () -> runtime.run(
                job,
                null,
                BatchOptions.builder().executionId("close-me").build()
            )
        );

        assertEquals("close-me", failure.getExecutionId());
        assertEquals(BatchStatus.FAILED, runtime.state("close-me").getStatus());
    }

    @Test
    void closesReaderWhenOpenFails() {
        AtomicBoolean closed = new AtomicBoolean(false);
        BatchJob<Integer> job = new BatchJob<Integer>(
            "open",
            2,
            new CheckpointedReader<Integer>() {
                @Override
                public void open(BatchContext context, String checkpoint) {
                    throw new IllegalStateException("open failed");
                }

                @Override
                public Integer read(BatchContext context) {
                    return null;
                }

                @Override
                public String checkpoint() {
                    return "0";
                }

                @Override
                public void close() {
                    closed.set(true);
                }
            },
            (item, context) -> item,
            (items, context) -> {
            }
        );

        assertThrows(
            BatchException.class,
            () -> new LocalBatchRuntime().run(job, null)
        );
        assertTrue(closed.get());
    }

    @Test
    void checkpointsAndResumesAfterWriterFailure() {
        List<Integer> input = Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8);
        List<List<Integer>> chunks = new ArrayList<List<Integer>>();
        AtomicInteger attempts = new AtomicInteger();
        AtomicBoolean failOnce = new AtomicBoolean(true);

        BatchJob<Integer> job = new BatchJob<Integer>(
            "numbers",
            2,
            ChunkReaders.list(input),
            (item, context) -> item * 2,
            (items, context) -> {
                if (failOnce.get() && attempts.incrementAndGet() == 3) {
                    throw new IllegalStateException("disk full");
                }
                chunks.add(new ArrayList<Integer>(items));
            }
        );

        LocalBatchRuntime first = new LocalBatchRuntime(
            new FileBatchExecutionStore(tempDirectory)
        );
        BatchException failure = assertThrows(
            BatchException.class,
            () -> first.run(
                job,
                null,
                BatchOptions.builder().executionId("nightly").build()
            )
        );

        assertEquals("nightly", failure.getExecutionId());
        BatchExecutionState failed = first.state("nightly");
        assertEquals(BatchStatus.FAILED, failed.getStatus());
        assertEquals(4L, failed.getReadCount());
        assertEquals(4L, failed.getWrittenCount());
        assertEquals(2L, failed.getChunkCount());
        assertEquals("4", failed.getCheckpoint());
        assertEquals(Arrays.asList(2, 4), chunks.get(0));
        assertEquals(Arrays.asList(6, 8), chunks.get(1));

        LocalBatchRuntime restarted = new LocalBatchRuntime(
            new FileBatchExecutionStore(tempDirectory)
        );
        BatchResult result = restarted.resume(job, "nightly", null);

        assertEquals(BatchStatus.COMPLETED, result.getStatus());
        assertEquals(8L, result.getReadCount());
        assertEquals(8L, result.getProcessedCount());
        assertEquals(8L, result.getWrittenCount());
        assertEquals(4L, result.getChunkCount());
        assertEquals(4, chunks.size());
        assertEquals(Arrays.asList(10, 12), chunks.get(2));
        assertEquals(Arrays.asList(14, 16), chunks.get(3));
    }

    @Test
    void stopsAtChunkBoundaryAndResumes() {
        InMemoryBatchExecutionStore store = new InMemoryBatchExecutionStore();
        LocalBatchRuntime runtime = new LocalBatchRuntime(store);
        List<Integer> input = Arrays.asList(1, 2, 3, 4, 5, 6);
        List<List<Integer>> chunks = new ArrayList<List<Integer>>();
        AtomicBoolean stopOnce = new AtomicBoolean(true);

        BatchJob<Integer> job = new BatchJob<Integer>(
            "numbers",
            2,
            ChunkReaders.list(input),
            (item, context) -> item,
            (items, context) -> {
                chunks.add(new ArrayList<Integer>(items));
                if (stopOnce.compareAndSet(true, false)) {
                    store.requestStop("stop-me");
                }
            }
        );

        BatchResult stopped = runtime.run(
            job,
            null,
            BatchOptions.builder().executionId("stop-me").build()
        );

        assertEquals(BatchStatus.STOPPED, stopped.getStatus());
        assertEquals(2L, stopped.getWrittenCount());
        assertEquals(1L, stopped.getChunkCount());
        assertEquals(2L, runtime.state("stop-me").getReadCount());
        assertEquals("2", runtime.state("stop-me").getCheckpoint());

        BatchResult completed = runtime.resume(job, "stop-me", null);

        assertEquals(BatchStatus.COMPLETED, completed.getStatus());
        assertEquals(6L, completed.getReadCount());
        assertEquals(6L, completed.getWrittenCount());
        assertEquals(3L, completed.getChunkCount());
        assertEquals(3, chunks.size());
        assertEquals(Arrays.asList(3, 4), chunks.get(1));
        assertEquals(Arrays.asList(5, 6), chunks.get(2));
    }

    @Test
    void retriesThenSkipsFailedItem() {
        List<Integer> input = Arrays.asList(1, 2, 3, 4, 5);
        List<List<Integer>> chunks = new ArrayList<List<Integer>>();
        AtomicInteger attemptsOnThree = new AtomicInteger();

        BatchJob<Integer> job = new BatchJob<Integer>(
            "numbers",
            2,
            ChunkReaders.list(input),
            (item, context) -> {
                if (item == 3) {
                    attemptsOnThree.incrementAndGet();
                    throw new IllegalStateException("bad item");
                }
                return item * 2;
            },
            (items, context) -> chunks.add(new ArrayList<Integer>(items))
        );

        BatchResult result = new LocalBatchRuntime().run(
            job,
            null,
            BatchOptions.builder().skipLimit(1).retryLimit(1).build()
        );

        assertEquals(BatchStatus.COMPLETED, result.getStatus());
        assertEquals(5L, result.getReadCount());
        assertEquals(4L, result.getProcessedCount());
        assertEquals(4L, result.getWrittenCount());
        assertEquals(1L, result.getSkippedCount());
        assertEquals(1L, result.getRetriedCount());
        assertEquals(2, attemptsOnThree.get());
        assertEquals(Arrays.asList(2, 4), chunks.get(0));
        assertEquals(Arrays.asList(8, 10), chunks.get(1));
    }

    @Test
    void failsWhenSkipLimitIsExceeded() {
        List<Integer> input = Arrays.asList(1, 2, 3, 4);
        BatchJob<Integer> job = new BatchJob<Integer>(
            "numbers",
            2,
            ChunkReaders.list(input),
            (item, context) -> {
                if (item >= 3) {
                    throw new IllegalStateException("bad item");
                }
                return item;
            },
            (items, context) -> {
            }
        );

        BatchException failure = assertThrows(
            BatchException.class,
            () -> new LocalBatchRuntime().run(
                job,
                null,
                BatchOptions.builder().skipLimit(1).build()
            )
        );

        assertTrue(failure.getMessage().contains("processing"));
    }

    @Test
    void retriesWriterThenSucceeds() {
        List<Integer> input = Arrays.asList(1, 2);
        AtomicInteger writes = new AtomicInteger();
        List<List<Integer>> chunks = new ArrayList<List<Integer>>();

        BatchJob<Integer> job = new BatchJob<Integer>(
            "numbers",
            2,
            ChunkReaders.list(input),
            (item, context) -> item,
            (items, context) -> {
                if (writes.incrementAndGet() == 1) {
                    throw new IllegalStateException("temporary");
                }
                chunks.add(new ArrayList<Integer>(items));
            }
        );

        BatchResult result = new LocalBatchRuntime().run(
            job,
            null,
            BatchOptions.builder().retryLimit(1).build()
        );

        assertEquals(1L, result.getRetriedCount());
        assertEquals(2L, result.getWrittenCount());
        assertEquals(Arrays.asList(1, 2), chunks.get(0));
    }

    @Test
    void rejectsResumeWhenReaderCannotCheckpoint() {
        InMemoryBatchExecutionStore store = new InMemoryBatchExecutionStore();
        store.save(
            BatchExecutionState.builder("plain", "plain")
                .status(BatchStatus.FAILED)
                .readCount(2)
                .writtenCount(2)
                .chunkCount(1)
                .build()
        );
        BatchJob<Integer> job = new BatchJob<Integer>(
            "plain",
            1,
            context -> null,
            (item, context) -> item,
            (items, context) -> {
            }
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> new LocalBatchRuntime(store).resume(job, "plain", null)
        );
    }

    @Test
    void rejectsResumeWithoutSavedState() {
        BatchRuntime runtime = new LocalBatchRuntime();
        BatchJob<Integer> job = new BatchJob<Integer>(
            "numbers",
            1,
            ChunkReaders.list(Collections.<Integer>emptyList()),
            (item, context) -> item,
            (items, context) -> {
            }
        );

        assertThrows(
            IllegalStateException.class,
            () -> runtime.run(
                job,
                null,
                BatchOptions.builder().executionId("missing").resume(true).build()
            )
        );
    }

    @Test
    void rejectsResumeOfCompletedExecution() {
        BatchRuntime runtime = new LocalBatchRuntime();
        BatchJob<Integer> job = new BatchJob<Integer>(
            "numbers",
            1,
            ChunkReaders.list(Arrays.asList(1)),
            (item, context) -> item,
            (items, context) -> {
            }
        );
        runtime.run(job, null, BatchOptions.builder().executionId("done").build());

        assertThrows(
            IllegalStateException.class,
            () -> runtime.run(
                job,
                null,
                BatchOptions.builder().executionId("done").resume(true).build()
            )
        );
    }

    @Test
    void rejectsExecutionIdFromDifferentJob() {
        BatchRuntime runtime = new LocalBatchRuntime();
        BatchJob<Integer> first = new BatchJob<Integer>(
            "first",
            1,
            ChunkReaders.list(Collections.<Integer>emptyList()),
            (item, context) -> item,
            (items, context) -> {
            }
        );
        BatchJob<Integer> second = new BatchJob<Integer>(
            "second",
            1,
            ChunkReaders.list(Collections.<Integer>emptyList()),
            (item, context) -> item,
            (items, context) -> {
            }
        );
        runtime.run(first, null, BatchOptions.builder().executionId("shared").build());

        assertThrows(
            IllegalArgumentException.class,
            () -> runtime.run(
                second,
                null,
                BatchOptions.builder().executionId("shared").resume(true).build()
            )
        );
    }

    @Test
    void fileStoreRoundTripsStateAndStopRequest() {
        Path directory = tempDirectory.resolve("state");
        BatchExecutionState state = BatchExecutionState.builder("orders 2026/12", "Import")
            .status(BatchStatus.STOPPED)
            .readCount(7)
            .processedCount(6)
            .writtenCount(5)
            .skippedCount(1)
            .filteredCount(1)
            .retriedCount(2)
            .chunkCount(3)
            .checkpoint("offset=42\nnext")
            .build();

        new FileBatchExecutionStore(directory).save(state);
        FileBatchExecutionStore reopened = new FileBatchExecutionStore(directory);
        BatchExecutionState loaded = reopened.load("orders 2026/12");

        assertEquals("orders 2026/12", loaded.getExecutionId());
        assertEquals("Import", loaded.getJobName());
        assertEquals(BatchStatus.STOPPED, loaded.getStatus());
        assertEquals(7L, loaded.getReadCount());
        assertEquals(6L, loaded.getProcessedCount());
        assertEquals(5L, loaded.getWrittenCount());
        assertEquals(1L, loaded.getSkippedCount());
        assertEquals(1L, loaded.getFilteredCount());
        assertEquals(2L, loaded.getRetriedCount());
        assertEquals(3L, loaded.getChunkCount());
        assertEquals("offset=42\nnext", loaded.getCheckpoint());

        assertFalse(reopened.isStopRequested("orders 2026/12"));
        reopened.requestStop("orders 2026/12");
        assertTrue(reopened.isStopRequested("orders 2026/12"));
        reopened.clearStop("orders 2026/12");
        assertFalse(reopened.isStopRequested("orders 2026/12"));
        reopened.delete("orders 2026/12");
        assertNull(reopened.load("orders 2026/12"));
    }

    @Test
    void rejectsInvalidJob() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new BatchJob<Integer>(
                "bad",
                0,
                context -> null,
                (item, context) -> item,
                (items, context) -> {
                }
            )
        );
    }

    @Test
    void serviceLoaderFindsLocalRuntime() {
        assertTrue(BatchRuntimes.ids().contains(LocalBatchRuntime.ADAPTER_ID));
        assertEquals(LocalBatchRuntime.ADAPTER_ID, BatchRuntimes.get("local-batch").id());
        assertFalse(BatchRuntimes.ids().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> BatchRuntimes.get("missing"));
    }
}
