---
phase: 217-perf-fix-01-fix-proven-superlinear-sites
plan: 03
subsystem: performance
tags: [name-table, facade-merge, allocation, tasty]
requires: [217-01, 217-02]
provides:
  - per-item KEEP/DROP decisions for the five remaining census items, with raw numbers
  - linear-allocation dotted-name interning in NameTableWriter
  - single-rebuild facade collision merge in ModuleMapping
affects: [217-04]
key-files:
  created:
    - .planning/phases/217-perf-fix-01-fix-proven-superlinear-sites/217-03-MEASUREMENTS.md
    - .planning/phases/217-perf-fix-01-fix-proven-superlinear-sites/217-03-PARITY.txt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/NameTableWriter.kt
    - kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ModuleMapping.kt
  tests-added:
    - kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/pickle/NameTableQualifiedPinTest.kt
    - kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/pickle/NameTableQualifiedAllocationTest.kt
    - kettle-mapper/src/test/kotlin/halotukozak/kettle/mapper/FacadeCollisionMergeTest.kt
metrics:
  completed: 2026-11-19
---

# Phase 217 Plan 03: remaining census items, measured, then the kept two fixed (partial)

Status: partial. All five items were measured on origin/main (380414222, pull request 219 merged) and decided by the fixed rule; the two items this plan owns were KEEP and are fixed in pull request 221 (non-draft, all CI jobs green). PERF-02 stays OPEN and Phase 217 is not marked done; plan 217-04 still has to read the decisions below (none of its three items is KEEP, so it has nothing to fix unless the user overrides a decision).

## Decisions (from 217-03-MEASUREMENTS.md)

| Item | Decision | Deciding number |
|---|---|---|
| name-table-qualified | KEEP (S) | allocation ratio per doubling 3.61 / 3.74 / 3.91 at 2500..20000 segments |
| migrate-methods | KEEP (S) | ratio 3.73, 3.84 (F sweep), 3.86, 3.93 (K sweep) |
| classpath-read-bytes | DROP | per-read allocation flat in N (ratios 1.00, 0.99); recoverable 8.65 ms = 0.77 percent of the 1127 ms warm stdlib derivation |
| nested-extraction | DROP | normalised ratio 0.85, 0.90 (threshold 1.3) |
| explode-walks-jar | DROP | scaling ratio 2.00 on allocation; recoverable 32.5 ms = 2.88 percent of the warm stdlib derivation (threshold 3 percent, close; no repeat taken) |

Recorded observation that is not a decision input: `mergeCrossFileToplevelCollisions` alone took a median 276.4 ms over the real stdlib module (about 24 percent of the 1127 ms warm derivation, ratio of two separate medians), contradicting the census claim of under 1 percent real effect. The fix is in.

## What changed

- `NameTableWriter.qualified` interns a dotted name left to right; QUALIFIED entries are keyed by (qualifier ref, selector ref); the DeepRecursiveFunction is gone. Allocation 411M -> 8.69M bytes at 20000 segments, ratio per doubling about 2.0.
- `mergeCrossFileToplevelCollisions` plans every colliding name from the facades as they were, then rebuilds each touched facade once; maps no longer key on a ref that hashes the whole source file. Allocation 110M -> 4.01M bytes (50 facades x 100 names), 68.7M -> 3.33M (200 facades x 20 names), ratio per doubling about 1.9.
- Output unchanged: SHA-256 pins captured on the old code, TASTY hash snapshot of 118 units identical, derived-jar digest identical, derived stdlib and arrow-core jars and their 336 `.tasty` files identical, javap differences confined to the touched classes and new tests (details in 217-03-PARITY.txt).

## Commits (branch perf/name-table-and-collisions, pull request 221)

c47a98e2b pin name table; e51110561 RED allocation test; 0804833d8 fix name table; e7e4365d0 pin facade merge; dfa419038 RED allocation test; f63811970 fix facade merge; 8c9529e62 format pin tests. Planning commit: 7a2ec4873 (measurements).

## Deviations from Plan

1. [Rule 3 - Blocking] The tasty-hash helper's anchor line has moved to `internal fun pickle(...)`; used a scratch copy of the script with only the anchor changed. The helper also truncates its target file when apply fails; the file was restored with a path-specific `git checkout` before any proof ran.
2. [Rule 1 - Lint] detekt flagged CognitiveComplexMethod in the first draft of the batch apply (split into a `FacadeMoves` class) and UseEmptyCounterpart in the new test (`listOf()` replaced by `[]`); ktlintFormat touched the two pin test files, committed as a separate style commit.
3. Test counts: compared the same targeted test set before and after (33/85 related tests, equal) and then plus the new classes (+3 in each module) instead of whole-module suites, which the run rules leave to CI.
4. The facade-merge RED run printed 6049504 bytes for the first size (the commit message quotes 6.14M from a separate run of the same code); both are the minimum of three runs of the same measurement and the ratio failure is the same.

## Known stubs / threat flags

None. No new Suppress, no budget file or baseline touched.

## Self-Check: PASSED

- 217-03-MEASUREMENTS.md, 217-03-PARITY.txt present; last five lines of MEASUREMENTS are the five DECISION lines.
- Branch commits listed above exist on origin/perf/name-table-and-collisions; pull request 221 checks all pass.
