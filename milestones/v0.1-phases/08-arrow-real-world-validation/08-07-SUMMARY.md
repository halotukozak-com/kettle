---
phase: 08-arrow-real-world-validation
plan: 07
subsystem: tasty-emitter, mapper, model
tags: [nested-classes, companion-object, checkpoint-resolution, either, ior, arrow, sealed-hierarchy]

# Dependency graph
requires:
  - phase: 08-arrow-real-world-validation
    provides: "08-03's GO-WITH-CAVEAT ground-truth verdict on nested-class TASTY placement, and its explicit recommendation to model nested Arrow case classes as companion-object members rather than build an unmeasured SELECTtpt pickler node"
  - phase: 08-arrow-real-world-validation
    provides: "08-06's isGeneric gating precedent in mapDataClassCompanion, replicated here for nested-case-class companions"
provides:
  - "Scala3ObjectDef.nestedClasses/nestedObjects + Scala3ClassDef.owner: a nested case class lives entirely inside its outer class's companion object, ONE .tasty file, zero new pickler node kinds"
  - "KotlinToScala3Mapper maps public nested (non-inner) classes/interfaces to companion members, narrowing SealedHierarchySynthesis's refuse-to-seal rule from isTopLevel-only to a real childIsEmittable check"
  - "RuntimeBackingSpec.allFor(unit): one CASE_CLASS spec per nested case class, JVM-name $-joined through the owner chain, byte-identical to kotlinc's own nested-class naming"
  - "NestedSubtypeAcceptanceTest: real Kotlin nested sealed hierarchy (Either.Left/Right-shaped), real scalac, real JVM execution, real exhaustiveness checking — the phase's direct prerequisite for 08-08's Either/Ior acceptance"
affects: [08-08, 08-09, 08-11]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Owner$Inner is simultaneously kotlinc's real nested-class JVM name AND Scala's object-member flatname — the coincidence the entire companion-object model rests on, verified byte-for-byte against real kotlinc output"
    - "typeRef's type-parameter branch now routes its enclosing qualifier through the existing typeRef()/ownerReference() writers instead of a hardcoded package-rooted form — byte-identical output for top-level classes (GOLDEN_BOX_ASTS unchanged), correct owner-qualified chain for nested ones"
    - "nestedCaseCompanion mirrors mapDataClassCompanion's isGeneric gating exactly: apply/unapply always synthesized, Mirror.Product surface skipped entirely for a nested GENERIC data class (every Arrow target — Either.Left/Right, Ior.Left/Right/Both — is generic), since MirroredMonoType's generic-type TASTY shape has never been measured"
    - "SealedHierarchySynthesis.unrepresentableReason gained a childIsEmittable predicate (defaulted to old isTopLevel-only behavior for backward compat) — a non-top-level child is refused only when it genuinely won't be emitted, not merely because of its position"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NestedClassShapeAcceptanceTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedClassMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedSubtypeAcceptanceTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SealedHierarchyAcceptanceTest.kt

key-decisions:
  - "Companion-object-member placement chosen over the original plan's class-body/SELECTtpt approach — a CHECKPOINT-and-revision cycle (see Deviations), not a silent substitution"
  - "Nested case-class companions skip Mirror.Product entirely when generic (every Arrow target is), matching 08-06's isGeneric precedent rather than guessing at an unmeasured TASTY shape"
  - "Nested OBJECT/ENUM_CLASS declarations stay refused (NESTED_CLASS) — explicitly out of this plan's scope, only nested case classes needed for Either/Ior"
  - "ARROW-01/02/03 deliberately remain [ ] Pending in REQUIREMENTS.md — only 08-11 may tick ARROW IDs"

requirements-completed: []  # ARROW-01/02/03 deliberately left [ ] Pending -- only 08-11 may tick ARROW IDs

# Metrics
duration: multi-session (checkpoint escalation + plan revision + plan-check + execution across several interrupted/resumed sessions, see Deviations)
completed: 2026-08-28
---

# Phase 8 Plan 7: Nested Classes (Either/Ior Support) Summary

**Made public nested Kotlin case classes emittable by modeling them as members of their outer class's companion object — reusing the already-proven `ownerReference`/`ownerModuleTypeRef` machinery instead of building an unmeasured `SELECTtpt` pickler shape — unblocking `Either.Left`/`Either.Right`/`Ior.Left`/`Ior.Right`/`Ior.Both` for 08-08's real Arrow acceptance tests.**

## Performance

