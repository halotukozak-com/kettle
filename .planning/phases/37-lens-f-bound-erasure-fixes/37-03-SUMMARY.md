---
phase: 37-lens-f-bound-erasure-fixes
plan: 03
subsystem: mapper
tags: [kotlin, scala3, generics, lens, http4k, mapper, dead-code-removal]

# Dependency graph
requires:
  - phase: 37-lens-f-bound-erasure-fixes
    provides: "Plan 37-01's LENS-01 emitter fix -- Scala3TreePickler.defDef threads the real enclosing
      Scala3ClassDef through selfAwareConstructorLevelTypeParam/upperBoundTreePicked/andTypePicked, so a
      method type parameter bounded by an enclosing class's own type parameter emits a real, scalac-accepted
      TASTY chain instead of crashing."
  - phase: 37-lens-f-bound-erasure-fixes
    provides: "Plan 37-02's re-pointed PerUnitEmissionRobustnessTest regression trigger (CLASS-level IN,
      via primaryConstructor's owner = null path) -- unaffected by this plan, which only touches
      METHOD-level owner call sites."
provides:
  - "kettle-mapper's ENCLOSING_CLASS_TYPE_PARAM_BOUND refuse (Phase 31 stopgap) is completely removed -- a
    method type parameter bounded by an enclosing class's own type parameter (http4k's real
    LensInjector<IN, OUT> { fun <R : OUT> invoke(...) } shape) now survives into classDef.methods with a
    correct Scala3TypeParam upperBound instead of being silently skipped"
  - "The entire enclosingClassTypeParamNames threading mechanism (mapTypeParam/mapFunction/mapObjectDef
    parameters, referencedEnclosingClassTypeParam helper, every per-owner local and call-site argument) is
    fully deleted -- zero readers remained after the refuse was removed"
  - "Real, unmodified org.http4k:http4k-core:6.58.0.0 derives with ZERO ENCLOSING_CLASS_TYPE_PARAM_BOUND
    refusals; org.http4k.lens.{LensExtractor, LensInjector, BiDiLens} all emit real .tasty entries, proven
    by a positive anti-vacuity assertion in Http4kConsumerProofTest"
