package org.kobol_lang.flow;

/** Step handler for a durable workflow. */
@FunctionalInterface
public interface WorkflowHandler {
    WorkflowDecision execute(WorkflowContext context, String step) throws Exception;
}
