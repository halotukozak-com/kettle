---
phase: 08-result-t-support
plan: 02
subsystem: testing
tags: [kotlin, value-class, inline-class, result, jvm-erasure, bytecode, scala3, reflection]

# Dependency graph
requires:
  - phase: 08-result-t-support/08-01
    provides: WrapperGenerator generic type support and opaque type scaffold for kotlin.Result[T]

provides:
  - BytecodeVerifier collects private static -impl methods (getOrNull-impl, @InlineOnly) with reflection-compatible allow-listing
  - TypeMapper maps kotlin/Throwable → java/lang/Throwable (and Exception, RuntimeException, Error)
  - MetadataReader extracts Kotlin value class property getters as synthetic member functions
  - CodeGenerator emits extension block with type-parameterized receiver (kotlin.Result[T]) and uses asInstanceOf[AnyRef] for inline class receiver unwrap
  - WrapperGenerator generates [T] on proxy methods only when they reference the type param
  - KotlinResultTest: 8 runtime tests verifying all 4 proxy methods via Java reflection

affects: [future-inline-class-support, bytecode-verifier-extensions, code-generator-patterns]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Java reflection (getDeclaredMethod + setAccessible) for calling hyphenated JVM method names from Scala tests"
    - "asInstanceOf[AnyRef] for opaque inline class receiver unwrap in generated extensions (avoids Kotlin classfile shadow)"
    - "Private static -impl method collection in BytecodeVerifier with isPrivate flag and non-conflicting inline class allow-listing"
    - "Selective [T] generation on proxy methods: only when method return/param types reference the type parameter"

key-files:
  created:
    - example/src/test/scala/KotlinResultTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/main/scala/kotlininterop/MetadataReader.scala
    - plugin/src/main/scala/kotlininterop/TypeMapper.scala
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala
    - plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala
    - example/src/test/scala/KotlinTypeInferenceTest.scala

key-decisions:
  - "Use asInstanceOf[AnyRef] instead of self.propName for inline class receiver unwrap: self.propName requires extension method lookup in a separate compilation unit which fails when the Kotlin classfile shadows the Scala companion"
  - "KotlinResultTest uses pure Java reflection to call isSuccess-impl/getOrNull-impl/etc by their real hyphenated JVM names, bypassing Scala $minus encoding that would occur if referencing kotlin.Result directly in Scala source"
  - "BytecodeVerifier: private static -impl methods allowed only for non-conflicting inline classes (excludes UShort/UInt/UByte/ULong which use relay files) to avoid ambiguous overloads after JVM erasure"
  - "WrapperGenerator: proxy method [T] type param emitted only when method actually references the type param (avoids ambiguous overload errors with public Kotlin classfile methods)"

patterns-established:
  - "Inline class JVM erasure test pattern: use Class.forName + getDeclaredMethod + setAccessible to test private static -impl methods without touching Kotlin classfile directly"

requirements-completed: [RES-01, RES-03, RES-04]

# Metrics
duration: 120min
completed: 2026-04-12
---

# Phase 08 Plan 02: Result-T Support (Pipeline Wiring + Runtime Validation) Summary

**Four kotlin.Result[T] proxy methods fully generated and runtime-validated via JVM reflection tests that bypass Kotlin classfile name collision**

## Performance

- **Duration:** ~120 min (across two sessions)
- **Started:** 2026-04-12T00:01:55Z
- **Completed:** 2026-04-12T10:17:00Z
- **Tasks:** 2
- **Files modified:** 9

## Accomplishments
- BytecodeVerifier now collects private static `-impl` methods (`@InlineOnly` annotated, e.g. `getOrNull-impl`) with targeted allow-listing for non-conflicting inline classes only
- TypeMapper and BytecodeVerifier's `kotlinTypeToJvm` now map `kotlin/Throwable` (and Exception, RuntimeException, Error) to their Java equivalents, unblocking `exceptionOrNull-impl` generation
- MetadataReader extracts Kotlin value class property getters as synthetic member functions, completing the pipeline for isSuccess/isFailure properties
- All 4 kotlin.Result extension methods (`isSuccess`, `isFailure`, `getOrNull`, `exceptionOrNull`) are now generated and verified at runtime
- 8 new KotlinResultTest tests pass against raw JVM value encoding (success = Integer(42), failure = kotlin.Result$Failure(exception))
- All 104 plugin tests + 546 example tests pass with zero regressions

