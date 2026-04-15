---
phase: 13-facade-closure-detection-wiring
plan: 01
subsystem: plugin
tags: [facade-closure, skip-reason, code-generator, tests]
dependency_graph:
  requires: [12-01]
  provides: [FAC-01, FAC-02, FAC-03, FAC-04]
  affects: [CodeGenerator, SkipReason, missingJvmClassReason]
tech_stack:
  added: []
  patterns: [map-driven-config, emit-where-you-drop, inherent-vs-avoidable]
key_files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/SkipReason.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/test/scala/kotlininterop/SkipReportTest.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala
decisions:
  - "Sequences maxWith/minWith removed from missingJvmClassMethods — javap probe confirmed JVM static maxWith/minWith exist directly in SequencesKt___SequencesJvmKt; they pass through BytecodeVerifier without wrapper generation"
  - "Collections maxWith/minWith classified as FacadeReplacedByOrNull — the comment 'replaced by maxWithOrNull in Kotlin 1.7+' confirms deprecation intent; reclassified as inherent"
  - "ArraysJvmKt max/min classified as DeprecatedRemoved with replacement hint maxOrNull/minOrNull"
  - "CollectionsJvmKt maxWithOrNull/minWithOrNull classified as DeprecatedRemoved (no replacement)"
  - "find/findLast removed from missingJvmClassMethods — they now flow to BytecodeVerifier and generate via adaptFunctionArg"
  - "missingJvmClassReason consults maps in priority order: skipContainingClasses → deprecatedRemovedMethods → facadeReplacedByOrNull → missingJvmClassMethods"
metrics:
  duration: "10 minutes"
  completed_date: "2026-04-15"
  tasks_completed: 2
  files_modified: 5
  new_tests: 17
---

# Phase 13 Plan 01: Facade Closure — DeprecatedRemoved + FacadeReplacedByOrNull + find/findLast + maxWith/minWith reclassification

**One-liner:** Two new inherent SkipReason cases (DeprecatedRemoved, FacadeReplacedByOrNull) reduce MissingFacadeMethod avoidable count by reclassifying ~8 entries and unblocking find/findLast via adaptFunctionArg.

## What Was Built

### Task 1: SkipReason enum + CodeGenerator maps + missingJvmClassReason rewire

**SkipReason.scala** — Two new inherent enum cases:
- `DeprecatedRemoved(containingClass, methodName, sinceVersion, replacement: Option[String])` — for methods deprecated and removed from the JVM facade
- `FacadeReplacedByOrNull(containingClass, methodName, replacement)` — for methods replaced by *OrNull when that *OrNull is also absent
- Both have `isAvoidable = false`
- Both have `exampleName` branches: `"max (Kotlin 1.7 -> maxOrNull)"` and `"maxWith -> maxWithOrNull"`

**CodeGenerator.scala** — New static maps and rewired `missingJvmClassReason`:
- `DeprecatedRemovalInfo(since, replacement)` case class
- `deprecatedRemovedMethods` map: ArraysJvmKt max/min + CollectionsJvmKt maxWithOrNull/minWithOrNull
- `facadeReplacedByOrNull` map: CollectionsJvmKt maxWith/minWith
- `missingJvmClassMethods` reduced to 3 entries (inputStream, zip, zipWithNext)
- `missingJvmClassReason` checks all four maps in priority order

**Probe finding:** javap on Kotlin 2.2.10 kotlin-stdlib confirmed that `SequencesKt___SequencesJvmKt` has `maxWith`/`minWith` as direct static methods (JVM bytecode unchanged from Kotlin 1.x ABI). The comment "not present in SequencesJvmKt" was outdated. These entries were simply removed from `missingJvmClassMethods` — BytecodeVerifier handles them naturally.

### Task 2: 17 new tests across 3 test files

**SkipReportTest.scala** (8 new):
- FAC-04: isAvoidable inherent list updated with both new cases
- FAC-03: DeprecatedRemoved fields, isAvoidable, exampleName (with/without replacement), report section placement
- FAC-02: FacadeReplacedByOrNull isAvoidable, exampleName, report section placement

**CodeGeneratorTest.scala** (5 new):
- FAC-01: find/findLast not in MissingFacadeMethod skips (full pipeline)
- FAC-02: CollectionsJvmKt maxWith/minWith classified as FacadeReplacedByOrNull

**SkipReportIntegrationTest.scala** (5 new):
- FAC-01: MissingFacadeMethod count for find/findLast = 0 (real stdlib)
- FAC-03: DeprecatedRemoved in real skip report (inherent section)
- FAC-02: FacadeReplacedByOrNull in real skip report
- FAC-04: MissingFacadeMethod avoidable count < 5 (regression gate)
- FAC-03: map consultation order (DeprecatedRemoved before MissingFacadeMethod)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Sequences maxWith/minWith comment was outdated**
- **Found during:** Task 1 javap probe
- **Issue:** Plan's missingJvmClassMethods comment said "not present in SequencesJvmKt" but javap confirmed `maxWith`/`minWith` DO exist as static methods in `SequencesKt___SequencesJvmKt`
- **Fix:** Simply removed from `missingJvmClassMethods`; they now flow through BytecodeVerifier directly. No thin wrapper needed. Simpler outcome than the plan anticipated.
- **Files modified:** CodeGenerator.scala
- **Commit:** a61d60d

**2. [Rule 3 - Blocker] MetadataReader.ScanResult type not nested under MetadataReader**
- **Found during:** Task 2 test compilation
- **Issue:** Test used `MetadataReader.ScanResult` but `ScanResult` is a top-level case class in the `kotlininterop` package
- **Fix:** Changed to just `ScanResult`
- **Files modified:** CodeGeneratorTest.scala
- **Commit:** 8fa2f67

## Commits

| Hash | Message |
|------|---------|
| a61d60d | feat(13-01): add DeprecatedRemoved + FacadeReplacedByOrNull SkipReasons; reclassify facade entries |
| 8fa2f67 | test(13-01): add 17 tests for FAC-01..FAC-04 facade closure coverage |

## Verification Results

- All 162 tests pass (145 pre-existing + 17 new)
- `example/compile` has exactly 1 error (pre-existing `kotlin.String.Companion` — expected)
- SkipReason.scala: `case DeprecatedRemoved` present, `case FacadeReplacedByOrNull` present
- CodeGenerator.scala: `deprecatedRemovedMethods` map present, `facadeReplacedByOrNull` map present
- `missingJvmClassMethods` has 3 entries (inputStream, zip, zipWithNext)
- Integration test gate FAC-04 passes: MissingFacadeMethod avoidable < 5
