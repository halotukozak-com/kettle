---
phase: 123-test-fixture-production-duplication-cleanup
plan: 04
subsystem: testing
tags: [gradle, junit5, worktree-gate, dedup, scope-guard]

requires:
  - phase: 123-01
    provides: "DEDUP-01/02 widened MetadataReader.kt helpers, 7 test-fixture copies deleted"
  - phase: 123-02
    provides: "urlClassLoaderOf shared factory in kettle-util; kettle-testkit + ScalaOracle migrated"
  - phase: 123-03
    provides: "9 kettle-compiler-plugin URLClassLoader( sites migrated; hazard-excluded grep-to-zero"
provides:
  - "Two-detached-worktree before/after proof: 5/5 gate modules byte-identical per-testcase"
  - "Scope guard: phase src diff = 26 declared files + 1 named/excluded foreign commit (3325ca26)"
  - "deferred-items.md: 6-site/3-file DEDUP-04 hazard deferral + 3 follow-up candidates"
  - "DEDUP-01, DEDUP-02, DEDUP-04 marked Complete in REQUIREMENTS.md"
affects: [124-model-mapper-core-duplication-cleanup, 129-milestone-closure]

tech-stack:
  added: []
  patterns: ["two-detached-worktree phase-wide before/after gate", "foreign-commit-by-SHA scope exclusion"]

key-files:
  created:
    - .planning/phases/123-test-fixture-production-duplication-cleanup/123-GATE-EVIDENCE.md
    - .planning/phases/123-test-fixture-production-duplication-cleanup/deferred-items.md
  modified:
    - .planning/REQUIREMENTS.md

key-decisions:
  - "Attributed the 2 extra scope-guard paths (RuntimeBackingSidecarFormat.kt, RuntimeBackingSpecCodec.kt) entirely to foreign commit 3325ca26, excluded explicitly rather than treated as a discrepancy"
  - "Ran both worktrees' module sequences in parallel (not serialized) after confirming zero DerivedJarCache/defaultCacheRoot hits in the 5 gate modules"
  - "Treated DerivedStdlibSelfConsistencyTest.kt:57's URLClassLoader( grep hit as a stale KDoc comment, not a real construction site, after direct read confirmation"

patterns-established:
  - "Session-scratchpad TSV extraction script (extract.sh) for per-testcase JUnit XML diffing, reusable by future closing gates"

requirements-completed: [DEDUP-01, DEDUP-02, DEDUP-04]

duration: 36min
completed: 2026-11-05
---

# Phase 123 Plan 04: Closing Gate — Two-Worktree Before/After Proof Summary

**Two-detached-worktree before/after gate across 5 modules (2,964 total testcases: 152+44+371+666+731) shows byte-identical PASS/FAIL/SKIP outcomes on every module, clearing DEDUP-01/02/04 for closure.**

## Performance

- **Duration:** 36 min
- **Started:** 2026-11-05T17:13:00Z (approx, right after the foreign commit 3325ca26 landed)
- **Completed:** 2026-11-05T17:49:31Z
- **Tasks:** 2
- **Files modified:** 3 (1 created evidence file, 1 created deferred-items file, 1 modified REQUIREMENTS.md)

## Accomplishments
- Proved zero behavior change for the whole phase: `kettle-metadata-frontend` (152 tests), `kettle-consumer`
  (44), `kettle-testkit` (371, 1 pre-existing skip reproduced identically both sides), `kettle-compiler-plugin`
  (666), `kettle-tasty-emitter` (731) — all byte-identical per-testcase between PHASE_BASE (`388d2b84`) and
  PHASE_HEAD (`3325ca26`).
- Scope guard resolved cleanly: the phase's own `src` diff touches exactly its 26 declared files; the only
  2 extra paths are both attributed to one named, excluded foreign commit (`3325ca26`, a separate, explicit,
  already-verified `String`→`NonEmptyString` migration finish, not a Phase 123 commit).
- Re-confirmed on PHASE_HEAD: DEDUP-01 (`AnnotationNode.value` has exactly one definition), DEDUP-02
  (`METADATA_DESC` has exactly one definition), and DEDUP-04's hazard-excluded grep-to-zero (only
  `urlClassLoaderOf`'s own body and one stale KDoc-comment false-positive remain outside the 3 deferred
  hazard files).
- Recorded the 6-site/3-file DEDUP-04 hazard deferral durably in `deferred-items.md` with its exact
  migration path and preconditions, plus 3 out-of-scope follow-up candidates surfaced across the phase's
  own SUMMARYs.
