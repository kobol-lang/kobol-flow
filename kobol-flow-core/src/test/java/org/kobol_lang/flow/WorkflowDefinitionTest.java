package org.kobol_lang.flow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WorkflowDefinitionTest {

    @Test
    void storesInitialStepAndHandler() {
        WorkflowDefinition workflow = new WorkflowDefinition(
            "Order",
            "New",
            (context, step) -> WorkflowDecision.next("Done")
        );

        assertEquals("Order", workflow.getName());
        assertEquals("New", workflow.getInitialStep());
        assertNotNull(workflow.getHandler());
    }

    @Test
    void workflowContextCopiesInput() {
        Map<String, String> input = new HashMap<String, String>();
        input.put("orderId", "42");
        WorkflowContext context = new WorkflowContext("Order", "exec-1", input);

        input.put("orderId", "99");

        assertEquals("42", context.value("orderId", "none"));
        assertEquals("none", context.value("missing", "none"));
    }

    @Test
    void workflowDecisionsAreExplicit() {
        WorkflowDecision next = WorkflowDecision.next("Paid");
        WorkflowDecision wait = WorkflowDecision.waitFor("Packed");
        WorkflowDecision finish = WorkflowDecision.finish();

        assertEquals(WorkflowDecision.Kind.NEXT, next.getKind());
        assertEquals("Paid", next.getValue());
        assertEquals(WorkflowDecision.Kind.WAIT, wait.getKind());
        assertEquals("Packed", wait.getValue());
        assertEquals(WorkflowDecision.Kind.FINISH, finish.getKind());
        assertThrows(IllegalArgumentException.class, () -> WorkflowDecision.next(" "));
        assertThrows(IllegalArgumentException.class, () -> WorkflowDecision.waitFor(""));
    }

    @Test
    void rejectsBlankWorkflowName() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new WorkflowDefinition(
                "",
                "New",
                (context, step) -> WorkflowDecision.finish()
            )
        );
    }
}
