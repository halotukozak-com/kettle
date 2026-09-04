---
phase: 11-retroactive-formalization-row-27-spike
plan: 02
subsystem: testing
tags: [tasty-pickler, generic-constructor-inference, spike, ground-truth, row-27, geninfer]

requires:
  - phase: 11
    provides: 11-01 test hardening + the v1.0 pipeline the spike measures against
  - phase: 8
    provides: 08-06 Picked/Patch/resolvePatches DEFDEF-local self-reference machinery the prototype extends
provides:
  - Row27GroundTruthTest.kt — permanent MEASUREMENT-ONLY record of real scalac's generic primary-constructor TYPEPARAM shape, green on both matrix legs
  - 11-ROW-27-VERDICT.md — a GO verdict with the corrected root cause, exact prototype change list, both-legs regression evidence, and Phase 16 scoping
  - corrected root cause for FEATURE-PARITY row 27 (research hypothesis of a cross-scope SHAREDtype was wrong)
affects: [phase-16-geninfer-02, phase-15-complex-bounds, phase-11 closing plan 11-03]

tech-stack:
  added: []
  patterns:
    - "Verification-first spike: measure real scalac before trusting the research hypothesis; the measurement overturned it"
    - "Throwaway-branch prototype validated by the full both-legs gate + tasty-query read-back + flipped PINNED acceptance tests, then discarded"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Row27GroundTruthTest.kt
    - .planning/phases/11-retroactive-formalization-row-27-spike/11-ROW-27-VERDICT.md
  modified: []

key-decisions:
  - "GO verdict: prototype makes new Box(x) / bare Box(x) infer on both legs with ZERO regressions, ZERO golden-byte movement"
  - "Research hypothesis corrected: real scalac writes a FRESH ctor TYPEPARAM + TYPEREFdirect (DEFDEF-local 08-06 mechanism), NOT a cross-TEMPLATE/DEFDEF SHAREDtype — the fix is smaller and safer than the roadmap assumed"
  - "Row27GroundTruthTest KEPT in the tree permanently (documents Phase 16's target); prototype branch DELETED"
  - "Generic data-class companion apply already infers on baseline — the defect is primary-constructor-specific, no companion-apply work needed in Phase 16"

patterns-established:
  - "Primary constructor should be pickled exactly like a generic method (own patchScopeCounter scope, labelled TYPEPARAMs, selfAwareTpt param types) — Phase 16 spec is the § Prototype table in 11-ROW-27-VERDICT.md"

requirements-completed: []

duration: ~90min
completed: 2026-08-30
---

# Phase 11 Plan 02: Row 27 Spike Summary

**GO verdict for GENINFER-02: real scalac writes a fresh primary-constructor `TYPEPARAM` + `TYPEREFdirect` (the existing DEFDEF-local 08-06 mechanism, not a cross-scope `SHAREDtype`); the throwaway prototype that pickles the primary constructor like a generic method turned all three PINNED inference cases green on both matrix legs with zero regressions and zero golden-byte movement.**

## Performance

- **Duration:** ~90 min
- **Completed:** 2026-08-30
- **Tasks:** 3/3 committed
- **Files created:** 2 (1 permanent test, 1 verdict doc); 0 production files changed on master

## Accomplishments

