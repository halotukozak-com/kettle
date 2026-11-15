---
phase: 177-pins-census-01-census-refresh-and-known-gap-guard
plan: 01
status: partial
requirements: [PINS-01]
---

# 177-01 Summary

Census refreshed against origin/main a695335b3 (read-only: `git fetch`, `git grep`, `git show`; no checkout, no Gradle).
Output: `CENSUS.md` (63 rows: 22 source markers, 39 fixture keys, 2 `@Disabled` without marker).

## Measured (re-run at the end)

- Guard grep: 62 hits = 23 source-marker lines + 39 fixture keys; one source hit (`FixtureKnownGap.kt:10`) is a doc comment, so 61 real pins.
- `@Disabled`/`@Ignore` outside spikes: 2 (Deep tests, no marker). Spike files: 16 (earlier census said 17).
- Since 2026-11-14: 4 rows gone (PR #56 stale pins, PR #40 suspend value-class lane), one marker shifted (774 -> 771). Stale list is empty.
- Owners: 54 rows Phases 178-181, 6 upstream (scala/scala3#27176), 2 Phase 182, 1 negative.

## Not done

Task 2 run step: the -jar twins, kotlinx-html and ktor star-projection fixtures were not run (no Gradle allowed). Those rows stay `read`; 8 rows keep `ran` from the earlier run. Needs one CI or scratch-branch leg.

## Notes for 177-02

- Deep tests have no markers on main; the guard needs markers on them or they must be budgeted/allow-listed.
- Budget starts at 62 if the doc comment stays, 61 if `FixtureKnownGap.kt:10` is reworded.
- Guard must not hard-code `docs/TEST_PINS.md` (v0.24 moves it).
