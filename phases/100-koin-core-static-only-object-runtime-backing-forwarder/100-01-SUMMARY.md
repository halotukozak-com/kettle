---
phase: 100-koin-core-static-only-object-runtime-backing-forwarder
plan: 01
subsystem: testing
tags: [kotlin-metadata, jvm-static, extraction, regression-fixture, junit5, gradle]

# Dependency graph
requires: []
provides:
  - "a new, locally-compiled plain-kotlinc staticOnlyObjectFixture source set/jar/system-property in kettle-metadata-frontend, mirroring collectionSupertypeFixture/overrideFixture verbatim"
  - "a 3-type regression fixture (kettle.staticonly.StaticOnlyObject/MixedStaticAndInstanceObject/CompanionJvmStaticHost) generalizing koin-core's KoinJavaComponent static-only-object bug beyond that one library"
  - "StaticOnlyObjectExtractionTest.kt with 2 measured RED assertions (hasDispatchableTwin wrongly true for static-only members) and 1 measured-passing companion stability control"
affects: [100-02, 100-03]

# Tech tracking
tech-stack:
  added: []
  patterns: ["Gradle source-set-per-fixture pattern (sourceSets.create + dedicated Jar task + jvmArgumentProviders system property) reused unchanged for a 4th local fixture"]

key-files:
  created:
    - kettle-metadata-frontend/src/staticOnlyObjectFixture/kotlin/kettle/staticonly/StaticOnlyObjects.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/StaticOnlyObjectExtractionTest.kt
  modified:
    - kettle-metadata-frontend/build.gradle.kts

key-decisions:
  - "Mirrored the collectionSupertypeFixture Gradle block verbatim (names only changed) rather than parameterizing a shared helper, matching this module's own established per-fixture-block convention"
  - "Resolved CompanionJvmStaticHost's companion directly by its own compiled internal name (kettle/staticonly/CompanionJvmStaticHost$Companion) rather than via decl.nested traversal, following JvmAbiFactThreadingTest's precedent"

patterns-established: []

requirements-completed: []

# Metrics
duration: ~10min
completed: 2026-10-23
---

# Phase 100 Plan 01: Static-Only-Object Regression Fixture + RED-First Measurement Summary

**New `staticOnlyObjectFixture` Gradle source set and 3-type kotlinc-compiled fixture (`StaticOnlyObject`, `MixedStaticAndInstanceObject`, `CompanionJvmStaticHost`) proving, with measured JUnit output, that `MetadataClassExtractor`'s `hasDispatchableTwin` gate (`kmClass.isValue` only) is still wrong for plain static-only objects, while the companion shape already passes.**

## Performance

- **Duration:** ~10 min
- **Started:** 2026-10-23T04:36:55Z (approx, following `docs(100): create phase plan` commit)
- **Completed:** 2026-10-23T04:45:04Z
- **Tasks:** 2
- **Files modified:** 3 (1 modified, 2 created)

## Accomplishments

- Appended a new `staticOnlyObjectFixture` Gradle source set, `Jar` task, and `-Dkettle.staticOnlyObjectFixture.jar` system property to `kettle-metadata-frontend/build.gradle.kts`, verbatim-mirroring the existing `collectionSupertypeFixture`/`overrideFixture` blocks.
- Wrote the 3-type `kettle.staticonly.*` fixture and confirmed its real compiled shape with `javap -p` against the actually-built jar (not assumed).
- Wrote `StaticOnlyObjectExtractionTest.kt` using the real `MetadataClassExtractor`/`ClasspathIndex` extraction path (never a hand-built `KmClass`) and measured the exact pre-fix RED/GREEN state: 2 FAILED, 1 PASSED, matching the plan's prediction exactly.

## Task Commits

Each task was committed atomically:

1. **Task 1: Wire the new staticOnlyObjectFixture source set/jar/system-property and write the fixture** - `64bdc78a` (chore)
2. **Task 2: Write the RED-first + stability-control test, measure and record the exact pre-fix state** - `6c727d4b` (test)

**Plan metadata:** (this commit, created after this SUMMARY)

## Files Created/Modified

