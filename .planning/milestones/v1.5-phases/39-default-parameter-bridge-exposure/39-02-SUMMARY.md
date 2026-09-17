---
phase: 39-default-parameter-bridge-exposure
plan: 02
subsystem: kettle-mapper
tags: [kotlin, default-arguments, extension-functions, scala3-extension-methods, kettle-mapper]

# Dependency graph
requires:
  - phase: 39-01
    provides: "DefaultReceiverSource.LOAD_LEADING_PARAM (emitter-side), so a real receiverParam !=
      null + defaultForward != null combination now threads a correct receiver load through
      buildDefaultForwarder/emitBody instead of mis-shaping the bytecode"
provides:
  - "KotlinToScala3Mapper.mapFunction's default-overload-synthesis gate relaxed from
    `receiverParam == null` to `receiverParam == null || jvmOwnerIsStatic` -- a top-level/
    file-facade extension function with a trailing default parameter now synthesizes a real,
    Scala-callable reduced-arity overload"
  - "A class/object/companion-member extension function with a default parameter stays
    deliberately excluded (jvmOwnerIsStatic == false at every non-top-level mapFunction call
    site), confirmed by an unchanged, pre-existing DefaultArgumentMappingTest assertion (SC4)"
  - "defaultBridgeFixture (kettle.defaultbridge.*): a real, kotlinc-compiled synthetic fixture
    (Marker.kt mirroring kotlinx-datetime's real OverloadMarker ABI, Zones.kt with the
    Zone.describe trigger + describePlain negative control) proving the mechanism end-to-end,
    independent of any network dependency on the real kotlinx-datetime-jvm artifact"
