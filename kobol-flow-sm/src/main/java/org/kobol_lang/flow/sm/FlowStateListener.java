package org.kobol_lang.flow.sm;

/** Listener for state entry and state exit. */
@FunctionalInterface
public interface FlowStateListener {
    void onState(String state, String eventName);
}
