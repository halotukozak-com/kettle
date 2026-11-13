---
phase: 05-sealed-hierarchies
plan: 03
subsystem: testing
tags: [tasty, scalac, sealed-trait, sealed-abstract-class, child-annotation, kotlin, dotc, pickler]

# Dependency graph
requires:
  - phase: 05-sealed-hierarchies
    provides: "05-01's five frozen SealedGroundTruthTest constants (SEALED_TRAIT_ROOT_FLAG_TAGS,
      SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS, CLASS_CHILD_ARGUMENT_TAGS, OBJECT_CHILD_ARGUMENT_TAGS) --
      this plan's pickler implements strictly against these measured values"
provides:
  - "Scala3Annotation.typeArgument (class-shaped @Child) and Scala3Annotation.termArgumentPackage
     (top-level term-shaped @Child), additive alongside the unchanged Phase 4 termArgumentOwner shape"
  - "Scala3TreePickler.childArgument() -- branches annotation()'s TYPEAPPLY argument node on which of the
     three Scala3Annotation shapes is present"
  - "pickleClass()'s flags block reordered to CASE, ENUM, SEALED, TRAIT, ABSTRACT -- reproduces every
     measured flag-tag combination including the previously-untested sealed-trait-root case"
  - "SealedShapeAcceptanceTest -- real-scalac, live-exhaustiveness proof for a sealed trait, a sealed
     abstract class, and a top-level-object child, on both matrix legs"
affects: [05-04-sealed-mapper, 05-06-sealed-verification]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "childArgument() helper: a single branch point for @Child's TYPEAPPLY-position argument node,
       keeping annotation()'s SELECTin/TYPEAPPLY/APPLY scaffolding and name-table intern order shared
       across all three argument shapes"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedShapeAcceptanceTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt

