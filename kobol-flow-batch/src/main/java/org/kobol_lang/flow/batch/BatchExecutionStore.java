package org.kobol_lang.flow.batch;

/**
 * Durable store for batch execution state and stop requests.
 *
 * <p>Implementations must make {@link #save(BatchExecutionState)} visible as a
 * whole. The runtime saves state after each committed chunk.
 */
public interface BatchExecutionStore {
    /** Returns the saved state, or {@code null} when the execution is unknown. */
    BatchExecutionState load(String executionId);

    /** Saves or replaces the state for its execution id. */
    void save(BatchExecutionState state);

    /** Removes the saved state for an execution id. */
    void delete(String executionId);

    /** Marks a running execution for a stop at the next chunk boundary. */
    void requestStop(String executionId);

    /** Returns {@code true} when a stop was requested and not yet cleared. */
    boolean isStopRequested(String executionId);

    /** Clears a stop request before a new attempt starts. */
    void clearStop(String executionId);
}
