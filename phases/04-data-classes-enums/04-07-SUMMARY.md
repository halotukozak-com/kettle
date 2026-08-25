---
phase: 04-data-classes-enums
plan: 07
subsystem: compiler
tags: [kotlin, scala3, tasty, case-class, mirror, acceptance-test, kotlinc, scalac]

# Dependency graph
requires:
  - phase: 04-data-classes-enums
    provides: "04-03's real IR extraction of Kotlin data-class shape, 04-04's case-class TASTY pickler shape, 04-05's CaseClassSynthesis/KotlinToScala3Mapper data-class member synthesis"
provides:
  - "CaseClassSynthesis.mirrorParent/mirrorTypeAlias/mirrorMembers: the scala.deriving.Mirror.Product surface (MIRROR_PRODUCT parent, MirroredMonoType alias, fromProduct) merged into every data-class companion by KotlinToScala3Mapper"
  - "DataClassAcceptanceTest: 8 tests proving a real Kotlin data class, compiled by real kotlinc with the real Kettle plugin, produces TASTY a real scalac resolves as a genuine case class (construction, field reads, every Product/case-class member, Mirror.Of summoning, tasty-query declared-name inspection, non-exposure of Kotlin's own componentN, rejection of undeclared members, interface-parent preservation)"
  - "DataClassUnapplyAcceptanceTest: 6 tests proving real scalac destructures the same real Kotlin data class by val and by pattern match, rejects wrong arity, keeps real field types (not Any), typechecks Point.unapply(p): Point as the Scala 3 identity shape, and destructures nested data classes"
affects: [04-09]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Mirror.Product surface synthesis mirrors EnumSynthesis's existing Mirror.Sum half: a stateless synthesis function producing a Scala3TypeRef parent + Scala3TypeAlias + List<Scala3DefDef>, merged into the companion by the mapper regardless of whether the companion was synthesized or user-declared"
    - "Real-kotlinc-to-real-scalac acceptance test shape (KettleEmittedClasspath.from -> consumerResult/consumerResultWithoutWerror with -Werror on the positive legs) reused verbatim from Phase 3's TopLevelAndObjectAcceptanceTest for a fourth time, now covering data classes"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassUnapplyAcceptanceTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/DataClassMappingTest.kt

key-decisions:
  - "DATA-01 is NOT closed by this plan and REQUIREMENTS.md is deliberately left untouched (still [ ] Pending) -- this plan proves the TASTY-representation half only; Point.apply/unapply/_1/_2/productArity all TYPECHECK against a real scalac here but would throw NoSuchMethodError if EXECUTED, because Point$.class is still an empty carrier with no real method bodies. 04-09 gives the companion runtime backing and closes DATA-01 for real."
  - "writeReplace (measured PRIVATE SYNTHETIC on a real case-class companion) stays deliberately unemitted, per 03-01's prior measurement that it is unnecessary for a consumer to typecheck against"
  - "Test 5 of DataClassAcceptanceTest ('Kotlin's own synthetic members are NOT exposed', asserting p.component1() fails to compile) held as originally planned -- unlike 03-08's TopsKt surprise, no real Java-interop path let Kotlin's componentN leak into scalac's view of the TASTY-declared class"
  - "DataClassUnapplyAcceptanceTest's Test 4 was reworded from the plan's literal 'wrong-typed sub-pattern' spec to 'a destructured field keeps its real TASTY type, not Any' -- measured against real scalac, a typed sub-pattern like case Point(a: String, b) only produces an unreachable-pattern WARNING, not a hard error (Scala's isInstanceOf-style pattern-typing leniency applies to any case class), so it cannot discriminate a stub unapply from a real one; a plain incompatible assignment (val bad: String = a where a was destructured from an Int field) is the honest discriminator and was used instead, with the substitution documented in the test's own comment"

patterns-established:
  - "Mirror.Product/Mirror.Sum synthesis functions live beside their case-class/enum synthesis siblings and are merged into companions unconditionally by the mapper -- future Phase 5 sealed-hierarchy work can follow the identical merge pattern for any additional companion protocol surface"

requirements-completed: []

# Metrics
duration: ~24min (12:37 first commit to 13:01 last commit, plus this verification/close-out pass)
completed: 2026-08-17
---

# Phase 4 Plan 07: Mirror.Product Surface and Real-Pipeline DATA-01 Acceptance Summary

**Kotlin data classes now carry the full `scala.deriving.Mirror.Product` companion surface (parent, `MirroredMonoType`,
`fromProduct`), and 14 real-kotlinc-to-real-scalac acceptance tests prove the whole case-class TASTY shape —
construction, every Product/case-class member, `Mirror.Of` summoning, `val`/pattern destructuring, nested destructuring,
and rejection of both Kotlin's own synthetic members and undeclared members — typechecks, while explicitly documenting
that DATA-01 stays open until 04-09 makes it runnable.**

