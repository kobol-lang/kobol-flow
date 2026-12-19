package org.kobol_lang.flow.batch;

/**
 * Immutable durable snapshot of one batch execution.
 *
 * <p>Counts describe committed work only. They advance after the writer accepts
 * a chunk, so a resumed execution never reports work that was not written.
 */
public final class BatchExecutionState {
    private final String executionId;
    private final String jobName;
    private final BatchStatus status;
    private final long readCount;
    private final long processedCount;
    private final long writtenCount;
    private final long skippedCount;
    private final long filteredCount;
    private final long retriedCount;
    private final long chunkCount;
    private final String checkpoint;
    private final long updatedAt;

    private BatchExecutionState(Builder builder) {
        this.executionId = builder.executionId;
        this.jobName = builder.jobName;
        this.status = builder.status;
        this.readCount = builder.readCount;
        this.processedCount = builder.processedCount;
        this.writtenCount = builder.writtenCount;
        this.skippedCount = builder.skippedCount;
        this.filteredCount = builder.filteredCount;
        this.retriedCount = builder.retriedCount;
        this.chunkCount = builder.chunkCount;
        this.checkpoint = builder.checkpoint;
        this.updatedAt = builder.updatedAt;
    }

    public static Builder builder(String executionId, String jobName) {
        return new Builder(executionId, jobName);
    }

    public String getExecutionId() {
        return executionId;
    }

    public String getJobName() {
        return jobName;
    }

    public BatchStatus getStatus() {
        return status;
    }

    public long getReadCount() {
        return readCount;
    }

    public long getProcessedCount() {
        return processedCount;
    }

    public long getWrittenCount() {
        return writtenCount;
    }

    public long getSkippedCount() {
        return skippedCount;
    }

    public long getFilteredCount() {
        return filteredCount;
    }

    public long getRetriedCount() {
        return retriedCount;
    }

    public long getChunkCount() {
        return chunkCount;
    }

    /** Opaque reader position captured after the last committed chunk. */
    public String getCheckpoint() {
        return checkpoint;
    }

    /** Epoch milliseconds of the last state write. */
    public long getUpdatedAt() {
        return updatedAt;
    }

    /** Fluent builder for {@link BatchExecutionState}. */
    public static final class Builder {
        private final String executionId;
        private final String jobName;
        private BatchStatus status = BatchStatus.STARTED;
        private long readCount;
        private long processedCount;
        private long writtenCount;
        private long skippedCount;
        private long filteredCount;
        private long retriedCount;
        private long chunkCount;
        private String checkpoint;
        private long updatedAt = System.currentTimeMillis();

        private Builder(String executionId, String jobName) {
            this.executionId = BatchContext.require(executionId, "Execution id is required");
            this.jobName = BatchContext.require(jobName, "Job name is required");
        }

        public Builder status(BatchStatus value) {
            if (value == null) {
                throw new IllegalArgumentException("Batch status is required");
            }
            this.status = value;
            return this;
        }

        public Builder readCount(long value) {
            this.readCount = nonNegative(value, "Read count");
            return this;
        }

        public Builder processedCount(long value) {
            this.processedCount = nonNegative(value, "Processed count");
            return this;
        }

        public Builder writtenCount(long value) {
            this.writtenCount = nonNegative(value, "Written count");
            return this;
        }

        public Builder skippedCount(long value) {
            this.skippedCount = nonNegative(value, "Skipped count");
            return this;
        }

        public Builder filteredCount(long value) {
            this.filteredCount = nonNegative(value, "Filtered count");
            return this;
        }

        public Builder retriedCount(long value) {
            this.retriedCount = nonNegative(value, "Retried count");
            return this;
        }

        public Builder chunkCount(long value) {
            this.chunkCount = nonNegative(value, "Chunk count");
            return this;
        }

        public Builder checkpoint(String value) {
            this.checkpoint = value;
            return this;
        }

        public Builder updatedAt(long value) {
            this.updatedAt = nonNegative(value, "Update time");
            return this;
        }

        public BatchExecutionState build() {
            return new BatchExecutionState(this);
        }

        private static long nonNegative(long value, String name) {
            if (value < 0L) {
                throw new IllegalArgumentException(name + " must not be negative");
            }
            return value;
        }
    }
}
