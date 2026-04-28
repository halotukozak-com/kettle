---
phase: 29-wrappergenerator-relay-extension
plan: 01
subsystem: generator
tags: [kotlin-interop, wrapperGenerator, relay, UArray, reflection, inline-class]

requires:
  - phase: 28-code-quality-cleanup
    provides: Stable WrapperGenerator baseline with renderConflictingWrapper and generateConflictingRelays

provides:
  - generateOpaqueOperatorRelays method in WrapperGenerator.scala emitting 4 opaque-receiver relay files
  - Step 7c in GeneratorMain.scala calling the new method and merging output into relayExports
  - 12 unit tests in WrapperGeneratorTest covering all behaviors (positive + negative + edge)
  - 7 integration tests in OperatorRelayPipelineTest asserting OPUARR-01..07 on real 4-jar pipeline

affects:
  - Plan 02 (Arrow -impl extensions — touches same WrapperGenerator.scala but different method)
  - Plan 03 (runtime tests asserting apply/update on UArray)
  - Plan 04 (SkipReductionTest SKIP-08f threshold flip to == 0)

tech-stack:
  added: []
  patterns:
    - "Opaque-receiver relay: separate file per class with _root_-prefixed receiver to bypass conflicting Kotlin classfile loading"
    - "Deterministic output: sort conflictingClassProxyObjects.keys.toList.sorted before iterating"
    - "v2.1 reflection dispatch verbatim: getDeclaredMethods.find(...).get; setAccessible(true); invoke(null, ...)"

key-files:
  created:
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala (generateOpaqueOperatorRelays method added)
  modified:
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala

key-decisions:
  - "Separate file keys (kotlin_interop_uByteArrayOps_relay.scala etc.) instead of appending to existing underlying-type relay files — avoids merge collision and keeps opaque/underlying relay semantics distinct"
  - "Hardcode element-type mapping (UByteArray->UByte/.byteValue() etc.) directly in generateOpaqueOperatorRelays — avoids coupling to castInvoke/primBoxed which operate on different type granularity"
  - "Option.when for opFns.nonEmpty guard — idiomatic per project rules"

patterns-established:
  - "Phase 29 opaque-receiver pattern: _root_.kotlin.UXxxArray receiver in package kotlin.interop to avoid Scala compiler cyclic reference"
  - "OpsInterop object naming: _${lowerName}OpsInterop (e.g. _uByteArrayOpsInterop) matching existing Interop suffix convention"

requirements-completed:
  - OPUARR-01
  - OPUARR-02
  - OPUARR-03
  - OPUARR-04
  - OPUARR-05
  - OPUARR-06
  - OPUARR-07

duration: 5min
completed: 2026-04-28
---

# Phase 29 Plan 01: WrapperGenerator Relay Extension (UArray) Summary

**New `generateOpaqueOperatorRelays` method emits 4 opaque-receiver relay files (8 extensions) for Kotlin UArray get-/set- operator statics using v2.1 `setAccessible(true)` reflection dispatch, wired into GeneratorMain Step 7c**

## Performance

- **Duration:** ~5 min
- **Started:** 2026-04-28T15:49:39Z
- **Completed:** 2026-04-28T15:54:00Z
- **Tasks:** 3 (Task 1: TDD add method, Task 2: wire into GeneratorMain, Task 3: integration tests)
- **Files modified:** 3

## Accomplishments

- Added `generateOpaqueOperatorRelays` (~90 LOC) to `WrapperGenerator.scala` — emits 4 relay files with opaque-receiver `apply`/`update` extensions for UByteArray, UIntArray, ULongArray, UShortArray
- Wired the new method into `GeneratorMain.scala` as Step 7c with correct merge into `relayExports` for auto-import
- 7 integration tests (`OperatorRelayPipelineTest`) assert all 8 mangled JVM names appear in real 4-jar pipeline output
- 12 unit tests added to `WrapperGeneratorTest` covering all 12 specified behaviors including shadow-prevention negative tests

## Task Commits

1. **Task 1: Add generateOpaqueOperatorRelays + 12 unit tests (TDD RED+GREEN)** - `7093993` (feat)
2. **Task 2: Wire into GeneratorMain Step 7c** - `34e92d5` (feat)
3. **Task 3: OperatorRelayPipelineTest integration tests** - `d5b74b9` (test)

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — new `generateOpaqueOperatorRelays` method (~90 LOC added after `generateConflictingRelays`)
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — Step 7c block (17 LOC added), relayExports merge (1 LOC changed)
- `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` — 12 unit tests + `OperatorRelayPipelineTest` class with 7 integration tests (~220 LOC added)

## Generated Relay File Keys Produced by 4-jar Pipeline

```
kotlin_interop_uByteArrayOps_relay.scala
kotlin_interop_uIntArrayOps_relay.scala
kotlin_interop_uLongArrayOps_relay.scala
kotlin_interop_uShortArrayOps_relay.scala
```

Each file declares `object _${lowerName}OpsInterop` in `package kotlin.interop` with a `lazy val _cls` and an `extension (self: _root_.kotlin.UXxxArray)` block containing `apply` and `update` methods.

## Decisions Made

- Separate file keys per class rather than appending to existing underlying-type relay — avoids confusion between `Array[Byte]` relay and `UByteArray` relay, enables independent mutation
- Hardcoded element-type table inside the new method to avoid coupling with `castInvoke`/`primBoxed` — these helpers work at `kotlin/UByte` className granularity but the new method iterates at `kotlin/UByteArray` class level

## Deviations from Plan

None — plan executed exactly as written. All 12 acceptance criteria from Task 1, all 5 from Task 2, and all 6 from Task 3 verified before committing.

## Issues Encountered

None.

## Next Phase Readiness

- **Plan 02 (Arrow -impl extensions):** WrapperGenerator is stable; Plan 02 adds `apply`/`update` to `renderWrapper` for NEL/Cache classes — touches different method in the same file, safe to execute
- **Plan 03 (runtime tests):** 4 UArray opaque-receiver relay files are now generated by the pipeline; Plan 03 can write runtime munit tests asserting `arr(0)` and `arr(0) = v` compile and return correct values
- **Plan 04 (SkipReductionTest gate):** The 8 UArray OperatorName cases are now handled by the new relay path; Plan 04 should flip SKIP-08f threshold from `<= 13` to `== 0` after Plan 02 also ships its 5 Arrow cases

## Hand-off Notes

**For Plan 03 (runtime tests):**
The generated files live in `kotlin.interop` package. Runtime tests should import `kotlin.interop._uByteArrayOpsInterop.*` (or `kotlin.interop.all.*`) and then construct a `UByteArray(Array[Byte](...))` and call `arr(0)` / `arr(0) = 42.toByte`. The reflection dispatch works on the underlying `Array[Byte]` which `self.asInstanceOf[AnyRef]` correctly provides.

**For Plan 04 (SkipReductionTest gate):**
After Plan 02 ships the 5 Arrow OperatorName cases, all 13 OperatorName avoidable skips will be resolved. The SKIP-08f threshold can be flipped to `== 0` atomically. The `PostPhaseAvoidableThreshold` should drop from 41 to 28 (41 - 13 = 28, +5 tolerance).

---
*Phase: 29-wrappergenerator-relay-extension*
*Completed: 2026-04-28*
