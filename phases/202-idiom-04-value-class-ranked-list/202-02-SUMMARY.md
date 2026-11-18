---
phase: 202-idiom-04-value-class-ranked-list
plan: 02
subsystem: metadata-frontend
tags: [value-class, pilot, idiom]
requires: [202-01]
provides:
  - MetadataDiagnostic.subject typed NonEmptyString (PR #177)
key-files:
  modified:
    - kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataDiagnostics.kt
decisions:
  - V4 method confirmed safe to repeat; compile errors find every direct compare site
metrics:
  completed: 2026-11-18
  tasks: 3
---

# Phase 202 Plan 02: V4 pilot Summary

`MetadataDiagnostic.subject` and `skip(subject, ...)` migrated to `NonEmptyString`, test first (RED a08a86a84, GREEN 821ac1bb9), PR https://github.com/halotukozak-com/kettle/pull/177 (non-draft, not merged).

## Real versus estimated

- Main: 19 `skip` sites (matches audit) in 4 files, all wrapped with `NES(...)`; two sites already had `internalName` as NES (dropped `.toString()`). Main edit time about 10 minutes.
- Tests: 12 metadata-frontend test errors, 24 testkit test errors (compare sites 18, constructions 6), 0 in compiler-plugin/consumer. 14 testkit files touched; audit estimate (~25 compare sites, 9 constructions) was close.
- Silent traps (`shouldBe "..."` on Any, compiles but fails): MetadataReaderTest x2, ClassifierRefNormalizationTest x1, SqldelightRuntime `map { it.subject }` with `shouldNotContain` x1; found only by grep, not by the compiler.
- Total about 1 hour, 2 commits, 28 files.

## Predictions P1-P4

- P1: only the audited signature changes: private ctor plus synthetic marker ctor, `getSubject-_MszpII()`, `skip-slgevls(KSourceLocation, String, String)`. No Java or reflection callers in gradle/sbt/mill plugins.
- Boxing: javap of the four extractors shows no `NonEmptyString` box/unbox; `skip` and `getSubject` use raw `String`.
- Verified locally: `:kettle-metadata-frontend:test` (pass), full `compileKotlin compileTestKotlin` (pass), `:kettle-testkit:test` for TooNewMetadataVersionAssemblyTest, VersionSkewConsumerProofTest, InnerClassConsumerProofTest (pass). Not run locally: all other suites (CI).

## Deviations

- Task 3 asked for a draft PR; the instruction was a non-draft PR, so a non-draft PR was opened.
- RED tests placed in metadata-frontend (the type under change), not kettle-util; the NES type already exists.
- `--offline` could not resolve ktor for the test task; tests ran online.

## Verdict for batches

V4 repeats safely: add invariant test, change type, let the compiler list main sites, grep `shouldBe`/`shouldNotContain`/`in` on the field for silent traps, wrap compares in `.toString()`.
