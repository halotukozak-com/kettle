---
phase: 143-testutil-02-kotest-matchers
plan: 04
status: complete
requirements: [TESTUTIL-02]
---

# 143-04 kettle-consumer-support: assertTrue/assertFalse to Kotest matchers

## Result

21 `assertTrue`/`assertFalse` calls in 3 test files (`DerivedJarCacheTest`, `KettleDoctorReportTest`,
`KotlinJarClassifierTest`) are now Kotest matchers (`shouldBe`, `shouldContain`, `shouldMatch`); a message is kept
via `withClue` only where it said more than the matcher prints. No `assertTrue`/`assertFalse` remains in the
module, so the kept-sites ledger is empty. `kettle-consumer-support/build.gradle.kts` gained
`testImplementation(libs.kotest.assertions.core)`.

The edits were made by the `agy` CLI (model `gemini-3.8-flash-medium`) in an isolated worktree from the mapping
table in 143-RESEARCH.md, then reviewed, compiled and tested here.

## Parity

`python3 143-tools/test-counts.py compare` on `./gradlew :kettle-consumer-support:test`: before
`tests=29 failures=0 errors=0 skipped=0`, after `tests=29 failures=0 errors=0 skipped=0`, no allowed additions,
exit 0. Baseline files are under `143-baselines/kettle-consumer-support.{before,after}.{totals,cases}`.

## Notes

- Kotest adds `kotlinx-coroutines-core` 1.10.2 and `kotlin-reflect` 2.2.21 to this module's test runtime classpath.
- The compile prints `Unused return value of 'store'` warnings from `DerivedJarCacheTest`; they concern
  `DerivedJarCache.store`, not a matcher.

Self-Check: PASSED
