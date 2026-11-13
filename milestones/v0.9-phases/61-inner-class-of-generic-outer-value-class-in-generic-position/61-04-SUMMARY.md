---
phase: 61-inner-class-of-generic-outer-value-class-in-generic-position
plan: 04
subsystem: mapper
tags: [kotlin-ir, kotlinc, generics, inner-class, type-parameter, scala3, tasty]

# Dependency graph
requires:
  - phase: 61 (INNER-02 Wave-0, plan 61-02)
    provides: real-kotlinc-measured collision verdict (ACCEPTED, needs a rename/substitution pass) and
      the ROADMAP SC1 bare-outer-type-param-return ground truth, both consumed literally by this plan
provides:
  - promoteOuterTypeParams -- a mapper-only KClassDecl rewrite in KotlinToScala3Mapper.kt that leading-
    promotes an outer's own declared type parameters onto an isOuterGeneric inner class's own
    typeParameters, with a name-collision rename pass for the kotlinc-legal shadowing case
  - Outer<T>.Inner is now constructible from Scala on both the IR-plugin and metadata/consumer paths,
    proven on a real JVM on both Scala legs, with a member returning the outer's captured type parameter
    bare read with no unchecked cast (the literal ROADMAP SC1 proof)
affects: [61-05, 61-06, 61-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "promoteOuterTypeParams: a class-level type-parameter promotion + collision-rename pass, applied to
      a KClassDecl BEFORE the existing refusal pass in mapTopLevelClass -- a promoted, no-longer-refused
      class never reaches refuse(); every downstream mechanism (classLevelTypeParam pickling, JvmErasure)
      handles it unchanged because the promoted parameter is now genuinely the inner class's own"
    - "differential-test-through-the-mapper: comparing the mapped Scala3ClassDef (not the raw KClassDecl)
      when a documented raw-extraction-level front-end divergence is immaterial once mapper-overwritten"

key-files:
  created:
    - .planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-04-golden-movement.txt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/InnerClassMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassDifferentialTest.kt
    - kettle-testkit/src/reachFixture/kotlin/kettle/reach/InnerAndValue.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt

key-decisions:
  - "Implemented the RENAME-PASS alternative for the outer/inner type-parameter name collision, not the
    defensive-refuse branch, per 61-02's own ground truth (real kotlinc ACCEPTS the shadowing source) and
    explicit orchestrator direction -- the collision case is now PROMOTED (renamed), never refused"
  - "innerRefusalReason's isOuterGeneric branch is narrowed to a structurally-unreachable backstop
    (inner.primaryConstructorParams.isEmpty()), mirroring mapClassDef's existing isValueClass backstop
    idiom, rather than deleted outright -- kept documented and DIAGNOSABLE if the outer-ctor-param-first
    invariant ever breaks upstream"
  - "InnerClassDifferentialTest's generic-outer test now compares the MAPPED Scala3ClassDef (via
    module.map()), not the raw pre-mapper KClassDecl -- the two front-ends' raw outer-ctor-param type
    arguments genuinely diverge (documented, pre-existing), but the mapper's promotion overwrites both
    identically from owner.typeParameters, so mapped-level comparison is the correct proof surface"

requirements-completed: []  # per this plan's own explicit "NOT the closing plan" instruction -- INNER-02 stays untouched in REQUIREMENTS.md; 61-07 owns that bookkeeping

# Metrics
duration: ~35min
completed: 2026-09-29
---

# Phase 61 Plan 04: Promote Outer Type Parameters Into Inner Class's Own typeParameters Summary

**`KotlinToScala3Mapper.promoteOuterTypeParams` leading-promotes a generic outer's own type parameters
onto an inner class's declared `typeParameters` (with a rename pass for the kotlinc-legal name-shadowing
case), making `Outer<T>.Inner` constructible on both front-ends and proving ROADMAP SC1's bare-captured-
type-parameter-return shape on a real JVM on both Scala legs, with zero lines touched outside
`kettle-mapper` and zero golden-byte movement on 862 pre-existing tests.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-09-29T08:40:00Z (approx.)
- **Completed:** 2026-09-29T09:15:00Z
- **Tasks:** 2/2 completed
- **Files modified:** 6 (1 production, 5 test), 1 evidence file created

## Accomplishments

- `promoteOuterTypeParams` (private, in `KotlinToScala3Mapper.kt`): leading-promotes `owner.typeParameters`
  onto an `isOuterGeneric` inner class's own `typeParameters`, rewrites the folded outer constructor
  parameter's applied type arguments to name the promoted parameters explicitly, and renames any promoted
  name colliding with the inner's own declared type parameter (threaded through the renamed parameter's
  own upper bounds, sibling promoted parameters' upper bounds, and the folded ctor param's type
  arguments) -- called from `mapTopLevelClass` BEFORE the existing refusal pass, so a promoted class never
  reaches `refuse()`.
