package org.kobol_lang.flow;

/** Background-job adapter. Schedule string is adapter-specific. */
public interface JobRuntime extends AdapterRuntime {
    void submit(JobDefinition definition);

    void schedule(JobDefinition definition, String schedule);
}
