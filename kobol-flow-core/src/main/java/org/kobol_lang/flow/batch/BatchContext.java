package org.kobol_lang.flow.batch;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Immutable input context passed to batch readers, processors, and writers. */
public final class BatchContext {
    private final String jobName;
    private final String executionId;
    private final Map<String, String> input;

    public BatchContext(String jobName, String executionId, Map<String, String> input) {
        this.jobName = BatchContext.require(jobName, "Job name is required");
        this.executionId = BatchContext.require(executionId, "Execution id is required");
        LinkedHashMap<String, String> copy = new LinkedHashMap<String, String>();
        if (input != null) {
            for (Map.Entry<String, String> entry : input.entrySet()) {
                copy.put(
                    BatchContext.require(entry.getKey(), "Input name is required"),
                    entry.getValue()
                );
            }
        }
        this.input = Collections.unmodifiableMap(copy);
    }

    public String getJobName() {
        return jobName;
    }

    public String getExecutionId() {
        return executionId;
    }

    public Map<String, String> getInput() {
        return input;
    }

    public String value(String key, String fallback) {
        String value = input.get(key);
        return value == null ? fallback : value;
    }

    static String require(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }
}
