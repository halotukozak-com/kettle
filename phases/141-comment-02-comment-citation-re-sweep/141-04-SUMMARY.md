---
phase: 141-comment-02-comment-citation-re-sweep
plan: 04
subsystem: comment-hygiene
tags: [comments, citations]
requires: [141-03]
provides: [residual citation strip, plan-ID census]
key-files:
  modified: [KettleConsumerSampleProject.kt, scala-consumer/Main.scala, 21 kettle-compiler-plugin test files]
  created: [141-04-PLAN-ID-CENSUS.tsv]
completed: 2026-11-10
---

# Phase 141 Plan 04: Residual citation strip Summary

Comment-only removal of plan-ID and planning-doc citations from the deferred gradle-plugin file, the scala-consumer example and 21 kettle-compiler-plugin test files.

## Commits

- 42ecc998: Task 1, KettleConsumerSampleProject.kt (4 KDoc citations) and Main.scala (1 pointer, now `docs/FEATURE_PARITY.md`)
- 6d4cbc4d: Task 2, census TSV
- b2d602c0: Task 3, 21 files stripped

## Census

68 plan-ID-shaped hits: 40 comment (stripped), 13 string literal, 13 external date, 2 backtick name (all left); plus 9 planning-doc pointer sites stripped. Measured with `git grep -P` because `-E` ignores `\b` on this host.

## Deviations

- Phase 140 has GATE-EVIDENCE and a close commit (718baf2b) but no 140-VERIFICATION.md; proceeded per orchestrator instruction.
- Extra pointers beyond the plan's 5 stripped: 14-DEFARG-VERDICT.md, 13-INNER-VERDICT.md, 12-DELEGATION-PROBE.md, 49-02-suspend-detection.txt, evidence/62.2-05.
- Markdown files under kettle-compiler-plugin/src/test/resources still cite planning docs (out of scope: not *.kt/*.scala).
- The pre-existing uncommitted kettle-mapper NestedClassRouting.kt change was not touched.

## Open items

CI parity (per-testcase) PENDING. COMMENT-02 ticks left for the orchestrator.
