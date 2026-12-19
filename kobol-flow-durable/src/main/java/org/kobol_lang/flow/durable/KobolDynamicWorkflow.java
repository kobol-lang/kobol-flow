package org.kobol_lang.flow.durable;

import org.kobol_lang.flow.WorkflowDecision;
import io.temporal.activity.ActivityOptions;
import io.temporal.common.converter.EncodedValues;
import io.temporal.workflow.ActivityStub;
import io.temporal.workflow.DynamicSignalHandler;
import io.temporal.workflow.DynamicWorkflow;
import io.temporal.workflow.Workflow;
import io.temporal.workflow.WorkflowQueue;
import java.time.Duration;
import java.util.Collections;
import java.util.Map;

/**
 * Single Temporal workflow implementation that dispatches to registered Kobol
 * workflow definitions by name.
 *
 * <p>A handler returns an explicit next, wait, or finish decision. The signal
 * payload, when present, becomes the next step after a wait.</p>
 */
public final class KobolDynamicWorkflow implements DynamicWorkflow {
    static final String STEP_ACTIVITY = "KobolStep";

    @Override
    public Object execute(EncodedValues args) {
        if (args.getSize() < 2) {
            throw new IllegalArgumentException("Workflow arguments must include name and initial step");
        }

        final WorkflowQueue<SignalEvent> signals = Workflow.newWorkflowQueue(100);
        Workflow.registerListener(new SignalHandler(signals));

        String workflowName = args.get(0, String.class);
        String currentStep = args.get(1, String.class);
        Map<String, String> input = readInput(args);

        ActivityStub activity = Workflow.newUntypedActivityStub(
            ActivityOptions.newBuilder()
                .setStartToCloseTimeout(Duration.ofMinutes(1))
                .build()
        );

        String step = currentStep;
        while (step != null && !step.trim().isEmpty()) {
            String[] encoded = activity.execute(
                STEP_ACTIVITY,
                String[].class,
                workflowName,
                step,
                input
            );
            WorkflowDecision.Kind kind = readKind(encoded);
            String value = encoded.length > 1 ? encoded[1] : "";

            if (kind == WorkflowDecision.Kind.WAIT) {
                String expected = requireValue(value, "WAIT decision requires an event name");
                SignalEvent event = await(signals, expected);
                step = event.payload == null || event.payload.trim().isEmpty()
                    ? event.name
                    : event.payload;
            } else if (kind == WorkflowDecision.Kind.FINISH) {
                step = null;
            } else {
                step = requireValue(value, "NEXT decision requires a workflow step");
            }
        }

        return null;
    }

    private static WorkflowDecision.Kind readKind(String[] encoded) {
        if (encoded == null || encoded.length == 0
            || encoded[0] == null || encoded[0].trim().isEmpty()) {
            throw new IllegalArgumentException("Workflow activity returned an invalid decision");
        }
        try {
            return WorkflowDecision.Kind.valueOf(encoded[0].trim());
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException(
                "Workflow activity returned unknown decision '" + encoded[0] + "'",
                error
            );
        }
    }

    private static String requireValue(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> readInput(EncodedValues args) {
        if (args.getSize() < 3) {
            return Collections.emptyMap();
        }
        Map<String, String> input = args.get(2, Map.class);
        return input == null ? Collections.<String, String>emptyMap() : input;
    }

    private static SignalEvent await(WorkflowQueue<SignalEvent> signals, String expected) {
        while (true) {
            Workflow.await(() -> signals.peek() != null);
            SignalEvent event = signals.poll();
            if (event != null && expected.equals(event.name)) {
                return event;
            }
        }
    }

    private static final class SignalHandler implements DynamicSignalHandler {
        private final WorkflowQueue<SignalEvent> signals;

        private SignalHandler(WorkflowQueue<SignalEvent> signals) {
            this.signals = signals;
        }

        @Override
        public void handle(String signalName, EncodedValues args) {
            String payload = args.getSize() > 0 ? args.get(0, String.class) : null;
            signals.put(new SignalEvent(signalName, payload));
        }
    }

    private static final class SignalEvent {
        private final String name;
        private final String payload;

        private SignalEvent(String name, String payload) {
            this.name = name;
            this.payload = payload;
        }
    }
}
