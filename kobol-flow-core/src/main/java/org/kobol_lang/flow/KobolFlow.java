package org.kobol_lang.flow;

import org.kobol_lang.flow.batch.BatchJob;
import org.kobol_lang.flow.batch.BatchRuntime;
import org.kobol_lang.flow.batch.BatchRuntimes;
import org.kobol_lang.flow.batch.ChunkProcessor;
import org.kobol_lang.flow.batch.ChunkReader;
import org.kobol_lang.flow.batch.ChunkWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Single entry point for the common Kobol flow verbs.
 *
 * <p>It keeps the English shape short: build a flow, look up an adapter,
 * define a job, define a workflow. Adapter implementations stay behind the
 * {@code org.kobol_lang.flow.*} contracts.</p>
 */
public final class KobolFlow {
    private KobolFlow() {
    }

    /** Start a flow definition with {@code DEFINE FLOW}. */
    public static FlowBuilder defineFlow(String name) {
        return FlowBuilder.named(name);
    }

    /** Alias for {@link #defineFlow(String)}. */
    public static FlowBuilder flow(String name) {
        return defineFlow(name);
    }

    /** Look up a local flow adapter by id. */
    public static FlowRuntime flowRuntime(String id) {
        return FlowRuntimes.flowRuntime(id);
    }

    /** Look up a background-job adapter by id. */
    public static JobRuntime jobRuntime(String id) {
        return FlowRuntimes.jobRuntime(id);
    }

    /** Look up a durable-workflow adapter by id. */
    public static WorkflowRuntime workflowRuntime(String id) {
        return FlowRuntimes.workflowRuntime(id);
    }

    /** Look up a chunk-batch adapter by id. */
    public static BatchRuntime batchRuntime(String id) {
        return BatchRuntimes.get(id);
    }

    /** Define a chunk-batch job. */
    public static <T> BatchJob<T> batch(
        String name,
        int chunkSize,
        ChunkReader<T> reader,
        ChunkProcessor<T> processor,
        ChunkWriter<T> writer
    ) {
        return new BatchJob<T>(name, chunkSize, reader, processor, writer);
    }

    /** Define a background job with {@code DEFINE JOB}. */
    public static JobDefinition job(String name, JobHandler handler) {
        return new JobDefinition(name, handler);
    }

    /** Define a durable workflow. */
    public static WorkflowDefinition workflow(
        String name,
        String initialStep,
        WorkflowHandler handler
    ) {
        return new WorkflowDefinition(name, initialStep, handler);
    }

    /** All adapter ids, grouped by contract. Useful for diagnostics. */
    public static List<String> adapterIds() {
        List<String> ids = new ArrayList<String>();
        ids.addAll(FlowRuntimes.flowRuntimeIds());
        ids.addAll(FlowRuntimes.jobRuntimeIds());
        ids.addAll(FlowRuntimes.workflowRuntimeIds());
        ids.addAll(BatchRuntimes.ids());
        return Collections.unmodifiableList(ids);
    }
}
