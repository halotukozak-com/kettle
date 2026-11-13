# Phase 65: kettle-coroutines-runtime Module & Real Type Bindings - Context

**Gathered:** 2026-09-30
**Status:** Ready for planning

<domain>
## Phase Boundary

Stand up a NEW Gradle sibling module, `kettle-coroutines-runtime`, that depends on `kettle-runtime` plus a
real `kotlinx-coroutines-core-jvm` artifact, and exposes real `Job`/`CoroutineScope`/`Deferred<T>`/
`Dispatchers` types to Scala — derived via Kettle's EXISTING, unmodified kotlinc→mapper→emitter→scalac
consumer pipeline (the same pipeline that already derives `kotlin.time.Duration`/`kotlin.Result`/etc from
the real Kotlin stdlib jar). `kettle-runtime` itself stays byte-unchanged, including its own
`checkRuntimePurity` task (`kettle-runtime/build.gradle.kts:56-98`), which fails the build if
`kettle-runtime`'s four classpaths (`compileClasspath`/`runtimeClasspath`/`testCompileClasspath`/
`testRuntimeClasspath`) ever carry a `kotlinx-coroutines` artifact or a project dependency. This phase adds
the NEW module as the place that dependency lives instead.

This phase does NOT implement `launch`/`async`/Flow/structured-concurrency semantics (Phases 66-69's own
scope) — it only stands up the module and proves real coroutine TYPES (not yet coroutine BEHAVIOR beyond
what Phase 64's own spike already measured) are derivable and callable.

### Why this phase can start now, ahead of 62.1/62.2/63's own formal closing

ROADMAP.md's own dependency field for Phase 65 states only `**Depends on**: Phase 64` (already closed, GO
verdict recorded `64-GATE-EVIDENCE.md`) — not 62.1/62.2/63. This phase's own file footprint (a NEW Gradle
subproject, `settings.gradle.kts`, its own build/source files) is disjoint from the
`kettle-mapper`/`kettle-tasty-emitter`/`kettle-model` region 62.1/62.2/63 are actively working in — matching
Phase 64's own precedent for running out of strict numeric order specifically because its file scope was
disjoint (`64-CONTEXT.md`'s own stated reasoning). The immediate, practical trigger: 62.1/62.2/63's own
CLOSING plans (blanket gate) are blocked on an external Maven Central rate-limit (`429`) unrelated to any of
their own code correctness — their actual engineering work is done and independently verified; only the
gate run and bookkeeping remain pending. Starting Phase 65's own research/planning during that external wait
is a deliberate, disclosed judgment call, not a silent scope violation of this project's own "59-69 strict
chain" discipline — that discipline exists for shared-file-hotspot/golden-byte-attribution reasons which do
not apply here.

</domain>

<decisions>
## Implementation Decisions

### Module shape
- New Gradle subproject `kettle-coroutines-runtime`, added to `settings.gradle.kts`'s `include(...)` list
  (currently: `kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-metadata-frontend`, `kettle-compiler-plugin`, `kettle-consumer`, `kettle-consumer-support`,
  `kettle-gradle-plugin`, `kettle-testkit`, `kettle-runtime`).
- Depends on `kettle-runtime` (project dependency — the one place `kettle-runtime`'s own
  `checkRuntimePurity` allows zero project dependencies applies to `kettle-runtime` itself, not to modules
  that depend ON it) plus a real `kotlinx-coroutines-core-jvm` artifact.
- Uses the EXISTING, unmodified consumer-derivation pipeline (`kettle-consumer`'s own established
  kotlinc→Kettle→scalac path, the same one every external-stdlib-class proof this milestone has used) to
  derive real `Job`/`CoroutineScope`/`Deferred<T>`/`Dispatchers` types — NOT a new derivation mechanism.

### `kotlinx-coroutines-core-jvm` version
- Pin to **1.8.0** — the version Phase 64's own spike (`64-GATE-EVIDENCE.md`) already used for its REAL
  ABI/cancellation proof (`launch`/`async`/`delay`/`Job`/`Deferred`/`CoroutineScope`, a real
  parent-cancels-child JVM execution), keeping continuity with already-measured ground truth rather than
  introducing a new, unmeasured version. `1.6.4` (the OTHER version Phase 64 touched, used there only for a
  separate cross-build-tool Gradle/sbt/Mill resolution-consistency spike, not this phase's own concern since
  this phase is Gradle-only in scope) is NOT required here — Phase 65's own success criteria mention only
  Gradle, not sbt/Mill delivery parity for this specific module.
- Research should confirm `1.8.0` still resolves cleanly (it is a real jar already present in this
  machine's Gradle module cache per Phase 64's own measurement) and note if a newer coroutines version would
  be a more sensible production default — this is Claude's Discretion to revisit if research finds a
  concrete reason to prefer a newer version, but do not introduce version churn without a real finding.

### `checkRuntimePurity` interaction
- `kettle-runtime/build.gradle.kts`'s `checkRuntimePurity` task (lines 56-98) must be verified UNCHANGED
  (byte-identical) by this phase's own closing evidence, matching this milestone's own established
  "frozen boundary" proof convention (`git diff --stat` empty for that file).
- The new module's own build file is exactly where the `kotlinx-coroutines-core-jvm` dependency and any
  `kettle-runtime` project-dependency declaration belong — never added to `kettle-runtime`'s own
  `build.gradle.kts`.

### `@JvmStatic` object-member gap (user decision, 2026-09-30, post-research)
- Research (`65-RESEARCH.md`) found a real, measured gap: `Dispatchers.Default`/`.IO`/`.Main`/`.Unconfined`
  are `@JvmStatic`-annotated object-member properties with NO instance-dispatched twin — the derived TASTY
  typechecks in Scala (a real "did you mean" scalac suggestion confirms the member resolves), but invoking
  it from compiled Scala bytecode throws a real `java.lang.NoSuchMethodError` on the JVM, because the
  mapper never computes `hostIsStatic = true` for this shape (`ModuleFacadeRuntimeBacking.kt:450-456`'s
  existing static-dispatch forwarder branch is simply never selected for it — `grep -rn "JvmStatic"
  kettle-mapper kettle-metadata-frontend` returns zero hits today).
- User decision: FIX this within Phase 65, not defer as a residual — a small, localized mapper-side change
  (read `@JvmStatic` off an object-member property, set `hostIsStatic = true`) reusing the ALREADY-EXISTING
  static-dispatch forwarder mechanism in the emitter (no new `RuntimeBackingKind`, no new ASM technique).
  Without this fix, SC2's own `Dispatchers` half would be broken in practice for its most commonly-used
  members.
- Scope stays narrow: fix `@JvmStatic`-on-object-member detection generically (the mapper-side condition),
  proven via `Dispatchers.Default`/`.IO`/`.Main`/`.Unconfined` as the real fixture — do not expand into
  unrelated static-dispatch shapes research didn't measure.

### Claude's Discretion
- Exact package/namespace layout for the new module's Scala-facing type aliases/facades (matching
  `kettle-runtime`'s own `dev.kettle.runtime` convention, likely `dev.kettle.coroutines` or similar) is
  Claude's/research's discretion.
- Whether `Job`/`CoroutineScope`/`Deferred<T>`/`Dispatchers` derive cleanly through the existing pipeline
  with zero mapper/emitter changes, or surface a genuine representability gap requiring a NEW
  mapper/emitter fix (which would then need its own scoping decision, mirroring 62.1's own mid-planning
  widening this session), is a research question — do not assume either outcome in advance.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-consumer`'s own established external-stdlib-class derivation pattern (already proven this
  milestone for `kotlin.time.Duration`, `kotlin.Result`, and generically for any real, unmodified Kotlin
  jar) — this phase reuses it for `kotlinx-coroutines-core-jvm`, it does not invent a new derivation route.
- Phase 64's own real, measured ABI ground truth (`64-RESEARCH.md`/`64-GATE-EVIDENCE.md`) for
  `launch`/`async`/`Job`/`Deferred`/`CoroutineScope`/cancellation — read this before assuming any type shape.
- `kettle-runtime/build.gradle.kts`'s `checkRuntimePurity` task — the exact mechanism this phase's own SC1/
  SC3 must keep passing unmodified.

### Established Patterns
- Every module addition to this project goes through `settings.gradle.kts`'s `include(...)` list plus its
  own `build.gradle.kts` — no other wiring mechanism exists.
- External-stdlib-class derivation (Duration, Result, now kotlinx-coroutines types) always reuses the
  SAME consumer pipeline — a new module standing up real type bindings is an INTEGRATION/build-config task
  first, a mapper/emitter task only if research finds a genuine representability gap.

### Integration Points
- `settings.gradle.kts` (add `kettle-coroutines-runtime` to `include(...)`)
- New `kettle-coroutines-runtime/build.gradle.kts` (the dependency declarations)
- `kettle-runtime/build.gradle.kts` (verify untouched — the frozen-boundary proof target)

</code_context>

<specifics>
## Specific Ideas

- Ground every claim in real measurement (this milestone's own established discipline) — do not assume
  `Job`/`CoroutineScope`/`Deferred`/`Dispatchers` derive cleanly through the existing pipeline without
  actually deriving them and checking the output.
- Phase 64's own spike already proved the JVM-level mechanics work (real cancellation propagation, real ABI
  shape) — this phase's job is the BUILD/MODULE/TYPE-EXPOSURE integration around that already-proven
  mechanism, not re-proving coroutine semantics from scratch.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. `launch`/`async` reverse-bridge semantics (Phase 66), Flow
(Phase 67), structured concurrency/cancellation proof at the Kettle-bridge level (Phase 68), and the full
milestone acceptance proof (Phase 69) are explicitly NOT this phase's concern — this phase only stands up
the module and exposes the real TYPES.

</deferred>