- **Completed:** 2026-08-28
- **Tasks:** 7 (Task 0 verdict recording through Task 7 full gate)
- **Sessions:** This plan went through a genuine checkpoint-and-revision cycle before execution could even start (see Deviations), then execution itself spanned several interrupted/resumed sessions (agent stall, host machine sleep) — all cleanly resumable because every task committed atomically.

## Accomplishments

- **Task 1 (`0a33137`):** `Scala3ObjectDef.nestedClasses`/`nestedObjects` and `Scala3ClassDef.owner` added to the
  model — a nested case class's own `packageName` stays the outer package (Task 1's invariant); its `owner`
  names the companion object hosting it.
- **Task 2 (`f735cf8`):** `moduleClass()` appends one `TYPEDEF`/`VALDEF`/`TYPEDEF$` triple per nested case class
  into the companion's own `TEMPLATE` — the exact order 08-03's `ArrowShapeGroundTruthTest` measured. `typeRef`'s
  type-parameter branch now routes its enclosing qualifier through the existing writers instead of a hardcoded
  package-rooted form (byte-identical for top-level classes, correct chain for nested ones — verified against
  frozen `GOLDEN_BOX_ASTS`). `JvmDescriptors` renders nested refs as real `Owner$Inner` JVM names. **Zero new
  node kinds; no `SELECTtpt`, no `ownerIsObject` discriminator.**
- **Task 3 (`575dfd9`):** `KotlinToScala3Mapper` maps public nested (non-inner) classes/interfaces to companion
  members, synthesizing an empty companion when Kotlin declares none. `nestedCaseCompanion` applies
  `mapDataClassCompanion`'s `isGeneric` gating — Mirror.Product skipped for every Arrow target since all are
  generic, pinned by a unit test asserting `mirrorParent`/`mirrorTypeAlias`/`mirrorMembers` are genuinely absent.
  `Scala3TypeMapping.ownerQualified` replaces the old dotted-name refusal with real owner-qualified mapping.
  `SealedHierarchySynthesis` gained a real `childIsEmittable` check, narrowing the refuse-to-seal rule from
  position-only to genuine emittability. Nine pre-existing kettle-mapper tests whose fixtures relied on the OLD
  refusal were updated (Rule 1) — whole `:kettle-mapper:test` green, 105 tests, 0 failures.