- `kettle-metadata-frontend/build.gradle.kts` - appended the `staticOnlyObjectFixture` source set/`Jar` task/system-property block (see exact diff region below)
- `kettle-metadata-frontend/src/staticOnlyObjectFixture/kotlin/kettle/staticonly/StaticOnlyObjects.kt` - the new 3-type fixture (full source below)
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/StaticOnlyObjectExtractionTest.kt` - 3 tests (2 RED, 1 stability control), full source below

## Exact Gradle diff region appended (end of `kettle-metadata-frontend/build.gradle.kts`)

```kotlin
// A plain-kotlinc fixture compiled by this module itself (kettle.staticonly.*): objects/companions whose
// own members compile @JvmStatic-static-only, with zero instance-dispatchable twin at any arity -- a
// regression fixture generalizing the static-only-object runtime-backing fix beyond koin-core's own
// exercised KoinJavaComponent shape. Its classpaths are not among the four checkFrontendPurity scans, and
// the jar is read as a FILE in tests.
val staticOnlyObjectFixture: SourceSet = sourceSets.create("staticOnlyObjectFixture")

dependencies {
    "staticOnlyObjectFixtureImplementation"(kotlin("stdlib"))
}

val staticOnlyObjectFixtureJar =
    tasks.register<Jar>("staticOnlyObjectFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc static-only-object fixture (kettle.staticonly.*)."
        archiveClassifier.set("static-only-object-fixture")
        from(staticOnlyObjectFixture.output)
    }

tasks.test {
    inputs.files(staticOnlyObjectFixtureJar).withPropertyName("staticOnlyObjectFixtureJar")
    val staticOnlyObjectFixtureJarFile = staticOnlyObjectFixtureJar.flatMap { it.archiveFile }
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.staticOnlyObjectFixture.jar=" +
                    "${staticOnlyObjectFixtureJarFile.get().asFile.absolutePath}",
            )
        },
    )
}
```

## Fixture source in full (`StaticOnlyObjects.kt`)

```kotlin
package kettle.staticonly

/**
 * Every member is `@JvmStatic` -- confirmed by `javap -p` (this phase's own research session) to compile
 * with ZERO instance-dispatchable twin for either member; only the private no-arg constructor stays
 * non-static. Generalizes koin-core's `KoinJavaComponent` shape beyond that one real library.
 */
object StaticOnlyObject {
    @JvmStatic
    fun greet(name: String): String = "hello, $name"

    @JvmStatic
    fun answer(): Int = 42
}

/**
 * Per-member-granularity control: ONE `@JvmStatic` member (static-only) and one ordinary member (a real
 * instance method) on the SAME object -- proves the fix is member-level, not object-level.
 */
object MixedStaticAndInstanceObject {
    @JvmStatic
    fun staticOnly(): Int = 1

    fun ordinary(): Int = 2
}

/**
 * Companion stability control: a companion's own `@JvmStatic` member always keeps a real, non-static
 * instance method on the companion's own class file (`@JvmStatic override fun` is rejected by kotlinc
 * entirely, so no override can ever be static-only, confirmed this session) -- proves the widened
 * extractor condition does not regress the companion shape.
 */
class CompanionJvmStaticHost {
    companion object {
        @JvmStatic
        fun create(): CompanionJvmStaticHost = CompanionJvmStaticHost()
    }
}
```

## Exact `javap -p` output confirming each fixture type's real compiled shape

Extracted from the actually-built
`kettle-metadata-frontend/build/libs/kettle-metadata-frontend-0.1.0-SNAPSHOT-static-only-object-fixture.jar`
(`:kettle-metadata-frontend:staticOnlyObjectFixtureJar` → `BUILD SUCCESSFUL`):

```
=== StaticOnlyObject ===
Compiled from "StaticOnlyObjects.kt"
public final class kettle.staticonly.StaticOnlyObject {
  public static final kettle.staticonly.StaticOnlyObject INSTANCE;
  private kettle.staticonly.StaticOnlyObject();
  public static final java.lang.String greet(java.lang.String);
  public static final int answer();
  static {};
}

=== MixedStaticAndInstanceObject ===
Compiled from "StaticOnlyObjects.kt"
public final class kettle.staticonly.MixedStaticAndInstanceObject {
  public static final kettle.staticonly.MixedStaticAndInstanceObject INSTANCE;
  private kettle.staticonly.MixedStaticAndInstanceObject();
  public static final int staticOnly();
  public final int ordinary();
  static {};
}

=== CompanionJvmStaticHost ===
Compiled from "StaticOnlyObjects.kt"
public final class kettle.staticonly.CompanionJvmStaticHost {
  public static final kettle.staticonly.CompanionJvmStaticHost$Companion Companion;
  public kettle.staticonly.CompanionJvmStaticHost();
  public static final kettle.staticonly.CompanionJvmStaticHost create();
  static {};
}

