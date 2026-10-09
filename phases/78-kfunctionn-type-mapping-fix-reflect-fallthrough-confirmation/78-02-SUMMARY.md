---
phase: 78-kfunctionn-type-mapping-fix-reflect-fallthrough-confirmation
plan: 02
subsystem: testing
tags: [scala3, kotlin-reflect, gradle, acceptance-test, phase-closure]

# Dependency graph
requires:
  - phase: 78-01
    provides: KFunctionN -> arity-less KFunction<R> mapper fix, KReflectTypeAcceptanceTest both-path precedent
provides:
  - "kettle-compiler-plugin's kotlinReflectProbe Gradle detached configuration: a version-matched kotlin-reflect.jar at the project's own kotlinVersion pin, injected into test/testKt19/testKt20 via -Dkettle.kotlinReflect.jar"
  - "KReflectRichSurfaceAcceptanceTest: permanent present/absent kotlin-reflect.jar boundary proof against a genuinely Kettle-derived class"
  - "Phase 78 closure: KREFLECT-01/02/03 ticked Complete, REQUIREMENTS.md/ROADMAP.md/STATE.md hand-edited, 78-GATE-EVIDENCE.md"
affects: [79, docs/USAGE.md, docs/FEATURE_PARITY.md]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Detached, non-transitive Gradle configuration resolving a single consumer-side jar at the project's own version pin, mirroring the existing kctforkFixtureKt19/Kt20 pattern"
    - "Cause-chain-by-class-name comparison (not filterIsInstance) when the thrown error's class lives in ScalaOracle.invokeObjectMethod's own isolated classloader"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectRichSurfaceAcceptanceTest.kt
    - .planning/phases/78-kfunctionn-type-mapping-fix-reflect-fallthrough-confirmation/78-GATE-EVIDENCE.md
  modified:
    - kettle-compiler-plugin/build.gradle.kts
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "No production-code change needed -- this plan's acceptance test is a regression fixture of already-measured behaviour (research Addendum Loop 1), GREEN-first per the project's own kettle-regression-fixture-green-first convention; both new tests passed on the first run with the exact measured values"
  - "Verified the two kettle-testkit gate failures (DataObjectFixtureTest, RequestBodyFixtureTest) are pre-existing by reproducing them identically in a disposable git worktree at the pre-phase commit ad62f53a, then removing the worktree -- not merely citing STATE.md history"

requirements-completed: [KREFLECT-01, KREFLECT-02, KREFLECT-03]

# Metrics
duration: ~90min
completed: 2026-10-09
---

# Phase 78 Plan 02: KFunctionN Type Mapping Fix + Reflect Fallthrough Confirmation (Closing Plan) Summary

**Wired a version-matched `kotlin-reflect.jar` into the compiler-plugin's test legs and added a permanent acceptance test proving the measured present/absent `kotlin-reflect.jar` boundary against a genuinely Kettle-derived class, then closed Phase 78 with all three KREFLECT requirements ticked.**

## Performance

- **Duration:** ~90 min
- **Completed:** 2026-10-09
- **Tasks:** 3/3
- **Files modified:** 6 (1 production build config, 1 new test, 3 planning docs hand-edited, 1 new gate-evidence doc)

## Accomplishments
- `kettle-compiler-plugin/build.gradle.kts` now resolves `org.jetbrains.kotlin:kotlin-reflect:$kotlinVersion` through a new `kotlinReflectProbe` detached, non-transitive configuration and injects its resolved path into `test`/`testKt19`/`testKt20` via `-Dkettle.kotlinReflect.jar` -- verified to resolve to exactly one coordinate (no hardcoded version literal, no accidental pull from `kotlin-compiler`'s own transitive `kotlin-reflect:1.6.10`) and configuration-cache clean
- New `KReflectRichSurfaceAcceptanceTest` (2 tests) compiles one Scala consumer once, then runs it twice against a genuinely Kettle-derived (in-place-patched) `Box` class:
  - **With `kotlin-reflect.jar` present:** `KClass.getMembers`/`KCallable.getParameters`/`.getReturnType`/`.call(...)`/`.callBy(...)` all succeed, returning the exact measured value predicted by the research Addendum: `"doubled,equals,hashCode,toString,triple,value|1|kotlin.Int|15|15"`
  - **With the jar absent:** the identical call throws `kotlin.jvm.KotlinReflectionNotSupportedError` in its cause chain; the lightweight `KClass.getSimpleName`/`.isInstance` surface (`"Box|true"`) still works with no jar at all
  - Green on `test`, `testKt19`, `testKt20` -- zero `kotlin-line-exclusions` ledger entries needed
- Phase gate run across `kettle-mapper`/`kettle-compiler-plugin`/`kettle-testkit`/`testKt19`/`testKt20`: the only failures are the two long-standing pre-existing `kettle-testkit` classes (`DataObjectFixtureTest`, `RequestBodyFixtureTest`), independently reproduced on the pre-phase commit `ad62f53a` in a disposable `git worktree` (not merely cited from STATE.md history)
- Phase 78 closed: `REQUIREMENTS.md` KREFLECT-01/02/03 all ticked `[x]` Complete; `ROADMAP.md` shows Phase 78 `[x]` complete with both plans ticked; `STATE.md` status/`stopped_at`/`last_updated`/`last_activity` all hand-edited, file grew (not shrank), confirmed via `git diff --stat`

## Task Commits

Each task was committed atomically:

1. **Task 1: Wire a version-matched kotlin-reflect.jar into the compiler-plugin test legs** - `b3e0d5b1` (build)
2. **Task 2: Rich kotlin-reflect surface acceptance test, jar present vs absent** - `7785f727` (test)
3. **Task 3: Phase gate and closing bookkeeping** - committed as part of this plan's own metadata commit (see below; REQUIREMENTS.md/ROADMAP.md/STATE.md/78-GATE-EVIDENCE.md/78-02-SUMMARY.md are hand-edited bookkeeping, not production code, per this plan's own spec)

