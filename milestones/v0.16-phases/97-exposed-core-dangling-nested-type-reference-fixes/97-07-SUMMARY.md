---
phase: 97-exposed-core-dangling-nested-type-reference-fixes
plan: 07
subsystem: mapper
tags: [kotlin-to-scala3-mapping, nested-class-visibility, sealed-hierarchy, exposed-core, http4k, test-oracle-correction, gate-evidence]

# Dependency graph
requires:
  - phase: 97-exposed-core-dangling-nested-type-reference-fixes (plan 03)
    provides: "The two mapper fixes (refused-nested-type registry; corrected nestedDecls visibility filter) this plan's gate re-confirms"
  - phase: 97-exposed-core-dangling-nested-type-reference-fixes (plan 05)
    provides: "The first closing attempt that found PHASE97-GATE: FAIL with two confirmed regressions"
  - phase: 97-exposed-core-dangling-nested-type-reference-fixes (plan 06)
    provides: "The boolean-precedence fix for Regression 1 (SealedHierarchyAcceptanceTest), plus the root-cause trace that reattributed Regression 2 away from the mapper to the test itself"
provides:
  - "A corrected Http4kConsumerProofTest with no false ParamMeta-sealed-hierarchy premise"
  - "A fresh, cache-cleared full-suite gate (97-GATE-EVIDENCE.md, superseding 97-05's FAIL record): PHASE97-GATE: PASS"
  - "EXPOSED-01/EXPOSED-02 ticked complete in REQUIREMENTS.md"
  - "Phase 97 closed: ROADMAP.md Progress row Complete, dated premise corrections, 97-VALIDATION.md status: closed"
affects: ["Phase 98 (moshi-kotlin), and any future phase touching KotlinToScala3Mapper.kt's nestedDecls filter or NESTED_CLASS refusal loop"]

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt
    - .planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-GATE-EVIDENCE.md
    - .planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Corrected the test, not the mapper: Http4kConsumerProofTest's own premise that org.http4k.lens.ParamMeta is a sealed data-object hierarchy was factually wrong (javap confirms it is an ordinary open class with a public constructor, unlike BodyMode's genuinely sealed public abstract class); the structural NESTED_CLASS refusal of its nested data objects is correct, intentional, pre-existing Kettle behavior, not a regression."
  - "Left ServerConfig in the test's assertion name list untouched -- it generates zero offending entries either way (confirmed via javap: it IS a real Kotlin interface in http4k-core:6.58.0.0, correcting 97-06-SUMMARY's own wrong claim that it doesn't exist), so removing it would be an unverified, unrelated change with no measured basis."
  - "Re-ran the full fresh cache-cleared gate (not a scoped rerun) before writing any evidence, to avoid repeating 97-05's own evidence-destroying targeted-rerun mistake."
  - "Reproduced all 3 standing pre-existing baseline failures on the pre-phase base via a disposable detached worktree before declaring PHASE97-GATE: PASS, rather than trusting their prior-phase attribution alone."

requirements-completed: [EXPOSED-01, EXPOSED-02]

# Metrics
duration: ~65min
completed: 2026-10-22
---

# Phase 97 Plan 07: Correct Http4kConsumerProofTest's false ParamMeta premise, re-gate, close the phase Summary

**Dropped a factually-wrong `ParamMeta`-is-sealed assertion from `Http4kConsumerProofTest` (it is an ordinary
Kotlin `open class`, confirmed via `javap`), re-ran the fresh full-suite gate to `PHASE97-GATE: PASS` (2432
tests, only the 3 standing pre-existing baseline failures), and closed Phase 97 -- ticking
`EXPOSED-01`/`EXPOSED-02`, correcting two wrong premises in `ROADMAP.md`, and finalizing `97-VALIDATION.md`.**

## Performance

- **Duration:** ~65 min
- **Started:** 2026-10-22T23:25+02:00 (21:25 UTC)
- **Completed:** 2026-10-23T00:30+02:00 (22:30 UTC)
- **Tasks:** 3 of 3 planned tasks executed, all three to completion (gate was PASS, so Task 3 proceeded)
- **Files modified:** 6 (1 test file, 5 planning/docs files)

## Accomplishments

