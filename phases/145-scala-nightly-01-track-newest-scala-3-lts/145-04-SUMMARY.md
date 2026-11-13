---
phase: 145-scala-nightly-01-track-newest-scala-3-lts
plan: 04
subsystem: ci
tags: [scala-legs, ci-matrix, docs]
requires: [145-02, 145-03]
key-files:
  modified:
    - .github/workflows/ci.yml
    - README.md
    - docs/COMPATIBILITY.md
    - docs/FEATURE_PARITY.md
    - docs/tasty-version-target.md
    - docs/version-configuration.md
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyVersionTarget.kt
metrics:
  completed: 2026-11-13
---

# Phase 145 Plan 04: Three-leg CI matrix and docs Summary

Tasks 1 and 2 are done; Task 3 (first-master-run gate) is NOT done because it needs a push. The plan is therefore not complete and no roadmap or requirement box is ticked.

## Precondition shortfall (not waived)

The plan requires `VERDICT: PASS` in 145-03-GATE-EVIDENCE.md. That file says `VERDICT: FAIL`: no completed CI run exists (Kotest 6.2.7 404/429, self-hosted runner lost communication). Only a local re-measurement exists: 3.9.0 and 3.3.9 clean, 3.10.1 with 74 known failures (73 TastyDump goldens, 1 stdlibcmp fixture). The user did not waive this. The edits were made anyway as requested; every step that depends on PASS (including all of Task 3) stays unticked. The evidence file was not edited.

## What changed

- ci.yml `matrix` job: runs `scala_legs.py validate` then `matrix`, appends to `$GITHUB_OUTPUT`; new outputs `primary-versions`, `nonblocking-versions`, `floor-version`, `next-version`. A malformed leg list fails the run.
- `lint`, `build`, `test-kt` use `primary-versions` (LTS leg only).
- The per-leg jobs use `scala3-versions` (3.3.9, 3.9.0, resolved next) with job-level `continue-on-error` for `nonblocking-versions`. In the actual 147 layout these are `test-plugin`, `test-rest`, `test-gradle-plugin`, `showcase` and `collect-reports`, not the plan's `test-default`.
- Lint literal guard and COMPATIBILITY.md assertion read `compat-versions`, and require `3-next` in COMPATIBILITY.md when the leg list contains `next`. Portable bash 3.2 syntax (no `mapfile`).
- Docs: COMPATIBILITY.md "Scala 3 legs" section, version-configuration.md (key table, CI layout, floor-patch and LTS bump runbooks), tasty-version-target.md, FEATURE_PARITY.md, README.md (also tasty-query 1.9.0 corrected to 1.10.0). TastyVersionTarget.kt: one KDoc line.

## Deviations

- Job names differ from the plan (see above); `build` is single-leg now, so floor and next legs of the test jobs compile cold (they still declare `needs: build`).
- No Scala-line exclusion ledger paragraph as a ledger: none exists (145-03 added none); the docs say tests are leg-aware instead.
- README/FEATURE_PARITY wording that the plan did not enumerate (Arrow command now `-PscalaTestVersion=3.9.0`).
- 147-02/147-03 preconditions: 147-02-EVIDENCE.md and 147-03-TIMINGS.md exist but were not re-audited.

## Validation

`python3 -B -m unittest test_scala_legs`: 36 tests OK; `scala_legs.py validate`: OK; actionlint clean; YAML outputs-referenced check passed; no concrete leg literal outside the allowed lines.

## Open: Task 3 (needs a push)

Watch on the first CI run: job counts (matrix 1, lint 1, build 1, test-kt 6, test-plugin/test-rest/test-gradle-plugin/showcase/collect-reports 3 each); that `next` (3.10.1) jobs fail without failing the run; artifact `test-reports-scala-3.9.0` plus the 3.3.9 and next names; collect-reports on non-LTS legs (its `needs` waits for all test-kt jobs); cache writers (three legs now write the same master caches, 10 GB limit); runner loss and the Kotest 404/429 problem.
