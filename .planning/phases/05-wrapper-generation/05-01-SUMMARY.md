---
phase: 05-wrapper-generation
plan: "01"
subsystem: wrapper-generation
tags: [opaque-types, inline-classes, code-generation, tdd]
dependency_graph:
  requires: [TypeMapper.toScala, InlineClassInfo, CompileTestHarness]
  provides: [WrapperGenerator.generate, WrapperGenerator.renderTypeAliasFallback, WrapperGenerator.fileNameFor, SkipReason.WrapperCompileFailed]
  affects: [Plan 02 CompileTestHarness integration, Plan 02 GeneratorMain wiring]
tech_stack:
  added: []
  patterns: [string-interpolation-generation, TDD-red-green]
key_files:
  created:
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
    - plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/SkipReason.scala
decisions:
  - "Comment in renderTypeAliasFallback must not contain the word 'opaque' — test asserts absence; changed from 'opaque type compilation failed' to 'wrapper compilation failed'"
  - "Test 6 (SkipReason model) needs explicit type annotation SkipReason.WrapperCompileFailed to access case class fields directly — Scala enum case fields require the specific subtype"
metrics:
  duration_seconds: 116
  completed_date: "2026-04-10"
  tasks_completed: 1
  files_changed: 3
---

# Phase 05 Plan 01: WrapperGenerator Summary

**One-liner:** Opaque type wrapper file generation from InlineClassInfo using TypeMapper.toScala, with type-alias fallback path and WrapperCompileFailed skip reason.

## What Was Built

`WrapperGenerator` object in `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` that produces Scala 3 opaque type wrapper files from `InlineClassInfo` data. Three public methods:

- `generate(inlineClasses: List[InlineClassInfo]): Map[String, String]` — returns fileName -> content map following the SealedClassGenerator contract
- `renderTypeAliasFallback(ic: InlineClassInfo): String` — fallback content without opaque for when wrapper compilation fails (used by Plan 02)
- `fileNameFor(ic: InlineClassInfo): String` — `kotlin_time_Duration_wrapper.scala` naming convention (public for Plan 02 GeneratorMain)

`SkipReason.WrapperCompileFailed(className: String, detail: String)` added to the enum for the Plan 02 two-pass compilation fallback path.

## Generated Output Format

For `InlineClassInfo("kotlin/time/Duration", "rawValue", KotlinType("kotlin/Long"))`:

```
// Auto-generated opaque type wrapper for Kotlin inline class kotlin.time.Duration
package kotlin.time

opaque type Duration = Long
object Duration:
  inline def apply(rawValue: Long): Duration = rawValue
  extension (self: Duration)
    inline def rawValue: Long = self
    def toString: String = self.toString
```

Key design points:
- Uses `TypeMapper.toScala(ic.underlyingType.copy(isNullable = false))` for the underlying type — never hand-written mapping
- Uses `ic.underlyingPropertyName` as method name — rawValue for Duration, data for unsigned types
- String interpolation approach (not scalameta AST) matching SealedClassGenerator pattern

## Tests

7 tests in `WrapperGeneratorTest`, all passing:
1. generate returns one entry per InlineClassInfo (size check)
2. Duration wrapper content (package, opaque type, apply, unwrap)
3. UInt wrapper content (package, opaque type, apply, unwrap)
4. File naming convention (underscored path + _wrapper.scala)
5. Type alias fallback (package, type alias, no "opaque" word)
6. SkipReason.WrapperCompileFailed model (className/detail fields)
7. Generated Duration wrapper compiles via CompileTestHarness (zero failures)

Full suite: 78/78 tests pass.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Comment in renderTypeAliasFallback contained the word "opaque"**
- **Found during:** GREEN phase test run
- **Issue:** The fallback comment said "opaque type compilation failed" which caused Test 5's `assert(!content.contains("opaque"))` to fail
- **Fix:** Changed comment to "wrapper compilation failed" — more accurate anyway since the fallback is for any wrapper failure, not only opaque type failures
- **Files modified:** `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala`
- **Commit:** 2f6a74b

**2. [Rule 1 - Bug] Test 6 typed `reason` as `SkipReason` (base enum type) — fields not accessible**
- **Found during:** GREEN phase first test run
- **Issue:** `val reason = SkipReason.WrapperCompileFailed(...)` inferred type `SkipReason` (enum base type); `.className` and `.detail` are not members of `SkipReason`, only of `SkipReason.WrapperCompileFailed`
- **Fix:** Added explicit type annotation: `val reason: SkipReason.WrapperCompileFailed = ...`
- **Files modified:** `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala`
- **Commit:** 2f6a74b

## Self-Check: PASSED
