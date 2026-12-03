package dev.kobol.flow.batch;

import dev.kobol.flow.AdapterRuntime;
import java.util.Map;

/** Chunk-batch adapter. */
public interface BatchRuntime extends AdapterRuntime {
    /** Runs with default options and a generated execution id. */
    <T> BatchResult run(BatchJob<T> job, Map<String, String> input);

    /**
     * Runs or resumes one execution.
     *
     * <p>When {@link BatchOptions#isResume()} is true, the store must hold a
     * non-completed state for the execution id. Otherwise the state is replaced.
     */
    <T> BatchResult run(BatchJob<T> job, Map<String, String> input, BatchOptions options);
}
