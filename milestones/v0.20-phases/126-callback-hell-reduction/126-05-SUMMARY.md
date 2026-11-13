---
phase: 126-callback-hell-reduction
plan: 05
subsystem: testing
tags: [gate, two-worktree, before-after, zero-behavior-change, requirements-closure]

# Dependency graph
requires:
  - phase: 126-01
    provides: "ClassFileFacts.kt flattening (CALLBACK-01/02), zero-behavior-change verified independently"
  - phase: 126-02
    provides: "KotlinJarClassifier.kt predicate split (CALLBACK-03), zero-behavior-change verified independently"
  - phase: 126-03
    provides: "DerivedJarAssembler.kt explodeIntoWorkDir extraction (CALLBACK-04), zero-behavior-change verified independently"
  - phase: 126-04
    provides: "ModuleMapping.kt keptMovingMethods extraction (CALLBACK-05), zero-behavior-change verified independently"
provides:
  - "126-GATE-EVIDENCE.md: two-detached-worktree before/after proof across 8 modules, C1-C6 criterion greps, warning-count table"
  - "deferred-items.md: 2 similar-nesting sites outside CALLBACK-01..05's cited scope, recorded not fixed"
  - "REQUIREMENTS.md CALLBACK-01..05 all ticked Complete"
  - "ROADMAP.md Phase 126 ticked complete, Progress row 5/5, criteria 1/5/6 carrying correction notes"
affects: [127-remaining-requirenotnull-invariant-fixes]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Two-detached-worktree before/after gate over 8 modules (4 touched + 4 downstream consumers), run sequentially (never in parallel) because ~/.kettle/consumer-cache is shared machine-wide"

key-files:
  created:
    - .planning/phases/126-callback-hell-reduction/126-GATE-EVIDENCE.md
    - .planning/phases/126-callback-hell-reduction/deferred-items.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Attributed kettle-gradle-plugin's 22 BUILD-FAILED testcases as pre-existing (not a regression) after confirming they reproduce byte-for-byte identically on PHASE_BASE itself, before any of this phase's 4 commits, root-caused to a DerivedJarCache.Companion reference in Scala code against a Kotlin class with no companion object -- a file untouched by any 126-0x commit"
  - "Wrapped every module-loop Gradle invocation in explicit bash -c '...' after discovering the login shell (zsh) does not word-split an unquoted for-loop variable the way bash does; the first launch attempt silently collapsed the 8-module list into one invalid combined task name and failed fast"
  - "Ran the two trees' full 8-module test sequences strictly one after the other (never in parallel), and cleared ~/.kettle/consumer-cache before each, after confirming DerivedJarCache/defaultCacheRoot hits in both kettle-consumer-support and kettle-gradle-plugin"

requirements-completed: [CALLBACK-01, CALLBACK-02, CALLBACK-03, CALLBACK-04, CALLBACK-05]

# Metrics
duration: ~3h (mostly Gradle gate wall-clock: two sequential 8-module test sequences plus 2x4-module warning-count passes)
completed: 2026-11-06
---

# Phase 126 Plan 05: Phase-Gate Closure Summary

**Two-detached-worktree before/after proof across all 8 gate modules shows byte-identical per-testcase results between `PHASE_BASE` and `PHASE_HEAD`, closing CALLBACK-01..05 with zero measured behavior change.**

## Performance

- **Duration:** ~3h (dominated by two full sequential 8-module Gradle test runs, ~55min and ~58min, plus two 4-module warning-count passes)
- **Tasks:** 2
- **Files modified:** 4 (plus 1 new gate-evidence file, 1 new deferred-items file)

