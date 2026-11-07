---
phase: 136-v2-11-residual-mechanical-cleanup
plan: 02
subsystem: build-hygiene
tags: [dedup, asm, kotlin-metadata, kettle-metadata-frontend, worktree-collision]

requires: []
provides:
  - "PHASE_BASE for the phase-wide before/after gate that the closing plan 136-03 runs"
  - "A documented, evidenced collision record for ActualTypeAliasFixtureHygieneTest.kt in deferred-items.md"
affects: ["136-03"]

tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - ".planning/phases/136-v2-11-residual-mechanical-cleanup/deferred-items.md"

key-decisions:
  - "Stopped at Task 1 preflight with zero source edits, per the plan's own collision gate and the dispatch override, rather than editing around or partially executing Task 2"

patterns-established: []

requirements-completed: []

duration: ~8min
completed: 2026-11-07
---

# Phase 136 Plan 02: Residual Metadata-Helper Dedup (DEDUP-10) Summary

**Execution halted at Task 1 preflight before any edit: one of the plan's own 4 target files (`ActualTypeAliasFixtureHygieneTest.kt`) went dirty again seconds before the check, under a live foreign writer; PHASE_BASE is recorded, no code changed.**

PHASE_BASE: 2872fab217b44dfdc8ebe0cbe80b14beac90aaff

## Performance

- **Duration:** ~8 min
- **Started:** 2026-11-07T10:42:00Z
- **Completed:** 2026-11-07T10:44:36Z
- **Tasks:** 1 of 3 (Task 1 preflight only; Tasks 2-3 not executed)
- **Files modified:** 1 (`deferred-items.md`), plus this SUMMARY

## Accomplishments

- Recorded `PHASE_BASE` (`2872fab2`), the before-commit the closing plan 136-03's phase-wide gate needs, exactly as Task 1 step 2 requires even on a preflight stop.
- Caught a genuine worktree collision before it could corrupt an edit: `ActualTypeAliasFixtureHygieneTest.kt`, confirmed clean at plan revision time (`9c525a9a`, 2026-11-07 11:26 CET), had gone dirty again by the time this plan's Task 1 preflight ran (`git status --short` showed ` M`, mtime `Nov 7 11:42:14`, under two minutes before the check at `11:43:42`).
- Disclosed the collision with full evidence (status, mtime, and the actual diff) in `deferred-items.md`'s `DEDUP-10` section, per the plan's own Task 1 instruction and the dispatch's explicit same-scenario override.
- Re-confirmed the other 3 target files (`MetadataReader.kt`, `MetadataFixtures.kt`, `PerUnitEmissionRobustnessTest.kt`) were clean at that same moment, but left them untouched: Tasks 2-3 widen the production helpers and migrate both test files as one coupled edit-and-compile-gate batch, and the plan's own rule ("If any of the 4 shows ANY status ... STOP without editing") governs the whole batch, not file-by-file.

## Task Commits

1. **Task 1: Preflight, PHASE_BASE capture, collision found, no edits made** - `<see below>` (docs)

**Plan metadata:** `<see below>` (docs: add plan summary)

_No `refactor` commits exist for this plan: Tasks 2 and 3 (production-helper widening, test-file dedup, per-testcase parity gate) were never run, because Task 1's own preflight check stopped them first._

## Files Created/Modified

- `.planning/phases/136-v2-11-residual-mechanical-cleanup/deferred-items.md` - Added a dated subsection under `DEDUP-10` recording the `ActualTypeAliasFixtureHygieneTest.kt` collision (status, mtime, diff excerpt), and corrected the "what shipped" tally for this wave from the planned 2/6 + 1/5 + 1/5 down to 0/6 + 0/5 + 0/5.
- `.planning/phases/136-v2-11-residual-mechanical-cleanup/136-02-SUMMARY.md` - This file.

