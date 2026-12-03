# RFC 0001: Native Kobol Flow Syntax

- Status: Accepted, flow, job, and durable wait statements implemented
- Target: Kobol 8, Kobol 17, and Kobol 21+
- Runtime floor: Java 8
- Implementation repositories: `kobol-compact`, then `kobol`
- Contract repository: `kobol-flow`
- Owners: language, compiler, runtime

## Decision

Kobol will add native English flow syntax without copying COBOL control-flow and memory
hazards.

Kobol will keep its existing future syntax:

```kobol
AWAIT future-variable INTO result-variable
```

Durable workflow events will use a distinct form:

```kobol
WAIT FOR EVENT "Packed"
```

Native syntax lowers to typed `kobol-flow` contracts. It does not embed JobRunr, Temporal,
Jakarta APIs, or Spring types in generated source.

## Goals

1. Give flows, jobs, and durable waits a short English syntax.
2. Resolve names and invalid transitions at compile time when possible.
3. Keep runtime selection explicit and adapter-neutral.
4. Preserve Java 8 bytecode for `kobol-flow`.
5. Bound parser, queue, string, and generated-state memory.

## Non-goals

1. Recreate paragraph fall-through, `ALTER`, computed `GO TO`, or shared working storage.
2. Add implicit background execution to ordinary procedures.
3. Add Spring, Jakarta Batch, XML job language, JCL, or a container requirement.
4. Make `AWAIT` valid for both futures and workflow events.
5. Hide local, remote, or durable execution behind one runtime guarantee.

## Syntax

### Flow declaration

```kobol
DEFINE FLOW "Order":
  INITIAL STATE "New"
  STATE "Packed"
  FINAL STATE "Done"

  ON "Pay" FROM "New" TO "Packed"
  ON "Ship" FROM "Packed" TO "Done"
END-FLOW
```

Grammar:

```ebnf
flow-declaration
    = "DEFINE" "FLOW" string-literal ":"
      flow-content+
      "END-FLOW"
    ;

flow-content
    = initial-state
    | state
    | final-state
    | transition
    ;

initial-state = "INITIAL" "STATE" string-literal ;
state         = "STATE" string-literal ;
final-state   = "FINAL" "STATE" string-literal ;
transition    = "ON" string-literal "FROM" string-literal "TO" string-literal ;
```

Flow names, state names, and event names are string literals in version 1. Expressions are
rejected to keep definitions deterministic and serializable.

There must be exactly one initial state. Every transition endpoint must name a declared state.
A flow rejects duplicate state names and duplicate `(source state, event)` pairs.

The grammar requires `END-FLOW`. It never uses indentation as the only declaration boundary.

### Start flow

A runtime instance requires an explicit start before `SEND`:

```kobol
START FLOW "Order" USING flow-runtime GIVING order-flow
```

Grammar:

```ebnf
start-flow
    = "START" "FLOW" string-literal "USING" expression
      ("GIVING" reference)?
    ;
```

`flow-runtime` must resolve to `FlowRuntime`. `order-flow` receives a `FlowRuntime` handle bound
to that definition.

Calling code must keep the runtime instance and definition in the same explicit lifetime.
The compiler must not create a process-global singleton.

### Send event

```kobol
SEND EVENT "Pay" TO order-flow GIVING transition-accepted
```

Grammar:

```ebnf
send-event
    = "SEND" "EVENT" expression "TO" expression
      ("GIVING" reference)?
    ;
```

The target must resolve to a `FlowRuntime`. The event expression must resolve to `TEXT`.
When `GIVING` is present, the target must resolve to `BOOLEAN`.

`SEND` returns `FALSE` for an unmatched event. It throws for an invalid runtime state or an
adapter failure. It never silently starts, resets, or stops a flow.

### Start job

```kobol
START JOB "NightlyReport" USING job-runtime
```

Grammar:

```ebnf
start-job
    = "START" "JOB" string-literal "USING" expression
    ;
```

The name must resolve to a `PROCEDURE` in the current module or an explicitly imported module.
The runtime must resolve to `JobRuntime`.

The compiler generates a `JobDefinition` and a `JobHandler`. The handler creates a fresh
`JobContext` for each execution. It does not capture mutable Kobol data.

