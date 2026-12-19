package org.kobol_lang.flow;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** English-style builder for {@link FlowDefinition}. */
public final class FlowBuilder {
    private final String name;
    private final LinkedHashSet<String> states = new LinkedHashSet<String>();
    private final LinkedHashSet<String> finalStates = new LinkedHashSet<String>();
    private final List<TransitionDefinition> transitions = new ArrayList<TransitionDefinition>();
    private String initialState;

    private FlowBuilder(String name) {
        this.name = TransitionDefinition.require(name, "Flow name is required");
    }

    public static FlowBuilder named(String name) {
        return new FlowBuilder(name);
    }

    public FlowBuilder initial(String state) {
        initialState = TransitionDefinition.require(state, "Initial state is required");
        states.add(initialState);
        return this;
    }

    public FlowBuilder state(String state) {
        states.add(TransitionDefinition.require(state, "State name is required"));
        return this;
    }

    public FlowBuilder finalState(String state) {
        String name = TransitionDefinition.require(state, "Final state name is required");
        states.add(name);
        finalStates.add(name);
        return this;
    }

    public FlowBuilder on(String source, String event, String target) {
        transitions.add(new TransitionDefinition(source, event, target));
        states.add(source);
        states.add(target);
        return this;
    }

    public FlowDefinition build() {
        if (initialState == null) {
            throw new IllegalStateException("Initial state is required before build");
        }
        return new FlowDefinition(name, initialState, states, transitions, finalStates);
    }
}
