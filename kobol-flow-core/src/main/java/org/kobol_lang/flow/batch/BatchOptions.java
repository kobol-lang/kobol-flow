package org.kobol_lang.flow.batch;

/**
 * Immutable adapter-neutral run options for one batch attempt.
 *
 * <p>A caller-supplied execution id makes the attempt restartable. With
 * {@code resume = true} the runtime loads the last committed state for that id
 * and continues from its checkpoint. Without {@code resume} an existing state
 * is replaced.
 */
public final class BatchOptions {
    private final String executionId;
    private final boolean resume;
    private final int skipLimit;
    private final int retryLimit;

    private BatchOptions(Builder builder) {
        this.executionId = builder.executionId;
        this.resume = builder.resume;
        this.skipLimit = builder.skipLimit;
        this.retryLimit = builder.retryLimit;
    }

    /** Default options: generated execution id, no resume, no skip, no retry. */
    public static BatchOptions defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Execution id, or {@code null} when the runtime should generate one. */
    public String getExecutionId() {
        return executionId;
    }

    public boolean isResume() {
        return resume;
    }

    /** Maximum skipped items before the execution fails. */
    public int getSkipLimit() {
        return skipLimit;
    }

    /** Maximum retries per reader, processor, or writer call. */
    public int getRetryLimit() {
        return retryLimit;
    }

    /** Fluent builder for {@link BatchOptions}. */
    public static final class Builder {
        private String executionId;
        private boolean resume;
        private int skipLimit;
        private int retryLimit;

        private Builder() {
        }

        public Builder executionId(String value) {
            if (value != null) {
                this.executionId = BatchContext.require(value, "Execution id is required");
            }
            return this;
        }

        public Builder resume(boolean value) {
            this.resume = value;
            return this;
        }

        public Builder skipLimit(int value) {
            if (value < 0) {
                throw new IllegalArgumentException("Skip limit must not be negative");
            }
            this.skipLimit = value;
            return this;
        }

        public Builder retryLimit(int value) {
            if (value < 0) {
                throw new IllegalArgumentException("Retry limit must not be negative");
            }
            this.retryLimit = value;
            return this;
        }

        public BatchOptions build() {
            if (resume && executionId == null) {
                throw new IllegalArgumentException("Resume requires an execution id");
            }
            return new BatchOptions(this);
        }
    }
}
