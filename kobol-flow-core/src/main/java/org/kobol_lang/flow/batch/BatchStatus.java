package org.kobol_lang.flow.batch;

/** Adapter-neutral lifecycle state of one batch execution. */
public enum BatchStatus {
    /** Execution started and has not reached a terminal state. */
    STARTED,
    /** Execution stopped at a chunk boundary and can resume from its checkpoint. */
    STOPPED,
    /** Execution failed and can resume from its last committed checkpoint. */
    FAILED,
    /** Execution processed the input to exhaustion. */
    COMPLETED
}
