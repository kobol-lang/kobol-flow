package org.kobol_lang.flow.jobs;

import org.kobol_lang.flow.JobContext;
import org.kobol_lang.flow.JobHandler;
import java.util.Collections;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Process-wide bridge between JobRunr job data and Kobol {@link JobHandler} instances.
 *
 * <p>JobRunr serializes only the job id. The handler stays in this registry and must be
 * registered in every process that executes the job.</p>
 */
public final class JobDispatcher {
    private static final ConcurrentMap<String, JobHandler> HANDLERS =
        new ConcurrentHashMap<String, JobHandler>();

    private JobDispatcher() {
    }

    static void register(String id, JobHandler handler) {
        JobHandler existing = HANDLERS.putIfAbsent(id, handler);
        if (existing != null && existing != handler) {
            throw new IllegalStateException("Job handler already registered for '" + id + "'");
        }
    }

    static void unregister(String id) {
        HANDLERS.remove(id);
    }

    /** JobRunr entry point. Do not rename without migrating stored jobs. */
    public static void run(String id) throws Exception {
        JobHandler handler = HANDLERS.get(id);
        if (handler == null) {
            throw new IllegalStateException("No job handler registered for '" + id + "'");
        }
        handler.execute(new JobContext(id, Collections.<String, String>emptyMap()));
    }
}
