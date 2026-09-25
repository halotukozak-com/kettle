# Phase 50: kettle-runtime — Real Type Bindings & Future Adapter - Context

**Gathered:** 2026-09-24
**Status:** Ready for planning

<domain>
## Phase Boundary

A new, standalone `kettle-runtime` module exists, binding the real Kotlin CPS types (not
reimplementations) and exposing a `Future`-based adapter that handles all three real CPS outcomes —
independent of the mapper/pickler chain, so it can be built and proven correct in isolation before any
derived facade (Phase 51+) references it. No TASTY emission, no mapper/emitter changes happen in this
phase. Second phase of v1.7 (Suspend Function Support).

</domain>

<decisions>
## Implementation Decisions

### Double-`resumeWith` policy
- User deferred this to Claude's discretion during discussion (2026-09-24).
- Claude's lean, to be applied unless planning surfaces a reason to deviate: log a warning on the second
  `resumeWith` call (visible, not silent — consistent with this project's established "never silent, always
  a located diagnostic" convention, e.g. `UnsupportedFeature` registry, refuse-with-diagnostic pattern used
  throughout the mapper), but do NOT let the second call crash or propagate an exception into the Kotlin-side
  caller's thread — `scala.concurrent.Promise.complete` normally throws on a second completion; that
  exception must be caught internally and converted to a log line, never surfaced to whatever Kotlin
  coroutine-machinery thread triggered the illegal double-resume. This keeps the adapter safe (never crashes
  a caller it doesn't own) while staying honest about the anomaly (never silently drops it either).

### Claude's Discretion
All other implementation choices are at Claude's discretion — pure infrastructure/library-design phase,
matching Phase 44-49's own treatment. Every ROADMAP success criterion is a technical, mechanically-verifiable
outcome. No end-user-facing behavior yet (no derived facade exists to call into `kettle-runtime` until Phase
51+). Specifically at Claude's discretion:
- The exact Gradle wiring for the FIRST Scala-source module in this repo (all 10 existing modules are
  Kotlin — this is a genuine precedent break per Phase 49's own research findings). No existing module to
  copy from; research/planning should work out the `scala3-library`/Gradle Scala plugin wiring from scratch.
- Public API naming/shape for `kettle-runtime`'s `Continuation[T]` binding and `Future` adapter (method
  names, whether it's a standalone function vs. extension method, package name — expected to follow the
  existing `dev.kettle.*` convention).
- Internal structure/organization of the module beyond what SUSPEND-06/07 require.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### This milestone's own domain research (2026-09-23, real decompilation/source-reading, not speculation)
- `.planning/research/SUMMARY.md` — synthesis of all four research dimensions
- `.planning/research/STACK.md` — real `javap`-verified `Continuation`/`COROUTINE_SUSPENDED`/`Result` real
  JVM signatures from real `kotlin-stdlib-2.4.0.jar` decompilation; the ARCHITECTURE.md finding that
  `kettle-runtime` should be a hand-written Scala 3 module depending only on `kotlin-stdlib` + the Scala 3
  standard library (zero `kotlinx-coroutines-core`), with zero build-time dependency on
  kettle-model/mapper/emitter (they only reference its type names as string constants)
- `.planning/research/PITFALLS.md` — Q3's runtime CPS correctness findings: the async-failure path
  (`resumeWith(Result.failure(...))`, easy to under-test since only the success path is "the happy path"),
  double-`resumeWith` safety (Kotlin doesn't enforce it — directly informs this phase's own captured
  decision above), correctly binding `COROUTINE_SUSPENDED` via its real synthetic accessor (not a raw field
  read or a hand-rolled Scala mirror)

### Phase 49's own real, committed measurements (THIS phase's direct prerequisite — do not re-derive, consume directly)
- `.planning/phases/49-ground-truth-spike-suspend-detection/49-VERDICT.md` — SC2's real, measured
  `COROUTINE_SUSPENDED` accessor: `kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()`,
  inherited from a package-private class — reachable via `invokestatic`/`MethodHandles.publicLookup()` but
  NOT plain `Class.getMethod().invoke()` (confirmed: plain core reflection throws `IllegalAccessException`).
  This is the exact, real call form `kettle-runtime`'s binding MUST use.
- `.planning/phases/49-ground-truth-spike-suspend-detection/49-GATE-EVIDENCE.md` — full SC1/SC2 verdict
  detail and the real suspend descriptor shape `(...Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`

### Prior project context
- `.planning/PROJECT.md` §"Current Milestone: v1.7 Suspend Function Support" — the milestone's own
  Level-1-only scope statement
- `.planning/REQUIREMENTS.md` — SUSPEND-06, SUSPEND-07 (this phase's two requirements), full wording and
  acceptance bar
- `.planning/ROADMAP.md` §"Phase 50: kettle-runtime — Real Type Bindings & Future Adapter" — the four
  authoritative success criteria, quoted verbatim by whatever validation/gate-evidence doc this phase
  produces

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- No existing module is a direct precedent for `kettle-runtime`'s exact shape (a hand-written, end-user-
  facing Scala runtime library) — confirmed via this session's own scout: `settings.gradle.kts` lists 10
  modules, all Kotlin (`org.jetbrains.kotlin.jvm` plugin), zero Scala-source modules anywhere in this repo
  today. `kettle-consumer-support` is the closest ARCHITECTURAL analogy (a small, dependency-minimal shared
  library consumed elsewhere) but is Kotlin, zero-dependency, and build-tool-facing — `kettle-runtime` is
  architecturally different: real `kotlin-stdlib` dependency, consumed by END-USER Scala application code at
  runtime, not by Kettle's own delivery plugins at build time.
- `49-VERDICT.md`'s real accessor finding (above) is the single most load-bearing fact this phase inherits —
  Phase 50 does not need to re-derive or re-measure it.

### Established Patterns
- "Measured, not forced": this phase's own success criteria (per ROADMAP.md) require real proof — a real
  module that builds, a real reference-identity test against the real sentinel, real tests for all three CPS
  outcomes (sync success, sync throw, async failure via `resumeWith(Result.failure(...))` on a different
  thread), not just typechecking.
- This project's "never silent" diagnostic convention (see `UnsupportedFeature` registry usage throughout
  the mapper) directly informed the double-`resumeWith` decision above.

