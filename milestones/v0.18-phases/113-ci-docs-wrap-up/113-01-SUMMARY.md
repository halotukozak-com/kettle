---
phase: 113-ci-docs-wrap-up
plan: 01
subsystem: build-ci
tags: [gradle, github-actions, kotlin-version-matrix, testAllKotlinLines, grep-gate]

# Dependency graph
requires:
  - phase: 112-kotlin-2-3-line
    provides: six registerKotlinLineTestTask call sites (testKt19..testKt24) already wired into the task
      graph, Phase 112's gate-evidence baselines (579/2, 593/2, 598/0, 629/0, 665/0, 666/0, 666/0)
provides:
  - testAllKotlinLines dependsOn all seven test tasks (test, testKt19..testKt24)
  - printResolvedVersions prints the full seven-entry kettleKotlinMatrix
  - CI's two grep-assertion gates (literal gate, compat-table gate) read all six
    kettleKotlinLineNNVersion keys
  - CI's "Build and test" step runs testKt19..testKt24 alongside the default build
  - One real testAllKotlinLines run proving every line reproduces its Phase 112 baseline byte-for-byte
  - Fresh current-line testRuntimeClasspath evidence (kotlin-compiler:2.5.0-Beta2 vs kctfork's unforced
    kotlin-compiler-embeddable:2.4.20) for plan 02's docs/COMPATIBILITY.md disclosure
affects: [113-02-docs, 113-03-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Gradle findTypedProperty<String>(...) ?: error(...) val-per-version-key, captured as a local
       before doLast, repeated for the four new matrix lines"
    - "CI grep-assertion gate extended by appending more -e/$VAR clauses to one existing grep -rnF call,
       never a new step or a different pattern"

key-files:
  created:
    - .planning/phases/113-ci-docs-wrap-up/evidence/print-resolved-versions.txt
    - .planning/phases/113-ci-docs-wrap-up/evidence/ci-gate-literals-local.txt
    - .planning/phases/113-ci-docs-wrap-up/evidence/current-line-classpath.txt
    - .planning/phases/113-ci-docs-wrap-up/evidence/gate-run-tasks.txt
    - .planning/phases/113-ci-docs-wrap-up/evidence/gate-testKt19.txt
    - .planning/phases/113-ci-docs-wrap-up/evidence/gate-testKt20.txt
    - .planning/phases/113-ci-docs-wrap-up/evidence/gate-testKt21.txt
    - .planning/phases/113-ci-docs-wrap-up/evidence/gate-testKt22.txt
    - .planning/phases/113-ci-docs-wrap-up/evidence/gate-testKt23.txt
    - .planning/phases/113-ci-docs-wrap-up/evidence/gate-testKt24.txt
    - .planning/phases/113-ci-docs-wrap-up/evidence/gate-test-default.txt
  modified:
    - kettle-compiler-plugin/build.gradle.kts
    - build.gradle.kts
    - gradle/libs.versions.toml
    - .github/workflows/ci.yml

key-decisions:
  - "Fixed the libs.versions.toml literal-gate offender found while planning (a comment naming the
     pinned kettleKotlinVersion value) by rewording the comment, not by special-casing the gate."
  - "Treated the testKt23 baseline diff as a benign evidence-format mismatch (Phase 112-04's
     testKt23-final.txt recorded only the TOTAL summary line, not a full per-testcase listing like the
     other six baselines) rather than a regression, since the TOTAL line itself is byte-identical."

requirements-completed: []  # Interim plan -- REQUIREMENTS.md bookkeeping is 113-03's job, not this plan's.

# Metrics
duration: ~1h30m
completed: 2026-11-04
---

# Phase 113 Plan 01: Every-line testAllKotlinLines, CI gates, and a real seven-task gate run Summary

**Extended `testAllKotlinLines`, `printResolvedVersions`, and both CI grep-assertion gates from two older
Kotlin lines to all six, fixed a pre-existing-red literal gate along the way, and proved with one real
68-minute `testAllKotlinLines` run in a detached worktree that every line still reproduces its Phase 112
baseline exactly.**

## Performance

- **Duration:** ~1h 30m (dominated by one real ~68-minute Gradle gate run)
- **Completed:** 2026-11-04
- **Tasks:** 3/3 completed
- **Files modified:** 4 build/CI files + 11 new evidence files (15 total across 3 commits)

## Accomplishments
- `testAllKotlinLines` now `dependsOn` all seven test tasks (`test`, `testKt19`..`testKt24`); dry-run
  confirms exactly 7 scheduled tasks, 0 configuration-cache problems.
- `printResolvedVersions` prints the full matrix:
  `kettleKotlinMatrix=1.9.25,2.0.21,2.1.21,2.2.21,2.3.21,2.4.21,2.5.0-Beta2`.
