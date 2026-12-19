package org.kobol_lang.flow.batch;

/** Adapter-neutral transformation for one item. Return {@code null} to skip it. */
@FunctionalInterface
public interface ChunkProcessor<T> {
    T process(T item, BatchContext context) throws Exception;
}
