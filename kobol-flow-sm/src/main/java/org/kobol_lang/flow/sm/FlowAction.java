package org.kobol_lang.flow.sm;

/** Action invoked for a transition or state lifecycle event. */
@FunctionalInterface
public interface FlowAction {
    void onEvent(String eventName);
}
