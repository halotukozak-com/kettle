---
phase: 04-data-classes-enums
plan: 06
subsystem: kettle-tasty-emitter
tags: [tasty, pickler, enum, exhaustivity, scala3]
dependency-graph:
  requires: ["04-01", "04-02", "04-04"]
  provides: ["Scala3TreePickler enum-root and enum-companion pickling"]
  affects: ["04-08 (real Kotlin enum acceptance)", "04-09 (runtime backing for DATA-02)"]
tech-stack:
  added: []
  patterns:
    - "@Child annotation must be written as APPLY(TYPEAPPLY(SELECTin(NEW(tycon), <init>), TERMREF <case>))
      -- a term reference used in type-argument position, denoting its own singleton type -- never a
      flat ANNOTATION(tycon, TERMREF) pair. The flat form typechecks but crashes real dotc's own
      Annotation.Child.unapply exhaustivity extractor with scala.MatchError."
key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumShapeAcceptanceTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
decisions:
  - "The @Child annotation's case reference must be written as a TERMREF in type-argument position inside
    an APPLY(TYPEAPPLY(SELECTin(NEW(tycon), <init>), ...)) chain, not a bare term-level argument -- real
    dotc's Annotation.Child.unapply pattern-matches the tree shape itself for exhaustivity checking, and a
    flatter (but still typechecking) encoding crashes it with scala.MatchError."
  - "obj.enumCases pickle ahead of obj.methods/obj.values/obj.typeAliases in moduleClass's member list,
    per the plan's specified order."
metrics:
  duration: 55min
  completed: 2026-08-19
---

# Phase 4 Plan 06: Enum root and companion TASTY pickling, with a real-scalac exhaustivity proof Summary

`Scala3TreePickler` now writes a genuine Scala 3 enum shape -- `ENUM | SEALED | ABSTRACT` root extending
`scala.reflect.Enum` with one correctly-shaped `@Child` annotation per case, and a companion carrying flagged case `val`
s, the `MirroredMonoType` alias and the `values`/`valueOf`/`fromOrdinal`/`ordinal`
scaffolding -- and a real scalac 3.3.8/3.8.4 exhaustivity check proves the `@Child` metadata is genuinely read, not just
present.

## What Was Built

**Task 1 (enum root: flags, `scala.reflect.Enum` parent, `@Child` annotations).** The production code for this task had
already landed in commit `1d68652` (a `wip` commit made just before a machine-sleep interruption in a prior session):
`pickleClass` writes `ENUM`/`SEALED`/`ABSTRACT` in that order and an
`annotation()` function pickles one `ANNOTATION` node per `Scala3Annotation`. What was missing was the TDD
verification -- this task added five behavior tests to `Scala3TreePicklerTest` asserting the flag set against
`EnumGroundTruthTest.ENUM_ROOT_FLAG_TAGS`, the `scala.reflect.Enum` (not plain `scala.Enum`) parent, three ordered
`@Child` annotations, the `isEnum = false` no-op case, and `GOLDEN_BOX_ASTS` byte-identity. All five passed immediately
since the underlying encoding for flags/tycon was already correct -- see Task 3 for the one real defect this plan
actually found, in the annotation *argument* shape.

**Task 2 (enum companion: case vals, type alias, scaffolding).** `enumCases`/`typeAliases` were already fields on
`Scala3ObjectDef`, and `typeAlias()` was already wired into `moduleClass`'s members (shared plumbing from 04-04/04-07's
`MirroredMonoType` support for case classes). What was missing was the enum-case
`VALDEF` writer itself: added `enumCaseValDef()`/`enumCaseFlags()` (flags `CASE`, `STATIC`, `ENUM` -- the exact order
`EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS` measured) and wired
`obj.enumCases.map { enumCaseValDef(it) }` ahead of `methods`/`values`/`typeAliases` in `moduleClass`'s member list.
Five new tests cover ordinal-ordered flagged case VALDEFs, the `MirroredMonoType` alias's bare-type (non-`TEMPLATE`)
`TYPEDEF` shape, `values`' `APPLIEDtpt` result node, the `Mirror.Sum` parent shape, and a byte-identical regression for
a plain object with empty `enumCases`/`typeAliases` (captured as
`SOLO_PRE_ENUM_ASTS`, frozen the same way `GOLDEN_BOX_ASTS` freezes the class half).