- `innerRefusalReason`'s `isOuterGeneric` branch narrowed to `inner.isOuterGeneric &&
  inner.primaryConstructorParams.isEmpty()` -- a structurally-unreachable backstop for a broken
  outer-ctor-param-first invariant, mirroring `mapClassDef`'s existing `isValueClass` backstop idiom
  rather than deleting the branch outright.
- RED-then-GREEN proven for real: `InnerClassMappingTest`'s old refusal test was replaced with an
  acceptance test (leading promoted params, applied outer ctor param) and a new collision/rename test;
  both were confirmed to FAIL against the pre-fix mapper (via `git stash`) and PASS with the fix. Full
  `kettle-mapper:test` suite green (7/7 `InnerClassMappingTest`, whole module green).
- `InnerAndValue.kt`'s `GenericOuter<T>.View` fixture gained `seedValue(): T = seed` -- the literal
  ROADMAP SC1 bare-outer-type-param-return shape.
- `InnerClassIrProbeTest`: the whole-fixture-set "supported vs. refused" test flipped (GInner now produces
  no Kettle warning); a new test maps the extracted module through the shared mapper and asserts the
  promoted `typeParams`/applied ctor param shape directly.
- `InnerClassDifferentialTest`: the generic-outer test now maps BOTH the IR oracle and the metadata
  front-end through the shared mapper and proves byte-for-byte `Scala3ClassDef` parity for the promoted
  `View` shape (typeParams order, ctor param types) -- resolving the class's own documented
  raw-extraction-level divergence (IR path attaches the outer's type argument on the raw ctor param type;
  metadata path does not) as immaterial once mapped.
- `InnerClassConsumerProofTest`: `GenericOuter.View` flipped from LOCATED SKIP to SHIPPED -- a real
  derived jar, a real Scala 3 consumer (`new GenericOuter.View[String](g)`, supplying the outer's type
  argument explicitly), real JVM execution returning `"view:seed|seed"` from `label()` + `seedValue()`,
  and an explicit assertion that the consumer compile output carries no `unchecked` warning.
- Both matrix legs (default 3.9.0, `-PscalaTestVersion=3.3.8` LTS) run green for every flipped/extended
  test.
- Golden-movement check: `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test --rerun-tasks` (default
  leg, sequential, no concurrent Gradle build) -- `BUILD SUCCESSFUL`, 862 tests / 0 failures / 0 errors / 0
  skipped across both modules, including `ArrowShapeGroundTruthTest` and `NestedClassShapeAcceptanceTest`
  (the two golden-byte-pin classes this plan's `must_haves` names). `evidence/61-04-golden-movement.txt`
  records `GOLDEN-MOVEMENT: none`.
- Frozen-boundary confirmed from git: Task 1's whole commit (`e178bb15`) touches exactly one `src/main`
  file, `KotlinToScala3Mapper.kt` -- `git diff --stat` against `Scala3TreePickler.kt`, `JvmErasure.kt`,
  `JvmDescriptors.kt`, `IrModuleExtractor.kt`, `MetadataClassExtractor.kt` is empty, matching research's
  own confirmed mapper-only sizing.

## New findings

None beyond what 61-02 already measured and this plan implemented literally. One incidental confirmation
worth recording: `InnerClassDifferentialTest`'s pre-existing documented divergence (the IR path attaches
the outer's own type argument to the raw, pre-mapper folded ctor param type; the metadata path does not)
is now provably immaterial -- the shared mapper's `promoteOuterTypeParams` OVERWRITES both front-ends'
ctor-param type arguments identically from `owner.typeParameters`, so a byte-for-byte comparison at the
MAPPED level (not the raw `KClassDecl` level) converges even though the raw extraction-level shapes still
diverge exactly as documented. No code change was needed in either extractor to achieve this -- purely a
consequence of the mapper-only design.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED-then-GREEN -- promote the outer's type parameters, narrow the refuse** - `e178bb15` (fix)
   -- a single combined commit (RED test additions + GREEN mapper fix), per the plan's own "small change,
   single commit acceptable" allowance; RED/GREEN was verified for real via `git stash` (both new tests
   fail against the pre-fix mapper, pass with it), not merely asserted.
2. **Task 2: Real-compiler proof -- IR extraction, cross-front-end parity, real derived jar + JVM
   execution** - `88fcfa66` (fix) -- fixture extension, three flipped/extended test files, evidence file.

_Note: no separate "Plan metadata" commit yet -- this summary + STATE.md untouched per this plan's own
explicit "NOT the closing plan" instruction._

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `promoteOuterTypeParams`
  added; `innerRefusalReason`'s `isOuterGeneric` branch narrowed to a structural backstop; `mapTopLevelClass`
  calls the promotion before the refusal pass
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/InnerClassMappingTest.kt` - refusal test replaced with
  an acceptance test; new collision/rename test added
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt` - "supported vs.
  refused" test flipped; new mapper-level promotion test added
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassDifferentialTest.kt` - generic-outer
  test flipped to prove mapped-level byte-for-byte parity; new `mappedNestedClass` helper
