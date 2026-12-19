package org.kobol_lang.flow.batch;

/**
 * Adapter-neutral chunk reader that resumes from a position captured after a committed
 * chunk.
 *
 * <p>{@link #open(BatchContext, String)} receives the last committed checkpoint
 * or {@code null} on the first run. {@link #checkpoint()} is called after the
 * writer accepts a chunk. The value is opaque to the runtime and is stored in
 * the execution state.
 */
public interface CheckpointedReader<T> extends ChunkReader<T> {
    /** Prepares the reader at the checkpoint, or at the start when it is null. */
    void open(BatchContext context, String checkpoint) throws Exception;

    /** Returns the current reader position for the next checkpoint. */
    String checkpoint() throws Exception;
}
