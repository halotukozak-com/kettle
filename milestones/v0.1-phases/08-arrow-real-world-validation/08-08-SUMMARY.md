---
phase: 08-arrow-real-world-validation
plan: 08
subsystem: testing
tags: [arrow, either, option, ior, sealed-hierarchy, runtime-execution, module-facade, function-types]

# Dependency graph
requires:
  - phase: 08-arrow-real-world-validation
    provides: "08-01's vendored real Arrow source and KettleEmittedClasspath.fromFiles/ArrowSourceFixture harness"
  - phase: 08-arrow-real-world-validation
    provides: "08-05's MODULE$ runtime backing for Kotlin objects/$package facades"
  - phase: 08-arrow-real-world-validation
    provides: "08-06's applied-generics + method-type-parameter mapper gates"
  - phase: 08-arrow-real-world-validation
    provides: "08-07's companion-object-member nested-class model for Either.Left/Right, Ior.Left/Right/Both"
provides:
  - "ArrowEmittedClasspath: the vendored Arrow source compiled ONCE per JVM through the real Kettle pipeline, cached and reused by all three acceptance test classes"
  - "ArrowOptionAcceptanceTest / ArrowEitherAcceptanceTest / ArrowIorAcceptanceTest: real-Arrow-through-real-pipeline runtime execution evidence for all three ARROW-02 named types, both matrix legs, 19 tests total"
  - "UnsupportedConstruct.KOTLIN_FUNCTION_TYPE: a new registry category refusing Kotlin function-typed members (map/fold/flatMap/...) with a diagnostic instead of emitting broken TASTY"
  - "ModuleFacadeRuntimeBacking superclass linkage: a Kotlin object subtype of a real class hierarchy (e.g. None : Option()) gets a module-facade class that genuinely extends its real parent, not always java.lang.Object"
affects: [08-09, 08-11]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A Kotlin function type ((A) -> B) is refused at the Scala3TypeMapping level (KOTLIN_FUNCTION_TYPE) rather than mapped -- Kotlin's own kotlin.FunctionN source-level classifier has no real .class file on any classpath (the JVM backend lowers it to kotlin.jvm.functions.FunctionN), and leaving it unrefused silently pickles a TYPEREF real scalac cannot resolve, crashing with MissingType the moment ANY consumer forces full completion of the declaring class -- not only a direct call to the poisoned member"
    - "ClassFileEditor.moduleClass's superInternalName/superInitDescriptor: a module-facade class for a Kotlin object with a real declared parent reads that parent's REAL .class file for an accessible (PUBLIC/PROTECTED) constructor -- preferring Kotlin's own synthetic Parent(DefaultConstructorMarker) external-subclass-delegation overload -- and degrades to plain Object when neither shape is confirmed, never emitting a super() call that would fail to link"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/ArrowEmittedClasspath.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowOptionAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowEitherAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowIorAcceptanceTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt

key-decisions:
  - "Both real production bugs found while writing this plan's exhaustive-match tests (Kotlin function types pickled as unresolvable TASTY; module-facade classes never extending a real Kotlin parent) were fixed as narrow Rule-1 deviations rather than worked around, because the plan's own must_haves require None/Some and Left/Right/Both to be EXECUTED, not merely typechecked, and both bugs blocked exactly that for the None case (Either/Ior's data-class subtypes were unaffected by the second bug since CaseClassRuntimeBacking already preserves real inheritance)"
  - "ARROW-02/ARROW-03 deliberately remain [ ] Pending in REQUIREMENTS.md after this plan -- per this project's established multi-plan-requirements bookkeeping discipline, only 08-11 may tick ARROW IDs"

requirements-completed: []  # ARROW-02/ARROW-03 deliberately left [ ] Pending -- only 08-11 may tick ARROW IDs

# Metrics
duration: ~110min
completed: 2026-08-28
---

# Phase 8 Plan 8: Arrow Either/Option/Ior Real-World Acceptance Summary

