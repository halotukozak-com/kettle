---
phase: 101-kotlin-logging-scalac-compiler-crash-research-fix-disclosure
plan: 01
subsystem: testing
tags: [scala3, tasty, dotc, scalac, kotlin-logging, kettle-tasty-emitter, regression-fixture]

# Dependency graph
requires:
  - phase: 101-kotlin-logging-scalac-compiler-crash-research-fix-disclosure (RESEARCH)
    provides: root-cause attribution (Kettle-side, Scala3TreePickler.moduleClass + RuntimeBackingSpec.facadeForwarders), the exact predicted crash message shape, the exact predicted real-scalac ground-truth member list
provides:
  - a new local mutableObjectFixture Gradle source set/jar/system-property in kettle-tasty-emitter, plus a new testImplementation(project(":kettle-consumer")) test-scope dependency
  - a real, locally-compiled, zero-external-dependency regression fixture (kettle.mutableobj.MutableObjectFixture, kettle.mutableobj.MixedMutableAndImmutableObjectFixture) generalizing the kotlin-logging KotlinLoggingConfiguration scalac-crash bug
  - MutableObjectRuntimeBackingTest.kt: a measured, pre-fix RED baseline (read path passes; both write paths correctly observe and assert the exact scalac internal-compiler-assertion crash) driven through the REAL production DerivedJarAssembler.assemble entry point
  - a new permanent object-body-var ground-truth assertion in MutablePropertyGroundTruthTest.kt, proving real scalac pairs an object-body var with a sibling x_= setter DEFDEF identically to a class-body var
affects: [101-02-fix-plan, 101-03-real-library-proof-flip, 101-04-close-gate-disclosure]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Local per-module plain-kotlinc Gradle fixture source set (mutableObjectFixture), mirroring kettle-metadata-frontend's collectionSupertypeFixture precedent -- SourceSet + Jar task + -Dkettle.<name>.jar= system property on tasks.test"
    - "Fixture derivation through the REAL production dev.kettle.consumer.DerivedJarAssembler.assemble entry point rather than a hand-built KModule/MappedModule, mirroring KotlinLoggingRealLibraryConsumerProofTest's derive()/compile-then-run shape"
    - "RED-first regression test: assertThrows(Throwable::class.java) { ... } + InvocationTargetException/AssertionError/message-contains(...) assertions that PASS by correctly observing a still-present crash -- the test itself is green while the underlying bug is still red, exactly mirroring the existing SetterGapProbe tripwire shape"

key-files:
  created:
    - kettle-tasty-emitter/src/mutableObjectFixture/kotlin/kettle/mutableobj/MutableObjects.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/MutableObjectRuntimeBackingTest.kt
  modified:
    - kettle-tasty-emitter/build.gradle.kts
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/MutablePropertyGroundTruthTest.kt

key-decisions:
  - "Re-measured the derived .tasty relative path for an object fresh rather than assuming it: the real compiled artifact for `object ObjBox` is kettle/ref/ObjBox.tasty (no trailing $), confirmed by listing the real compile output directory, not kettle/ref/ObjBox$.tasty as the plan's own prose speculated."
  - "Used a single combined read-path probe (one Scala object reading all three members, returning a pipe-joined string) rather than three separate probes, mirroring the composed-string-assertion style NamedProbe/LambdaProbe already use in KotlinLoggingRealLibraryConsumerProofTest."

requirements-completed: []

# Metrics
duration: 25min
completed: 2026-10-23
---

# Phase 101 Plan 01: RED-First Mutable-Object Regression Fixture + Ground Truth Summary

**New `kettle.mutableobj.*` plain-kotlinc fixture + `MutableObjectRuntimeBackingTest.kt`, derived through the real `DerivedJarAssembler.assemble`, measuring on current HEAD that reading an object's own mutable `var` round-trips fine while assigning it crashes real `scalac` with the exact internal-compiler assertion the research predicted -- plus a new permanent real-scalac ground-truth control in `MutablePropertyGroundTruthTest.kt` proving an object-body `var` gets the identical setter-DEFDEF pairing a class-body `var` already gets.**

## Performance

- **Duration:** ~25 min
- **Started:** 2026-10-23T08:35:00Z (approx.)
- **Completed:** 2026-10-23T08:46:02Z
- **Tasks:** 2
- **Files modified:** 4 (2 created, 2 modified)

