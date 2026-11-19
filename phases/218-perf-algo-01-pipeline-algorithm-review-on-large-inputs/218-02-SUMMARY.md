---
phase: 218-perf-algo-01-pipeline-algorithm-review-on-large-inputs
plan: 02
subsystem: performance
tags: [extractor, parse-once, allocation]
requires: [218-01]
metrics:
  completed: 2026-11-19
---

# Phase 218 Plan 02: pipeline fixes and accepted entries (partial: PERF-03 stays open)

Pull request 234 (non-draft, not merged), head ecdf3292612ddf4ef468109665c2bfa05ff0a12a, branch perf/extractor-parse-once.

## Candidates and final status

| candidate | status |
|---|---|
| read-twice-extract-parse | fixed (PR 234): classes parsed once and retained (dashboard: retain); reads 2 to 1 per class |
| extract-entries-list-drop | fixed (PR 234, dashboard: fix): allocation 46.5/157.0/570.0 MB to 7.4/14.9/30.0 MB at 4000/8000/16000 classes |
| parallel-extract-map | accepted (dashboard: accept) |
| batch-jars-per-process | accepted (dashboard: accept); would need its own plan |
| walk-listing, cache-lost-work, read-twice-attribution-class, read-twice-zip-open, index-built-twice, emission-idle-workers | accepted, see 218-02-ACCEPTED.md |
| the eight stages | linear or accepted, one section each in 218-02-ACCEPTED.md |

## Proof
218-02-PARITY.txt: RED then GREEN with numbers, jar and per-.tasty digests of stdlib and arrow-core identical to origin/main at 1, 2, 4, 8 workers, javap diff confined to ClasspathIndex, MetadataModuleExtractor and the new test.

## Deviations
- detekt LongMethod on the per-entry handler: multi-file part handling moved into a local function (extra commit).
- The TASTY hash-hook snapshot was not run; real-jar per-.tasty digests were used instead.
- No documentation page changed: no rule of the measurements belongs in a docs page.

## Not proven
- Compat legs (Kotlin 1.9 to 2.4) were still pending when this was written; build, detekt, lint, test-plugin, test-rest, showcase and test-gradle-plugin passed; the launcher lane is skipped on pull requests (not exercised).
- Heap increase measured only on stdlib (+24 MB in 218-01), not re-measured on the fixed code.
- Gradle, sbt, Mill runs not exercised.

PERF-03 is NOT ticked; the phase is NOT marked done.
