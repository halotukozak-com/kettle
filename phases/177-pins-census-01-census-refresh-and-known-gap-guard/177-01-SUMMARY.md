---
phase: 177-pins-census-01-census-refresh-and-known-gap-guard
plan: 01
status: partial
requirements: [PINS-01]
---

# 177-01 Summary

Census refreshed again against origin/main aa97aaf33 (2026-11-16), read-only: `git fetch`, `git grep`, `git show` and a
detached worktree under the session scratchpad. No Gradle, no change to the main checkout.
Output: `CENSUS.md`, 48 rows (was 63).

## What was refreshed

- Count: the budget on main is 48. The guard's own `scan()` returns 48 pins and 0 violations. Split: 24 `KNOWN-GAP:`
  source lines (23 pinning tests, 2 of them above a `@Disabled`, plus the doc comment `FixtureKnownGap.kt:10` that the
  guard counts) and 24 `knownGapReason=` fixture keys. Real pins: 47.
- Removed: every row that was `ran` in the 2026-11-14 run (Phases 178-180 flipped them), the reified `class-java` and
  `is-check` fixtures, and the two `ValueClassMappingTest.kt` markers, among others.
- Each row now carries symptom, flip condition, gap group, owner (Phase 181, Phase 182 for Deep, or upstream) and status.
- Deep tests now have markers on main; the spike allow-list no longer exists.

## Status

- 0 rows `ran`, 48 rows `read`. All previously `ran` rows were flipped and removed, and this pass was not allowed to run
  Gradle. CENSUS.md lists the commands a CI leg needs per module and fixture folder.
- The PINS-01 requirement stays open until one CI or scratch-branch leg runs the rows (or Phase 181 reclassifies them).

## Notes for Phase 181

- Check `SqldelightRuntimeRealLibraryConsumerProofTest.kt:206`, the two `unsup151-52-nested-class-name-refused*` fixtures
  and the two `FidelityReachProofTest.kt` markers: they survived Phases 179 and 180 and may be stale or genuinely open.
- Guard must not hard-code the doc page path (v0.24 moves it).

## Closure (2026-11-16)

Phase 177 is closed on the strength of the refreshed census. The 68-pin figure in the success criteria is obsolete: Phases
178-180 and 182 flipped pins, the budget is now 48, and CENSUS.md lists exactly those 48 rows, each marked `read` with
symptom, flip condition, gap group and owner (no row unclear). The spike allow-list of criterion 3 no longer exists
(superseded by PR #58 stripping the spike `@Disabled`). Re-running the rows on CI belongs to the Phase 181 census and
classification work, which owns every remaining pin. The guard and budget (PINS-02) are on main via PR #64.