### Schedule job

```kobol
SCHEDULE JOB "NightlyReport"
  USING job-runtime
  EVERY "0 2 * * *"
```

Grammar:

```ebnf
schedule-job
    = "SCHEDULE" "JOB" string-literal
      "USING" expression
      "EVERY" expression
    ;
```

The schedule expression must resolve to `TEXT`. Schedule syntax is adapter-specific in version 1.
The selected adapter validates it before registration.

The compiler does not silently register a second handler for an existing job id. Duplicate
registration fails with a named diagnostic.

### Durable event wait

```kobol
WAIT FOR EVENT "Packed"
```

Grammar:

```ebnf
wait-for-event = "WAIT" "FOR" "EVENT" expression ;
```

This statement is valid only inside a declared durable workflow handler. It lowers to
`WorkflowDecision.waitFor(event)`.

The workflow statement is an explicit suspension point. It is not valid in an ordinary
`PROCEDURE`, an async procedure, a job handler, a batch reader, or a state-machine action.

Version 1 permits `WAIT FOR EVENT` only inside a `DEFINE DURABLE WORKFLOW` step. Implementation
must reject this syntax outside that boundary rather than inventing ambient workflow state.

## AST

Add these top-level declarations to `Program`:

```kotlin
data class Program(
    // existing fields
    val flows: List<FlowDecl> = emptyList(),
)

data class FlowDecl(
    val name: String,
    val initialState: String?,
    val states: List<FlowStateDecl>,
    val transitions: List<FlowTransitionDecl>,
    val pos: SourcePosition,
)

data class FlowStateDecl(
    val name: String,
    val initial: Boolean,
    val final: Boolean,
    val pos: SourcePosition,
)

data class FlowTransitionDecl(
    val event: String,
    val source: String,
    val target: String,
    val pos: SourcePosition,
)
```

Add these statements:

```kotlin
data class StartFlowStatement(
    val flowName: String,
    val runtime: Expression,
    val giving: Reference?,
    override val pos: SourcePosition,
) : Statement()

data class SendEventStatement(
    val event: Expression,
    val target: Expression,
    val giving: Reference?,
    override val pos: SourcePosition,
) : Statement()

data class StartJobStatement(
    val procedureName: String,
    val runtime: Expression,
    override val pos: SourcePosition,
) : Statement()

data class ScheduleJobStatement(
    val procedureName: String,
    val runtime: Expression,
    val schedule: Expression,
    override val pos: SourcePosition,
) : Statement()

data class WaitForEventStatement(
    val event: Expression,
    override val pos: SourcePosition,
) : Statement()
```

AST nodes own immutable values and source positions. They do not own runtime handles, adapters,
threads, sockets, files, queues, or lambdas.

## Lexer and parser

Use dedicated tokens for block terminators and keep syntax words contextual where possible:

```text
FLOW
END_FLOW
```

The first parser slice may keep `FLOW` and `END-FLOW` contextual identifiers. This minimizes
identifier breakage while preserving unambiguous phrase dispatch.

Treat `EVENT`, `SCHEDULE`, `SEND`, `START`, `EVERY`, `INITIAL`, `STATE`, and `JOB` as contextual
words until a dedicated token becomes necessary.

`WAIT` already exists and remains a keyword. `AWAIT` remains separate.

At top level, `DEFINE FLOW` dispatches before the constant parser. `DEFINE TYPE` remains
unchanged. Other `DEFINE` forms retain their current behavior.

At statement level, dispatch uses the first two tokens:

```text
START FLOW
START JOB
SEND EVENT
SCHEDULE JOB
WAIT FOR EVENT
```

The parser reports a specific diagnostic when any required phrase is missing. It never accepts a
prefix as a different statement. A transition uses structured `TO`; Kobol does not add `GO TO`.

## Semantic checks

### Flows

- Exactly one `INITIAL STATE` exists.
- Every state name is unique.
- Every final state is declared once.
- Every source and target state exists.
- No state is both initial and final.
- No transition key `(source, event)` appears twice.
- `SEND EVENT` expression is `TEXT`.
- Flow runtime expressions resolve to `FlowRuntime`.
- `GIVING` for `SEND EVENT` resolves to `BOOLEAN`.

### Jobs

