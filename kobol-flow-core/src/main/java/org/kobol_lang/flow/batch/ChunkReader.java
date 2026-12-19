package org.kobol_lang.flow.batch;

/** Adapter-neutral reader for the next item, or {@code null} at end of input. */
@FunctionalInterface
public interface ChunkReader<T> {
    T read(BatchContext context) throws Exception;

    /** Releases reader-owned resources after one run attempt. */
    default void close() throws Exception {
    }
}