## Performance

- **Duration:** ~24min across the three implementation/test commits (2026-08-17T12:37:00+02:00 to 2026-08-17T13:01:
  01+02:00), plus this resumed verification/close-out pass after a prior agent stalled just before running final
  verification
- **Started:** 2026-08-17T12:37:00+02:00 (Task 1 commit `ed7c71f`)
- **Completed:** 2026-08-17 (this close-out pass)
- **Tasks:** 3 completed
- **Files modified:** 5 (2 test files created, 3 files modified)

## Accomplishments

- `CaseClassSynthesis` gained `mirrorParent()` (`Scala3TypeRef.MIRROR_PRODUCT`), `mirrorTypeAlias(selfType)`
  (`MirroredMonoType` alias), and `mirrorMembers(selfType)` (`fromProduct`), mirroring `EnumSynthesis`'s existing
  `Mirror.Sum` half
- `KotlinToScala3Mapper`'s data-class companion path (`mapDataClassCompanion`) now merges this Mirror.Product surface
  into every data-class companion, synthesized or user-declared, with a plain (non-data) class's companion explicitly
  asserted to carry none of it
- `DataClassAcceptanceTest` (8 tests, 212 lines) drives a real `data class Point(val x: Int, val y: Int)` through real
  `kotlinc` + `KettlePluginRegistrar` + `TastyAttributionPass`, then a real `scalac` consumer, proving: clean emission
  with zero Kettle diagnostics; construction and field reads; every synthesized member (`copy`, `==`, `hashCode`,
  `toString`, `canEqual`, `productArity`, `productPrefix`, `productElement`, `productElementName`, `_1`, `_2`) is
  callable; `summon[Mirror.Of[Point]]` resolves; `tasty-query` sees the full declared-name surface on both the class and
  its module class; Kotlin's own `component1()` does NOT resolve through the TASTY view; a never-declared member is
  rejected; and a data class with a Kotlin `interface` parent still compiles and is usable as that interface
