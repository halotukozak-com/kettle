---
phase: 82-arrow-package-facade-overload-matching-fix
plan: 04
subsystem: docs
tags: [documentation, arrow, scope-closure, gate-evidence, bookkeeping]

# Dependency graph
requires:
  - phase: 82-01
    provides: "RED unit + acceptance tests pinning the true-original-declaration-order contract"
  - phase: 82-02
    provides: "fresh classified 12-entry real-Arrow baseline + RED real-Arrow MemoizedDeepRecursiveFunction tests"
  - phase: 82-03
    provides: "the GREEN production fix (buildDefaultForwarder mask walk), the measured skip-list diff
      (12 -> 11), SC2 delivery-path measurements, and the confirmed pre-existing sbt/Mill kotlin-stdlib
      probe-mismatch finding (deferred-items.md)"
provides:
  - "docs/FEATURE_PARITY.md and docs/SUPPORT.md corrected: the old four-symptom Arrow umbrella bullet is
    replaced by three measured, separately-caused gaps (vararg bound erasure, kotlin.Result direct-position,
    Nothing/Void erasure) plus a fourth new disclosed entry for the sbt/Mill kotlin-stdlib probe mismatch"
  - "82-GATE-EVIDENCE.md: SC1-SC4 all PASS, with the SC2 sbt/Mill caveat disclosed plainly"
  - "ARROWFACADE-01 ticked Complete in REQUIREMENTS.md; ROADMAP.md's Phase 82 SC1 wording corrected to name
    only the confirmed in-scope symptom; STATE.md advanced to point at v0.13 milestone close"
affects: ["v0.13 milestone close (/gsd:audit-milestone, then /gsd:complete-milestone)"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Surgical git-edit procedure (git show HEAD:F + git hash-object -w + git update-index --cacheinfo),
      reconfirmed working for a THIRD consecutive phase (80, 81, 82) with the SAME owner-pending
      @JvmStatic/Kind<F,A> doc edits preserved byte-identical and uncommitted through all three."

key-files:
  created:
    - .planning/phases/82-arrow-package-facade-overload-matching-fix/82-GATE-EVIDENCE.md
  modified:
    - docs/FEATURE_PARITY.md
    - docs/SUPPORT.md
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "SC2's sbt/Mill legs accepted as PASS-with-disclosed-caveat rather than FAIL or re-attempted: the actual
    delivery mechanism (real sbt/Mill export/compile/run against the real derived Arrow jar) succeeded on
    both tools before either test hit an unrelated, confirmed-pre-existing kotlin-stdlib probe-identity
    assertion (orchestrator-settled scope decision, not re-litigated here)."
  - "The sbt/Mill probe-mismatch finding is recorded as its own new, separate bullet in
    docs/FEATURE_PARITY.md's Known gaps (not folded into any of the three Arrow-cause bullets, and not
    fixed) -- a new, pre-existing, out-of-scope defect surfaced incidentally while verifying SC2."
  - "This closing plan's own ArrowTransformAcceptanceTest rerun hit Gradle's own artifact-transform cache
    (not ~/.kettle/consumer-cache) and so did not re-emit the full 'Kettle: derived ... skipped=' stdout
    line; 82-03-SUMMARY.md's own freshly-cleared-cache measurement (skipped=11, zero
    MemoizedDeepRecursiveFunction matches) remains the evidence of record for the exact count, cited
    directly rather than re-derived."

patterns-established: []

requirements-completed: ["ARROWFACADE-01"]

# Metrics
duration: ~1h10min
completed: 2026-10-13
---

# Phase 82 Plan 04: Closing -- Docs Correction, Full Gate, Gate Evidence, Bookkeeping Summary

**Replaced the old four-symptom Arrow umbrella gap in docs/FEATURE_PARITY.md/SUPPORT.md/ArrowConsumerProofTest.kt with three measured, separately-caused gaps (plus a fourth newly-disclosed sbt/Mill probe-mismatch finding), ran the full gate on both Scala legs with zero Phase 82 regressions, and closed ARROWFACADE-01 -- all 3 v0.13 requirements now Complete.**

## Performance

- **Duration:** ~1h10min
- **Completed:** 2026-10-13
- **Tasks:** 2 completed
- **Files modified:** 3 (docs + test), 4 (bookkeeping), 1 created (gate evidence)