**Real vendored `arrow-core` 2.2.3 source, compiled through Kettle's real compiler plugin into TASTY a real scalac 3.3.8/3.8.4 accepts, now EXECUTES on a real JVM for all three of ARROW-02's named types — `Either.Left`/`Right`, `Option`'s `None`/`Some`, and `Ior`'s `Left`/`Right`/`Both` — each constructed, pattern-matched, exhaustiveness-checked and executed with exact runtime-value assertions, after fixing two real production bugs (unresolvable Kotlin function-type TASTY references, and module-facade classes never linking to their real Kotlin parent) that this plan's own exhaustive-match tests were the first to expose.**

## Performance

- **Duration:** ~110 min
- **Started:** 2026-08-28T09:39:10+02:00
- **Completed:** 2026-08-28 (this summary)
- **Tasks:** 5 (all complete)
- **Files modified:** 9 (4 created, 5 modified)

## Accomplishments

- `ArrowEmittedClasspath`: the vendored Arrow source compiled ONCE per JVM via `KettleEmittedClasspath.fromFiles`,
  cached in a JVM-lifetime temp directory (not `@TempDir`) with a shutdown-hook cleanup, plus
  `warningsMentioning`/`emittedTasty` helpers and a smoke test — every later Arrow acceptance test class reuses
  this single compile rather than re-running the slowest operation in the suite.
- `ArrowOptionAcceptanceTest` (6 tests): `Option`'s `None`/`Some` — both TOP-LEVEL declarations, independent of
  08-07's nested-class work — discovered, constructed, matched exhaustively (`"some:7|none"`), genuinely
  diagnosed when non-exhaustive, and type-argument-checked.
- `ArrowEitherAcceptanceTest` (7 tests): `Either.Left`/`Right`, nested inside `Either`'s own class body, run at
  08-07's FULL companion-object-member scope (no reduced-scope fallback needed) — constructed, matched
  exhaustively (`"left:boom|right:7"`), variance-checked (`Either[Nothing, Int]` widens, the reverse narrowing
  is rejected), and one curated non-higher-order member (`isLeft()`) executed on both branches.
- `ArrowIorAcceptanceTest` (6 tests): the genuine three-branch hierarchy, `Both` carrying two fields — all three
  branches constructed and executed, an exhaustive three-way match (`"left:boom|right:7|both:boom/7"`), the
  `Both`-omitting negative control genuinely diagnosed, variance checked, and `IorNel` (a Kotlin typealias)
  confirmed silently absent with no diagnostic — a tracked, permanent limitation, not a dropped test.
- All 19 tests across the three classes passed on **both** matrix legs (3.3.8/3.8.4).
- Two real production bugs found and fixed, both surfaced by this plan's own exhaustive-match tests (not by
  any prior phase's fixture) — see Deviations below.
- Full downstream gate (`kettle-model:test`, `kettle-model:checkModelPurity`, `kettle-mapper:test`,
  `kettle-tasty-emitter:test`, `kettle-compiler-plugin:test`) green on both matrix legs after both fixes.

## Task Commits

