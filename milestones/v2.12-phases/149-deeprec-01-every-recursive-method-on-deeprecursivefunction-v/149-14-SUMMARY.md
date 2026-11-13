# Phase 149 Plan 14: DEEPREC-01 gates and verification Summary

Closing gates for DEEPREC-01 passed: the census-to-source check found no gaps, eight modules ran `--rerun --continue` against `149-BEFORE` with MISSING 0 and CHANGED 0, and CI on commit 49d0ffbd is green in all 14 jobs.

## Evidence
- `149-VERIFICATION.md` (task 1 census check, task 2 per-module gates, task 2b CI run 43048440586).
- `149-AFTER/*.tsv`: per-module testcase tables identical to `149-BEFORE` apart from added tests.
- Added tests: 29 depth tests of phase 149 (util 2, model 5, mapper 6, metadata 2, emitter 9, plugin 5). Other NEW rows are phase 150 matcher-message tests, allowed explicitly and described in VERIFICATION.

## Deviations
- First CI run failed in `test-kt24` on a Maven Central HTTP 429 while downloading `kotlin-compiler-2.4.21.jar`; rerun of the failed job passed.
- The gate script wrote the first diffs without the allow-new-class lists (bash 3.2 has no `declare -A`); the final diffs were recomputed from the saved TSVs, disclosed in VERIFICATION.
- testkit `skipped` attribute (1) differs from the TSV skipped rows (19); AFTER and BEFORE TSVs are identical, so not investigated.

## Out of scope
D5 (test-class-local helpers) and D6 (compiler-generated data-class recursion) stay with the user (see `149-RESIDUAL.md`).
