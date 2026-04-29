---
phase: 31-null-aware-with-args-extensions
plan: 01
subsystem: generator
tags: [kotlin-interop, wrapperGenerator, relay, UArray, reflection, null-aware, contentEquals]

requires:
  - phase: 29-wrappergenerator-relay-extension
    provides: generateOpaqueOperatorRelays method + 4 UArray opaque-receiver relay files
  - phase: 30-runtime-array-shims
    provides: ArrayContentEqualsSyntax null-pre-check pattern; Phase 30 missingJvmClassMethods guard

provides:
  - generateOpaqueOperatorRelays extended with ceqJvmNames table + hasCeq guard + null-aware extension block emission per UArray
  - GeneratorMain widened implMethodsByClass to include metadata-level contentEquals fns keyed by receiver class
  - NullAwareUArrayContentEqualsTest (15 tests) in WrapperGeneratorTest.scala
  - UArrayContentEqualsTest (25 tests) in runtime/src/test/scala/kotlin/collections/

affects:
  - Plan 31-02 (CharSequence + filter removal) — must NOT regress Phase 31 emission added here
  - Plan 31-03 (gate flip) — closes out NullableReceiver gate after 31-01 + 31-02 complete

tech-stack:
  added: []
  patterns:
    - "Sibling null-aware extension block in opaque-receiver relay file (one block per nullability class): extension (self: _root_.kotlin.UXxxArray | Null)"
    - "ceqJvmNames hardcoded lookup table: MetadataReader returns Kotlin-metadata names (contentEquals) not JVM-mangled names (contentEquals-kV0jMPg) for extension fns; hardcoded table resolves the gap"
    - "hasCeq guard: accepts both already-mangled names (unit-test synthetic fixtures) and metadata-level names (real pipeline scan)"
    - "widened implMethodsByClass in GeneratorMain: add contentEquals fns keyed by receiverType.className alongside the existing containingClass-keyed member fns"

key-files:
  modified:
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala
  created:
    - runtime/src/test/scala/kotlin/collections/UArrayContentEqualsTest.scala

key-decisions:
  - "Hardcoded ceqJvmNames table (not fn.name from scan): MetadataReader.scanJarFull returns Kotlin-metadata method names. Extension functions on facade classes (UArraysKt___UArraysKt) appear as Kotlin-level 'contentEquals', not JVM-mangled 'contentEquals-kV0jMPg'. The hardcoded table provides the correct JVM name for the reflection dispatch body."
  - "hasCeq guard dual-accepts: fn.name == 'contentEquals' (pipeline) AND fn.name.startsWith('contentEquals-') (unit-test synthetic fixtures). Both code paths produce correct relay emission."
  - "Runtime tests use direct JVM reflection (not relay object imports): runtime/ module has no access to example/src_managed generated relay objects. Tests invoke contentEquals JVM statics directly, mirroring the relay body pattern."
  - "nullableBlock/nonNullBlock separate emission: keeps the two extension receiver types (non-null vs | Null) in distinct extension blocks within the same relay file."

patterns-established:
  - "Phase 31 sibling null-aware extension block pattern: emitted alongside Phase 29 apply/update block in same relay file; different receiver nullability"
  - "Dual-source implMethodsByClass: member fns (containingClass == receiverType) + facade extension fns (keyed by receiverType) merged in GeneratorMain for generateOpaqueOperatorRelays consumption"

requirements-completed:
  - NULLARG-01
  - NULLARG-02
  - NULLARG-03
  - NULLARG-04

duration: 18min
completed: 2026-04-29
---

# Phase 31 Plan 01: Null-Aware UArray contentEquals Extensions Summary

**Extended generateOpaqueOperatorRelays with ceqJvmNames hardcoded table to emit null-aware `extension (self: _root_.kotlin.UXxxArray | Null) def contentEquals(...)` blocks for all 4 UArray classes, with 15 plugin unit tests + 25 runtime null-contract tests**

## Performance

- **Duration:** ~18 min
- **Started:** 2026-04-29T14:20:00Z
- **Completed:** 2026-04-29T14:38:00Z
- **Tasks:** 2 (Task 1: TDD WrapperGenerator extension + unit tests, Task 2: runtime null-contract tests)
- **Files modified:** 4

## Accomplishments