## Accomplishments
- Computed `PHASE_BASE` (`ba4d9610`, parent of the first phase-126 code commit) and `PHASE_HEAD` (`860756ac`, `HEAD` at gate launch); confirmed exactly 4 `refactor(126-0N)` commits in the range, every other commit `docs(126...)`, zero foreign commits.
- Scope guard (`git diff --name-status -- '*/src/*' '*.gradle.kts' 'gradle.properties'`) returned exactly the 4 expected files, all `M`; comment-hygiene guard (GSD/phase-ID citation grep over the phase diff) = 0.
- Ran two detached worktrees (`wt-126-base`, `wt-126-head`) through the full 8-module gate set (`kettle-mapper`, `kettle-testkit`, `kettle-consumer-support`, `kettle-consumer`, `kettle-tasty-emitter`, `kettle-coroutines-runtime`, `kettle-gradle-plugin`, `kettle-compiler-plugin`), sequentially (never in parallel, since `~/.kettle/consumer-cache` is shared machine-wide) with the cache cleared before each tree.
- Extracted and diffed per-testcase `classname#name PASS/FAIL/SKIP` lines for all 8 modules: **all 8 identical**, including `kettle-gradle-plugin`'s 22 pre-existing `FAILED` testcases (root-caused and disclosed, not a regression — see Decisions).
- Measured C1-C6 criterion greps against `PHASE_HEAD`/`PHASE_BASE` committed content via `git show`: all 6 PASS, matching the plan's exact predicted values.
- Measured compiler-warning counts (`clean compileKotlin compileTestKotlin`, `grep -c '^w: '`) on all 4 touched modules, both trees: all exactly equal (`kettle-mapper` 6, `kettle-testkit` 52, `kettle-consumer-support` 5, `kettle-consumer` 4).
- Wrote `126-GATE-EVIDENCE.md` (new) with the full evidence: SHAs, commit range, scope/comment-hygiene guards, per-module table, pre-existing-failure disclosure, C1-C6, warning table, cleanup confirmation, log/`.cases` paths.
- Wrote `deferred-items.md` (new): two similar-nesting sites outside CALLBACK-01..05's own cited scope — `ClassFileFacts.read`'s 3-override anonymous `ClassVisitor`, and `KotlinJarClassifier.carriesKotlinMetadata`'s own `use{}`/`any{}`/`use{}` nesting — both quoted from 126-01/126-02's own summaries, recorded not fixed.
- Closed `REQUIREMENTS.md` (CALLBACK-01..05 all ticked `[x]` Complete, CALLBACK-05's stale line citation corrected from `168-201` to `169-202 at PHASE_BASE`), `ROADMAP.md` (Phase 126 ticked complete top-of-file, Progress row `5/5 | Complete`, criteria 1/5/6 each carrying a correction note, 126-05's own Plans-list line ticked with full detail), and `STATE.md` (new Phase 126 closure entry in the frontmatter `status:` field and in `## Current Position`, both moving the prior Phase 125 closure entry under `Previously:`).

## Task Commits

Each task was committed atomically:

1. **Task 1: Two-worktree before/after gate over 8 modules, scope guard, criterion greps, warning counts** — `070ebde9` (docs)
2. **Task 2: Deferred items, ROADMAP/REQUIREMENTS corrections, close CALLBACK-01..05, STATE** — `3c082704` (docs)

## Files Created/Modified
- `.planning/phases/126-callback-hell-reduction/126-GATE-EVIDENCE.md` (new) — full before/after gate evidence.
- `.planning/phases/126-callback-hell-reduction/deferred-items.md` (new) — 2 similar-nesting sites recorded, not fixed.
- `.planning/REQUIREMENTS.md` — CALLBACK-01..05 ticked Complete, CALLBACK-05's line citation corrected.
- `.planning/ROADMAP.md` — Phase 126 ticked complete, Progress row updated, criteria 1/5/6 correction notes added, 126-05 Plans-list line ticked.
- `.planning/STATE.md` — new Phase 126 closure entry (frontmatter `status:` + `## Current Position`), prior Phase 125 entries moved under `Previously:`.

