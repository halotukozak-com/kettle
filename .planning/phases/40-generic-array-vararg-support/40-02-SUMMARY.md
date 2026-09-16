---
phase: 40-generic-array-vararg-support
plan: 02
subsystem: type-mapping
tags: [kotlin, scala3, tasty, generics, arrays, jvm-descriptors]

# Dependency graph
requires:
  - phase: 40-generic-array-vararg-support (plan 40-01)
    provides: >-
      the varargFixture infrastructure and 40-SPIKE-FINDINGS.md's VERDICT-C confirmation that the
      kotlin.Array<T> -> scala.Array[T] mapping fix (this plan) is real and independently useful
      regardless of the vararg-pickling approach's own re-scope
provides:
  - "Generic kotlin.Array<T> is representable at ANY position (parameter, return, field, type argument), mapping to scala.Array[<recursively-mapped element>]"
  - "A malformed kotlin.Array reference (any arity other than exactly one type argument) is refused with a located diagnostic naming kotlin.Array, never silently mis-mapped"
  - "The existing JvmDescriptors/JvmErasure Array-erasure special case, previously dead code for this shape, now actually fires for generic-element Array<T> (e.g. javap-measured [Lkotlin/Pair; for http4k's routes(vararg Pair<Method, HttpHandler>))"