- Extended `generateOpaqueOperatorRelays` in `WrapperGenerator.scala`:
  - Added `ceqJvmNames` hardcoded table mapping UArray classes to confirmed JVM-mangled static names
  - Added `hasCeq` guard accepting both already-mangled names (unit tests) and metadata-level names (pipeline)
  - Emit a sibling `extension (self: _root_.kotlin.UXxxArray | Null)` block per UArray with null-pre-check + reflection dispatch
  - Non-null block (apply/update) and null-aware block (contentEquals) coexist in the same relay file
- Extended `GeneratorMain.scala`: widened `implMethodsByClass` to also include metadata-level `contentEquals` fns keyed by `receiverType.className` (previously the filter only captured member fns where `containingClass == receiverType.className`)
- Added `NullAwareUArrayContentEqualsTest` class to `WrapperGeneratorTest.scala` with 15 tests (T1–T12 + 4 parametrised T8 variants covering all 4 UArray classes)
- Created `UArrayContentEqualsTest.scala` in runtime with 25 munit tests covering all 4 UArray families × null-contract + edge cases

## Task Commits

1. **feat(31-01): extend generateOpaqueOperatorRelays with null-aware contentEquals pass + 15 unit tests** — `4d3b9ed`
2. **test(31-01): add UArrayContentEqualsTest — 25 munit runtime null-contract tests** — `a9fa269`

## Test Counts

| Suite | Before | After | Delta |
|-------|--------|-------|-------|
| plugin/test | 323 | 338 | +15 |
| runtime/test | 237 | 262 | +25 |

## Verification Results

- `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` — 37 tests, 0 failures
- `sbt "plugin/testOnly kotlininterop.NullAwareUArrayContentEqualsTest"` — 15 tests, 0 failures
- `sbt "plugin/testOnly kotlininterop.OperatorRelayPipelineTest"` — 7 tests, 0 failures (Phase 29 OPUARR-01..07 no regression)
- `sbt runtime/test` — 262 tests, 0 failures
- `sbt example/compile` — 0 errors (all 4 UArray relay files compile with | Null extension blocks)
- Generated relay files contain all 4 mangled names + null-aware extension blocks (verified via grep)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] MetadataReader returns Kotlin-metadata names, not JVM-mangled names for extension fns**
- **Found during:** Task 1, pipeline regression test T11
- **Issue:** `MetadataReader.scanJarFull` returns `"contentEquals"` (Kotlin-metadata name) for the facade-class extension function `contentEquals-kV0jMPg`. The plan assumed `fn.name.startsWith("contentEquals-")` would match in the pipeline scan; it does NOT.
- **Fix:** Added `ceqJvmNames` hardcoded lookup table (4 entries, cellar-verified) and `hasCeq` dual-source guard. Also widened `GeneratorMain.implMethodsByClass` to include metadata-level `contentEquals` fns keyed by `receiverType.className`.
- **Files modified:** WrapperGenerator.scala (ceqJvmNames + hasCeq), GeneratorMain.scala (widened filter), WrapperGeneratorTest.scala (T11 pipeline fixture)
- **Commits:** 4d3b9ed

**2. [Rule 3 - Blocking] runtime/ module has no access to example/src_managed generated relay objects**
- **Found during:** Task 2, first compilation attempt
- **Issue:** Plan skeleton used `import kotlin.interop._uByteArrayOpsInterop.*` but these objects are generated into `example/src_managed`, not available to runtime/test module.
- **Fix:** Rewrote tests to invoke JVM statics directly via reflection, simulating the relay body pattern (same approach as UArrayOperatorTest and ArrowOperatorTest). Tests cover the same null-contract logic with identical assertions.
- **Files modified:** UArrayContentEqualsTest.scala (complete rewrite)
- **Commits:** a9fa269

### Out of Scope Discoveries

None deferred.

## Self-Check: PASSED

All files exist:
- FOUND: plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
- FOUND: plugin/src/main/scala/kotlininterop/GeneratorMain.scala
- FOUND: plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala
- FOUND: runtime/src/test/scala/kotlin/collections/UArrayContentEqualsTest.scala
- FOUND: .planning/phases/31-null-aware-with-args-extensions/31-01-SUMMARY.md

All commits exist:
- FOUND: 4d3b9ed (feat 31-01 WrapperGenerator)
- FOUND: a9fa269 (test 31-01 runtime)
