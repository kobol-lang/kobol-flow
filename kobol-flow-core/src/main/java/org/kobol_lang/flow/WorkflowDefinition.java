package org.kobol_lang.flow;

/** Immutable durable-workflow definition. */
public final class WorkflowDefinition {
    private final String name;
    private final String initialStep;
    private final WorkflowHandler handler;

    public WorkflowDefinition(String name, String initialStep, WorkflowHandler handler) {
        this.name = TransitionDefinition.require(name, "Workflow name is required");
        this.initialStep = TransitionDefinition.require(initialStep, "Initial step is required");
        if (handler == null) {
            throw new IllegalArgumentException("Workflow handler is required");
        }
        this.handler = handler;
    }

    public String getName() {
        return name;
    }

    public String getInitialStep() {
        return initialStep;
    }

    public WorkflowHandler getHandler() {
        return handler;
    }
}
