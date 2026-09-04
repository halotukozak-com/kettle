---
phase: 05-sealed-hierarchies
plan: 01
subsystem: testing
tags: [tasty, scalac, sealed-trait, sealed-abstract-class, child-annotation, kotlin, dotc, ground-truth]

# Dependency graph
requires:
  - phase: 04-data-classes-enums
    provides: EnumGroundTruthTest scaffolding pattern (Compiled data class, compile() helper, AstNode extension
      helpers, measuredFlagTags()/collectNames() instruments) reused verbatim
provides:
  - "SEALED_TRAIT_ROOT_FLAG_TAGS, SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS, INTERMEDIATE_SEALED_FLAG_TAGS,
     CLASS_CHILD_ARGUMENT_TAGS, OBJECT_CHILD_ARGUMENT_TAGS -- five frozen, real-scalac-measured TASTY
     constants 05-03's pickler must reproduce byte-for-byte"
  - "Real-compiler answers to all three of 05-RESEARCH.md's MEDIUM-confidence open questions"
affects: [05-03-sealed-pickler, 05-04-sealed-mapper, 05-06-sealed-verification]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Ground-truth-first: every sealed-hierarchy TASTY byte shape is measured from a real, pinned scalac
       compile before any production pickler code is written -- extends the same pattern
       CaseClassGroundTruthTest/EnumGroundTruthTest already established for Phase 4"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedGroundTruthTest.kt
  modified: []

