---
phase: 11-foundation
plan: 03
subsystem: codegen
tags: [scala, kotlin, nullable, extension-methods, TypeMapper]

# Dependency graph
requires:
  - 11-01  # ScalaBuiltinShadow filter must be wired before nullable generation
provides:
  - TypeMapper.toScalaNullable helper (T | Null rendering for receiver positions)
  - Nullable no-arg receiver extension blocks (extension (self: T | Null))
  - NullableReceiver skip inverted: no-arg passes through, args-only still skipped
affects: [12-foundation, 13-foundation, 14-foundation, 15-foundation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "toScalaNullable: renders base Scala type | Null, boxes primitives (Int -> java.lang.Integer | Null)"
    - "renderPackageFile nullable partition: isNullable && parameters.isEmpty routed to separate extension blocks"
    - "NullableReceiver filter inverted: parameters.nonEmpty guard (was parameters.isEmpty)"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/TypeMapper.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/test/scala/kotlininterop/TypeMapperTest.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala

key-decisions:
  - "Generate-both strategy: nullable and non-nullable extensions on the same receiver type coexist in separate blocks; Scala 3 overload resolution handles dispatch (CONTEXT.md decision confirmed — compile-test produced no ambiguity)"
  - "NullableReceiver filter inverted: parameters.isEmpty changed to parameters.nonEmpty — no-arg nullable methods generate; methods with args on nullable receivers still deferred to v3"
  - "toScalaNullable ignores the isNullable flag on the input KotlinType — caller decides when to invoke nullable rendering"

requirements-completed: [NULL-01, NULL-02, NULL-03]

# Metrics
duration: 4min
completed: 2026-04-13
---

# Phase 11 Plan 03: NullableReceiver No-arg Generation Summary

**TypeMapper.toScalaNullable helper added; nullable no-arg receiver extensions now generate as `extension (self: T | Null)` blocks instead of being skipped (~42 fewer NullableReceiver skips)**

## Performance

- **Duration:** ~4 min
- **Started:** 2026-04-13
- **Completed:** 2026-04-13
- **Tasks:** 1 (TDD RED + GREEN commits)
- **Files modified:** 4

## Accomplishments

- `TypeMapper.toScalaNullable(kt: KotlinType): String` added — renders `T | Null`, boxes primitives (`kotlin/Int` → `java.lang.Integer | Null`)
- NullableReceiver filter inverted in CodeGenerator: `parameters.isEmpty` guard changed to `parameters.nonEmpty` — no-arg nullable methods pass through
- `renderPackageFile` partitions `extensions` into `nullableFns` (isNullable && no-arg) and `nonNullableFns`; nullable fns processed in separate extension blocks using `toScalaNullable` as receiver type
- Non-nullable extensions on same receiver type unaffected — both blocks coexist, Scala 3 overload resolution handles dispatch cleanly
- Methods like `isNullOrEmpty`, `isNullOrBlank` now generate as `extension (self: String | Null)` blocks with direct static delegate bodies
- All 143 plugin tests pass; example/compile pre-existing error (kotlin.String.Companion) is unrelated to this change

## Task Commits

1. **Task 1 RED: nullable receiver tests** - `f6f5a26` (test)
2. **Task 1 GREEN: nullable receiver implementation** - `95a415e` (feat)

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` — Added `toScalaNullable` helper with primitive boxing
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — Inverted NullableReceiver filter; added nullable partition + nullable block generation in `renderPackageFile`
- `plugin/src/test/scala/kotlininterop/TypeMapperTest.scala` — 5 tests for `toScalaNullable` (String, Int boxing, Long boxing, custom type, isNullable-flag-ignored)
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — 6 tests: nullable block generation, not-skipped, static delegate body, args-still-skipped, separate blocks, primitive boxing

## Decisions Made

- Generate-both strategy confirmed: nullable and non-nullable extension blocks on same receiver compile without ambiguity; no `NullableShadowsNonNullable` SkipReason needed
- `toScalaNullable` takes raw `KotlinType` (className only used) and always renders nullable — caller decides when to invoke it

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

- example/compile has pre-existing error (`kotlin.String.Companion not found`) that predates this change; confirmed identical error exists on the commit before these changes. Out of scope.

## Next Phase Readiness

- NULL-01..03 requirements complete; ~42 NullableReceiver skips eliminated for no-arg methods
- Nullable-with-args remains deferred to v3 as planned
- Phase 12 (Boxing) and Phase 13 (Facade) can proceed; ScalaBuiltinShadow guard ensures nullable methods don't shadow Scala builtins

## Self-Check: PASSED

- TypeMapper.scala: FOUND
- CodeGenerator.scala: FOUND
- 11-03-SUMMARY.md: FOUND
- f6f5a26 (RED commit): FOUND
- 95a415e (GREEN commit): FOUND

---
*Phase: 11-foundation*
*Completed: 2026-04-13*
