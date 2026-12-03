package dev.kobol.flow.sm;

/** Listener for flow start. */
@FunctionalInterface
public interface FlowStartListener {
    void onStart(String initialState);
}