## Accomplishments
- Wired a new local `mutableObjectFixture` Gradle source set/jar task/system property into `kettle-tasty-emitter/build.gradle.kts`, plus a new `testImplementation(project(":kettle-consumer"))` test-scope dependency (confirmed acyclic: this module's MAIN source set gains zero new dependency; only its TEST scope now sees `kettle-consumer`'s MAIN artifact).
- Built the real, locally-compiled, zero-external-dependency regression fixture (`MutableObjectFixture`, `MixedMutableAndImmutableObjectFixture`) and confirmed its real compiled shape via `javap -p`: a private static field plus a real public instance getter/setter pair for every mutable member, and a getter-only pair (no setter) for the immutable one.
- Wrote `MutableObjectRuntimeBackingTest.kt`, deriving the fixture through the REAL production `DerivedJarAssembler.assemble` entry point, and measured (not assumed) the exact pre-fix RED state: the read path round-trips cleanly (`"0|0|1"`), while assigning either fixture's own mutable member crashes real `scalac` with the exact `"setter <name>_= entered in object <Name> at undeclared phase getters"` internal-compiler assertion -- generalizing the bug beyond `KotlinLoggingConfiguration` to two independent, from-scratch object shapes.
- Re-added this phase's own research session's reverted-out real-scalac ground-truth probe to `MutablePropertyGroundTruthTest.kt` for real, permanently: an object-body `var` gets the identical `VALDEF x [MUTABLE]` + sibling `DEFDEF x_= [MUTABLE, FIELDaccessor]` pairing a class-body `var` already gets.
- Re-measured the derived `.tasty` relative path for an object fresh (it is `kettle/ref/ObjBox.tasty`, not the plan's own speculative `ObjBox$.tasty`) rather than assuming it, exactly as the plan-checker's review flagged.

## Task Commits

Each task was committed atomically:

1. **Task 1: Wire the new mutableObjectFixture source set/jar/system-property, the new kettle-consumer test dependency, and write the fixture** - `f951fa45` (chore)
2. **Task 2: Write the read-path baseline + RED-first write-path tests, and pin the real-scalac object-body ground truth permanently** - `0d5524e4` (test)

**Plan metadata:** this SUMMARY's own commit (pending, see below)

## Files Created/Modified
- `kettle-tasty-emitter/build.gradle.kts` - new `testImplementation(project(":kettle-consumer"))` test dependency; new `mutableObjectFixture` SourceSet + `mutableObjectFixtureJar` Jar task + `-Dkettle.mutableObjectFixture.jar=` system property on `tasks.test`
- `kettle-tasty-emitter/src/mutableObjectFixture/kotlin/kettle/mutableobj/MutableObjects.kt` - the 2-type fixture: `MutableObjectFixture` (every member mutable), `MixedMutableAndImmutableObjectFixture` (one mutable + one immutable member on the SAME object)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/MutableObjectRuntimeBackingTest.kt` - new test class: 1 passing read-path baseline + 2 RED-measured (but test-passing, by correctly observing the crash) write-path assertions
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/MutablePropertyGroundTruthTest.kt` - added `OBJ_BOX_SOURCE` + one new `@Test` pinning the real-scalac object-body-`var` ground truth; both pre-existing tests left byte-for-byte unchanged

## Decisions Made
- Re-measured the derived `.tasty` relative path for an object fresh at execution time (per the plan-checker's own explicit instruction) rather than trusting the plan's own speculative `ObjBox$.tasty` guess -- the real artifact is `kettle/ref/ObjBox.tasty`.
- Combined all three read-path member checks (`MutableObjectFixture.x`, `MixedMutableAndImmutableObjectFixture.mutable`, `.immutable`) into a single `@Test`/single Scala probe object returning a pipe-joined string, matching the plan's own behavior spec ("One `@Test` confirming the READ baseline") rather than splitting into three separate tests.

## Deviations from Plan

None - plan executed exactly as written. The only "course correction" was the plan's own explicitly-flagged re-measurement requirement (the `.tasty` path), which is not a deviation but an instructed empirical confirmation step; it is recorded above under Decisions Made per the plan-checker's note.

## Issues Encountered
- The plan's own `<interfaces>` section speculated `kettle/ref/ObjBox$.tasty` (or equivalent) as the derived `.tasty` path for an object. The first run of the new `MutablePropertyGroundTruthTest` assertion failed with `NoSuchFileException` against that guessed path. Listed the real compile output directory directly (the helper's own `Files.createTempDirectory("kettle-mutable-shape")` temp dir, named in the exception message) and found the real artifact is `kettle/ref/ObjBox.tasty` (no trailing `$`) -- fixed the `tastyRelPath` argument and re-ran; all 3 tests in the file (2 pre-existing + 1 new) passed.

## Exact Measured Evidence

### 1. The exact Gradle diff region appended (`kettle-tasty-emitter/build.gradle.kts`, commit `f951fa45`)

```diff
@@ -40,6 +40,10 @@ dependencies {
     // mapper/front-end (it is downstream of them in the real pipeline, never upstream).
     testImplementation(project(":kettle-mapper"))
     testImplementation(project(":kettle-metadata-frontend"))
+    // DerivedJarAssembler.assemble -- the REAL production derivation entry point, test scope only (mirrors
+    // the kettle-mapper/kettle-metadata-frontend test-only dependencies immediately above: this module's own
+    // MAIN source set stays decoupled from everything downstream of it in the real pipeline).
+    testImplementation(project(":kettle-consumer"))
     testImplementation(libs.junit.jupiter)
     testImplementation(libs.asm.util) // CheckClassAdapter -- verifies a vararg forwarder's Seq->Array adapter
     testRuntimeOnly(libs.junit.platform.launcher)
@@ -87,3 +91,35 @@ tasks.test {
         exceptionFormat = TestExceptionFormat.FULL
     }
 }
+
+// A plain-kotlinc fixture compiled by this module itself (kettle.mutableobj.*): objects whose own mutable
+// `var` member(s) must pickle a sibling setter DEFDEF the same way a class-body `var` already does -- a
+// regression fixture generalizing the scalac compiler-crash fix beyond kotlin-logging's own exercised
+// KotlinLoggingConfiguration shape. Its classpath is not among any checkFrontendPurity scan, and the jar is
+// read as a FILE in tests.
+val mutableObjectFixture: SourceSet = sourceSets.create("mutableObjectFixture")
+
+dependencies {
+    "mutableObjectFixtureImplementation"(kotlin("stdlib"))
+}
+
+val mutableObjectFixtureJar =
+    tasks.register<Jar>("mutableObjectFixtureJar") {
+        group = "build"
+        description = "Packages the plain-kotlinc mutable-object fixture (kettle.mutableobj.*)."
+        archiveClassifier.set("mutable-object-fixture")
+        from(mutableObjectFixture.output)
+    }
+
+tasks.test {
+    inputs.files(mutableObjectFixtureJar).withPropertyName("mutableObjectFixtureJar")
+    val mutableObjectFixtureJarFile = mutableObjectFixtureJar.flatMap { it.archiveFile }
+    jvmArgumentProviders.add(
+        CommandLineArgumentProvider {
+            listOf(
+                "-Dkettle.mutableObjectFixture.jar=" +
+                    "${mutableObjectFixtureJarFile.get().asFile.absolutePath}",
+            )
+        },
+    )
+}
```

### 2. The fixture source in full (`kettle-tasty-emitter/src/mutableObjectFixture/kotlin/kettle/mutableobj/MutableObjects.kt`)

```kotlin
package kettle.mutableobj

object MutableObjectFixture {
    var x: Int = 0
}

object MixedMutableAndImmutableObjectFixture {
    var mutable: Int = 0
    val immutable: Int = 1
}
```

### 3. The exact `javap -p` output confirming each fixture type's real compiled shape

```
Compiled from "MutableObjects.kt"
public final class kettle.mutableobj.MutableObjectFixture {
  public static final kettle.mutableobj.MutableObjectFixture INSTANCE;
  private static int x;
  private kettle.mutableobj.MutableObjectFixture();
  public final int getX();
  public final void setX(int);
  static {};
}
---
Compiled from "MutableObjects.kt"
public final class kettle.mutableobj.MixedMutableAndImmutableObjectFixture {
  public static final kettle.mutableobj.MixedMutableAndImmutableObjectFixture INSTANCE;
  private static int mutable;
  private static final int immutable;
  private kettle.mutableobj.MixedMutableAndImmutableObjectFixture();
  public final int getMutable();
  public final void setMutable(int);
  public final int getImmutable();
  static {};
}
```

Confirms the predicted shape exactly: a real public instance getter/setter pair for every mutable member (`x`, `mutable`), and a getter-only pair (no `setImmutable`) for `immutable`.

### 4. The exact measured crash message text for both write-path tests

From `MutableObjectRuntimeBackingTest`'s own captured `system-out` (JUnit XML, this run):

```
MUTABLE-OBJECT-WRITE-CRASH-X: java.lang.reflect.InvocationTargetException: null
MUTABLE-OBJECT-WRITE-CRASH-X-CAUSE: java.lang.AssertionError: assertion failed: setter x_= entered in object MutableObjectFixture at undeclared phase getters

MUTABLE-OBJECT-WRITE-CRASH-MIXED: java.lang.reflect.InvocationTargetException: null
MUTABLE-OBJECT-WRITE-CRASH-MIXED-CAUSE: java.lang.AssertionError: assertion failed: setter mutable_= entered in object MixedMutableAndImmutableObjectFixture at undeclared phase getters
```

Both match the research's generalized prediction exactly (object/member names substituted as expected); both tests assert `thrown.javaClass == InvocationTargetException::class.java`, `thrown.cause?.javaClass == AssertionError::class.java`, and `thrown.cause?.message?.contains(...)` for the strings above -- all PASSED (the crash IS measured, i.e. correctly observed and asserted, exactly mirroring `SetterGapProbe`'s own already-passing tripwire shape).