- **Measured, on both legs, that the pre-spike root-cause hypothesis was wrong.** `Row27GroundTruthTest` shows real scalac pickles `class Box[T](val x: T)`'s primary constructor with a **fresh `TYPEPARAM` node** (tag 133) and references it from the value parameter via **`TYPEREFdirect`** (a local-symbol byte address) — NOT the `SHAREDtype` back-reference to the class-level `TYPEPARAM` that 11-RESEARCH.md and the acceptance-test KDoc assumed. `Pair[A, B]` carries two independent fresh `TYPEPARAM`s.
- **Prototyped the fix on a throwaway branch and proved it.** Making `primaryConstructor` pickle itself exactly like a generic method (own `patchScopeCounter` scope, labelled `TYPEPARAM`s, `selfAwareTpt` param types) is a ~53-line change to one function + one call site — all DEFDEF-local, no cross-`TEMPLATE`/`DEFDEF` bookkeeping, no `Scala3TypeMapping.kt` change.
- **Full both-legs regression run: clean.** `./gradlew build --continue` green on `3.8.4` (6m47s) and `3.3.8` (6m24s); `TastyQueryReadBackTest` green both legs; both showcases rebuilt clean on both consumer legs (3.3.8 via `run.sh`, 3.8.4 via `scala-cli --scala 3.8.4`). **0 newly-red tests, 0 golden-byte movement.**
- **Answered the bonus sub-question:** the generic data-class companion `apply` already infers on the unmodified baseline (both legs) — it goes through `defDef`, which already has the 08-06 machinery, so it never had the defect.
- **Prototype branch deleted;** `master`'s `Scala3TreePickler.kt` / `Scala3TypeMapping.kt` byte-identical to pre-plan state. No requirement IDs ticked.

## Task Commits

1. **Task 1: Ground-truth measurement** - `148f414` (test)
2. **Task 2: Throwaway-branch prototype + validation (a)-(e)** - `c4b8269` (on deleted branch `spike/row-27-shared-typeparam`, was `c4b8269`)
3. **Task 3: Both-legs regression run + verdict + branch deletion** - `df9fe3d` (docs)

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Row27GroundTruthTest.kt` — permanent, MEASUREMENT ONLY, no requirement ID; records the ctor `TYPEPARAM` + `TYPEREFdirect` shape for `Box[T]` and `Pair[A, B]`, green on 3.3.8 and 3.8.4 independently.
- `.planning/phases/11-retroactive-formalization-row-27-spike/11-ROW-27-VERDICT.md` — the GO verdict, six mandated sections, per-leg answer, named-tripwire regression table, Phase 16 change list.

## Key measurements for the closing plan / Phase 16

- **GO / NO-GO:** GO. One-liner: real scalac uses a fresh ctor `TYPEPARAM` + `TYPEREFdirect` (DEFDEF-local), the prototype replicating that makes row 27 inference work on both legs with no regressions.
- **Per-leg `SHAREDtype`/inference-acceptance answer:** on 3.3.8: yes, on 3.8.4: yes.
- **Newly-red tests:** 0 total — 0 expected golden-byte movement, 0 genuine semantic regressions.
- **Generic data-class `apply`:** infers on baseline AND prototype, both legs — defect is `primaryConstructor`-specific.
- **No requirement IDs ticked; no production code merged** (spike branch deleted).

## Decisions Made

- **Corrected the research hypothesis rather than force the plan's stated assertions.** Task 1's `<behavior>` asserted the constructor clause is `SHAREDtype`; the first run measured `TYPEPARAM` (133). The test was rewritten to assert measured reality (see Deviations). This is the whole point of a measurement spike — "record what you measure, do not bias toward go".
- **Kept `Row27GroundTruthTest` permanently** (CONTEXT gives discretion; it documents Phase 16's target and costs nothing).
- **`constructorLevelTypeParamLegacy` shim** on the prototype branch only, to keep the diff reversible — flagged for deletion in the real implementation.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Task 1's specified assertion encoded a wrong hypothesis**
- **Found during:** Task 1 (first `./gradlew :kettle-tasty-emitter:test -PscalaTestVersion=3.8.4` run)
- **Issue:** The plan's `<behavior>` and `<action>` for Task 1 assert the primary-constructor type-parameter clause child is `TastyFormat.SHAREDtype()`. Real scalac (both legs) writes a fresh `TastyFormat.TYPEPARAM()` (133) there and shares the symbol via `TYPEREFdirect` from the parameter *uses*. The `<acceptance_criteria>` require the test green on both legs, which is impossible with the wrong assertion.
- **Fix:** Rewrote the three `@Test` methods and the class KDoc to assert the measured shape (fresh `TYPEPARAM`, `TYPEREFdirect` param reference, `SHAREDtype` only for interned bounds). The `<behavior>` intent — "record the cross-scope symbol-sharing mechanism real scalac uses" — is fully served; only the predicted tag was wrong. The correction is prominently documented in the test KDoc and in 11-ROW-27-VERDICT.md § "Measured ground truth", and it *strengthens* the GO case (the fix is DEFDEF-local, not architectural).
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Row27GroundTruthTest.kt`
- **Verification:** green on `-PscalaTestVersion=3.8.4` and `-PscalaTestVersion=3.3.8` independently; full gate green on both legs.
- **Committed in:** `148f414` (Task 1 commit)

