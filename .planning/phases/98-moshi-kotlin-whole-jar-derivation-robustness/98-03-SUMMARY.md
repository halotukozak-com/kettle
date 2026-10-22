---
phase: 98-moshi-kotlin-whole-jar-derivation-robustness
plan: 03
subsystem: testkit
tags: [kotlin, scala3, real-library-proof, moshi-kotlin, reflective-adapter]

# Dependency graph
requires:
  - phase: 98-moshi-kotlin-whole-jar-derivation-robustness
    provides: "DerivedJarAssembler's whole-jar runtime-backing guard gated on a positive sidecar expectation (98-02) -- the real moshi-kotlin jar now derives cleanly instead of aborting"
provides:
  - "MoshiKotlinRealLibraryConsumerProofTest's 4 pinned-gap tests flipped from assertThrows tripwires to real value assertions against a fresh real-jar derivation, wired through ConsumerJarOracle/ScalaOracle"
  - "SC1 (clean derivation, zero exception, zero skips) and SC3 (both of moshi-kotlin's real classes reachable and usable from a real Scala 3 consumer, compiling under -Werror, executing on a real JVM) both closed with passing value assertions"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "When embedding an already-trimIndent()-ed multi-line Scala source fragment (moshiSetupSrc) into another raw string via $-interpolation, build the combined source as `fragment + \"\\n\" + \"\"\"...\"\"\".trimIndent()` (two independently dedented strings concatenated with a literal newline) rather than interpolating the fragment inside a second indented raw string -- the latter leaves the fragment's own already-zero-indented continuation lines mixed with the outer raw string's indentation, so trimIndent()'s computed common margin collapses to 0 and subsequent top-level Scala objects end up MORE indented than the fragment's own object body, which Scala 3's significant-whitespace parser then treats as nested rather than a new top-level definition (silently compiles to e.g. `MoshiSetup$AdapterProbe$` instead of top-level `AdapterProbe$`, producing a runtime ClassNotFoundException with no compile error). ExposedCoreRealLibraryConsumerProofTest's usersTableScala already used the correct concatenation shape; AdapterProbe/FactoryProbe/MissingProbe now match it."

key-files:
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt

key-decisions:
  - "Rule 1 (auto-fix bug): fixed a latent nested-object indentation bug in all 3 probe-source templates (AdapterProbe/FactoryProbe/MissingProbe), discovered only once derivation stopped aborting and the probes actually got compiled for the first time -- the plan's own illustrative `\"\"\"$moshiSetupSrc\\n object X: ...\"\"\".trimIndent()` shape silently produced a nested `MoshiSetup$X$` class instead of a top-level `X$` class, causing a runtime ClassNotFoundException with no compile error. Switched to `moshiSetupSrc + \"\\n\" + \"\"\"...\"\"\".trimIndent()`, the same concatenation shape ExposedCoreRealLibraryConsumerProofTest's usersTableScala already uses."

patterns-established: []

requirements-completed: []

# Metrics
duration: 6min
completed: 2026-10-22
---

# Phase 98 Plan 03: Flip moshi-kotlin's 4 pinned-gap tests to real value assertions Summary

**All 4 of `MoshiKotlinRealLibraryConsumerProofTest`'s pinned-gap tests are flipped from `assertThrows` tripwires to real value assertions wired through `ConsumerJarOracle`/`ScalaOracle`, closing SC1 (clean derivation) and SC3 (both real classes reachable/usable from a real Scala 3 consumer) -- along the way, fixing a latent nested-object indentation bug in all 3 probe-source templates that the plan's own illustrative code carried.**

## Performance

- **Duration:** ~6 min (wall-clock across the Gradle verification runs; investigation/reading time not counted)
- **Started:** 2026-10-22T23:20:36Z
- **Completed:** 2026-10-22T23:26:09Z
- **Tasks:** 2 completed
- **Files modified:** 1

## Accomplishments

