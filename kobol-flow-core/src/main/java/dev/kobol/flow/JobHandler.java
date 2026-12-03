package dev.kobol.flow;

/** Unit of work executed by a job adapter. */
@FunctionalInterface
public interface JobHandler {
    void execute(JobContext context) throws Exception;
}