**Confirmed untouched** (re-verified clean immediately before writing this summary):
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt`
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt`
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ActualTypeAliasFixtureHygieneTest.kt` (the colliding file itself — the live writer's own edit remains on disk, uncommitted by anyone; this plan added nothing to it and did not stage, stash, or revert it)

## Decisions Made

- **Stop entirely rather than partially execute.** The plan's Task 1 text is explicit: "If any of the 4 shows ANY status, or has an mtime under 10 minutes old, STOP without editing." Only one of the 4 files collided, but Tasks 2-3 verify all 4 files together in one compile-and-parity gate (the public-visibility widening in `MetadataReader.kt`/`MetadataFixtures.kt` is checked for downstream ambiguity against both test files' post-edit state). Editing the 3 clean files while skipping the 4th would have produced an unverified, half-applied batch, so none of the 4 was touched.
- **Did not wait for the foreign writer to finish and retry.** The dispatch's own override says to "STOP and report the collision in your hand-back instead of working around it," and the diff observed (a `println` string-template reflow, unrelated to the `classNodeOf`/`metadataAnnotation`/`reconstructMetadataAnnotation` declarations this plan targets) confirms an active, unrelated editing pass rather than a stale leftover — so this plan reports the collision now rather than polling for it to clear.
- **Edited `deferred-items.md` despite it not being in this plan's `files_modified` frontmatter.** The plan's own Task 1 action explicitly instructs "Add that file to deferred-items.md's DEDUP-10 section and hand back," and the dispatch override's restricted-file list governs the 4 source/test files and the SUMMARY, not this phase-tracking document. The edit is additive evidence, not a scope change.

## Deviations from Plan

**1. [Rule 4-adjacent, plan-anticipated] Task 1's own designed collision gate fired; Tasks 2 and 3 did not run this wave**
- **Found during:** Task 1 (preflight)
- **Issue:** `ActualTypeAliasFixtureHygieneTest.kt`, one of this plan's 4 `files_modified` targets, was dirty again with a sub-two-minute-old mtime at the moment of the preflight check, despite having been confirmed clean at plan revision time 17 minutes earlier.
- **Fix:** No code fix applied. Per the plan's own written instruction for exactly this condition, execution stopped before any edit; the collision and its evidence were recorded in `deferred-items.md`; `PHASE_BASE` was still captured as the plan requires.
- **Files modified:** `.planning/phases/136-v2-11-residual-mechanical-cleanup/deferred-items.md`
- **Committed in:** see commit list below

---

**Total deviations:** 1, and it is not an auto-fix under Rules 1-3 — it is the plan's own built-in stop condition firing as designed. No source code was touched, so there is nothing to classify as a bug fix, missing functionality, or blocker fix.
**Impact on plan:** DEDUP-10 ships 0/6 `classNodeOf`, 0/5 `metadataAnnotation()`, and 0/5 `reconstructMetadataAnnotation()` sites this wave (down from the plan's intended 2/6, 1/5, 1/5), entirely because of the collision above. `REQUIREMENTS.md` is untouched, exactly as before. The 2 files this plan intended to migrate cleanly (`PerUnitEmissionRobustnessTest.kt` for `classNodeOf` only, and `ActualTypeAliasFixtureHygieneTest.kt` for all three) are both still candidates for a re-run once `ActualTypeAliasFixtureHygieneTest.kt`'s current foreign writer finishes and the file has been stable (clean, mtime 10+ minutes old) for the required window.

## DEDUP-10 status: PARTIAL

0/6 `classNodeOf` duplicates removed, 0/5 `metadataAnnotation()` duplicates removed, 0/5
`reconstructMetadataAnnotation()` duplicates removed. All 6 duplicate-helper sites remain, across all 4
originally-in-scope files (`ActualTypeAliasFixtureHygieneTest.kt`, `PerUnitEmissionRobustnessTest.kt`, plus
the 4 already-deferred live-writer files `ContextReceiverTypesMeasurementTest.kt`,
`MultiFileClassGroundTruthTest.kt`, `MultiFileFacadeFixtureTest.kt`, `KotlinxDatetimeConsumerProofTest.kt`).
It stays `[ ]` in `REQUIREMENTS.md` (untouched by this plan), marked PARTIAL. Full evidence, including the
exact `git status`/mtime/diff readings, is in `deferred-items.md`'s `DEDUP-10` section, under the
"Plan 136-02 execution attempt" subsection.

## Scope extension (disclosed)

None shipped this wave. The plan's intended scope extension — folding `ActualTypeAliasFixtureHygieneTest.kt`'s
`reconstructMetadataAnnotation()` removal and `PerUnitEmissionRobustnessTest.kt`'s inline lookup plus
`Metadata(...)` reconstruction into the same pass that widens `MetadataReader.kt`'s
`AnnotationNode.toKotlinMetadata()` to public, alongside the required deletion of `MetadataFixtures.kt`'s own
`metadataAnnotation()` to avoid overload ambiguity — did not run, because Task 1's preflight stopped before
Task 2. All three remain available, unattempted, for a re-run of this plan.

**REQUIREMENTS.md is not ticked.** This plan did not edit `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`,
or `.planning/STATE.md` — they remain exactly as they were before this plan ran.

## Issues Encountered

The only issue was the preflight collision itself, covered above under Deviations and DEDUP-10 status. No
other problems arose: the `gsd-tools.cjs` read-only subcommands, the skill reads, and the repo-wide greps all
ran as expected.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

This plan produced no behavior change and no commits of production or test source. The closing plan 136-03
can read `PHASE_BASE` (`2872fab2`) from this file for its phase-wide gate. A re-run of 136-02's Tasks 2-3 is
still needed before DEDUP-10 can ship any part of its 136-02-scoped slice: re-check
`ActualTypeAliasFixtureHygieneTest.kt` is clean with a 10+-minute-old mtime, and re-confirm the other 3 target
files are still clean, before attempting Task 2 again.

---
*Phase: 136-v2-11-residual-mechanical-cleanup*
*Completed: 2026-11-07*

## Self-Check: PASSED

- Commit `09898caf` (deferred-items.md collision record) resolves in `git log --oneline --all`.
- Commit `724680e8` (this summary) resolves in `git log --oneline --all`.
- `.planning/phases/136-v2-11-residual-mechanical-cleanup/deferred-items.md` and
  `136-02-SUMMARY.md` both exist on disk at HEAD.
- `PHASE_BASE: 2872fab217b44dfdc8ebe0cbe80b14beac90aaff` line confirmed present in this file.
- `git diff --stat <each commit>~1 <each commit> -- .planning/STATE.md .planning/ROADMAP.md .planning/REQUIREMENTS.md`
  is empty for both commits: neither bookkeeping file was touched by this plan.
- `git status --short` for the 3 non-colliding target files (`MetadataReader.kt`, `MetadataFixtures.kt`,
  `PerUnitEmissionRobustnessTest.kt`) is empty: confirmed untouched.
- Disclosed, not hidden: a second concurrent session committed `79b96e15`
  (`build(testkit): add resolvable probes for the second real-library sweep`, touching only
  `kettle-testkit/build.gradle.kts`) directly to `master` between this plan's two commits
  (`11:45:34` and `11:45:48`), independent confirmation of how live the shared worktree is right now.
  That commit is not this plan's and is named here only as evidence.
