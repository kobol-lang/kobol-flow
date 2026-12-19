package org.kobol_lang.flow;

/** Explicit outcome of one durable workflow step. */
public final class WorkflowDecision {
    public enum Kind {
        NEXT,
        WAIT,
        FINISH
    }

    private final Kind kind;
    private final String value;

    private WorkflowDecision(Kind kind, String value) {
        this.kind = kind;
        this.value = value;
    }

    public static WorkflowDecision next(String step) {
        return new WorkflowDecision(
            Kind.NEXT,
            TransitionDefinition.require(step, "Next workflow step is required")
        );
    }

    public static WorkflowDecision waitFor(String event) {
        return new WorkflowDecision(
            Kind.WAIT,
            TransitionDefinition.require(event, "Workflow event is required")
        );
    }

    public static WorkflowDecision finish() {
        return new WorkflowDecision(Kind.FINISH, "");
    }

    public Kind getKind() {
        return kind;
    }

    public String getValue() {
        return value;
    }
}
