---
phase: 03-kotlin-ir-extraction-core-type-mapping
plan: 08
subsystem: testing
tags: [kotlinc, kctfork, scalac, dotc, tasty, tasty-query, acceptance-testing]

# Dependency graph
requires:
  - phase: 03-kotlin-ir-extraction-core-type-mapping (03-07)
    provides: KettleTastyPipeline wired unconditionally into KettleIrGenerationExtension, so a real
      kotlinc compilation with the Kettle plugin attached writes .tasty beside .class for every Phase 3
      shape
provides:
  - "KettleEmittedClasspath: reusable test harness turning Kotlin source into a real, scalac-consumable
     classpath directory (real kotlinc + Kettle plugin -> TastyAttributionPass)"
  - "InheritanceAndVarianceAcceptanceTest: TYPE-02/TYPE-03 proven from real Kotlin source through a real
     scalac, including the 6-cell out/in/invariant compile-reject matrix"
  - "TopLevelAndObjectAcceptanceTest: TYPE-04/TYPE-05 proven from real Kotlin source through a real scalac,
     including the no-wrapper-class discriminator and companion linkage in both directions"
  - "TYPE-02, TYPE-03, TYPE-04, TYPE-05 marked complete in REQUIREMENTS.md"
affects: [03-09, 03-10]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Real-compiler acceptance harness: KettleEmittedClasspath.from(tmp, sources) runs kotlinc(Kettle
       plugin) -> TastyAttributionPass -> returns a KettleEmittedOutput with .files/.kettleWarnings for
       direct assertion, reusable by any future compiler-plugin acceptance test"
    - "workingDir must be passed to KettleCompilation.compile AND the custom outputDir must be named
       'classes' to coincide with kctfork's own default native-output directory convention -- otherwise
       kotlinc's own class files (e.g. TopsKt.class) land in a separate, invisible directory"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InheritanceAndVarianceAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TopLevelAndObjectAcceptanceTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt
    - kettle-compiler-plugin/build.gradle.kts
    - .planning/REQUIREMENTS.md

key-decisions:
  - "A Kotlin trait that itself extends another trait needs java.lang.Object explicit in its OWN
     traitParents, not only when it has no interface parent at all -- 03-06's 'no synthetic Object when
     interfaces are present' assumption was measured wrong against a real scalac (Erasure 'bad parents')"
  - "Real scalac resolves TopsKt.topFun(...) via ordinary Java interop regardless of TASTY, because
     TopsKt.class is a plain valid Java classfile -- the plan's original 'TopsKt must be REJECTED'
     premise was factually wrong for real Scala 3; replaced with a true discriminator (a function the
     $package facade never declared does not resolve through the wildcard import)"

patterns-established:
  - "Six variance cells are six separate @Test methods (not three tests each asserting two cells), so a
     single broken cell is greppable by test name alone"

requirements-completed: [TYPE-02, TYPE-03, TYPE-04, TYPE-05]

duration: 17min
completed: 2026-08-15
---

# Phase 3 Plan 08: Real-Scalac Acceptance for Inheritance, Variance, Top-Level Facades and Objects Summary

**KettleEmittedClasspath harness plus two acceptance test classes prove TYPE-02..05 from real Kotlin source through the
real Kettle plugin into TASTY a real Scala 3 compiler resolves and typechecks — closing all four requirements on both
matrix legs, with two genuine corrections to prior assumptions found along the way.**

## Performance

- **Duration:** 17 min
- **Started:** 2026-08-15T20:23:16Z
- **Completed:** 2026-08-15T20:40:00Z
- **Tasks:** 2
- **Files modified:** 7

## Accomplishments

- `KettleEmittedClasspath.from(tmp, sources)` is now the one reusable harness turning Kotlin source into a directory a
  real `scalac` can consume: real kotlinc (kctfork) + Kettle plugin, then `TastyAttributionPass.run` patches kotlinc's
  own class files so scalac actually opens the `.tasty`
- `InheritanceAndVarianceAcceptanceTest` proves TYPE-02 (multi-level `interface`/`class` hierarchy, direction-enforced
  supertyping, mixed superclass+interface) and TYPE-03 (the full 6-cell `out`/`in`/invariant compile/reject matrix) from
  real Kotlin source, on both 3.3.8 and 3.8.4
- `TopLevelAndObjectAcceptanceTest` proves TYPE-04 (top-level function/property callable via `import kettle.sample.*`
  with no wrapper class named anywhere in the consumer source) and TYPE-05 (Kotlin `object` as Scala 3 object, companion
  linkage working in both directions from one `.tasty`) from real Kotlin source, on both matrix legs
