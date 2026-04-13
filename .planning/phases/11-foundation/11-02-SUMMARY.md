---
phase: 11-foundation
plan: 02
subsystem: codegen
tags: [scala, kotlin, deprecated, annotation, MetadataReader, CodeGenerator, filter-removal]

# Dependency graph
requires:
  - 11-01 (ScalaBuiltinShadow, isAvoidable/exampleName on SkipReason)
provides:
  - deprecationMessage: Option[String] field on KotlinExtensionFunction
  - MetadataReader AnnotationVisitor that captures @kotlin.Deprecated message from ASM
  - @deprecated annotation emission in buildMethodDef (both impl and non-impl branches)
  - DefaultDeprecationMessage = "Deprecated in Kotlin" fallback constant
  - Removal of isDeprecatedWithAlternative filter from CodeGenerator chain
affects: [11-03, 11-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "ASM AnnotationVisitor.visit(\"message\", value) to capture Kotlin @Deprecated message"
    - "deprecatedMethods: mutable.Map[String, String] replaces mutable.Set[String] in MetadataReader"
    - "scalameta Mod.Annot parsed via string.parse[Mod].get for @deprecated emission"
    - "Outer closure captures JVM method name; inner AnnotationVisitor.visit captures annotation field"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/Model.scala
    - plugin/src/main/scala/kotlininterop/MetadataReader.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala

key-decisions:
  - "deprecatedMethods changed from Set[String] to Map[String, String] — key=JVM method name, value=message"
  - "Default message 'Deprecated in Kotlin' emitted when @Deprecated has no message; since field is empty string"
  - "isDeprecatedWithAlternative filter removed entirely — all deprecated methods now generate with @deprecated"
  - "Stale test 'deprecated overload is skipped when non-deprecated alternative exists' updated to assert new behavior"

requirements-completed: [ANNO-01, ANNO-02, ANNO-03]

# Metrics
duration: 6min
completed: 2026-04-13
---

# Phase 11 Plan 02: @deprecated Annotation Emission + DeprecatedOverload Filter Removal Summary

**Kotlin @Deprecated methods generate as @deprecated-annotated Scala extension methods; MetadataReader captures the deprecation message via ASM AnnotationVisitor; DeprecatedOverload skip filter removed**

## Performance

- **Duration:** ~6 min
- **Started:** 2026-04-13T15:10:38Z
- **Completed:** 2026-04-13T15:17:00Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments

- `KotlinExtensionFunction.deprecationMessage: Option[String] = None` added to Model
- `MetadataReader.deprecatedMethods` changed from `mutable.Set[String]` to `mutable.Map[String, String]` to store message alongside isDeprecated flag
- ASM `AnnotationVisitor` returned from `visitAnnotation` when `descriptor == "Lkotlin/Deprecated;"`, capturing `visit("message", value)` with fallback `"Deprecated in Kotlin"` default
- `extractFromPackage` populates `deprecationMessage = deprecatedMethods.get(fn.getName)` alongside `isDeprecated`
- `CodeGenerator.buildMethodDef` prepends `@deprecated("msg", "")` `Mod.Annot` in both impl and non-impl branches when `fn.isDeprecated`
- `DefaultDeprecationMessage = "Deprecated in Kotlin"` constant added to CodeGenerator
- `isDeprecatedWithAlternative` trackFilter block removed from filter chain
- `isDeprecatedWithAlternative` private method removed (dead code)
- All 126 plugin tests pass

## Task Commits

1. **Task 1 RED: MetadataReader deprecationMessage tests** - `25a895c` (test)
2. **Task 1 GREEN: Model field + MetadataReader message capture** - `47b74bf` (feat)
3. **Task 2 RED: CodeGenerator @deprecated annotation tests** - `885c0b8` (test)
4. **Task 2 GREEN: Annotation emission + filter removal** - `874c7b6` (feat)

_TDD tasks have separate RED and GREEN commits per protocol._

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/Model.scala` — Added `deprecationMessage: Option[String] = None` field to `KotlinExtensionFunction` after `isDeprecated`
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` — Changed `deprecatedMethods` to `Map[String, String]`; return `AnnotationVisitor` from visitAnnotation to capture message; populate `deprecationMessage` in `extractFromPackage`
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — Added `DefaultDeprecationMessage` constant; added `@deprecated` mod to both impl and non-impl branches; removed `isDeprecatedWithAlternative` filter and method
- `plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala` — Added 3 tests: deprecationMessage defaults to None, MetadataReader captures message from stdlib, message is non-empty string
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — Added 5 tests for annotation emission, default message, filter removal; updated stale test asserting OLD skip behavior to assert NEW annotation behavior

## Decisions Made

- `deprecatedMethods` Map approach is cleaner than a parallel `Map[String, String]` alongside the old `Set` — single lookup answers both isDeprecated and message
- The closure pattern (outer `name` = JVM method name, inner `name` = annotation field name in `visit()`) is the correct ASM pattern for capturing annotation fields in a MethodVisitor context
- Stale test updated inline (not deleted) to document the behavior change with clear comment

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Stale test] Updated conflicting test for removed DeprecatedOverload filter**
- **Found during:** Task 2 GREEN
- **Issue:** Existing test `"deprecated overload is skipped when non-deprecated alternative exists"` asserted the OLD behavior (DeprecatedOverload skip should happen). After removing the filter, this test failed.
- **Fix:** Updated test body and name to assert NEW behavior: deprecated overloads generate with `@deprecated` annotation, DeprecatedOverload no longer appears in skip reasons.
- **Files modified:** `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala`
- **Commit:** `874c7b6`

## Issues Encountered

- `example/compile` has a pre-existing error (`kotlin.String.Companion` not found in kotlin_text_extensions.scala). Confirmed pre-existing by reverting changes and rerunning — same error present before Plan 11-02 changes.

## Next Phase Readiness

- Plan 11-03 (NullableReceiver generation) can proceed — no dependencies on deprecated annotation infrastructure
- Plan 11-04 (OperatorName componentN generation) can proceed
- DeprecatedOverload skip count is now 0 in the skip report (all deprecated methods generate with annotation)

---
*Phase: 11-foundation*
*Completed: 2026-04-13*
