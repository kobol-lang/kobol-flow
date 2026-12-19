package org.kobol_lang.flow.sm;

/** Immutable transition definition for the local adapter. */
public final class FlowTransitionConfig {
    public final String source;
    public final String target;
    public final String event;
    public final FlowGuard guard;
    public final FlowAction action;

    public FlowTransitionConfig(String source, String target, String event) {
        this(source, target, event, null, null);
    }

    public FlowTransitionConfig(
        String source,
        String target,
        String event,
        FlowGuard guard,
        FlowAction action
    ) {
        requireName(source, "Source state is required");
        requireName(target, "Target state is required");
        requireName(event, "Event is required");
        this.source = source;
        this.target = target;
        this.event = event;
        this.guard = guard;
        this.action = action;
    }

    private static void requireName(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
    }
}
