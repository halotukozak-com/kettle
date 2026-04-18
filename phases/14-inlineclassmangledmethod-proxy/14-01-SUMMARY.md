---
phase: 14-inlineclassmangledmethod-proxy
plan: 01
subsystem: code-generation
tags: [inline-class, mangled-methods, reflection-proxy, UInt, Duration, relay]
dependency-graph:
  requires: []
  provides: [mangled-operator-relay, setAccessible-reflection, inline-class-proxy-coverage]
  affects: [skip-report, example-tests, relay-generation]
tech-stack:
  added: []
  patterns:
    - setAccessible(true) in relay reflection calls — required for private static JVM methods
    - UShort/UByte relay disambiguation via explicit _uShortInterop.method(a)(b) curried call
    - Star-projection receiver rendering fix (Collection<*> → java.util.Collection[?])
key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala
    - example/src/test/scala/KotlinMangledOperatorsTest.scala
decisions:
  - Use setAccessible(true) in relay reflection calls — Kotlin inline class operators are private static on JVM
  - Only emit mangled operator relays for unique underlying scalar types (Int, Byte, Short) — Long shared by ULong+Duration creates export conflict
  - Exclude known conflicting method names (floorDiv, rotateLeft, etc.) already in kotlin._ktInterop.*
  - UShort/UByte operators require explicit relay object call due to Scala 3 numeric widening ambiguity
  - kotlin/String.Companion added to unsupportedReceiverTypes — kotlin.String not addressable in Scala 3
metrics:
  duration: ~3 hours (multi-session)
  completed: 2026-04-18
  tasks-completed: 2
  files-changed: 7
  tests-added: 32
---

# Phase 14 Plan 01: Inline Class Mangled Method Proxy Summary

Emits reflection proxies with `setAccessible(true)` for hash-mangled Kotlin inline class operators (e.g. `plus-LRDsOJo`, `compareTo-7apg3OU`) in relay files; `InlineClassMangledMethod` avoidable skip count drops to 0; 32 new runtime tests across UInt, UByte, UShort, ULong, Duration.

## Tasks Completed

| Task | Description | Commit |
|------|-------------|--------|
| RED | Add failing tests for mangled operator proxy generation | 6071ae9 |
| GREEN | Widen predicate, emit proxies, fix relay invocation, fix compiler blockers | e356cc7 |

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Private static method access without setAccessible**
- **Found during:** Task 2 (GREEN) — all UShort/UByte/ULong relay methods threw `IllegalAccessException`
- **Issue:** `WrapperGenerator.renderConflictingRelay` generated `Method.invoke(null, ...)` without `setAccessible(true)`. Kotlin inline class members are `private static final` on JVM — `invoke()` always throws for them.
- **Fix:** Changed both the `-impl` path (line ~289) and mangled operator path (line ~338) to use block pattern: `{ val _m = _cls.getDeclaredMethods.find(...).get; _m.setAccessible(true); _m.invoke(null, args) }`
- **Files modified:** `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala`
- **Commit:** e356cc7

**2. [Rule 1 - Bug] Star-projection receiver renders as raw type (java.util.Collection without [?])**
- **Found during:** Task 2 — `example/compile` failed with `Missing type parameter for java.util.Collection`
- **Issue:** `buildExtensionBlock` extracted type params from `fns.headOption` receiver, but star-projection args (`argType = None`) don't have `__TP__`-prefixed names, so `receiverTpNames` was empty. The resulting block header omitted the type arg.
- **Fix:** When `receiverTpNames` is empty but the first function's receiver has arguments (star projections), use `TypeMapper.toScala(fn.receiverType)` for the full receiver including `[?]`.
- **Files modified:** `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`
- **Commit:** e356cc7

**3. [Rule 2 - Missing filter] kotlin/String.Companion produces unresolvable Scala type**
- **Found during:** Task 2 — `example/compile` failed with `value String is not a member of kotlin`
- **Issue:** `kotlin.String` is not a valid Scala 3 type identifier (maps to `java.lang.String` at JVM level). Extensions on `kotlin/String.Companion` produced `extension (self: kotlin.String.Companion)` which Scala 3 cannot resolve.
- **Fix:** Added `"kotlin/String.Companion"` to `unsupportedReceiverTypes` in CodeGenerator.
- **Files modified:** `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`
- **Commit:** e356cc7

**4. [Rule 1 - Bug] SkipReportIntegrationTest order-dependent state**
- **Found during:** Task 2 — after deleting debug test, `SkipReportIntegrationTest` started failing with 194 avoidable InlineClassMangledMethod skips
- **Issue:** Two standalone tests called `CodeGenerator.generateFilesFull` without first calling `WrapperGenerator.generate`. `WrapperGenerator.conflictingClassProxyObjects` (mutable global) was empty → all mangled methods classified as avoidable.
- **Fix:** Both tests now delegate to `fullPipelineSkipped` lazy val which runs the full pipeline in correct order.
- **Files modified:** `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala`
- **Commit:** e356cc7

### Architecture Note: UShort/UByte Operator Ambiguity

Calling `a.times(b)` with `a: Short` and `b: Short` is ambiguous because Scala 3 applies numeric widening to extension receiver matching — `times(self: Int)(other: Short)` from UInt relay also matches. Tests use explicit `_uShortInterop.times(a)(b)` curried call syntax to bypass this. This is expected behavior — the relay exports are correct; the ambiguity is a Scala 3 overload resolution characteristic with numeric widening.

### Architecture Note: ULong/Duration Long Receiver Conflict

ULong and Duration both use `Long` as their underlying type. Adding mangled operators to both relay files would create export conflicts in `kotlin_interop_all.scala`. Solution: only emit mangled operator relays for classes with UNIQUE underlying scalar types (`Set("Int", "Byte", "Short")`). ULong/Duration retain only `-impl` method relays.

## Test Results

- Plugin tests: 192/192 passed
- Example tests: 578/578 passed (up from 538 — 40 new tests added)
- KotlinMangledOperatorsTest: 32/32 passed
- InlineClassMangledMethod avoidable skip count: 0 (was ~238)

## Self-Check: PASSED
- e356cc7 exists in git log
- 6071ae9 exists in git log
- All 7 modified files verified modified
- plugin/test: 192/192
- example/test: 578/578
