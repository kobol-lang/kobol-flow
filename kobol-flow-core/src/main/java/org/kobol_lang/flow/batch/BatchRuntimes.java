package org.kobol_lang.flow.batch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ServiceLoader;

/** Discovers adapter-neutral batch runtimes through Java ServiceLoader. */
public final class BatchRuntimes {
    private static final ServiceLoader<BatchRuntime> RUNTIMES =
        ServiceLoader.load(BatchRuntime.class);

    private BatchRuntimes() {
    }

    public static List<String> ids() {
        List<String> ids = new ArrayList<String>();
        for (BatchRuntime runtime : RUNTIMES) {
            ids.add(providerId(runtime));
        }
        return Collections.unmodifiableList(ids);
    }

    public static BatchRuntime get(String id) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Batch adapter id is required");
        }
        String wanted = id.trim();
        for (BatchRuntime runtime : RUNTIMES) {
            String found = providerId(runtime);
            if (wanted.equals(found)) {
                return runtime;
            }
        }
        throw new IllegalArgumentException(
            "No BatchRuntime adapter found for id '" + wanted + "'. Available: " + ids()
        );
    }

    private static String providerId(BatchRuntime runtime) {
        String id = runtime.id();
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalStateException("BatchRuntime provider returned an empty id");
        }
        return id.trim();
    }
}
