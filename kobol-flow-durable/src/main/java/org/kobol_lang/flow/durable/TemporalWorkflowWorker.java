package org.kobol_lang.flow.durable;

import org.kobol_lang.flow.WorkflowDefinition;
import io.temporal.client.WorkflowClient;
import io.temporal.worker.Worker;
import io.temporal.worker.WorkerFactory;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Owns the Temporal worker, dynamic workflow registration, and the in-process
 * definition registry used by step activities.
 *
 * <p>Register every workflow definition before the worker processes tasks for
 * it. The registry is local to the worker process.</p>
 */
public final class TemporalWorkflowWorker implements AutoCloseable {
    private final WorkerFactory factory;
    private final Map<String, WorkflowDefinition> definitions =
        new ConcurrentHashMap<String, WorkflowDefinition>();
    private boolean started;
    private boolean stopped;

    public TemporalWorkflowWorker(WorkflowClient client, String taskQueue) {
        if (client == null) {
            throw new IllegalArgumentException("WorkflowClient is required");
        }
        if (taskQueue == null || taskQueue.trim().isEmpty()) {
            throw new IllegalArgumentException("Task queue is required");
        }

        this.factory = WorkerFactory.newInstance(client);
        Worker worker = factory.newWorker(taskQueue.trim());
        worker.registerWorkflowImplementationTypes(KobolDynamicWorkflow.class);
        worker.registerActivitiesImplementations(new KobolStepActivityImpl(definitions));
    }

    public synchronized void register(WorkflowDefinition definition) {
        if (definition == null) {
            throw new IllegalArgumentException("Workflow definition is required");
        }
        if (started || stopped) {
            throw new IllegalStateException("Worker definitions must be registered before start");
        }
        WorkflowDefinition existing = definitions.putIfAbsent(definition.getName(), definition);
        if (existing != null && existing != definition) {
            throw new IllegalStateException(
                "Workflow definition already registered for '" + definition.getName() + "'"
            );
        }
    }

    public synchronized void start() {
        if (started) {
            throw new IllegalStateException("Temporal worker already started");
        }
        if (stopped) {
            throw new IllegalStateException("Temporal worker already stopped");
        }
        if (definitions.isEmpty()) {
            throw new IllegalStateException("At least one workflow definition is required");
        }
        factory.start();
        started = true;
    }

    public synchronized void stop() {
        if (stopped) {
            return;
        }
        factory.shutdown();
        stopped = true;
    }

    public Set<String> definitionNames() {
        return Collections.unmodifiableSet(new LinkedHashSet<String>(definitions.keySet()));
    }

    @Override
    public void close() {
        stop();
    }
}