- Found and fixed a real mapper bug: a Kotlin interface extending another interface needs `java.lang.Object` explicit in
  its own Scala 3 `traitParents`, not only when it has no interface parent — confirmed against a real scalac, which
  rejected the old shape with an Erasure "bad parents" assertion failure
- TYPE-02, TYPE-03, TYPE-04, TYPE-05 are now `[x]`/Complete in REQUIREMENTS.md; TYPE-01 deliberately stays `[ ]`/Pending
  for 03-09/03-10 (Gradle wiring)

## Task Commits

Each task was committed atomically:

1. **Task 1: Prove TYPE-02 and TYPE-03 from Kotlin source through a real Scala 3 compiler** - `7224ddf` (test)
2. **Task 2: Prove TYPE-04 and TYPE-05 from Kotlin source, and close the four requirements** - `70ac23f` (test)

_No plan-metadata-only commit yet — this summary and the STATE/ROADMAP updates are committed separately per the
execution protocol._

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt` - the
  real-kotlinc-to-real-scalac-consumable-classpath harness both acceptance classes share
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InheritanceAndVarianceAcceptanceTest.kt` - TYPE-02/TYPE-03
  acceptance evidence, 9 tests
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TopLevelAndObjectAcceptanceTest.kt` - TYPE-04/TYPE-05
  acceptance evidence, 5 tests
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - always prepend `java.lang.Object` to a
  trait's own `traitParents`
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt` - updated the one test that encoded the
  now-corrected assumption
- `kettle-compiler-plugin/build.gradle.kts` - added `testImplementation(libs.tasty.query)` so `TastyInspector`'s
  `ClassSymbol` return type resolves across the project-dependency boundary
- `.planning/REQUIREMENTS.md` - TYPE-02..05 marked complete (checkbox + traceability table); TYPE-01 untouched

## Decisions Made

- Kept the mapper fix minimal and localized (one `if` branch in `mapClassDef`) rather than touching the pickler — the
  pickler already correctly writes whatever `traitParents` it is given; the bug was purely in what the mapper computed
- Replaced the "TopsKt must be rejected" test with a factually true discriminator instead of deleting it, preserving the
  negative-evidence shape the plan wanted (a member the `.tasty` never declared does not resolve) while removing a false
  claim about Java interop

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Kotlin trait extending another trait needs `java.lang.Object` in its own parents**

- **Found during:** Task 1 (`a multi-level Kotlin interface hierarchy is consumable from Scala 3`)
- **Issue:** `KotlinToScala3Mapper.mapClassDef` only prepended `Scala3TypeRef.OBJECT` to `traitParents` when a trait had
  **no** interface parents at all. A real scalac rejected `trait Round : Shape` (mapped without the synthetic Object) at
  the Erasure phase: `assertion failed: trait Round has bad parents kettle.sample.Shape`. This was exactly the untested
  03-06 assumption the plan flagged as this task's real test.
- **Fix:** Changed `traitParents` computation to unconditionally prepend `Scala3TypeRef.OBJECT` for any trait,
  regardless of whether it has interface parents.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`,
  `kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt`
- **Verification:** `InheritanceAndVarianceAcceptanceTest` and the whole `kettle-mapper` test suite green on both matrix
  legs after the fix.
- **Committed in:** `7224ddf` (Task 1 commit)

**2. [Rule 3 - Blocking] `kettle-compiler-plugin`'s test classpath lacked `tasty-query`**

- **Found during:** Task 1 (writing `InheritanceAndVarianceAcceptanceTest`, which uses `TastyInspector`)
- **Issue:** `TastyInspector.topLevelClass`/`parentNames` return `tastyquery.Symbols.ClassSymbol`. `kettle-testkit` only
  has `implementation(libs.tasty.query)`, which is not exposed transitively through `kettle-compiler-plugin`'s
  `testImplementation(project(":kettle-testkit"))`. Compilation failed with "Cannot access class
  'tastyquery.Symbols.ClassSymbol'".
- **Fix:** Added `testImplementation(libs.tasty.query)` directly to `kettle-compiler-plugin/build.gradle.kts`.
- **Files modified:** `kettle-compiler-plugin/build.gradle.kts`
- **Verification:** `compileTestKotlin` succeeds; both acceptance test classes compile and run.
- **Committed in:** `7224ddf` (Task 1 commit)

**3. [Rule 3 - Blocking] Kotlin test function names cannot contain `[`/`]`**

- **Found during:** Task 1 (naming the six variance-matrix `@Test` methods)
- **Issue:** Backtick-quoted Kotlin function names like `` `Cov widen - covariant Cov[String] widens to Cov[Any]` ``
  fail compilation with "Name contains illegal characters: []" (the JVM disallows those characters in method names).
- **Fix:** Reworded the six test names to say "Cov of String" / "Cov of Any" instead of using literal `[...]` syntax.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InheritanceAndVarianceAcceptanceTest.kt`
- **Verification:** `compileTestKotlin` succeeds.
- **Committed in:** `7224ddf` (Task 1 commit)

