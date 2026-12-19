package org.kobol_lang.flow.batch;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Properties;

/**
 * File-backed execution store for restart across JVM runs.
 *
 * <p>Each execution id maps to one properties file. Files are replaced with an
 * atomic move when the file system supports it, so a reader never sees a
 * half-written state. Stop requests use a separate marker file.
 */
public final class FileBatchExecutionStore implements BatchExecutionStore {
    private static final String STATE_SUFFIX = ".batch";
    private static final String STOP_SUFFIX = ".stop";
    private static final String KEY_EXECUTION_ID = "executionId";
    private static final String KEY_JOB_NAME = "jobName";
    private static final String KEY_STATUS = "status";
    private static final String KEY_READ = "readCount";
    private static final String KEY_PROCESSED = "processedCount";
    private static final String KEY_WRITTEN = "writtenCount";
    private static final String KEY_SKIPPED = "skippedCount";
    private static final String KEY_FILTERED = "filteredCount";
    private static final String KEY_RETRIED = "retriedCount";
    private static final String KEY_CHUNKS = "chunkCount";
    private static final String KEY_CHECKPOINT = "checkpoint";
    private static final String KEY_UPDATED_AT = "updatedAt";

    private final Path directory;

    public FileBatchExecutionStore(Path directory) {
        if (directory == null) {
            throw new IllegalArgumentException("Store directory is required");
        }
        this.directory = directory.toAbsolutePath();
        try {
            Files.createDirectories(this.directory);
        } catch (IOException error) {
            throw new BatchException(
                "Cannot create batch store directory: " + this.directory,
                error
            );
        }
    }

    public Path getDirectory() {
        return directory;
    }

    @Override
    public BatchExecutionState load(String executionId) {
        Path file = statePath(executionId);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        Properties properties = new Properties();
        try (Reader reader = new InputStreamReader(
            Files.newInputStream(file),
            StandardCharsets.UTF_8
        )) {
            properties.load(reader);
        } catch (IOException error) {
            throw new BatchException("Cannot read batch state: " + file, error);
        }
        return readState(properties, executionId);
    }

    @Override
    public void save(BatchExecutionState state) {
        if (state == null) {
            throw new IllegalArgumentException("Execution state is required");
        }
        Path target = statePath(state.getExecutionId());
        Path temp = null;
        try {
            temp = Files.createTempFile(directory, "batch-", ".tmp");
            try (Writer writer = new OutputStreamWriter(
                Files.newOutputStream(
                    temp,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING
                ),
                StandardCharsets.UTF_8
            )) {
                writeState(state).store(writer, "Kobol batch execution state");
            }
            try {
                Files.move(
                    temp,
                    target,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                );
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException error) {
            throw new BatchException("Cannot write batch state: " + target, error);
        } finally {
            deleteQuietly(temp);
        }
    }

    @Override
    public void delete(String executionId) {
        try {
            Files.deleteIfExists(statePath(executionId));
        } catch (IOException error) {
            throw new BatchException("Cannot delete batch state for " + executionId, error);
        }
    }

    @Override
    public void requestStop(String executionId) {
        Path file = stopPath(executionId);
        try {
            Files.write(
                file,
                new byte[] {1},
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING
            );
        } catch (IOException error) {
            throw new BatchException("Cannot request batch stop for " + executionId, error);
        }
    }

    @Override
    public boolean isStopRequested(String executionId) {
        return Files.isRegularFile(stopPath(executionId));
    }

    @Override
    public void clearStop(String executionId) {
        try {
            Files.deleteIfExists(stopPath(executionId));
        } catch (IOException error) {
            throw new BatchException("Cannot clear batch stop for " + executionId, error);
        }
    }

    private Path statePath(String executionId) {
        return directory.resolve(hash(require(executionId)) + STATE_SUFFIX);
    }

    private Path stopPath(String executionId) {
        return directory.resolve(hash(require(executionId)) + STOP_SUFFIX);
    }

    private static Properties writeState(BatchExecutionState state) {
        Properties properties = new Properties();
        properties.setProperty(KEY_EXECUTION_ID, state.getExecutionId());
        properties.setProperty(KEY_JOB_NAME, state.getJobName());
        properties.setProperty(KEY_STATUS, state.getStatus().name());
        properties.setProperty(KEY_READ, Long.toString(state.getReadCount()));
        properties.setProperty(KEY_PROCESSED, Long.toString(state.getProcessedCount()));
        properties.setProperty(KEY_WRITTEN, Long.toString(state.getWrittenCount()));
        properties.setProperty(KEY_SKIPPED, Long.toString(state.getSkippedCount()));
        properties.setProperty(KEY_FILTERED, Long.toString(state.getFilteredCount()));
        properties.setProperty(KEY_RETRIED, Long.toString(state.getRetriedCount()));
        properties.setProperty(KEY_CHUNKS, Long.toString(state.getChunkCount()));
        properties.setProperty(KEY_UPDATED_AT, Long.toString(state.getUpdatedAt()));
        if (state.getCheckpoint() != null) {
            properties.setProperty(KEY_CHECKPOINT, state.getCheckpoint());
        }
        return properties;
    }

    private static BatchExecutionState readState(Properties properties, String executionId) {
        String storedId = required(properties, KEY_EXECUTION_ID, executionId);
        if (!executionId.equals(storedId)) {
            throw new BatchException(
                "Batch state for '" + executionId + "' contains id '" + storedId + "'",
                null
            );
        }
        BatchStatus status;
        try {
            status = BatchStatus.valueOf(required(properties, KEY_STATUS, executionId));
        } catch (IllegalArgumentException error) {
            throw new BatchException("Invalid batch status for " + executionId, error);
        }
        return BatchExecutionState.builder(storedId, required(properties, KEY_JOB_NAME, executionId))
            .status(status)
            .readCount(number(properties, KEY_READ, executionId))
            .processedCount(number(properties, KEY_PROCESSED, executionId))
            .writtenCount(number(properties, KEY_WRITTEN, executionId))
            .skippedCount(number(properties, KEY_SKIPPED, executionId))
            .filteredCount(number(properties, KEY_FILTERED, executionId))
            .retriedCount(number(properties, KEY_RETRIED, executionId))
            .chunkCount(number(properties, KEY_CHUNKS, executionId))
            .checkpoint(properties.getProperty(KEY_CHECKPOINT))
            .updatedAt(number(properties, KEY_UPDATED_AT, executionId))
            .build();
    }

    private static String required(Properties properties, String key, String executionId) {
        String value = properties.getProperty(key);
        if (value == null || value.isEmpty()) {
            throw new BatchException(
                "Batch state for " + executionId + " is missing '" + key + "'",
                null
            );
        }
        return value;
    }

    private static long number(Properties properties, String key, String executionId) {
        String value = required(properties, key, executionId);
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException error) {
            throw new BatchException(
                "Batch state for " + executionId + " has invalid '" + key + "': " + value,
                error
            );
        }
    }

    private static String require(String executionId) {
        return BatchContext.require(executionId, "Execution id is required");
    }

    private static String hash(String executionId) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(executionId.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte value : bytes) {
                hex.append(Character.forDigit((value >> 4) & 0x0F, 16));
                hex.append(Character.forDigit(value & 0x0F, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException error) {
            throw new BatchException("SHA-256 is not available", error);
        }
    }

    private static void deleteQuietly(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // A stale temp file is harmless; the next save uses a new name.
        }
    }
}
