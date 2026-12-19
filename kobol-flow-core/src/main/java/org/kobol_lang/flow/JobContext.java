package org.kobol_lang.flow;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Immutable execution context passed to a job handler. */
public final class JobContext {
    private final String jobName;
    private final Map<String, String> parameters;

    public JobContext(String jobName, Map<String, String> parameters) {
        this.jobName = TransitionDefinition.require(jobName, "Job name is required");
        LinkedHashMap<String, String> copy = new LinkedHashMap<String, String>();
        if (parameters != null) {
            for (Map.Entry<String, String> entry : parameters.entrySet()) {
                copy.put(
                    TransitionDefinition.require(entry.getKey(), "Parameter name is required"),
                    entry.getValue()
                );
            }
        }
        this.parameters = Collections.unmodifiableMap(copy);
    }

    public String getJobName() {
        return jobName;
    }

    public Map<String, String> getParameters() {
        return parameters;
    }

    public String parameter(String key, String fallback) {
        String value = parameters.get(key);
        return value == null ? fallback : value;
    }
}