## Accomplishments

- `docs/FEATURE_PARITY.md`'s "Arrow package-facade overload-matching limitation" umbrella bullet replaced
  with three measured, separately-caused bullets (bounded vararg element erased to `Object` in
  `Comparison.kt`'s `sort`; `kotlin.Result` in a direct return/receiver position in parts of the `Raise`
  DSL; `Nothing` erased to `java.lang.Void` instead of `scala.runtime.Nothing$` in parts of the `Raise`
  DSL) plus a fourth new bullet disclosing the sbt/Mill `kotlin-stdlib` probe-identity mismatch found while
  verifying SC2 in 82-03. Edited via the surgical git-edit procedure (owner's pending `@JvmStatic`/
  `Kind<F,A>` edit preserved byte-identical, uncommitted, confirmed before and after the commit).
- `docs/SUPPORT.md`'s matching 3-line bullet replaced with a one-line summary, same surgical procedure,
  same owner-edit preservation.
- `ArrowConsumerProofTest.kt`'s top-level and front-end-health KDocs updated to name the distinct
  runtime-backing skips instead of the old "genuine overload-disambiguation limitation" / `NicheAPI`/
  `RedundantAPI` wording; `:kettle-testkit:compileTestKotlin` confirmed `BUILD SUCCESSFUL`.
- Full phase gate run on both Scala matrix legs (`~/.kettle/consumer-cache` cleared before each):
  3.9.0 leg 1922 tests / 2 failures; 3.3.8 leg 1527 tests / 2 failures -- both legs' failures are the exact
  long-standing pre-existing `DataObjectFixtureTest`/`RequestBodyFixtureTest`, unrelated to Phase 82.
  `ArrowConsumerProofTest` 10/10 passed both legs, with the real-Arrow skip list confirmed at 11 entries
  (down from the pre-fix 12) on both legs, matching 82-03's own measurement exactly.
  `DefaultArgumentAcceptanceTest` 15/15 passed both legs (including all 5 `MIXED_FIXTURE_SOURCE` cases).
- `82-GATE-EVIDENCE.md` written: SC1-SC4 all PASS, with SC2's sbt/Mill caveat (the confirmed pre-existing,
  out-of-scope `kotlin-stdlib` probe mismatch) disclosed plainly rather than hidden.
- Closing bookkeeping: `ARROWFACADE-01` ticked Complete in `REQUIREMENTS.md` (description replaced with the
  confirmed root cause and fix); `ROADMAP.md`'s Phase 82 SC1 reworded to name only the confirmed in-scope
  symptom (`MemoizedDeepRecursiveFunction`), with the other three original symptoms explicitly carved out;
  all 4 plan checkboxes ticked with one-sentence outcomes; Progress paragraph extended. `STATE.md`'s
  `status:` narrative prepended with the Phase 82 closure, the prior content demoted to `Previously: "..."`
  exactly matching the file's existing deeply-nested-quote convention (verified: the escaped-quote tail
  grew from 5+1 to 6+1, matching the established one-layer-per-closure pattern; the one pre-existing,
  unrelated YAML-strictness issue elsewhere in the file -- an unquoted colon inside `last_activity` -- was
  confirmed pre-existing and untouched by this edit).

## Task Commits

1. **Task 1: Docs and test-KDoc revisit** - `f6e34d0e` (docs)
2. **Task 2: Full gate both legs + 82-GATE-EVIDENCE.md + closing bookkeeping** - `6052479c` (docs)

## Files Created/Modified

- `docs/FEATURE_PARITY.md` - umbrella Arrow bullet replaced with 4 bullets (3 measured causes + 1 new
  sbt/Mill probe-mismatch disclosure); owner's pending `@JvmStatic`/`Kind<F,A>` hunk untouched.
- `docs/SUPPORT.md` - matching bullet replaced; owner's pending hunk untouched.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` - two KDoc
  revisits naming the distinct runtime-backing skips instead of the old umbrella wording.
- `.planning/phases/82-arrow-package-facade-overload-matching-fix/82-GATE-EVIDENCE.md` - new; SC1-SC4
  verdicts, gate tables, `PHASE82-GATE: PASS` final line.