- Job name resolves to one procedure.
- The selected procedure takes no implicit mutable shared storage.
- Runtime expression resolves to `JobRuntime`.
- Schedule expression resolves to `TEXT`.
- A scheduled procedure cannot require a caller-only continuation or current stack frame.

### Durable waits

- `WAIT FOR EVENT` expression resolves to `TEXT`.
- The statement appears in a durable workflow handler.
- No mutable local is used after a wait unless the serialization model covers it.
- Waits cannot appear inside `TRY` finalizers or listener callbacks.

## Lowering

Flow declarations lower to calls on `FlowBuilder` and return immutable `FlowDefinition` values.

Statements lower as follows:

| Source | `kobol-flow` call |
| --- | --- |
| `START FLOW` | `FlowRuntime.start(definition)` |
| `SEND EVENT` | `FlowRuntime.send(event)` |
| `START JOB` | `JobRuntime.submit(definition)` |
| `SCHEDULE JOB` | `JobRuntime.schedule(definition, schedule)` |
| `WAIT FOR EVENT` | `WorkflowDecision.waitFor(event)` |

Code generation must keep runtime and adapter types behind the Java interop signature resolver.
Generated bytecode must not reference JobRunr or Temporal classes outside adapter modules.

Job handlers should reference a stable procedure symbol, not serialize a Java lambda body.
This avoids retaining the scheduling caller's stack, locals, or mutable data.

## Errors

Proposed diagnostic ranges:

| Range | Category |
| --- | --- |
| E240-E249 | Flow declaration |
| E250-E259 | Flow runtime |
| E260-E269 | Job declaration and runtime |
| E270-E279 | Durable workflow waits |

Examples:

```text
E240: Flow 'Order' has no initial state
E242: Unknown target state 'Packed' in flow 'Order'
E243: Duplicate event 'Pay' from state 'New' in flow 'Order'
E251: SEND EVENT target must be FlowRuntime
E260: START JOB procedure 'NightlyReport' was not found
E271: WAIT FOR EVENT is only valid in a durable workflow handler
```

Implementation status:

1. `DEFINE FLOW` parser and typed AST are present in `kobol-compact` and `kobol`.
2. E240-E243 semantic checks run in both compiler lines.
3. Flow declarations lower to immutable `FlowDefinition` fields in bytecode and Java source.
4. `START FLOW` lowers to `FlowRuntime.start(FlowDefinition)`.
5. `SEND EVENT` lowers to `FlowRuntime.send(String)`.
6. `START JOB` lowers to `JobRuntime.submit(JobDefinition)`.
7. `SCHEDULE JOB` lowers to `JobRuntime.schedule(JobDefinition, schedule)`.
8. `AWAIT future INTO result` remains unchanged and covered by regression tests.
9. `WAIT FOR EVENT` parses, validates its durable step boundary, and emits
   `WorkflowDecision.waitFor(String)` in both compiler lines.

Diagnostics must include the smallest relevant source span and never expose adapter secrets.

## Memory and concurrency safety

1. Flow AST stores one normalized copy of each state and transition.
2. Flow runtime definitions expose immutable lists.
3. Handler registration stores names and stable procedure references, not caller stacks.
4. Batch and job runtime maps must not retain completed execution-specific closures.
5. Durable event queues have a bounded capacity and a named overflow error.
6. A wait cannot capture mutable local storage by reference across process restarts.
7. Event, state, job, flow, and adapter identifiers have explicit UTF-8 byte limits.
8. Reader, writer, worker, and scheduler resources close deterministically.
9. Stop and failure paths must clear transient references.
10. Generated code must not use recursion for transitions, retries, or event draining.

Default version 1 parser limits:

| Item | Limit |
| --- | ---:|
| Name or event UTF-8 bytes | 256 |
| Schedule UTF-8 bytes | 1,024 |
| States per flow | 4,096 |
| Transitions per flow | 65,536 |
| Buffered durable events | 100 |

Limits produce compile or runtime diagnostics. They never truncate values.

## Compatibility

`AWAIT` remains unchanged for `FUTURE OF T`.

`WAIT`, `FOR`, and `EVENT` form a flow-specific statement only when all three tokens appear in
order. Other valid uses of `WAIT` remain available.

