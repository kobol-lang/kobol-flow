package org.kobol_lang.flow;

/** Common contract for replaceable runtime adapters. */
public interface AdapterRuntime {
    /** Stable adapter id used by Kobol source. */
    String id();
}
