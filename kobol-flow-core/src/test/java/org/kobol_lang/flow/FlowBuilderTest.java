package org.kobol_lang.flow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;
import org.junit.jupiter.api.Test;

class FlowBuilderTest {

    @Test
    void buildsFlowWithStatesAndTransitions() {
        FlowDefinition flow = FlowBuilder.named("Order")
            .initial("New")
            .state("Paid")
            .on("New", "Pay", "Paid")
            .build();

        assertEquals("Order", flow.getName());
        assertEquals("New", flow.getInitialState());
        assertEquals(2, flow.getStates().size());
        assertEquals(1, flow.getTransitions().size());
        assertEquals("Pay", flow.getTransitions().get(0).getEvent());
    }

    @Test
    void buildsFlowWithFinalState() {
        FlowDefinition flow = FlowBuilder.named("Order")
            .initial("New")
            .state("Paid")
            .finalState("Done")
            .on("Paid", "Ship", "Done")
            .build();

        assertEquals(1, flow.getFinalStates().size());
        assertEquals("Done", flow.getFinalStates().get(0));
    }

    @Test
    void rejectsFinalInitialState() {
        assertThrows(
            IllegalArgumentException.class,
            () -> FlowBuilder.named("Order").initial("New").finalState("New").build()
        );
    }

    @Test
    void rejectsMissingInitialState() {
        assertThrows(IllegalStateException.class, () -> FlowBuilder.named("Order").state("New").build());
    }

    @Test
    void rejectsUndeclaredInitialState() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new FlowDefinition(
                "Order",
                "Paid",
                Collections.singletonList("New"),
                Collections.emptyList()
            )
        );
    }

    @Test
    void rejectsDuplicateEventOnSameState() {
        FlowBuilder builder = FlowBuilder.named("Order")
            .initial("New")
            .state("Paid")
            .on("New", "Pay", "Paid")
            .on("New", "Pay", "Paid");

        assertThrows(IllegalArgumentException.class, builder::build);
    }
}
