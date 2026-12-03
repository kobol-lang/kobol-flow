package dev.kobol.flow.sm;

/** Guard checked before a transition runs. */
@FunctionalInterface
public interface FlowGuard {
    boolean allows();
}
