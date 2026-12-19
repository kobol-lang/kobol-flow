package org.kobol_lang.flow.sm;

/** Guard checked before a transition runs. */
@FunctionalInterface
public interface FlowGuard {
    boolean allows();
}
