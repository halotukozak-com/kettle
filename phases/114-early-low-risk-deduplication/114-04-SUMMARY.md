---
phase: 114-early-low-risk-deduplication
plan: 04
subsystem: cross-module
tags: [kotlin, dedup, closing-gate, before-after-proof, kettle-util, kettle-metadata-frontend, kettle-testkit]

requires:
  - phase: 114-early-low-risk-deduplication (plans 01, 02, 03)
    provides: "DEDUP-01 (shared freshName in kettle-util), DEDUP-02 (shared splitClassName in ClassNames.kt), DEDUP-05 (shared deriveWithEvidence test helper)"
provides:
  - "Phase-wide before/after proof: full test suite of all 6 touched/dependent modules, byte-identical per-testcase PASS/FAIL/SKIP status at PHASE_BASE vs PHASE_HEAD (only new, passing tests added)"
  - "Confirmed scope guards: zero classfile/asm touches, zero out-of-scope file touches, exactly one definition each of OUTER_BASE_NAME/splitClassName/deriveWithEvidence"
  - "REQUIREMENTS.md DEDUP-01/DEDUP-02/DEDUP-05 ticked Complete"
affects: []

tech-stack:
  added: []
  patterns:
    - "Two isolated detached worktrees (one at PHASE_BASE, one at PHASE_HEAD), full module suites run --rerun --continue, JUnit XML per-testcase status lists diffed (not console totals alone)"

key-files:
  created:
    - .planning/phases/114-early-low-risk-deduplication/114-04-SUMMARY.md
  modified:
    - .planning/REQUIREMENTS.md

key-decisions:
  - "PHASE_BASE = c3a3a3e6 (docs(114): create phase plan); PHASE_HEAD = 635e2128 (docs(114-02): complete DEDUP-02 plan, the last 114-0{1,2,3} code/docs commit at this plan's own start)"
  - "Two additional commits (12787152, e5caff4a) landed on master mid-plan from 114-02's own concurrent bookkeeping-hazard fix (restoring a gsd-tools-corrupted STATE.md, disclosed in 114-02-SUMMARY.md itself); re-verified all scope/definition-count guards against the actual current HEAD too -- zero src/test files touched by either commit, so the already-completed Gradle gate (run against the fixed PHASE_HEAD) remains valid with no rerun needed"
  - "One evidence-directory content diff found (40-08-targetname-tasty-shape-scala-3.9.0.txt's TASTY header UUID) -- confirmed pre-existing Scala 3 compiler nondeterminism, not a regression, by rerunning the same untouched test (TargetNameSpikeTest, not one of DEDUP-05's 6 migrated classes) a third time on PHASE_BASE and observing a third distinct UUID"

requirements-completed: [DEDUP-01, DEDUP-02, DEDUP-05]

duration: ~55min
completed: 2026-11-04
---

# Phase 114 Plan 04: Before/After Gate, Scope Guards, Requirements Reconciliation Summary

**Closed Phase 114 with the milestone's standing proof of zero behavior change: full test suite of all 6
touched/dependent modules run in two isolated detached worktrees (PHASE_BASE `c3a3a3e6` vs PHASE_HEAD
`635e2128`), byte-identical per-testcase PASS/FAIL/SKIP status (only new, passing tests added); zero
classfile/asm or out-of-scope touches; exactly one definition each of the three DEDUP targets;
`REQUIREMENTS.md`'s `DEDUP-01`/`DEDUP-02`/`DEDUP-05` ticked Complete.**

## Performance

- **Duration:** ~55 min (dominated by two parallel ~43-minute six-module Gradle gates)
- **Completed:** 2026-11-04
- **Tasks:** 2/2 complete
- **Files modified:** 1 created (this SUMMARY), 1 modified (REQUIREMENTS.md)

## Shas

- `PHASE_BASE` = `c3a3a3e62c88fa3dd1eec9f94a616bf5865cab62` (`docs(114): create phase plan`)
- `PHASE_HEAD` = `635e2128227658c04fdf4df29566f8ec2e2577fd` (`docs(114-02): complete DEDUP-02 plan`) -- the
  fixed commit used for every Gradle run and git-diff/grep guard in this plan, captured at this plan's own
  start, per its own protocol ("PHASE_HEAD at plan start, after 01-03 SUMMARYs exist")
- Actual current `HEAD` at this plan's start of Task 2 bookkeeping = `e5caff4a618e53f92dc9251b0d291ef5e2907d9c`
  -- two commits ahead of `PHASE_HEAD` (`12787152`, `e5caff4a`), both landed mid-plan from 114-02's own
  concurrent bookkeeping-hazard fix (see "Deviations" below); re-verified all scope guards against this SHA
  too, zero src/test drift

