package org.kobol_lang.flow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.kobol_lang.flow.batch.BatchJob;
import org.junit.jupiter.api.Test;

class KobolFlowTest {

    @Test
    void exposesShortVerbEntryPoints() {
        FlowDefinition order = KobolFlow.flow("Order")
            .initial("New")
            .finalState("Done")
            .on("New", "Ship", "Done")
            .build();

        assertEquals("Order", order.getName());

        JobDefinition job = KobolFlow.job("nightly", context -> {
        });
        assertEquals("nightly", job.getName());

        WorkflowDefinition workflow = KobolFlow.workflow(
            "Order",
            "New",
            (context, step) -> WorkflowDecision.finish()
        );
        assertNotNull(workflow.getHandler());

        BatchJob<Integer> batch = KobolFlow.batch(
            "Numbers",
            2,
            context -> null,
            (item, context) -> item,
            (items, context) -> {
            }
        );
        assertEquals("Numbers", batch.getName());
    }

    @Test
    void adapterIdsAreReadable() {
        assertNotNull(KobolFlow.adapterIds());
    }
}