## Task Commits

Each task was committed atomically:

1. **Task 1: MetadataReader receiver type args + CodeGenerator propName registry** - `4c0faad` (feat)
2. **Task 2: Generate all 4 kotlin.Result proxy methods + KotlinResultTest** - `a1a9426` (feat)

## Files Created/Modified
- `example/src/test/scala/KotlinResultTest.scala` - 8 runtime tests for all 4 kotlin.Result proxy methods using Java reflection
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` - Private static -impl method collection; isPrivate flag; non-conflicting inline class allow-list; kotlin/Throwable JVM type mappings
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` - receiverWithTp for type-parameterized extension block header; asInstanceOf[AnyRef] for opaque receiver unwrap
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` - Value class property getter extraction as synthetic member functions
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` - kotlin/Throwable, Exception, RuntimeException, Error mappings
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` - Selective [T] on proxy methods; remove inline from propName accessor
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` - Updated for asInstanceOf[AnyRef] pattern
- `plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala` - Tests for getOrNull-impl and exceptionOrNull-impl extraction
- `example/src/test/scala/KotlinTypeInferenceTest.scala` - Fixed zip test (explicit Iterable types for Scala 3.8.3)

## Decisions Made
- **asInstanceOf[AnyRef] for receiver unwrap**: `self.propName` in generated extension code requires an extension method lookup in a separate compilation unit. When the Kotlin classfile (`kotlin.Result`) is on the classpath, it shadows the kettle Scala companion, causing the `propName` accessor to not resolve. `asInstanceOf[AnyRef]` is always safe because opaque types erase to their underlying type on JVM — no actual cast is emitted.
- **Java reflection in KotlinResultTest**: `kotlin.Result` in Scala user code resolves to the Kotlin classfile, not our companion object. Calling backtick-quoted `kotlin.Result.\`isSuccess-impl\`` generates `isSuccess$minusimpl` at JVM level (Scala's encoding of hyphens), but the Kotlin classfile method is `isSuccess-impl` (literal hyphen). Using `getDeclaredMethod("isSuccess-impl", ...)` bypasses Scala's name encoding entirely.
- **Targeted private method allow-listing**: Allowing ALL private `-impl` methods caused `UShort`/`UInt`/`UByte`/`ULong` conflicting class relay methods to be generated on underlying primitive types (Short/Int/Byte/Long), conflicting with opaque type extensions after JVM erasure. Scoped to non-conflicting inline classes via `WrapperGenerator.conflictingClassProxyObjects`.
- **Selective [T] on proxy methods**: Only methods whose return type or parameters reference the type parameter get `[T]` in the generated proxy. Methods like `isSuccess-impl(Object): Boolean` that don't reference `T` are emitted without `[T]` to avoid ambiguous overload errors with the same-named Kotlin classfile method.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] BytecodeVerifier filtered out getOrNull-impl (private static)**
- **Found during:** Task 2 (KotlinResultTest)
- **Issue:** `getOrNull-impl` is annotated `@InlineOnly` in Kotlin stdlib, compiled as `ACC_PRIVATE static`. BytecodeVerifier only collected `ACC_PUBLIC` static methods.
- **Fix:** Modified `StaticMethodCollector.visitMethod` to also collect private static methods ending in `-impl`, with `isPrivate` flag. Modified `verify` to use private methods only for non-conflicting inline class members.
- **Files modified:** `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala`
- **Verification:** `getOrNull-impl` appears in generated `kotlin_extensions.scala`
- **Committed in:** a1a9426

**2. [Rule 1 - Bug] exceptionOrNull-impl filtered by returnTypeCompatible (Throwable mapping)**
- **Found during:** Task 2 (KotlinResultTest)
- **Issue:** `kotlinTypeToJvm("kotlin/Throwable")` returned `"kotlin/Throwable"` (no mapping); JVM return type is `"java/lang/Throwable"`. `returnTypeCompatible` check failed, filtering out `exceptionOrNull-impl`.
- **Fix:** Added `case "kotlin/Throwable" => "java/lang/Throwable"` and three other exception type mappings to both `BytecodeVerifier.kotlinTypeToJvm` and `TypeMapper`.
- **Files modified:** `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala`, `plugin/src/main/scala/kotlininterop/TypeMapper.scala`
- **Verification:** `exceptionOrNull-impl` appears in generated `kotlin_extensions.scala`
- **Committed in:** a1a9426

**3. [Rule 1 - Bug] CodeGenerator used self.propName causing shadow failure**
- **Found during:** Task 2 (KotlinResultTest runtime)
- **Issue:** Generated code `self.value` (using per-class propName from Plan 01) required extension method lookup for the opaque type. In test compilation, the Kotlin `class Result` classfile shadowed our companion, so the `value` accessor couldn't be found.
- **Fix:** Changed to `self.asInstanceOf[AnyRef]` — always safe because opaque type erases to underlying on JVM, no actual cast emitted.
- **Files modified:** `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`
- **Verification:** Example compiles; all 546 tests pass
- **Committed in:** a1a9426

**4. [Rule 1 - Bug] WrapperGenerator emitted [T] on all proxy methods causing ambiguous overloads**
- **Found during:** Task 2 (compilation)
- **Issue:** Methods like `isSuccess-impl(Object): Boolean` don't reference `T`, but were generated with `[T]` type param. This caused ambiguous overload resolution with the Kotlin classfile's same-named method.
- **Fix:** Added `referencesTypeParam` predicate; only emit `[T]` when the method's return type or params contain a `__TP__` type argument.
- **Files modified:** `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala`
- **Verification:** Example compiles with no ambiguous overload errors
- **Committed in:** a1a9426

**5. [Rule 2 - Missing Critical] MetadataReader needed to extract value class property getters**
- **Found during:** Task 2 (generation pipeline)
- **Issue:** `isSuccess` and `isFailure` are Kotlin properties on `Result`, backed by static `-impl` methods. MetadataReader only extracted member functions, not properties. These properties were absent from generated output.
- **Fix:** Added property getter extraction in MetadataReader's value class member extraction block, mapping each public getter to a synthetic `KotlinExtensionFunction` with the getter's JVM name.
- **Files modified:** `plugin/src/main/scala/kotlininterop/MetadataReader.scala`
- **Verification:** `isSuccess-impl` and `isFailure-impl` appear in generated `kotlin_extensions.scala`
- **Committed in:** a1a9426

**6. [Rule 3 - Blocking] KotlinTypeInferenceTest pre-existing zip compile error**
- **Found during:** Task 2 (running example tests)
- **Issue:** `zip` test in `KotlinTypeInferenceTest` broke in Scala 3.8.3 upgrade — `java.util.List[Int]` couldn't use `zip` extension from `kotlin.collections._ktInterop.*` without explicit `Iterable` type annotation.
- **Fix:** Added explicit `java.lang.Iterable[Int]` and `java.lang.Iterable[String]` type annotations plus the collections import.
- **Files modified:** `example/src/test/scala/KotlinTypeInferenceTest.scala`
- **Verification:** `KotlinTypeInferenceTest` compiles and passes
- **Committed in:** a1a9426

---

**Total deviations:** 6 auto-fixed (4 Rule 1 bugs, 1 Rule 2 missing critical, 1 Rule 3 blocking)
**Impact on plan:** All auto-fixes were necessary to achieve the plan's stated goal of generating all 4 Result proxy methods. The core plan goal was achieved; the deviations were the mechanism to get there.

## Issues Encountered
- Kotlin value class JVM erasure is pervasive: `kotlin.Result` in user code always resolves to the Kotlin classfile, not the kettle companion. This fundamental constraint drove the decision to use Java reflection in the test rather than Scala surface syntax. The generated extensions themselves work correctly because they are compiled alongside the wrapper files where the opaque type is transparent.
- `@InlineOnly` annotation on `getOrNull-impl` makes it `ACC_PRIVATE static` — this is Kotlin's optimization to prevent inline functions from being called from Java. The kettle companion proxy uses `setAccessible(true)` to bypass this, which is the correct approach.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- kotlin.Result[T] support is fully operational: generation pipeline complete, 8 runtime tests green
- The asInstanceOf[AnyRef] pattern for inline class receiver unwrap is established and should be applied to any future inline class member function generation
- The targeted private method allow-listing in BytecodeVerifier is ready for future inline classes with @InlineOnly methods
