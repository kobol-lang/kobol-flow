package org.kobol_lang.flow.batch;

import java.util.List;

/** Adapter-neutral writer for one committed chunk. */
@FunctionalInterface
public interface ChunkWriter<T> {
    void write(List<T> items, BatchContext context) throws Exception;
}
