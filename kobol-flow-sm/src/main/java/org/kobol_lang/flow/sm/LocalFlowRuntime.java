package org.kobol_lang.flow.sm;

import org.kobol_lang.flow.FlowDefinition;
import org.kobol_lang.flow.FlowRuntime;
import org.kobol_lang.flow.TransitionDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Local in-process {@link FlowRuntime}.
 *
 * <p>Accepts target-neutral {@link FlowDefinition} values or richer local configs with guards and actions.
 * All public methods are synchronized. Listeners are captured by start; change them before start.
 * Emits Java 8 bytecode and needs no dependency beyond {@code kobol-flow-core}.</p>
 */
public final class LocalFlowRuntime implements FlowRuntime {
    /** Stable adapter id used by Kobol source. */
    public static final String ID = "local";

    private final Object lock = new Object();
    private final Map<String, FlowStateConfig> states = new LinkedHashMap<String, FlowStateConfig>();
    private final List<FlowTransitionConfig> transitions = new ArrayList<FlowTransitionConfig>();

    private FlowStartListener onStarted;
    private FlowStopListener onStopped;
    private FlowTransitionListener onTransition;
    private FlowStateListener onStateEntry;
    private FlowStateListener onStateExit;
    private LocalFlowEngine engine;

    public static LocalFlowRuntime create() {
        return new LocalFlowRuntime();
    }

    @Override
    public String id() {
        return ID;
    }

    public FlowStartListener getOnStarted() {
        synchronized (lock) {
            return onStarted;
        }
    }

    public void setOnStarted(FlowStartListener listener) {
        synchronized (lock) {
            onStarted = listener;
        }
    }

    public FlowStopListener getOnStopped() {
        synchronized (lock) {
            return onStopped;
        }
    }

    public void setOnStopped(FlowStopListener listener) {
        synchronized (lock) {
            onStopped = listener;
        }
    }

    public FlowTransitionListener getOnTransition() {
        synchronized (lock) {
            return onTransition;
        }
    }

    public void setOnTransition(FlowTransitionListener listener) {
        synchronized (lock) {
            onTransition = listener;
        }
    }

    public FlowStateListener getOnStateEntry() {
        synchronized (lock) {
            return onStateEntry;
        }
    }

    public void setOnStateEntry(FlowStateListener listener) {
        synchronized (lock) {
            onStateEntry = listener;
        }
    }

    public FlowStateListener getOnStateExit() {
        synchronized (lock) {
            return onStateExit;
        }
    }

    public void setOnStateExit(FlowStateListener listener) {
        synchronized (lock) {
            onStateExit = listener;
        }
    }

    public void addState(String name) {
        addState(new FlowStateConfig(name));
    }

    public void addState(String name, boolean initial) {
        addState(new FlowStateConfig(name, initial));
    }

    public void addState(String name, boolean initial, boolean finalState) {
        addState(new FlowStateConfig(name, initial, finalState));
    }

    public void addState(FlowStateConfig config) {
        synchronized (lock) {
            ensureNotRunning();
            if (config == null) {
                throw new IllegalArgumentException("State config is required");
            }
            if (states.containsKey(config.name)) {
                throw new IllegalStateException("Duplicate state '" + config.name + "'");
            }
            states.put(config.name, config);
        }
    }

    public void addTransition(String source, String target, String event) {
        addTransition(new FlowTransitionConfig(source, target, event));
    }

    public void addTransition(
        String source,
        String target,
        String event,
        FlowGuard guard,
        FlowAction action
    ) {
        addTransition(new FlowTransitionConfig(source, target, event, guard, action));
    }

    public void addTransition(FlowTransitionConfig config) {
        synchronized (lock) {
            ensureNotRunning();
            if (config == null) {
                throw new IllegalArgumentException("Transition config is required");
            }
            transitions.add(config);
        }
    }

    @Override
    public void start(FlowDefinition definition) {
        synchronized (lock) {
            ensureNotRunning();
            if (definition == null) {
                throw new IllegalArgumentException("Flow definition is required");
            }

            Map<String, FlowStateConfig> definitionStates =
                new LinkedHashMap<String, FlowStateConfig>();
            for (String name : definition.getStates()) {
                definitionStates.put(
                    name,
                    new FlowStateConfig(
                        name,
                        name.equals(definition.getInitialState()),
                        definition.getFinalStates().contains(name)
                    )
                );
            }

            List<FlowTransitionConfig> definitionTransitions =
                new ArrayList<FlowTransitionConfig>();
            for (TransitionDefinition transition : definition.getTransitions()) {
                definitionTransitions.add(
                    new FlowTransitionConfig(transition.getSource(), transition.getTarget(), transition.getEvent())
                );
            }

            engine = createEngine(definitionStates, definitionTransitions);
        }
    }

    /** Starts a flow built with {@code addState} and {@code addTransition}. */
    public void start() {
        synchronized (lock) {
            ensureNotRunning();
            if (states.isEmpty()) {
                throw new IllegalStateException("At least one state required");
            }
            engine = createEngine(states, transitions);
        }
    }

    @Override
    public boolean send(String event) {
        synchronized (lock) {
            requireStarted();
            return engine.processEvent(event == null ? "" : event);
        }
    }

    /** Alias for {@link #send(String)}. */
    public boolean processEvent(String event) {
        return send(event);
    }

    @Override
    public String currentState() {
        synchronized (lock) {
            return engine == null ? "" : engine.currentState();
        }
    }

    public boolean isInState(String name) {
        synchronized (lock) {
            return engine != null && engine.isInState(name);
        }
    }

    @Override
    public boolean isFinished() {
        synchronized (lock) {
            return engine != null && engine.isFinished();
        }
    }

    public boolean isRunning() {
        synchronized (lock) {
            return engine != null;
        }
    }

    @Override
    public List<String> activeStates() {
        synchronized (lock) {
            return engine == null ? Collections.<String>emptyList() : engine.activeStates();
        }
    }

    public String[] activeStatesArray() {
        List<String> active = activeStates();
        return active.toArray(new String[active.size()]);
    }

    @Override
    public void stop() {
        synchronized (lock) {
            try {
                if (engine != null) {
                    engine.stop();
                }
            } finally {
                engine = null;
                states.clear();
                transitions.clear();
            }
        }
    }

    private LocalFlowEngine createEngine(
        Map<String, FlowStateConfig> flowStates,
        List<FlowTransitionConfig> flowTransitions
    ) {
        return new LocalFlowEngine(
            flowStates,
            flowTransitions,
            onStarted,
            onStopped,
            onTransition,
            onStateEntry,
            onStateExit
        );
    }

    private void ensureNotRunning() {
        if (engine != null) {
            throw new IllegalStateException("StateMachine already started");
        }
    }

    private void requireStarted() {
        if (engine == null) {
            throw new IllegalStateException("StateMachine not started");
        }
    }
}
