---
phase: 97-exposed-core-dangling-nested-type-reference-fixes
plan: 05
subsystem: testing
tags: [exposed-core, gate-evidence, regression-attribution, feature-parity, validation]

# Dependency graph
requires:
  - phase: 97-04
    provides: "ExposedCoreRealLibraryConsumerProofTest's three pinned-gap tests flipped to real value assertions"
provides:
  - "A fresh, cache-cleared full-suite gate (97-GATE-EVIDENCE.md) confirming two regressions NOT present on
    the pre-phase base, both traced to KotlinToScala3Mapper.kt's widened nestedDecls visibility filter
    (97-03's Fix 2)"
  - "docs/FEATURE_PARITY.md disclosure of the shipped fix and its measured residuals"
  - "97-VALIDATION.md finalized as blocked, with the phase's own literal success criteria measured green"
affects: ["a future dedicated fix plan for the two regressions, and a re-run closing gate, before
  EXPOSED-01/EXPOSED-02 can be ticked"]

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created:
    - .planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-GATE-EVIDENCE.md
  modified:
    - docs/FEATURE_PARITY.md
    - .planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-VALIDATION.md

key-decisions:
  - "Did NOT fix the two regressions found by the gate, per this plan's own explicit scope guard ('If the
    gate shows a real regression, STOP and report; do not fix production code or edit a test here') -- even
    though the generic executor deviation rules (Rule 1, auto-fix a bug) would normally compel an inline fix,
    this plan's own text takes precedence and explicitly forbids it."
  - "Did NOT tick EXPOSED-01/EXPOSED-02 in REQUIREMENTS.md, and did NOT touch ROADMAP.md's Phase 97
    checkboxes/Progress row or STATE.md's 'complete' framing -- per Task 3's own explicit FAIL-branch
    instruction ('If the verdict is FAIL, finalize VALIDATION with red rows, leave EXPOSED-01/EXPOSED-02
    Pending, STOP, and report'). The ROADMAP premise corrections for EXPOSED-02's wrong 'type parameter'
    wording and SC5's single-Scala-leg wording, which the orchestrator's dispatch prompt described, are
    bundled with 'the ticks' in the plan's own FAIL branch and are therefore deferred to the plan that
    actually closes the phase, not written here against a red gate."
  - "97-VALIDATION.md's frontmatter status is set to 'blocked' (not 'complete'), with wave_0_complete left
    true (Wave 0's own RED-first contracts genuinely did land and go GREEN) -- the block is scoped
    specifically to the gate verdict, not to this phase's own measured scope."

requirements-completed: []

# Metrics
duration: ~95min
completed: 2026-10-22
---

# Phase 97 Plan 05: Closing gate, disclosure, and VALIDATION finalize -- BLOCKED on two confirmed regressions Summary

**A fresh, cache-cleared full-suite gate confirms EXPOSED-01/EXPOSED-02's own literal success criteria are
green against the real, unmodified `exposed-core:1.6.0` jar, but also surfaces two regressions -- NOT
present on the pre-phase base -- in `kettle-compiler-plugin`'s `SealedHierarchyAcceptanceTest` and
`kettle-testkit`'s `Http4kConsumerProofTest`, both traced to 97-03's widened `nestedDecls` visibility filter
in `KotlinToScala3Mapper.kt`. Per this plan's own scope guard, neither regression is fixed here: this closing
plan finalizes `97-VALIDATION.md` as blocked, leaves `EXPOSED-01`/`EXPOSED-02` Pending in `REQUIREMENTS.md`,
and does not touch `ROADMAP.md`/`STATE.md` -- reporting both findings for a dedicated fix plan instead.**

## Performance

- **Duration:** ~95 min (dominated by the ~51-minute full-suite gate plus three base-worktree reproduction
  runs)
- **Started:** 2026-10-22T19:40Z (approx, cache clear + gate launch)
- **Completed:** 2026-10-22T21:05Z (approx)
- **Tasks:** 3 (Task 1 and Task 2 fully completed; Task 3 completed through its explicit FAIL branch --
  VALIDATION finalized, REQUIREMENTS/ROADMAP/STATE correctly left untouched, STOP and report)
- **Files modified:** 3 (1 created, 2 modified)

## Accomplishments

- Ran the fresh, cache-cleared full-suite gate named by the plan
  (`:kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test
  :kettle-compiler-plugin:test :kettle-testkit:test :kettle-coroutines-runtime:test
  :kettle-gradle-plugin:test --rerun-tasks --continue`): `BUILD FAILED in 50m 52s`, 2432 tests total, 5
  failures.
- Re-confirmed SC1/SC2/SC3/SC4/SC5 (EXPOSED-01/EXPOSED-02's own literal call shapes) all GREEN against the
  real, unmodified `exposed-core:1.6.0` jar -- `ExposedCoreRealLibraryConsumerProofTest` 5/5 PASSED, quoting
  `"users|id|50"`, `"EqOp|true|5"`, `"PlusOp|true"`.
- Attributed all 5 gate failures via disposable detached base worktrees
  (`cb061a2b1af179e2272b8ee108fe85609ec210ff`): 3 reproduce byte-for-byte (the standing
  `KettleKmpGroundTruthDualTargetTest`/`MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest`
  baseline cluster); 2 do NOT reproduce -- confirmed regressions.
- Root-caused Regression 1 (`SealedHierarchyAcceptanceTest`) precisely: 97-03's widened `nestedDecls` filter
  in `KotlinToScala3Mapper.kt` (`it.visibility == KVisibility.PUBLIC || it.kind == KDeclKind.CLASS || it.kind
  == KDeclKind.INTERFACE`) is a boolean-precedence bug that admits ANY nested `CLASS`/`INTERFACE` regardless
  of visibility (including Kotlin-`private`, a genuinely JVM-`private` nested classfile), not only
  `INTERNAL` ones as `97-RESEARCH.md`/`97-02-SUMMARY.md` intended. The test fixture's `private data class
  Leaf` is now wrongly admitted as a mappable sealed child, silencing the refuse-to-seal diagnostic the test
  pins.
- Confirmed Regression 2 (`Http4kConsumerProofTest`) reproduces only on HEAD (real http4k-core's `ParamMeta`
  sealed data-object children now wrongly refused as `NESTED_CLASS`), traced to the same diff region, but did
  not isolate its exact causal chain within this plan's time budget (recorded as such, not guessed).
- Removed the base worktree and confirmed `git worktree list` clean.
- `docs/FEATURE_PARITY.md`: removed the two `Table`/`UuidVersion` and `ComparisonOp`/`OpBoolean` Known-gap
  bullets, added the fix row to the Engine fidelity and interop fixes table, and disclosed the three
  measured-but-untouched residuals (`ForUpdateOption`, the delegated-property DSL, the other
  `NESTED_CLASS`-refused `OBJECT`/`ENUM_CLASS` declarations).
- `97-VALIDATION.md` finalized: Per-Task Verification Map rows all flipped to green (the phase's own measured
  scope), Wave 0 checkboxes ticked, a Scope Decision section added, and a new "Gate Verdict — BLOCKED, not
  closed" section added documenting why closure does not proceed despite the phase's own criteria being
  green.
- Recovered from a self-inflicted evidence-gathering mistake: a targeted `--tests` diagnostic rerun against
  `kettle-testkit` on the main working tree (used only to re-read the Http4k failure's full assertion
  message) overwrote that module's fresh-gate JUnit XML. Restored by re-running the full `:kettle-testkit:test`
  module fresh (cache cleared again, `--rerun-tasks`); the restored run reproduced the exact same counts
  (348 tests, 1 failure, 1 skip) and the exact same single failing test, so the restored XML is used as this
  module's gate evidence, with the recovery documented in `97-GATE-EVIDENCE.md` itself.

## Task Commits

Each task was committed atomically:

1. **Task 2 (run first, ahead of the gate): FEATURE_PARITY disclosure** - `a74b5f5e` (docs)
2. **Task 1: Fresh full-suite gate, base attribution, 97-GATE-EVIDENCE.md** - `4bdcbb8a` (docs)
3. **Task 3 (FAIL branch): finalize VALIDATION as blocked** - `910e6ff0` (docs)

**Plan metadata:** this SUMMARY's own commit (docs, to follow)

## Files Created/Modified

- `.planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-GATE-EVIDENCE.md` - New. Full
  per-module counts, SC1-SC5 re-confirmation, real-library generality table, the two regressions'
  root-cause writeups, failure attribution table, known residuals, `PHASE97-GATE: FAIL` verdict.
- `docs/FEATURE_PARITY.md` - Two Known-gap bullets removed, one fix row added to the Engine fidelity table,
  three residual bullets added.
- `.planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-VALIDATION.md` - Finalized as
  `status: blocked`; Per-Task Verification Map green; Wave 0 checkboxes ticked; Scope Decision and Gate
  Verdict sections added; Sign-Off marked NOT approved, citing the blocking regression.

**NOT modified by this plan** (per the FAIL-branch instruction): `.planning/REQUIREMENTS.md`,
`.planning/ROADMAP.md`, `.planning/STATE.md`.

## Decisions Made

See `key-decisions` in the frontmatter above. In short: no inline fix for the two regressions (scope guard
overrides the generic auto-fix rule for this specific closing plan), no requirement/roadmap/state edits
against a FAIL gate, and `97-VALIDATION.md`'s frontmatter status set to `blocked` rather than `complete`.

## Deviations from Plan

### Auto-fixed Issues

None — per the plan's own explicit instruction, the two regressions found during Task 1 were NOT auto-fixed
despite otherwise qualifying as Rule 1 (bug) territory; the plan's scope guard explicitly overrides the
generic deviation rules for this closing plan.

### Process deviation (disclosed, not a code change)

**1. Evidence-destroying targeted rerun, self-corrected within the same task**
- **Found during:** Task 1, while investigating the `Http4kConsumerProofTest` failure's full assertion
  text.
- **Issue:** Ran `./gradlew :kettle-testkit:test --tests '*Http4kConsumerProofTest...*' --rerun --info`
  directly against the main working tree (not a worktree) to read the full failure message. This overwrote
  `kettle-testkit/build/test-results/test/` with only that one test class's result, destroying the
  318-test-class fresh-gate evidence for the rest of the module.
- **Fix:** Re-ran the full `:kettle-testkit:test` module fresh (`rm -rf ~/.kettle/consumer-cache`,
  `--rerun-tasks --continue`) before writing any evidence from it. The restored run reproduced the exact
  same counts (348 tests, 1 failure, 1 skip) and the exact same single failing test as the original full-gate
  pass through this module, so the restored XML is used as this module's evidence, with the recovery
  documented directly in `97-GATE-EVIDENCE.md`'s own "Gate command, base hash, HEAD hash" section.
- **Verification:** Counts matched exactly (348/1/0/1) before and after; the restored XML's single failing
  test is the identical `Http4kConsumerProofTest` method with the identical assertion text.
- **Committed in:** `4bdcbb8a` (the evidence file documents this inline; no separate commit needed, since
  no committed artifact was ever built from the clobbered intermediate state)

---

**Total deviations:** 0 code deviations; 1 disclosed process mistake, self-corrected before any evidence was
written or committed, documented transparently rather than silently re-run.

## Issues Encountered — the two confirmed regressions (full detail in 97-GATE-EVIDENCE.md)

1. **`SealedHierarchyAcceptanceTest > a hierarchy with a nested subclass is emitted OPEN with a diagnostic,
   never falsely sealed`** — PASSES on the pre-phase base `cb061a2b`, FAILS on this plan's HEAD. Root cause
   precisely identified: `KotlinToScala3Mapper.kt`'s widened `nestedDecls` visibility filter (97-03's Fix 2)
   admits a Kotlin-`private` nested `CLASS`/`INTERFACE` unconditionally, not only `INTERNAL` ones as intended
   — a boolean-precedence bug (`it.kind == KDeclKind.CLASS || it.kind == KDeclKind.INTERFACE` is OR'd in
   without a visibility guard). The likely correct fix (not applied here) is
   `it.visibility == KVisibility.PUBLIC || (it.visibility == KVisibility.INTERNAL && (it.kind ==
   KDeclKind.CLASS || it.kind == KDeclKind.INTERFACE))`.
2. **`Http4kConsumerProofTest > the real http4k-core jar's sealed data object hierarchies survive mapping`**
   — PASSES on the pre-phase base, FAILS on HEAD. Confirmed a genuine regression in the same diff region; the
   exact causal chain from the filter change to these 7 newly-refused `OBJECT`-kind sealed children was not
   isolated within this plan's time budget (recorded honestly as unmeasured, not guessed).

Both are reported, not fixed, per this plan's own scope guard. **The orchestrator or user should scope a
dedicated fix plan for both regressions before any future attempt re-runs this phase's closing gate.**

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- **Phase 97 is NOT closed.** `EXPOSED-01`/`EXPOSED-02` remain `Pending` in `REQUIREMENTS.md` (confirmed via
  the plan's own precondition grep, both returning count 1 / unticked, both traceability rows `Pending`,
  both before AND after this plan ran — this plan made no edit to that file).
- `ROADMAP.md`'s Phase 97 Progress row remains `0/5 | Not started | -` and its summary/plan checkboxes remain
  unticked — not touched by this plan.
- `STATE.md` remains at its pre-plan status (Phase 96 complete) — not touched by this plan.
- A new plan (likely `97-06`) is needed to fix the two regressions in `KotlinToScala3Mapper.kt`'s
  `nestedDecls` filter, re-verify `SealedHierarchyAcceptanceTest`/`Http4kConsumerProofTest` plus the rest of
  this phase's own tests, and then re-run a fresh full-suite gate before a (new) closing plan can tick
  EXPOSED-01/EXPOSED-02.

---
*Phase: 97-exposed-core-dangling-nested-type-reference-fixes*
*Completed: 2026-10-22 (plan execution complete; phase itself remains BLOCKED pending a fix plan)*

## Self-Check: PASSED
- FOUND: .planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-GATE-EVIDENCE.md
- FOUND: docs/FEATURE_PARITY.md (git show HEAD:docs/FEATURE_PARITY.md confirms the fix row and residual bullets)
- FOUND: .planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-VALIDATION.md (status: blocked)
- FOUND commit: a74b5f5e
- FOUND commit: 4bdcbb8a
- FOUND commit: 910e6ff0
- CONFIRMED: `git diff --stat cb061a2b1af179e2272b8ee108fe85609ec210ff..HEAD -- '*/src/main/*'` lists exactly `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- CONFIRMED: REQUIREMENTS.md EXPOSED-01/EXPOSED-02 still `[ ]`/Pending after this plan (precondition held, matched expectation, no tick made)
