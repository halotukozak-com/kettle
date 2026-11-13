---
phase: 134-closing-disclosure-full-collision-check-blanket-gate
plan: 02
subsystem: testing
tags: [collision, kotlinx-io, derived-jars, scala-3.9.0]
requires: []
provides:
  - eight-library collision test (COMMUNITY2-10)
  - non-vacuous kotlinx-io mapperUnsupported gate
key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Community2AllEightCollisionTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CollisionClasspathHelpers.kt
    - .planning/phases/134-closing-disclosure-full-collision-check-blanket-gate/134-EVIDENCE-collision.md
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxIoCoreRealLibraryConsumerProofTest.kt
metrics:
  completed: 2026-11-10
---

# Phase 134 Plan 02: Eight-library collision test and non-vacuous kotlinx-io gate Summary

One test derives all eight headline jars with the real DerivedJarAssembler and finds zero duplicate entries, zero shared `$package` facade packages, zero derived-vs-sibling duplicates, and a clean -Werror Scala 3.9.0 compile with the combined E2E string; the kotlinx-io mapper gate now asserts on dotted names with a positive control and was shown to fail under a wrong owner.

## Results

- `Community2AllEightCollisionTest`: 1 test, 0 failures (XML). Measured output in `134-EVIDENCE-collision.md`.
- `KotlinxIoCoreRealLibraryConsumerProofTest`: 4/4 green; negative control failed as intended and was reverted.
- Wave1CollisionTest and KotestOkioSqldelightKotlinxIoCollisionTest untouched and green.
- Ktor's plain `kotlinx-io-core-jvm-0.9.1` sibling was present before the headline-key filter and absent after it.
- The 8 older proof tests with the same vacuous pattern are listed in the evidence file (not swept).

## Deviations from Plan

None - plan executed as written. The measurement run was green, so no collision needed disclosure.

## Self-Check: PASSED

Counts read from build/test-results XML; commits 8c77cc8a and c2d86ccf exist.
