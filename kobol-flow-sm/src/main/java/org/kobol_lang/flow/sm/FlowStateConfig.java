package org.kobol_lang.flow.sm;

/** Immutable state definition for the local adapter. */
public final class FlowStateConfig {
    public final String name;
    public final boolean initial;
    public final boolean finalState;
    public final FlowAction onEntry;
    public final FlowAction onExit;

    public FlowStateConfig(String name) {
        this(name, false, false, null, null);
    }

    public FlowStateConfig(String name, boolean initial) {
        this(name, initial, false, null, null);
    }

    public FlowStateConfig(String name, boolean initial, boolean finalState) {
        this(name, initial, finalState, null, null);
    }

    public FlowStateConfig(
        String name,
        boolean initial,
        boolean finalState,
        FlowAction onEntry,
        FlowAction onExit
    ) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("State name is required");
        }
        if (initial && finalState) {
            throw new IllegalArgumentException("Initial state cannot be final");
        }
        this.name = name;
        this.initial = initial;
        this.finalState = finalState;
        this.onEntry = onEntry;
        this.onExit = onExit;
    }

    public boolean isInitial() {
        return initial;
    }

    public boolean isFinalState() {
        return finalState;
    }
}
