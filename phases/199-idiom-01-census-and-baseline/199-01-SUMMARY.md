---
phase: 199-idiom-01-census-and-baseline
plan: 01
requirements: [IDIOM-01]
completed: 2026-11-15
---

# 199-01 Summary: census script and baseline

## Delivered

- `.planning/tools/kotlin_census.py` and `.planning/tools/test_kotlin_census.py` (stdlib only; they already existed, nothing under `.github/scripts` was added). `python3 -I -m unittest discover -s .planning/tools` runs 65 tests, all green.
- `BASELINE.md` re-measured on origin/main `bea0ddf0b` in a detached clean worktree (removed afterwards): 124 `src/main` files, 24549 lines, per-module table for 17 lenses, top files per lens, CI test counts per module, and the javap command for proof P1.

## Findings

- The file set is 124, not 123: origin/main gained one kettle-tasty-emitter file since the plan was written. `find` agrees with the script.
- `inline fun` is 36, not 37 (the script counts declarations of the form `inline [modifiers] fun` only).
- Other drift against the 2026-11-14 baseline: mutable*Of 88 to 87, `.let {` 102 to 105, `Pair<`/`Triple<` 19 to 20.
- CI exposes JUnit totals only as Gradle HTML reports in the `test-reports-scala-<version>` artifact; counts were read from there (newest green main run 43613751912, head `a695335b3`, 11 Kotlin files behind the measured commit).

## Deviations

- Plan text refers to `.github/scripts` and PR #65; the script lives in `.planning/tools` as decided after that PR was closed. The RED/GREEN task commits were already done earlier; this run only verified the tests and wrote BASELINE.md and this summary.
- No Gradle, no branch switch in the main checkout, no GitHub comments.