### 5. The exact measured read-baseline values

```
MUTABLE-OBJECT-READ-BASELINE: 0|0|1
```

(`MutableObjectFixture.x = 0`, `MixedMutableAndImmutableObjectFixture.mutable = 0`, `MixedMutableAndImmutableObjectFixture.immutable = 1` -- all three real default values, confirming only the WRITE path is broken.)

### 6. The exact measured real-scalac TEMPLATE member list `MutablePropertyGroundTruthTest`'s new assertion pins

For `object ObjBox: var x: Int = 0` (derived `.tasty` at `kettle/ref/ObjBox.tasty`, re-measured, not assumed):

```
[(APPLY, null), (SELFDEF, _), (DEFDEF, <init>), (DEFDEF, writeReplace), (VALDEF, x), (DEFDEF, x_=)]
```

(`APPLY` is the applied-parent constructor-call node; `SELFDEF`/`<init>`/`writeReplace` are real, unrelated sibling members -- `writeReplace` is the same deliberately-omitted serialization-support `DEFDEF` Kettle's own `moduleClass` KDoc already documents. The new test asserts only the three load-bearing facts: `x`'s own `VALDEF` carries `MUTABLE`, and a sibling `x_=` `DEFDEF` exists carrying both `MUTABLE` and `FIELDaccessor` with exactly one named `PARAM` -- all 3/3 tests in this file, 2 pre-existing + 1 new, PASSED.)