**2. [Rule 3 - Blocking] Prototype scope reduced vs. the plan's step list**
- **Found during:** Task 2
- **Issue:** The plan's `<action>` steps 1 & 3 call for changing `classLevelTypeParam()` to `Picked` and threading `Picked` through intermediate helpers, on the assumption of a cross-`TEMPLATE`/`DEFDEF` share. Deviation 1's measurement shows the share is DEFDEF-local (the ctor references its *own* fresh `TYPEPARAM`), so only `primaryConstructor()` + the one `pickleClass` call site need to change — exactly like 08-06's `defDef`.
- **Fix:** Prototyped the minimal DEFDEF-local change only. `classLevelTypeParam` untouched; no intermediate threading.
- **Files modified:** `kettle-tasty-emitter/.../Scala3TreePickler.kt` (throwaway branch only — deleted)
- **Verification:** full `./gradlew build --continue` gate green both legs; `TastyQueryReadBackTest` green both legs; both showcases clean both consumer legs.
- **Committed in:** `c4b8269` (deleted branch)

---

**Total deviations:** 2 auto-fixed (1 bug — wrong hypothesis in plan; 1 blocking — scope reduction from the measurement).
**Impact on plan:** Both deviations are the spike doing its job — the measurement overturned the research hypothesis and made the fix smaller. All four GENINFER-01 deliverables produced. No scope creep; no production merge; no requirement ticked.

## Issues Encountered

- None beyond the deviations. Gradle runs were kept strictly sequential (concurrent-build hazard). `scala-cli` was on PATH, so the 3.8.4 showcase consumer leg was measured (not skipped).

## User Setup Required

None.

## Next Phase Readiness

- **11-03 (closing plan):** GENINFER-01 is ready to tick — the verdict doc exists, `Row27GroundTruthTest` is green on both legs. `REQUIREMENTS.md` / `FEATURE-PARITY.md` deliberately untouched by this plan (11-03 owns them). `git stash@{0}` (rogue 11-01 reformat) still pending a drop decision.
- **Phase 16 (GENINFER-02):** can be scoped from 11-ROW-27-VERDICT.md § "What Phase 16 must do" without re-measuring — the exact `Scala3TreePickler.kt` change table, the drafted KDoc paragraph, and the test-update estimate are all there.

## Self-Check: PASSED

- `Row27GroundTruthTest.kt` — FOUND, 3 `@Test`, "MEASUREMENT ONLY" present, green both legs
- `11-ROW-27-VERDICT.md` — FOUND, 6 mandated sections, `GO` first word, per-leg answer, all tripwires named
- `11-02-SUMMARY.md` — FOUND
- Commit `148f414` (Task 1) — FOUND
- Commit `df9fe3d` (Task 3) — FOUND
- `spike/row-27-shared-typeparam` branch — deleted (`git branch --list 'spike/*'` empty)
- `git status --porcelain kettle-tasty-emitter/src/main/` — empty (no production change on master)
- `git status --porcelain .planning/REQUIREMENTS.md .planning/FEATURE-PARITY.md` — empty (untouched)

---
*Phase: 11-retroactive-formalization-row-27-spike*
*Completed: 2026-08-30*
