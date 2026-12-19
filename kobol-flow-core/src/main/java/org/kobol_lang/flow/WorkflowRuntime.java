package org.kobol_lang.flow;

/** Durable-workflow adapter. */
public interface WorkflowRuntime extends AdapterRuntime {
    String start(WorkflowDefinition definition);

    String signal(String executionId, String event);
}