### Integration Points
- `kettle-runtime` has NO build dependency on `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` — per
  ARCHITECTURE.md's research finding, those modules will only reference `kettle-runtime`'s type names as
  string constants (mirroring how `Scala3TypeRef.MIRROR` already references `scala.deriving.Mirror` by name
  only), not a real Gradle project dependency. This phase builds `kettle-runtime` as a fully standalone
  module — Phase 51+ is what wires the mapper/emitter to reference it by name.
- `settings.gradle.kts`'s `include(...)` block will need a new `"kettle-runtime"` entry — the first new
  module addition since the original 10.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond the double-`resumeWith` policy captured above — open to standard approaches
for the rest. The research documents already ground the technical approach in real, this-session-verified
measurements; planning should build directly on those findings (especially Phase 49's own `49-VERDICT.md`)
rather than re-researching from scratch.

</specifics>

<deferred>
## Deferred Ideas

- Auto-generated `Future`-returning convenience wrapper per derived suspend method (SUSPENDFUTURE-01) and
  configurable `ExecutionContext`/executor (SUSPENDCTX-01) — both already tracked as v2/P2 requirements in
  REQUIREMENTS.md, not this phase's scope (this phase builds the manually-invoked adapter only).
- Full `kotlinx-coroutines` primitives, `Flow`, suspend-lambda-as-parameter, Scala-implementing-Kotlin-
  suspend-interface — already explicitly out of this milestone's scope, not re-deferred here.

</deferred>

---

*Phase: 50-kettle-runtime-real-type-bindings-future-adapter*
*Context gathered: 2026-09-24*