key-decisions:
  - "SEALED_TRAIT_ROOT_FLAG_TAGS confirmed as [SEALED, TRAIT] -- SEALED precedes TRAIT, exactly as
     05-RESEARCH.md predicted and the reverse of Scala3TreePickler.pickleClass()'s current hardcoded
     TRAIT, CASE, ENUM, SEALED, ABSTRACT order for this combination"
  - "SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS confirmed as [SEALED, ABSTRACT], with no ENUM and no TRAIT --
     matches the by-analogy prediction from the already-proven enum root shape"
  - "CLASS_CHILD_ARGUMENT_TAGS confirmed as [TYPEREF, TERMREFpkg] -- a class-shaped @Child argument is a
     plain package-qualified TYPEREF, never the TERMREF-in-TYPEAPPLY shape Phase 4 built for enum cases"
  - "INTERMEDIATE_SEALED_FLAG_TAGS confirmed identical to SEALED_TRAIT_ROOT_FLAG_TAGS -- an intermediate
     sealed node is flagged exactly like a root, so 05-04's mapper needs no 'is this the root?' special case"
  - "OBJECT_CHILD_ARGUMENT_TAGS confirmed as a plain by-name TERMREF (not TERMREFsymbol) -- a top-level
     case object child needs none of EnumSynthesis's companion-owner (THIS + module-TYPEREF) machinery;
     real dotc's own dump reused an already-interned TERMREFpkg for the qualifier via a SHAREDtype
     back-reference (an artifact of dotc's own interning order, not a shape 05-03 needs to replicate),
     accepted the same way EnumGroundTruthTest already accepts SHAREDtype/fresh-node alternation for the
     values result type's Array tycon"
  - "Direct-children-only @Child scoping confirmed recursive with zero extra logic: NestedChild's own
     @Child list contains exactly NestedLeaf (never OtherNestedChild), and Nested's own @Child list covers
     NestedChild + OtherNestedChild but never NestedLeaf"

patterns-established: []

requirements-completed: []  # Deliberate -- this is a measurement-only plan; SEALED-01/02/03 remain [ ] Pending, only 05-06 may close them

# Metrics
duration: 35min
completed: 2026-08-25
---

# Phase 5 Plan 1: Sealed Hierarchy Ground Truth Summary

**Five frozen, real-scalac-measured TASTY constants (SEALED_TRAIT_ROOT_FLAG_TAGS, SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS, INTERMEDIATE_SEALED_FLAG_TAGS, CLASS_CHILD_ARGUMENT_TAGS, OBJECT_CHILD_ARGUMENT_TAGS) in `SealedGroundTruthTest.kt`, answering all three of 05-RESEARCH.md's open questions against real scalac 3.3.8/3.8.4 -- zero production code touched.**

## Performance

- **Duration:** ~35 min
- **Completed:** 2026-08-25
- **Tasks:** 2 completed
- **Files modified:** 1 (new test file only)

## Accomplishments

- Measured a plain `sealed trait` root's flag order: `SEALED` precedes `TRAIT`, confirming 05-RESEARCH.md
  Pitfall 2's prediction and the reverse of `Scala3TreePickler.pickleClass()`'s current hardcoded order for
  this untested combination
- Measured a `sealed abstract class` root's flag set (`SEALED`, `ABSTRACT`, no `ENUM`, no `TRAIT`) --
  05-RESEARCH.md Open Question 3, resolved
- Measured the class-shaped `@Child` argument node path for a case-class sealed child: a plain
  `TYPEREF <simple> -> TERMREFpkg <package>`, distinct from Phase 4's `TERMREF`-based enum-case term shape
  (05-RESEARCH.md Pitfall 1, independently reconfirmed)
- Measured that an intermediate sealed node (itself a subclass of a sealed parent, and itself sealed)
  carries identical root-shaped flags, and that `@Child` scoping is direct-children-only at every level with
  zero transitive-closure leakage in either direction
- Measured the top-level `case object` `@Child` argument shape (05-RESEARCH.md Open Question 1, previously
  unmeasured): a plain by-name `TERMREF <name>`, not `TERMREFsymbol` -- simpler than the companion-owned
  enum-case shape Phase 4 built, needing no `THIS`/module-`TYPEREF` owner chain at all

## Task Commits

Each task was committed atomically:

1. **Task 1: Freeze the flat sealed-trait and sealed-abstract-class root shapes** - `cfd7232` (test)
2. **Task 2: Freeze the multi-level and object-child shapes** - `7808bde` (test)

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedGroundTruthTest.kt` - New ground-truth test
  class (6 tests, both matrix legs green) freezing five real-scalac-measured TASTY constants for 05-03's
  pickler to reproduce; zero `src/main` files touched anywhere in the repo

## Decisions Made

See `key-decisions` in frontmatter above -- all five are direct real-compiler measurements, not assumptions.
No architectural decisions were needed; this plan's entire scope is instrumentation and measurement.

## Deviations from Plan

None - plan executed exactly as written. Every constant's real-measured value matched the value 05-RESEARCH.md's
own Code Examples predicted by analogy or direct measurement, with one clarification recorded in the KDoc/test
rather than a code change: the `OBJECT_CHILD_ARGUMENT_TAGS` qualifier's real-dotc dump used a `SHAREDtype`
address back-reference (reusing an already-interned `TERMREFpkg` for `kettle.ref`, written first for the
`Loaded` class-shaped `@Child` entry in the same fixture) rather than a fresh `TERMREFpkg`. This is an
address-reuse artifact of dotc's own interning order within that one fixture, not a shape Kettle's own
by-name-only pickler (Scala3TreePickler invariant 1: no address back-references) needs to replicate -- the
test accepts either form for the qualifier tag (never weakening the `TERMREF` argument-tag assertion itself),
exactly mirroring the precedent `EnumGroundTruthTest` already established for the `values` result type's
`Array` tycon (`SHAREDtype`/fresh-`TYPEREF` alternation).

## Issues Encountered

One `./gradlew :kettle-tasty-emitter:test` invocation against the `-PscalaTestVersion=3.8.4` leg hit a Gradle
daemon `java.io.EOFException` after all 6 tests had already reported PASSED (confirmed via the JUnit XML
report: `tests="6" failures="0" errors="0"`) -- transient daemon/JVM-fork resource contention from this
Wave-1 plan running concurrently alongside 05-02's own parallel Gradle builds in the same working tree, not a
real test or build failure. A clean rerun immediately after produced `BUILD SUCCESSFUL` with the identical 6
PASSED results.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- All five frozen constants (`SEALED_TRAIT_ROOT_FLAG_TAGS`, `SEALED_ABSTRACT_CLASS_ROOT_FLAG_TAGS`,
  `INTERMEDIATE_SEALED_FLAG_TAGS`, `CLASS_CHILD_ARGUMENT_TAGS`, `OBJECT_CHILD_ARGUMENT_TAGS`) are committed
  and ready for 05-03's pickler implementation to target
- 05-RESEARCH.md's three MEDIUM-confidence open questions (object-child shape, flag order, sealed-abstract-
  class root shape) are all now HIGH-confidence, real-scalac-measured facts
- `SEALED-01`/`SEALED-02`/`SEALED-03` deliberately remain `[ ]` Pending in `.planning/REQUIREMENTS.md` per
  this plan's own scope -- this plan measures, it does not implement; only 05-06 may close those requirements
- No blockers for 05-02/05-03/05-04 (running in parallel or subsequently) -- this plan touched zero
  production code and zero files outside its own new test file

---
*Phase: 05-sealed-hierarchies*
*Completed: 2026-08-25*

## Self-Check: PASSED

- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SealedGroundTruthTest.kt
- FOUND: cfd7232 (test(05-01): freeze flat sealed-trait and sealed-abstract-class root shapes)
- FOUND: 7808bde (test(05-01): freeze multi-level and object-child sealed hierarchy shapes)