- `kettle-testkit/src/reachFixture/kotlin/kettle/reach/InnerAndValue.kt` - `GenericOuter.View` gained
  `seedValue(): T = seed`; class-level KDoc updated to describe the accepted, promoted shape
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt` -
  `GenericOuter.View` test flipped from LOCATED SKIP to SHIPPED
- `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-04-golden-movement.txt` -
  new evidence file: date, HEAD sha, per-leg flipped-test results, golden-movement/frozen-boundary proof

## Decisions Made

- **RENAME-PASS, not defensive-refuse, for the collision case** -- per 61-02's own real-kotlinc ground
  truth (the shadowing source compiles fine) and explicit orchestrator direction, the collision case is
  fully promoted (with renaming), never refused. `innerRefusalReason`'s `isOuterGeneric` branch is
  therefore a structurally-unreachable backstop, not a live refusal path for any real fixture.
- **Rename scope kept minimal and correct**: only the promoted (outer-side) type parameter's own name and
  its own/sibling promoted upper bounds and the folded ctor param's type arguments are rewritten. Members
  already declared on the inner class need NO rewriting -- Kotlin's own lexical shadowing means a bare
  reference to the shared name inside the inner class's body can only ever mean the inner's OWN type
  parameter (there is no Kotlin syntax to reach the shadowed outer one), so no dangling/incorrectly-
  rewritten member reference is possible.
- **Differential test moved from raw-`KClassDecl` comparison to mapped-`Scala3ClassDef` comparison** for
  the generic-outer case specifically, since the promotion is a mapper-level concept and the two
  front-ends' raw pre-mapper shapes are documented to diverge in a way the mapper itself resolves.

## Deviations from Plan

### Auto-fixed Issues

None -- no Rule 1-3 auto-fixes were needed against this plan's own code; every change was anticipated by
the plan's own action items.

### Disclosed, not auto-fixed: one unrelated concurrent commit landed between Task 1 and Task 2

- **Found during:** preparing to write the golden-movement evidence file (checking `git log`/`HEAD`).
- **Issue:** a foreign commit, `e6a607c0` ("docs(62): create phase plan"), landed on top of this plan's
  own Task 1 commit (`e178bb15`) before Task 2's commit -- from a concurrent session scoping Phase 62, not
  this plan. It touches only `.planning/phases/62-value-class-deep-cut/*` planning docs, zero files this
  plan's own `files_modified` names.
- **Resolution:** disclosed here rather than reverted, per this project's own established
  concurrent-execution precedent (the same pattern 57/58/60/61-02's own summaries already document for
  this exact class of shared-working-tree race). Verified zero overlap: `git show --stat e6a607c0` touches
  only `.planning/phases/62-*` files.
- **Committed in:** N/A (not this plan's own commit; disclosed as an observed foreign commit only).
- **Impact:** none on this plan's own deliverables -- both Task commits (`e178bb15`, `88fcfa66`) contain
  exactly this plan's own files, verified via `git show --stat` on each.

---

**Total deviations:** 0 auto-fixed; 1 disclosed foreign/concurrent commit, not affecting any file this
plan owns.
**Impact on plan:** None.

## Issues Encountered

None beyond the disclosed concurrent commit above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- INNER-02's implementation is complete and proven end-to-end (mapper unit level, IR extraction +
  cross-front-end parity, real derived jar + real scalac + real JVM), on both Scala legs, with zero
  golden-byte movement and a confirmed mapper-only frozen boundary.
- Per this plan's own explicit "NOT the closing plan" instruction, `REQUIREMENTS.md`/`ROADMAP.md`/
  `STATE.md` are deliberately left untouched -- INNER-02's tick and any phase-level bookkeeping is owned
  entirely by the closing plan (61-07), consistent with this whole milestone's established convention.
- This plan is sequenced strictly before 61-05 (the generic-bridge boxing fix), which touches
  `Scala3TypeMapping.kt` but shares `kettle-mapper` and the `InnerAndValue.kt` fixture file with this
  plan -- both of this plan's own fixture edits (the `seedValue()` addition, the updated KDoc) are already
  committed, so 61-05 starts from a clean, merged base.

## Self-Check: PASSED

- FOUND: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- FOUND: `kettle-mapper/src/test/kotlin/dev/kettle/mapper/InnerClassMappingTest.kt`
- FOUND: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt`
- FOUND: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassDifferentialTest.kt`
- FOUND: `kettle-testkit/src/reachFixture/kotlin/kettle/reach/InnerAndValue.kt`
- FOUND: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt`
- FOUND: `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-04-golden-movement.txt`
- FOUND: commit `e178bb15`
- FOUND: commit `88fcfa66`

---
*Phase: 61-inner-class-of-generic-outer-value-class-in-generic-position*
*Completed: 2026-09-29*
