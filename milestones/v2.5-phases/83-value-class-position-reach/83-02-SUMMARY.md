---
phase: 83-value-class-position-reach
plan: 02
subsystem: derivation
tags: [value-class, nested, erasure, kotlin-mapper, scala3, jvm-inline]

# Dependency graph
requires: ["83-01"]
provides:
  - "A NESTED value-class chain with an interface-implementing intermediate level constructs (companion apply), dispatches (interface method), and erases (direct-position function) correctly from a real Scala 3 consumer on a real JVM"
  - "A PLAIN nested value-class chain (no interface anywhere) constructs via companion apply on a real JVM -- an un-scoped latent bug sharing the same root cause, now fixed and test-pinned"
  - "The mapper/emitter mechanism for a nested value class's construction ABI (companion apply param type, VALUE_CLASS spec accessor) always matches the chain's flattened root type, not the immediate declared ctor-param type"
affects: [84-value-class-member-property-ctor-param-reach]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A nested value-class chain's construction ABI (companion apply param, VALUE_CLASS runtime-backing spec accessor) is derived from the chain's flattened root type, computed once via tableStakesValueClassUnderlying and threaded through both the mapper and the emitter spec, rather than re-declaring the immediate ctor-param type at each site"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBackingSpecTest.kt

key-decisions:
  - "Removed the `level.valueClassHasExtraSupertype` disjunct from tableStakesValueClassUnderlying's nested-chain guard entirely (not special-cased) -- kotlinc's own flattening makes interface implementation irrelevant to erasure at any chain level, so SANCTIONED_UNSIGNED_PRIMITIVES (which existed only to carve an exception into that disjunct) became dead code and was deleted outright rather than kept unused"
  - "KotlinToScala3Mapper.mapValueClassCompanion computes the flattened root via Scala3TypeMapping.tableStakesValueClassUnderlying on the ctor param's own declared type, falling back to the original param unchanged when the param is not itself a value class -- keeps single-level construction (Meters/Name/UserId) on its original code path with zero behavior change"
  - "RuntimeBackingSpec.valueClassConstructionSpec now reads its accessor type from the synthesized companion apply's own param instead of re-deriving it from the class's ctor params -- since mapValueClassCompanion already computed the correct flattened type, the emitter simply trusts that upstream value instead of duplicating the flattening logic"
  - "Deleted the assertRefusedAndAbsentFromTasty acceptance-test helper once its only caller (the nested+interface 'stays refused' test) was flipped to a real-JVM construction/dispatch/erasure proof -- confirmed via grep it had no other callers before removing it"

patterns-established: []

requirements-completed: []

# Metrics
duration: 20min
completed: 2026-10-13
---

# Phase 83 Plan 02: Nested-Chain Root-Type Construction Fix Summary