## Task 1: Full-suite before/after run of all 6 modules in isolated worktrees

Two detached worktrees created (`git worktree add --detach`), one at `PHASE_BASE`, one at `PHASE_HEAD`.
Both ran the full `114-VALIDATION.md` module list (`kettle-util`, `kettle-metadata-frontend`,
`kettle-compiler-plugin`, `kettle-testkit`, `kettle-consumer`, `kettle-tasty-emitter`), one module per
`:module:test --rerun --continue` invocation, sequentially, in the background.

### Per-module results

| Module | base BUILD | head BUILD | base tests/F/E/S | head tests/F/E/S | case-list diff |
|---|---|---|---|---|---|
| kettle-util | SUCCESSFUL 7s | SUCCESSFUL 47s | 0/0/0/0 | 5/0/0/0 | +5 new `FreshNamesTest` cases, all PASS |
| kettle-metadata-frontend | SUCCESSFUL 27s | SUCCESSFUL 26s | 145/0/0/0 | 151/0/0/0 | +6 new `SplitClassNameTest` cases, all PASS |
| kettle-compiler-plugin | SUCCESSFUL 23m19s | SUCCESSFUL 23m21s | 666/0/0/0 | 666/0/0/0 | identical (empty diff) |
| kettle-testkit | FAILED 10m3s | FAILED 9m44s | 371/1/0/1 | 371/1/0/1 | identical (empty diff) |
| kettle-consumer | SUCCESSFUL 34s | SUCCESSFUL 33s | 44/0/0/0 | 44/0/0/0 | identical (empty diff) |
| kettle-tasty-emitter | SUCCESSFUL 2m59s | SUCCESSFUL 2m57s | 729/0/0/0 | 729/0/0/0 | identical (empty diff) |

All 12 logs contain a `^BUILD` line; every module's base/head BUILD verdict agrees (`kettle-testkit` is
`FAILED` on BOTH sides, for the identical pre-existing reason below -- `--continue` means the task-level
`FAILED` reflects one failing test among 371, not a build break). The verify-loop command (per-module
`diff ... | grep '^[<>]' | grep -v -E '^> dev\.kettle\.(util\.FreshNamesTest|metadata\.SplitClassNameTest)#.* PASS$'`)
printed only the `== <module>` header lines for all 6 modules -- zero unexplained diff lines.

All 283 (base) / 285 (head) JUnit XML result files carry a timestamp newer than `PHASE_HEAD`'s commit time
(`2026-11-04 19:32:02 +0100`), confirming `--rerun` actually executed every suite rather than reusing
Gradle's up-to-date cache.

### Pre-existing failure (identical both sides)

`MultiFileFacadeFixtureTest > the two parts extract into exactly ONE merged KFileDecl()` -- a deliberately
RED marker test ("RED until the `MultiFileClassPart` grouping-key change lands"), unrelated to any
DEDUP-01/02/05 code. Present, failing with the identical assertion message, on both `PHASE_BASE` and
`PHASE_HEAD`. One `SKIP` (unrelated, also identical both sides -- not individually named per plan's own
scope, confirmed present on both sides via the full case-list diff being empty for this module).

### Evidence diff (kettle-testkit full run)

