package org.kobol_lang.flow.sm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Synchronous transition engine. Callers hold the runtime lock. */
final class LocalFlowEngine {
    private final Map<String, FlowStateConfig> states;
    private final List<FlowTransitionConfig> transitions;
    private final FlowStartListener onStarted;
    private final FlowStopListener onStopped;
    private final FlowTransitionListener onTransition;
    private final FlowStateListener onStateEntry;
    private final FlowStateListener onStateExit;
    private String current;

    LocalFlowEngine(
        Map<String, FlowStateConfig> states,
        List<FlowTransitionConfig> transitions,
        FlowStartListener onStarted,
        FlowStopListener onStopped,
        FlowTransitionListener onTransition,
        FlowStateListener onStateEntry,
        FlowStateListener onStateExit
    ) {
        this.states = new LinkedHashMap<String, FlowStateConfig>(states);
        this.transitions = new ArrayList<FlowTransitionConfig>(transitions);
        this.onStarted = onStarted;
        this.onStopped = onStopped;
        this.onTransition = onTransition;
        this.onStateEntry = onStateEntry;
        this.onStateExit = onStateExit;
        validateTransitions();

        String initial = findInitial();
        this.current = initial;

        FlowStateConfig initialConfig = this.states.get(initial);
        if (initialConfig.onEntry != null) {
            initialConfig.onEntry.onEvent("");
        }
        if (onStateEntry != null) {
            onStateEntry.onState(initial, "");
        }
        if (onStarted != null) {
            onStarted.onStart(initial);
        }
    }

    boolean processEvent(String eventName) {
        if (current == null) {
            return false;
        }
        FlowStateConfig source = states.get(current);
        if (source == null || source.finalState) {
            return false;
        }

        for (FlowTransitionConfig transition : transitions) {
            if (!transition.source.equals(current) || !transition.event.equals(eventName)) {
                continue;
            }
            if (transition.guard != null && !transition.guard.allows()) {
                continue;
            }

            FlowStateConfig target = states.get(transition.target);
            if (onStateExit != null) {
                onStateExit.onState(current, eventName);
            }
            if (source.onExit != null) {
                source.onExit.onEvent(eventName);
            }
            if (transition.action != null) {
                transition.action.onEvent(eventName);
            }

            current = transition.target;
            if (onStateEntry != null) {
                onStateEntry.onState(current, eventName);
            }
            if (target.onEntry != null) {
                target.onEntry.onEvent(eventName);
            }
            if (onTransition != null) {
                onTransition.onTransition(source.name, current, eventName);
            }
            return true;
        }
        return false;
    }

    String currentState() {
        return current == null ? "" : current;
    }

    boolean isInState(String name) {
        return current != null && current.equals(name);
    }

    boolean isFinished() {
        FlowStateConfig state = states.get(current);
        return state != null && state.finalState;
    }

    List<String> activeStates() {
        if (current == null) {
            return Collections.emptyList();
        }
        return Collections.singletonList(current);
    }

    void stop() {
        try {
            if (onStopped != null) {
                onStopped.onStop();
            }
        } finally {
            current = null;
        }
    }

    private void validateTransitions() {
        Set<String> transitionKeys = new HashSet<String>();
        for (FlowTransitionConfig transition : transitions) {
            if (!states.containsKey(transition.source)) {
                throw new IllegalStateException("Unknown source state '" + transition.source + "'");
            }
            if (!states.containsKey(transition.target)) {
                throw new IllegalStateException("Unknown target state '" + transition.target + "'");
            }
            String key = transition.source + "\u0000" + transition.event;
            if (!transitionKeys.add(key)) {
                throw new IllegalStateException(
                    "Ambiguous event '" + transition.event + "' in state '" + transition.source + "'"
                );
            }
        }
    }

    private String findInitial() {
        String initial = null;
        for (FlowStateConfig state : states.values()) {
            if (!state.initial) {
                continue;
            }
            if (initial != null) {
                throw new IllegalStateException("Exactly one initial state required");
            }
            initial = state.name;
        }
        if (initial == null) {
            throw new IllegalStateException("Exactly one initial state required");
        }
        return initial;
    }
}
