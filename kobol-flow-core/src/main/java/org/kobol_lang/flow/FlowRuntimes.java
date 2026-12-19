package org.kobol_lang.flow;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ServiceLoader;

/** Discovers adapters through Java ServiceLoader. */
public final class FlowRuntimes {
    private static final ServiceLoader<FlowRuntime> FLOW_RUNTIMES = ServiceLoader.load(FlowRuntime.class);
    private static final ServiceLoader<JobRuntime> JOB_RUNTIMES = ServiceLoader.load(JobRuntime.class);
    private static final ServiceLoader<WorkflowRuntime> WORKFLOW_RUNTIMES = ServiceLoader.load(WorkflowRuntime.class);

    private FlowRuntimes() {
    }

    public static List<String> flowRuntimeIds() {
        return ids(FLOW_RUNTIMES);
    }

    public static FlowRuntime flowRuntime(String id) {
        return find(FLOW_RUNTIMES, id, "FlowRuntime");
    }

    public static List<String> jobRuntimeIds() {
        return ids(JOB_RUNTIMES);
    }

    public static JobRuntime jobRuntime(String id) {
        return find(JOB_RUNTIMES, id, "JobRuntime");
    }

    public static List<String> workflowRuntimeIds() {
        return ids(WORKFLOW_RUNTIMES);
    }

    public static WorkflowRuntime workflowRuntime(String id) {
        return find(WORKFLOW_RUNTIMES, id, "WorkflowRuntime");
    }

    private static <T extends AdapterRuntime> List<String> ids(ServiceLoader<T> loader) {
        List<String> result = new ArrayList<String>();
        for (T provider : loader) {
            result.add(providerId(provider, "runtime"));
        }
        return Collections.unmodifiableList(result);
    }

    private static <T extends AdapterRuntime> T find(ServiceLoader<T> loader, String id, String kind) {
        String wanted = TransitionDefinition.require(id, kind + " id is required");
        for (T provider : loader) {
            if (wanted.equals(providerId(provider, kind))) {
                return provider;
            }
        }
        throw new IllegalArgumentException("No " + kind + " registered for id '" + wanted + "'");
    }

    private static String providerId(AdapterRuntime provider, String kind) {
        String id = provider.id();
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalStateException(kind + " provider returned an empty id");
        }
        return id;
    }
}
