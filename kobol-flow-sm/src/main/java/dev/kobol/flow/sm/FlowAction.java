package dev.kobol.flow.sm;

/** Action invoked for a transition or state lifecycle event. */
@FunctionalInterface
public interface FlowAction {
    void onEvent(String eventName);
}
