---
phase: 08-result-t-support
plan: "01"
subsystem: codegen
tags: [scala3, opaque-type, generics, reflection, inline-class, wrapper-generation]

# Dependency graph
requires: []
provides:
  - "Scala 3.8.3 baseline with all plugin tests green"
  - "WrapperGenerator.inlineClassPropNames registry for CodeGenerator consumption"
  - "Generic opaque type wrapper generation: opaque type Result[T] = T | Null"
  - "setAccessible(true) on all proxy method reflective invocations"
  - "kotlin/Result conflict bypass — routes to renderWrapper not renderConflictingWrapper"
  - "BytecodeVerifier type-param erasure in registerInlineClasses (__TP__ -> Object)"
affects: [08-02, CodeGenerator, CompileTestHarness]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Generic inline class: type params threaded as [T] through opaque type, factory apply[T], extension [T]"
    - "nonConflictingKotlinClasses whitelist in hasConflictingKotlinClassfile for stdlib bypass"
    - "buildEffectiveClasspath excludes sbt infrastructure jars (sbt-launch.jar, compiler-interface) to prevent Scala 2.12 / Scala 3 classfile conflicts in Dotty Driver"

key-files:
  created: []
  modified:
    - build.sbt
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
    - plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala
    - plugin/src/main/scala/kotlininterop/CompileTestHarness.scala
    - plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala

key-decisions:
  - "Scala 3.8.3 introduced classpath contamination when Dotty Driver invoked from sbt test JVM: sbt-launch.jar (Scala 2.12) caused 'No RuntimeVisibleAnnotations in ScalaSignature' errors. Fix: filter sbt infrastructure jars from buildEffectiveClasspath."
  - "kotlin/Result bypasses hasConflictingKotlinClassfile via nonConflictingKotlinClasses whitelist; Result's classfile does not trigger Scala 3 fatal scan unlike Duration/unsigned types."
  - "Generic wrapper uses ic.typeParams to produce tpDecl=[T] for opaque type, factory, and extension simultaneously. Underlying type for Result[T] is T | Null (TypeMapper.toScala of __TP__T with isNullable=true)."
  - "setAccessible(true) applied uniformly to ALL proxy method invocations in renderWrapper; it is a no-op on public methods and required for @InlineOnly (ACC_PRIVATE) methods."

patterns-established:
  - "Generic inline class pattern: InlineClassInfo.typeParams drives tpDecl construction throughout renderWrapper"
  - "Classpath exclusion pattern: classpathExcludePatterns set in CompileTestHarness filters sbt launcher jars"

requirements-completed: [RES-01, RES-02]

# Metrics
duration: 35min
completed: "2026-04-11"
---

# Phase 08 Plan 01: Scala 3.8.3 + WrapperGenerator Generic Type Support Summary

**Scala 3.8.3 baseline established with generic opaque type wrapper generation for kotlin.Result[T] = T | Null, inlineClassPropNames registry, setAccessible proxy calls, and conflict bypass — all 100 plugin tests green**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-04-11T21:55:00Z
- **Completed:** 2026-04-11T21:56:00Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments
- Upgraded Scala from 3.6.4 to 3.8.3 in build.sbt with zero test regressions
- Fixed Dotty Driver classpath contamination from sbt infrastructure jars breaking two-pass compilation in Scala 3.8.3 test environment
- Added inlineClassPropNames registry to WrapperGenerator, populated during generate() for CodeGenerator consumption
- Added kotlin/Result conflict bypass so it gets a proper opaque type wrapper instead of type alias fallback
- Added generic type parameter threading through opaque type declaration, factory apply[T], and extension [T]
- Added setAccessible(true) to all proxy method reflective invocations (required for @InlineOnly ACC_PRIVATE methods)
- Added __TP__ erasure handling to BytecodeVerifier.registerInlineClasses
- Added 5 new WrapperGeneratorTest tests; total plugin test count grew from 95 to 100

## Task Commits

Each task was committed atomically:

