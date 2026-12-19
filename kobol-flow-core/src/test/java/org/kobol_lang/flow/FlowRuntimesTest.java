package org.kobol_lang.flow;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FlowRuntimesTest {

    @Test
    void missingFlowRuntimeHasClearError() {
        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class,
            () -> FlowRuntimes.flowRuntime("missing-flow-adapter")
        );

        assertTrue(error.getMessage().contains("FlowRuntime"));
        assertTrue(error.getMessage().contains("missing-flow-adapter"));
    }

    @Test
    void missingJobRuntimeHasClearError() {
        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class,
            () -> FlowRuntimes.jobRuntime("missing-job-adapter")
        );

        assertTrue(error.getMessage().contains("JobRuntime"));
    }

    @Test
    void missingWorkflowRuntimeHasClearError() {
        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class,
            () -> FlowRuntimes.workflowRuntime("missing-workflow-adapter")
        );

        assertNotNull(error.getMessage());
        assertTrue(error.getMessage().contains("WorkflowRuntime"));
    }

    @Test
    void emptyIdRejected() {
        assertThrows(IllegalArgumentException.class, () -> FlowRuntimes.flowRuntime(""));
    }
}