- Closed DEDUP-01, DEDUP-02, DEDUP-04 in `REQUIREMENTS.md` against the passing gate, with DEDUP-04's
  corrected scope (21 real sites / 15 files, not the original 23/14 estimate) stated inline.

## Task Commits

Each task was committed atomically:

1. **Task 1: Two-worktree before/after gate over the 5 phase modules + scope guard** - `befb7aae` (docs)
2. **Task 2: Record the deferred hazard sites and close DEDUP-01/02/04** - `3e2e158c` (docs)

_Note: no code changes in this plan — both tasks are planning/evidence bookkeeping, per the plan's own
`type="auto"` docs-only task design._

## Files Created/Modified
- `.planning/phases/123-test-fixture-production-duplication-cleanup/123-GATE-EVIDENCE.md` - full gate
  evidence: SHAs, pre-flight, scope guard, cache check, per-module table (base/head BUILD + test counts),
  hazard-excluded re-confirmation greps, kettle-util head-only disclosure, verdict
- `.planning/phases/123-test-fixture-production-duplication-cleanup/deferred-items.md` - the 6 deferred
  DEDUP-04 hazard sites with migration path/preconditions, plus 3 out-of-scope follow-up candidates
- `.planning/REQUIREMENTS.md` - DEDUP-01/02/04 checkboxes and traceability-table rows flipped to
  `[x]`/`Complete`; DEDUP-04's entry gained a one-sentence scope-correction note

## Decisions Made
- **Foreign commit attribution:** the scope guard's 2 extra paths were both touched solely by commit
  `3325ca26` (confirmed via `git log --format='%h %s' $PHASE_BASE..$PHASE_HEAD -- <those 2 paths>` returning
  exactly one hit). Per the plan's own instruction and `shared-worktree-foreign-dirty-files`'s precedent
  (Phase 122's `f06e4903`), this is named by SHA and excluded explicitly rather than flagged as a
  discrepancy — it is a real, separately-requested, already-verified fix, not part of DEDUP-01/02/04.
- **Parallel worktree execution:** the cache-sharing check (`grep -rln "DerivedJarCache\|defaultCacheRoot"`
  across the 5 gate modules) returned zero hits, so both trees' module sequences ran in parallel rather
  than serialized, roughly halving wall-clock time versus the serialized fallback the skill describes for
  the cache-sharing case.
- **KDoc false positive:** `DerivedStdlibSelfConsistencyTest.kt:57` matched the hazard-excluded
  `URLClassLoader(` grep but is a comment describing the pre-migration shape, not a live construction site
  (confirmed by direct read). Documented as such in the evidence rather than silently dropped or
  miscounted as a real site.

## Deviations from Plan

None - plan executed exactly as written. The one unplanned finding (the KDoc-comment grep false positive)
was investigated and documented transparently in the evidence file rather than treated as a deviation
requiring a fix, since no source change was warranted.

## Issues Encountered

Waiting on the five sequential Gradle test runs per tree (kettle-testkit ~7min, kettle-compiler-plugin
~14min, kettle-tasty-emitter ~2.5min, plus the two quick modules) was the main time cost. No build
failures, no contention, no stale-XML issues — both worktrees were freshly created with no prior `build/`
directory, so every `TEST-*.xml` presence was itself proof the `--rerun` run executed in this session.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

ROADMAP Phase 123 is now fully closed: all 4 plans complete, all 4 success criteria evidenced (criterion 3
as corrected: 14 actionable sites + helper via `urlClassLoaderOf`, 6 hazard sites deferred), DEDUP-01/02/04
all `Complete` in `REQUIREMENTS.md`. Phase 124 (Model & Mapper Core Duplication Cleanup, independent of
Phase 123) is next and not blocked by anything here. The 6 deferred DEDUP-04 hazard sites remain open,
gated on the concurrent peer session's ASM-wrapper migration landing and an explicit user go-ahead —
tracked in `deferred-items.md`, not silently dropped, and out of scope for Phase 124.

---
*Phase: 123-test-fixture-production-duplication-cleanup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: .planning/phases/123-test-fixture-production-duplication-cleanup/123-GATE-EVIDENCE.md
- FOUND: .planning/phases/123-test-fixture-production-duplication-cleanup/deferred-items.md
- FOUND: .planning/phases/123-test-fixture-production-duplication-cleanup/123-04-SUMMARY.md
- FOUND commit: befb7aae (Task 1)
- FOUND commit: 3e2e158c (Task 2)