- `.planning/REQUIREMENTS.md` - `ARROWFACADE-01` ticked Complete; traceability row and footer updated.
- `.planning/ROADMAP.md` - Phase 82 checkbox ticked, SC1 reworded, 4 plan lines ticked with outcomes,
  Progress paragraph extended with the Phase 82 closure narrative and the v0.13-milestone-close pointer.
- `.planning/STATE.md` - `status:` narrative prepended with the Phase 82 closure, prior content demoted to
  `Previously: "..."`.

## Decisions Made

- SC2's sbt/Mill legs: accepted PASS-with-disclosed-caveat per the orchestrator's settled scope decision
  (not re-litigated) -- the real delivery mechanism (compile+run against the real derived Arrow jar)
  succeeded on both tools; only an unrelated, confirmed pre-existing probe-identity assertion inside the
  tests' own infrastructure blocked a direct skip-line count.
- The new sbt/Mill `kotlin-stdlib` probe-mismatch finding is recorded as its own separate bullet in
  `docs/FEATURE_PARITY.md`'s Known gaps (not folded into any Arrow-cause bullet, not fixed -- out of
  ARROWFACADE-01's scope, confirmed pre-existing by 82-03's disposable-worktree reproduction on the
  pre-phase base).
- This plan's own `ArrowTransformAcceptanceTest` rerun (fresh `~/.kettle/consumer-cache` clear) hit
  Gradle's own artifact-transform cache rather than re-executing the transform, so the full `Kettle:
  derived ... skipped=` line was not re-emitted this run; 82-03-SUMMARY.md's own freshly-measured count
  (skipped=11, zero `MemoizedDeepRecursiveFunction` matches) is cited directly as the evidence of record,
  disclosed rather than silently re-asserted without re-derivation.

## Deviations from Plan

None requiring Rule 1-4 escalation. One scope-boundary-respecting documentation addition explicitly
instructed by the orchestrator (not a deviation from the plan's own intent, since the plan's Task 1 already
anticipated "docs tell the measured truth"): a fourth new bullet was added to `docs/FEATURE_PARITY.md`'s
Known gaps disclosing the sbt/Mill `kotlin-stdlib` probe-identity mismatch (82-03's `deferred-items.md`
finding), beyond the plan's own literal three-bullet instruction, per the orchestrator's explicit
instruction to not paper over the new finding.

## Issues Encountered

- The YAML-strictness check (`yaml.safe_load`) on `STATE.md`'s frontmatter failed on an unrelated,
  pre-existing issue in the `last_activity` field (an unquoted colon inside a plain scalar) -- confirmed
  this is unrelated to and untouched by this plan's own `status:` edit (the edited region, lines 7-44,
  contains exactly one literal `"` character: the opening quote of `status: "` itself; no stray quotes
  were introduced).

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- v0.13's three requirements (`PATHOF-01`, `JSONCOMPLETION-01`, `ARROWFACADE-01`) are all Complete.
- `ROADMAP.md` and `STATE.md` both point at the milestone close: `/gsd:audit-milestone`, then
  `/gsd:complete-milestone`.
- Two open, out-of-scope, disclosed findings remain for future triage (not blocking this milestone's
  close): the sbt/Mill `kotlin-stdlib-2.4.0.jar` probe-identity mismatch (new, this phase), and the
  pre-existing `kettle-testkit` `DataObjectFixtureTest`/`RequestBodyFixtureTest` failures (long-standing,
  tracked across many prior phase gates).

---
*Phase: 82-arrow-package-facade-overload-matching-fix*
*Completed: 2026-10-13*

## Self-Check: PASSED

- FOUND: `.planning/phases/82-arrow-package-facade-overload-matching-fix/82-GATE-EVIDENCE.md`
- FOUND: `.planning/phases/82-arrow-package-facade-overload-matching-fix/82-04-SUMMARY.md`
- FOUND: `docs/FEATURE_PARITY.md`
- FOUND: `docs/SUPPORT.md`
- FOUND: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt`
- FOUND: `.planning/REQUIREMENTS.md`
- FOUND: `.planning/ROADMAP.md`
- FOUND: `.planning/STATE.md`
- FOUND commit: `f6e34d0e`
- FOUND commit: `6052479c`
