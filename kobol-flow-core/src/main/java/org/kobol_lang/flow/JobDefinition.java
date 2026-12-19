package org.kobol_lang.flow;

/** Immutable background-job definition. */
public final class JobDefinition {
    private final String name;
    private final JobHandler handler;

    public JobDefinition(String name, JobHandler handler) {
        this.name = TransitionDefinition.require(name, "Job name is required");
        if (handler == null) {
            throw new IllegalArgumentException("Job handler is required");
        }
        this.handler = handler;
    }

    public String getName() {
        return name;
    }

    public JobHandler getHandler() {
        return handler;
    }
}
