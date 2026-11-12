---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 52
subsystem: mapper
tags: [NESTED_TYPE_REFERENCE, non-identifier-name, evidence, c-proof]
requires:
  - phase: 151
    provides: companion hosting of nested classes (plans 19, 21), nested object/data object hosting (plan 53)
provides:
  - measured proof that a nested class with a non-identifier name cannot be reached from Scala (adopted: (c))
affects: [151-23 closing plan (retain NESTED_TYPE_REFERENCE, cite 151-52-MEASUREMENTS.md)]
key-files:
  created:
    - .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-52-MEASUREMENTS.md
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/NonIdentifierNestedClassPathTest.kt
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-52-real-class-unreachable/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-52-real-class-unreachable-jar/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-52-nested-class-name-refused/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-52-nested-class-name-refused-jar/
completed: 2026-11-12
---

# Phase 151 Plan 52: Non-identifier nested class name Summary

The user belief (Scala can read the JVM name `Outer$Weird name`) was measured first and is refuted: scalac reads the real Kotlin class but flat-encodes the name to `Outer$Weird$u0020name`, so every Scala-side reference fails with `NoClassDefFoundError`/`NoSuchMethodError`. Adopted outcome: (c); no production file changed.

## Measurement excerpt (full table in 151-52-MEASUREMENTS.md)

- Kotlin: `p/Outer$Weird name.class`; scalac for the same source name: `p/Outer$Weird$u0020name.class`.
- Consumer `new p.Outer.\`Weird name\`(4).twice()` against the real jar compiles, then `NoClassDefFoundError: p/Outer$Weird$u0020name`.
- Pre-encoded name pickled (row 2), type alias (row 3), Scala forwarder (row 4): all the same encoded flat name; `describe(w)` / `make()` in signature position: `NoSuchMethodError` on the encoded descriptor. `@targetName` on a class: compile error. Companion hosting (row 6) changes only the owner.

## Per-shape final class

| Shape | Final | Evidence |
|---|---|---|
| nested class with a non-identifier name (`Outer.\`Weird name\``) | (c) | rows 0-6; fixtures `unsup151-52-real-class-unreachable`, `-jar` |
| top-level class with a non-identifier name | same limit (row 7), outside this lane | row 7 |
| plain nested class (control) | unchanged, representable | `NonIdentifierNestedClassPathTest` control |

## TDD / evidence

(c) outcome: the proof tests are GREEN by construction (RULES section 5), so there is no RED. Task 1 measurements were taken before any test was written; `git diff --stat` over `*/src/main/*` is empty.

- Mapper: `:kettle-mapper:test --tests '*NonIdentifierNestedClassPathTest*'` 5 tests, 0 failures.
- Fixtures: `PluginDeriveFixtureFactoryTest` run with only the four `unsup151-52-*` folders present (the factory cannot filter dynamic tests by name; the full fixture directory was restored afterwards, no tracked file changed): 4 tests, 0 failures, runtime-error fixtures matched `NoClassDefFoundError: kettle/sample/Outer$Weird$u0020name` exactly.

## Deviations from Plan

- Jar-mode refusal twin has no `expected.warnings` and no warnings-based check: derived-jar mode does not expose Kettle warnings (the runner throws otherwise); it asserts only that the rest of the file derives and runs.
- Commit is a single commit (MEASUREMENTS, tests, fixtures, SUMMARY) per the invoking instructions, not one per task.
- The mapper test carries no pointer to the MEASUREMENTS file in comments (RULES section 1 forbids plan ids in source); the KDoc states the measured reason instead.
- The plan 23 amendment is not made here (outside this plan's files); closing plan 23 must retain NESTED_TYPE_REFERENCE and cite 151-52-MEASUREMENTS.md, only after the CI-confirm line resolves.

## Parity

No production or existing test file changed, so every existing suite is identical by construction; only the 5 added mapper tests and 4 added fixtures differ. No base-vs-working-tree suite run was performed (full suites are CI-only).

## Enum-entry audit

`git grep -nw NESTED_TYPE_REFERENCE -- '*/src/main/*'`: 3 hits (`UnsupportedFeature.kt` entry, `Scala3TypeMapping.kt` non-identifier branch, `KotlinToScala3Mapper.kt` refused-nested-enum/object reference branch). The entry stays.

## Real libraries

CI-PENDING (not run): no `mapperUnsupported` movement is predicted; the census shape stays refused.

## CI-PENDING

The four `unsup151-52-*` fixture folders must be green on the pinned kotlinc/scalac in CI; until then NESTED_TYPE_REFERENCE is UNCONFIRMED as a (c) and the lane stays PARTIAL for it (RULES section 5).

## What still fails after this lands

- Any declaration whose signature mentions a nested class with a non-identifier name is still refused with the pinned `non-identifier path segment` reason (this is the (c)).
- Top-level classes with non-identifier names are unreachable for the same reason (row 7); not addressed here.
- A forwarder or bytecode copy under the encoded name would change type identity; not adopted.

## Self-Check: PASSED

MEASUREMENTS file, test file and the four fixture folders exist; mapper and fixture runs above are green.
