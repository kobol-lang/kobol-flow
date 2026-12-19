package org.kobol_lang.flow.durable;

import org.kobol_lang.flow.WorkflowContext;
import org.kobol_lang.flow.WorkflowDecision;
import org.kobol_lang.flow.WorkflowDefinition;
import io.temporal.activity.Activity;
import io.temporal.activity.DynamicActivity;
import io.temporal.common.converter.EncodedValues;
import java.util.Collections;
import java.util.Map;

/**
 * Temporal activity that executes one step of a registered workflow
 * definition.
 */
public final class KobolStepActivityImpl implements DynamicActivity {
    private final Map<String, WorkflowDefinition> definitions;

    public KobolStepActivityImpl(Map<String, WorkflowDefinition> definitions) {
        if (definitions == null) {
            throw new IllegalArgumentException("Workflow definition registry is required");
        }
        this.definitions = definitions;
    }

    @Override
    public Object execute(EncodedValues args) {
        String workflowName = args.get(0, String.class);
        String step = args.get(1, String.class);
        Map<String, String> input = readInput(args);

        WorkflowDefinition definition = definitions.get(workflowName);
        if (definition == null) {
            throw new IllegalStateException("No workflow definition registered for '" + workflowName + "'");
        }

        String executionId = Activity.getExecutionContext().getInfo().getWorkflowId();
        try {
            WorkflowDecision decision = definition.getHandler().execute(
                new WorkflowContext(workflowName, executionId, input),
                step
            );
            if (decision == null) {
                throw new IllegalStateException(
                    "Workflow handler must return a WorkflowDecision: "
                        + workflowName + "/" + step
                );
            }
            return new String[] {
                decision.getKind().name(),
                decision.getValue()
            };
        } catch (RuntimeException error) {
            throw error;
        } catch (Exception error) {
            throw new IllegalStateException(
                "Workflow step failed: " + workflowName + "/" + step,
                error
            );
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> readInput(EncodedValues args) {
        if (args.getSize() < 3) {
            return Collections.emptyMap();
        }
        Map<String, String> input = args.get(2, Map.class);
        return input == null ? Collections.<String, String>emptyMap() : input;
    }
}
