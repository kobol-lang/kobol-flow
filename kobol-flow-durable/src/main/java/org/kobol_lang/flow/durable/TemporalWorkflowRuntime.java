package org.kobol_lang.flow.durable;

import org.kobol_lang.flow.WorkflowDefinition;
import org.kobol_lang.flow.WorkflowRuntime;
import io.temporal.api.common.v1.WorkflowExecution;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.WorkflowStub;
import java.util.Collections;
import java.util.UUID;

/**
 * Temporal-backed durable workflow adapter.
 *
 * <p>The client side only starts workflows and sends signals. A worker must
 * register the same {@link WorkflowDefinition} names through
 * {@link TemporalWorkflowWorker} before it processes tasks.</p>
 */
public final class TemporalWorkflowRuntime implements WorkflowRuntime {
    public static final String ADAPTER_ID = "temporal";

    private final WorkflowClient client;
    private final String taskQueue;

    public TemporalWorkflowRuntime(WorkflowClient client, String taskQueue) {
        if (client == null) {
            throw new IllegalArgumentException("WorkflowClient is required");
        }
        if (taskQueue == null || taskQueue.trim().isEmpty()) {
            throw new IllegalArgumentException("Task queue is required");
        }
        this.client = client;
        this.taskQueue = taskQueue.trim();
    }

    @Override
    public String id() {
        return ADAPTER_ID;
    }

    @Override
    public String start(WorkflowDefinition definition) {
        if (definition == null) {
            throw new IllegalArgumentException("Workflow definition is required");
        }

        WorkflowOptions options = WorkflowOptions.newBuilder()
            .setTaskQueue(taskQueue)
            .setWorkflowId(definition.getName() + "-" + UUID.randomUUID())
            .build();

        WorkflowStub stub = client.newUntypedWorkflowStub(definition.getName(), options);
        WorkflowExecution execution = stub.start(
            definition.getName(),
            definition.getInitialStep(),
            Collections.<String, String>emptyMap()
        );
        return execution.getWorkflowId();
    }

    @Override
    public String signal(String executionId, String event) {
        if (executionId == null || executionId.trim().isEmpty()) {
            throw new IllegalArgumentException("Execution id is required");
        }
        if (event == null || event.trim().isEmpty()) {
            throw new IllegalArgumentException("Signal event is required");
        }

        WorkflowStub stub = client.newUntypedWorkflowStub(executionId.trim());
        stub.signal(event.trim());
        return executionId;
    }
}
