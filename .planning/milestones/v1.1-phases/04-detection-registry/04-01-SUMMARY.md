---
phase: 04-detection-registry
plan: 01
subsystem: detection
tags: [kotlin-metadata, inline-classes, model, scanning]

# Dependency graph
requires: []
provides:
  - InlineClassInfo case class in Model.scala
  - ScanResult.inlineClasses field with default Nil
  - SkipReason.InlineClassMangledMethod variant
  - MetadataReader.scanJarFull inline class detection (Attributes.isValue gate)
  - Tests proving Duration (rawValue/kotlin/Long) and unsigned types detected from kotlin-stdlib
affects: [04-02, code-generator, compile-test-harness]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Attributes.isValue gate on KmClass for inline class detection (mirrors Attributes.isData pattern from DataClassGenerator)"
    - "TDD: write failing tests first, then implement"

key-files:
  created:
    - plugin/src/test/scala/kotlininterop/InlineClassModelTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/Model.scala
    - plugin/src/main/scala/kotlininterop/MetadataReader.scala
    - plugin/src/main/scala/kotlininterop/SkipReason.scala
    - plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala

key-decisions:
  - "getInlineClassUnderlyingType() and getInlineClassUnderlyingPropertyName() are the KmClass API for inline class detection — confirmed via cellar"
  - "toKotlinType is already accessible in MetadataCollector — no duplication of DataClassGenerator's private copy needed"
  - "ScanResult inlineClasses defaults to Nil, preserving all existing call sites (ScanResult(Nil, Nil) still compiles)"

patterns-established:
  - "Attributes.isValue(kmClass): check flag before reading inline class properties, mirrors Attributes.isData pattern"
  - "Null-guard on underlyingType and underlyingPropName before constructing InlineClassInfo"

requirements-completed: [DET-01, DET-02]

# Metrics
duration: 4min
completed: 2026-04-10
---

# Phase 4 Plan 01: Detection Registry - Data Model and Scanning Summary

**InlineClassInfo model, ScanResult extension, and MetadataReader k=1 Class branch with Attributes.isValue gate detecting Duration (rawValue/Long) and all 4 unsigned types from kotlin-stdlib**

## Performance

- **Duration:** 4 min
- **Started:** 2026-04-10T12:22:30Z
- **Completed:** 2026-04-10T12:26:37Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments
- Added `InlineClassInfo` case class to Model.scala with className, underlyingPropertyName, underlyingType, typeParams fields
- Extended `ScanResult` with `inlineClasses: List[InlineClassInfo] = Nil` — all 62+ existing tests unbroken
- Added `SkipReason.InlineClassMangledMethod(className, methodName)` variant
- Added `KotlinClassMetadata.Class` branch to `MetadataReader.extractAll` with `Attributes.isValue` gate
- `scanJarFull` now detects Duration (underlying property "rawValue", type "kotlin/Long") and UInt/ULong/UByte/UShort from kotlin-stdlib

## Task Commits

Each task was committed atomically:

1. **Task 1 RED: failing tests for InlineClassInfo/SkipReason model** - `95edc99` (test)
2. **Task 1 GREEN: InlineClassInfo, extended ScanResult, InlineClassMangledMethod** - `b99d6e1` (feat)
3. **Task 2 RED: failing tests for inline class scanning** - `e07b7a1` (test)
4. **Task 2 GREEN: inline class scanning in MetadataReader** - `6a7ec97` (feat)

_Note: TDD tasks have multiple commits (test RED → feat GREEN)_

## Files Created/Modified
- `plugin/src/main/scala/kotlininterop/Model.scala` - Added InlineClassInfo case class
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` - Extended ScanResult field, added Class branch to extractAll, accumulate inlineClasses in scanJarFull
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` - Added InlineClassMangledMethod variant
- `plugin/src/test/scala/kotlininterop/InlineClassModelTest.scala` - Model construction tests (created)
- `plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala` - Added 3 inline class scanning tests

## Decisions Made
- `getInlineClassUnderlyingType()` and `getInlineClassUnderlyingPropertyName()` confirmed via cellar as the correct KmClass API
- `toKotlinType` already accessible in `MetadataCollector` — no private method duplication needed unlike DataClassGenerator
- `ScanResult` extends with `inlineClasses = Nil` default so `ScanResult(Nil, Nil)` and `ScanResult(fns, props, topLevel)` call sites remain unchanged

## Deviations from Plan

None - plan executed exactly as written. One minor fix: test code used `val reason = SkipReason.InlineClassMangledMethod(...)` (inferred type `SkipReason`) and needed explicit type annotation `val reason: SkipReason.InlineClassMangledMethod` to access fields — fixed inline during GREEN phase.

## Issues Encountered
None.

## Self-Check: PASSED

All files confirmed present. All 4 commits verified: 95edc99, b99d6e1, e07b7a1, 6a7ec97.

## Next Phase Readiness
- Plan 02 can consume `ScanResult.inlineClasses` for registry population and wiring
- `InlineClassInfo` data model is complete with all fields Plan 02 needs
- `SkipReason.InlineClassMangledMethod` ready for use in verification wiring

---
*Phase: 04-detection-registry*
*Completed: 2026-04-10*
