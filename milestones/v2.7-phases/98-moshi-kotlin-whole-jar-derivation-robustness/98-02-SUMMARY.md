---
phase: 98-moshi-kotlin-whole-jar-derivation-robustness
plan: 02
subsystem: consumer
tags: [kotlin, runtime-backing, derived-jar-assembler, whole-jar-guard, moshi-kotlin]

# Dependency graph
requires:
  - phase: 98-moshi-kotlin-whole-jar-derivation-robustness
    provides: "plainOnlyFixture jar wired end-to-end, 98-01's two RED Fixture-A DerivedJarAssemblerTest cases, and the committed measurement that RuntimeBackingSpec.allFor summed over moshi-kotlin's real units is exactly 0"
provides:
  - "DerivedJarAssembler's whole-jar runtime-backing guard gated on a positive signal (RuntimeBackingSpec.allFor summed over mapped.units), extracted into internal fun checkRuntimeBackingSidecarExpectation(work, expectedSidecarCount)"
  - "98-01's two Fixture-A RED tests now GREEN -- a genuinely all-plain jar derives successfully instead of aborting"
  - "WholeJarSidecarGuardTest.kt -- two direct unit tests (Fixture B) proving the guard's original protection is unweakened"
  - "the expected, measured MoshiKotlinRealLibraryConsumerProofTest regression (4 pinned-gap tests now fail) handed off to 98-03"
affects: [98-03-pinned-gap-test-flip]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Extract an inline check() guard into a small internal fun taking the positive-signal count as a parameter, so the decision boundary is directly unit-testable with @TempDir alone, without a full real-jar derivation"

key-files:
  created:
    - kettle-consumer/src/test/kotlin/dev/kettle/consumer/WholeJarSidecarGuardTest.kt
  modified:
    - kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt

key-decisions:
  - "Placed checkRuntimeBackingSidecarExpectation as a new top-level internal fun after DerivedJarAssembler object's closing brace, exactly as specified in the plan's own <interfaces> block -- internal (not private) visibility so WholeJarSidecarGuardTest can call it directly from the same module's test sourceSet."

patterns-established:
  - "Pattern: gate a whole-jar structural guard on a positive, mapper-computed expectation count rather than mere presence-on-disk, reusing the same classification function the emitter itself already calls (RuntimeBackingSpec.allFor) rather than inventing new logic."

requirements-completed: []

# Metrics
duration: 3min
completed: 2026-10-22
---

# Phase 98 Plan 02: Gate the whole-jar runtime-backing guard on a positive sidecar expectation Summary

**`DerivedJarAssembler`'s whole-jar guard now gates on `RuntimeBackingSpec.allFor` summed over `mapped.units` instead of mere presence-on-disk, extracted into `internal fun checkRuntimeBackingSidecarExpectation`; 98-01's two RED Fixture-A tests are GREEN, two new Fixture-B unit tests confirm the original protection is unweakened, and the expected `MoshiKotlinRealLibraryConsumerProofTest` regression (4 pinned-gap tests now fail) is measured and handed off to 98-03.**

## Performance

- **Duration:** ~3 min (wall-clock across the Gradle verification runs; investigation/reading time not counted)
- **Started:** 2026-10-22T23:15:52Z
- **Completed:** 2026-10-22T23:17:55Z
- **Tasks:** 2 completed
- **Files modified:** 1 modified, 1 created

## Accomplishments

