package org.kobol_lang.flow.batch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Factory methods for dependency-free chunk readers. */
public final class ChunkReaders {
    private ChunkReaders() {
    }

    /**
     * Creates a restartable reader over a list. The checkpoint is the index of
     * the next item to read.
     */
    public static <T> CheckpointedReader<T> list(List<T> items) {
        if (items == null) {
            throw new IllegalArgumentException("Items are required");
        }
        final List<T> copy = Collections.unmodifiableList(new ArrayList<T>(items));
        return new CheckpointedReader<T>() {
            private int index;

            @Override
            public void open(BatchContext context, String checkpoint) {
                if (checkpoint == null) {
                    index = 0;
                    return;
                }
                try {
                    index = Integer.parseInt(checkpoint);
                } catch (NumberFormatException error) {
                    throw new IllegalArgumentException(
                        "Invalid list checkpoint '" + checkpoint + "'",
                        error
                    );
                }
                if (index < 0 || index > copy.size()) {
                    throw new IllegalArgumentException(
                        "List checkpoint out of range: " + checkpoint
                    );
                }
            }

            @Override
            public T read(BatchContext context) {
                return index < copy.size() ? copy.get(index++) : null;
            }

            @Override
            public String checkpoint() {
                return Integer.toString(index);
            }
        };
    }
}
