package org.kobol_lang.flow.batch;

/** Immutable adapter-neutral result of one batch run. */
public final class BatchResult {
    private final String jobName;
    private final String executionId;
    private final BatchStatus status;
    private final long readCount;
    private final long processedCount;
    private final long writtenCount;
    private final long skippedCount;
    private final long filteredCount;
    private final long retriedCount;
    private final long chunkCount;

    /** Completed result with zero skip, filter, retry, and chunk details. */
    public BatchResult(
        String jobName,
        String executionId,
        long readCount,
        long processedCount,
        long writtenCount
    ) {
        this(
            jobName,
            executionId,
            BatchStatus.COMPLETED,
            readCount,
            processedCount,
            writtenCount,
            0L,
            0L,
            0L,
            0L
        );
    }

    public BatchResult(
        String jobName,
        String executionId,
        BatchStatus status,
        long readCount,
        long processedCount,
        long writtenCount,
        long skippedCount,
        long filteredCount,
        long retriedCount,
        long chunkCount
    ) {
        this.jobName = BatchContext.require(jobName, "Job name is required");
        this.executionId = BatchContext.require(executionId, "Execution id is required");
        if (status == null) {
            throw new IllegalArgumentException("Batch status is required");
        }
        this.status = status;
        this.readCount = readCount;
        this.processedCount = processedCount;
        this.writtenCount = writtenCount;
        this.skippedCount = skippedCount;
        this.filteredCount = filteredCount;
        this.retriedCount = retriedCount;
        this.chunkCount = chunkCount;
    }

    public String getJobName() {
        return jobName;
    }

    public String getExecutionId() {
        return executionId;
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
}