=== CompanionJvmStaticHost$Companion ===
Compiled from "StaticOnlyObjects.kt"
public final class kettle.staticonly.CompanionJvmStaticHost$Companion {
  private kettle.staticonly.CompanionJvmStaticHost$Companion();
  public final kettle.staticonly.CompanionJvmStaticHost create();
  public kettle.staticonly.CompanionJvmStaticHost$Companion(kotlin.jvm.internal.DefaultConstructorMarker);
}
```

This confirms, by real bytecode, exactly what the plan predicted:
- `StaticOnlyObject`: `greet`/`answer` are BOTH `public static final` with ZERO instance-dispatchable twin on the outer class -- genuinely static-only.
- `MixedStaticAndInstanceObject`: `staticOnly` is `public static final` with zero instance twin, while `ordinary` is `public final int ordinary()` -- a real instance method, proving the two members diverge on the same object.
- `CompanionJvmStaticHost`/`CompanionJvmStaticHost$Companion`: the outer class carries only the usual `@JvmStatic` forwarding facade (`public static final ... create()`), but the companion's OWN class file (`$Companion`) keeps `create` as `public final ... create()` -- a real, non-static instance method. The companion shape never produces a static-only member.

`unzip -l` on the built jar confirmed all 4 expected class files present: `StaticOnlyObject.class`, `MixedStaticAndInstanceObject.class`, `CompanionJvmStaticHost.class`, `CompanionJvmStaticHost$Companion.class`.

## Exact measured RED failure text (both generalization tests)

`./gradlew :kettle-metadata-frontend:test --tests "*StaticOnlyObjectExtractionTest*" --rerun` →
`StaticOnlyObjectExtractionTest`: **3 tests completed, 2 failed.** JUnit XML
(`kettle-metadata-frontend/build/test-results/test/TEST-dev.kettle.metadata.StaticOnlyObjectExtractionTest.xml`),
quoted verbatim:

**Test 1 -- `StaticOnlyObject's greet and answer both extract with hasDispatchableTwin false -- generality()` -- FAILED:**

```
org.opentest4j.AssertionFailedError: expected greet to extract with hasDispatchableTwin == false (static-only); decl.functions=[KFunctionDecl(name=greet, returnType=kotlin.String, typeParameters=[], valueParameters=[KValueParam(name=name, type=kotlin.String, hasDefault=false, varargElementType=null)], extensionReceiver=null, contextParameters=[], hasParameterClause=true, isAbstract=false, visibility=PUBLIC, skippedParameterKinds=[], location=StaticOnlyObjects.kt, jvmOwnerInternalName=kettle/staticonly/StaticOnlyObject, isOperator=false, isSuspend=false, jvmMethodName=null, hasDispatchableTwin=true), KFunctionDecl(name=answer, returnType=kotlin.Int, typeParameters=[], valueParameters=[], extensionReceiver=null, contextParameters=[], hasParameterClause=true, isAbstract=false, visibility=PUBLIC, skippedParameterKinds=[], location=StaticOnlyObjects.kt, jvmOwnerInternalName=kettle/staticonly/StaticOnlyObject, isOperator=false, isSuspend=false, jvmMethodName=null, hasDispatchableTwin=true)] ==> expected: <false> but was: <true>
	at org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:151)
	at org.junit.jupiter.api.AssertionFailureBuilder.buildAndThrow(AssertionFailureBuilder.java:132)
	at org.junit.jupiter.api.AssertFalse.failNotFalse(AssertFalse.java:63)
	at org.junit.jupiter.api.AssertFalse.assertFalse(AssertFalse.java:36)
	at org.junit.jupiter.api.Assertions.assertFalse(Assertions.java:239)
	at dev.kettle.metadata.StaticOnlyObjectExtractionTest.StaticOnlyObject's greet and answer both extract with hasDispatchableTwin false -- generality(StaticOnlyObjectExtractionTest.kt:39)
```

Both `greet.hasDispatchableTwin` and `answer.hasDispatchableTwin` measured `true` against the asserted `false` -- the extractor's `kmClass.isValue`-only gate never fired for this plain object, confirming the bug is live exactly as predicted.

**Test 2 -- `MixedStaticAndInstanceObject's staticOnly is false while ordinary stays true on the SAME object -- per-member granularity()` -- FAILED:**

