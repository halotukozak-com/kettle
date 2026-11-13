---
phase: 22-extensions-context-params-mirror-version-skew-policy
plan: 03
subsystem: testing
tags: [rung-3, mirror, mirror-productof, mirror-sumof, cparity-05, kettle-consumer, both-legs, falsifiability-pin]

# Dependency graph
requires:
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "21-01's dataEnumSealedFixture jar (kettle.dataenum.Money data class; Shape/Circle/Polygon/
      Square/Triangle two-level sealed hierarchy) and 21-03's real kettle-consumer DerivedJarAssembler --
      reused verbatim here, fixture SHAPES only, no re-citation of 21-04's opportunistic Mirror proof"
  - phase: 22-extensions-context-params-mirror-version-skew-policy
    provides: "22-01/22-02's mapper/emitter deltas touch only extension/context-parameter/operator-alias
      paths -- the Phase 4/9 case-class + sealed-hierarchy Mirror-surface synthesis is byte-unchanged"
provides:
  - "MirrorFormalValidationTest -- CPARITY-05's OWN dedicated, both-legs rung-3 evidence: a NEW test class
    (independent copy of the derived() helper, never importing or depending on DataEnumSealedProofTest)
    that derives and EXECUTES scala.deriving.Mirror.ProductOf[Money] (both fields round-trip) and
    Mirror.SumOf[Shape].ordinal (measured, discriminating) from a plain published jar via the real
    assembler, on Scala 3.3.8 then 3.8.4, strictly sequential"
  - "A standing, falsifiable filesystem pin of the ACCURATE 'no hand-rolled Mirror' invariant: (a) zero
    scala.deriving.Mirror instance declarations in any module's src/main; (b) the set of
    mapper/emitter/model src/main files referencing the Mirror API equals a measured 10-file baseline"