## Decisions Made
- `kettle-gradle-plugin`'s 22 `FAILED` testcases are pre-existing, not a phase regression: confirmed by reproducing them byte-for-byte on `PHASE_BASE` itself (i.e. before this phase's 4 commits even existed). Root cause: `kettle-sbt-plugin/.../KettleClasspathOverride.scala:56` references `DerivedJarCache.Companion`, but `DerivedJarCache.kt` (a file no 126-0x commit touches) declares a plain `class` with zero companion objects — a pre-existing Scala/Kotlin API mismatch that fails `sbt publish` and cascades into every Mill/Sbt-dependent integration test.
- Discovered and corrected a shell-portability pitfall before trusting any gate measurement: the login shell is `zsh`, which does not word-split an unquoted `for m in $MODS`. The very first launch attempt (without `bash -c` wrapping) collapsed the entire 8-module list into one invalid Gradle task name and failed in 16 seconds with a clear `Cannot locate tasks that match` error — caught immediately via the `grep -n '^BUILD'` check before any test counts were trusted, and every subsequent module-loop invocation (both test runs and both warning-count runs) was wrapped in explicit `bash -c '...'`.
- Ran the base tree's full 8-module sequence and the head tree's full 8-module sequence strictly one after the other (not in parallel), per the `kettle-gradle-build-hygiene` skill's shared-cache rule, after confirming `DerivedJarCache`/`defaultCacheRoot` hits in both `kettle-consumer-support` and `kettle-gradle-plugin`.
- Minimized the `REQUIREMENTS.md` diff to touch only CALLBACK-labelled lines by keeping CALLBACK-05's citation-text edit on a single line rather than letting the longer replacement text ("lines 169-202 at PHASE_BASE") reflow the following line.

## Deviations from Plan

None — plan executed exactly as written. The shell-portability issue above was caught and self-corrected within Task 1 before any measurement was trusted, per the plan's own emphasis on fresh, re-run measurements (no stale/cached results were cited).

## Verification Evidence

- All 8 gate modules: `base=N head=N identical` for every module (`kettle-mapper` 445, `kettle-testkit` 371, `kettle-consumer-support` 29, `kettle-consumer` 44, `kettle-tasty-emitter` 740, `kettle-coroutines-runtime` 15, `kettle-gradle-plugin` 71, `kettle-compiler-plugin` 666).
- Scope guard: exactly the 4 expected files, all `M`.
- `git worktree list | grep -c wt-126-` = 0 after cleanup.
- `git show --name-only HEAD` (Task 1's commit) lists only `126-GATE-EVIDENCE.md`.
- `git show --stat HEAD` (Task 2's commit) lists exactly the 4 expected paths.
- `git status --short | wc -l` = 2 throughout (only untracked `.metals/`/`.openidea/`), unchanged from the pre-gate baseline.

## Issues Encountered
The shell-portability pitfall described above (zsh vs. bash word-splitting) was the only issue, and it was caught and corrected within the first few minutes of Task 1, before any test run was trusted.

## User Setup Required
None — no external service configuration required.

## Next Phase Readiness
Phase 126 (Callback-Hell Reduction) is fully closed: all 5 plans complete, CALLBACK-01..05 all `[x]` Complete in `REQUIREMENTS.md`, `ROADMAP.md`'s Phase 126 entry ticked with Progress row `5/5 | Complete`. No blockers for Phase 127 (Remaining requireNotNull/!!/require() Invariant Fixes), which is independent of this phase's scope.

---
*Phase: 126-callback-hell-reduction*
*Completed: 2026-11-06*

## Self-Check: PASSED

- FOUND: .planning/phases/126-callback-hell-reduction/126-GATE-EVIDENCE.md
- FOUND: .planning/phases/126-callback-hell-reduction/deferred-items.md
- FOUND: .planning/phases/126-callback-hell-reduction/126-05-SUMMARY.md
- FOUND: commit 070ebde9
- FOUND: commit 3c082704