```
org.opentest4j.AssertionFailedError: expected staticOnly to extract with hasDispatchableTwin == false; decl.functions=[KFunctionDecl(name=staticOnly, returnType=kotlin.Int, typeParameters=[], valueParameters=[], extensionReceiver=null, contextParameters=[], hasParameterClause=true, isAbstract=false, visibility=PUBLIC, skippedParameterKinds=[], location=StaticOnlyObjects.kt, jvmOwnerInternalName=kettle/staticonly/MixedStaticAndInstanceObject, isOperator=false, isSuspend=false, jvmMethodName=null, hasDispatchableTwin=true), KFunctionDecl(name=ordinary, returnType=kotlin.Int, typeParameters=[], valueParameters=[], extensionReceiver=null, contextParameters=[], hasParameterClause=true, isAbstract=false, visibility=PUBLIC, skippedParameterKinds=[], location=StaticOnlyObjects.kt, jvmOwnerInternalName=kettle/staticonly/MixedStaticAndInstanceObject, isOperator=false, isSuspend=false, jvmMethodName=null, hasDispatchableTwin=true)] ==> expected: <false> but was: <true>
	at org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:151)
	at org.junit.jupiter.api.AssertionFailureBuilder.buildAndThrow(AssertionFailureBuilder.java:132)
	at org.junit.jupiter.api.AssertFalse.failNotFalse(AssertFalse.java:63)
	at org.junit.jupiter.api.AssertFalse.assertFalse(AssertFalse.java:36)
	at org.junit.jupiter.api.Assertions.assertFalse(Assertions.java:239)
	at dev.kettle.metadata.StaticOnlyObjectExtractionTest.MixedStaticAndInstanceObject's staticOnly is false while ordinary stays true on the SAME object -- per-member granularity(StaticOnlyObjectExtractionTest.kt:55)
```

`staticOnly.hasDispatchableTwin` measured `true` against the asserted `false` -- same bug, confirmed on the per-member-mixed fixture. `ordinary.hasDispatchableTwin` measured `true` as expected (the `assertTrue` on `ordinary` did NOT fail), recorded here so 100-02's eventual fix is provably measured per-member, not object-level: `.staticOnly` must flip to `false` while `.ordinary` must stay `true`.

**Test 3 -- `a companion's own JvmStatic fun member stays hasDispatchableTwin true -- stability control()` -- PASSED (no `<failure>` element in the JUnit XML):**

`CompanionJvmStaticHost`'s companion `create.hasDispatchableTwin` measured `true` on current HEAD, matching the `assertTrue` -- this is a stability control, already passing pre-fix (not a RED/GREEN pair), confirming 100-02's widened condition must not regress this companion shape.

**Summary of the measured JUnit run:** `<testsuite name="dev.kettle.metadata.StaticOnlyObjectExtractionTest" tests="3" skipped="0" failures="2" errors="0" ...>` -- exactly 2 of 3 tests fail on current HEAD, exactly as the plan's `must_haves.truths` predicted.

## Decisions Made

- Mirrored the `collectionSupertypeFixture` Gradle block verbatim (only renaming identifiers) rather than introducing any shared helper function, matching this module's own established one-block-per-fixture convention (`overrideFixture`, `collectionSupertypeFixture`).
- Resolved `CompanionJvmStaticHost$Companion` directly by its own compiled internal name (`"kettle/staticonly/CompanionJvmStaticHost\$Companion"`), following `JvmAbiFactThreadingTest`'s already-working direct-companion-resolution precedent, rather than traversing `decl.nested`.

## Deviations from Plan

None - plan executed exactly as written. Both Gradle wiring and fixture source were applied verbatim per the plan's own `<interfaces>` section; the test file was created exactly as specified, and the measured RED/stability-control outcome matched the plan's `must_haves.truths` exactly (no surprises, no auto-fixes needed).

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The fixture (`kettle.staticonly.*`) and its RED-measured test class are ready for 100-02 to flip: widening `MetadataClassExtractor`'s `hasDispatchableTwin` gate beyond `kmClass.isValue` must make `StaticOnlyObjectExtractionTest`'s first two tests pass while the third (companion stability control) keeps passing unchanged.
- No production code (`*/src/main/*`) was touched by this plan, confirmed by `git diff --stat 9ad1685d..HEAD -- '*/src/main/*'` returning zero files -- 100-02 starts from a clean, fix-only slate.
- `kettle-testkit`'s `KoinCoreRealLibraryConsumerProofTest.kt` flip remains explicitly 100-03's job, untouched here.

---
*Phase: 100-koin-core-static-only-object-runtime-backing-forwarder*
*Completed: 2026-10-23*

## Self-Check: PASSED

- FOUND: `kettle-metadata-frontend/src/staticOnlyObjectFixture/kotlin/kettle/staticonly/StaticOnlyObjects.kt`
- FOUND: `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/StaticOnlyObjectExtractionTest.kt`
- FOUND: `.planning/phases/100-koin-core-static-only-object-runtime-backing-forwarder/100-01-SUMMARY.md`
- FOUND commit: `64bdc78a`
- FOUND commit: `6c727d4b`
