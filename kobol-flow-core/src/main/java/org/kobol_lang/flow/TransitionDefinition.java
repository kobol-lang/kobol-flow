package org.kobol_lang.flow;

/** Immutable transition verb: source state, event, target state. */
public final class TransitionDefinition {
    private final String source;
    private final String event;
    private final String target;

    public TransitionDefinition(String source, String event, String target) {
        this.source = require(source, "Source state is required");
        this.event = require(event, "Event is required");
        this.target = require(target, "Target state is required");
    }

    public String getSource() {
        return source;
    }

    public String getEvent() {
        return event;
    }

    public String getTarget() {
        return target;
    }

    static String require(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }
}