**4. [Rule 3 - Blocking] `KettleCompilation.compile`'s custom output directory didn't receive kotlinc's own native class
files**

- **Found during:** Task 2 (asserting `TopsKt.class` is present and untouched)
- **Issue:** `KettleEmittedClasspath.from` passed a custom `outputDir` (via Kettle's own `OUTPUT_DIR` plugin option) but
  no `workingDir`, and named the directory `kettle-classes`. kctfork's own default native class output (e.g.
  `TopsKt.class`, produced by kotlinc itself, not by Kettle) went to kctfork's own internal default output directory,
  entirely separate from the custom directory — so `TopsKt.class` was simply absent from the harness's output listing.
- **Fix:** Pass `workingDir = tmp.toFile()` and name the custom output directory `classes` (matching the already-proven
  convention in `KettleTastyPipelineTest.compileAndList`), so kctfork's own native output directory and Kettle's custom
  `OUTPUT_DIR` coincide.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt`
- **Verification:** `out.files` now contains `kettle/sample/TopsKt.class` alongside Kettle's own emitted files, on both
  matrix legs.
- **Committed in:** `70ac23f` (Task 2 commit)

**5. [Rule 1 - Bug in plan's own acceptance criterion] "`TopsKt` must be rejected by Scala 3" was factually wrong**

- **Found during:** Task 2 (`Kotlin's own JVM facade class is not what the Scala side sees`)
- **Issue:** The plan's `<behavior>` and `<action>` specified a test asserting `kettle.sample.TopsKt.topFun(1)` must be
  REJECTED by a Scala 3 consumer. A real scalac accepted it: `TopsKt.class` is a plain, valid Java classfile with a
  public static method, and Scala 3's ordinary Java interop resolves it via classfile reading, entirely independent of
  TASTY. Kettle cannot and should not prevent this — it is correct, expected JVM interop, not a leak.
- **Fix:** Replaced the test with a true discriminator that stays faithful to TYPE-04's actual guarantee (the
  wildcard-import path, not explicit qualification): a top-level function the `$package` facade never declared does not
  resolve through `import kettle.sample.*` followed by a bare unqualified call.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TopLevelAndObjectAcceptanceTest.kt`
- **Verification:** New test passes on both matrix legs; the primary positive test (`topFun`/`topVal` resolve via
  wildcard import with no wrapper class named in the consumer source) still proves TYPE-04's literal wording.
- **Committed in:** `70ac23f` (Task 2 commit)

---

**Total deviations:** 5 auto-fixed (2 Rule 1 bugs/wrong-assumption corrections, 3 Rule 3 blocking issues)
**Impact on plan:** All five fixes were necessary for the acceptance tests to compile and correctly reflect real scalac
behavior. No architectural changes; no scope creep — every fix stayed inside the files the plan already named plus one
build-file dependency addition.

## Issues Encountered

None beyond the auto-fixed deviations above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- TYPE-02, TYPE-03, TYPE-04, TYPE-05 are closed with real-compiler evidence on both Scala 3 matrix legs (3.3.8 LTS and
  3.8.4 latest); `./gradlew build --continue` is green across all modules
- TYPE-01 remains open by design — it demands a Gradle build, which is 03-09 (kettle-gradle-plugin) and 03-10
  (GradleRunner functional test)
- The `KettleEmittedClasspath` harness and its `workingDir`/`classes`-naming convention are directly reusable by any
  future compiler-plugin acceptance test that needs both Kettle's emitted output and kotlinc's own native output visible
  in one directory
- The `java.lang.Object`-in-`traitParents` correction is a durable fact about Phase 3's trait mapping; any future plan
  touching interface/trait mapping should treat it as settled, not re-derive it

---
*Phase: 03-kotlin-ir-extraction-core-type-mapping*
*Completed: 2026-08-15*

## Self-Check: PASSED

All created files found on disk; both task commits (`7224ddf`, `70ac23f`) found in git history.