- The main derivation test (renamed `the real jar derives cleanly with zero exception, zero skips, and both units carry a tasty entry`) now derives the real jar with zero exception, asserts `d.skipped.isEmpty()`, and asserts a `KotlinJsonAdapterFactory` `.tasty` entry exists in the derived jar -- closing SC1.
- `AdapterProbe`, `FactoryProbe`, and `MissingProbe` all compile their Scala probe under `-Werror` via `ConsumerJarOracle.compileAgainst` against `listOf(d.jar, fixtureJar) + siblings`, then execute via `ConsumerJarOracle.run` against `DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings + listOf(fixtureJar))`, each asserting its exact measured value -- closing SC3.
- Discovered and fixed (Rule 1) a latent bug in the probe-source template shape every pinned-gap test's `//language=Scala` block used: interpolating the already-dedented, multi-line `moshiSetupSrc` inside a second indented Kotlin raw string, then calling `.trimIndent()` on the combined string, computed a common margin of 0 (because `moshiSetupSrc`'s own continuation lines are already at column 0), leaving the subsequent `object AdapterProbe:` line MORE indented than `MoshiSetup`'s own body. Scala 3's significant-whitespace parser treated it as nested inside `MoshiSetup`, silently compiling to `MoshiSetup$AdapterProbe$` instead of a top-level `AdapterProbe$` -- no compile error, just a runtime `ClassNotFoundException: kettle.consumer.moshi.AdapterProbe$` when `ConsumerJarOracle.run` tried to load it. Confirmed directly by temporarily dumping the combined source and the compiled `outDir` listing (`MoshiSetup$AdapterProbe$.class` was the only probe class present). Fixed by switching all 3 probe templates to `moshiSetupSrc + "\n" + """...""".trimIndent()` -- the same two-independently-dedented-strings-concatenated-with-a-literal-newline shape `ExposedCoreRealLibraryConsumerProofTest`'s `usersTableScala` already uses.
- All 5 tests in the class (4 flipped + 98-01's measurement test) pass together, fresh, confirmed via JUnit XML.
- Zero remaining `assertThrows` call in the file; the now-unused import was removed.

## Task Commits

Each task was committed atomically:

1. **Task 1: Flip the main derivation test (SC1) and AdapterProbe (first half of SC3)** - `fa528998` (test)
2. **Task 2: Flip FactoryProbe and MissingProbe (remainder of SC3); confirm the whole class is green** - `5758b17a` (test)

**Plan metadata:** (this commit, docs: complete plan)

## Files Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt` - all 4 pinned-gap tests flipped to real value assertions; class-level KDoc rewritten to describe the fixed behavior; 2 new imports (`ConsumerJarOracle`, `DerivedJarResult`); `assertThrows` import removed.

## Before/After assertion shape for all 4 flipped tests

### 1. Main derivation test (renamed)

**Before** (`` `the real jar's derivation is pinned to the exact measured whole-jar abort` ``):
```kotlin
val thrown = assertThrows(IllegalStateException::class.java) { derive(tmp) }
println("MOSHI-KOTLIN-DERIVATION-ABORT: ${thrown.message}")
assertTrue(
    thrown.message?.contains("RuntimeBackingPass would silently no-op") == true,
    "expected the exact measured whole-jar guard failure; actual message: ${thrown.message}",
)
```

**After** (`` `the real jar derives cleanly with zero exception, zero skips, and both units carry a tasty entry` ``):
```kotlin
val d = derive(tmp)
assertTrue(d.skipped.isEmpty(), "expected no runtime-backing skips, got: ${d.skipped}")
val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys
assertTrue(
    tastyKeys.any { it.contains("KotlinJsonAdapterFactory") },
    "expected at least one KotlinJsonAdapterFactory .tasty entry, got: $tastyKeys",
)
```

### 2. AdapterProbe

**Before:**
```kotlin
assertTrue(adapterProbeSrc.contains("classOf[Gadget]"), "probe source must reference the real fixture target")
val thrown = assertThrows(IllegalStateException::class.java) { derive(tmp) }
println("MOSHI-KOTLIN-DERIVATION-ABORT (AdapterProbe call site): ${thrown.message}")
assertTrue(
    thrown.message?.contains("RuntimeBackingPass would silently no-op") == true,
    "expected the exact measured whole-jar guard failure; actual message: ${thrown.message}",
)
```

**After:**
```kotlin
val result = ConsumerJarOracle.compileAgainst(
    mapOf("AdapterProbe.scala" to adapterProbeSrc),
    outDir,
    listOf(d.jar, fixtureJar) + siblings,
)
assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
val value = ConsumerJarOracle.run(
    DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings + listOf(fixtureJar)),
    outDir,
    "kettle.consumer.moshi.AdapterProbe",
    "run",
)
assertEquals("7|g|{\"label\":\"g\",\"weight\":3}|true", value, "weight|label|toJson|equals(g, Gadget(g,7))")
```

### 3. FactoryProbe

**Before:**
```kotlin
assertTrue(
    factoryProbeSrc.contains("com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory") ||
        moshiSetupSrc.contains("com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory"),
    "probe source must reference the real, measured factory package",
)
val thrown = assertThrows(IllegalStateException::class.java) { derive(tmp) }
println("MOSHI-KOTLIN-DERIVATION-ABORT (FactoryProbe call site): ${thrown.message}")
assertTrue(
    thrown.message?.contains("RuntimeBackingPass would silently no-op") == true,
    "expected the exact measured whole-jar guard failure; actual message: ${thrown.message}",
)
```

**After:**
```kotlin
val result = ConsumerJarOracle.compileAgainst(
    mapOf("FactoryProbe.scala" to factoryProbeSrc),
    outDir,
    listOf(d.jar, fixtureJar) + siblings,
)
assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
val value = ConsumerJarOracle.run(
    DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings + listOf(fixtureJar)),
    outDir,
    "kettle.consumer.moshi.FactoryProbe",
    "run",
)
assertEquals(
    "KotlinJsonAdapter(kettle.reflectivetarget.Gadget).nullSafe()|null",
    value,
    "factory.create for a Kotlin class vs. a non-Kotlin class",
)
```

### 4. MissingProbe

**Before:**
```kotlin
assertTrue(missingProbeSrc.contains("JsonDataException"), "probe source must reference the real exception type")
val thrown = assertThrows(IllegalStateException::class.java) { derive(tmp) }
println("MOSHI-KOTLIN-DERIVATION-ABORT (MissingProbe call site): ${thrown.message}")
assertTrue(
    thrown.message?.contains("RuntimeBackingPass would silently no-op") == true,
    "expected the exact measured whole-jar guard failure; actual message: ${thrown.message}",
)
```

**After:**
```kotlin
val result = ConsumerJarOracle.compileAgainst(
    mapOf("MissingProbe.scala" to missingProbeSrc),
    outDir,
    listOf(d.jar, fixtureJar) + siblings,
)
assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
val value = ConsumerJarOracle.run(
    DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings + listOf(fixtureJar)),
    outDir,
    "kettle.consumer.moshi.MissingProbe",
    "run",
)
assertEquals("Required value 'label' missing at $", value, "JsonDataException message when 'label' is omitted")
```

## Final JUnit XML count

`./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun` -> `BUILD SUCCESSFUL`.

`kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.MoshiKotlinRealLibraryConsumerProofTest.xml`:
```
tests="5" skipped="0" failures="0" errors="0"
```

All 5: the 4 flipped tests (main derivation test, `AdapterProbe`, `FactoryProbe`, `MissingProbe`) plus 98-01's untouched measurement test (`` `moshi-kotlin's own two real units need zero RuntimeBackingSpec sidecars -- the guard's positive signal, measured directly` ``).

## Decisions Made

- Rule 1 auto-fix: the probe-source template indentation bug described above under Accomplishments. Fixed inline in both Task 1 (AdapterProbe) and Task 2 (FactoryProbe, MissingProbe); verified fix by rerunning each test to green before proceeding.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed a latent nested-object indentation bug in the probe-source templates**
- **Found during:** Task 1 (first compile of `AdapterProbe`'s Scala source, now that derivation no longer aborts before reaching it)
- **Issue:** The plan's own illustrative shape, `""" $moshiSetupSrc \n object AdapterProbe: ... """.trimIndent()`, interpolates the already-trimIndent()-ed, multi-line `moshiSetupSrc` (whose continuation lines sit at column 0) inside a second indented raw string. `.trimIndent()` on the combined string computes the common margin across ALL lines, which collapses to 0 because of `moshiSetupSrc`'s own un-indented continuation lines -- so no dedenting happens, and `object AdapterProbe:` (originally written at ~11-12 spaces of source indentation) ends up MORE indented than `MoshiSetup`'s own body (2 spaces). Scala 3's significant-whitespace parser then parses `AdapterProbe` as nested inside `MoshiSetup`, compiling it to `MoshiSetup$AdapterProbe$` instead of a top-level `AdapterProbe$`. The `-Werror` compile succeeds (this is valid Scala, just nested differently than intended), so the bug only surfaces as a runtime `ClassNotFoundException: kettle.consumer.moshi.AdapterProbe$` when `ConsumerJarOracle.run` tries to load the expected top-level class.
- **Fix:** Rebuilt each of the 3 probe-source templates (`adapterProbeSrc`, `factoryProbeSrc`, `missingProbeSrc`) as `moshiSetupSrc + "\n" + """...""".trimIndent()` -- two independently dedented strings concatenated with a literal newline, the same shape `ExposedCoreRealLibraryConsumerProofTest`'s `usersTableScala` already uses, which does NOT exhibit the bug because neither half's `.trimIndent()` call is contaminated by the other's already-zero-indented lines.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt`
- **Commits:** `fa528998` (AdapterProbe), `5758b17a` (FactoryProbe, MissingProbe)

## Issues Encountered

None beyond the auto-fixed indentation bug documented above.

## Production code confirmation

No `*/src/main/*` file was touched -- this plan's `files_modified` frontmatter names exactly one test file, and `git diff --stat 50cc72b7..HEAD` confirms exactly `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt` changed (71 insertions, 69 deletions) across both task commits.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- SC1 and SC3 are both closed with real, passing value assertions against a fresh real-jar derivation.
- `MoshiKotlinRealLibraryConsumerProofTest` is now fully green (5/5), with zero remaining `assertThrows` tripwires.
- 98-04 (docs/FEATURE_PARITY.md, REQUIREMENTS.md, ROADMAP.md, STATE.md) can proceed with this plan's evidence: the exact before/after assertion text above and the final JUnit XML count.
- No blockers.

## Self-Check: PASSED

- FOUND: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MoshiKotlinRealLibraryConsumerProofTest.kt` (modified, zero `assertThrows` calls, 3 `ConsumerJarOracle.run(` call sites)
- FOUND commit `fa528998` in `git log`
- FOUND commit `5758b17a` in `git log`

---
*Phase: 98-moshi-kotlin-whole-jar-derivation-robustness*
*Completed: 2026-10-22*
