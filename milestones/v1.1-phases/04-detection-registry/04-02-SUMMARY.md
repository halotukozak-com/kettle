---
phase: 04-detection-registry
plan: 02
subsystem: detection
tags: [kotlin-metadata, inline-classes, type-mapping, bytecode-verification]

# Dependency graph
requires:
  - phase: 04-01
    provides: InlineClassInfo case class in Model.scala, ScanResult.inlineClasses field, MetadataReader inline class detection
provides:
  - TypeMapper.registerInlineClasses() method and inlineClassScalaNames mutable overlay
  - BytecodeVerifier.registerInlineClasses() method and inlineClassJvmTypes mutable overlay
  - GeneratorMain Step 1.5 wiring inline class registration between metadata scan and bytecode verify
  - Tests proving VER-01 (Duration receiver with JVM long passes verify) and VER-02 (TypeMapper resolves Duration via registry)
affects: [05-compile-test-harness, 06-code-generator]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Mutable overlay map pattern: private val inlineClassJvmTypes/inlineClassScalaNames checked before static map in type resolution"
    - "Pipeline step 1.5: register inline classes between metadata scan (Step 1) and bytecode verify (Step 2)"
    - "TDD: write failing tests first, then implement"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/TypeMapper.scala
    - plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/test/scala/kotlininterop/TypeMapperTest.scala
    - plugin/src/test/scala/kotlininterop/BytecodeVerifierTest.scala

key-decisions:
  - "Mutable overlay map checked first in both TypeMapper.mapClassName and BytecodeVerifier.kotlinTypeToJvm — static maps are fallback, dynamic registry wins"
  - "Duration Scala name stays kotlin.time.Duration in Phase 4 (same as name.replace('/','.')); registry becomes critical in Phase 5 when mapped name changes to opaque wrapper"
  - "Registration gated on inlineClasses.nonEmpty in GeneratorMain to avoid unnecessary calls when no inline classes found"

patterns-established:
  - "Mutable overlay over static map: check inlineClassScalaNames/inlineClassJvmTypes before classNameMap/kotlin/ catchall in all type resolution paths"
  - "Step 1.5 placement in pipeline: always between scanResults consumption and BytecodeVerifier.collectStaticMethods call"

requirements-completed: [VER-01, VER-02]

# Metrics
duration: 3min
completed: 2026-04-10
---

# Phase 4 Plan 02: Detection Registry - Inline Class Registry Wiring Summary

**registerInlineClasses() added to TypeMapper and BytecodeVerifier with mutable overlay maps, wired in GeneratorMain Step 1.5 so Duration extension functions (JVM receiver type long/J) pass bytecode verification**

## Performance

- **Duration:** 3 min
- **Started:** 2026-04-10T12:29:18Z
- **Completed:** 2026-04-10T12:31:57Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments
- Added `TypeMapper.registerInlineClasses()` with `inlineClassScalaNames` mutable overlay checked before static classNameMap in `mapClassName`
- Added `BytecodeVerifier.registerInlineClasses()` with `inlineClassJvmTypes` mutable overlay inserted before `__TP__` and `kotlin/` catchall cases in `kotlinTypeToJvm`
- Wired Step 1.5 in `GeneratorMain.main()` that collects inline classes from scanResults and registers with both TypeMapper and BytecodeVerifier before bytecode verification
- All 71 tests pass (22 TypeMapper + 4 BytecodeVerifier + rest of suite) with zero regression

## Task Commits

Each task was committed atomically:

1. **Task 1 RED: failing tests for TypeMapper/BytecodeVerifier registry** - `51732a3` (test)
2. **Task 1 GREEN: registerInlineClasses in TypeMapper and BytecodeVerifier** - `ffd552a` (feat)
3. **Task 2: wire inline class registration in GeneratorMain pipeline** - `774ac0c` (feat)

_Note: TDD tasks have multiple commits (test RED -> feat GREEN)_

## Files Created/Modified
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` - Added inlineClassScalaNames map, registerInlineClasses(), updated mapClassName to check overlay first
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` - Added inlineClassJvmTypes map, registerInlineClasses(), added inline class case to kotlinTypeToJvm
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` - Added Step 1.5 block extracting inlineClasses and registering with TypeMapper + BytecodeVerifier
- `plugin/src/test/scala/kotlininterop/TypeMapperTest.scala` - Added test "resolves inline class type after registration"
- `plugin/src/test/scala/kotlininterop/BytecodeVerifierTest.scala` - Added test "verify accepts Duration receiver after registerInlineClasses"

## Decisions Made
- Mutable overlay checked first in type resolution so inline class registrations always win over static map entries — future Phase 5 can change mapped names without touching static map
- Duration Scala name stays `kotlin.time.Duration` for now (same as `replace('/','.`)` fallback); registry is established for Phase 5 when it switches to opaque wrapper type
- Registration gated on `inlineClasses.nonEmpty` in GeneratorMain to avoid overhead when no inline classes detected

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None.

## Self-Check: PASSED

All files confirmed present. All 3 commits verified: 51732a3, ffd552a, 774ac0c.

## Next Phase Readiness
- Duration extension functions will now flow through the pipeline: metadata scan detects them, registry registers Duration->J mapping, bytecode verify accepts them
- Phase 5 (CompileTestHarness) can proceed — inline class pipeline infrastructure is complete
- Phase 6 (CodeGenerator) can use registered inline classes to emit opaque type wrappers

---
*Phase: 04-detection-registry*
*Completed: 2026-04-10*