- `DerivedJarAssembler.kt`'s whole-jar guard now computes `expectedSidecarCount = mapped.units.sumOf { RuntimeBackingSpec.allFor(it.unit).size }` immediately after the emission loop and delegates the actual check to a new `internal fun checkRuntimeBackingSidecarExpectation(work: Path, expectedSidecarCount: Int)`, which short-circuits (returns without scanning disk) when `expectedSidecarCount <= 0`.
- 98-01's two Fixture-A RED tests (`a genuinely all-plain jar derives with zero exception and zero runtime-backing skips` and `the derived jar for a genuinely all-plain jar still carries at least one tasty entry`) are now GREEN -- confirmed via JUnit XML: `tests="9" skipped="0" failures="0" errors="0"`.
- Every pre-existing `DerivedJarAssemblerTest` assertion (the `dataEnumSealedFixture`-driven tests, whose `expectedSidecarCount` is unconditionally `> 0`) stayed green and unregressed -- the gated guard behaves identically to the pre-fix guard for them.
- A new `WholeJarSidecarGuardTest.kt` with two direct unit tests (Fixture B) proves the guard's decision boundary is unweakened: a negative control (`expectedSidecarCount = 1` against an empty synthetic work directory) still throws `IllegalStateException` with the original message; a positive control (`expectedSidecarCount = 0` against the same kind of empty directory) does not throw. Confirmed via JUnit XML: `tests="2" skipped="0" failures="0" errors="0"`.
- The full `:kettle-consumer:test` module builds `BUILD SUCCESSFUL` with both this new file and `DerivedJarAssemblerTest` green together.
- The expected, intentional cross-module regression is measured and confirmed: `:kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*"` now shows the 4 pre-existing pinned-gap tests FAILING (the `IllegalStateException` they pin no longer occurs) and the 1 new measurement test from 98-01 still PASSING. `MoshiKotlinRealLibraryConsumerProofTest.kt` itself was left untouched, per this plan's scope guard.

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement the gated guard, extracted as a directly unit-testable internal function** - `d975de99` (fix)
2. **Task 2: Fixture B -- direct unit tests proving the guard's original protection is unweakened** - `963a7872` (test)

**Plan metadata:** (this commit, docs: complete plan)

## Files Created/Modified

- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` - one new import (`RuntimeBackingSpec`), the guard call site replaced with the `expectedSidecarCount` computation + delegated call, and the new `internal fun checkRuntimeBackingSidecarExpectation`
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/WholeJarSidecarGuardTest.kt` - new file, two direct unit tests (Fixture B) against the extracted guard function

## Exact diff region touched in DerivedJarAssembler.kt

```diff
diff --git a/kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt b/kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt
index 733cdd29..0866cffc 100644
--- a/kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt
+++ b/kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt
@@ -1,6 +1,7 @@
 package dev.kettle.consumer
 
 import dev.kettle.emitter.Scala3TastyEmitter
+import dev.kettle.emitter.classfile.RuntimeBackingSpec
 import dev.kettle.emitter.classfile.TastyAttributionPass
 import dev.kettle.mapper.KotlinToScala3Mapper
 import dev.kettle.mapper.map
@@ -138,11 +139,12 @@ object DerivedJarAssembler {
             }
         }
 
-        // Guard: the emitter must have written at least one runtime-backing sidecar, or
-        // RuntimeBackingPass would silently no-op.
-        check(
-            Files.walk(work).use { s -> s.anyMatch { it.toString().endsWith(".kettle-backing") } },
-        ) { "emitter wrote no runtime-backing sidecar into $work -- RuntimeBackingPass would silently no-op" }
+        // Positive signal: how many RuntimeBackingSpec sidecars the mapper's own output says this module NEEDS --
+        // the same function Scala3TastyEmitter.writeTo itself calls to decide what to write
+        // (Scala3TastyEmitter.kt:111). Zero is a legitimate outcome for a jar whose every class is plain (no
+        // constructor property, companion, enum, or default/operator member).
+        val expectedSidecarCount = mapped.units.sumOf { RuntimeBackingSpec.allFor(it.unit).size }
+        checkRuntimeBackingSidecarExpectation(work, expectedSidecarCount)
 
         // Runs RuntimeBackingPass.run(work) first, then attributes every .tasty's sibling .class with the
         // TASTY/Scala attributes.
@@ -186,3 +188,19 @@ object DerivedJarAssembler {
         }
     }
 }
+
+/**
+ * The guard: when at least one [RuntimeBackingSpec] sidecar was expected, the emitter must have actually
+ * written one into [work], or RuntimeBackingPass would silently no-op over a mapper/emission regression
+ * that dropped backing it should have produced. Skipped when [expectedSidecarCount] is zero -- a jar whose
+ * every class is plain legitimately needs no sidecar at all, and that is not a sign anything went wrong.
+ * Extracted as its own function (no behavior change from the pre-existing inline check) so the guard's own
+ * decision boundary -- both the "nothing expected, nothing required" case and the "something expected but
+ * absent" case -- is directly unit-testable without a full real-jar derivation.
+ */
+internal fun checkRuntimeBackingSidecarExpectation(work: Path, expectedSidecarCount: Int) {
+    if (expectedSidecarCount <= 0) return
+    check(
+        Files.walk(work).use { s -> s.anyMatch { it.toString().endsWith(".kettle-backing") } },
+    ) { "emitter wrote no runtime-backing sidecar into $work -- RuntimeBackingPass would silently no-op" }
+}
```