- Dropped the `feature.declarationName.startsWith("org.http4k.lens.ParamMeta")` disjunct from
  `Http4kConsumerProofTest`'s `` `the real http4k-core jar's sealed data object hierarchies survive mapping` ``
  test, updated the `assertTrue` message to name only `BodyMode`/`ServerConfig`, and added a dated
  (2026-10-22) correction comment above the filter explaining the real root cause (`ParamMeta` is an ordinary
  `open class`, not `sealed class`; its nested `object`s are correctly, intentionally refused by Kettle's
  long-standing "object nested in a class body is not representable" structural limit). Verified all 14 tests
  in the class green, zero newly-introduced failures (`80ad19da`).
- Re-ran the full, fresh cache-cleared gate (`rm -rf ~/.kettle/consumer-cache`, same 8-module command 97-05
  ran, `--rerun-tasks --continue`): `BUILD FAILED in 49m 23s` due only to the 3 standing pre-existing
  baseline failures (`KettleKmpGroundTruthDualTargetTest`, `MillPluginArrowValidationTest`,
  `SbtPluginArrowValidationTest`). Total 2432 tests, 3 failures, 4 skips -- matching 97-05's own total test
  count exactly, with `SealedHierarchyAcceptanceTest` (8/8, was 1 failure in 97-05's gate) and
  `Http4kConsumerProofTest` (14/14, was 1 failure) both now fully green.
- Reproduced all 3 standing failures byte-for-byte on the pre-phase base
  (`cb061a2b1af179e2272b8ee108fe85609ec210ff`, disposable detached worktree): identical exception text/
  location for `KettleKmpGroundTruthDualTargetTest`, identical sha256 pair for both
  `MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest`. Worktree removed; `git worktree list`
  confirmed clean.
- Rewrote `97-GATE-EVIDENCE.md` in place (superseding 97-05's FAIL record, not appending to it): fresh
  per-module counts, SC1-SC5 re-confirmation with the `EXPOSED-CORE-E2E-1/2/3/4` printed values, a
  "Forensic correction" section tracing both of 97-05's regressions to their real resolutions (97-06's filter
  fix for Regression 1; this plan's test correction for Regression 2), and the final verdict line
  `PHASE97-GATE: PASS`.
- Closed the phase: `EXPOSED-01`/`EXPOSED-02` ticked `[x]` in `REQUIREMENTS.md` (precondition re-confirmed
  `[ ]`/count 1 for both immediately before ticking), traceability rows flipped to `Complete`;
  `ROADMAP.md`'s Phase 97 checkbox ticked with a completion date, Progress row set to `7/7 | Complete |
  2026-10-22`, dated (2026-10-22) premise corrections added under the Goal and SC3 for `OpBoolean`'s wrong
  "type parameter" wording and under SC5 for the "both Scala 3 matrix legs" wording (single leg,
  `kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0`), and the Plans list extended with 97-06/97-07
  (all 7 plans ticked `[x]`); `97-VALIDATION.md` finalized with `status: closed`, Gate Verdict rewritten as
  PASS, Sign-Off approved; `STATE.md`'s `## Current Position` and frontmatter `status` field both updated by
  hand to record Phase 97 complete and the full regression/correction narrative, with `NEXT STEP:
  /gsd:plan-phase 98`.
- Checked `docs/FEATURE_PARITY.md`'s exposed-core disclosure (97-05's `a74b5f5e`) as a safety net: confirmed
  it names only exposed-core constructs (`ForUpdateOption`, the delegated-property DSL, the other
  `NESTED_CLASS`-refused declarations) with zero mention of `ParamMeta`/http4k -- no amendment needed.

## Task Commits

Each task was committed atomically:

1. **Task 1: Correct the test's false ParamMeta premise** - `80ad19da` (test)
2. **Task 2: Fresh full-suite gate, cache-cleared** - `7f258148` (docs)
3. **Task 3: Close the phase** - `f923aaa3` (docs)

**Plan metadata:** this SUMMARY's own commit (docs, to follow)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` - Dropped the
  `ParamMeta` disjunct and its mention in the assertion message; added a dated correction comment. 14/14
  tests green.
- `.planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-GATE-EVIDENCE.md` - Rewritten in
  full: fresh per-module counts (2432 tests, 3 failures, 4 skips), SC1-SC5 re-confirmation, a forensic
  correction section for both of 97-05's regressions, failure attribution table, `PHASE97-GATE: PASS`.
- `.planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-VALIDATION.md` - `status: closed`,
  Gate Verdict section rewritten as PASS, Sign-Off approved.
