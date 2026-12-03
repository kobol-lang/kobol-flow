package dev.kobol.flow;

/** Durable-workflow adapter. */
public interface WorkflowRuntime extends AdapterRuntime {
    String start(WorkflowDefinition definition);

    String signal(String executionId, String event);
}
