package org.kobol_lang.flow.durable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.kobol_lang.flow.WorkflowDefinition;
import org.kobol_lang.flow.WorkflowDecision;
import io.temporal.client.WorkflowStub;
import io.temporal.testing.TestWorkflowEnvironment;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(60)
class TemporalWorkflowRuntimeTest {

    @Test
    void startRunsRegisteredSteps() {
        TestWorkflowEnvironment environment = TestWorkflowEnvironment.newInstance();
        TemporalWorkflowWorker worker = new TemporalWorkflowWorker(
            environment.getWorkflowClient(),
            "kobol-test"
        );
        try {
            AtomicReference<String> seen = new AtomicReference<String>("");
            WorkflowDefinition definition = new WorkflowDefinition(
                "Order",
                "New",
                (context, step) -> {
                    seen.set(step);
                    return "New".equals(step)
                        ? WorkflowDecision.next("Paid")
                        : WorkflowDecision.finish();
                }
            );
            worker.register(definition);
            assertThrows(
                IllegalStateException.class,
                () -> worker.register(new WorkflowDefinition(
                    "Order",
                    "Other",
                    (context, step) -> WorkflowDecision.finish()
                ))
            );
            environment.start();
            worker.start();
            assertThrows(
                IllegalStateException.class,
                () -> worker.register(new WorkflowDefinition(
                    "Late",
                    "New",
                    (context, step) -> WorkflowDecision.finish()
                ))
            );

            TemporalWorkflowRuntime runtime = new TemporalWorkflowRuntime(
                environment.getWorkflowClient(),
                "kobol-test"
            );
            String executionId = runtime.start(definition);

            WorkflowStub stub = environment.getWorkflowClient()
                .newUntypedWorkflowStub(executionId);
            stub.getResult(String.class);

            assertEquals("Paid", seen.get());
            assertTrue(worker.definitionNames().contains("Order"));
        } finally {
            worker.close();
            environment.close();
        }
    }

    @Test
    void signalResumesAwaitStep() {
        TestWorkflowEnvironment environment = TestWorkflowEnvironment.newInstance();
        TemporalWorkflowWorker worker = new TemporalWorkflowWorker(
            environment.getWorkflowClient(),
            "kobol-await"
        );
        try {
            WorkflowDefinition definition = new WorkflowDefinition(
                "Waiter",
                "New",
                (context, step) -> "New".equals(step)
                    ? WorkflowDecision.waitFor("Packed")
                    : WorkflowDecision.finish()
            );
            worker.register(definition);
            environment.start();
            worker.start();

            TemporalWorkflowRuntime runtime = new TemporalWorkflowRuntime(
                environment.getWorkflowClient(),
                "kobol-await"
            );
            String executionId = runtime.start(definition);
            assertEquals(executionId, runtime.signal(executionId, "Packed"));

            WorkflowStub stub = environment.getWorkflowClient()
                .newUntypedWorkflowStub(executionId);
            stub.getResult(String.class);
        } finally {
            worker.close();
            environment.close();
        }
    }

    @Test
    void rejectsMissingClientAndQueue() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new TemporalWorkflowRuntime(null, "queue")
        );

        TestWorkflowEnvironment environment = TestWorkflowEnvironment.newInstance();
        try {
            assertThrows(
                IllegalArgumentException.class,
                () -> new TemporalWorkflowRuntime(environment.getWorkflowClient(), " ")
            );
        } finally {
            environment.close();
        }
    }

    @Test
    void rejectsStartingWorkerWithoutDefinitions() {
        TestWorkflowEnvironment environment = TestWorkflowEnvironment.newInstance();
        TemporalWorkflowWorker worker = new TemporalWorkflowWorker(
            environment.getWorkflowClient(),
            "empty"
        );
        try {
            assertThrows(IllegalStateException.class, worker::start);
        } finally {
            worker.close();
            environment.close();
        }
    }
}
