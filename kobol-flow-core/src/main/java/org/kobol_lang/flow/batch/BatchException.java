package org.kobol_lang.flow.batch;

/** Unchecked failure from a batch execution. */
public final class BatchException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final String executionId;

    public BatchException(String message, Throwable cause) {
        this(message, cause, null);
    }

    public BatchException(String message, Throwable cause, String executionId) {
        super(message, cause);
        this.executionId = executionId;
    }

    /** Execution id for a resumed attempt, or {@code null} when unknown. */
    public String getExecutionId() {
        return executionId;
    }
}
