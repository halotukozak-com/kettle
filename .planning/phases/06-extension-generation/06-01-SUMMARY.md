---
phase: 06-extension-generation
plan: "01"
subsystem: code-generation
tags: [inline-classes, metadata-reader, code-generator, kotlin-interop, tdd]
dependency_graph:
  requires: [05-inline-wrappers/05.1-05-PLAN, 04-detection-registry/04-02-PLAN]
  provides: [inline-class-member-function-extraction, impl-body-generation, hash-mangled-skip]
  affects: [GeneratorMain, CompileTestHarness, BytecodeVerifier]
tech_stack:
  added: []
  patterns:
    - JvmExtensionsKt.getSignature(fn).getName for JVM method name extraction from KmFunction
    - _root_ prefix for static dispatch bypassing opaque type companion name collision
    - isImplMethod guard (endsWith -impl AND containingClass == receiverType.className)
    - mutable.ListBuffer for arg accumulation in buildMethodDef
key_files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/MetadataReader.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/main/scala/kotlininterop/TypeMapper.scala
    - plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala
decisions:
  - JvmExtensionsKt.getSignature(fn).nn.getName.nn used to get JVM names from KmFunction; wrapped in NonFatal try-catch for robustness
  - isImplMethod guard checks both endsWith(-impl) AND containingClass == receiverType.className to avoid false positives on regular extensions
  - _root_ prefix bypasses Scala opaque type companion so Duration refers to Java class not Scala wrapper
  - -impl suffix stripped from Scala method name so users see def toIsoString not def toIsoString-impl
  - Protocol methods (toString-impl, hashCode-impl, etc.) excluded in MetadataReader not CodeGenerator to keep skip tracking clean
  - Hash-mangled methods (plus-LRDsOJo) excluded in CodeGenerator trackFilter with InlineClassMangledMethod SkipReason for proper audit trail
  - TypeMapper.isInlineClass() added as public helper for inline class param unwrapping check
  - else branch uses curly brace block {..} to wrap the existing multi-val non-impl path in buildMethodDef (no local returns, project convention)
metrics:
  duration_seconds: 273
  completed_date: "2026-04-10"
  tasks_completed: 2
  files_modified: 5
  tests_added: 7
  all_tests_pass: true
  total_tests: 93
---

# Phase 6 Plan 01: Inline Class Member Function Extraction and -impl Body Generation Summary

Extracted Duration member functions from Kotlin metadata via `kmClass.getFunctions()` and generated `_root_.kotlin.time.Duration.\`toIsoString-impl\`(self.rawValue)` static dispatch bodies, with hash-mangled operator variants tracked as `InlineClassMangledMethod` skip reasons.

## Tasks Completed

| Task | Description | Commit | Key Files |
|------|-------------|--------|-----------|
| 1 | MetadataReader reads inline class member functions | 5150fa8 | MetadataReader.scala, MetadataReaderTest.scala |
| 2 | CodeGenerator -impl body generation and hash-mangled skip | 124ec56 | CodeGenerator.scala, TypeMapper.scala, CodeGeneratorTest.scala |

## What Was Built

### Task 1: MetadataReader Member Function Extraction

Modified the `KotlinClassMetadata.Class` branch in `MetadataReader.extractAll` to read member functions from `kmClass.getFunctions()`. For each public function:

- Gets JVM name via `JvmExtensionsKt.getSignature(fn).nn.getName.nn`
- Skips protocol methods: `toString-impl`, `hashCode-impl`, `equals-impl`, `compareTo-impl`, `constructor-impl`, `box-impl`, `unbox-impl`, `equals-impl0`
- Emits `KotlinExtensionFunction` with `containingClass = className`, `facadeClass = None`, `receiverType = KotlinType(className)`
- Hash-mangled methods (e.g. `plus-LRDsOJo`) pass through; filtering is deferred to CodeGenerator

### Task 2: CodeGenerator -impl Body Generation

**Hash-mangled skip filter** added to `generateFilesFull` pipeline:
- Detects methods where `name.contains("-") && !name.endsWith("-impl")` AND `containingClass == receiverType.className`
- Tracks as `SkipReason.InlineClassMangledMethod(className, methodName)`

**-impl body generation** in `buildMethodDef`:
- `isImplMethod = fn.name.endsWith("-impl") && fn.containingClass == fn.receiverType.className`
- Scala method name: `fn.name.stripSuffix("-impl")` (user sees `def toIsoString`)
- Body: `_root_.kotlin.time.Duration.\`toIsoString-impl\`(self.rawValue)` — `_root_` prefix bypasses Scala opaque type companion
- Params: non-inline-class params passed as-is; inline class params unwrapped with `.rawValue`

**TypeMapper.isInlineClass()** added as public helper for the param unwrap check.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] JvmExtensionsKt.getSignature returns JvmMethodSignature, not String**
- **Found during:** Task 1 GREEN phase (compile error)
- **Issue:** Plan specified `Option(JvmExtensionsKt.getSignature(fn)).map(_.nn)` but `.nn` on `JvmMethodSignature?` gives a `JvmMethodSignature`, not `String`. `filterNot(inlineClassProtocolMethods.contains)` expected `String`.
- **Fix:** Changed to `Option(JvmExtensionsKt.getSignature(fn)).map(_.nn.getName.nn)` with explicit `Option[String]` type annotation
- **Files modified:** MetadataReader.scala
- **Commit:** 5150fa8

**2. [Rule 1 - Bug] `else` branch after multi-statement `if` requires block syntax**
- **Found during:** Task 2 GREEN phase (compile error)
- **Issue:** In Scala 3 optional-braces style, `else` followed immediately by `val` declaration fails: "expression expected but val found"
- **Fix:** Wrapped the else branch with curly braces `else { ... }` to make it a block, closing at end of method
- **Files modified:** CodeGenerator.scala
- **Commit:** 124ec56

## Verification Results

```
sbt "plugin/test"
Passed: Total 93, Failed 0, Errors 0, Passed 93
```

New tests added (7 total):
- MetadataReaderTest: `scanJarFull extracts Duration member functions with JVM names`
- MetadataReaderTest: `scanJarFull excludes protocol methods from inline class member extraction`
- MetadataReaderTest: `scanJarFull includes hash-mangled Duration methods (filtering deferred to CodeGenerator)`
- CodeGeneratorTest: `skips hash-mangled inline class methods with InlineClassMangledMethod (Phase 6)`
- CodeGeneratorTest: `generates -impl body for inline class member function (Phase 6)`
- CodeGeneratorTest: `generates -impl body with parameters for inline class member function (Phase 6)`

## Self-Check: PASSED

- SUMMARY.md: FOUND
- Commit 5150fa8 (Task 1): FOUND
- Commit 124ec56 (Task 2): FOUND
- Total plugin tests: 93 passed, 0 failed