- Both CI grep-assertion gates ("no version literal outside gradle.properties" and "compatibility table
  lists every tested version") now read all six `kettleKotlinLineNNVersion` keys, not just two.
- The literal gate passes locally for the first time since the `kettleKotlinVersion` bump to
  `2.5.0-Beta2` -- fixed by rewording four literal-bearing comments (one in `libs.versions.toml`, three
  in `kettle-compiler-plugin/build.gradle.kts`) that named gate-guarded version values, with meaning
  preserved.
- CI's "Build and test" step now runs `testKt19` through `testKt24` alongside `build`, matching
  `REQUIREMENTS.md`'s own "Out of Scope" description of the already-decided architecture, which the
  actual file had not caught up to until now.
- One real `testAllKotlinLines --no-build-cache --continue --max-workers=2` invocation, in a detached
  worktree at commit `a6d2c5b4`, ran all seven test tasks end to end (`BUILD FAILED in 1h 8m 22s`, failure
  caused only by testKt19/testKt20's two known baseline failures each) -- every TOTAL line matched its
  Phase 112 baseline exactly: testKt19 579/2, testKt20 593/2, testKt21 598/0, testKt22 629/0, testKt23
  665/0, testKt24 666/0, test (default) 666/0.
- Fresh current-line classpath evidence measured in the same worktree: `kotlin-compiler:2.5.0-Beta2`
  (the pin) coexists with kctfork 0.14.0's own unforced, transitively-pulled
  `kotlin-compiler-embeddable:2.4.20` -- confirms the research's prediction exactly, ready for plan 02's
  KTMATRIX-09 disclosure.

## Task Commits

Each task was committed atomically, by explicit pathspec (never `git add -A`/`git add .`):

1. **Task 1: Every-line testAllKotlinLines and printResolvedVersions; literal-free build comments** -
   `6fd28275` (build)
2. **Task 2: CI grep gates and Build and test step over every line** - `a6d2c5b4` (ci)
3. **Task 3: One testAllKotlinLines run in a clean worktree; seven baselines; current-line classpath** -
   `cd2f87f1` (test)

Each `git show --stat --format= <hash>` lists exactly the files that task's `<files>` block named; no
foreign dirty/staged file (the concurrent peer session's `kettle-tasty-emitter/.../classfile/*` work, its
test-file edits, `kettle-util/Name.kt`, or its newly-staged `AnnotationVisitor.kt`/`FieldVisitor.kt`/
`Type.kt`/`ClassReader.kt`) was ever staged, stashed, reset, or swept into any of these three commits.

**No plan-metadata commit was made for STATE.md/ROADMAP.md/REQUIREMENTS.md** -- this is an interim plan;
that bookkeeping belongs to the phase's closing plan, 113-03, per this project's own convention and this
plan's own `<output>` instruction (no "ticking" of KTMATRIX-06/KTMATRIX-09 here).

## Files Created/Modified

- `kettle-compiler-plugin/build.gradle.kts` - `testAllKotlinLines` now depends on all seven test tasks;
  four literal-bearing comments reworded to name no gate-guarded version.
- `build.gradle.kts` - four new `kettleKotlinLine21Version`..`kettleKotlinLine24Version` vals (same
  `findTypedProperty<String>(...) ?: error(...)` shape); `printResolvedVersions` now captures and prints
  all six line locals plus the current-configured version.
- `gradle/libs.versions.toml` - the `kotlinMetadataJvm` comment reworded to drop its `Phase 19 / v0.3`
  citation and name no gate-guarded literal; the `kotlinMetadataJvm = "2.5.0-Beta2"` value line itself is
  byte-identical (confirmed via `git diff -U0 | grep -c '^[-+]kotlinMetadataJvm'` = 0).
- `.github/workflows/ci.yml` - both grep gates widened to six Kotlin-line keys each; "Build and test"
  step's command and comment widened to six `testKtNN` tasks; dropped `Phase 19 / v0.3`/`Phase 35-02`/
  `Phase 75` citations from the literal-gate comment block.
- `.planning/phases/113-ci-docs-wrap-up/evidence/print-resolved-versions.txt` - fresh
  `printResolvedVersions` output, confirming the seven-entry matrix.
- `.planning/phases/113-ci-docs-wrap-up/evidence/ci-gate-literals-local.txt` - both gate scripts' text,
  output, and exit codes, reproduced locally.
- `.planning/phases/113-ci-docs-wrap-up/evidence/current-line-classpath.txt` - fresh
  `testRuntimeClasspath` resolution evidence for the current-line kctfork skew.
- `.planning/phases/113-ci-docs-wrap-up/evidence/gate-run-tasks.txt`,
  `gate-testKt{19,20,21,22,23,24}.txt`, `gate-test-default.txt` - the real gate run's task-execution log
  excerpt plus seven per-testcase listings (via the Phase 112 `junit_cases.py` extractor), each diffed
  against its Phase 112 baseline.

## Decisions Made

- **Literal-gate fix scope:** rather than special-casing the new lines with a different grep pattern, the
  plan's own prescribed fix (reword the four offending comments) was applied exactly as specified -- the
  gate mechanism itself was never touched, only the comments that tripped it.
- **testKt23 diff classification:** the diff against `testKt23-final.txt` is non-empty (666 lines in the
  fresh listing vs. 1 line in the baseline), but this is because Phase 112-04 recorded only the `TOTAL`
  summary line for that baseline file, unlike the other six baselines which each hold a full per-testcase
  listing. The `TOTAL` lines themselves are byte-identical
  (`tests=665 failures=0 errors=0 skipped=0` on both sides), confirmed with a direct `diff` of just the
  first lines. This is documented here as a disclosed, explained non-regression, not silently glossed
  over and not treated as a flaky-test investigation (there is no failing test to investigate).

## Deviations from Plan

### Auto-fixed Issues

None beyond what the plan itself already named and prescribed (the plan's own objective section
pre-identified the libs.versions.toml literal-gate offender and the three `build.gradle.kts` comments as
work items, not deviations discovered during execution). No Rule 1/2/3 auto-fixes were needed beyond the
plan's own instructions -- every edit matched the plan's `<action>` blocks exactly.

### Verify-command technicality (not a deviation from the edit, only from the literal verify command)

The plan's own automated verify command for Task 2 (`grep -c 'KOTLIN2[1-4]' ci.yml`) counts *matching
lines*, not occurrences, and returns 6 because several matches share a line (the `for v in ...` existence
line and the `grep -rnF -e ...` offender line each carry all four `KOTLIN2N` tokens on one line). The
acceptance criterion's stated expectation (">= 12") only holds when counting with `grep -o ... | wc -l`,
which does return exactly 12 (4 reads + 4 existence-check uses + 4 `-e` clauses). Confirmed the edit itself
is correct and complete; only the literal shell one-liner undercounts. No file was changed as a result of
this; it is noted here for traceability.

### Foreign dirty/staged files observed (disclosure, not touched)

`git status --short` at the start and throughout this plan showed a concurrent peer session's own
in-progress work, none of which was staged, stashed, reset, or committed by this plan:

- Seventeen `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/*GroundTruthTest.kt` /
  `*AcceptanceTest.kt` / `*ProbeTest.kt` files (modified, not ours).
- `kettle-util/src/main/kotlin/dev/kettle/util/Name.kt` (modified, not ours).
- The entire `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/` and
  `.../emitter/classfile/` trees (modified/added), including four files already **staged** by the peer
  session before this plan started (`ClassReader.kt`, and by the time of Task 3's commit also
  `AnnotationVisitor.kt`, `FieldVisitor.kt`, `Type.kt`) and several test files under
  `kettle-tasty-emitter/src/test/kotlin/...`.

Every commit in this plan used an explicit trailing pathspec (`git commit -m "..." -- <paths>`), confirmed
after each commit via `git show --stat --format= HEAD` to list only this plan's own files. The peer
session's staged files remained staged (still `AM` in `git status --short`) and untouched after all three
of this plan's commits.

## Self-Check

- Commits resolve: `6fd28275` FOUND, `a6d2c5b4` FOUND, `cd2f87f1` FOUND.
- All eleven evidence files exist on disk at their cited paths (print-resolved-versions.txt,
  ci-gate-literals-local.txt, current-line-classpath.txt, gate-run-tasks.txt, and the seven
  gate-test{Kt19,Kt20,Kt21,Kt22,Kt23,Kt24,-default}.txt files) -- all FOUND.
- Every TOTAL line matches the number cited in this SUMMARY: testKt19 579/2, testKt20 593/2, testKt21
  598/0, testKt22 629/0, testKt23 665/0, testKt24 666/0, test-default 666/0 -- all match exactly.
- `print-resolved-versions.txt`'s last line is exactly
  `kettleKotlinMatrix=1.9.25,2.0.21,2.1.21,2.2.21,2.3.21,2.4.21,2.5.0-Beta2` as claimed.
- `git diff --stat 452e0176..HEAD -- . ':(exclude).planning'` lists exactly the four allowed files
  (kettle-compiler-plugin/build.gradle.kts, build.gradle.kts, gradle/libs.versions.toml,
  .github/workflows/ci.yml) -- confirmed.
- STATE.md, ROADMAP.md, and REQUIREMENTS.md were not touched by any of this plan's three commits
  (confirmed via `git show --stat --format=` on each of 6fd28275/a6d2c5b4/cd2f87f1); the one ROADMAP.md
  change visible in the 452e0176..HEAD range belongs to the pre-existing plan-creation commit 4664ad90,
  made before this plan started executing.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/` was not touched by any of this
  plan's three commits (confirmed by the same three `git show --stat` outputs).

## Self-Check: PASSED
