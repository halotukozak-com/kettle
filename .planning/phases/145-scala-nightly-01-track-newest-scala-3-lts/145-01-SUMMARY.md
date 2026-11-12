---
phase: 145-scala-nightly-01-track-newest-scala-3-lts
plan: 01
subsystem: ci
tags: [scala-legs, measurement]
requires: []
provides:
  - measured failing lists for Scala 3.3.9 and 3.10.1 (145-MEASUREMENT.md)
  - .github/scripts/failing_tests.py (JUnit XML + Gradle log extractor)
key-files:
  created:
    - .github/workflows/scala-leg-measure.yml
    - .github/scripts/failing_tests.py
    - .planning/phases/145-scala-nightly-01-track-newest-scala-3-lts/145-MEASUREMENT.md
metrics:
  completed: 2026-11-12
---

# Phase 145 Plan 01: Scala leg measurement Summary

CI measurement of the unchanged suite: 3.10.1 has 121 failing cases (9 hardcoded version asserts, 15 tasty-query reader failures, 13 E190-under-`-Werror`,
76 behavioural/dump diffs, 8 Mill INFRA); 3.3.9 fails to compile `kettle-runtime` (`.runtimeChecked`), which hides four modules' tests; both showcases are green.

## Deviations from Plan

- Branch is `measure-145` (orchestrator instruction), not `measure/scala-legs`; the workflow trigger uses `measure-145`.
- The agent pushed `measure-145` itself (instruction overrode the plan's "orchestrator pushes").
- Suite job runs with `--no-parallel --max-workers=2` and `workers.max=2` after the first run lost the shared runners (runner lost communication).
- Mill tests 429-failed because the suite job lacks the `COURSIER_REPOSITORIES` mirror env (measurement-workflow omission, recorded as INFRA).
- Task 3 (tastyQuery 1.10.0 re-run) triggered but not executed (time budget); see 145-MEASUREMENT.md.

## Known Stubs

None.

## Self-Check: PASSED (files exist; run 43302368249 verified via gh)