`git diff --stat ce5065ae..HEAD -- '*/src/main/*'` confirms exactly this one file changed under `src/main`: 23 insertions, 5 deletions.

## RED-to-GREEN table (98-01's Fixture-A tests)

| Test | 98-01 state (pre-fix) | 98-02 state (post-fix) |
| --- | --- | --- |
| `a genuinely all-plain jar derives with zero exception and zero runtime-backing skips` | RED -- `IllegalStateException: emitter wrote no runtime-backing sidecar into <tmpdir>/derived-work -- RuntimeBackingPass would silently no-op` | GREEN |
| `the derived jar for a genuinely all-plain jar still carries at least one tasty entry` | RED -- same exception, thrown before the assertion could even run | GREEN |

Confirmed from `kettle-consumer/build/test-results/test/TEST-dev.kettle.consumer.DerivedJarAssemblerTest.xml`: `tests="9" skipped="0" failures="0" errors="0"` -- all 7 pre-existing tests plus both Fixture-A tests green.

## New Fixture-B tests (WholeJarSidecarGuardTest.kt)

| Test | Scenario | Result |
| --- | --- | --- |
| `throws when a sidecar was expected but none exists on disk` | `expectedSidecarCount = 1` against an empty `@TempDir` (no `.kettle-backing` anywhere) | PASS -- throws `IllegalStateException` containing `"RuntimeBackingPass would silently no-op"`, proving the guard's original protection (the failure class it exists to catch) still holds |
| `does not throw when zero sidecars were expected, even with none on disk` | `expectedSidecarCount = 0` against the same kind of empty `@TempDir` | PASS -- does not throw, mirroring Fixture A at the unit level |

Confirmed from `kettle-consumer/build/test-results/test/TEST-dev.kettle.consumer.WholeJarSidecarGuardTest.xml`: `tests="2" skipped="0" failures="0" errors="0"`.

Full module confirmation: `./gradlew :kettle-consumer:test --rerun` reports `BUILD SUCCESSFUL` with both `DerivedJarAssemblerTest` (9/9) and `WholeJarSidecarGuardTest` (2/2) green together.

## Exact measured MoshiKotlinRealLibraryConsumerProofTest failure output (expected handoff to 98-03)

Command: `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun`

Console:
```
MoshiKotlinRealLibraryConsumerProofTest > moshi-kotlin's own two real units need zero RuntimeBackingSpec sidecars -- the guard's positive signal, measured directly() PASSED
MoshiKotlinRealLibraryConsumerProofTest > the real jar's derivation is pinned to the exact measured whole-jar abort(Path) FAILED
MoshiKotlinRealLibraryConsumerProofTest > MissingProbe -- a missing required property would be reported by the reflective adapter(Path) FAILED
MoshiKotlinRealLibraryConsumerProofTest > AdapterProbe -- the reflective Kotlin adapter would construct a data class applying its constructor default(Path) FAILED
MoshiKotlinRealLibraryConsumerProofTest > FactoryProbe -- the factory itself would produce an adapter only for Kotlin classes(Path) FAILED
> Task :kettle-testkit:test FAILED
BUILD FAILED in 15s
```

JUnit XML (`kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.MoshiKotlinRealLibraryConsumerProofTest.xml`): `tests="5" skipped="0" failures="4" errors="0"`.

