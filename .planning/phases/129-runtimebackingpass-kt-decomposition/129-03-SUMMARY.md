---
phase: 129-runtimebackingpass-kt-decomposition
plan: 03
subsystem: testing
tags: [kotlin, gradle, worktree, gate, runtime-backing]

# Dependency graph
requires:
  - phase: 129-runtimebackingpass-kt-decomposition
    provides: "GREEN-first run() dispatch pins for all 12 branches, plus a 746-line per-testcase baseline (129-01)"
  - phase: 129-runtimebackingpass-kt-decomposition
    provides: "All 12 when (spec) arms of RuntimeBackingPass.run() extracted into named private apply<Variant> functions, verbatim-move-proven (129-02)"
provides:
  - "A two-detached-worktree before/after proof across the re-derived 7-module downstream closure, showing byte-identical per-testcase pass/fail/skip and byte-identical derived stdlib/coroutines jars"
  - "Independent re-proof of criteria 1 and 2 (arm_body_check.py --all, verify_verbatim_move.py x12) run fresh inside a PHASE_HEAD worktree, not copied from the 129-02 SUMMARY"
  - "DECOMP-01 closed Complete in REQUIREMENTS.md, Phase 129 closed Complete in ROADMAP.md with dated 12-vs-11-branch and 7-vs-6-module corrections, STATE.md's Phase 129 closure entry with the Phase 128 entry moved under Previously:"