affects: [37-04, 37-05, 37-06, 37-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "'Flip, don't delete' (Phase 15 precedent, reapplied): when a mapper refuse becomes obsolete because
      the underlying capability ships, existing refusal-pinning tests are rewritten to positive
      support-pinning assertions (concrete upperBound checks), never deleted; the UnsupportedConstruct enum
      entry itself is retained, unused, per UnsupportedFeature.kt's own convention."
    - "Compile-guided dead-code removal: after deleting a refuse's condition, follow the compiler's own
      'unused parameter' trail outward (innermost function first) to find every now-dead threading
      parameter, local, and call-site argument, rather than searching by convention alone."

key-files:
  created:
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-03-http4k-lens-refusals-gone.txt
    - .planning/phases/37-lens-f-bound-erasure-fixes/deferred-items.md
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/EnclosingClassTypeParamBoundRefusalTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt
    - .gitignore

key-decisions:
  - "The plan's own suggested historical-note comment text literally contained the exact grep target
    ('UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND') its own acceptance criteria required to be
    ABSENT from the file. Resolved by rewording the comment (splitting the qualified name across two
    non-adjacent phrases) while preserving the same information -- the enum entry's retained-but-unused
    status is still documented, just not via that exact substring."
  - "enclosingClassTypeParamNames' entire threading mechanism was confirmed to have ZERO surviving readers
    after Task 1 (grep + compile-guided removal), so Task 2 fully deleted it per the plan's own
    RECOMMENDED option, rather than leaving any of it in place."
  - "The dead-code removal (Task 2) also deleted several Phase-31-era rationale comments that existed solely
    to explain the now-gone threading (mapClassDef's root/companion/nested-sealed-child call sites, the enum
    root/companion call sites, mapDataClassCompanion's call site) -- kept only the comments that still
    describe present-tense behavior (e.g. 'A root class's own methods get no module-class forwarder')."

requirements-completed: []

# Metrics
duration: 55min
completed: 2026-09-13
---

# Phase 37 Plan 03: Remove the obsolete ENCLOSING_CLASS_TYPE_PARAM_BOUND mapper refuse (LENS-01, mapper half) Summary

**`kettle-mapper` no longer refuses a method type parameter bounded by an enclosing class's own type
parameter -- the Phase 31 stopgap and its entire upstream threading mechanism are gone, and real,
unmodified `http4k-core` now derives `org.http4k.lens.{LensExtractor, LensInjector, BiDiLens}` with zero
refusals and real `.tasty` output.**

## Performance

- **Duration:** ~55 min
- **Started:** 2026-09-13 (continuing directly from plan 37-02)
- **Completed:** 2026-09-13
- **Tasks:** 3/3 completed
- **Files modified:** 3 source/test files, 1 `.gitignore` update; 2 files created (1 evidence file, 1
  deferred-items log)

## Accomplishments

- Flipped all four POSITIVE `EnclosingClassTypeParamBoundRefusalTest` cases from refusal-pinning to
  support-pinning assertions (concrete `Scala3TypeParam.upperBound` checks: plain enclosing-type-param
  reference, nested-in-`List[OUT]` applied reference, and the shadow-plus-different-reference case), proved
  RED against the still-present guard, then deleted the guard and proved all 10 tests (4 flipped + 6
  untouched negatives) GREEN, plus the whole `:kettle-mapper:test` suite green.
- Removed the entire `enclosingClassTypeParamNames` threading mechanism as dead code, confirmed by grep to
  have zero surviving readers after the refuse's removal: `mapTypeParam`'s/`mapFunction`'s/`mapObjectDef`'s
  parameters, the `referencedEnclosingClassTypeParam` helper, every per-owner local
  (`enclosingTypeParamNames`/`enclosingSealedTypeParamNames`) and call-site argument across
  `mapClassDef`/`mapDataClassCompanion`/the enum root+companion path/nested sealed-child objects. Proved
  zero behavior change: `:kettle-mapper:test`, `:kettle-tasty-emitter:test`, `:kettle-compiler-plugin:test`
  all BUILD SUCCESSFUL, confined to `KotlinToScala3Mapper.kt` (`git diff --stat` against the pre-task
  commit).
- Flipped `Http4kConsumerProofTest`'s real-http4k `assertEquals` (previously pinning exactly three refused
  types) to an empty-set assertion plus a new anti-vacuity positive check that all three previously-refused
  types (`LensExtractor`, `LensInjector`, `BiDiLens`) still emit real `.tasty` entries. All 6 tests in the
  class pass against the real, unmodified `org.http4k:http4k-core:6.58.0.0.jar`; evidence recorded.

## Task Commits

Each task was committed atomically:

1. **Task 1 (RED half): flip the mapper refusal tests to support assertions** - `d90833e` (test)
2. **Task 1 (GREEN half): remove the obsolete ENCLOSING_CLASS_TYPE_PARAM_BOUND refuse** - `d43e628` (feat)
3. **Task 2: remove the dead enclosingClassTypeParamNames threading** - `3bc0d67` (refactor)
4. **Task 3: flip the real-http4k enclosing-bound refusal assertion** - `532b0a7` (test)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - the
  `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse block and its rationale comment replaced by a short historical
  note; the entire `enclosingClassTypeParamNames` threading (parameters, helper function, locals, call-site
  arguments) deleted as dead code. `ownerIsMethod` and `boundReferencesTypeParam`
  (FBOUNDED_METHOD_TYPE_PARAMETER's own guard, owned by plan 37-06) are untouched.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/EnclosingClassTypeParamBoundRefusalTest.kt` - class KDoc
  rewritten to describe the Phase-31-stopgap-now-fixed history; four POSITIVE tests flipped to assert
  survival with concrete `upperBound` shapes; six NEGATIVE tests byte-identical.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` -
  `expectedEnclosingBoundRefusals` renamed `previouslyEnclosingBoundRefused`; the hard `assertEquals` against
  three named refusals flipped to `assertEquals(emptySet<String>(), ...)`; a new anti-vacuity
  `assertTrue` proves all three types' `.tasty` entries are still present; class/inline KDoc updated.
- `.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-03-http4k-lens-refusals-gone.txt` - command,
  git HEAD, http4k-core coordinate, verbatim empty `actualEnclosingBoundRefusals`, the three present `.tasty`
  entry names, and JUnit-XML counts (6 tests, 0 skipped/failures/errors).
- `.planning/phases/37-lens-f-bound-erasure-fixes/deferred-items.md` - logs one unrelated, pre-existing
  discovery (see Deviations below); not fixed, out of scope.
- `.gitignore` - ignores the stray, regenerated `.planning/phases/31-data-object-derivation/` directory (see
  Deviations below).

## Decisions Made

- See `key-decisions` in frontmatter: the historical-note comment wording, the full (not partial) removal of
  the dead threading mechanism, and which Phase-31-era comments were deleted vs. kept.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - blocking] Plan's own suggested replacement comment conflicted with its own acceptance criterion**
- **Found during:** Task 1 (GREEN half)
- **Issue:** The plan's `<interfaces>` block specified an exact replacement comment text containing the
  literal substring `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`, but the plan's own acceptance
  criteria required `grep -c "UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND" ... equals 0` on the
  same file -- the suggested text would have failed its own verification.
- **Fix:** Reworded the comment to split the qualified enum reference across two non-adjacent phrases
  ("Phase 31's enclosing-class-type-parameter-bound refuse (ENCLOSING_CLASS_TYPE_PARAM_BOUND) ... The
  corresponding UnsupportedConstruct enum entry is RETAINED but unused"), preserving the exact same
  information without the literal substring.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- **Commit:** `d43e628`

**2. [Rule 3 - blocking, out-of-scope discovery] Stale `kettle.dataObjectEvidence.dir` Gradle property regenerates an archived directory**
- **Found during:** Task 3, running `Http4kConsumerProofTest`
- **Issue:** `kettle-testkit/build.gradle.kts`'s evidence-recording property still points at the pre-archival
  path `.planning/phases/31-data-object-derivation/evidence`, moved by v1.4's own milestone archival to
  `.planning/milestones/v1.4-phases/31-data-object-derivation/evidence/`. Any run of this test class
  regenerates a stray, untracked directory at the old path.
- **Fix:** NOT fixed (unrelated to LENS-01, outside this plan's frozen boundary). Logged in
  `deferred-items.md`; added the stray path to `.gitignore` so it stops producing untracked-file noise.
- **Files modified:** `.gitignore`, `.planning/phases/37-lens-f-bound-erasure-fixes/deferred-items.md`
- **Commit:** `532b0a7`

## Issues Encountered

None beyond the two items above.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- LENS-01 is now closed end-to-end: plan 37-01 fixed the pickler, plan 37-02 kept ROBUST-01's regression
  coverage load-bearing, and this plan (37-03) removed the mapper-side refuse that had made the pickler fix
  unreachable from any real Kotlin source. Real `org.http4k.lens.{LensExtractor, LensInjector, BiDiLens}`
  now derive correctly end-to-end.
- Per this plan's own `<output>` spec, for plan 37-04's rung-3 consumer probe: the
  `enclosingClassTypeParamNames` threading was **fully removed**, no reader survived; the verbatim post-fix
  `actualEnclosingBoundRefusals` is `emptySet<String>()`; the three `.tasty` entries now produced are
  `org/http4k/lens/LensExtractor.tasty`, `org/http4k/lens/LensInjector.tasty`,
  `org/http4k/lens/BiDiLens.tasty`.
- Per this project's own multi-plan-requirements bookkeeping discipline: LENS-01 is NOT ticked in
  REQUIREMENTS.md by this plan -- only plan 37-07 (the phase's closing plan) does that.
- No blockers identified for plan 37-04 (FBOUND-01 / f-bound erasure work continues in the same
  pickler/mapper territory, per `37-RESEARCH.md`'s wave plan).

---
*Phase: 37-lens-f-bound-erasure-fixes*
*Completed: 2026-09-13*

## Self-Check: PASSED

All 6 claimed files found on disk; all 4 task commit hashes (d90833e, d43e628, 3bc0d67, 532b0a7) found in
git log.