1. **Task 1: Scala 3.8.3 version update + CompileTestHarness classpath fix** - `414b5cf` (feat)
2. **Task 2: WrapperGenerator generic type support + propName registry + setAccessible + conflict bypass** - `4ac46ce` (feat)

## Files Created/Modified
- `build.sbt` - scala3Version bumped from 3.6.4 to 3.8.3
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` - inlineClassPropNames registry, nonConflictingKotlinClasses bypass for kotlin/Result, generic tpDecl threading in renderWrapper, setAccessible in all proxy invocations
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` - __TP__ case in registerInlineClasses maps to java/lang/Object
- `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` - classpathExcludePatterns filters sbt-launch.jar and zinc jars from Dotty Driver classpath
- `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` - 5 new tests for Result[T] opaque type, inlineClassPropNames, conflict bypass, setAccessible, and compilation

## Decisions Made
- Used `classpathExcludePatterns` filter set in `buildEffectiveClasspath` to exclude `sbt-launch.jar`, `compiler-interface`, `util-interface`, `test-interface` jars — these Scala 2.12 sbt infrastructure jars caused "No RuntimeVisibleAnnotations in classfile with ScalaSignature attribute: scala.Predef" when loaded alongside Scala 3 by the Dotty Driver invoked from test JVM context in Scala 3.8.3.
- `nonConflictingKotlinClasses = Set("kotlin/Result")` whitelist added before the classfile-existence check in `hasConflictingKotlinClassfile`. This is the cleanest extension point for future classes that are stdlib-adjacent but safe for opaque type generation.
- For generic wrappers, each proxy method gets the type param clause (e.g. `def isSuccess-impl[T](value: T | Null): Boolean`) for polymorphic dispatch.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed Dotty Driver classpath contamination in Scala 3.8.3 test environment**
- **Found during:** Task 1 (Scala 3.8.3 version update)
- **Issue:** Scala 3.8.3 caused `CompileTestHarnessTest.validateWithWrappers compiles wrappers before extensions` to fail. Root cause: `buildEffectiveClasspath` collected classloader URLs including `sbt-launch.jar` (Scala 2.12 sbt launcher) and sbt zinc interface jars. With Scala 3.8.3, the Dotty Driver became stricter and failed on Scala 2.12 `ScalaSignature` annotations in these jars ("No RuntimeVisibleAnnotations in classfile with ScalaSignature attribute: scala.Predef"), causing pass 1 to produce no class output and pass 2 to fail with "Not found: type MyWrapper".
- **Fix:** Added `classpathExcludePatterns` set to `buildEffectiveClasspath`; filters out `sbt-launch.jar`, `compiler-interface`, `util-interface`, `test-interface` jars before constructing the classpath for Dotty Driver invocations.
- **Files modified:** `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala`
- **Verification:** All 7 `CompileTestHarnessTest` tests pass; all 100 plugin tests pass
- **Committed in:** `414b5cf` (Task 1 commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 - Bug)
**Impact on plan:** Essential fix to maintain test suite integrity with Scala 3.8.3. The `buildEffectiveClasspath` filter is backward-compatible; sbt-launch.jar is never needed by the Dotty Driver when running inside the sbt test JVM.

## Issues Encountered
- Scala 3.8.3 tightened Dotty Driver classpath handling — sbt infrastructure jars that were previously tolerated now cause ScalaSignature parsing failures. Diagnosed via incremental classpath debugging: classloader-only URLs (excluding java.class.path, which is empty in sbt test context) passed successfully; merged classpath including sbt-launch.jar failed.

## Next Phase Readiness
- Plan 02 can consume `WrapperGenerator.inlineClassPropNames` to replace hardcoded `rawValue` in CodeGenerator
- `WrapperGenerator.classesWithOpaqueWrapper` contains `"kotlin/Result"` after generate(), ready for Plan 02 MetadataReader/CodeGenerator integration
- All 100 plugin tests pass on Scala 3.8.3 — solid baseline for Plan 02 work

---
*Phase: 08-result-t-support*
*Completed: 2026-04-11*