key-decisions:
  - "Flag order VERDICT: reordered pickleClass()'s flags block from TRAIT, CASE, ENUM, SEALED, ABSTRACT to
     CASE, ENUM, SEALED, TRAIT, ABSTRACT -- exactly as 05-01 measured (SEALED precedes TRAIT) and
     05-RESEARCH.md predicted. No already-emitted shape (plain trait, case class, enum root) combines
     TRAIT with any other flag, so the reorder changes zero existing byte output; verified by a frozen
     pre-05-03 byte constant (ENUM_CHILD_PRE_05_03_ASTS) plus GOLDEN_BOX_ASTS/SOLO_PRE_ENUM_ASTS staying
     byte-identical"
  - "The top-level-object term @Child shape (TERMREF <name> -> TERMREFpkg <package>, Kettle's own by-name
     form) was accepted by real scalac on BOTH matrix legs -- SealedShapeAcceptanceTest's Result/Loaded/
     Loading hierarchy proves an object child both typechecks AND participates in live exhaustiveness"
  - "Zero deviation from 05-RESEARCH.md Pitfall 1's predicted TYPEREF argument shape for class children --
     the class-shaped @Child argument is exactly the plain TYPEREF -> TERMREFpkg pair 05-01 measured, with
     no TERMREF ever written for a class child"
  - "A case class extending a sealed ABSTRACT CLASS (not a trait) parents through the classParent slot
     (e.g. Num's classParent = Expr, not java.lang.Object) -- distinct from a case class extending a
     sealed TRAIT, which parents through classParent = Object plus a traitParents mixin entry"

patterns-established:
  - "childArgument(): the single place @Child's TYPEAPPLY-position argument varies by Scala3Annotation
     shape; annotation()'s own SELECTin/TYPEAPPLY/APPLY scaffolding and intern order (typeTree, then
     ctorRef, then the argument's own names) are shared and unchanged across all three shapes"

requirements-completed: []  # Deliberate -- SEALED-01/02/03 stay [ ] Pending; only 05-06 (real Kotlin source) may close them, per this plan's own success_criteria

# Metrics
duration: 70min
completed: 2026-08-25
---

# Phase 5 Plan 3: Sealed Hierarchy Pickler Summary

**`Scala3TreePickler` now writes class-shaped and top-level-object `@Child` arguments and a corrected `SEALED`-before-`TRAIT` flag order, proven by real scalac to give live exhaustiveness for a sealed trait, a sealed abstract class, and an object child.**

## Performance

- **Duration:** ~70 min
- **Completed:** 2026-08-25
- **Tasks:** 3 completed
- **Files modified:** 5 (4 modified, 1 created)

## Accomplishments

- `Scala3Annotation` gained two new, additive, mutually-exclusive argument shapes (`typeArgument` for a
  class child, `termArgumentPackage` + `termArgumentName` for a top-level object child) alongside the
  unchanged Phase 4 companion-owned term shape, with three invariants enforcing exclusivity
- `Scala3TreePickler.pickleClass()`'s flags block reordered to `CASE, ENUM, SEALED, TRAIT, ABSTRACT`,
  settling the TRAIT/SEALED ordering question 05-01 measured, with zero change to any already-emitted
  shape (verified by a frozen pre-change byte constant)
- `annotation()` refactored to delegate its TYPEAPPLY-position argument node to a new `childArgument()`
  helper, branching cleanly on all three `Scala3Annotation` shapes while preserving the exact name-table
  intern order 03-03 established
- `SealedShapeAcceptanceTest` (6 tests, both matrix legs) proves, through real scalac: a sealed trait
  hierarchy typechecks and is exhaustiveness-checked under `-Werror`; a sealed ABSTRACT CLASS root
  (not a trait) is accepted and exhaustiveness-checked; a top-level object child participates in live
  exhaustiveness exactly like a class child; and a discriminator (`NeverDeclared`) proves the TASTY is
  really read, not silently ignored
- Phase 2/3/4 golden bytes (`GOLDEN_BOX_ASTS`, `SOLO_PRE_ENUM_ASTS`) and `ClassPickler.kt` all stayed
  byte-identical / zero-diff

## Task Commits

Each task was committed atomically:

1. **Task 1: Two @Child argument shapes in Scala3Annotation** - `dee8fea` (feat)
2. **Task 2: Pickle the class-shaped and top-level-term @Child arguments, and settle the flag order** - `79d584d` (feat)
3. **Task 3: Real-scalac acceptance for a hand-built sealed hierarchy** - `2c7a0cc` (test)

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - `Scala3Annotation` gained
  `typeArgument`/`termArgumentPackage`, three invariants, extended KDoc; `Scala3ClassDef`'s annotations
  invariant message updated for Phase 5
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt` - 8 new tests covering all three
  argument shapes and their rejection cases
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - flags block
  reordered; `annotation()` refactored around a new `childArgument()` helper; class KDoc extended
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` - 6 new tests
  asserting flag order against `SealedGroundTruthTest`'s frozen constants by reference and byte-identity
  for the unchanged Phase 4 path
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedShapeAcceptanceTest.kt` - new: real-scalac
  acceptance for three hand-built hierarchies (Shape/Circle/Square, Result/Loaded/Loading, Expr/Num/Neg)

## Decisions Made

See `key-decisions` in frontmatter above. The flag-order verdict, the object-child real-scalac acceptance,
and the case-class-extending-a-sealed-abstract-class parenting shape are all direct measurements/
observations made while executing this plan, not assumptions.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Expr needed a second child (Neg) to prove a real non-exhaustive-match diagnostic**
- **Found during:** Task 3 (`SealedShapeAcceptanceTest`)
- **Issue:** The plan's own action text for the sealed-abstract-class test says "a match with zero branches
  for Num is diagnosed." A truly empty `match { }` in Scala 3 is a **parser** error (`'case' expected, but
  '}' found`), not a semantic exhaustivity diagnostic — with only one child (`Num`), any syntactically valid
  non-empty match is automatically exhaustive, so there is no way to produce a genuine non-exhaustive-match
  diagnostic against a single-child sealed abstract class.
- **Fix:** Added a second child `Neg` (case class extending `Expr`) purely so a match covering `Num` but not
  `Neg` is both syntactically valid and genuinely non-exhaustive. The exhaustive-match test now covers both
  `Num` and `Neg`; the non-exhaustive-match test covers only `Num`.
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedShapeAcceptanceTest.kt`
- **Verification:** All 6 tests pass on both matrix legs (`-PscalaTestVersion=3.3.8` and `=3.8.4`)
- **Committed in:** `2c7a0cc` (Task 3 commit)

---

**Total deviations:** 1 auto-fixed (1 Rule-1 bug fix)
**Impact on plan:** Necessary to make the sealed-abstract-class exhaustiveness proof syntactically
constructible in real Scala 3; no scope creep, no architectural change.

## Issues Encountered

A concurrent process in this same working directory drifted the on-disk (working-tree, not committed)
content of `Scala3TreePicklerTest.kt` and roughly 50 unrelated files (`.planning/` docs plus a few
kettle-tasty-emitter/kettle-compiler-plugin files outside this plan's scope) back to an older, pre-Phase-5
state mid-execution. `git diff --cached` confirmed the git index/HEAD were never affected — only the
working-tree copy of these files drifted — so no committed work was at risk. `Scala3TreePicklerTest.kt` was
restored from `git checkout HEAD --` (safe, since HEAD already held this plan's own tested, committed
content) before continuing to Task 3; the other, unrelated drifted files were deliberately left untouched
since they are out of this plan's scope and may belong to another concurrent process. Worth flagging to the
orchestrator: something is writing stale content into tracked files in this working directory outside of
git operations.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `Scala3TreePickler` can now pickle a complete sealed-hierarchy TASTY shape (sealed trait, sealed abstract
  class, class-shaped and object-shaped `@Child` arguments) proven accepted and exhaustiveness-checked by
  real scalac on both matrix legs
- `SEALED-01`/`SEALED-02`/`SEALED-03` deliberately remain `[ ]` Pending in `.planning/REQUIREMENTS.md` per
  this plan's own scope (hand-built fixtures only, no Kotlin source involved) — confirmed unchanged after
  this plan's execution
- 05-04 (the sealed-hierarchy mapper, KModule -> Scala3SourceUnit) can now drive this pickler with
  genuine Kotlin-derived `KSealedSubclass` data (05-02) targeting the exact `Scala3Annotation`/flag shapes
  this plan implemented
- No blockers for 05-04/05-05/05-06

---
*Phase: 05-sealed-hierarchies*
*Completed: 2026-08-25*

## Self-Check: PASSED

- FOUND: kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
- FOUND: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedShapeAcceptanceTest.kt
- FOUND: dee8fea (feat(05-03): add class-shaped and top-level-term @Child argument shapes to Scala3Annotation)
- FOUND: 79d584d (feat(05-03): pickle class-shaped and top-level-term @Child arguments, reorder SEALED before TRAIT)
- FOUND: 2c7a0cc (test(05-03): real-scalac acceptance for hand-built sealed trait, sealed abstract class, and object-child hierarchies)
