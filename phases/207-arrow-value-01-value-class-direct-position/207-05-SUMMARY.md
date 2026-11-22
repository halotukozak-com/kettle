---
phase: 207-arrow-value-01-value-class-direct-position
plan: 05
subsystem: fixtures, docs (no production change)
tags: [value-class, generic, smoke, docs, census]
requirements: [ARROW-03]
pr: https://github.com/halotukozak-com/kettle/pull/264
commits: [2433372b1]
---

# Phase 207 Plan 05: closure smoke, docs and re-measurement Summary

One end-to-end smoke fixture (plugin lane plus `-jar` twin) and a docs refresh. No production code changed.

## Measured (origin/main 35f4d7ae2, includes PRs 253, 256, 257, 260)

Census run with a copy of measure-arrow.sh whose output was redirected here (`arrow-failures-207-05.json`); the build-tool lane was skipped (not relevant to the value-class cause).
- consumer-arrow-core-jackson and consumer-arrow-core-jackson2: value-class cause 0 (27 emitted, 0 refused each).
- consumer-arrow-core: value-class cause 1, `Accumulate.accumulateAll` (abstract generic value class parameter, the user-decided intended negative).
- plugin-source: value-class cause 1, the same declaration.
- Before: 104 consumer / 92 source refusals.

## Smoke

`generic-vc-collection-smoke` and `-jar`: Nel/Nes pair with `distinct`, `flatMap`, `toNonEmptySet` (members) and `toNonEmptyListOrNull` (nullable Iterable extension), compared against Kotlin-computed expected output. Passed on first run on unchanged main (so not red-first: nothing left to fix). Run: `PluginDeriveFixtureFactoryTest` with `-Pkettle.fixtureFilter=generic-vc-collection-smoke`, 2/2.

## Docs

`docs/guide/unsupported-constructs.md`: VALUE_CLASS registry row, section text, pin list and the not-derived table updated; nullable-over-reference parameter/receiver and the abstract generic value class parameter are listed as refused, the latter documented as a known gap with the AbstractMethodError reason.

## Plan staleness

- The three `KNOWN-GAP` pins near lines 487/607/764 of `Scala3TypeMappingTest` do not exist (no such markers in the file); the mapper tests there pin the reference-level refusal, which still holds, so they were left unchanged.
- `ARROW-COVERAGE-BASELINE.md` is not at the planned path (`kettle-compiler-plugin/src/test/resources/arrow/` does not exist) and nothing in the repo is a known-gap budget for these pins, so there was nothing to lower.
- `UnsupportedFeature.kt` is not in kettle-mapper main; `Scala3TypeMapping.kt` KDoc left unchanged.
- The planned "kotlinc fixture with Nel/Nes pair" smoke used own Nel/Nes definitions mirroring arrow-core, not arrow itself.

## Not verified

- CI on all Scala/Kotlin legs (not run locally); the rest of the suite.
- Build-tool lane of the census (skipped); census SCALAC/SMOKE per-module lines not inspected.
- Value-class cause of 1 in two lanes depends on the user's written approval of the abstract-parameter negative; a spike may be planned later.
