package org.kobol_lang.flow.jobs;

import org.kobol_lang.flow.JobDefinition;
import org.kobol_lang.flow.JobRuntime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.jobrunr.scheduling.JobScheduler;

/**
 * JobRunr-backed {@link JobRuntime}.
 *
 * <p>The caller supplies a configured {@link JobScheduler}. The adapter registers the
 * {@link JobDefinition#getHandler() handler} by name and stores only that name in JobRunr.
 * This adapter is not ServiceLoader-discoverable because it needs external storage and a
 * scheduler.</p>
 */
public final class JobRunrRuntime implements JobRuntime {
    /** Stable adapter id used by Kobol source. */
    public static final String ID = "jobrunr";

    private final JobScheduler scheduler;
    private final ConcurrentMap<String, JobDefinition> definitions =
        new ConcurrentHashMap<String, JobDefinition>();

    public JobRunrRuntime(JobScheduler scheduler) {
        if (scheduler == null) {
            throw new IllegalArgumentException("JobScheduler is required");
        }
        this.scheduler = scheduler;
    }

    public static JobRunrRuntime create(JobScheduler scheduler) {
        return new JobRunrRuntime(scheduler);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void submit(JobDefinition definition) {
        JobDefinition previous = definition == null
            ? null
            : definitions.get(definition.getName());
        String name = register(definition);
        try {
            scheduler.enqueue(() -> JobDispatcher.run(name));
        } catch (RuntimeException error) {
            if (previous == null) {
                unregister(name);
            }
            throw error;
        }
    }

    @Override
    public void schedule(JobDefinition definition, String schedule) {
        String requiredSchedule = requireSchedule(schedule);
        JobDefinition previous = definition == null
            ? null
            : definitions.get(definition.getName());
        String name = register(definition);
        try {
            scheduler.scheduleRecurrently(
                name,
                requiredSchedule,
                () -> JobDispatcher.run(name)
            );
        } catch (RuntimeException error) {
            if (previous == null) {
                unregister(name);
            }
            throw error;
        }
    }

    public JobScheduler getScheduler() {
        return scheduler;
    }

    public Set<String> getDefinitionNames() {
        return Collections.unmodifiableSet(new LinkedHashSet<String>(definitions.keySet()));
    }

    /** Registers a handler for jobs executed by a worker in this process. */
    public void registerHandler(JobDefinition definition) {
        register(definition);
    }

    public void unregister(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Job name is required");
        }
        String id = name.trim();
        definitions.remove(id);
        JobDispatcher.unregister(id);
    }

    private String register(JobDefinition definition) {
        if (definition == null) {
            throw new IllegalArgumentException("Job definition is required");
        }
        String name = definition.getName();
        JobDispatcher.register(name, definition.getHandler());
        definitions.put(name, definition);
        return name;
    }

    private static String requireSchedule(String schedule) {
        if (schedule == null || schedule.trim().isEmpty()) {
            throw new IllegalArgumentException("Schedule is required");
        }
        return schedule.trim();
    }
}
