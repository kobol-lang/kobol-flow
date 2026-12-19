package org.kobol_lang.flow.batch;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Process-local execution store. State is lost when the JVM exits. */
public final class InMemoryBatchExecutionStore implements BatchExecutionStore {
    private final ConcurrentMap<String, BatchExecutionState> states =
        new ConcurrentHashMap<String, BatchExecutionState>();
    private final Set<String> stops =
        Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    @Override
    public BatchExecutionState load(String executionId) {
        return states.get(require(executionId));
    }

    @Override
    public void save(BatchExecutionState state) {
        if (state == null) {
            throw new IllegalArgumentException("Execution state is required");
        }
        states.put(state.getExecutionId(), state);
    }

    @Override
    public void delete(String executionId) {
        states.remove(require(executionId));
    }

    @Override
    public void requestStop(String executionId) {
        stops.add(require(executionId));
    }

    @Override
    public boolean isStopRequested(String executionId) {
        return stops.contains(require(executionId));
    }

    @Override
    public void clearStop(String executionId) {
        stops.remove(require(executionId));
    }

    private static String require(String executionId) {
        return BatchContext.require(executionId, "Execution id is required");
    }
}