## Files Created/Modified
- `kettle-compiler-plugin/build.gradle.kts` - `kotlinReflectProbe` detached configuration + `-Dkettle.kotlinReflect.jar` wiring in `configureKettlePluginTest()`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectRichSurfaceAcceptanceTest.kt` - the present/absent `kotlin-reflect.jar` boundary acceptance test (2 tests)
- `.planning/phases/78-kfunctionn-type-mapping-fix-reflect-fallthrough-confirmation/78-GATE-EVIDENCE.md` - phase gate evidence: all 4 roadmap success criteria PASS, the two pre-existing failures proven pre-existing
- `.planning/REQUIREMENTS.md` - KREFLECT-01/02/03 ticked Complete, Traceability table updated, footer updated
- `.planning/ROADMAP.md` - Phase 78 marked complete (both plans ticked), Progress paragraph rewritten for closure
- `.planning/STATE.md` - new `PHASE 78 CLOSED` status entry prepended to the existing narrative chain (old entry preserved as a nested `Previously:` paragraph), `stopped_at`/`last_updated`/`last_activity` updated

## Decisions Made
- Treated this acceptance test as a GREEN-first regression fixture (per `kettle-regression-fixture-green-first`), not RED-first TDD -- the behaviour it proves was already measured in the research Addendum's own throwaway spike; no production code change was expected or needed, and none was
- Independently reproduced the two pre-existing `kettle-testkit` gate failures on the exact pre-phase commit (`ad62f53a`) via a disposable `git worktree`, rather than relying solely on `STATE.md`'s own documented history of the same two failures across many prior phases -- stronger evidence for `78-GATE-EVIDENCE.md`

## Deviations from Plan

None - plan executed exactly as written. Both the Gradle wiring and the new acceptance test worked on the first attempt with the exact values the plan's `planner_notes` predicted from the research Addendum; no mapper-level discrepancy was found (that discrepancy class was already fully handled by 78-01).

## Issues Encountered

**Gradle `--tests` CLI filtering appeared not to narrow the `testKt19`/`testKt20` custom Test tasks** during intermediate verification runs (the full per-line suites ran instead of just the new test class) -- not a correctness problem, since the full-suite runs were themselves green and included the new test class's PASSED results (confirmed via `grep` against the full, unfiltered build logs rather than relying on truncated `tail` output). Re-ran `testKt20` with `--rerun` and confirmed `KReflectRichSurfaceAcceptanceTest`'s two tests explicitly PASSED in that fresh execution; `testKt19`'s equivalent result was UP-TO-DATE from an earlier fully-green unfiltered run. Not pursued further since it does not affect the correctness of the delivered test or the gate's conclusion.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 78 is fully closed: KREFLECT-01/02/03 all Complete, 2/2 plans delivered, phase gate PASS (two pre-existing, independently-reproduced `kettle-testkit` failures disclosed, not introduced by this phase)
- Phase 79 (Documentation Corrections, KREFLECT-04/05) can proceed directly: `docs/USAGE.md` needs the kotlin-reflect dependency guidance, and `docs/FEATURE_PARITY.md`'s "Reflective callable and property references" row needs the corrected per-operation framing -- both now backed by this phase's real, tested boundary rather than the research's own preliminary measurement
- `docs/FEATURE_PARITY.md` still carries the project owner's pre-existing, unrelated uncommitted edit -- untouched by this plan, as directed; Phase 79 must read the live file at execution time and merge its correction into it
- The KFunctionN-parameter-type-unrepresentable edge case (carried forward from 78-01) remains open and undocumented in `docs/` -- worth a note in Phase 79 if it ever becomes user-visible

---
*Phase: 78-kfunctionn-type-mapping-fix-reflect-fallthrough-confirmation*
*Completed: 2026-10-09*

## Self-Check: PASSED

- FOUND: kettle-compiler-plugin/build.gradle.kts
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectRichSurfaceAcceptanceTest.kt
- FOUND: .planning/phases/78-kfunctionn-type-mapping-fix-reflect-fallthrough-confirmation/78-GATE-EVIDENCE.md
- FOUND: .planning/REQUIREMENTS.md, .planning/ROADMAP.md, .planning/STATE.md
- FOUND commits: b3e0d5b1 (build), 7785f727 (test)