affects: [40-03, 40-04, 40-05, 40-06, 40-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "GENERIC_ARRAY branch pattern: a private const dotted-name key, a toScala3 when-branch placed after every fixed-table lookup (primitive arrays, BUILTINS), and matching arity guards in both unrepresentableConstruct/unrepresentableReason -- mirrors the existing PRIMITIVE_ARRAY_ELEMENTS shape but computes its Scala3TypeRef.array element recursively instead of a table lookup"
    - "Reuse an existing, otherwise-unused UnsupportedConstruct enum entry (APPLIED_GENERIC_TYPE) for a new refusal category rather than adding a new enum row -- same retained-but-unused convention UnsupportedFeature.kt already documents"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt

key-decisions:
  - "The descriptor-erasure test (Task 1 test 3) was placed in kettle-tasty-emitter's JvmDescriptorsTest.kt, not kettle-mapper's own test source set -- kettle-mapper/build.gradle.kts declares only api(project(\":kettle-model\")) with no dependency on kettle-tasty-emitter, and the plan explicitly forbade adding a new inter-module dependency for a test."
  - "Chose UnsupportedConstruct.APPLIED_GENERIC_TYPE (an existing, previously-unused enum entry: \"applied generic type\", tracked as \"v1 representability limit\") for the new kotlin.Array arity-guard category, rather than adding a new enum row -- matches the plan's own instruction to reuse an existing entry unless a test demands a new one, and matches UnsupportedFeature.kt's own documented retained-but-unused convention (the same pattern ENCLOSING_CLASS_TYPE_PARAM_BOUND already follows)."

patterns-established:
  - "GENERIC_ARRAY branch pattern (see tech-stack.patterns above)"

requirements-completed: []

# Metrics
duration: 6min
completed: 2026-09-16
---

# Phase 40 Plan 02: Generic-Array Vararg Support Summary

**Generic `kotlin.Array<T>` now maps to `scala.Array[<recursively-mapped element>]` at every position, closing the same `TYPEREF`-to-an-unresolvable-`kotlin.Array`-class defect class the primitive-array and `FunctionN` fixes already closed, with malformed arities refused via a located diagnostic instead of silently mis-mapped.**

## Performance

- **Duration:** 6 min
- **Started:** 2026-09-16T15:07:16+02:00 (first commit of this plan's session)
- **Completed:** 2026-09-16T15:13:11+02:00
- **Tasks:** 2 completed
- **Files modified:** 3

## Accomplishments
- `KTypeRef("kotlin","Array",[T]).toScala3()` now returns `Scala3TypeRef("scala","Array",[T.toScala3()])`, at any position — parameter, return, field, or nested type argument — not just the eight fixed `*Array` primitive specializations that already worked.
- A `kotlin.Array` reference with zero, two, or more type arguments is refused via `unrepresentableReason`/`unrepresentableConstruct`, with a diagnostic naming `kotlin.Array` explicitly, rather than crashing `mappedArguments.single()` or silently emitting a wrong shape.
- `JvmDescriptors.descriptorOf`/`JvmErasure.descriptorOf` — both already correct for `scala.Array[T]`, previously unreachable for a generic-element array — now actually erase real shapes like `Array<Pair<Method, HttpHandler>>` to the exact `javap`-measured `[Lkotlin/Pair;` descriptor, confirmed by a dedicated test built directly against real http4k-core's own `routes(vararg Pair<Method, HttpHandler>)` shape.
- The obsolete negative pinning test (`generic kotlin Array is deliberately NOT primitive-array-mapped`) and its now-false `PRIMITIVE_ARRAY_ELEMENTS` KDoc justification are both gone, replaced by positive coverage.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED — replace the negative pinning test with the positive contract** - `556c524d` (test)
2. **Task 2: GREEN — add the generalized kotlin.Array branch and its arity guard** - `6fbb2acc` (feat)

**Plan metadata:** (this commit, following)

_Note: this plan's two tasks were each single-commit TDD steps (RED then GREEN); no separate REFACTOR commit was needed._

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — added `GENERIC_ARRAY` const, the `toScala3` branch mapping `kotlin.Array<T>` to `Scala3TypeRef.array(mappedArguments.single())`, matching arity guards in `unrepresentableConstruct`/`unrepresentableReason`, and replaced `PRIMITIVE_ARRAY_ELEMENTS`'s obsolete "WHY GENERIC kotlin.Array<T> IS DELIBERATELY NOT HERE" KDoc paragraph with a one-sentence pointer to the new branch.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` — deleted the obsolete pinning test and its `threeReasons` local; added four tests covering the positive mapping (plain element, parametrized element), the arity-guard refusal (0 args, 2 args), and the unrepresentable-element-stays-refused case.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt` — added one test asserting the exact `[Ljava/lang/String;` and `[Lkotlin/Pair;` descriptor erasures for `scala.Array[T]` with a non-primitive element (placed here, not in `kettle-mapper`, since that module has no dependency on `kettle-tasty-emitter`).

## Decisions Made
- Descriptor-erasure test placed in `kettle-tasty-emitter`'s own test source set rather than adding a new inter-module test dependency — see key-decisions above.
- Reused the existing, previously-unused `UnsupportedConstruct.APPLIED_GENERIC_TYPE` enum entry for the new arity-guard refusal category instead of adding a new enum row — see key-decisions above.

## Deviations from Plan

None — plan executed exactly as written. Both tasks followed their `<action>` sections directly; no auto-fixes, no blocking issues, no architectural questions. The targeted RED run (Task 1) failed 3 of 5 new tests for the expected reason (the two arity-guard tests and the two positive-mapping tests — the fifth, the unrepresentable-element test, already passed pre-fix since the pre-existing recursive `unrepresentableReason` check covers any container's type arguments regardless of the container's own `dottedName`, which is expected, not a deviation). The full `:kettle-mapper:test :kettle-tasty-emitter:test` GREEN run (Task 2) found zero collateral test-expectation changes needed — no other test's `skipped`/`mapperUnsupported` set shrank, so no additional test updates were required beyond the plan's own two files.

## Issues Encountered
None.

## User Setup Required
None — no external service configuration required.

## Next Phase Readiness

The type itself is now representable everywhere, which is the prerequisite `40-SPIKE-FINDINGS.md`'s PLAN B re-scope depends on (the forwarder-side `Seq -> Array[T]` conversion approach for plans 40-03+ needs `Array<T>` to already be a valid Scala 3 type before it can bridge a call-site `Seq` into it). `VARARG-01` is deliberately NOT marked complete in `REQUIREMENTS.md` — this plan closes only the type-representability half of the gap; the requirement's own acceptance text ("consumable from Scala ... confirmed fixed against real `org.http4k.routing.routes(vararg RoutingHttpHandler)`") needs the vararg call-site marking and forwarder-side ABI bridging plans 40-03 through 40-07 still have to deliver, matching this project's own carried-forward multi-plan-requirement discipline (see `40-01-SUMMARY.md` for the same precedent). No blockers for continuing into 40-03+; those plans still need to be authored/re-confirmed against PLAN B per the Blockers/Concerns note already logged in `STATE.md` from plan 40-01's close.

---
*Phase: 40-generic-array-vararg-support*
*Completed: 2026-09-16*

## Self-Check: PASSED

- FOUND: `.planning/phases/40-generic-array-vararg-support/40-02-SUMMARY.md`
- FOUND: commit `556c524d`
- FOUND: commit `6fbb2acc`
