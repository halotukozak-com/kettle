# Phase 70 — Deferred Items

Out-of-scope findings surfaced during this phase's own work, logged here rather than fixed (per this
project's own scope-boundary discipline: only issues directly caused by a phase's own changes get fixed in
that phase). All three items below were found by plan 70-04's (CLOSING) own both-legs blanket gate run and
independently confirmed, by direct reproduction against commit `7df34e90` (the last commit of v0.9, one
commit before Phase 70/v0.10 began), to PRE-DATE Phase 70 entirely — none is a Phase 70 regression, and none is
in a module Phase 70 touches (`kettle-runtime`, `kettle-testkit`; Phase 70's own commits only ever touch
`kettle-gradle-plugin` and `kettle-metadata-frontend`, confirmed via `evidence/70-04-gate-and-scope.txt`'s own
`SCOPE-MAIN-SRC-FILES: 0` frozen-boundary proof).

1. **`:kettle-runtime:compileTestScala` fails to compile `RuntimeTestSupport.DiscardingContinuation`
   against the real, resolved `kotlin.coroutines.Continuation` shape.**
   - **Symptom:** `value context of type kotlin.coroutines.CoroutineContext misses a target name annotation
     @targetName(getContext)`; `resumeWith(result: Object)` vs. the override's `resumeWith(result:
     kotlin.Result[Any])` parameter-type mismatch; three compile errors total, in
     `kettle-runtime/src/test/scala/dev/kettle/runtime/support/RuntimeTestSupport.scala`.
   - **Confirmed pre-existing:** reproduces byte-identically on `7df34e90` (one commit before Phase 70's
     first commit), using the SAME cached `GRADLE_USER_HOME`. Not caused by any Phase 70 change — Phase 70
     never touches `kettle-runtime`.
   - **Likely root cause (not investigated further, not fixed):** `kotlin.coroutines.Continuation`'s real JVM
     shape (as read by Scala 3's TASTY/classfile reader) no longer matches what
     `DiscardingContinuation` implements — plausibly a `kotlin-stdlib`/`kotlinx-coroutines` dependency-cache
     version drift since `93e2a8b0 fix(runtime): FutureContinuation implements Continuation's real JVM
     methods` (a v0.9-era fix to a sibling class in the same file that evidently didn't cover
     `DiscardingContinuation`).
   - **Impact:** blocks `:kettle-runtime:test` entirely (compile failure, zero tests run) on both Scala legs.
   - **Status:** Open, unassigned to any phase. Not a KMP-01 blocker (module untouched by Phase 70).

2. **`DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match`
   fails with `IncompatibleClassChangeError: class kettle.dataobj.Dot$ cannot implement sealed interface
   kettle.dataobj.Shape2`.**
   - **Confirmed pre-existing:** reproduces byte-identically on `7df34e90`. `kettle-testkit` is untouched by
     any Phase 70 commit.
   - **Status:** Open, unassigned to any phase. Not a KMP-01 blocker.

3. **`RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members` fails — the
   expected-RED-before-fix assertion now sees a DIFFERENT compile error than the one it pins
   (`kindLike` missing a `@targetName`, not the originally-pinned shape).**
   - **Confirmed pre-existing:** reproduces byte-identically on `7df34e90`.
   - **Same symptom family as item 1** (a derived/consumed member missing a `@targetName` the real JVM target
     now requires) — plausibly a shared root cause with item 1, not investigated further here.
   - **Status:** Open, unassigned to any phase. Not a KMP-01 blocker.

**Why these are logged but not fixed here:** Phase 70's own scope is KMP-01's four success criteria (a
real-Gradle KMP ground-truth measurement), not a general engine-hardening pass. Fixing a defect in
`kettle-runtime`/`kettle-testkit` — modules this phase's own commits never touch — would violate the
frozen-boundary discipline this entire phase (and this entire project's gate-evidence convention) is built on.
Full reproduction detail, triage, and the both-legs gate run that found these:
`evidence/70-04-gate-and-scope.txt`.
