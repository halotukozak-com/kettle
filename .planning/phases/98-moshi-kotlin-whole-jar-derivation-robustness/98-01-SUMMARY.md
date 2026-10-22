---
phase: 98-moshi-kotlin-whole-jar-derivation-robustness
plan: 01
subsystem: testing
tags: [gradle, fixture-jar, derived-jar-assembler, runtime-backing-spec, moshi-kotlin, red-first]

# Dependency graph
requires: []
provides:
  - "a genuinely all-plain fixture jar (plainOnlyFixture, kettle.plainonly.Thing), wired end-to-end from kettle-testkit through kettle-consumer's detachedJarProbe/system-property pattern"
  - "two RED DerivedJarAssemblerTest cases proving DerivedJarAssembler.assemble still throws IllegalStateException for a whole jar whose units legitimately need zero RuntimeBackingSpec sidecars"
  - "a committed, directly-measured fact: RuntimeBackingSpec.allFor summed over moshi-kotlin's own two real extracted+mapped units is exactly 0"
affects: [98-02-whole-jar-guard-fix]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "New fixture jars mirror the existing dataEnumSealedFixture sourceSet/Jar/configuration triple in kettle-testkit/build.gradle.kts, and the detachedJarProbe + dependencies{} + tasks.test wiring triple in kettle-consumer/build.gradle.kts"

key-files:
  created:
    - kettle-testkit/src/plainOnlyFixture/kotlin/kettle/plainonly/Thing.kt
  modified:
    - kettle-testkit/build.gradle.kts
    - kettle-consumer/build.gradle.kts
    - kettle-consumer/src/test/kotlin/dev/kettle/consumer/DerivedJarAssemblerTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt

key-decisions:
  - "Placed the plainOnlyFixture sourceSet/Jar/configuration triple directly after the reflectiveTargetFixture block in kettle-testkit/build.gradle.kts -- placement is not load-bearing, only the shape mirrored from dataEnumSealedFixture is."
  - "Added the plainOnlyFixture detachedJarProbe to kettle-consumer/build.gradle.kts as a fifth probe, extending the existing tasks.test block rather than creating a second one."

patterns-established:
  - "A fifth detachedJarProbe + dependencies{} + inputs.files/val/-D triple in kettle-consumer/build.gradle.kts, following the dataEnumSealedFixture/extContextFixture/signedFixture/mrjarFixture precedent exactly."

requirements-completed: []

# Metrics
duration: 3min
completed: 2026-10-22
---

# Phase 98 Plan 01: Wire plainOnlyFixture jar + RED proof + Open-Question-1 measurement Summary

**New all-plain fixture jar wired end-to-end (kettle-testkit sourceSet/Jar/configuration -> kettle-consumer detachedJarProbe), two RED `DerivedJarAssemblerTest` cases proving the whole-jar guard bug is still live, and a committed, passing measurement closing Open Question 1: `RuntimeBackingSpec.allFor` summed over moshi-kotlin's own real units is exactly 0.**

## Performance

- **Duration:** ~3 min (wall-clock across the two per-task Gradle runs; investigation/reading time not counted)
- **Completed:** 2026-10-22T23:13:56Z
- **Tasks:** 2 completed
- **Files modified:** 4 (plus 1 new file created)

## Accomplishments

- A real, kotlinc-compiled `plainOnlyFixture` jar (one class, `kettle.plainonly.Thing`, zero constructor properties, zero companion, zero enum, zero default/operator member) is fully wired: `kettle-testkit`'s `plainOnlyFixture` sourceSet/`plainOnlyFixtureJar` task/`plainOnlyFixtureElements` configuration, resolved by `kettle-consumer`'s `plainOnlyFixture` `detachedJarProbe` and exposed to `kettle-consumer`'s test JVM as `-Dkettle.plainOnlyFixture.jar=...`.
- Two new `DerivedJarAssemblerTest` methods are RED on this plan's own HEAD, both failing with the exact measured `IllegalStateException`:
  `emitter wrote no runtime-backing sidecar into <tmpdir> -- RuntimeBackingPass would silently no-op`
  proving `DerivedJarAssembler.assemble` still aborts on a genuinely all-plain jar before the 98-02 fix lands.
- One new, already-passing `MoshiKotlinRealLibraryConsumerProofTest` method measures `RuntimeBackingSpec.allFor` summed over moshi-kotlin's own two real extracted+mapped units and asserts it is exactly `0` (measured, printed: `MOSHI-KOTLIN-EXPECTED-SIDECAR-COUNT: 0`), closing 98-RESEARCH.md's Open Question 1 with direct evidence.
- All 7 pre-existing `DerivedJarAssemblerTest` methods and all 4 pre-existing `MoshiKotlinRealLibraryConsumerProofTest` pinned-gap methods stayed green and byte-identical.

## Task Commits