Normalized (worktree-root, `junit-<N>`/`kettle-scala-src<N>` temp-dir names, `@<hex>` JVM identity
hashcodes, stack-trace frames all collapsed to fixed placeholders, per 114-03's own normalization script)
`diff -r` across the 5 evidence directories 114-03 migrated
(`31-data-object-derivation`, `34.1-a1-tag-confusion-family-fix`, `38-companion-surface-backing`,
`39-default-parameter-bridge-exposure`, `40-generic-array-vararg-support`): 37 files on each side (equal
file sets), **one** content difference found:

- `40-generic-array-vararg-support/40-08-targetname-tasty-shape-scala-3.9.0.txt`: the TASTY file header's
  `UUID:` line differs (`006b2673-...` base vs `006f2078-...` head). This file is written by
  `TargetNameSpikeTest` -- NOT one of DEDUP-05's 6 migrated `deriveRecording`/`deriveWithEvidence` classes
  (`CompanionFixtureTest`, `VarargFixtureTest`, `DataObjectFixtureTest`, `DefaultBridgeFixtureTest`,
  `A1FixtureProofTest`, `Http4kConsumerProofTest`). Per the plan's own nondeterminism check: re-ran
  `TargetNameSpikeTest` a THIRD time, on `PHASE_BASE` again, and the UUID changed again
  (`0093b2b8-...`) -- proving this is the Scala 3 compiler's own per-compilation-run random TASTY header
  UUID (an intentional cache-busting/session-identity value dotty embeds in every `.tasty` file), entirely
  unrelated to this phase's refactors. Not a regression. All other 36 of the 37 files are byte-identical
  after normalization.

Both worktrees removed after Task 1 (`git worktree remove --force`); `git worktree list` confirmed clean
(only the main worktree) before Task 2.

## Task 2: Scope guards, definition counts, requirements reconciliation

All checks run against the fixed `PHASE_BASE..PHASE_HEAD` range, then re-run against the actual current
`HEAD` (`e5caff4a`) for completeness, since two bookkeeping-only commits landed on master mid-plan (see
"Deviations" below). Both ranges produce identical results.

- **classfile/asm guard:** `git diff --name-only PHASE_BASE..PHASE_HEAD -- .../emitter/classfile .../emitter/asm`
  -- empty, both ranges.
- **Overall file-set guard:** `git diff --name-only PHASE_BASE..HEAD | sort` is exactly:
  `.planning/ROADMAP.md`, `.planning/STATE.md`, 114-01/02/03-SUMMARY.md, `IrModuleExtractor.kt`,
  `ClassNames.kt`, `MetadataClassExtractor.kt`, `MetadataTypeMapperImpl.kt`, `SplitClassNameTest.kt`,
  the 6 `kettle-testkit` fixture test files + `DeriveWithEvidence.kt` + `InnerClassConsumerProofTest.kt`,
  `FreshNames.kt`, `FreshNamesTest.kt` -- a subset of the plan's own allowed list, both against `PHASE_HEAD`
  and against the actual `HEAD`. Zero foreign-dirty files (the ~68-69-file concurrent
  `kettle-tasty-emitter/.../classfile|asm` migration) appear in either diff.
- **Definition counts** (both ranges):
  - `const val OUTER_BASE_NAME`: exactly 1 hit (`kettle-util/FreshNames.kt`)
  - `fun outerParamName`: 0 hits
  - `fun splitClassName` in `kettle-metadata-frontend/src/main`: exactly 1 hit (`ClassNames.kt`)
  - `fun deriveWithEvidence`: exactly 1 hit (`DeriveWithEvidence.kt`)
  - `deriveWithEvidence(` call sites in `kettle-testkit/src/test`: 7 files (helper + 6 callers)
  - `git diff PHASE_BASE PHASE_HEAD -- kettle-testkit/build.gradle.kts`: empty (TEST-scope-only boundary
    unchanged)
- **REQUIREMENTS.md reconciliation:** `DEDUP-01`/`DEDUP-02`/`DEDUP-05` ticked `[x]` and their traceability
  rows set to `Complete`; `grep -E "^- \[x\] \*\*DEDUP-0(1|2|5)\*\*"` == 3, `grep -E "^- \[x\] \*\*DEDUP-0(3|4)\*\*"`
  == 0; `git diff PHASE_BASE -- .planning/REQUIREMENTS.md` (before this plan's own edit) was empty,
  confirming no earlier phase-114 commit touched it -- this plan's edit is the only one, touching only the
  three named IDs.

## Scope decisions carried forward from 114-01..03 (restated, not re-decided)

- **DEDUP-01:** `RECEIVER_BASE_NAME`/`receiverName` (a second, separate fresh-name-synthesis duplicate at
  `IrModuleExtractor.kt:91,465` and `MetadataMemberExtractor.kt:33,203`) deliberately left untouched --
  DEDUP-01's own wording names only `outerParamName`/`OUTER_BASE_NAME`. Recorded as a follow-up candidate
  the new `freshName` helper already fits directly.
- **DEDUP-02:** The seeding audit's "behavior-identical" claim for the two `splitClassName` bodies was
  wrong. The merge preserves BOTH outputs exactly (dot-qualified for a type reference, bare last-segment
  for a declaration's own simpleName) via one shared function plus a local `.substringAfterLast('.')` at
  the one call site that needs the narrower shape, rather than collapsing behavior or parameterizing the
  shared function.
- **DEDUP-05:** Scope is the 6 `deriveRecording` evidence-wrapper sites only -- the 30 `derive(tmp)`
  one-liners (3 of them in other modules' test source sets, which cannot reach a `kettle-testkit`
  test-scope helper without a testFixtures setup or a forbidden main-source-set dependency) are left
  untouched by design: each already calls the one shared production assembler, differing only in
  per-fixture DATA, not duplicated LOGIC. The shared `deriveWithEvidence` helper lives in
  `kettle-testkit`'s TEST source set (confirmed `kettle-testkit/build.gradle.kts`'s "TEST SCOPE ONLY"
  boundary unchanged). `Http4kConsumerProofTest.deriveRecording` records its evidence through
  `DataObjectEvidence` (not its own evidence object) -- a pre-existing finding, preserved not fixed, already
  true at `PHASE_BASE`.

## Deviations from Plan

### Disclosed, non-code concurrent commits (no fix needed)

**1. Two bookkeeping-only commits from 114-02's own tooling-hazard fix landed on master while this plan's
Gradle gate was running in the background.**
- **Found during:** Task 1 (background Gradle runs), discovered when removing the two detached worktrees
  and re-checking `git log`/`git worktree list` for Task 2.
- **What happened:** `12787152` (`fix(114-02): restore STATE.md frontmatter corrupted by gsd-tools state
  subcommands`) and `e5caff4a` (`docs(114-02): disclose STATE.md corruption deviation in plan summary`) --
  both already fully narrated in `114-02-SUMMARY.md`'s own "Deviations from Plan" section (read at this
  plan's own start) -- landed on `master` after this plan's `PHASE_HEAD` snapshot but before this plan's
  own Task 2 bookkeeping, from a concurrent 114-02 executor session finishing its own corrective commit.
- **Why not a problem:** Both commits touch only `.planning/STATE.md`, `.planning/ROADMAP.md`, and
  `114-02-SUMMARY.md` -- zero `src`/`test` files. Re-ran every scope guard and definition-count check
  against the actual current `HEAD` (`e5caff4a`) in addition to the fixed `PHASE_HEAD` (`635e2128`): both
  produce byte-identical results. The already-completed Gradle before/after gate (run against the fixed
  `PHASE_HEAD`) remains valid; no rerun was needed since no code changed between `PHASE_HEAD` and the
  actual `HEAD`.
- **Action taken:** None beyond disclosure -- not a Rule 1/2/3 fix, since nothing was broken. Recorded here
  per this project's own "disclose, don't silently absorb" convention for concurrent-session artifacts.

**Total deviations:** 1 disclosed (0 fixes needed; zero impact on the gate's validity).

## Verification Evidence

- All 12 Gradle logs (`base`/`head` x 6 modules) contain a `^BUILD` line; verdicts agree per module.
- Per-module JUnit XML totals match exactly as tabulated above; head == base + new-test count for
  `kettle-util`/`kettle-metadata-frontend`, identical elsewhere.
- Per-testcase case-list diffs: only the 5 new `FreshNamesTest` + 6 new `SplitClassNameTest` cases appear,
  all `PASS`; zero other additions, removals, or status flips across any of the 6 modules.
- Evidence `diff -r` (normalized): 37/37 files, one disclosed nondeterministic TASTY-UUID difference in an
  untouched test's evidence file, confirmed nondeterministic via a third same-commit rerun.
- `git diff --name-only PHASE_BASE..PHASE_HEAD -- .../emitter/classfile .../emitter/asm`: empty (both the
  fixed `PHASE_HEAD` and the actual current `HEAD`).
- `git diff --name-only PHASE_BASE..HEAD`: subset of the plan's own allowed file list, confirmed twice.
- Definition counts: `OUTER_BASE_NAME` 1, `outerParamName` 0, `splitClassName` (metadata-frontend main) 1,
  `deriveWithEvidence` 1, 7 call-site files, `kettle-testkit/build.gradle.kts` diff empty.
- `grep -E "^- \[x\] \*\*DEDUP-0(1|2|5)\*\*" .planning/REQUIREMENTS.md` == 3;
  `grep -E "^- \[x\] \*\*DEDUP-0(3|4)\*\*" .planning/REQUIREMENTS.md` == 0.
- `git worktree list` after Task 1 cleanup: only the main worktree.

## Next Phase Readiness

Phase 114 (Early Low-Risk Deduplication) is fully closed: 4/4 plans complete, `DEDUP-01`/`DEDUP-02`/
`DEDUP-05` all Validated with a full cross-module before/after gate. `DEDUP-03`/`DEDUP-04` remain assigned
to Phase 116, unaffected by this phase. No blockers for Phase 115.

---
*Phase: 114-early-low-risk-deduplication*
*Completed: 2026-11-04*

## Self-Check: PASSED

- FOUND: `.planning/phases/114-early-low-risk-deduplication/114-04-SUMMARY.md`
- FOUND: `.planning/REQUIREMENTS.md` diff limited to `DEDUP-01`/`DEDUP-02`/`DEDUP-05` (confirmed via `git diff`
  before commit)
