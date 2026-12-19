package org.kobol_lang.flow;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Immutable execution context passed to a workflow handler. */
public final class WorkflowContext {
    private final String workflowName;
    private final String executionId;
    private final Map<String, String> input;

    public WorkflowContext(String workflowName, String executionId, Map<String, String> input) {
        this.workflowName = TransitionDefinition.require(workflowName, "Workflow name is required");
        this.executionId = TransitionDefinition.require(executionId, "Execution id is required");
        LinkedHashMap<String, String> copy = new LinkedHashMap<String, String>();
        if (input != null) {
            for (Map.Entry<String, String> entry : input.entrySet()) {
                copy.put(
                    TransitionDefinition.require(entry.getKey(), "Input name is required"),
                    entry.getValue()
                );
            }
        }
        this.input = Collections.unmodifiableMap(copy);
    }

    public String getWorkflowName() {
        return workflowName;
    }

    public String getExecutionId() {
        return executionId;
    }

    public Map<String, String> getInput() {
        return input;
    }

    public String value(String key, String fallback) {
        String result = input.get(key);
        return result == null ? fallback : result;
    }
}