**Fixed a 3-site, 2-module construction-ABI mismatch so a nested value-class chain (with or without an interface-implementing intermediate level) constructs correctly from a real Scala 3 consumer on a real JVM, instead of throwing a TASTY/bytecode descriptor mismatch.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-10-13T12:49:00Z (approx., immediately after plan 83-01's close)
- **Completed:** 2026-10-13T13:04:31Z
- **Tasks:** 2
- **Files modified:** 7

## Accomplishments
- A real Scala 3 consumer constructing `Outer(5)` where `Outer(val i: Inner)` and `Inner : Comparable<Inner>`, dispatching `Inner(9).compareTo(Inner(4))`, and calling `wrapIface(5)`, now gets `Outer(i=Inner(v=5))|5|5` on a real JVM, both Scala legs.
- A real Scala 3 consumer constructing a PLAIN nested chain (`Inner`/`Outer`/`Outer2`, no interface anywhere) via companion apply -- `Inner(3).toString + "|" + Outer(5).toString + "|" + Outer2(7).toString` -- now gets `Inner(v=3)|Outer(i=Inner(v=5))|Outer2(o=Outer(i=Inner(v=7)))` on a real JVM, both legs. This case was never previously tested and was silently broken.
- `tableStakesValueClassUnderlying` no longer refuses a nested chain with an interface-implementing level; the dead `SANCTIONED_UNSIGNED_PRIMITIVES` allowlist (which existed only to exempt the four unsigned primitives from that now-removed refusal) was deleted.
- `mapValueClassCompanion`'s synthesized companion `apply` now takes the chain's flattened root type (`Int` for a two- or three-level `Inner`/`Outer`/`Outer2` chain), matching kotlinc's real `box-impl(I)`, instead of the immediate declared ctor-param type (`Inner`, which has no real JVM existence as a constructor parameter).
- `RuntimeBackingSpec.valueClassConstructionSpec` reads its accessor descriptor from the synthesized `apply`'s own (now-correct) param instead of re-deriving it from the class's declared ctor params, so the patched bytecode's `box-impl` INVOKESTATIC always matches the apply's own descriptor.
- Single-level value-class construction (`Meters`/`Name`/`UserId`), the value-class member bridge, `kotlin.Result`, and unsigned-primitive construction are all unchanged -- confirmed via a full `:kettle-mapper:test`/`:kettle-tasty-emitter:test` run plus the compiler-plugin's value-class/`Result`/unsigned-primitive selection, both Scala legs, zero regressions.
- Two stale refusal-pinning assertions research missed were flipped in this plan (per `kettle-value-class-derivation`'s own documented lesson from plan 83-01): `ValueClassMappingTest`'s mapper-unit `wrapIface` test and `Scala3TypeMappingTest`'s `tableStakesValueClassUnderlying` unit test.

## Disclosed un-scoped fix

**Plain nested value-class construction** (no interface anywhere in the chain) was previously untested and silently broken: constructing `Outer(5)` where `Outer(val i: Inner)`, with no interface on `Inner`, threw the same construction-ABI mismatch as the interface-implementing case (companion `apply` typed to take `Inner`, which does not exist as a real JVM constructor parameter -- kotlinc's `box-impl` always takes the chain's flattened root `Int`). This is not literally named in VALCLASS-11's wording (which names the interface-implementing case), but shares the exact same root cause and the exact same 3-site fix. A new real-JVM acceptance test (`a plain nested value-class chain constructs from Scala via its companion apply on a real JVM`) pins this fix. Flagging explicitly so plan 83-03 can carry it into `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` alongside VALCLASS-11's own narrative.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED -- nested-construction and nested+interface tests, flip stale refusals** - `6c66e11e` (test)
2. **Task 2: GREEN -- apply the verified 3-site flattened-root patch** - `61fdd7e0` (fix)

_Note: Task 1 is RED-first TDD (6 failures confirmed for the measured reasons -- 3 mapper, 1 emitter, 2 acceptance -- identical on both Scala legs for the acceptance tests, zero production-code changes confirmed via `git diff --stat -- '*/src/main/*'`); Task 2 is the GREEN fix with zero test-assertion edits (confirmed via `git diff --stat -- '*/src/test/*'`)._

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - Removed the interface-implementing disjunct from the nested-chain guard in `tableStakesValueClassUnderlying`; deleted the now-dead `SANCTIONED_UNSIGNED_PRIMITIVES` allowlist and corrected the function's own KDoc
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `mapValueClassCompanion` now flattens a nested ctor-param type to the chain root via `Scala3TypeMapping::tableStakesValueClassUnderlying` before building the synthesized `apply`'s param
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - `valueClassConstructionSpec` reads its accessor type from the synthesized `apply`'s own param (`constructionMethod.params.single()`) instead of the class's declared ctor param
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` - Flipped the nested+interface "stays refused" test to a real-JVM construction/dispatch/erasure proof; added the plain-nested-construction real-JVM proof; deleted the now-callerless `assertRefusedAndAbsentFromTasty` helper
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` - Flipped the mapper-unit `wrapIface` "stays refused" test to a flattened-erasure assertion; added a unit test pinning the synthesized companion `apply`'s flattened-root param type
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` - Flipped `tableStakesValueClassUnderlying`'s nested+interface "does not erase" assertion to assert the flattened root `Int`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBackingSpecTest.kt` - Added a unit test pinning the nested `Outer`'s `VALUE_CLASS` spec accessor descriptor and the patched `apply`'s bytecode (`ILOAD`/`INVOKESTATIC box-impl(I)...`/`ARETURN`)

## Decisions Made
- See `key-decisions` in frontmatter above.

## Deviations from Plan

None - plan executed exactly as written. RED failed for the measured reasons on both Scala legs (acceptance: a located FUTURE-05 diagnostic for the interface case, a real `scalac` type-mismatch error -- `Found: Int, Required: kettle.sample.Inner`/`Outer` -- for the plain-nested case, since the pre-fix companion `apply` was typed to the immediate declared param rather than causing a runtime `NoSuchMethodError`; this is the plan's own disclosed "scalac/apply mismatch" contingency, not the alternate `NoSuchMethodError` contingency, and is the correct measured outcome either way). GREEN flipped all 6 RED tests with zero test-assertion edits. `:kettle-mapper:test`, `:kettle-tasty-emitter:test`, and the compiler-plugin's value-class/`Result`/unsigned-primitive selection are BUILD SUCCESSFUL on both Scala legs with zero regressions.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- VALCLASS-11 deliberately NOT ticked in `REQUIREMENTS.md` -- per this plan's own explicit instruction, it is closed only by plan 83-03 (boxed-position nested+interface narrowing, docs + disclosure, full two-leg phase gate).
- Plan 83-03 should carry this plan's "Disclosed un-scoped fix" (plain nested construction) into `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` alongside VALCLASS-11's own narrative.
- No blockers for 83-03.

---
*Phase: 83-value-class-position-reach*
*Completed: 2026-10-13*

## Self-Check: PASSED
