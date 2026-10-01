# Phase 56: Tech-Debt Paydown (kettle-runtime + JvmErasure) - Context

**Gathered:** 2026-09-28
**Status:** Ready for planning

<domain>
## Phase Boundary

Close both v1.7-carryover tech-debt items — `kettle-runtime`'s `Future.fromSuspend` Unit-boxing gap and
`JvmErasure.overloadKey`'s missing `trailingUsingParam` — before any `COROUTINES-02..06` work (Phases
65-69) builds directly on top of this exact surface. First phase of v2.0, no dependencies.

</domain>

<decisions>
## Implementation Decisions

Both items are already fully root-caused (v1.7's own gate evidence and this milestone's own research
synthesis) with exactly one correct observable behavior — no user-facing or product ambiguity, purely
internal compiler-correctness fixes. No founder-level gray area to discuss: this mirrors Phase 51/53/54's
own "measure and fix" pattern where discuss-phase produced no questions.

### RUNTIME-01 (Unit-boxing gap)
- Root cause (already measured, Phase 53/54/55 gate evidence): `FutureContinuation.resumeWith(result: Any)`
  pattern-matches `value: T @unchecked` and completes the promise with whatever object kotlinc's compiled
  suspend call resumed with. For a `Unit`-returning suspend fun, that object is `kotlin.Unit.INSTANCE`
  (real Kotlin singleton), not Scala's `()` (`scala.runtime.BoxedUnit.UNIT`) — so a `Future[Unit]` resolves
  holding the wrong runtime value, observable via `toString()` (`"kotlin.Unit"` vs `"()"`) and reference
  checks.
- Expected fixed behavior: a real JVM execution of a `Unit`-returning suspend fun's did-not-suspend fast
  path resumes holding Scala's real `()` singleton, verified by reference/identity check (not a type check
  alone, since both singletons pass an `isInstanceOf[Unit]` check due to how `kotlin.Unit`/Scala `Unit`
  interact with JVM erasure).

### ERASURE-01 (overloadKey trap)
- Root cause (already measured, Phase 54): `JvmErasure.overloadKey` (`kettle-mapper/JvmErasure.kt:104-106`)
  computes its key from `receiverParam + contextParams + params` only, omitting `trailingUsingParam` — so a
  suspend function and same-own-params non-suspend twin produce an identical key. Confirmed harmless today
  only because `resolveDefaultOverloadCollisions` (the sole consumer of `overloadKey`) only ever drops a
  `defaultForward`-carrying synthesized overload, and `isSuspend && hasDefault` is refused earlier and
  unconditionally — but `COROUTINES-02..06`'s own reverse-direction bridge may introduce new suspend-shaped
  synthesized forwarders this milestone can't yet fully characterize, so closing the gap now (rather than
  deferring again) removes a compounding risk before that work starts.
- Expected fixed behavior: `overloadKey` includes `trailingUsingParam` in its computed key; a new named
  regression test proves a suspend fn and a same-own-params non-suspend twin never produce an identical key
  (reusing/extending Phase 54's own pinned `tally`-pair regression test as the base case).

### Claude's Discretion
- Exact mechanism for detecting/converting the `kotlin.Unit.INSTANCE` singleton inside
  `FutureContinuation.resumeWith` — left to research/planning to resolve via real measurement (this
  project's own "measured, not assumed" discipline), not decided here. Candidate shapes worth measuring
  before choosing: (a) a runtime reference-equality check against `kotlin.Unit.INSTANCE` inside
  `resumeWith`/`complete`, converting to `()` when matched; (b) a type-class/evidence-based approach
  threaded through `Future.fromSuspend[T]`'s own type parameter; (c) a mapper/emitter-level special case
  for `Unit`-returning suspend functions instead of a runtime-side fix at all. Whichever is chosen must not
  regress the already-passing non-`Unit` CPS outcome tests (`CoroutineSuspendedIdentityTest`,
  `DoubleResumeWithTest`, `FutureContinuationOutcomesTest`).
- Whether the `overloadKey` fix needs a corresponding change anywhere `JvmDescriptors`/similar erasure
  tables are hand-duplicated across modules (this milestone's own pitfalls research flagged `JvmErasure`/
  `JvmDescriptors` as a documented hand-duplicated pair) — verify during planning whether this specific fix
  needs mirroring or is genuinely single-file.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### v1.7 gate evidence (the original disclosure, quoted facts to reuse not re-derive)
- `.planning/milestones/v1.7-phases/53-suspend-class-interface-members/53-GATE-EVIDENCE.md` — first
  disclosure of the Unit-boxing gap (SC2 finding)
- `.planning/milestones/v1.7-phases/54-overloaded-suspend-non-suspend-pairs/54-GATE-EVIDENCE.md` — the
  `overloadKey` regression, pinned as harmless-today with the exact reasoning chain
- `.planning/milestones/v1.7-phases/55-milestone-acceptance-real-end-to-end-proof/55-GATE-EVIDENCE.md` —
  third independent confirmation of the same Unit-boxing root cause

### v2.0 research (this milestone's own synthesis)
- `.planning/research/SUMMARY.md` — recommends this phase be done FIRST, before any COROUTINES work
- `.planning/research/PITFALLS.md` — "v1.7 tech debt should be fixed/re-verified FIRST, before any
  COROUTINES-01 construct work builds new adapters on top of kettle-runtime's FutureContinuation"

No other external specs — requirements are fully captured in decisions above.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` — the file to modify for
  RUNTIME-01; current `resumeWith`/`complete` shown in full above (read directly this session).
- `kettle-runtime/src/test/scala/dev/kettle/runtime/FutureContinuationOutcomesTest.scala`,
  `CoroutineSuspendedIdentityTest.scala`, `DoubleResumeWithTest.scala` — this session's own Kotlin→Scala
  rewrite of kettle-runtime's test suite (v1.7 side-quest); the pattern (`Future.fromSuspend[Integer] { c
  ?=> ... }`) to extend for a new `Unit`-returning fixture case.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt:104-106` — the file to modify for
  ERASURE-01; current `overloadKey` shown in full above.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt` (Phase 54's own pinned
  `overloadKey` collision regression test for the `tally` pair) — the existing test to extend/strengthen
  rather than duplicate.

### Established Patterns
- Every phase's closing plan hand-edits REQUIREMENTS.md/ROADMAP.md/STATE.md bookkeeping directly via
  Edit/Write — never a `gsd-tools` state/roadmap/requirements-mutating subcommand (confirmed corrupting
  across 7 consecutive milestones, v1.1-v1.7).
- "Measured, not assumed": any fix inside erasure/runtime-boxing territory gets a real regression test
  proving the OLD bug (or the mechanism that made it harmless) before/alongside the fix, not just a
  fix-and-hope.

### Integration Points
- None new — this phase touches exactly two already-open files (`FutureContinuation.scala`,
  `JvmErasure.kt`) plus their own test files. No new module, no new `RuntimeBackingKind`, no new TASTY
  emission shape.

</code_context>

<specifics>
No specific requirements beyond the phase boundary and decisions above.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. (No interactive discussion was needed: both RUNTIME-01 and
ERASURE-01 are already fully root-caused with exactly one correct observable behavior, no founder-level
gray area — this is a "measure and fix" phase, matching Phase 51/53/54's own precedent.)

</deferred>

---

*Phase: 56-tech-debt-paydown-kettle-runtime-jvmerasure*
*Context gathered: 2026-09-28*
