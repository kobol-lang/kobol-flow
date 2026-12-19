package org.kobol_lang.flow;

import java.util.List;

/** Local or remote runtime for a Kobol flow. */
public interface FlowRuntime extends AdapterRuntime {
    void start(FlowDefinition definition);

    boolean send(String event);

    String currentState();

    boolean isFinished();

    List<String> activeStates();

    void stop();
}