**Task 3 (real-scalac acceptance, including exhaustivity).** Added `EnumShapeAcceptanceTest` (6 tests, mirroring
`CaseClassShapeAcceptanceTest`'s structure) proving: a hand-built enum typechecks under `-Werror`; the companion
scaffolding (`values`/`valueOf`/`fromOrdinal`, plus `c.ordinal` which resolves against
`scala.reflect.Enum`'s own inherited abstract instance member, not the companion's `Mirror.Sum`-shaped
`ordinal(x$0: Color): Int`) is callable; an exhaustive match over all three cases compiles clean under
`-Werror`; a non-exhaustive match (missing `BLUE`) is genuinely diagnosed by real scalac; an undeclared case fails to
resolve; and `tasty-query` sees the `Enum` parent plus every declared companion member.

## The One Real Finding: `@Child`'s argument must be a type-argument, not a term-argument

Writing the exhaustivity test first (TDD, RED before GREEN) immediately surfaced a genuine defect in the Task 1
production code that had landed in the earlier `wip` commit. The original `annotation()` wrote the case reference as a
**bare term-level argument**:

```
ANNOTATION(tycon=Child, TERMREF <case>)
```

This **typechecks fine** under plain compilation -- `@Child` resolves and the class compiles -- but as soon as a real
`match` triggers dotc's exhaustivity machinery, it **crashes with `scala.MatchError`** inside
`dotty.tools.dotc.core.Annotations$Annotation$Child$.unapply`, called from `SymDenotation.children`. That extractor
pattern-matches the annotation's own *tree shape*, not merely its resolved type, and requires:

```
Apply(TypeApply(Select(New(tycon), <init>), <singleton-type arg>), Nil)
```

i.e. `new Child[Red.type]()` -- the case reference must appear as a **type argument** to `Child`'s constructor call, not
a term-level value argument. This matches what `EnumGroundTruthTest`'s own KDoc recorded from real dotc output (an
`APPLY(TYPEAPPLY(SELECTin(NEW(...), <init>), TERMREFsymbol(...)))` chain)
-- the ground truth was right; the pickler's first attempt at reproducing it by name had silently dropped the
`TYPEAPPLY` wrapper and the `APPLY`'s empty-value-args shape.

**Fix:** `annotation()` now builds `APPLY(TYPEAPPLY(SELECTin(NEW(tycon), <init>), TERMREF <case>))`, with the case
reference (a `TERMREF <name> -> <owner reference>` by-name form, per invariant 1) placed as the
`TYPEAPPLY`'s type argument. A term reference used in type-argument position is TASTY's own encoding for
"the singleton type of this term" -- no separate `SingletonTypeTree` tag is needed. The constructor reference uses the
same `names.signedRef(<init>, Child's qualified name)` pattern `classParentApply` already uses for ordinary parent
constructor calls.

**With that fix confirmed by a real compile:** the non-exhaustive-match test (`Color.RED`/`Color.GREEN` only,
`BLUE` omitted) produces a genuine scalac diagnostic:

```
-- [E029] Pattern Match Exhaustivity Warning: ... match may not be exhaustive.
```

escalated to a hard failure under `-Werror`, and `assertFalse(ok.success)` plus the "exhaustiv"/"match"
content check both pass. The exhaustive three-case match compiles with `ok.success == true` and
`ok.output.isBlank() == true` (zero warnings). **The `@Child` exhaustivity metadata is proven live, not just
present** -- exactly the discriminator this plan's objective required, and the one place a naive "assert a byte tag
exists" test would have passed while shipping a pickler that crashes real scalac the moment a consumer actually
pattern-matches.

## Verification

- `./gradlew :kettle-tasty-emitter:test` -- green (default matrix leg, scalac 3.8.4)
- `./gradlew :kettle-tasty-emitter:test -PscalaTestVersion=3.3.8` -- green (LTS floor)
- `EnumShapeAcceptanceTest` individually green on both legs, including the exhaustive/non-exhaustive pair
- `ClassPickler.kt` -- zero-line diff (`git diff --stat` confirmed empty)
- `GOLDEN_BOX_ASTS` (class half) and the new `SOLO_PRE_ENUM_ASTS` (object half) both still byte-identical

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `@Child` annotation argument encoded as a term-level value instead of a type argument**

- **Found during:** Task 3's TDD RED step (the non-exhaustive/exhaustive match tests, before the fix)
- **Issue:** `annotation()` wrote `ANNOTATION(tycon, TERMREF <case>)` -- a flat, typechecking-but-semantically-wrong
  shape that crashed real dotc's `Annotation.Child.unapply` with `scala.MatchError` the moment exhaustivity checking ran
  (`SymDenotation.children`), rather than being silently ignored.
- **Fix:** Rebuilt the annotation body as `APPLY(TYPEAPPLY(SELECTin(NEW(tycon), <init>), TERMREF <case>))`, placing the
  case reference in type-argument position (`Child[Red.type]`), matching the tree shape real dotc's own exhaustivity
  extractor requires and reproducing (by name, per invariant 1) the exact node sequence `EnumGroundTruthTest` measured
  from real compiler output.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- **Commit:** `7b279a5`

No other deviations. Tasks 1 and 2's production shapes matched the plan's specification exactly once tested; this was
the one place a hand-written encoding diverged from what real scalac actually needed.

## Requirements

Per this plan's own objective: contributes to DATA-02 but **does not close it**. `.planning/REQUIREMENTS.md`
is intentionally left unchanged -- DATA-02 stays `[ ]` Pending. Closing it needs real Kotlin source driving the mapper
and pickler (04-08) and a runtime backing for the companion (04-09), per the pattern 04-07's SUMMARY already established
for DATA-01.

## Self-Check: PASSED

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` -- FOUND
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` -- FOUND
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumShapeAcceptanceTest.kt` -- FOUND
- commit `29a807b` (Task 1 tests) -- FOUND
- commit `d888906` (Task 2) -- FOUND
- commit `7b279a5` (Task 3 + annotation fix) -- FOUND