1. **Task 1: Wire the plainOnlyFixture jar end-to-end and add Fixture A's RED test** - `768c5334` (test)
2. **Task 2: Measure RuntimeBackingSpec.allFor over moshi-kotlin's real units (closes Open Question 1)** - `b973bbd2` (test)

**Plan metadata:** (this commit, docs: complete plan)

## Files Created/Modified

- `kettle-testkit/src/plainOnlyFixture/kotlin/kettle/plainonly/Thing.kt` - the plain, zero-arg-constructible, companion-less, property-less fixture class
- `kettle-testkit/build.gradle.kts` - `plainOnlyFixture` sourceSet, `plainOnlyFixtureJar` task, `plainOnlyFixtureElements` configuration, `plainOnlyFixtureImplementation`(kotlin stdlib) dependency, and the matching `inputs.files`/captured val/`-D` triple inside the existing `tasks.test { }` block
- `kettle-consumer/build.gradle.kts` - a fifth `plainOnlyFixture = detachedJarProbe(...)` + its `dependencies { add(...) }` block, and the matching `inputs.files`/captured val/`-D` triple inside the existing `tasks.test { }` block
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/DerivedJarAssemblerTest.kt` - a `plainOnlyFixtureJar` val (reusing the existing `kotlinStdlibJar` val) and two new RED `@Test` methods driving the real `DerivedJarAssembler.assemble` over the all-plain fixture
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt` - four new imports plus one new, already-passing `@Test` method measuring `RuntimeBackingSpec.allFor` over moshi-kotlin's own real extracted+mapped units

## Decisions Made

None beyond the interface-mirroring choices already called out in `key-decisions` above - the plan's own `<interfaces>` block specified the exact shape to replicate, and no judgment calls were needed on placement, naming, or wiring order.

## Deviations from Plan

None - plan executed exactly as written. Both tasks matched their `<action>` and `<verify>` sections verbatim; no auto-fixes, no blocking issues, no architectural questions.

## Issues Encountered

None.

## Exact RED failure text (Task 1)

Both new `DerivedJarAssemblerTest` methods fail with the identical measured exception (tmpdir path varies per run, confirmed from the JUnit XML at `kettle-consumer/build/test-results/test/TEST-dev.kettle.consumer.DerivedJarAssemblerTest.xml`):

```
java.lang.IllegalStateException: emitter wrote no runtime-backing sidecar into <tmpdir>/derived-work -- RuntimeBackingPass would silently no-op
	at dev.kettle.consumer.DerivedJarAssembler.assembleFromModule(DerivedJarAssembler.kt:143)
	at dev.kettle.consumer.DerivedJarAssembler.assemble(DerivedJarAssembler.kt:72)
```

JUnit XML confirms: `tests="9" skipped="0" failures="2" errors="0"` for `DerivedJarAssemblerTest` -- the 7 pre-existing tests passed unchanged, and exactly the two new Fixture-A tests failed with this exact message.

## Measured value (Task 2)

`expectedSidecarCount == 0`, printed verbatim as `MOSHI-KOTLIN-EXPECTED-SIDECAR-COUNT: 0` in the test's system-out (confirmed in `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.MoshiKotlinRealLibraryConsumerProofTest.xml`). JUnit XML confirms `tests="5" skipped="0" failures="0" errors="0"` -- all 4 pre-existing pinned-gap tests plus the 1 new measurement test passed.

## Production code confirmation

No `*/src/main/*` file was touched anywhere in this plan: `git diff --stat 1ebb3ec0..HEAD -- '*/src/main/*'` is empty. The full diff across both commits touches exactly the 5 files declared in this plan's `files_modified` frontmatter (4 modified + 1 created), confirmed via `git diff --stat 1ebb3ec0..HEAD`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The RED proof (Fixture A) and the GREEN measurement (Open Question 1) are both committed, giving 98-02 a concrete bug reproduction and a confirmed premise to fix the whole-jar guard against.
- No blockers. 98-02 can proceed directly to fixing `DerivedJarAssembler`'s whole-jar guard logic so it treats "zero sidecars because every unit is genuinely plain" as success rather than aborting.

## Self-Check: PASSED

- FOUND: `kettle-testkit/src/plainOnlyFixture/kotlin/kettle/plainonly/Thing.kt`
- FOUND: `kettle-testkit/build.gradle.kts` (modified, contains `plainOnlyFixtureElements`)
- FOUND: `kettle-consumer/build.gradle.kts` (modified, contains `plainOnlyFixture` x7)
- FOUND: `kettle-consumer/src/test/kotlin/dev/kettle/consumer/DerivedJarAssemblerTest.kt` (modified, 9 tests, 2 RED)
- FOUND: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt` (modified, 5 tests, all green)
- FOUND commit `768c5334` in `git log`
- FOUND commit `b973bbd2` in `git log`

---
*Phase: 98-moshi-kotlin-whole-jar-derivation-robustness*
*Completed: 2026-10-22*
