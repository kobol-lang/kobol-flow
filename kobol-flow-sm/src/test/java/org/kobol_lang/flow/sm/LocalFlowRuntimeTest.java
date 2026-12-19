package org.kobol_lang.flow.sm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.kobol_lang.flow.FlowBuilder;
import org.kobol_lang.flow.FlowDefinition;
import org.kobol_lang.flow.FlowRuntimes;
import org.kobol_lang.flow.FlowRuntime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class LocalFlowRuntimeTest {

    @Test
    void serviceLoaderFindsLocalRuntime() {
        FlowRuntime found = FlowRuntimes.flowRuntime(LocalFlowRuntime.ID);

        assertTrue(found instanceof LocalFlowRuntime);
        assertEquals("local", found.id());
        assertTrue(FlowRuntimes.flowRuntimeIds().contains("local"));
    }

    @Test
    void runsFlowDefinitionThroughContract() {
        FlowDefinition definition = FlowBuilder.named("Order")
            .initial("New")
            .state("Paid")
            .finalState("Done")
            .on("New", "Pay", "Paid")
            .on("Paid", "Ship", "Done")
            .build();
        LocalFlowRuntime runtime = LocalFlowRuntime.create();

        runtime.start(definition);

        assertEquals("New", runtime.currentState());
        assertEquals(Arrays.asList("New"), runtime.activeStates());
        assertTrue(runtime.send("Pay"));
        assertEquals("Paid", runtime.currentState());
        assertFalse(runtime.isFinished());
        assertTrue(runtime.send("Ship"));
        assertEquals("Done", runtime.currentState());
        assertTrue(runtime.isFinished());
        assertFalse(runtime.send("Ship"));
    }

    @Test
    void rejectsSendBeforeStart() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();

        assertThrows(IllegalStateException.class, () -> runtime.send("Go"));
    }

    @Test
    void rejectsStartTwice() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();
        runtime.addState("A", true);
        runtime.start();

        assertThrows(IllegalStateException.class, runtime::start);
    }

    @Test
    void runsGuardBeforeAction() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();
        AtomicBoolean allow = new AtomicBoolean(false);
        AtomicBoolean actionFired = new AtomicBoolean(false);
        runtime.addState("A", true);
        runtime.addState("B");
        runtime.addTransition("A", "B", "Go", () -> allow.get(), event -> actionFired.set(true));
        runtime.start();

        assertFalse(runtime.send("Go"));
        assertEquals("A", runtime.currentState());
        assertFalse(actionFired.get());

        allow.set(true);

        assertTrue(runtime.send("Go"));
        assertEquals("B", runtime.currentState());
        assertTrue(actionFired.get());
    }

    @Test
    void runsStateEntryAndExit() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();
        List<String> entered = new ArrayList<String>();
        List<String> exited = new ArrayList<String>();
        runtime.setOnStateEntry((state, event) -> entered.add(state + ":" + event));
        runtime.setOnStateExit((state, event) -> exited.add(state + ":" + event));
        runtime.addState(
            new FlowStateConfig(
                "A",
                true,
                false,
                event -> entered.add("configA:" + event),
                event -> exited.add("configA:" + event)
            )
        );
        runtime.addState(
            new FlowStateConfig("B", false, false, event -> entered.add("configB:" + event), null)
        );
        runtime.addTransition("A", "B", "Go");
        runtime.start();

        assertEquals(Arrays.asList("configA:", "A:"), entered);

        runtime.send("Go");

        assertEquals(Arrays.asList("configA:", "A:", "B:Go", "configB:Go"), entered);
        assertEquals(Arrays.asList("A:Go", "configA:Go"), exited);
    }

    @Test
    void runsLifecycleListeners() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();
        AtomicReference<String> started = new AtomicReference<String>("");
        AtomicBoolean stopped = new AtomicBoolean(false);
        List<String> transitions = new ArrayList<String>();
        runtime.setOnStarted(started::set);
        runtime.setOnStopped(() -> stopped.set(true));
        runtime.setOnTransition(
            (source, target, event) -> transitions.add(source + "-" + event + "->" + target)
        );
        runtime.addState("A", true);
        runtime.addState("B");
        runtime.addTransition("A", "B", "Go");
        runtime.start();

        assertEquals("A", started.get());

        runtime.send("Go");
        runtime.stop();

        assertEquals(Arrays.asList("A-Go->B"), transitions);
        assertTrue(stopped.get());
    }

    @Test
    void rejectsUnknownTransitionState() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();
        runtime.addState("A", true);
        runtime.addTransition("A", "Unknown", "Go");

        assertThrows(IllegalStateException.class, runtime::start);
    }

    @Test
    void rejectsMissingInitialState() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();
        runtime.addState("Only");

        assertThrows(IllegalStateException.class, runtime::start);
    }

    @Test
    void rejectsTwoInitialStates() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();
        runtime.addState("A", true);
        runtime.addState("B", true);

        assertThrows(IllegalStateException.class, runtime::start);
    }

    @Test
    void rejectsAmbiguousEventTransitions() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();
        runtime.addState("A", true);
        runtime.addState("B");
        runtime.addState("C");
        runtime.addTransition("A", "B", "Go");
        runtime.addTransition("A", "C", "Go");

        IllegalStateException failure = assertThrows(
            IllegalStateException.class,
            runtime::start
        );

        assertTrue(failure.getMessage().contains("Ambiguous event"));
    }

    @Test
    void stopCleansRuntimeWhenListenerFails() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();
        runtime.setOnStopped(() -> {
            throw new IllegalStateException("cleanup failed");
        });
        runtime.addState("A", true);
        runtime.start();

        assertThrows(IllegalStateException.class, runtime::stop);
        assertFalse(runtime.isRunning());
        assertEquals("", runtime.currentState());
        assertTrue(runtime.activeStates().isEmpty());
    }

    @Test
    void finalStateBlocksFurtherEvents() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();
        runtime.addState("Start", true);
        runtime.addState("Done", false, true);
        runtime.addTransition("Start", "Done", "Finish");
        runtime.start();

        assertFalse(runtime.isFinished());

        assertTrue(runtime.send("Finish"));

        assertTrue(runtime.isFinished());
        assertFalse(runtime.send("Finish"));
        assertEquals("Done", runtime.currentState());
    }

    @Test
    void stopClearsRuntimeAndAllowsRestart() {
        LocalFlowRuntime runtime = LocalFlowRuntime.create();
        runtime.addState("A", true);
        runtime.addState("B");
        runtime.addTransition("A", "B", "Go");
        runtime.start();
        runtime.send("Go");

        assertEquals("B", runtime.currentState());

        runtime.stop();

        assertFalse(runtime.isRunning());
        assertEquals("", runtime.currentState());
        assertTrue(runtime.activeStates().isEmpty());
        assertThrows(IllegalStateException.class, () -> runtime.send("Go"));

        runtime.addState("A", true);
        runtime.addState("B");
        runtime.addTransition("A", "B", "Go");
        runtime.start();

        assertEquals("A", runtime.currentState());
        assertTrue(runtime.send("Go"));
        assertEquals("B", runtime.currentState());
        runtime.stop();
    }
}
