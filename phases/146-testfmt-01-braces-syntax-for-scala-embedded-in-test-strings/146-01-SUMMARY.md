---
phase: 146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings
plan: 01
subsystem: testing
tags: [census, measurement, scala-in-strings]
requires: []
provides: [live census, drift report, sink and position survey, E018 measurement]
key-files:
  created: [146-census.tsv, 146-detail.tsv, 146-DRIFT.md, 146-sinks.tsv, 146-positions.tsv, 146-MEASUREMENTS.md, 146-baselines/kettle-testkit-146-01-full.totals, 146-baselines/kettle-testkit-146-01-full.cases]
metrics:
  completed: 2026-11-12
---

# Phase 146 Plan 01: Measurement Summary

Census of Scala embedded in Kotlin test strings re-measured at HEAD d0ea4bdd: 278 strings in 109 files, 281 indentation
openers in 48 files, 0 collapsed lines, identical to planning time; frozen batch lists of plans 02-05 have zero drift.

## What changed

Only planning artifacts were added; no source or test file was edited. The census, drift check, sink survey and position survey
are scripted (`146-tools/census.py`, `check-lists.py`, `check-braces.py`) plus small throwaway scratchpad scripts for the sink
and position tables; the sink and position verdicts were then read by hand (36 SCALA-HEUR sample rows, all 14 ESCAPED rows, all
compiled=0 files).

## Evidence

Commit base for both worktrees: d0ea4bddd7a74fabc78ad00ee5c8c1429eb00b97.

| | planning (2ba9848f) | live |
|---|---|---|
| files with strings | 110 | 109 |
| strings | 278 | 278 |
| collapsed | 0 | 0 |
| colon / eq / ctl openers | 156 / 101 / 24 | 156 / 101 / 24 |
| esc_open / esc_eq | 2 / 1 | 2 / 1 |

Full kettle-testkit run: 468 tests, 13 failures, 0 errors, 1 skipped; no E018 anywhere (see MEASUREMENTS section 2). Detector
selftest: 19 forms, 0 missed, 0 false positives. Collapse experiment recorded in MEASUREMENTS section 3 (E103/E018/E040).

## String ledger

278 strings classified at file level in 146-sinks.tsv (COMPILED 246, EXTERNAL-TOOL 32); per-string ledgers are the batch
plans' job.

## Position ledger

No position-dependent assertion: 83 hits read, 0 POSITION-SENSITIVE (146-positions.tsv).

## Residual check output

Before any edit: 176 RESIDUAL lines (the work of plans 02-05). Nothing to report after edits (none made).

## Not proven locally

Nothing proven by skipped tests; no batch edit exists yet.

## Kept sites

None yet. Out-of-scope observation: kettle-coroutines-runtime/src/test/scala/.../FlowReifiedNegativeControlTest.scala holds an
indentation Scala string inside a `.scala` file (excluded by scope).

## Deferred: foreign-dirty

None; no foreign-dirty test file appeared in the census and the main tree held no foreign edits.

## Deviations

- The 13 testkit failures (SqldelightRuntimeRealLibraryConsumerProofTest 5, VarargFixtureTest 1, VersionSkewConsumerProofTest 7)
  are pre-existing at HEAD from Phase 151 behavior changes, not E018; plan 02 owns SqldelightRuntimeRealLibraryConsumerProofTest
  and must keep those 5 outcomes unchanged (FAIL before and after) or wait for a fix.
- Sink table is file-level with per-string refinement left to batches; no TEXT-INPUT or GOLDEN-STAYS string was found.

## Unverified

IDE reformat, CI status for HEAD, full runs of other modules, any edit-time behavior (no edit was made).