Every one of the 4 failures carries the identical shape (exact text for one, the others identical except the `at ...(MoshiKotlinRealLibraryConsumerProofTest.kt:<line>)` line and test name):

```
org.opentest4j.AssertionFailedError: Expected java.lang.IllegalStateException to be thrown, but nothing was thrown.
	at org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:152)
	at org.junit.jupiter.api.AssertThrows.assertThrows(AssertThrows.java:73)
	at org.junit.jupiter.api.AssertThrows.assertThrows(AssertThrows.java:35)
	at org.junit.jupiter.api.Assertions.assertThrows(Assertions.java:3128)
	at dev.kettle.testkit.consumer.MoshiKotlinRealLibraryConsumerProofTest.the real jar's derivation is pinned to the exact measured whole-jar abort(MoshiKotlinRealLibraryConsumerProofTest.kt:108)
	at java.base/java.lang.reflect.Method.invoke(Method.java:580)
	at java.base/java.util.ArrayList.forEach(ArrayList.java:1596)
	at java.base/java.util.ArrayList.forEach(ArrayList.java:1596)
```

The other 3 failures are identical in message and stack shape, differing only in the test method name and its own line number:
- `MissingProbe -- a missing required property would be reported by the reflective adapter` at line 204
- `AdapterProbe -- the reflective Kotlin adapter would construct a data class applying its constructor default` at line 138
- `FactoryProbe -- the factory itself would produce an adapter only for Kotlin classes` at line 173

The 1 passing test's system-out still prints `MOSHI-KOTLIN-EXPECTED-SIDECAR-COUNT: 0` (unchanged from 98-01), confirming the premise this fix was built against is still exactly 0 for the real moshi-kotlin jar.

`MoshiKotlinRealLibraryConsumerProofTest.kt` itself was NOT edited in this plan, per the scope guard -- this measured, intentional regression is the exact handoff artifact 98-03 needs to flip those 4 `assertThrows` pinned-gap tests to real value assertions.

## Decisions Made

None beyond the interface-mirroring choice already called out in `key-decisions` above -- the plan's own `<interfaces>` block specified the exact function signature, call site, and placement to implement, and no judgment calls were needed.

## Deviations from Plan

None - plan executed exactly as written. Both tasks matched their `<action>` and `<verify>` sections verbatim; no auto-fixes, no blocking issues, no architectural questions. The `MoshiKotlinRealLibraryConsumerProofTest` regression is the plan's own documented, expected, intentional consequence -- not a deviation.

## Issues Encountered

None.

## Production code confirmation

Exactly one `*/src/main/*` file was touched: `git diff --stat ce5065ae..HEAD -- '*/src/main/*'` lists only `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (23 insertions, 5 deletions). The full diff across both commits (`git diff --stat ce5065ae..HEAD`) touches exactly the 2 files declared in this plan's `files_modified` frontmatter.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The fix is landed, committed, and verified: 98-01's RED Fixture-A tests are GREEN, the new Fixture-B regression-control tests pass, and the whole `kettle-consumer` module builds green.
- The expected `MoshiKotlinRealLibraryConsumerProofTest` regression is measured and documented above with the exact failure text and line numbers -- 98-03 has everything needed to flip those 4 `assertThrows(IllegalStateException::class.java) { ... }` pinned-gap tests to real value assertions (the derived jar now actually gets produced instead of aborting).
- No blockers.

## Self-Check: PASSED

- FOUND: `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (modified, contains `checkRuntimeBackingSidecarExpectation` and `RuntimeBackingSpec.allFor(it.unit).size`)
- FOUND: `kettle-consumer/src/test/kotlin/dev/kettle/consumer/WholeJarSidecarGuardTest.kt` (created, 2 tests, both green, contains `checkRuntimeBackingSidecarExpectation(` x2)
- FOUND commit `d975de99` in `git log`
- FOUND commit `963a7872` in `git log`

---
*Phase: 98-moshi-kotlin-whole-jar-derivation-robustness*
*Completed: 2026-10-22*
