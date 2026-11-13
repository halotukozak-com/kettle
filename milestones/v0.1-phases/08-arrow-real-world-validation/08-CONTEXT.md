# Phase 8: Arrow Real-World Validation - Context

**Gathered:** 2026-08-27
**Status:** Ready for planning

<domain>
## Phase Boundary

The full Kettle pipeline is validated end-to-end against a real, non-trivial Kotlin library — Arrow — rather than
only synthetic per-feature fixtures. This is the project's own stated acceptance bar (PROJECT.md: "Validation suite
runs Kettle against real-world Kotlin libraries... to catch fidelity gaps... under real usage") applied as a
dedicated phase. Three success criteria: (1) a real Scala 3 project can add a Kotlin library built with Kettle as a
dependency and `scalac` resolves/typechecks it via generated TASTY with no Java-interop fallback; (2) Kettle
successfully processes Arrow's stable core surface (`Either`, `Option`, `Ior`, extension functions,
generics-with-variance), excluding `Raise`/context-receiver APIs; (3) an automated test suite covers each supported
Kotlin feature individually, not just happy-path cases. This phase compiles Arrow's actual Kotlin source through
Kettle's real compiler plugin — it is a stress test for feature combinations at volume, not a substitute for
per-feature correctness (which Phases 3-7 already established).

</domain>

<decisions>
## Implementation Decisions

### Arrow Scope

- **Target module: `arrow-core` only.** Matches ARROW-02 exactly (`Either`, `Option`, `Ior`, extension functions,
  generics-with-variance). Excludes `Raise`/context-receiver APIs and `arrow-fx-coroutines` (coroutines are
  explicitly out of v1 scope per PROJECT.md's "Out of Scope" — full coroutine/suspend support is a long-term goal,
  not v1)
- Re-confirm Arrow's current module/version structure and Kotlin-toolchain compatibility at planning/research time —
  library surfaces shift, and this project's research docs already flag this as unconfirmed (`.planning/research/SUMMARY.md`
  line 246: "Current Arrow module/version structure should be re-confirmed at implementation time")

### Ext$package$/MODULE$ Runtime Gap — Fix In This Phase

