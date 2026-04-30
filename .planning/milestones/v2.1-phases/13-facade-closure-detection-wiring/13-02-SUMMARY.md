---
phase: 13-facade-closure-detection-wiring
plan: 02
subsystem: plugin
tags: [detection-wiring, overload-conflict, primitive-array-ambiguity, bytecode-verifier, skip-report, tests]
dependency_graph:
  requires: [13-01]
  provides: [DET-01, DET-02, DET-03]
  affects: [CodeGenerator, BytecodeVerifier, SkipReason, GeneratorMain, skip-report]
tech_stack:
  added: []
  patterns: [volatile-tracking-var, emit-where-you-drop, buffer-threading]
key_files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/SkipReason.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala
    - plugin/src/test/scala/kotlininterop/BytecodeVerifierTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala
decisions:
  - "dedup buffer threaded through renderPackageFile + buildExtensionBlock via default parameter; avoids tuple-return refactor"
  - "lastSkippedMethods snapshot moved AFTER renderPackageFile call so dedup OverloadConflicts are captured"
  - "primitiveArrayClassNames is a private val Set on BytecodeVerifier object for easy future extension"
  - "PrimitiveArrayAmbiguity isAvoidable changed to false — inherent collision between JVM primitive/boxed representations"
metrics:
  duration: "8 minutes"
  completed_date: "2026-04-15"
  tasks_completed: 2
  files_modified: 8
  new_tests: 14
---

# Phase 13 Plan 02: Detection Wiring — OverloadConflict + PrimitiveArrayAmbiguity

**One-liner:** OverloadConflict emitted from CodeGenerator.dedup (via threaded skippedMethods buffer) and PrimitiveArrayAmbiguity/OverloadConflict emitted from BytecodeVerifier.verify (via lastAmbiguousSkips volatile), with skip report integration and 14 new tests.

## What Was Built

### Task 1: Wire emission for OverloadConflict + PrimitiveArrayAmbiguity

**SkipReason.scala:**
- `case _: PrimitiveArrayAmbiguity => false` — changed from `true` (inherent: JVM primitive/boxed representation collision cannot be resolved at the extension layer)
- OverloadConflict stays `isAvoidable = true` (targets for future elimination)

**CodeGenerator.scala:**
- `dedup` signature extended with `skippedMethods: mutable.ListBuffer[...]` parameter (default empty)
- When a function's dedup key is already seen, appends `SkipReason.OverloadConflict(fn.name)` to buffer
- `renderPackageFile` accepts the same buffer parameter (default empty), passed to all 3 `dedup` call sites
- `buildExtensionBlock` also accepts buffer parameter (default empty), passed to the generic-fn `dedup` call
- `lastSkippedMethods = skippedMethods.toList` moved to AFTER `renderPackageFile` returns, ensuring dedup-emitted OverloadConflicts are included in the snapshot

**BytecodeVerifier.scala:**
- `@volatile var lastAmbiguousSkips: List[(KotlinExtensionFunction, SkipReason)] = Nil` added
- `private val primitiveArrayClassNames` Set of 8 Kotlin primitive array class names
- `verify` method: when `ambiguous == true`, determines reason (PrimitiveArrayAmbiguity for primitive array receivers, OverloadConflict otherwise), appends to local `ambiguousSkips` buffer, sets `lastAmbiguousSkips = ambiguousSkips.toList` before returning

**GeneratorMain.scala:**
- `allSkips` now merges `BytecodeVerifier.lastAmbiguousSkips.map(_._2)` between CodeGenerator skips and compileTestSkips

### Task 2: 14 new tests covering DET-01 through DET-03

**CodeGeneratorTest.scala (4 DET-01 tests):**
- 2 same-signature functions → exactly 1 OverloadConflict
- 3 same-signature functions → exactly 2 OverloadConflicts (n-1)
- distinct signatures → 0 OverloadConflicts
- first-seen: the dropped (second) function is recorded in the skip tuple

**BytecodeVerifierTest.scala (4 DET-02 tests):**
- `kotlin/IntArray` receiver + ambiguous statics → PrimitiveArrayAmbiguity emitted
- `kotlin/String` receiver + ambiguous statics → OverloadConflict emitted (not PAA)
- single non-ambiguous static → empty lastAmbiguousSkips
- two ambiguous functions → buffer accumulates 2 entries

**SkipReportTest.scala (4 DET-03 tests + updated isAvoidable tests):**
- OverloadConflict appears in AVOIDABLE section
- PrimitiveArrayAmbiguity appears in INHERENT section (validates isAvoidable=false)
- Count rendering: "OverloadConflict: 3", "PrimitiveArrayAmbiguity: 2"
- Zero count: neither category appears in report
- Updated `isAvoidable returns true for avoidable categories`: removed PrimitiveArrayAmbiguity
- Updated `isAvoidable returns false for inherent categories`: added PrimitiveArrayAmbiguity

**SkipReportIntegrationTest.scala (2 DET integration tests):**
- DET-01: OverloadConflict count > 0 on real kotlin-stdlib (dedup wiring verified)
- DET-02/03: full pipeline skip report includes OverloadConflict; PrimitiveArrayAmbiguity conditional

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] lastSkippedMethods captured before renderPackageFile**
- **Found during:** Task 1 implementation
- **Issue:** `lastSkippedMethods = skippedMethods.toList` was on line 200, before `renderPackageFile` is called (line 228+). Any OverloadConflicts emitted by `dedup` inside `renderPackageFile` would be missed.
- **Fix:** Moved snapshot to after the `allPackages.map { ... }` result is computed; introduced `val result = ...` to enable the late snapshot.
- **Files modified:** CodeGenerator.scala
- **Commit:** 1c6300c

**2. [Rule 3 - Blocker] Third dedup call site in buildExtensionBlock (not renderPackageFile)**
- **Found during:** Task 1, first compile attempt
- **Issue:** There are 3 `dedup` call sites: 2 in `renderPackageFile` and 1 in `buildExtensionBlock`. `buildExtensionBlock` is a separate private method and had no access to `skippedMethods`.
- **Fix:** Added `skippedMethods` parameter with default empty buffer to `buildExtensionBlock`; updated the call site in `renderPackageFile` to pass the buffer.
- **Files modified:** CodeGenerator.scala
- **Commit:** 1c6300c

## Verification Results

```
sbt plugin/test
Passed: Total 176, Failed 0, Errors 0, Passed 176

sbt example/compile
1 pre-existing error (kotlin.String.Companion — expected, documented in 13-01-SUMMARY.md)
No new compilation errors
```

- `grep "OverloadConflict" CodeGenerator.scala` → emitted in dedup
- `grep "lastAmbiguousSkips" BytecodeVerifier.scala` → volatile var + assignment
- `grep "PrimitiveArrayAmbiguity" BytecodeVerifier.scala` → emitted in verify
- `grep "lastAmbiguousSkips" GeneratorMain.scala` → merged into allSkips
- `grep "PrimitiveArrayAmbiguity.*=> false" SkipReason.scala` → inherent confirmed

## Commits

| Hash | Message |
|------|---------|
| 1c6300c | feat(13-02): wire OverloadConflict + PrimitiveArrayAmbiguity emission |
| 6f6254b | test(13-02): add 14 tests covering DET-01, DET-02, DET-03 wiring |
