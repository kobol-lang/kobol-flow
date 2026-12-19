package org.kobol_lang.flow.jobs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.kobol_lang.flow.JobDefinition;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.jobrunr.jobs.mappers.JobMapper;
import org.jobrunr.scheduling.JobScheduler;
import org.jobrunr.server.BackgroundJobServer;
import org.jobrunr.server.BackgroundJobServerConfiguration;
import org.jobrunr.server.JobActivator;
import org.jobrunr.server.JobActivatorShutdownException;
import org.jobrunr.storage.InMemoryStorageProvider;
import org.jobrunr.utils.mapper.JsonMapper;
import org.jobrunr.utils.mapper.JsonMapperFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class JobRunrRuntimeTest {

    @Test
    void submitRunsHandler() throws Exception {
        InMemoryStorageProvider storage = new InMemoryStorageProvider();
        JsonMapper mapper = JsonMapperFactory.createJsonMapper();
        storage.setJobMapper(new JobMapper(mapper));
        JobScheduler scheduler = new JobScheduler(storage);
        BackgroundJobServer server = new BackgroundJobServer(
            storage,
            mapper,
            new JobActivator() {
                @Override
                public <T> T activateJob(Class<T> type) throws JobActivatorShutdownException {
                    return null;
                }
            },
            BackgroundJobServerConfiguration.usingStandardBackgroundJobServerConfiguration()
                .andPollIntervalInSeconds(1)
        );
        server.start();

        try {
            CountDownLatch latch = new CountDownLatch(1);
            AtomicReference<String> seenName = new AtomicReference<String>("");
            JobRunrRuntime runtime = JobRunrRuntime.create(scheduler);

            runtime.submit(new JobDefinition("smoke", context -> {
                seenName.set(context.getJobName());
                latch.countDown();
            }));

            assertTrue(latch.await(10, TimeUnit.SECONDS));
            assertEquals("smoke", seenName.get());
        } finally {
            server.stop();
            storage.close();
        }
    }

    @Test
    void scheduleRegistersRecurringJob() {
        InMemoryStorageProvider storage = new InMemoryStorageProvider();
        JsonMapper mapper = JsonMapperFactory.createJsonMapper();
        storage.setJobMapper(new JobMapper(mapper));
        JobRunrRuntime runtime = JobRunrRuntime.create(new JobScheduler(storage));

        runtime.schedule(new JobDefinition("nightly", context -> {
        }), " 0 0 * * * ");

        assertEquals(1, storage.getRecurringJobs().size());
        assertTrue(runtime.getDefinitionNames().contains("nightly"));
        storage.close();
    }

    @Test
    void rejectsMissingScheduler() {
        assertThrows(IllegalArgumentException.class, () -> new JobRunrRuntime(null));
    }

    @Test
    void rejectsMissingSchedule() {
        InMemoryStorageProvider storage = new InMemoryStorageProvider();
        JsonMapper mapper = JsonMapperFactory.createJsonMapper();
        storage.setJobMapper(new JobMapper(mapper));
        JobRunrRuntime runtime = JobRunrRuntime.create(new JobScheduler(storage));

        assertThrows(
            IllegalArgumentException.class,
            () -> runtime.schedule(new JobDefinition("nightly", context -> {
            }), " ")
        );
        storage.close();
    }

    @Test
    void handlerRegistrationIsExplicitAndCannotBeSilentlyReplaced() throws Exception {
        InMemoryStorageProvider storage = new InMemoryStorageProvider();
        JobRunrRuntime runtime = JobRunrRuntime.create(new JobScheduler(storage));
        AtomicReference<String> seen = new AtomicReference<String>("");

        try {
            runtime.registerHandler(new JobDefinition("worker-only", context -> {
                seen.set(context.getJobName());
            }));
            JobDispatcher.run("worker-only");

            assertEquals("worker-only", seen.get());
            assertThrows(
                IllegalStateException.class,
                () -> runtime.registerHandler(new JobDefinition("worker-only", context -> {
                }))
            );

            runtime.unregister("worker-only");
            runtime.registerHandler(new JobDefinition("worker-only", context -> {
            }));
        } finally {
            runtime.unregister("worker-only");
            storage.close();
        }
    }
}
