package dev.kobol.flow;

/** Step handler for a durable workflow. */
@FunctionalInterface
public interface WorkflowHandler {
    WorkflowDecision execute(WorkflowContext context, String step) throws Exception;
}
