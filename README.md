<p align="center">
  <a href="https://kobol-lang.org/">
    <img src="https://raw.githubusercontent.com/kobol-lang/kobol/main/assets/logo.svg" alt="Kobol logo" width="96">
    <br>
    <img src="https://raw.githubusercontent.com/kobol-lang/kobol/main/assets/wordmark.svg" alt="Kobol" width="240">
  </a>
</p>

# kobol-flow

**Official Kobol capability** — part of the [Kobol language](https://github.com/kobol-lang/kobol) and the [Kobol project](https://kobol-lang.org/).

English-first runtime contracts and optional adapters for Kobol projects. No Spring dependency.

This repository is a monorepo for Kobol runtime libraries. New Kobol libraries must enter
as independently versioned Gradle modules with explicit public contracts and no implicit
dependency on another implementation module.

## Kobol, not COBOL baggage

Kobol keeps English readability without importing COBOL failure modes.

- No paragraph fall-through or implicit `GO TO`.
- No ambient mutable records or hidden global working storage.
- No fixed-width data, implicit truncation, or implicit numeric coercion.
- No hidden file status, exception, retry, or transaction state.
- No JCL, XML, CDI, or vendor container requirement in core contracts.
- No workflow progress encoded in process-local memory unless durability is explicitly local.
- UTF-8, structured values, typed APIs, bounded retries, and explicit errors are required.
- Every engine exposes observable state and deterministic stop behavior.

English verbs are a facade over typed contracts. They never define execution semantics by convention.

## Strategy

One Kobol vocabulary. Optional adapters.

| Module | Job | Status |
| --- | --- | --- |
| `kobol-flow-core` | Contracts, definitions, service registry | Active |
| `kobol-flow-sm` | Local state machine, adapter id `local` | Active |
| `kobol-flow-jobs` | JobRunr background jobs, adapter id `jobrunr` | Active |
| `kobol-flow-batch` | Local chunk batch, adapter id `local-batch` | Active |
| `kobol-flow-durable` | Temporal durable workflows, adapter id `temporal` | Active |

Core stays Java 8 bytecode with no runtime dependencies. Adapters may add dependencies.
Implementation dependencies never leak into core.

## Module rules

1. Contracts and immutable definitions belong in `kobol-flow-core`.
2. Engines and vendor adapters belong in implementation modules.
3. Core must not depend on Spring, Kotlin runtime, JobRunr, Temporal, CDI, or Jakarta APIs.
4. Each module must pass bytecode, jar-content, and dependency gates.
5. Public behavior needs Java 8 tests; supported newer JVMs run the same suite.

## Compatibility rule

Use latest artifact compatible with target JVM.

| Artifact | JVM floor | Runs on |
| --- | --- | --- |
| `kobol-flow-core` | Java 8 | 8, 17, 21 |
| `kobol-flow-sm` | Java 8 | 8, 17, 21 |
| `kobol-flow-jobs` | Java 8 | 8, 17, 21 |
| `kobol-flow-batch` | Java 8 | 8, 17, 21 |
| `kobol-flow-durable` | Java 8 | 8, 17, 21 |

Gradle 9.5.1 runs build tooling on JDK 21. `options.release.set(8)` emits major 52. Tests run on Java 8, 17, and 21.

## Build

```powershell
.\gradlew.bat clean build verifyBytecode --console=plain
```

## Maven Central

Version `0.1.7` is published on Maven Central.
The core coordinate is
`org.kobol-lang.flow:kobol-flow-core:0.1.7`.
Release tags run `.github/workflows/publish-central.yml`.

`verifyBytecode` runs three gates per module: class major <= 52, jar entries free of Spring/Kotlin/`ru.nsk`/`module-info.class`, and runtime dependencies free of Spring/Kotlin/`ru.nsk`.

Publish the complete monorepo to the local Maven cache:

```powershell
.\gradlew.bat publishToMavenLocal
```

Kobol Gradle projects can then declare:

```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    implementation("org.kobol-lang.flow:kobol-flow-core:0.1.7")
    implementation("org.kobol-lang.flow:kobol-flow-sm:0.1.7")
    implementation("org.kobol-lang.flow:kobol-flow-batch:0.1.7")
}
```

Use native Kobol terms for established flow behavior. Keep `CALL` for adapter
construction, custom Java APIs, and one-off work:

```kobol
START FLOW "Order" USING flow-runtime
SEND EVENT "Pay" TO flow-runtime
START JOB "NightlyReport" USING job-runtime
SCHEDULE JOB "Cleanup" USING job-runtime EVERY "0 2 * * *"
WAIT FOR EVENT "Packed"
```

Native syntax is defined in [RFC 0001](docs/rfcs/0001-flow-syntax.md).
It keeps `AWAIT future INTO result` separate from `WAIT FOR EVENT`.

```kobol
PROGRAM Flowsmoke

IMPORT org.kobol_lang.flow.KobolFlow AS Flow
IMPORT org.kobol_lang.flow.FlowBuilder AS FlowBuilder
IMPORT org.kobol_lang.flow.FlowDefinition AS FlowDefinition

DATA:
  builder : FlowBuilder
  definition : FlowDefinition
  flow-name : TEXT

PROCEDURE Main:
  CALL Flow.flow WITH "Order" GIVING builder
  CALL builder.initial WITH "New" GIVING builder
  CALL builder.finalState WITH "Done" GIVING builder
  CALL builder.on WITH "New", "Finish", "Done" GIVING builder
  CALL builder.build GIVING definition
  CALL definition.getName GIVING flow-name
  DISPLAY flow-name
  STOP RUN
END-PROCEDURE
```

The example compiles and runs through Kobol Java 8 interop. Put the published
`kobol-flow-core` jar in the project's `lib/` directory when using a manual classpath.

Do not reuse existing `AWAIT future INTO result` syntax for durable events. Use
`WAIT FOR EVENT "Packed"` inside a `DEFINE DURABLE WORKFLOW` step.

## Verbs

Core contracts expose short verbs.

- `FlowBuilder`: `named`, `initial`, `state`, `finalState`, `on`, `build`
- `FlowRuntime`: `start`, `send`, `currentState`, `isFinished`, `activeStates`, `stop`
- `JobRuntime`: `submit`, `schedule`
- `WorkflowRuntime`: `start`, `signal`
- `BatchRuntime`: `run`
- `KobolFlow`: `defineFlow`, `flow`, `flowRuntime`, `jobRuntime`, `workflowRuntime`,
  `batchRuntime`, `job`, `workflow`, `batch`, `adapterIds`

Simple adapters register through Java `ServiceLoader`. Infrastructure-backed adapters use explicit constructors. Kobol source imports only contracts.

```java
FlowDefinition order = KobolFlow.flow("Order")
    .initial("New")
    .state("Paid")
    .finalState("Done")
    .on("New", "Pay", "Paid")
    .on("Paid", "Ship", "Done")
    .build();
```

## Local flow

```java
FlowRuntime runtime = FlowRuntimes.flowRuntime("local");
FlowDefinition order = FlowBuilder.named("Order")
    .initial("New")
    .state("Paid")
    .finalState("Done")
    .on("New", "Pay", "Paid")
    .on("Paid", "Ship", "Done")
    .build();

runtime.start(order);
runtime.send("Pay");
runtime.currentState(); // Paid
```

`LocalFlowRuntime` also accepts `FlowStateConfig` and `FlowTransitionConfig` for guards, actions, and state entry/exit hooks. Listeners are captured at `start`. Stop clears the runtime.

## Background jobs

`kobol-flow-jobs` wraps JobRunr. Pinned versions follow "latest compatible with target JVM":

| Artifact | Version | Why |
| --- | --- | --- |
| `org.jobrunr:jobrunr` | `9.0.5` | Last OSS line with Java 8 support |
| `com.fasterxml.jackson.core:jackson-databind` | `2.23.0` | Latest Jackson 2, Java 8 bytecode |
| `com.fasterxml.jackson.core:jackson-core` | `2.23.0` | Jackson databind dependency |
| `com.fasterxml.jackson.core:jackson-annotations` | `2.23` | Jackson databind dependency |
| `org.slf4j:slf4j-api` | `2.0.20` | Latest stable from JobRunr |
| `org.ow2.asm:asm` | `9.11.1` | Latest from JobRunr |
| `org.slf4j:slf4j-simple` | `2.0.20` | Optional SLF4J provider for logs |

```java
InMemoryStorageProvider storage = new InMemoryStorageProvider();
JsonMapper mapper = JsonMapperFactory.createJsonMapper();
storage.setJobMapper(new JobMapper(mapper));
JobScheduler scheduler = new JobScheduler(storage);
JobRunrRuntime jobs = JobRunrRuntime.create(scheduler);

jobs.submit(new JobDefinition("NightlyReport", context -> runReport(context)));
jobs.schedule(new JobDefinition("Cleanup", context -> runCleanup(context)), "0 2 * * *");
```

JobRunr stores only the job name. The handler stays in a process-wide registry, so register the same definitions before workers process jobs. `schedule` takes a cron expression. The adapter is not `ServiceLoader`-discoverable because it needs external storage and a scheduler.

## Chunk batch

`kobol-flow-batch` is a Java 8 chunk runner with adapter id `local-batch`. It has no Jakarta XML, no CDI, and no external storage. The Jakarta Batch / JSR-352 adapter stays deferred until a real deployment target exists.

```java
BatchJob<String> job = new BatchJob<String>(
    "ImportOrders",
    100,
    context -> nextLine(),
    (line, context) -> line.trim(),
    (lines, context) -> store(lines)
);

BatchResult result = new LocalBatchRuntime().run(job, null);
```

The runtime reads until the reader returns `null`, processes each item, writes each chunk once, and counts read, processed, and written items. A processor can return `null` to skip an item.

## Durable workflows

`kobol-flow-durable` wraps Temporal. Pinned version follows "latest compatible with target JVM":

| Artifact | Version | Why |
| --- | --- | --- |
| `io.temporal:temporal-sdk` | `1.41.1` | Latest release; base classes stay at Java 8 bytecode |
| `io.temporal:temporal-testing` | `1.41.1` | Test-scope in-memory worker and service |

```java
TemporalWorkflowWorker worker = new TemporalWorkflowWorker(client, "orders");
worker.register(KobolFlow.workflow("Order", "New", (context, step) ->
    "New".equals(step)
        ? WorkflowDecision.waitFor("Packed")
        : WorkflowDecision.finish()
));
worker.start();

TemporalWorkflowRuntime runtime = new TemporalWorkflowRuntime(client, "orders");
String executionId = runtime.start(definition);
runtime.signal(executionId, "Packed");
```

A handler returns `WorkflowDecision.next(...)`, `waitFor(...)`, or `finish()`.
The signal payload, when present, becomes the next step after a wait.
Register the same definitions in every worker process.
The adapter is not `ServiceLoader`-discoverable because it needs a Temporal client and task queue.

## Adapter dependencies

Gradle and the Kobol CLI resolve transitive dependencies. The `org.kobol_lang` plugin feeds each
source set's compile classpath to the Kobol interop resolver, so Gradle `implementation(...)`
declarations work for KBL calls.

For CLI projects, declare the adapter artifact in `kobol.toml`. The resolver follows Gradle
Module Metadata or Maven POM runtime dependencies, mediates duplicate coordinates, checks
the configured JVM target, verifies Gradle-published checksums, and records the full graph in
`kobol.lock`. Add `slf4j-simple` if you want JobRunr logs. Temporal remains better suited to
Gradle while its large graph is not covered by a production smoke.

JobRunr 9.0.5 ships one Java 11-only class and Java 17 multi-release entries. Java 8 ignores `META-INF/versions` and never loads the Java 11 class, so the Java 8 test run passes. Jackson 2.23.0 also ships multi-release entries above major 52; Java 8 uses only the base classes. Temporal's POM pulls Jackson 2.15.4; if both adapters share a classpath, Gradle selects the higher Jackson 2.23.0.