`DEFINE FLOW` dispatches before constants only when the second token is `FLOW`. Existing
`DEFINE name: TYPE = literal` syntax remains unchanged.

The initial release uses classpath-based Java interop and the published `kobol-flow` artifacts.
The CLI resolves Gradle Module Metadata or Maven POM runtime dependencies and records the
mediated graph in `kobol.lock`.

## Phased implementation

1. **Parser and AST — 120 min.** Add tokens, nodes, position tests, ambiguity tests, and parser errors.
2. **Semantic analysis — 150 min.** Add symbol resolution, type checks, limits, and diagnostics.
3. **Code generation — 240 min.** Add flow/job lowering and Java 8 bytecode tests.
4. **Main compiler parity — 180 min.** Port the same grammar and lowering into `kobol` for Java 21+.
5. **Durable waits — 180 min.** Add durable procedure boundary, typed decisions, and replay tests.

## Acceptance tests

1. Existing future `AWAIT` programs compile unchanged.
2. `WAIT FOR EVENT` fails in ordinary procedures.
3. Unknown states and duplicate transition keys fail during semantic analysis.
4. Generated compact flow emits Java 8 bytecode and runs on Java 8, 17, and 21.
5. Generated main flow emits the configured Java 21+ target and runs on that target.
6. Sending an unmatched event returns `FALSE` without mutating state.
7. Job startup and scheduling preserve one stable handler per job id.
8. Handler registration failure leaves no stale runtime entry.
9. Durable waits use typed `WorkflowDecision.waitFor` output.
10. All size limits fail with diagnostics and never truncate.
11. Full source analysis and transitions contain no recursive stack growth.

## Rejected alternatives

### Reuse `AWAIT`

Rejected. `AWAIT future INTO result` already has defined `FUTURE` semantics. Overloading the
same keyword would make parser recovery, type errors, and user intent ambiguous.

### Implicit global flow runtime

Rejected. A hidden runtime makes tests order-dependent, leaks definitions across programs, and
prevents clean adapter lifetime management.

### String command protocol for durable control

Rejected. Values such as `AWAIT:<event>` conflate ordinary workflow steps with control messages.
`WorkflowDecision` gives the parser, compiler, and runtime a closed type.

### COBOL-style paragraph and fall-through model

Rejected. Implicit control transfer obscures state, harms deterministic replay, and creates
untrackable lifetime ownership.

## Durable workflow declaration

Use an explicit top-level declaration:

```kobol
DEFINE DURABLE WORKFLOW "Order" VERSION "1":
  INPUT:
    order-id : TEXT

  INITIAL STEP "New"

  STEP "New":
    WAIT FOR EVENT "Packed"

  STEP "Packed":
    FINISH WORKFLOW
END-WORKFLOW
```

This form is the recommended boundary for durable semantics.

Grammar:

```ebnf
durable-workflow
    = "DEFINE" "DURABLE" "WORKFLOW" string-literal
      "VERSION" string-literal ":"
      durable-input?
      initial-step
      workflow-step+
      "END-WORKFLOW"
    ;

durable-input = "INPUT" ":" field-declaration+ ;
initial-step  = "INITIAL" "STEP" string-literal ;
workflow-step = "STEP" string-literal ":" workflow-statement+ ;
```

The compiler creates immutable serialized input and one deterministic decision per step.
`INITIAL STEP` selects the first handler step.

`WAIT FOR EVENT` returns `WorkflowDecision.waitFor(event)`.
`FINISH WORKFLOW` returns `WorkflowDecision.finish()`.
`MOVE TO STEP "name"` returns `WorkflowDecision.next(name)`.

The workflow declaration owns replay semantics:

1. A version change is explicit in source.
2. Runtime handles use the workflow version and definition name.
3. Every step decision is immutable and serializable.
4. No ambient mutable `DATA`, caller stack, or process-local value survives a wait.
5. Signal payload maps to the next step only through declared signal rules.
6. Non-deterministic APIs, wall-clock reads, random values, and network calls are rejected in steps.
7. Side effects must run through an explicit activity adapter.

`WAIT FOR EVENT` remains invalid outside `STEP` blocks. A normal procedure keeps existing
`AWAIT future INTO result` behavior.