## Verification

```
./gradlew :kettle-tasty-emitter:test --tests "*MutableObjectRuntimeBackingTest*" --tests "*MutablePropertyGroundTruthTest*" --rerun
```

```
MutableObjectRuntimeBackingTest > assigning MixedMutableAndImmutableObjectFixture mutable crashes the same way -- RED, second independent shape(Path) PASSED
MutableObjectRuntimeBackingTest > the read path round-trips correctly for both fixtures, pre-fix(Path) PASSED
MutableObjectRuntimeBackingTest > assigning MutableObjectFixture x crashes scalac with the exact undeclared-phase-getters assertion -- RED(Path) PASSED
MutablePropertyGroundTruthTest > a class-body var is a MUTABLE-flagged VALDEF() PASSED
MutablePropertyGroundTruthTest > an object-body var gets the identical VALDEF plus sibling x_= setter DEFDEF pairing a class-body var already gets() PASSED
MutablePropertyGroundTruthTest > a class-body var gets a separate x_= setter DEFDEF flagged MUTABLE and FIELDaccessor() PASSED
BUILD SUCCESSFUL
```

`git diff --stat -- '*/src/main/*'` is empty -- this plan touched zero production code, only `build.gradle.kts`, a new fixture source set, and test files, as scoped.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- The RED state for both fix locations (`Scala3TreePickler.kt`'s `moduleClass`, `RuntimeBackingSpec.kt`'s `facadeForwarders`) is now measured, precisely characterized, and pinned in a real, locally-compiled fixture + test -- ready for 101-02 to flip `MutableObjectRuntimeBackingTest`'s two write-path tests from "correctly observes the crash" to "compiles and executes correctly, asserting the real post-assignment value."
- The permanent real-scalac object-body-`var` ground-truth control in `MutablePropertyGroundTruthTest.kt` now stands as a stability control the fix must continue to satisfy (it does not change when 101-02 lands; it independently proves what the fix is reproducing).
- No blockers. The two pre-existing, unrelated, uncommitted in-flight changes named in 101-RESEARCH.md's own scope guards (`kettle-metadata-frontend/.../MetadataClassExtractor.kt`, `kettle-testkit/.../ScratchDiagTest.kt`) were not present in `git status` at any point during this plan's execution and were not touched.

## Self-Check: PASSED

All 4 touched source files plus this SUMMARY itself were confirmed present on disk, and both task commits
(`f951fa45`, `0d5524e4`) were confirmed present in `git log --oneline --all`. No missing items.

---
*Phase: 101-kotlin-logging-scalac-compiler-crash-research-fix-disclosure*
*Completed: 2026-10-23*