- **Decision: fix it as part of Phase 8, not defer again.** Phase 7 found and explicitly carried forward this gap
  (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`'s corrected `Scala3DefDef` KDoc names it;
  `07-02-SUMMARY.md` records it as a Phase 8/Arrow risk). Kettle's synthesized `Ext$package$`/`$package$` module
  facade classes are empty stubs with no `MODULE$` field — a real Scala 3 caller EXECUTING a Kotlin top-level or
  extension function throws `NoSuchFieldError: ... MODULE$` at runtime, even though it typechecks. Since Arrow's
  entire public API is delivered via extension functions (per this project's own research: "Arrow's entire API
  surface is delivered this way"), this gap sits directly in Phase 8's path — without fixing it, ARROW-01/ARROW-02's
  runtime-execution acceptance bar cannot be met for Arrow's actual API surface, only typechecking could be verified.
- Precedent to follow: Phase 4's `RuntimeBackingPass`/`ClassFileEditor` (ASM-based JVM bytecode augmentation) already
  solved an analogous "give a Kettle-synthesized class real JVM-visible members" problem for data classes/enums —
  research this phase's actual implementation as the reference pattern for giving `MODULE$` real backing on the
  module/companion facade classes
- This should land as an early plan in this phase (a dependency for the Arrow extension-function acceptance tests),
  not bolted on at the end

### Unsupported-Construct Handling

- **Build a real "skip with warning" registry**, per `.planning/research/ARCHITECTURE.md`'s explicit recommendation:
  "unsupported constructs (coroutines, reified generics, delegated properties — explicitly out of v1 scope) must
  degrade to 'skip with warning,' not abort the module; needs a small 'unsupported feature registry' so gaps are
  diagnosable rather than silent." When Kettle's compiler plugin encounters an Arrow declaration using a construct
  outside v1's supported feature set, it must emit a diagnosable warning (naming the construct and its location) and
  skip that declaration — not silently drop it, and not abort compilation of the whole Arrow module
  - This registry should be a real, reusable mechanism (not Arrow-specific hardcoding) since it's the correct general
    answer for "whole real-world library" scale per ARCHITECTURE.md's own scaling table, applicable to any future
    real-world validation target beyond Arrow
  - Scope discipline: build this because Arrow's real source is very likely to contain out-of-v1-scope constructs
    somewhere in `arrow-core` (even if the targeted call sites avoid them) — don't skip building it on the
    optimistic assumption that nothing unsupported will be encountered

### Per-Feature Test Suite Depth

- **Curated real Arrow call-site tests, not a binary compile-all sweep.** Per `.planning/research/PITFALLS.md`:
  "don't just 'compile Arrow with Kettle' as a binary pass/fail — pull specific Arrow call sites (e.g.,
  pattern-matching on `Either`/`Option`-like sealed hierarchies, calling Arrow extension functions) into the tier-(c)
  test suite as concrete runtime-behavior assertions." Every targeted feature (Either/Option/Ior sealed-hierarchy
  pattern matching, Arrow extension-function calls, generics-with-variance) must be proven at tier-3 (real scalac
  compile + real JVM execution with runtime-value assertions on actual Arrow-shaped values) — matching the "three
  rungs of evidence" discipline established since Phase 2 and used in every phase through Phase 7
- ARROW-03's "not just happy-path cases" wording means each targeted feature needs both a positive case AND at least
  one edge/negative case where meaningful (e.g., `Either.Left` vs `Either.Right` both pattern-matched and both
  executed, not just the happy `Right` path)

### Claude's Discretion

- Exact set of curated Arrow call sites to target (specific `Either`/`Option`/`Ior` operations, specific extension
  functions) — pick representative, well-known Arrow API surface during planning/research, informed by what
  `arrow-core`'s actual public API looks like at the pinned version
- Exact shape of the unsupported-feature registry (data structure, where warnings surface — build log vs. a report
  file) — implementation detail, not user-facing
- Whether the `MODULE$` runtime-backing fix plan is scoped narrowly (just enough for Arrow's actual facade shapes) or
  more generally (all module/companion facades) — technical judgment call once the actual mechanism is designed,
  guided by Phase 4's `RuntimeBackingPass` precedent

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets

- `kettle-testkit` (`ScalaOracle`, `KettleEmittedClasspath`, `AstDecoder`/`TastyDump`) — the same tier-3
  real-scalac-compile-and-execute infrastructure used in every phase since Phase 2 applies directly here, just
  pointed at real Arrow source instead of synthetic fixtures
- Phase 4's `RuntimeBackingPass`/`ClassFileEditor` (ASM-based JVM bytecode augmentation) — the direct precedent and
  likely implementation template for the `MODULE$` facade fix
- Phases 3-7's full feature set (data classes, sealed hierarchies, extension functions, method bodies) — this phase
  is the integration stress test for all of them working together against real code, not new feature work

### Established Patterns

- "Three rungs of evidence" (typecheck-only → reflection-execution → real-scalac-compile-and-execute) — tier-3 is
  this phase's explicit acceptance bar, not an optional upgrade
- Ground-truth empirical measurement before implementing byte-level pickling logic — applies to whatever new gaps
  Arrow's real source surfaces that synthetic fixtures didn't
- TDD discipline throughout

### Integration Points

- Kettle's Gradle plugin (`kettle-gradle-plugin`) needs to actually build against real Arrow source as a compiled
  Kotlin module — first real (non-synthetic, non-test-fixture) library this project compiles through the full
  pipeline
- The `MODULE$` fix touches `kettle-tasty-emitter`'s `KettleClassFileWriter`/class-file-writing layer (currently
  `emptyClass()` per Phase 7 research) and possibly needs a new or extended runtime-backing pass alongside Phase 4's

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond what's captured in PROJECT.md, REQUIREMENTS.md (ARROW-01, ARROW-02, ARROW-03), and
the pre-existing research documents (`SUMMARY.md`, `ARCHITECTURE.md`, `PITFALLS.md`) — all of which already
anticipated this phase in detail during initial project research, before any phase execution began.

</specifics>

<deferred>
## Deferred Ideas

- `arrow-fx-coroutines` and any other Arrow module beyond `arrow-core` — deferred indefinitely, contingent on v1's
  coroutine/suspend scope decision (currently out of scope per PROJECT.md)
- `Raise`/context-receiver APIs — explicitly excluded from ARROW-02's stated scope, not a "later phase" item, an
  intentional exclusion (these are still experimental upstream per research)
- General configurability of Scala/Kotlin versions — deferred to Phase 9 (added 2026-08-26), unrelated to this
  phase's scope, though Phase 8 does need to re-confirm Arrow's compatibility with the currently-pinned Kotlin 2.4.0
  toolchain as part of its own scoping (not full configurability, just a compatibility check)

</deferred>
