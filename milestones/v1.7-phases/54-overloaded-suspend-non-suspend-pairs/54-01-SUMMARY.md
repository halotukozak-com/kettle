---
phase: 54-overloaded-suspend-non-suspend-pairs
plan: 01
subsystem: kettle-mapper, kettle-tasty-emitter
tags: [suspend, overload, tasty, measurement]
requires: []
provides:
  - "mapper-unit proof that every legal suspend/non-suspend name pair (differing own params, erasure-colliding
    own params, the Continuation-param edge, class/interface members) survives mapping as two Scala3DefDefs"
  - "an explicit named regression pinning JvmErasure.overloadKey's isSuspend-blindness"
  - "byte-level proof that Kettle's own pickled TASTY carries two diverging DEFDEFs per pair name, with
    distinct VarargOverloadDisambiguation descriptors and real scalac acceptance"
affects: []
tech-stack:
  added: []
  patterns:
    - "pairNamed(methods, name) helper asserting exactly one suspend + one non-suspend member per name"
    - "AST-level classification of a suspend member by GIVEN-flagged PARAM + ORtype return, independent of
      the source Scala3DefDef.isSuspend field"
key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendOverloadShapeAcceptanceTest.kt
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt
decisions:
  - "No src/main change anywhere in this plan -- every measured shape passed unchanged on the first run,
    including the two shapes the plan flagged as MEASURE FIRST (the Continuation-param edge at mapper level,
    and the edge pair's descriptor divergence + scalac acceptance at pickler level). No @Disabled markers."
metrics:
  duration: "~40m"
  completed: 2026-09-24
---

# Phase 54 Plan 01: Overloaded Suspend/Non-Suspend Pair Measurement Summary

Proved, at both the mapper stage and the TASTY pickler stage, that every legal same-named suspend/non-suspend
pair Kotlin actually compiles (differing own params, erasure-colliding own params, the Continuation-param
return-only edge, and class/interface members) survives as two independent members all the way to real scalac
acceptance -- zero `src/main` changes needed.

## Mapper measurement

All five new `SuspendMappingTest` cases ran against unchanged `src/main` and passed on the first run. No
`@Disabled` markers were needed; every measured shape matched the plan's predicted shape exactly.

1. **`load(id: Int): String` / `suspend load(id: Int, tag: String): String`** (differing own params, top-level):
   both survive. `suspendDef.trailingUsingParam?.type == continuation(STRING)`, `params == ["id", "tag"]`.
   `plainDef.trailingUsingParam == null`, `isSuspend == false`, `params == ["id"]`.

2. **`tally(xs: List<String>): Int` / `suspend tally(xs: List<Int>): Int`** (own params erase identically):
   both survive. Measured `JvmErasure.overloadKey(suspendDef) == JvmErasure.overloadKey(plainDef)` --
   confirmed TRUE, pinning the known isSuspend-blindness as an explicit assertion (the key ignores the
   trailing `Continuation`, so `List<String>` and `List<Int>` own-param lists erase to the identical string).
   Both `defaultForward` fields are null -- `resolveDefaultOverloadCollisions`' real-member branch
   (`def.defaultForward == null -> seen to (kept + def)`) is what keeps both, confirmed by code inspection of
   `KotlinToScala3Mapper.kt` L1058-1061.

3. **`edge(c: Continuation<Int>): String` / `suspend edge(): Int`** (Continuation-param edge, MEASURE FIRST):
   both survive with NO refusal. `plainDef.params` has exactly one param of type `continuation(INT)`,
   `trailingUsingParam == null`. `suspendDef.params.isEmpty()`, `trailingUsingParam?.type == continuation(INT)`.
   The mapper's ordinary parameter path maps a user-declared `Continuation<T>` type reference exactly like any
   other reference type -- no special-casing, no divergence from the plan's predicted shape. No flag needed
   for 54-02.

4. **`get(): Int` / `suspend get(x: Int): Int`** on a `CLASS`: both survive `mapClassDef`, confirmed via
   `pairNamed`.

5. **Same pair on an `INTERFACE`**, both `isAbstract = true`: both survive `mapClassDef` identically to the
   class case.

## TASTY measurement

All four new `SuspendOverloadShapeAcceptanceTest` cases ran against unchanged `src/main` and passed on the
first run, alongside the pre-existing `UnionReturnTypeShapeAcceptanceTest`/`VarargOverloadDisambiguationSuspendTest`
suites (12/12 total). No `@Disabled` markers needed.

1. **DEFDEF count**: `AstDecoder.decode` over `Scala3TastyEmitter().emit(PAIR_FACADE_UNIT).tastyBytes` finds
   exactly 2 DEFDEF nodes named `load`, exactly 2 named `edge`, exactly 2 named `tally`.

2. **GIVEN/ORtype divergence**: for every pair, exactly one member's own PARAM children carry a GIVEN flag
   tag, and that same member's subtree contains `TastyFormat.ORtype()`; the other member's subtree contains
   none. `clauseTags()` differs between the two members of every pair.

3. **Descriptor divergence** (`VarargOverloadDisambiguation.descriptorsOf`), measured host descriptors:
   - `load` plain: `(I)Ljava/lang/String;`
   - `load` suspend: `(ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`
   - `edge` plain: `(Lkotlin/coroutines/Continuation;)Ljava/lang/String;`
   - `edge` suspend: `(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`
   - `tally` plain: `(Ljava/util/List;)I`
   - `tally` suspend: `(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`

   `keyOf` yields 6 distinct strings; `VarargOverloadDisambiguation.targetNames(methods)` is empty -- no
   forced rename fires for any pair. The `edge` pair's two host descriptors share `(Lkotlin/coroutines/Continuation;`
   (`substringBefore(')')` equal) and differ only in the return component (`Ljava/lang/String;` vs
   `Ljava/lang/Object;`) -- the measured edge case, confirmed explicitly.

4. **Real scalac acceptance**: a `-Werror` consumer (`kettle.consumer.UsePairs`) calling both members of
   every pair against `PairFacade`'s own emitted TASTY (plus the hand-emitted `CoroutineSuspended` stand-in
   trait, same pattern as `UnionReturnTypeShapeAcceptanceTest`) compiled successfully on the first run --
   explicit continuations (`cs`/`ci`) avoided given-ambiguity, exactly as the plan specified.

## Deviations from Plan

None -- plan executed exactly as written. Every MEASURE FIRST shape (mapper Task 1 case 3, pickler Task 2
tests 1-4) matched the plan's predicted shape on the first measurement; no `src/main` edit, no `@Disabled`
marker, and no flag for 54-02 was needed beyond noting (above) that the edge case measured clean.

## Self-Check: PASSED

- FOUND: kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt (modified, 5 new tests, commit a0600ac4)
- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendOverloadShapeAcceptanceTest.kt (created, commit ca9a333d)
- FOUND commit a0600ac4 in git log
- FOUND commit ca9a333d in git log
- `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test` (full module suites, default Scala leg): BUILD SUCCESSFUL
- `git diff --stat HEAD -- '*/src/main/*'`: empty, confirmed after both commits