affects: [22-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "When a plan's stated acceptance grep ('grep Mirror <src/main> returns nothing') rests on a false
      premise -- Kettle DOES deliberately synthesize the standard companion Mirror surface
      (MirroredMonoType alias + scala.deriving.Mirror.Product/Sum marker parent) -- pin the ACCURATE
      invariant instead: no hand-rolled Mirror *instance* + a baseline file-set for the surface synthesis
      sites, so the standing claim is both true and falsifiable."

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MirrorFormalValidationTest.kt
  modified: []

key-decisions:
  - "Mirror.SumOf[Shape].ordinal re-measured independently here rather than copying 21-04's recorded
    value: Circle(1) => 1, Square(2) => 0 on BOTH legs (Square is a Polygon, so it resolves to the
    Polygon child slot -- a different concrete Int than Circle's, proving ordinal genuinely
    discriminates cases rather than degenerating to a constant)."
  - "Test 6 ('zero Kettle-authored Mirror code') was reframed from the plan's literal 'grep Mirror
    returns nothing' -- that phrasing is inaccurate and always was. Kettle's mapper/emitter deliberately
    synthesize the standard companion Mirror SURFACE. The test now pins the accurate invariant: no
    hand-rolled Mirror INSTANCE anywhere in src/main, plus a 10-file baseline for the surface-synthesis
    sites. See Deviations."
  - "This plan ticks NO requirement IDs (requirements: []); 22-07 ticks CPARITY-05 citing THIS class."

patterns-established:
  - "A phase's dedicated formal-validation plan produces its own test class + its own measured evidence
    even when a prior phase already proved the same capability opportunistically -- the prior proof stays
    valid but explicitly uncited for the requirement tick."

requirements-completed: []

# Metrics
duration: ~20min
completed: 2026-09-05
---

# Phase 22 Plan 03: CPARITY-05 Mirror Formal Validation Summary

**`MirrorFormalValidationTest` -- a new, dedicated test class independent of Phase 21's opportunistic proof -- derives and EXECUTES `scala.deriving.Mirror.ProductOf[Money]` (both fields round-trip: `amount == 11`, `currency == "USD"`) and `scala.deriving.Mirror.SumOf[Shape].ordinal` (measured `Circle(1) => 1`, `Square(2) => 0`, discriminating) from a plain published jar via the real `kettle-consumer` assembler, green on Scala 3.3.8 then 3.8.4 strictly sequential, with zero hand-rolled Mirror instances anywhere in production and the Mirror-surface synthesis pinned to a measured 10-file baseline.**

## Performance

- **Duration:** ~20 min
- **Tasks:** 1/1 complete
- **Files modified:** 1 (1 new test class, no production code, no build change)

## Accomplishments

- **`MirrorFormalValidationTest`** (6 tests, `dev.kettle.testkit.consumer`), driving the REAL
  `dev.kettle.consumer.DerivedJarAssembler` over the unchanged Phase 21 `dataEnumSealedFixture` jar:
  - **Assembly sanity:** zero front-end diagnostics, zero runtime-backing skips.
  - **`Mirror.ProductOf`, field 1:** `summon[scala.deriving.Mirror.ProductOf[Money]].fromProduct((11,
    "USD")).asInstanceOf[Money].amount` executes to `11`.
  - **`Mirror.ProductOf`, field 2:** the same `fromProduct` result's `.currency` executes to `"USD"` --
    **both** fields round-trip, not just the first.
  - **`Mirror.SumOf`, ordinal:** `summon[scala.deriving.Mirror.SumOf[Shape]].ordinal(Circle(1))` executes
    to a concrete `Int` -- asserted as an `Int`, the value **measured** (not a copied literal).
  - **`Mirror.SumOf`, discrimination:** `ordinal(Square(2))` executes to a **different** concrete `Int`
    than `ordinal(Circle(1))` -- proving ordinal genuinely discriminates cases.
  - **Standing falsifiability pin** (reframed -- see Deviations): (a) no `scala.deriving.Mirror` instance
    is declared in any module's `src/main`; (b) the set of `kettle-mapper`/`kettle-tasty-emitter`/
    `kettle-model` `src/main` files that reference the `Mirror` API equals a measured 10-file baseline.
- The `derived(tmp)` helper is an **independent copy** of `DataEnumSealedProofTest`'s helper *shape* --
  same production assembler, same fixture jar -- in this new file; it never imports, calls into, or
  depends on `DataEnumSealedProofTest`, and that file was not edited.
- The class KDoc states explicitly that **this class's existence is what lets 22-07 tick CPARITY-05**;
  `DataEnumSealedProofTest`'s own Mirror tests remain valid but deliberately uncited for that requirement.
- **Both Scala 3 matrix legs, strictly sequential** (no `BUSY` Gradle daemon before starting):
  `MirrorFormalValidationTest` 6/6 on 3.3.8, then 6/6 on 3.8.4 (XML timestamp `2026-09-05T16:52:51Z`).
  Regression guard: `DataEnumSealedProofTest` **10/10 on both legs** (`--rerun`, 3.8.4 XML timestamp
  `2026-09-05T16:53:32Z`, strictly later), unedited.

## Measured Evidence (recorded verbatim per this plan's own output spec)

### `Mirror.ProductOf[Money]` round-tripped field values (identical both legs)

| Expression | Value |
|---|---|
| `summon[Mirror.ProductOf[Money]].fromProduct((11, "USD")).asInstanceOf[Money].amount` | `11` |
| `...fromProduct((11, "USD")).asInstanceOf[Money].currency` | `"USD"` |

Both fields of the 2-arity data class round-trip through `fromProduct` -- not merely the first.

### Measured `Mirror.SumOf[Shape]` ordinals, per leg

```
[MirrorFormalValidationTest] measured Mirror.SumOf[Shape].ordinal(Circle(1)) on Scala 3.3.8: 1
[MirrorFormalValidationTest] measured Mirror.SumOf[Shape] ordinals on Scala 3.3.8: Circle(1)=1 Square(2)=0
[MirrorFormalValidationTest] measured Mirror.SumOf[Shape].ordinal(Circle(1)) on Scala 3.8.4: 1
[MirrorFormalValidationTest] measured Mirror.SumOf[Shape] ordinals on Scala 3.8.4: Circle(1)=1 Square(2)=0
```

- `Circle(1) => 1` on BOTH 3.3.8 and 3.8.4 -- matches 21-04's independently-recorded value, but
  *re-measured here*, not assumed (`Circle` is `Shape`'s second `@Child` in
  `SealedHierarchySynthesis.childAnnotations`' emission order).
- `Square(2) => 0` on BOTH legs -- `Square` is a `Polygon`, and `Polygon` is `Shape`'s first `@Child`, so
  the value resolves to the `Polygon` slot: a **different concrete Int** than `Circle`'s, proving the
  generated `ordinal` genuinely discriminates rather than degenerating to a constant.

### The "zero Kettle-authored Mirror code" grep -- actual result (NOT empty; see Deviations)

`grep -rn "Mirror" kettle-mapper/src/main kettle-tasty-emitter/src/main kettle-model/src/main` returns
**~40 matches**, not nothing. They are all either (a) KDoc/comment references, or (b) deliberate synthesis
of the **standard companion `Mirror` surface** every native Scala 3 case class / enum carries:

```
kettle-mapper/.../CaseClassSynthesis.kt:152:   fun mirrorParent(): Scala3TypeRef = Scala3TypeRef.MIRROR_PRODUCT
kettle-mapper/.../CaseClassSynthesis.kt:154:   fun mirrorTypeAlias(selfType): Scala3TypeAlias = Scala3TypeAlias("MirroredMonoType", selfType)
kettle-mapper/.../CaseClassSynthesis.kt:156:   fun mirrorMembers(selfType): List<Scala3DefDef> = ...
kettle-mapper/.../KotlinToScala3Mapper.kt:476:  typeAliases = listOf(Scala3TypeAlias("MirroredMonoType", selfType)),
kettle-model/.../Scala3Tree.kt:102-104:        val MIRROR / MIRROR_PRODUCT / MIRROR_SUM : Scala3TypeRef
kettle-tasty-emitter/.../CaseClassRuntimeBacking.kt:44: const val MIRROR_PRODUCT_INTERNAL_NAME = "scala/deriving/Mirror$Product"
kettle-tasty-emitter/.../EnumRuntimeBacking.kt:55:      const val MIRROR_SUM_INTERNAL_NAME = "scala/deriving/Mirror$Sum"
```

This surface (the `MirroredMonoType` alias + `scala.deriving.Mirror.Product`/`Mirror.Sum` marker parent +
the erased internal names for the runtime-backing bridge) is *what makes* `summon[Mirror.Of[...]]`
resolve on the consumer side -- every shape measured against real scalac in Phase 4's ground-truth tests.
There is **no hand-rolled `Mirror` instance and no `fromProduct`/`ordinal` derivation logic** anywhere:
scalac still synthesizes the actual `given Mirror` at the consumer site from the pickled companion
surface, exactly as for a native case class. That is the accurate invariant Test 6 now pins.

### Falsifiability pin -- measured baseline (Test 6, part b)

The 10 `src/main` files referencing the `Mirror` API (`Mirror` token, excluding the English word
"Mirrors"):

```
kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/EnumSynthesis.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt
kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/EnumRuntimeBacking.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
```

Part (a): `given/object/class/new ... scala.deriving.Mirror` -- **zero matches** across every module's
`src/main`.

### Boundary checks (this plan added no production code)

- `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'` -- **EMPTY**.
- `git diff --stat -- .planning/REQUIREMENTS.md` -- **EMPTY** (this plan ticks nothing).
- `grep -c "Mirror.ProductOf" MirrorFormalValidationTest.kt` == `9` (>= 1). `grep -c "Mirror.SumOf"` == `11` (>= 1).

### Both-legs counts

| Test class | 3.3.8 | 3.8.4 |
|---|---|---|
| `MirrorFormalValidationTest` | 6/6 | 6/6 |
| `DataEnumSealedProofTest` (regression, unedited) | 10/10 | 10/10 |

Strictly sequential, single Gradle invocation at a time; no `BUSY` daemon confirmed via `./gradlew --status`.

## Task Commits

1. **Task 1: CPARITY-05's own Mirror.ProductOf/Mirror.SumOf formal validation, both legs** - `1db15e4` (test)

**Plan metadata:** commit for this SUMMARY/STATE update follows separately.

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MirrorFormalValidationTest.kt` - new, 6 tests,
  drives the real `kettle-consumer` `DerivedJarAssembler` end to end. No build change (the
  `dataEnumSealedFixture.jar` system property and `:kettle-consumer` test dependency were already wired by
  Phase 21).

## Decisions Made

See `key-decisions` in frontmatter. In short: `Mirror.SumOf` ordinals re-measured independently
(`Circle(1)=1`, `Square(2)=0`, both legs); Test 6 reframed from the plan's inaccurate literal grep to the
accurate "no hand-rolled Mirror instance + confined surface-synthesis baseline" invariant; this plan ticks
no requirement IDs.

## Deviations from Plan

### 1. [Rule 1 - false premise in the plan's acceptance criterion] "grep Mirror returns nothing" is inaccurate

- **Found during:** Task 1, first run of Test 6 (the "zero Kettle-authored Mirror code" check).
- **Issue:** The plan's `must_haves` truth #3 and Task 1 acceptance criterion both assert that
  `grep -rn "Mirror" kettle-mapper/src/main kettle-tasty-emitter/src/main kettle-model/src/main` returns
  nothing. It returns **~40 matches**. Kettle's mapper/emitter **deliberately** synthesize the standard
  companion `Mirror` surface (`CaseClassSynthesis.mirrorParent`/`mirrorTypeAlias`/`mirrorMembers`,
  `EnumSynthesis`'s `Mirror.Sum` scaffolding, the `MIRROR*` `Scala3TypeRef` constants, the
  `scala/deriving/Mirror$Product|Sum` erased internal names for the runtime-backing bridge) -- this has
  been true since Phase 4 and is *what makes* `summon[Mirror.Of[...]]` resolve. Prior phases' shorthand
  "zero Kettle-authored Mirror code" (e.g. in `DataEnumSealedProofTest`'s test names) was always
  imprecise for "no hand-rolled Mirror *instance* -- scalac still does the derivation".
- **Fix:** Test 6 now pins the **accurate** invariant, in two falsifiable parts: (a) no
  `scala.deriving.Mirror` *instance* declaration (`given`/`object`/`class`/`new`) anywhere in any
  module's `src/main` -- **zero matches**; (b) the set of mapper/emitter/model `src/main` files
  referencing the `Mirror` API equals a measured 10-file baseline, so a new file joining it forces a
  conscious re-review that Kettle still only emits the standard surface. The class + test KDoc document
  the reframing explicitly. The 5 rung-3 derivation tests (the core CPARITY-05 evidence) were unaffected
  and passed on the first run on both legs.
- **Files modified:** only this plan's own new test file (no production code).
- **Verification:** `MirrorFormalValidationTest` 6/6 on both legs; `git status --porcelain` for the three
  production `src/main` trees EMPTY.
- **Committed in:** `1db15e4` (folded into Task 1's commit -- found and corrected before the first commit).

---

**Total deviations:** 1 (Rule 1 -- a false premise in the plan's *acceptance text*, not in any code;
corrected by pinning the accurate invariant in this plan's own new test, no production change).
**Impact on plan:** None on the core deliverable. CPARITY-05's rung-3 `Mirror.ProductOf`/`Mirror.SumOf`
evidence is delivered exactly as specified; only the secondary "zero Mirror code" static check was
reframed to be true and falsifiable.

## Issues Encountered

None beyond the deviation above. All 5 rung-3 Mirror tests passed on the first run on both legs -- no
regression from 22-01/22-02, consistent with those plans touching only extension/context-parameter/
operator-alias paths and leaving the Phase 4/9 case-class + sealed-hierarchy synthesis byte-unchanged.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- **CPARITY-05 now has its OWN dedicated, both-legs, quoted evidence** (`MirrorFormalValidationTest`),
  independent of Phase 21's opportunistic `DataEnumSealedProofTest` proof -- ready for 22-07 to cite and
  tick. The measured ordinals (`Circle(1)=1`, `Square(2)=0`, both legs) and the `Mirror.ProductOf`
  field values (`amount=11`, `currency="USD"`) are recorded above for 22-07's evidence document.
- The "no hand-rolled Mirror" claim is now a **standing, falsifiable CI check** stating the accurate
  invariant -- 22-07 should cite the reframed Test 6, not the plan's original inaccurate grep wording.
- This plan ticks NO requirement IDs (`requirements: []`, confirmed by empty `git diff` on
  `REQUIREMENTS.md`).
- No blockers. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` byte-unchanged this plan.

---
*Phase: 22-extensions-context-params-mirror-version-skew-policy*
*Completed: 2026-09-05*

## Self-Check: PASSED

`MirrorFormalValidationTest.kt` found on disk; Task 1 commit (`1db15e4`) found in git history;
`git status --porcelain` for the three production `src/main` trees confirmed EMPTY; `REQUIREMENTS.md`
untouched.
