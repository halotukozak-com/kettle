---
phase: 40-generic-array-vararg-support
plan: 01
subsystem: testing
tags: [tasty, kotlin-vararg, scala3-erasure, kettle-testkit, kettle-mapper, kettle-tasty-emitter]

# Dependency graph
requires:
  - phase: 36-per-unit-derivation-robustness
    provides: DerivedJarAssembler's per-unit try/catch isolation, reused unchanged by this plan's
      deriveRecording helper
provides:
  - A permanent, reusable kettle.vararg.* plain-kotlinc fixture (echo/echoPairs/countArray/plain/
    leadingVararg) plus its Gradle wiring and VarargEvidence recorder, for plans 40-02..40-07 to reuse
  - A committed RED baseline proving today's engine cannot resolve kotlin.Array<T> in a vararg position
  - A measured, real-compile+real-JVM answer to 40-RESEARCH.md Open Question 1 (and Open Question 2):
    VERDICT C — dotc erases a Kettle-TASTY-only scala.<repeated>[T] parameter to Seq, never a raw array,
    regardless of the callee classfile's own ACC_VARARGS bit
  - 40-SPIKE-FINDINGS.md naming the PLAN B re-scope (forwarder-side Seq->Array conversion) downstream
    plans 40-02..40-07 must now branch on
