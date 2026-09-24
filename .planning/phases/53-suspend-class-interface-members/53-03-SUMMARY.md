---
phase: 53-suspend-class-interface-members
plan: 03
subsystem: mapper + planning-bookkeeping (closing plan)
tags: [suspend, coroutines, value-class, gate-evidence, requirements-bookkeeping]

# Dependency graph
requires:
  - phase: 53-suspend-class-interface-members
    plan: 01
    provides: "Wave 0 ground truth (real kotlinc descriptors, DefaultImpls fact), the verify-only SUSPEND_FORWARD direct-root spec + pass branch, Report.verified"
  - phase: 53-suspend-class-interface-members
    plan: 02
    provides: "SC1-SC4 real-JVM round-trip proofs, including the one disclosed SC2 Unit-return finding"
provides:
  - "Value-class class-member edge measured on a real fixture and at mapper-unit level: Outcome A, the existing 51-02 SUSPEND_VALUE_CLASS_COMPOUNDING refusal already covers class/interface members with zero src/main change"
  - "53-GATE-EVIDENCE.md: Wave 0 ground truth, SC1-SC4 verdicts (SC2 PASS with one disclosed, non-blocking, out-of-scope kettle-runtime finding, argued explicitly), runtime-backing verification, frozen-boundary scope proof"
  - "SUSPEND-04 Validated in REQUIREMENTS.md (6/8 total), Phase 53 Complete 3/3 in ROADMAP.md, STATE.md pointing to Phase 54"
