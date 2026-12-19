package org.kobol_lang.flow.sm;

/** Listener for a completed transition. */
@FunctionalInterface
public interface FlowTransitionListener {
    void onTransition(String source, String target, String eventName);
}