affects: [130-milestone-closure]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Closing-plan gate protocol: re-derive the module closure fresh from project(\":...\")/kettleConsumerTool() grep rather than trusting the roadmap's cited set, then run two detached worktrees (PHASE_BASE, PHASE_HEAD) sequentially (never in parallel, because kettle-gradle-plugin's DerivedJarCache is shared machine-wide), diff every module's classname#name PASS/FAIL/SKIP .cases listing, and diff both real derived jars' entry-name lists and CRC32s."

key-files:
  created:
    - .planning/phases/129-runtimebackingpass-kt-decomposition/129-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Re-derived the 7-module closure from a fresh project(\":...\")/kettleConsumerTool() grep rather than trusting the plan's own cited set; the re-derivation matched exactly (kettle-tasty-emitter kettle-consumer kettle-runtime kettle-testkit kettle-compiler-plugin kettle-coroutines-runtime kettle-gradle-plugin), so no correction was needed."
  - "Re-ran arm_body_check.py --all and all 12 verify_verbatim_move.py checks inside a fresh PHASE_HEAD worktree rather than relaying 129-02-SUMMARY.md's own figures, per kettle-subagent-handback-verification; all values matched the SUMMARY exactly."
  - "Disclosed, rather than fixed, a live concurrent-session foreign-dirty footprint (17 modified + 1 untracked production file across kettle-mapper/kettle-tasty-emitter/kettle-util/kettle-model) that appeared in the main working tree during the ~2-hour two-tree gate; the gate's own worktrees were built from committed SHAs, so the comparison itself is unaffected."

requirements-completed: [DECOMP-01]

# Metrics
duration: ~2h20min
completed: 2026-11-06
---

# Phase 129 Plan 03: Two-Worktree Before/After Gate + DECOMP-01 Closure Summary

**Two-detached-worktree before/after proof across the re-derived 7-module closure (byte-identical per-testcase on all 7, byte-identical derived stdlib/coroutines jars) closes DECOMP-01, with dated 12-vs-11-branch and 7-vs-6-module corrections carried into REQUIREMENTS/ROADMAP/STATE.**

## Performance

- **Duration:** ~2h20min (dominated by the two sequential ~35-45 minute module-test sequences)
- **Started:** 2026-11-06T10:49Z (approx, first plan read)
- **Completed:** 2026-11-06T13:05Z
- **Tasks:** 2
- **Files modified:** 4 (1 created, 3 bookkeeping files modified)

## Accomplishments
- Re-derived the 7-module downstream closure fresh from a `project(":...")`/`kettleConsumerTool()` grep across every `build.gradle.kts`, confirming it matches the plan's own cited set exactly: `kettle-tasty-emitter kettle-consumer kettle-runtime kettle-testkit kettle-compiler-plugin kettle-coroutines-runtime kettle-gradle-plugin`.
- Confirmed every sanity check in the gate definitions: `c7e81d79` is an ancestor of `PHASE_BASE` (`7ec4b8fd`); the `c7e81d79..PHASE_BASE` diff lists exactly the 6 Plan 01 pin test files; the commit range `c7e81d79..PHASE_HEAD` (`d451bb4c`) holds exactly 2 `test(129-01)` and 3 `refactor(129-02)` commits, each touching exactly its own declared file(s); the scope guard is exactly `M RuntimeBackingPass.kt`; both comment-hygiene greps are 0.
- Independently re-ran `arm_body_check.py PHASE_BASE --all` and all 12 `verbatim_markers.tsv` rows through `verify_verbatim_move.py` inside a fresh PHASE_HEAD worktree (not copied from 129-02's own SUMMARY): 12/12 `ARM-BODY-IDENTICAL`, `RUN-DISPATCH-ONLY arms=12 run_lines=84 max_indent=28`, 12/12 `hits=1`. All figures matched 129-02's own reported values exactly.
- Ran the two-detached-worktree before/after test gate sequentially (BASE first, then HEAD, with `~/.kettle/consumer-cache` cleared before each), capturing per-module Gradle logs and per-testcase `.cases` listings for all 7 modules: every module's `classname#name PASS/FAIL/SKIP` lines diffed byte-identical between the two trees (746/746, 44/44, 35/35, 371/371, 666/666, 15/15, 71/71), with all `BUILD` verdicts agreeing. All 6 of Plan 01's run() pins present and `PASS` on both trees.
- Captured and diffed both real derived jars (`kettle-runtime`'s `kotlin-stdlib-derived.jar`, `kettle-coroutines-runtime`'s `kotlinx-coroutines-core-jvm-derived.jar`): entry-name lists and per-entry CRC32s byte-identical across PHASE_BASE and PHASE_HEAD, despite `kettle-runtime`'s `deriveStdlibJar` missing Gradle's own build-cache hit on HEAD and re-deriving from scratch.
- Named every failure/skip by cluster: `kettle-runtime`'s 4 pre-existing `DoubleResumeWithTest` failures, `kettle-gradle-plugin`'s 22 pre-existing `DerivedJarCache.Companion`-rooted failures (same clusters Phases 126-128 found), and `kettle-testkit`'s 1 pre-existing `ContextReuseCanaryTest` skip (Phase 46's NO-GO spike) — all identical on both trees, zero regressions.
- Wrote `129-GATE-EVIDENCE.md` with the full derivation, sanity-check, scope-guard, criterion 1/2 re-proof, per-module table, pin counts, pre-existing-failure names, derived-jar comparison, and foreign-dirty disclosure.
- Closed DECOMP-01 `[x]` Complete in `REQUIREMENTS.md` (12-not-11-branches citation corrected), closed Phase 129 `[x]` Complete in `ROADMAP.md` (all 3 success criteria carry a dated correction; 129-01/129-02's own `Plans:` lines backfilled with full completion detail matching Phase 128's style; Progress row set to `3/3 | Complete`), and wrote a new Phase 129 closure entry in `STATE.md`'s `status:` frontmatter, moving the prior Phase 128 entry under `Previously:`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Two-worktree before/after gate, derived-jar parity, scope guard, independent criterion 1/2 proof** - `c037869c` (docs)
2. **Task 2: Close DECOMP-01 in REQUIREMENTS/ROADMAP/STATE** - `446f256e` (docs), with a follow-up line-wrap fix `3e5c3685` (docs) to keep the corrected `REQUIREMENTS.md` citation text on a single grep-matchable line without widening the diff beyond DECOMP-01's own lines

**Plan metadata:** this SUMMARY's own commit (docs: complete plan)

## Files Created/Modified
- `.planning/phases/129-runtimebackingpass-kt-decomposition/129-GATE-EVIDENCE.md` - new; full gate evidence (closure derivation, sanity checks, scope guard, criterion 1/2 re-proof, per-module table, derived-jar comparison, foreign-dirty disclosure)
- `.planning/REQUIREMENTS.md` - DECOMP-01 ticked `[x]` Complete, `11`→`12 sealed-subtype branches -- corrected 2026-11-06 from 11`, traceability row set to `Complete`
- `.planning/ROADMAP.md` - Phase 129 ticked `[x]` complete (`11`→`12` branches in the checklist line), the Phase 129 Goal/criterion-2/criterion-3 notes each carry a dated correction, 129-01/129-02/129-03's `Plans:` lines all backfilled/added with full completion detail, a `CLOSED 2026-11-06` closing paragraph, Progress row set to `3/3 | Complete | 2026-11-06`
- `.planning/STATE.md` - new Phase 129 closure entry in `status:`, the prior Phase 128 entry moved under `Previously:`

## Decisions Made
- Re-derived the 7-module closure fresh rather than trusting the plan's cited set; it matched exactly, so no correction note was needed for the closure itself (only the research's original 6-module figure, already corrected in the Goal/criterion-3 notes, needed restating).
- Re-ran both proof scripts independently inside a fresh PHASE_HEAD worktree rather than relaying 129-02's own SUMMARY claims, per `kettle-subagent-handback-verification`'s standing rule for extract-helper plans.
- Treated the research's own explicitly-scoped-out "merge all 12 branches' repeated `Backed`/`Skipped` dispatch shape into one generic helper" idea (`129-RESEARCH.md`'s Scope Decision table) as a live, un-adopted future-milestone candidate, not a leftover gap of this phase — it was never promised by any of this phase's own success criteria.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed an over-escaped backtick artifact in the new STATE.md status paragraph**
- **Found during:** Task 2, after writing the new Phase 129 closure paragraph
- **Issue:** The new paragraph's inline code spans (`` `204a5a0d` ``, `` `run()` ``, etc.) were written with an unnecessary backslash-escape (`` \` ``) in front of every backtick, inconsistent with every other paragraph in the same YAML double-quoted `status:` string (which escapes only embedded `"` characters, never backticks).
- **Fix:** Ran a file-wide `sed -i '' 's/\\`/`/g'` (safe because the escape pattern appeared nowhere else in the file before this edit, confirmed by `grep -c '\\`'` before and after) and re-read the result to confirm the paragraph now renders with plain backticks matching house style.
- **Files modified:** `.planning/STATE.md`
- **Verification:** `grep -c '\\`' .planning/STATE.md` returned `0` after the fix; the file's `---` frontmatter boundaries and embedded-`\"` escape count (even, 2 pairs) were re-checked and unaffected.
- **Committed in:** `446f256e` (Task 2 commit)

**2. [Rule 3 - Blocking] Fixed a REQUIREMENTS.md line-wrap that both failed an automated check and widened the commit diff**
- **Found during:** Task 2, running the plan's own closing verify block
- **Issue:** The first rewrap of DECOMP-01's corrected citation split `12 sealed-subtype branches -- corrected` across two lines, which both (a) failed the required `grep -c "12 sealed-subtype branches -- corrected"` check (continuous-substring match needs one line) and, on a second attempt to fix that, (b) caused unrelated lines later in the same paragraph to shift their own wrap points, widening `git diff HEAD~1 HEAD -- .planning/REQUIREMENTS.md`'s touched-line set beyond DECOMP-01's own content (the acceptance criterion's grep-filtered diff count went from the required `0` to `6`).
- **Fix:** Rewrote the citation's opening sentence onto one (longer, ~218-column) line so `12 sealed-subtype branches -- corrected 2026-11-06 from 11 --,` is both a continuous single-line substring and itself contains `DECOMP-01`/`subtype branches`, satisfying the diff filter without touching any line past the one being corrected; left every other line in the paragraph byte-identical to the pre-129-03 version.
- **Files modified:** `.planning/REQUIREMENTS.md`
- **Verification:** All of the Task 2 verify block's counts (`1,1,1,1,1,3,3,1,1`) matched expected values; `git diff <pre-129-03-SHA> HEAD -- .planning/REQUIREMENTS.md | grep ... | grep -vcE 'DECOMP-01|subtype branches|kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile'` returned `0`.
- **Committed in:** `446f256e` (first pass) + `3e5c3685` (the line-wrap fixup, a separate new commit per the standing "never amend" rule)

---

**Total deviations:** 2 auto-fixed (1 bug — a stray escape character; 1 blocking — a failed acceptance check), both confined to this plan's own bookkeeping prose, zero effect on `src/main` or the gate's own evidence/verdict.
**Impact on plan:** Both fixes were mechanical formatting corrections inside STATE.md/REQUIREMENTS.md prose. No scope creep, no change to the gate's verdict or to DECOMP-01's substance.

## Issues Encountered

A live, concurrent session was actively editing the main working tree while the ~2-hour two-tree gate ran (17 modified + 1 untracked production file across `kettle-mapper`, `kettle-tasty-emitter`, `kettle-util`, `kettle-model`, with mtimes inside the gate's own run window). Per `shared-worktree-foreign-dirty-files`, none of these files were touched, staged, stashed, or reverted; they are disclosed by name in `129-GATE-EVIDENCE.md` and in this plan's own `git add`/`git commit` calls, which used explicit pathspecs throughout (never `git add -A`/`git add .`). The gate's own two worktrees were built from committed SHAs (`git worktree add --detach`), so these foreign, uncommitted edits were never part of either tree and do not affect the gate's result.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Phase 129 is fully closed: all 3/3 plans complete, DECOMP-01 Complete, zero behavior change proven across the full 7-module downstream closure with byte-identical derived jars. `ROADMAP.md`'s Phase 130 (Milestone Closure — Scope Guard & Validation) depends on Phases 123-129, all now closed. `NEXT STEP: /gsd:plan-phase 130` is recorded in `STATE.md`. No blockers.

---
*Phase: 129-runtimebackingpass-kt-decomposition*
*Completed: 2026-11-06*

## Self-Check: PASSED

- Commits `c037869c`, `446f256e`, `3e5c3685` all found in `git log`/`git cat-file -e`.
- `129-GATE-EVIDENCE.md`, `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md` all found on disk.