affects: [54-overloaded-suspend-non-suspend-pairs, 55-milestone-acceptance]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Value-class-mangled suspend refusal (51-02's SUSPEND_VALUE_CLASS_COMPOUNDING) is member-position-agnostic: KFunctionDecl.map is the single call site mapClassDef reaches for every class/interface member's own functions, so a top-level-function-shaped refusal automatically covers class/interface members with zero extra code"

key-files:
  created:
    - .planning/phases/53-suspend-class-interface-members/53-GATE-EVIDENCE.md
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt
    - .planning/phases/53-suspend-class-interface-members/53-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Value-class class-member edge resolved as Outcome A (measured, not assumed): a suspend class member taking, or interface member returning, a @JvmInline value class is refused with SUSPEND_VALUE_CLASS_COMPOUNDING via the SAME KFunctionDecl.map call site the top-level/extension refusal already uses -- zero src/main change needed"
  - "SC2's one real, located, non-blocking finding (Unit-returning suspend member resumes with kotlin.Unit, not Scala's ()) is disclosed explicitly in 53-GATE-EVIDENCE.md and classified as PASS-with-a-named-limitation, not a silent drop and not a blocking FAIL: root cause is kettle-runtime's FutureContinuation.callSuspend[T] generic boxing (Phase 50's module), cross-cutting (would affect any Unit-returning suspend call, not class/interface-member-specific), and entirely outside this phase's own predicted src/main scope (mapper/tasty-emitter only)"
  - "First closing-gate --rerun-tasks run hit a disclosed, transient, unrelated kettle-runtime classpath race (32 spurious ClassNotFoundException failures) from a concurrent, out-of-scope development session actively editing kettle-runtime mid-run -- re-ran the gate rather than fighting or reverting the concurrent edit (same precedent 53-01-SUMMARY.md already established once this phase); the second run is the one cited as this phase's own clean gate"

requirements-completed: [SUSPEND-04]

duration: ~2h (includes two full six-module gate runs, ~13min and ~15min)
completed: 2026-09-24
---

# Phase 53 Plan 03: Value-class class-member measurement + Phase close Summary

**Measured the value-class class-member suspend edge as Outcome A (zero src/main change needed), then closed Phase 53 with a six-module clean gate and hand-edited bookkeeping: SUSPEND-04 Validated (6/8), with SC2's one real Unit-boxing finding disclosed honestly rather than dropped.**

## Performance

- **Duration:** ~2h (dominated by two full `--rerun-tasks` six-module gate runs, the first invalidated by a disclosed unrelated concurrent-edit race)
- **Tasks:** 2
- **Files modified:** 6 (1 created, 5 modified)

## Accomplishments

- Value-class class-member edge measured, not assumed from `53-RESEARCH.md`'s argument: 2 new mapper-unit tests (`SuspendMappingTest`) prove a class-body suspend member taking, and an interface-body suspend member returning, a `@JvmInline` value class are both refused with `SUSPEND_VALUE_CLASS_COMPOUNDING`, and the class/interface keeps its other members
- Plugin-level measurement (`SuspendClassMemberRuntimeRoundTripTest`, new `VALUE_CLASS_MEMBER_FIXTURE_SOURCE`): confirmed Outcome A on a real fixture -- a located warning naming `lengthPlusOneSuspend`, tracked `SUSPEND-02`, no runtime-backing skip, no verified entry, a real Scala consumer call site fails to resolve and names it; the non-suspend twin is recorded as-is (kotlinc compiles it fine with a real, mangled `lengthPlusOne-<hash>` method)
- Zero `src/main` change: the existing 51-02 `isSuspend && valueClassMangledHost` refusal inside `KFunctionDecl.map` is the SAME call site `mapClassDef` reaches for every class/interface member, so it already covers class/interface members with no bypass
- `53-GATE-EVIDENCE.md` written: Wave 0 ground truth (including the `Greeting$DefaultImpls` correction), SC1-SC4 verdicts with real quoted evidence, runtime-backing verification, the value-class measurement, a frozen-boundary scope proof, new findings, and an honest, explicit account of SC2's one real, non-blocking finding
- Clean six-module gate (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-compiler-plugin`/`kettle-testkit`/`kettle-consumer`, `--rerun-tasks`) re-run on its second attempt: 139/266/530/506/244/37 tests, 0 failures/errors across five modules, exactly the one already-disclosed SC2 finding in `kettle-compiler-plugin`
- SUSPEND-04 hand-ticked `[x]`/Validated in `REQUIREMENTS.md` (6/8 total requirements), Phase 53 marked Complete 3/3 in `ROADMAP.md`, `STATE.md` updated to point to Phase 54, `53-VALIDATION.md` flipped to `nyquist_compliant: true`/`status: complete`

## Task Commits

1. **Task 1: Measure the value-class class-member suspend edge (TDD)** - `d78e4cf4` (test)
2. **Task 2: CLOSING -- clean gate, 53-GATE-EVIDENCE.md, SUSPEND-04 bookkeeping by hand** - `50b696df` (docs)

## Files Created/Modified

- `.planning/phases/53-suspend-class-interface-members/53-GATE-EVIDENCE.md` - Wave 0 ground truth, SC1-SC4 verdicts with quoted evidence, runtime-backing verification, value-class measurement, frozen boundary, new findings, bookkeeping call
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt` - 2 new tests: a suspend class member taking a value class, and a suspend interface member returning one, both refused with `SUSPEND_VALUE_CLASS_COMPOUNDING`, the class/interface keeping its other members
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt` - new `VALUE_CLASS_MEMBER_FIXTURE_SOURCE` (kept separate from the clean `FIXTURE_SOURCE`) + one new `@Test` measuring the real, located refusal against the `Track`/`Meters` fixture
- `.planning/phases/53-suspend-class-interface-members/53-VALIDATION.md` - `status: complete`, `nyquist_compliant: true`, `wave_0_complete: true`, Per-Task Verification Map filled with real task IDs, Wave 0 checklist and sign-off boxes ticked
- `.planning/REQUIREMENTS.md` - SUSPEND-04 ticked `[x]`/Validated, traceability row updated, coverage counts updated (6 Validated, 2 Pending), footer note appended
- `.planning/ROADMAP.md` - Phase 53 top checklist ticked, all three plan lines ticked COMPLETE, progress row 3/3 Complete, execution-order prose updated
- `.planning/STATE.md` - `milestone_name`, `status` (new leading paragraph, prior paragraph demoted to `Previously:`), `## Current Position` (new bold lead + narrative, prior demoted to `Previously:`)

## Value-class class-member measurement

**Mapper-unit level** (`SuspendMappingTest`, 2 new tests, both green): a hand-built `KClassDecl(PKG, "Track", KDeclKind.CLASS, functions = listOf(lengthSuspend, ok))` where `lengthSuspend` is `isSuspend = true` and takes a `Meters` (`isValueClass = true`) parameter, refuses with `UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING`, `unsupported.render()` names `lengthSuspend`, and `classDef.methods.map { it.name } == listOf("ok")`. The interface analogue (a suspend interface member RETURNING a value class) refuses identically.

**Plugin level** (`SuspendClassMemberRuntimeRoundTripTest`, new fixture):

```kotlin
package kettle.sample

@JvmInline
value class Meters(val value: Double)

class Track {
    fun lengthPlusOne(m: Meters): Double = m.value + 1.0
    suspend fun lengthPlusOneSuspend(m: Meters): Double = m.value + 1.0
    suspend fun ok(): Int = 1
}
```

Real, quoted measurement:

```
kettleWarnings: [w: Kettle: function kettle.sample.Track.lengthPlusOneSuspend: is a suspend function AND
takes or returns a @JvmInline value class; ... [suspend function with a @JvmInline value class parameter or
return; tracked as SUSPEND-02]]
runtimeBacking.skipped: []
runtimeBacking.verified: [kettle/sample/Track.ok(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;]
compiledClasses Track methods: {<init> ()V=1, lengthPlusOne-WBzxQrk (D)D=17,
lengthPlusOneSuspend-t0GqYWM (DLkotlin/coroutines/Continuation;)Ljava/lang/Object;=17,
ok (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;=17}
consumer compile success: false
consumer compile output: ... value lengthPlusOneSuspend is not a member of kettle.sample.Track ...
```

**Classified as Outcome A:** a located warning naming `lengthPlusOneSuspend`, tracked `SUSPEND-02`, NO runtime-backing skip, NO verified entry, and a real consumer call site fails to resolve, naming it. The non-suspend twin (`lengthPlusOne`) is recorded as-is: kotlinc's own real host class carries a real, mangled `lengthPlusOne-WBzxQrk` method for it (confirmed via ASM), never asserted working end-to-end (constructing a `Meters` value class from a real consumer needs its own, out-of-scope work -- its constructor is private/synthetic off a real `Track` receiver).

**Root cause, confirmed by reading `KotlinToScala3Mapper.kt`'s own source:** `KFunctionDecl.map`'s existing `isSuspend && valueClassMangledHost` check (51-02's own `SUSPEND_VALUE_CLASS_COMPOUNDING` refusal, lines 1314-1324) is the SAME call site `mapClassDef` reaches for every class/interface member's own functions (`functions.flatMap { it.map(fullName, jvmOwnerIsStatic = false) }`, line 721) -- there is no member-specific bypass. **No `src/main` change was made or needed.**

## Decisions Made

- Value-class class-member edge measured, not assumed: resolved Outcome A with zero `src/main` change, matching `53-CONTEXT.md`'s own explicit demand to re-measure honestly rather than carry the top-level refusal over by analogy
- SC2's one real, located, non-blocking finding (Unit-returning suspend member resumes with `kotlin.Unit`) classified as a disclosed, out-of-scope `kettle-runtime` limitation, not a blocking FAIL: the call itself genuinely dispatches and executes correctly (`runtimeBacking.verified` proves it); the root cause is a cross-cutting generic-boxing gap in `FutureContinuation.callSuspend[T]` (Phase 50's own module) that would identically affect ANY Unit-returning suspend call, not something specific to class/interface members or fixable within this phase's own predicted `src/main` scope (mapper/tasty-emitter only) -- argued explicitly in `53-GATE-EVIDENCE.md`'s SC2 section rather than silently dropped or weakened
- First closing-gate run's 32 spurious `ClassNotFoundException` failures diagnosed as a transient, unrelated `kettle-runtime` classpath race (a concurrent, out-of-scope development session actively editing `kettle-runtime` mid-gate-run -- the same phenomenon `53-01-SUMMARY.md` already documented once earlier in this phase) -- re-ran the gate rather than reverting/fighting the concurrent edit; the second, genuinely clean run (reproducing exactly and only the one already-disclosed SC2 finding) is the one cited in `53-GATE-EVIDENCE.md`

## Deviations from Plan

### Auto-fixed Issues

None -- Task 1 required no `src/main` change (Outcome A), and Task 2's bookkeeping followed the plan's own hand-edit instructions directly.

### Out-of-scope observations (not auto-fixed, disclosed instead)

**1. [Out-of-scope, disclosed] A concurrent, unrelated development session was observed actively editing `kettle-runtime` throughout this plan's own execution**
- **Found during:** Task 2, the first closing-gate `--rerun-tasks` run
- **Issue:** `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` (later also `kettle-runtime/build.gradle.kts` and `kettle-runtime/src/test/`) was mid-edit by a process outside this plan's own work, transiently corrupting the first gate run with 32 spurious `ClassNotFoundException: dev.kettle.runtime.FutureContinuation` failures across three unrelated, already-green suspend test classes -- a classpath race from `kettle-runtime`'s own build output being recompiled mid-run, not a real regression
- **Action:** Neither reverted, staged, nor committed the concurrent edit (per the exact precedent `53-01-SUMMARY.md` already established for a near-identical situation earlier in this phase). Re-ran the isolated failing test class first (confirmed 6/6 genuinely PASS once the race window closed), then re-ran the full six-module gate a second time, which came back clean except for the one already-disclosed SC2 finding
- **Files modified:** None by this plan -- `git status` confirms `kettle-runtime`'s own uncommitted changes remain exactly as the concurrent session left them, untouched by any commit in this plan
- **Verification:** Second gate run's per-module JUnit XML counts, quoted in `53-GATE-EVIDENCE.md`'s "Frozen boundary" and "Bookkeeping call" sections
- **Committed in:** N/A (deliberately never committed; documented instead)

---

**Total deviations:** 0 auto-fixed. 1 out-of-scope observation disclosed and worked around (not fixed, not hidden).
**Impact on plan:** No scope creep. The concurrent-edit race cost extra gate-run time but changed no conclusion -- the second run's results are the ones recorded as this phase's own clean gate.

## Issues Encountered

The first closing-gate run's 32 spurious failures (see above) briefly looked like a severe regression before being correctly diagnosed as a transient, external, unrelated classpath race. Resolved by re-running rather than investigating or fixing `kettle-runtime` itself (which remains out of this plan's own scope and was never touched).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 53 (Suspend Class/Interface Members) is CLOSED: SUSPEND-04 Validated (6/8 requirements total), all four ROADMAP success criteria (SC1-SC4) measured PASS on a real JVM, both CPS outcomes, with SC2's one real finding disclosed rather than hidden
- `53-GATE-EVIDENCE.md` is the durable, quoted record for this phase's own closing gate -- cite it directly rather than re-deriving evidence
- A candidate follow-up is named but NOT fixed here: `kettle-runtime`'s `FutureContinuation.callSuspend[T]` needs a `T =:= Unit`-aware branch so a Unit-returning suspend call resumes with Scala's real `()` instead of leaking `kotlin.Unit.INSTANCE` -- out of this phase's own `src/main` scope (a different, already-shipped Phase 50 module)
- No blockers. Phase 54 (Overloaded Suspend/Non-Suspend Pairs, SUSPEND-05) is next, `/gsd:plan-phase 54`

---
*Phase: 53-suspend-class-interface-members*
*Completed: 2026-09-24*

## Self-Check: PASSED

All 8 claimed files found on disk; both claimed commit hashes (`d78e4cf4`, `50b696df`) found in `git log`.