1. **Task 1: ArrowEmittedClasspath** - `080fa72` (feat)
2. **[Deviation] Fix: refuse Kotlin function-typed members** - `d3eeb34` (fix)
3. **[Deviation] Fix: module-facade classes extend their real Kotlin parent** - `39cccd2` (fix)
4. **Task 2: ArrowOptionAcceptanceTest** - `8253418` (test)
5. **Task 3: ArrowEitherAcceptanceTest** - `c8eaa72` (test)
6. **Task 4: ArrowIorAcceptanceTest** - `61b552f` (test)
7. **Task 5: this SUMMARY** - (this commit)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/ArrowEmittedClasspath.kt` - once-per-JVM cached Arrow compile
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowOptionAcceptanceTest.kt` - Option/Some/None acceptance
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowEitherAcceptanceTest.kt` - Either.Left/Right acceptance
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowIorAcceptanceTest.kt` - Ior.Left/Right/Both acceptance
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` - new `KOTLIN_FUNCTION_TYPE` category
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - `isKotlinFunctionType` refusal rule
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` - `moduleClass` gains `superInternalName`/`superInitDescriptor`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - `parentInternalName` field + sidecar round trip
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` - `resolveSuperInit` reads the real parent `.class`

## Decisions Made

See `key-decisions` in frontmatter. The load-bearing one: both discovered bugs were FIXED, not worked around,
because the plan's own must_haves ("Option's None and Some, and all THREE of Ior's Left/Right/Both branches"
constructed, pattern-matched AND EXECUTED) are non-negotiable core material, and both bugs directly blocked
exactly that material — deferring them would have meant silently weakening the plan's central payoff.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Kotlin function-typed members pickled as an unresolvable `kotlin.FunctionN` TASTY reference**
- **Found during:** Task 2, writing `ArrowOptionAcceptanceTest`'s exhaustive-match test against real `arrow.core.Option`
- **Issue:** `IrModuleExtractor.toKTypeRef` reads a Kotlin function type `(A) -> B` as
  `KTypeRef(packageName="kotlin", simpleName="FunctionN")` — Kotlin's own SOURCE-level marker interface, which
  the JVM backend actually lowers to `kotlin.jvm.functions.FunctionN` and which has no `.class` file under that
  name on any real classpath. Left unrefused, `Scala3TypeMapping.toScala3` passed this straight through into
  TASTY as `TYPEREF FunctionN -> TERMREFpkg kotlin`. Real scalac accepted this at pickle-read time with no
  error, then crashed with `dotty.tools.dotc.core.MissingType: Cannot resolve reference to type
  kotlin.type.FunctionN` the moment ANY consumer forced full completion of the declaring class's denotation —
  measurably including an ordinary type-ascription subtype check (`val o: Option[Int] = Some(7)`) and
  pattern-match exhaustiveness checking, not merely a direct call to the poisoned member. Since
  `arrow.core.Either`/`Option`/`Ior` all declare higher-order members (`map`/`fold`/`flatMap`/`filter`/
  `onSome`/...), this made the sealed root itself unusable from Scala 3 for ANY purpose.
- **Fix:** `UnsupportedConstruct.KOTLIN_FUNCTION_TYPE` (new registry category);
  `Scala3TypeMapping.isKotlinFunctionType`/`unrepresentableConstruct`/`unrepresentableReason` refuse a
  `kotlin.FunctionN` reference (or one of its type arguments) with a diagnostic. `KotlinToScala3Mapper.mapFunction`
  already refuses per-member on `unrepresentableReason` for return type, receiver, and each value parameter — no
  mapper change was needed, only the type-level rule.
- **Files modified:** `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt`,
  `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`
- **Verification:** whole `:kettle-mapper:test`/`:kettle-tasty-emitter:test` modules green, unmodified; confirmed by
  `ArrowOptionAcceptanceTest` no longer crashing.
- **Committed in:** `d3eeb34`

**2. [Rule 1 - Bug] Module-facade classes never linked to their real Kotlin parent**
- **Found during:** Task 2, after fix #1, re-running the same exhaustive-match test
- **Issue:** Kotlin's `object None : Option<Nothing>()` compiles (via real kotlinc) to a real `None.class` that
  correctly `extends arrow/core/Option`. Kettle's own synthesized module-facade class (`None$`, 08-05's
  `MODULE_FACADE` backing) always `extends java.lang.Object` regardless — correct for a plain top-level object,
  wrong for an object that is itself a sealed-hierarchy subtype of a real class. Any Scala 3 code passing
  `None` polymorphically as `Option` (e.g. calling `describe(o: Option[Int])` with `None`) crashed with
  `java.lang.VerifyError: Type 'arrow/core/None$' is not assignable to 'arrow/core/Option'` — a genuine JVM
  bytecode-verification failure, not a typecheck problem (the TYPECHECK-level version of this same shape had
  already passed since Phase 5, per `SealedHierarchyAcceptanceTest`'s own KDoc noting object-subtype RUNTIME
  backing was explicitly deferred).
- **Fix:** `ClassFileEditor.moduleClass` gained optional `superInternalName`/`superInitDescriptor` parameters
  (default `java.lang.Object`/`()V`, unchanged for every pre-existing caller). `RuntimeBackingSpec` gained
  `parentInternalName` (MODULE_FACADE only, from `Scala3ObjectDef.classParent` when it is not the trivial
  `Object` default), round-tripped through the `.kettle-backing` sidecar.
  `ModuleFacadeRuntimeBacking.resolveSuperInit` reads the REAL parent `.class` file for a PUBLIC/PROTECTED
  constructor, preferring Kotlin's own synthetic `Parent(DefaultConstructorMarker)` external-subclass-delegation
  overload (measured on real `arrow.core.Option`: its "logical" `private Option()` is inaccessible, but Kotlin
  always also generates a `public Option(DefaultConstructorMarker)` overload for exactly this purpose — the same
  one `None`'s own real `<init>` calls), falling back to a plain `()V` one, and degrading to plain `Object`
  (the pre-08-08 behaviour) when neither shape is confirmed accessible — never emitting a `super()` call that
  would fail to link.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt`,
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`,
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt`
- **Verification:** whole `:kettle-tasty-emitter:test` module green, unmodified (including
  `ModuleFacadeRuntimeBackingTest`); confirmed by `ArrowOptionAcceptanceTest`'s exhaustive-match test executing
  correctly end to end on both matrix legs.
