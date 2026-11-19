---
phase: 218-perf-algo-01-pipeline-algorithm-review-on-large-inputs
plan: 01
subsystem: performance
tags: [measurement, derivation-pipeline, allocation, lost-work]
requires: [217-03]
provides:
  - per-stage growth of the derivation pipeline at ten input points, with named causes
  - KEEP/DROP decision per candidate with the deciding number
affects: [218-02]
key-files:
  created:
    - .planning/phases/218-perf-algo-01-pipeline-algorithm-review-on-large-inputs/218-01-MEASUREMENTS.md
metrics:
  completed: 2026-11-19
---

# Phase 218 Plan 01: pipeline algorithm review, measured (partial)

Status: partial. Measurement only; PERF-03 stays open. No source change reached the repository; all probes lived in a throwaway worktree on origin/main fe2b457279c7001f902e1b35ec12584928784c96 (removed).

## Result

- No pipeline stage meets rule S (allocation ratio per doubling above 2.5 on two consecutive doublings). Total allocation per doubling on the member axis: 1.41, 1.78, 1.81, 2.27. Stage maxima above 2.5 occur once, never twice in a row; isolated-dimension sweeps give 1.9 to 2.1 for every stage.
- One real quadratic term exists (`MetadataModuleExtractor.processEntries`, `remaining.drop(1)` per entry), but on real inputs it saves 2 MB and 0.2 percent of wall: DROP, recorded as an accepted entry.
- One lost-work item passes rule W: the extractor reads and parses every target class twice (pre-pass plus main loop); a parse-once variant recovers 3.26 to 6.76 percent of the warm stdlib derivation (+24 MB retained heap). KEEP.
- `parallel-extract-map` (upper bound 9.1 to 11.2 percent at 4 workers) and `batch-jars-per-process` (0.82 s saved for 3 jars) are KEEP as measurement results, gated by their accepted dashboard decisions.
- DROP: walk-listing (2.75 to 2.88 percent), cache-lost-work, attribution class re-read (0.95 percent), per-read zip open (2.3 percent), index built twice, emission idle workers (jar and `.tasty` byte-identical at 1, 2, 4, 8 workers).

Full table of 18 DECISION lines is in 218-01-MEASUREMENTS.md.

## Not measured / unproven

- Gradle, sbt and Mill cold and warm build runs; concurrent Compile/Runtime cache miss race in sbt and Mill.
- Wall columns of the mem* points and cold runs (external load spike); allocation is valid.
- Parallel gains are upper bounds only.
- Cause of the third read of 297 stdlib classes is a hypothesis.

## Deviations

None from the plan. The test-first cache assertion (1 hash per jar per evaluation) was red (observed 2); recorded as a finding, about 0.1 percent of wall.

## Open choices

On the dashboard: `extract-entries-list-drop-hygiene`, `extract-parse-once-shape`.