affects: [40-02-generalized-array-representability, 40-03-vararg-element-type-plumbing,
  40-04-repeated-pickling-and-refusal, 40-05-forwarder-and-rung3-proof, 40-06-real-http4k-proof,
  40-07-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Throwaway, fully-reverted production spikes: apply a provisional multi-file patch, measure via
      real compile+real JVM execution, revert every production file, keep only the measurement as
      committed evidence + a findings doc (mirrors this project's existing measurement-first discipline,
      extended here to require actual reversion within the same task)."

key-files:
  created:
    - kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargEvidence.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt
    - .planning/phases/40-generic-array-vararg-support/40-SPIKE-FINDINGS.md
    - .planning/phases/40-generic-array-vararg-support/evidence/*.txt (RED baseline + 4 spike arms)
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "VERDICT: C — the naive scala.<repeated>[T]-pickling approach does not produce a working call site;
    dotc always erases it to Seq for TASTY-sourced (non-Java) symbols, and the callee classfile's own
    ACC_VARARGS bit has zero effect on that decision."
  - "PLAN B named as the re-scope recommendation for 40-02..40-07: keep the TASTY-side <repeated>[T]
    pickling (needed for T* call-site syntax), but move the array/Seq ABI bridging into Kettle's own
    already-controlled module-facade/companion forwarder body (Seq -> Array[T] conversion before
    INVOKESTATIC-ing kotlinc's real, unmodified method)."
  - "VARARG-01 is deliberately NOT ticked in REQUIREMENTS.md — this plan is the foundational spike only,
    not the fix itself."

patterns-established:
  - "SPIKE-ONLY HACK marker comment convention for throwaway patches, greppable to confirm zero survival
    into a commit (grep -c 'SPIKE-ONLY HACK' == 0 is part of this plan's own acceptance criteria)."

requirements-completed: []  # VARARG-01 stays Pending — this plan is the foundational spike only.

# Metrics
duration: ~75min
completed: 2026-09-16
---

# Phase 40 Plan 01: Vararg Fixture Infrastructure + Decisive Spike Summary

**Built the permanent `kettle.vararg.*` fixture + evidence infrastructure, recorded the pre-fix RED
baseline, and measured 40-RESEARCH.md's Open Question 1 by real compile + real JVM execution: VERDICT C —
the naive `scala.<repeated>[T]`-pickling approach does not work, forcing a re-scope of plans 40-02..40-07.**

## Performance

- **Duration:** ~75 min
- **Tasks:** 3/3 completed
- **Files modified:** 4 created/modified for the permanent fixture infrastructure, 6 evidence/findings
  files, 1 STATE.md/ROADMAP.md update pass

## Accomplishments
- A real, plain-kotlinc `varargFixture` jar (`kettle.vararg.echo/echoPairs/countArray/plain/leadingVararg`)
  with Gradle wiring mirroring `defaultBridgeFixture`'s own shape, verified via `javap` against the exact
  expected `ACC_VARARGS` descriptors.
- A committed RED baseline (`VarargFixtureTest`) proving today's engine cannot even resolve
  `kotlin.Array<T>` as a TASTY type in a vararg position — a real, measured dotc `-Werror` compile failure
  (`Note that I could not resolve reference kotlin.Array`), not an assumption.
- A real, measured answer to Open Question 1: dotc erases a `scala.<repeated>[T]` parameter learned only
  from Kettle-written `.tasty` to `scala.collection.immutable.Seq`, never a raw JVM array — confirmed via a
  throwaway three-file production patch, real derivation, real `-Werror` Scala 3.9.0 compile, and real JVM
  execution across four arms.
- A real, measured answer to Open Question 2 (Arm D): the callee classfile's own `ACC_VARARGS` bit has ZERO
  effect on dotc's own call-site erasure decision — identical Seq-shaped descriptor and identical
  `NoSuchMethodError` with or without it.
- `40-SPIKE-FINDINGS.md` with the full per-arm table, every evidence-file link, and a concrete PLAN B
  re-scope recommendation (forwarder-side `Seq -> Array[T]` conversion) for plans 40-02..40-07.
- The re-scope note appended to `STATE.md`'s own Blockers/Concerns section, as the plan's own VERDICT-C
  instruction requires.

## Task Commits

Each task was committed atomically:

1. **Task 1: Create the varargFixture source set, its Gradle wiring, and VarargEvidence** - `a3f33a4d` (feat)
2. **Task 2: Record the RED baseline** - `d15b5019` (test)
3. **Task 3: Run the decisive spike and write 40-SPIKE-FINDINGS.md** - `17cd6296` (docs)

**Plan metadata:** (this commit — SUMMARY.md, STATE.md, ROADMAP.md)

## Files Created/Modified
- `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` - the plain-kotlinc fixture surface
- `kettle-testkit/build.gradle.kts` - `varargFixture` source set/jar/elements config + `-Dkettle.varargFixture.jar`/`-Dkettle.varargEvidence.dir` wiring
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargEvidence.kt` - per-matrix-leg evidence recorder
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` - the committed RED baseline test
- `.planning/phases/40-generic-array-vararg-support/40-SPIKE-FINDINGS.md` - the VERDICT downstream plans read
- `.planning/phases/40-generic-array-vararg-support/evidence/*.txt` - RED baseline + 4 spike-arm evidence files

## Decisions Made
- **VERDICT: C.** The naive `scala.<repeated>[T]`-pickling approach does not produce a working call site.
  dotc's erasure of a TASTY-only repeated parameter is `Seq`, never a raw array, and the callee classfile's
  own `ACC_VARARGS` bit is not load-bearing for that decision (measured directly, Arm D).
- **PLAN B is the recommended re-scope**, not implemented in this plan: keep the TASTY-side
  `<repeated>[T]` pickling (proven necessary for `T*` call-site syntax to typecheck, in every arm's compile
  step), but change the FORWARDER-EMISSION side so the module-facade/companion forwarder for a vararg
  method is emitted with the real `Seq`-shaped parameter descriptor dotc actually calls with, converts
  `Seq -> Array[T]` inside its own body, then `INVOKESTATIC`s the real kotlinc method with its real,
  unmodified array-typed descriptor. This reuses Phase 38/39's own forwarder-emission machinery rather than
  inventing a new mechanism.
- **VARARG-01 stays Pending** in `REQUIREMENTS.md` — this plan is the foundational spike, not the fix.
- **ARM C (parametrized element, `echoPairs`) is confounded**, not conclusive on its own: `kotlin.Pair` has
  no `Scala3TypeMapping` entry at all today, so the compile fails before the vararg-erasure question is
  ever reached. Downstream plans should re-measure this shape once (if) the element type itself resolves.

## Deviations from Plan

None - plan executed exactly as written, including the mandated throwaway-patch-then-revert discipline for
Task 3 (verified via `git diff --name-only` emptiness against every Kettle engine `src/main` tree, and
`grep -c "SPIKE-ONLY HACK"` returning `0`, across all three of this plan's own commits).

## Issues Encountered
None — all three tasks' automated verification and acceptance criteria passed on the first attempt.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Plan 40-01's own deliverables (fixture infrastructure, RED baseline, VERDICT) are complete and committed.
However, **plans 40-02 through 40-07 as currently written assume `VERDICT: A`** (the naive `<repeated>[T]`
pickling works outright) and must be RE-PLANNED against `VERDICT: C`'s PLAN B recommendation before Phase
40 execution continues — this is a genuine blocker, logged in `STATE.md`'s Blockers/Concerns section and
in `40-SPIKE-FINDINGS.md` itself, not a routine "ready for next plan" handoff.

---
*Phase: 40-generic-array-vararg-support*
*Completed: 2026-09-16*

## Self-Check: PASSED

All created files confirmed present on disk (fixture source, evidence recorder, RED-baseline test,
`40-SPIKE-FINDINGS.md`, this summary, and the spike evidence files). All three task commit hashes
(`a3f33a4d`, `d15b5019`, `17cd6296`) confirmed present in `git log --oneline --all`.