- **Task 4 (`fc2f315`):** `RuntimeBackingSpec.allFor(unit)` returns one `CASE_CLASS` spec per nested case class
  (JVM name `$`-joined through the owner chain, byte-identical to kotlinc's real nested-class naming);
  `Scala3TastyEmitter` writes one sidecar per spec; `RuntimeBackingPass` needed no change (already walks every
  sidecar independently).
- **Task 5 (`4916de5`):** `NestedClassMappingTest` (8 tests) and `NestedClassShapeAcceptanceTest` (4 tests, both
  matrix legs) — the real proof: `sealed trait Root` with two case-class children living entirely inside `Root`'s
  own companion (ONE `.tasty` file) constructed as `Root.Inner(...)`, pattern-matched exhaustively under
  `-Werror`, destructured via owner-qualified `unapply`, with a genuinely-diagnosed missing-case negative
  control. Two real bugs caught here, neither found by Tasks 2-4's own tests (see Deviations).
- **Task 6 (`9ea3692`):** `NestedSubtypeAcceptanceTest` (5 tests, both matrix legs) — rung-3 proof with applied
  type arguments on a nested subtype, real scalac compile under `-Werror`, real JVM execution, real
  exhaustiveness diagnosis for a missing case.
- **Task 7:** Full downstream gate green on both matrix legs, with the Phase 5 sealed-hierarchy suite (19 tests
  across `SealedHierarchyAcceptanceTest`/`NestedSealedHierarchyAcceptanceTest`/
  `MultiFileSealedHierarchyAcceptanceTest`) as the explicit regression canary — all 19 pass unmodified in
  behavior (one fixture text-updated, see Deviations).

## Task Commits

1. **Task 0/revision: checkpoint recorded, plan revised, re-verified** - `084a2c4`, `acccb96`, `61f44f6` (docs/fix)
2. **Task 1: model fields** - `0a33137` (feat)
3. **Task 2: pickler triples, zero new node kinds** - `f735cf8` (feat)
4. **Task 3: mapper + refuse-to-seal narrowing** - `575dfd9` (feat)
5. **Task 4: runtime backing** - `fc2f315` (feat)
6. **Task 5: shape/mapping tests + 2 Rule-1 fixes** - `4916de5` (test)
7. **Task 5 follow-up: SealedHierarchyAcceptanceTest fixture** - `8d8ee7c` (fix)
8. **Task 6: NestedSubtypeAcceptanceTest** - `9ea3692` (test)
9. **Task 7: full downstream gate** - this closing commit (docs)

## Files Created/Modified

See `key-files` in frontmatter.

## Decisions Made

See `key-decisions` in frontmatter.

## Deviations from Plan

**1. Genuine CHECKPOINT before any task executed (the major deviation this plan went through).** The ORIGINAL
plan text (written before 08-03's measurement was fully internalized) required a new, unmeasured `SELECTtpt`
type-projection pickler node kind for cross-file references to class-nested types — the same shape 08-03's own
SUMMARY explicitly recommended against building, since 08-03 could only partially measure it and the plan's
originally-proposed `Outer.Inner[String]` Scala syntax didn't even compile against real scalac. A gsd-executor
correctly identified this conflict and stopped rather than guess past it (`autonomous: false`'s intended
behavior). The plan was then revised (via gsd-planner, re-verified via gsd-plan-checker) to model nested Arrow
case classes as companion-object members instead — reusing already-proven machinery, zero new node kinds. The
plan-checker itself found two further issues in the revision (missing `isGeneric` gating on nested-companion
Mirror synthesis; stale STATE.md frontmatter), both fixed before execution began. This is exactly the
ground-truth-wins, escalate-rather-than-guess discipline this project's `autonomous: false` mechanism exists for.

**2. Two Rule-1 bugs caught only by Task 5's own tests, not Tasks 2-4's:**
- A pickler-level bug in a fixture derivation (caught and fixed straight through, no test regression).
- `KotlinToScala3Mapper.sealedChildMappingFailureReason` looked up every sealed child in
  `topLevelDeclsByFullName` (keyed by top-level declarations only) — a genuinely-nested, genuinely-mappable
  child (`Either.Left`) always missed that lookup and wrongly refused to seal the whole hierarchy, regardless of
  Task 3's own `childIsEmittable` gate. Fixed by returning `null` immediately for any non-top-level child instead
  of consulting the top-level-only map (a non-top-level child's mappability is already fully checked by
  `childIsEmittable`). Caught because `NestedClassMappingTest` was the first test to exercise an
  actually-nested, actually-mappable sealed child.

**3. `SealedHierarchyAcceptanceTest`'s `treeFixture` needed a one-line update (`8d8ee7c`).** Its nested `Leaf`
case class was originally written as an example of an unrepresentable nested class (Phase 5 era) — Task 3's own
intended effect (public nested case classes are now representable) made that premise stale, not broken. Marked
`Leaf` `private` so the fixture again hits a genuinely-unemittable child (Kotlin's own
`.filter { it.visibility == KVisibility.PUBLIC }` gate on `nestedClasses`), preserving the test's actual point
(refuse-to-seal fires) with the identical diagnostic text still asserted.

**4. Multiple session interruptions during execution** — an agent stall (harness watchdog, no progress for
600s) and a host-machine sleep mid-response both interrupted execution partway through. Both resumed cleanly
from the last atomic commit with no rework, per this project's established resumption discipline.

## Issues Encountered

None beyond what's documented in Deviations above — all resolved within this plan's own scope.

## User Setup Required

None - no external service configuration required.

## Full Downstream Gate Results

Both matrix legs run standalone, with real captured exit output:

- `-PscalaTestVersion=3.3.8`: `BUILD SUCCESSFUL in 5m 6s`, 46 actionable tasks, 0 `FAILED` occurrences.
- `-PscalaTestVersion=3.8.4`: `BUILD SUCCESSFUL in 4m 42s`, 46 actionable tasks, 0 `FAILED` occurrences.
- Phase 5 regression canary (`SealedHierarchyAcceptanceTest`/`NestedSealedHierarchyAcceptanceTest`/
  `MultiFileSealedHierarchyAcceptanceTest`): 19/19 `PASSED`, confirming no regression to existing sealed-hierarchy
  behavior.

## Next Phase Readiness

- `Either.Left`/`Either.Right`/`Ior.Left`/`Ior.Right`/`Ior.Both` are now emittable, sealable, pattern-matchable,
  and executable — 08-08's Either/Option/Ior acceptance tests can proceed against real vendored Arrow source
  without further mapper/pickler work for these types.
- **ARROW-01/ARROW-02/ARROW-03 deliberately remain `[ ]` Pending in REQUIREMENTS.md** — this plan closes a
  direct prerequisite for the Either/Ior halves of ARROW-02, but per this project's established
  multi-plan-requirements bookkeeping discipline, only 08-11 may tick ARROW IDs.
- No blockers for 08-08/08-10 (wave 6), which do not depend on any further work in this plan.

---
*Phase: 08-arrow-real-world-validation*
*Completed: 2026-08-28*