- `.planning/REQUIREMENTS.md` - `EXPOSED-01`/`EXPOSED-02` ticked `[x]`, traceability rows `Complete`.
- `.planning/ROADMAP.md` - Phase 97 checkbox ticked, Progress row `7/7 | Complete | 2026-10-22`, dated premise
  corrections (EXPOSED-02's wrong "type parameter" wording, single-Scala-leg wording), Plans list extended
  with 97-06/97-07 and all 7 ticked.
- `.planning/STATE.md` - `## Current Position` updated with the full Phase 97 narrative (hand-edited, no
  `gsd-tools state` subcommand invoked); frontmatter `status` field updated with the same narrative, nesting
  Phase 96's prior status under `Previously: ...` per this file's own established convention.

## Decisions Made

See `key-decisions` in the frontmatter above. In short: fix the test (not the mapper), leave `ServerConfig`
untouched (zero measured basis to remove it), re-run the FULL gate fresh rather than a scoped rerun (avoiding
97-05's own evidence-destruction mistake), and independently re-reproduce the 3 standing baseline failures on
the pre-phase base rather than trusting prior phases' attribution alone.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Trimmed the dated correction comment to satisfy the plan's own `grep -c "ParamMeta"` verification**
- **Found during:** Task 1's own `<verify>` block, which expects a LOWER `ParamMeta` occurrence count after
  the edit than before.
- **Issue:** The first draft of the dated correction comment (following the plan's literal action text)
  mentioned `ParamMeta` three times, which, combined with removing only 2 of the file's 10 pre-existing
  mentions (the disjunct and the assertion message), raised the total count from 10 to 11 -- the opposite of
  what the plan's own verify step requires ("a lower count than before").
- **Fix:** Condensed the comment to mention `ParamMeta` exactly once, bringing the file's total count to 9
  (down from 10), while keeping every required fact from the plan's action text (the `javap` evidence, the
  "assertion's premise was wrong" framing, the `83e2d647` qualification-fix causal chain).
- **Verification:** `grep -c "ParamMeta" Http4kConsumerProofTest.kt` -> `9` (was `10`); full class re-run
  still 14/14 green after the trim.
- **Committed in:** `80ad19da` (the final, trimmed comment is what was committed -- no separate commit for
  the draft, which was never committed)

---

**Total deviations:** 1 auto-fixed (Rule 1 -- a self-inflicted verification-count mismatch, caught and fixed
before committing). No scope creep: the trim only shortened prose, no fact from the plan's required comment
content was dropped.

## Issues Encountered

None beyond the deviation above. The gate run itself took the expected ~50 minutes (matching 97-05's own
measured runtime for the same command); no infrastructure issues, no evidence-destroying reruns (unlike
97-05's own documented mistake, deliberately avoided here by running the module list once, start to finish).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- **Phase 97 is closed.** `EXPOSED-01`/`EXPOSED-02` are both `[x]` in `REQUIREMENTS.md`, traceability
  `Complete`. `ROADMAP.md`'s Phase 97 Progress row reads `7/7 | Complete | 2026-10-22`. `97-VALIDATION.md`'s
  Sign-Off is approved.
- Both of exposed-core's measured compile failures are genuinely resolved by two independent mechanisms in
  `KotlinToScala3Mapper.kt`: a `refusedNestedTypeNames` registry propagating refusal to dangling references
  (EXPOSED-01), and a corrected `nestedDecls` visibility filter admitting `PUBLIC`/`INTERNAL` nested
  `CLASS`/`INTERFACE` only (EXPOSED-02). Both are proven together, with zero interaction regression, against
  the real `exposed-core:1.6.0` jar (`ExposedCoreRealLibraryConsumerProofTest`, 5/5 green).
- Disclosed, non-gating residuals remain recorded in `docs/FEATURE_PARITY.md` from 97-05 (unchanged by this
  plan): `ForUpdateOption`'s unemittable nested children, the delegated-property DSL (out of scope since
  Phase 90), and other `NESTED_CLASS`-refused `OBJECT`/`ENUM_CLASS` declarations with no other live carrier.
  None of these block closure; all are explicitly out of this phase's own measured scope.
- `STATE.md`'s `## Current Position` records `NEXT STEP: /gsd:plan-phase 98` (moshi-kotlin — Whole-Jar
  Derivation Robustness), the next independent phase in the v0.16 Community Gap Closure roadmap.
- No regressions or blockers carried forward. `git worktree list` confirms only the main working tree
  remains; `git status --short` is clean except the 5 pre-existing untracked phase directories this plan's
  own standing constraints explicitly exclude from its scope.

---
*Phase: 97-exposed-core-dangling-nested-type-reference-fixes*
*Completed: 2026-10-22*

## Self-Check: PASSED

- `git show 80ad19da -- kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt`
  -- FOUND, diff matches the before/after described above exactly (disjunct and assertion-message mention
  removed, dated correction comment added).
- `git show 7f258148 -- .planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-GATE-EVIDENCE.md`
  -- FOUND.
- `git show f923aaa3 -- .planning/ROADMAP.md .planning/REQUIREMENTS.md .planning/STATE.md .planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-VALIDATION.md`
  -- FOUND, all four files present in that commit's diff.
- `grep -c "^PHASE97-GATE: PASS" .planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-GATE-EVIDENCE.md`
  -- `1`, confirmed.
- `grep -cF "[x] **EXPOSED-01**" .planning/REQUIREMENTS.md` and `grep -cF "[x] **EXPOSED-02**"
  .planning/REQUIREMENTS.md` -- `1` and `1`, confirmed.
- `kettle-compiler-plugin/build/test-results/test/TEST-dev.kettle.plugin.SealedHierarchyAcceptanceTest.xml`
  -- FOUND, `tests="8" failures="0" errors="0"`.
- `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.Http4kConsumerProofTest.xml` --
  FOUND, `tests="14" failures="0" errors="0"`.
- `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.ExposedCoreRealLibraryConsumerProofTest.xml`
  -- FOUND, `tests="5" failures="0" errors="0"`, printed `EXPOSED-CORE-E2E-1/2/3/4` values confirmed via
  direct XML grep.
- Per-module XML counts summed programmatically across all 8 gated modules: `2432` tests, `3` failures
  (all in `kettle-gradle-plugin`), `0` errors, `4` skipped -- matches `97-GATE-EVIDENCE.md`'s own table
  exactly.
- `git worktree list` -- confirmed only the main working tree remains (the disposable base-reproduction
  worktree was removed with `git worktree remove --force` immediately after use).
- `git status --short` -- confirmed clean except the 5 pre-existing untracked phase directories named in
  this plan's own standing constraints (none touched).