- **Committed in:** `39cccd2`

---

**Total deviations:** 2 auto-fixed, both Rule 1 (Bug), both narrowly scoped and necessary — without either fix,
this plan's own must_have material (`None`/`Some` both executed; by extension any Arrow sealed-hierarchy object
subtype) was unreachable. Neither fix touches unrelated behaviour: both are proven byte-identical/unmodified
for every pre-existing test in their respective modules.
**Impact on plan:** No scope creep — both fixes exist solely to make this plan's own explicitly-required test
material pass for the right reason (real execution), not to paper over a failing assertion.

## Issues Encountered

None beyond the two deviations above, both resolved within this plan's own scope.

## User Setup Required

None - no external service configuration required.

## Arrow reachability survey

| Arrow declaration | Emitted? | Reachable from Scala 3? | Executed? | If not, diagnosed as |
|---|---|---|---|---|
| `Either` | Yes (`arrow/core/Either.tasty`) | Yes | Yes (construction, `isLeft()`, exhaustive match) | — |
| `Either.Left` | Yes (inside `Either.tasty`, companion member per 08-07) | Yes | Yes (constructed, matched, `.value` read) | — |
| `Either.Right` | Yes (inside `Either.tasty`) | Yes | Yes | — |
| `Option` | Yes (`arrow/core/Option.tasty`) | Yes | Yes (exhaustive match) | — |
| `None` | Yes (`arrow/core/None.tasty`, TOP-LEVEL) | Yes | Yes (`toString()`, passed polymorphically as `Option`, matched) | — |
| `Some` | Yes (`arrow/core/Some.tasty`, TOP-LEVEL) | Yes | Yes (`.value` read) | — |
| `Ior` | Yes (`arrow/core/Ior.tasty`) | Yes | Yes | — |
| `Ior.Left` | Yes (inside `Ior.tasty`) | Yes | Yes | — |
| `Ior.Right` | Yes (inside `Ior.tasty`) | Yes | Yes | — |
| `Ior.Both` | Yes (inside `Ior.tasty`) | Yes | Yes (both `leftValue`/`rightValue` read) | — |
| `IorNel` (`typealias IorNel<A, B> = Ior<Nel<A>, B>`) | **No** | No | No | Silently absent — Kotlin typealiases are not extracted by `IrModuleExtractor` (`extractFile`'s `when` has an explicit `else -> Unit` for `IrTypeAlias`, per 08-03/08-06-SUMMARY.md); a typealias never reaches the 08-04 registry at all, so no diagnostic names it either. Tracked as a permanent v1 representability limit, not a dropped test — `ArrowIorAcceptanceTest`'s discovery test asserts both the absence and the absence of any diagnostic. |
| `Either.isLeft()` (curated non-higher-order member) | Yes | Yes | Yes (`true`/`false` on Left/Right) | — |
| `Either.map`/`fold`/`mapLeft`/`flatMap`/`filter`/`onSome`/`onLeft`/`onRight`/`validate`/`toEither`, and the equivalent higher-order members on `Option`/`Ior` | **No** (refused) | No | No | `UnsupportedConstruct.KOTLIN_FUNCTION_TYPE` — the new 08-08 registry category (deviation #1 above); each such member is dropped from the emitted module with a located, categorised warning naming it. Deliberately NOT attempted by this plan per its own instructions ("belong to 08-09's own reachability survey") — recorded here for completeness since the refusal mechanism itself is now a permanent, measured fact this plan's own discovery produced. |

## ARROW-02 verdict

ARROW-02's literal wording: *"Kettle successfully processes Arrow's stable core surface (`Either`, `Option`,
`Ior`, extension functions, generics-with-variance), excluding `Raise`/context-receiver APIs."*

**Closed by this plan, with real-Arrow-through-real-pipeline runtime execution evidence:**
- `Either`, `Option`, `Ior` — every named sealed hierarchy's full public shape (root + all subtypes) is
  emitted, typechecked under `-Werror`, exhaustiveness-checked (positive AND negative controls), and EXECUTED
  on a real JVM with exact runtime values, for all three types.
- `generics-with-variance` — declaration-site `out` variance on all three types is proven at the use site
  (widening compiles, narrowing is rejected) against the real vendored source, not a hand-built fixture.

**NOT closed by this plan, left open for later Phase 8 plans:**
- `extension functions` — ARROW-02's own wording names this separately from the three sealed types, and this
  plan deliberately did not attempt any of Arrow's extension functions (`.some()`, `.left()`, `.right()`, etc.)
  or any higher-order member (`.map`, `.fold`, `.flatMap`, ...) — both explicitly out of THIS plan's scope per
  its own task instructions, reserved for 08-09's dedicated reachability survey.
- `Raise`/context-receiver APIs are explicitly EXCLUDED from ARROW-02 by its own wording and remain untouched,
  as intended.

This plan does **not** tick ARROW-02 or ARROW-03 in `REQUIREMENTS.md`. Per this project's established
multi-plan-requirements bookkeeping discipline (STATE.md records a recurring bug across Phases 4 and 5 where an
executor ticked a multi-plan requirement early — 04-09..04-13's DATA-01/02 and 05-01..05-06's SEALED-01/02/03
both stayed `[ ]` until their own final closing plan), and per ROADMAP.md's own explicit statement that 08-11 is
the only plan permitted to tick `ARROW-01`/`ARROW-02`/`ARROW-03`, `requirements mark-complete` was deliberately
NOT run for this plan.

## Next Phase Readiness

- 08-09 (extension-function/higher-order reachability survey, and the whole-module smoke test) can proceed
  directly: it now has a concrete, measured starting point — every higher-order Arrow member is refused with a
  `KOTLIN_FUNCTION_TYPE` diagnostic today, so 08-09's own investigation is "does representing Kotlin function
  types as `scala.FunctionN` become in-scope," not "why does this silently corrupt TASTY."
- `ArrowEmittedClasspath` is available to 08-09/08-10/08-11 exactly as designed — the once-per-JVM cached
  compile of the vendored Arrow source, now proven correct end to end for `Either`/`Option`/`Ior`.
- No blockers for 08-10 (parallel, disjoint files — `kettle-gradle-plugin` only) or 08-11.
- **ARROW-02/ARROW-03 deliberately remain `[ ]` Pending in REQUIREMENTS.md** — only 08-11 may tick ARROW IDs.

---
*Phase: 08-arrow-real-world-validation*
*Completed: 2026-08-28*