- `DataClassUnapplyAcceptanceTest` (6 tests, 185 lines) proves `val Point(a, b) = p` and `case Point(a, b) =>` both
  destructure correctly, a wrong-arity pattern is rejected, a destructured field keeps its real `Int` type (not `Any`),
  `Point.unapply(p): Point` typechecks (the direct, unambiguous proof Kettle emits Scala 3's identity `unapply` and not
  Scala 2's `Option`-wrapping one), and nested destructuring (`Line(Point(x1,y1), Point(x2,y2))`) works across two
  source units emitted from one Kotlin file
- Both test classes carry the mandated "typechecking only, runtime is 04-09" KDoc naming `NoSuchMethodError` and `04-09`
  explicitly
- `.planning/REQUIREMENTS.md` verified unchanged — `DATA-01` still `[ ]` Pending, exactly as the plan requires

## Task Commits

Each task was committed atomically:

1. **Task 1: Add Mirror.Product, MirroredMonoType and fromProduct to the case-class companion** - `ed7c71f` (feat)
2. **Task 2: DATA-01 acceptance — real Kotlin data class through the real pipeline into real scalac** - `556fd1e` (test)
3. **Task 3: DATA-01 acceptance — identity unapply and pattern destructuring** - `0a647c3` (test)

**Plan metadata:** (this commit)

_Note: all three task commits were already landed and verified clean by a prior session before this close-out pass
began; this pass re-ran the plan's full verification block fresh rather than trusting the prior session's unfinished
state._

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt` - `mirrorParent`/`mirrorTypeAlias`/
  `mirrorMembers`; the `Mirror.Product` surface, with a KDoc recording `writeReplace`'s deliberate omission
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - data-class companion path merges the
  Mirror.Product surface into `traitParents`/`typeAliases`/`methods`
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DataClassMappingTest.kt` - 4 new tests (13 total): `MIRROR_PRODUCT`
  parent, `MirroredMonoType` alias, `fromProduct` signature, and an explicit non-data-class negative
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassAcceptanceTest.kt` - 8 real-pipeline acceptance
  tests (new file)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassUnapplyAcceptanceTest.kt` - 6 real-pipeline
  destructuring acceptance tests (new file)

## Decisions Made

- **DATA-01 is explicitly NOT closed by this plan.** Both new test files carry a KDoc stating this proves the
  TASTY-representation half only: `Point.apply(1, 2)`, `Point.unapply(p)`, `p._1`, `p.productArity` all typecheck
  against a real scalac but would throw `NoSuchMethodError` if executed, because `Point$.class` is an empty carrier with
  no real method bodies and Kotlin's own bytecode carries none of the Scala protocol members.
  `.planning/REQUIREMENTS.md` was verified untouched — `DATA-01` remains `[ ] Pending`. 04-09 is the plan that gives the
  companion runtime backing and closes DATA-01.
- `writeReplace` stays deliberately unemitted on the companion, per 03-01's prior measurement that it is unnecessary for
  a consumer to typecheck against.
- Test 5 of `DataClassAcceptanceTest` (Kotlin's own `component1()` must not resolve through the TASTY view) **held as
  planned** — no Java-interop surprise this time, unlike Phase 3's `TopsKt` case. This is recorded because the plan
  explicitly asked whether this test held or needed replacing.
- `DataClassUnapplyAcceptanceTest`'s Test 4 was reworded (not literally as the plan's behavior spec described) from a
  wrong-typed-subpattern check to "a destructured field keeps its real TASTY type, not Any" — measured against real
  scalac, `case Point(a: String, b) =>` only produces an unreachable-pattern *warning*, never a hard error, so it cannot
  discriminate a real `unapply` from a stub one. The honest discriminator (`val bad: String = a` where `a` was
  destructured from an `Int` field, an unconditional assignment-type error) was used instead, with the substitution
  documented directly in the test file's own comment.

## Deviations from Plan

None requiring code changes. Two documented substitutions within the test suites themselves (both already captured above
and inline in the test files' own comments, per the plan's own instruction to record such findings prominently):

1. **[Plan-anticipated discriminator swap, not a Rule 1-4 deviation] Test 4 of `DataClassUnapplyAcceptanceTest`** — see
   "Decisions Made" above. The plan's own `<action>` block for Task 2 anticipated this exact class of finding for its
   Test 5 ("If real scalac resolves it anyway... replace this test with the honest discriminator... and record the
   finding prominently in the SUMMARY"); the same reasoning was applied here for Task 3's Test 4 when the
   originally-specified wrong-typed-pattern check proved to be a warning, not a compile error, on real scalac. No code
   outside the test file changed.
2. **[Confirmed non-issue] Test 5 of `DataClassAcceptanceTest`** — the `component1()`-rejection test was flagged by the
   plan as a candidate for this same kind of swap; it did not need one. Recorded per the plan's explicit request.

**Total deviations:** 0 requiring code changes; 2 documented test-content substitutions/confirmations, both pre-existing
in the already-committed test files and called out here as the plan's `<output>` section requires. **Impact on plan:**
None — both test classes fully satisfy the plan's must-haves and acceptance criteria; the substitutions strengthen
rather than weaken the acceptance evidence.

## Issues Encountered

A prior agent session stalled (no progress for 600s) immediately after confirming REQUIREMENTS.md was correctly
untouched, right before running the plan's final verification block. This close-out pass re-ran that verification fresh
rather than trusting the stalled session's conclusion:

- `./gradlew :kettle-mapper:test --tests "*DataClassMappingTest*"` — BUILD SUCCESSFUL, 13/13 tests, 0 failures
- `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test` — BUILD SUCCESSFUL (default `scalaTestVersion`)
- `./gradlew :kettle-compiler-plugin:test -PscalaTestVersion=3.3.8` — BUILD SUCCESSFUL
- Verified via JUnit XML reports: `DataClassAcceptanceTest` 8/8 tests, 0 failures/errors;
  `DataClassUnapplyAcceptanceTest` 6/6 tests, 0 failures/errors; `DataClassMappingTest` 13/13 tests, 0 failures/errors
- Verified no `kettle-compiler-plugin` test-results XML anywhere reports a failure — confirming no Phase 3 acceptance
  test regressed
- `git status --short` clean; working tree exactly matches the three already-landed commits

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `Point`'s companion now carries the complete measured `Mirror.Product` protocol surface (parent, `MirroredMonoType`,
  `fromProduct`), matching `EnumSynthesis`'s `Mirror.Sum` half — Phase 5's sealed-hierarchy work has a proven template
  for any further companion-protocol synthesis
- DATA-01's TASTY-representation half now has real-kotlinc-to-real-scalac acceptance evidence on both matrix legs
  (`3.3.8` and default), covering construction, every Product/case-class member, `Mirror.Of` summoning, `tasty-query`
  declared-name inspection, non-exposure of Kotlin's own synthetic members, rejection of undeclared members,
  interface-parent preservation, `val`/pattern destructuring, wrong-arity rejection, real field typing, identity-
  `unapply`, and nested destructuring
- **DATA-01 remains `[ ] Pending` in REQUIREMENTS.md — intentionally.** 04-09 must make `Point$.class` a real runtime
  carrier (actual `apply`/`unapply`/`copy`/`equals`/`hashCode`/`_1`/`_2`/`productArity` method bodies, not just
  TASTY-declared signatures) before DATA-01 can be marked complete. Any future session must not tick DATA-01 based on
  this plan's evidence alone.
- 04-06 remains the other unexecuted wave-3-adjacent plan before Phase 4 can proceed to 04-08/04-09

---
*Phase: 04-data-classes-enums*
*Completed: 2026-08-17*