affects: [39-03, 39-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A real top-level Kotlin extension function's dot-syntax call from Scala 3 needs an
      explicit `import <pkg>.<methodName>` in scope -- standard Scala 3 extension-method
      resolution, already measured and documented by this project's own
      ExtensionContextParamProofTest (kettle.extctx.doubled); re-confirmed here for
      kettle.defaultbridge.describe, not a Kettle representability gap"

key-files:
  created:
    - kettle-testkit/src/defaultBridgeFixture/kotlin/kettle/defaultbridge/Marker.kt
    - kettle-testkit/src/defaultBridgeFixture/kotlin/kettle/defaultbridge/Zones.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DefaultBridgeEvidence.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DefaultBridgeFixtureTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "The gate is relaxed to `receiverParam == null || jvmOwnerIsStatic`, not to `true`
    unconditionally -- jvmOwnerIsStatic is hardcoded true at exactly one call site
    (mapFile's own top-level-function walk) and false at the other four (class/enum/companion
    member functions), so the relaxed gate admits exactly the measured target shape while
    deliberately continuing to exclude the unmeasured class-member-extension-function shape,
    per the plan's own PLANNER DECISION."
  - "The rung-3 test's Scala source needed an explicit `import kettle.defaultbridge.describe`
    to resolve Zone(\"z\").describe(\"p\") at all -- this is standard Scala 3 extension-method
    resolution (an extension member outside the receiver's own companion object is never
    found via bare dot-syntax without an import), not a Kettle gap. Confirmed by this
    project's own prior finding in ExtensionContextParamProofTest's KDoc for an unrelated
    fixture (kettle.extctx.doubled) -- the identical semantics, independently re-measured here."

patterns-established:
  - "A synthesized reduced-arity default-overload Scala3DefDef for an extension function
    inherits receiverParam unchanged via primary.copy(...) -- Scala3TreePickler needed zero
    changes (confirmed, closing 39-RESEARCH.md's own Open Question 2): the resulting DefDef is
    structurally identical (just fewer params) to every other extension-function DefDef the
    pickler already emits."

requirements-completed: []

# Metrics
duration: ~80min
completed: 2026-09-14
---

# Phase 39 Plan 02: Mapper gate relaxation + synthetic fixture rung-3 proof Summary

**Relaxed `KotlinToScala3Mapper.mapFunction`'s default-overload-synthesis gate from `receiverParam == null` to
`receiverParam == null || jvmOwnerIsStatic`, proven end-to-end (real derive -> real `-Werror` scalac compile ->
real JVM execution, both Scala 3 matrix legs) against a new synthetic `defaultBridgeFixture` mirroring
kotlinx-datetime's real `OverloadMarker` ABI shape, with zero regression to the existing DEFARG-01/02/03
mechanism or its class-member-extension-function exclusion guard.**

## Performance

- **Duration:** ~80 min
- **Started:** 2026-09-14T15:56Z (approx, first Read of the plan file)
- **Completed:** 2026-09-14T17:08Z
- **Tasks:** 3/3 completed
- **Files modified:** 4 files created, 3 files modified (production: 1 file, `KotlinToScala3Mapper.kt`)

## Accomplishments

- `KotlinToScala3Mapper.mapFunction`'s FIDELITY-01/DEFARG-02 default-overload-synthesis gate now reads
  `if (receiverParam == null || jvmOwnerIsStatic)`, with a rewritten leading comment stating the new scope
  precisely and citing this plan's own rationale.
- A top-level Kotlin extension function with a trailing default-valued parameter now synthesizes a real,
  Scala-callable reduced-arity overload -- exactly the shape every real `kotlinx-datetime`
  `TimeZoneKt.atStartOfDayIn`/`toInstant` has.
- A class/object/companion-member extension function with a default parameter stays deliberately excluded
  (confirmed unchanged by `DefaultArgumentMappingTest`'s own pre-existing exclusion test, comment updated to
  name the narrower sub-case explicitly, assertion untouched -- SC4's own regression guard).
- New `defaultBridgeFixture` synthetic fixture (`kettle.defaultbridge.*`, real kotlinc-compiled, wired into
  `kettle-testkit/build.gradle.kts` mirroring the `companionFixture` precedent exactly): `Marker.kt` (private
  constructor, internal singleton accessor -- kotlinx-datetime's real `OverloadMarker` ABI shape) and
  `Zones.kt` (`Zone.describe`, the real trigger shape, plus `describePlain`, a non-extension negative control).
- `DefaultBridgeFixtureTest.kt`: a RED baseline test (honest, permissive -- passes both before and after the
  fix, recording the genuine pre-fix compile failure: `"value describe is not a member of kettle.defaultbridge.Zone"`)
  plus a hard-asserted `DEFAULTBRIDGE-01` rung-3 proof (`Zone("z").describe("p") == "p:z"`, `describePlain("a")
  == "a!"`), green on both Scala 3 matrix legs (default `3.9.0`, LTS floor `3.3.8`).
- Golden-byte-movement audit (`evidence/39-02-golden-byte-movement.txt`): `kettle-mapper` before=246
  tests/1 failure (Task 1's own RED test) -> after=246 tests/0 failures; `kettle-tasty-emitter`/
  `kettle-compiler-plugin`/`kettle-consumer` completely untouched by this task (465/452/37 tests, 0 failures,
  unchanged before and after). `UNEXPECTED: 0`.
- `DEFAULTBRIDGE-01` is NOT ticked in `REQUIREMENTS.md` by this plan (confirmed: `git log --oneline
  10e7450..HEAD -- .planning/REQUIREMENTS.md` is empty) -- only plan 39-04 (the phase's closing plan) does that.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED -- mapper unit test + synthetic fixture infra + RED derivation baseline** - `660e31c` (test)
2. **Task 2: GREEN -- relax the mapper gate, confirm no regression** - `bdd2733` (feat)
3. **Task 3: Rung-3 proof against the synthetic fixture, both Scala 3 matrix legs** - `440d495` (test)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - the relaxed gate + rewritten
  scope comment (the ONLY production file this plan touches).
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt` - new
  `mapFileTopLevel`/`facadeMethods` helpers, a new positive-case test (top-level extension function with a
  trailing default -> 2 overloads), comment-only clarification of the existing exclusion test.
- `kettle-testkit/build.gradle.kts` - new `defaultBridgeFixture` source set/Jar task/consumable configuration,
  `tasks.test` `inputs.files`/`CommandLineArgumentProvider` entries for the fixture jar and
  `kettle.defaultBridgeEvidence.dir`.
- `kettle-testkit/src/defaultBridgeFixture/kotlin/kettle/defaultbridge/Marker.kt` - the phantom marker type.
- `kettle-testkit/src/defaultBridgeFixture/kotlin/kettle/defaultbridge/Zones.kt` - `Zone.describe` (trigger) +
  `describePlain` (negative control).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DefaultBridgeEvidence.kt` - Phase 39's own
  per-matrix-leg evidence recorder.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DefaultBridgeFixtureTest.kt` - RED baseline +
  rung-3 hard-asserted proof.
- `.planning/phases/39-default-parameter-bridge-exposure/evidence/39-02-red-before-fix.txt` - mapper-level RED
  capture (JUnit XML).
- `.planning/phases/39-default-parameter-bridge-exposure/evidence/39-02-red-baseline-scala-3.9.0.txt` - honest
  pre-fix fixture-derivation baseline.
- `.planning/phases/39-default-parameter-bridge-exposure/evidence/39-02-golden-byte-movement.txt` - before/after
  test-count audit.
- `.planning/phases/39-default-parameter-bridge-exposure/evidence/39-02-defaultbridge-rung3-scala-3.9.0.txt` /
  `...-scala-3.3.8.txt` - both-legs rung-3 evidence.

## Decisions Made

See `key-decisions` in frontmatter: (1) the gate's exact relaxed shape (`|| jvmOwnerIsStatic`, not `|| true`);
(2) the rung-3 test needed an explicit `import kettle.defaultbridge.describe` -- standard Scala 3
extension-method resolution, not a Kettle gap, matching this project's own prior `ExtensionContextParamProofTest`
finding for an unrelated fixture.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Task 1's anti-vacuity assertion named the wrong `.tasty` entry**
- **Found during:** Task 1, first real `:kettle-testkit:test` run of the RED baseline test
- **Issue:** The RED baseline test asserted `"kettle/defaultbridge/Zones.tasty" in tastyKeys`, but top-level
  functions in `Zones.kt` derive onto a per-facade `Zones$package.tasty` entry (mirrors
  `ExtensionMappingTest`'s own `$package` facade shape), not a plain `Zones.tasty` -- the real derived entries
  are `[Marker.tasty, Zone.tasty, Zones$package.tasty]`.
- **Fix:** Changed the assertion to `tastyKeys.any { it.contains("Zones") }`, with a comment explaining the
  facade-naming fact.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DefaultBridgeFixtureTest.kt`
- **Verification:** Test passes; evidence file confirms the real entry list.
- **Committed in:** `660e31c` (Task 1 commit)

**2. [Rule 1 - Bug] Task 3's rung-3 Scala source was missing a required extension-method import**
- **Found during:** Task 3, first real `:kettle-testkit:test` run of the rung-3 test
- **Issue:** `Zone("z").describe("p")` failed to compile with dotc's own diagnostic ("value describe is not a
  member of kettle.defaultbridge.Zone, but could be made available as an extension method... import
  kettle.defaultbridge.describe"). This is standard Scala 3 extension-method resolution (a top-level extension
  member outside the receiver type's own companion object is never found via bare dot-syntax without an
  explicit import) -- NOT a Kettle representability gap, and NOT specific to this fix: this project's own
  `ExtensionContextParamProofTest` already documents the identical fact for an unrelated fixture
  (`kettle.extctx.doubled`).
- **Fix:** Added `import kettle.defaultbridge.describe` to the rung-3 test's compiled Scala source, with a
  comment citing the precedent.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DefaultBridgeFixtureTest.kt`
- **Verification:** Both matrix legs green (`p:z`/`a!` evidence files committed).
- **Committed in:** `440d495` (Task 3 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 -- bugs in this plan's own new test code, not in the mapper
fix itself). No scope creep; no production code beyond `KotlinToScala3Mapper.kt` touched.

## Issues Encountered

**Concurrent, unrelated, user-authorized changes landed on `master` during this plan's execution window** (not
part of this plan, not caused by this plan, confirmed via coordinator messages mid-session):
1. `c5b51b2` -- "docs: strip AI-slop comments in kettle-consumer, kettle-testkit, kettle-metadata-frontend"
   (a separate, Gradle-free comment de-slop pass, pre-announced as running in parallel and out of this plan's
   own file scope).
2. `da3614c` -- "refactor: convert if/else chains to when, control flow to recursion across the engine" (a
   larger, user-directed style refactor spanning `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
   `kettle-metadata-frontend`, including two files this plan/39-01 also touch:
   `KotlinToScala3Mapper.kt` and `DefaultForwarderRuntimeBacking.kt`).

Neither commit is part of this plan; neither was authored, reviewed line-by-line, or committed by this
executor. `MetadataModuleExtractor.kt` (the user's own separate live IDE edit) was verified unchanged
(`git status --porcelain`) before and after this entire plan's execution, per the standing constraint.

**Consequence for this plan's own closing verification (item 5, frozen boundary):** the plan's own
`<verification>` step 5 expects `git diff --name-only <phase-base>..HEAD -- '*/src/main/*'` to list ONLY
`KotlinToScala3Mapper.kt` (plan 39-02) plus `RuntimeBackingSpec.kt`/`DefaultForwarderRuntimeBacking.kt` (plan
39-01). The actual list is much wider (~30 files) because of the two concurrent commits above landing on the
same branch in between. This is NOT a violation of this plan's OWN file scope -- `git show --stat` on both
concurrent commits confirms neither touches any production logic this plan is responsible for beyond
restyling files 39-01 already legitimately modified (`DefaultForwarderRuntimeBacking.kt`, 29 lines, styling
only) and `KotlinToScala3Mapper.kt` itself (2162 lines changed, styling/control-flow only -- the actual gate
line `receiverParam == null || jvmOwnerIsStatic` is confirmed still present verbatim after the refactor, and
every one of this plan's own tests, including the real rung-3 derivation E2E proof, was re-run AFTER `da3614c`
landed and stayed green, which is strong behavioral evidence the refactor preserved this plan's fix intact).
Named explicitly here per this project's own "name explicitly, never silently fold in" convention, rather than
either quietly claiming the literal verification bullet passed or leaving the discrepancy unexplained.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- The mapper-side half of DEFAULTBRIDGE-01 is fully closed and proven at rung 3 against a synthetic fixture on
  both Scala 3 matrix legs.
- Plan 39-03 (per ROADMAP/39-CONTEXT) can now proceed to the real, hard acceptance bar: real
  `kotlinx-datetime-jvm:0.8.0`'s `TimeZoneKt.atStartOfDayIn`/`toInstant` (and `localDateTimeToInstant`, per
  39-RESEARCH.md Open Question 3's cheap-widening recommendation), independent of any change to this plan's
  own files.
- `Scala3TreePickler` needed zero changes, confirmed (closes 39-RESEARCH.md's own Open Question 2): the
  synthesized reduced-arity `Scala3DefDef` inherits `receiverParam` unchanged via `.copy(...)`, structurally
  identical to every other extension-function `DefDef` the pickler already emits.
- No blockers for 39-03.

---
*Phase: 39-default-parameter-bridge-exposure*
*Completed: 2026-09-14*

## Self-Check: PASSED

All 12 claimed files found on disk (7 code/config files + 5 evidence files); all 3 task commit hashes
(660e31c, bdd2733, 440d495) found in git log.
