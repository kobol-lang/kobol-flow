package org.kobol_lang.flow;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/** Immutable state-flow definition. Runtime adapters consume this contract. */
public final class FlowDefinition {
    private final String name;
    private final String initialState;
    private final List<String> states;
    private final List<String> finalStates;
    private final List<TransitionDefinition> transitions;

    public FlowDefinition(
        String name,
        String initialState,
        Collection<String> states,
        Collection<TransitionDefinition> transitions
    ) {
        this(name, initialState, states, transitions, Collections.<String>emptyList());
    }

    public FlowDefinition(
        String name,
        String initialState,
        Collection<String> states,
        Collection<TransitionDefinition> transitions,
        Collection<String> finalStates
    ) {
        this.name = TransitionDefinition.require(name, "Flow name is required");
        this.initialState = TransitionDefinition.require(initialState, "Initial state is required");

        if (states == null || states.isEmpty()) {
            throw new IllegalArgumentException("At least one state is required");
        }

        LinkedHashSet<String> uniqueStates = new LinkedHashSet<String>();
        for (String state : states) {
            uniqueStates.add(TransitionDefinition.require(state, "State name is required"));
        }
        if (!uniqueStates.contains(initialState)) {
            throw new IllegalArgumentException("Initial state '" + initialState + "' is not declared");
        }
        this.states = Collections.unmodifiableList(new ArrayList<String>(uniqueStates));

        LinkedHashSet<String> uniqueFinalStates = new LinkedHashSet<String>();
        if (finalStates != null) {
            for (String state : finalStates) {
                String finalState = TransitionDefinition.require(state, "Final state name is required");
                if (!uniqueStates.contains(finalState)) {
                    throw new IllegalArgumentException(
                        "Final state '" + finalState + "' is not declared"
                    );
                }
                if (finalState.equals(initialState)) {
                    throw new IllegalArgumentException("Initial state cannot be final");
                }
                uniqueFinalStates.add(finalState);
            }
        }
        this.finalStates = Collections.unmodifiableList(new ArrayList<String>(uniqueFinalStates));

        List<TransitionDefinition> copy = new ArrayList<TransitionDefinition>();
        LinkedHashSet<String> keys = new LinkedHashSet<String>();
        if (transitions != null) {
            for (TransitionDefinition transition : transitions) {
                if (transition == null) {
                    throw new IllegalArgumentException("Transition is required");
                }
                if (!uniqueStates.contains(transition.getSource())) {
                    throw new IllegalArgumentException(
                        "Transition source '" + transition.getSource() + "' is not declared"
                    );
                }
                if (!uniqueStates.contains(transition.getTarget())) {
                    throw new IllegalArgumentException(
                        "Transition target '" + transition.getTarget() + "' is not declared"
                    );
                }

                String key = transition.getSource() + '\u0000' + transition.getEvent();
                if (!keys.add(key)) {
                    throw new IllegalArgumentException(
                        "Duplicate event '" + transition.getEvent() +
                            "' on state '" + transition.getSource() + "'"
                    );
                }
                copy.add(transition);
            }
        }
        this.transitions = Collections.unmodifiableList(copy);
    }

    public String getName() {
        return name;
    }

    public String getInitialState() {
        return initialState;
    }

    public List<String> getStates() {
        return states;
    }

    public List<String> getFinalStates() {
        return finalStates;
    }

    public List<TransitionDefinition> getTransitions() {
        return transitions;
    }
}
