---
phase: 61-inner-class-of-generic-outer-value-class-in-generic-position
plan: 05
subsystem: kettle-model, kettle-compiler-plugin, kettle-metadata-frontend, kettle-mapper
tags: [kotlin-ir, kotlin-metadata, generics, boxing, override-detection, scala3, tasty, A10, VALCLASS-06]

# Dependency graph
requires:
  - phase: 61 (Wave 0 ground-truth spike, plan 61-03)
    provides: real javap-measured parameter-position/nullable-interaction sub-shapes, the cross-jar
      detection-feasibility finding, and five literal DECISION lines this plan implements verbatim
  - phase: 61 (INNER-02 mapper implementation, plan 61-04)
    provides: a clean, already-merged kettle-mapper base (promoteOuterTypeParams already landed) this
      plan's own Scala3TypeMapping.kt edit starts from
provides:
  - overridesPrimitiveGenericSupertypeMember -- a new per-position KTypeRef flag, set by BOTH front-ends
    (IR via overriddenSymbols, metadata via classpath-resolved KmClass signature matching), consumed by
    Scala3TypeMapping.toScala3() as a third trigger on the existing NULLABLE_PRIMITIVE_BOXES table
  - AppliedIntRepo.of() (class AppliedIntRepo : GRepo<Int>) now executes correctly on a real JVM, both
    Scala legs -- the real, javap-confirmed NoSuchMethodError is gone
affects: [61-06, 61-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A per-position boolean signal on KTypeRef, set independently by both front-ends and consumed by a
      single mapper trigger -- mirrors the existing isNullable precedent exactly, so no new plumbing
      shape was invented for this fix"
    - "Metadata-side override detection reuses index.kmClassOf (the same ClasspathIndex machinery
      isOuterGeneric already uses) for classpath-resolved KmClass signature matching by name+arity --
      no new classpath-resolution capability, matching 61-03's own confirmed feasibility finding"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/OverrideBoxingIrExtractionTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/OverrideBoxingMetadataExtractionTest.kt
    - .planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-05-golden-movement.txt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CoreFixtureJars.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ValueClassConsumerProofTest.kt

key-decisions:
  - "Detection scope is FULL on both front-ends (not same-module-only + refuse), per 61-03's own
    DECISION detection-scope line -- the metadata front-end's ClasspathIndex already spans the full
    transitive classpath, so an unresolvable interface simply yields no signal, never a refusal"
  - "The boxing trigger extends NULLABLE_PRIMITIVE_BOXES's own lookup (isNullable ||
    overridesPrimitiveGenericSupertypeMember) rather than a new parallel map, per 61-03's own
    DECISION boxing-mechanism line -- the two triggers never disagree where both could apply"
  - "The new signal is scoped to RETURN positions only, matching 61-03's own DECISION parameter-position
    line: real kotlinc's specialized PARAMETER-position override keeps its raw primitive descriptor, the
    synthetic bridge absorbs the conversion -- so no parameter-position trigger was added at all"

requirements-completed: []  # per this plan's own explicit "NOT the closing plan" instruction -- VALCLASS-06
  # stays untouched in REQUIREMENTS.md; 61-07 owns that bookkeeping

# Metrics
duration: ~35min
completed: 2026-09-29
---

# Phase 61 Plan 05: Generic-Interface-Override Boxing (A10) Fix Summary

**Fixes the real, javap-confirmed `NoSuchMethodError` on `AppliedIntRepo.of()` (`class AppliedIntRepo :
GRepo<Int>`) by adding a new override-detection signal on both front-ends and boxing the specialized
override's RETURN position through the existing `NULLABLE_PRIMITIVE_BOXES` table, exactly as real
kotlinc's own `Integer of()` + `Object of()` bridge bytecode does.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-09-29T09:20:00Z (approx.)
- **Completed:** 2026-09-29T09:40:00Z
- **Tasks:** 3/3 completed
- **Files modified:** 6 (4 production, 2 test-support), 2 new test files, 1 evidence file created

## Accomplishments

- `KTypeRef.overridesPrimitiveGenericSupertypeMember` (`kettle-model/.../KotlinDecls.kt`): a new,
  additive, default-`false` per-position flag, mirroring `isNullable`'s own precedent.
- `IrModuleExtractor.extractFunction` (IR front-end): a new `overridesBareGenericSupertypeReturn` check
  reads `IrSimpleFunction.overriddenSymbols` directly (a standard IR API, zero new infrastructure) and
  sets the flag exactly when the overridden symbol's own return type is a bare reference to ITS OWN
  owner's type parameter, and this function's own concrete return type is one of the 8 primitive-backed
  builtins. Proven via `OverrideBoxingIrExtractionTest`: a primitive-bound override is flagged, a
  reference-bound one and a non-overriding `Int` return are not.
- `MetadataClassExtractor.primitiveBoundOverridePositions` (metadata front-end): for each interface a
  class implements, resolves the interface's own `KmClass` via `index.kmClassOf` (the SAME machinery
  `isOuterGeneric` already uses, spanning the full transitive classpath), matches the implementing
  class's own declared members against the interface's own declared members by name+arity, and flags a
  bare-type-parameter RETURN position bound to a primitive. Proven via
  `OverrideBoxingMetadataExtractionTest`: the REAL, classpath-resolved `kettle.reach.GRepo`/
  `AppliedIntRepo` pair is flagged; a reference-bound override and a non-generic-override member are not
  (proven directly against hand-built `KmClass`/`KmType` metadata -- this module's own established
  precedent for proving pure metadata-shape logic without a real classfile round-trip).
- `Scala3TypeMapping.toScala3()`: the `nullableBox` lookup now checks `isNullable ||
  overridesPrimitiveGenericSupertypeMember` against the SAME `NULLABLE_PRIMITIVE_BOXES` table -- no new
  parallel boxing mechanism.
- `ValueClassConsumerProofTest`'s `AppliedIntRepo` test: the `runCatching { ConsumerJarOracle.run(...) }`
  recorded-not-asserted block is now a hard `assertEquals(5, jvmValue, ...)` -- real derived jar, real
  scalac compile, real JVM execution, both Scala legs.
- Golden-movement check: `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --rerun-tasks` --
  `BUILD SUCCESSFUL`, 862 tests / 0 failures / 0 errors / 0 skipped across both modules (identical count
  to 61-04's own baseline), including `ArrowShapeGroundTruthTest`/`NestedClassShapeAcceptanceTest`/
  `Scala3TreePicklerTest` and every reference-typed applied-generic-supertype fixture this plan's
  `must_haves` names (`okhttp3.Handshake`/`MediaType`, http4k's `RoutingHttpHandler`, Arrow's
  `Either.Left`) -- none of them can trigger the new rule (all reference-bound), and none of their bytes
  moved. `evidence/61-05-golden-movement.txt` records `GOLDEN-MOVEMENT: none`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Model the override-boxing signal and detect it on the IR front-end** - `52b22286` (feat)
2. **Task 2: Detect the same signal on the metadata front-end** - `74baad69` (feat)
3. **Task 3: Wire the boxing trigger, flip AppliedIntRepo's assertion, prove zero golden movement** -
   `831153c7` (fix)

_Note: no separate "Plan metadata" commit yet -- this summary + STATE.md untouched per this plan's own
explicit "NOT the closing plan" instruction._

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` -
  `overridesPrimitiveGenericSupertypeMember` added to `KTypeRef`
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` -
  `overridesBareGenericSupertypeReturn` detection wired into `extractFunction`'s return-type computation
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/OverrideBoxingIrExtractionTest.kt` - new,
  proves the three IR-side detection cases
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` -
  `primitiveBoundOverridePositions` detection wired into `extractClass`'s function-list computation
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CoreFixtureJars.kt` - `reachFixtureJar`
  accessor added (the system property was already wired at the Gradle level; only the Kotlin-side val
  was missing)
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/OverrideBoxingMetadataExtractionTest.kt` -
  new, proves the three metadata-side detection cases
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - `toScala3()`'s `nullableBox`
  lookup extended with the new trigger
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ValueClassConsumerProofTest.kt` -
  `AppliedIntRepo` JVM-execution assertion hardened from recorded-only to a real `assertEquals`
- `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-05-golden-movement.txt` -
  new evidence file: date, HEAD sha, per-leg flipped-test results, golden-movement proof

## Decisions Made

- **Full detection scope, both front-ends, no refuse** -- 61-03's own DECISION detection-scope line
  confirmed this feasible without new classpath-resolution capability, so this plan implements it
  literally rather than the same-module-only + refuse alternative the plan's own objective flagged as a
  fallback. An unresolvable interface (non-Kotlin-authored, or genuinely off the classpath) simply
  produces no signal for that position -- correct, since the ordinary unconditional primitive-erasure
  path was already producing a representable (if unfixed, for that one narrow shape) result before this
  fix, and nothing about "can't determine an override" is itself an error.
- **RETURN positions only, no parameter-position trigger** -- 61-03's own real-javap measurement showed
  real kotlinc's specialized PARAMETER-position override keeps its raw primitive descriptor; the
  synthetic `Object`-erased bridge absorbs the box/unbox conversion itself. Adding a parameter-position
  trigger would have boxed a descriptor real kotlinc never boxes, breaking a shape this fix must not
  touch. `IrModuleExtractor`'s new check and `MetadataClassExtractor`'s new check are BOTH scoped to
  return type only, matching this exactly.
- **One shared boxing table, not a new parallel one** -- `toScala3()`'s `nullableBox` branch now checks
  `isNullable || overridesPrimitiveGenericSupertypeMember` against the existing
  `NULLABLE_PRIMITIVE_BOXES` map. 61-03's own DECISION nullable-interaction line proved the two triggers
  never disagree where both could apply (a nullable override return position is already correctly
  boxed by the nullable trigger alone), so a plain `||` composes them correctly with no
  precedence/ordering logic needed.
- **`OverrideBoxingMetadataExtractionTest`'s control cases use hand-built `KmClass`/`KmType` metadata,
  not a new fixture jar** -- this plan's own file scope does not include any `kettle-testkit` fixture
  source file, and `kettle-metadata-frontend` is explicitly forbidden from resolving a Kotlin compiler on
  any classpath (the module's own `checkFrontendPurity` rule), so a reference-bound / non-override
  control case could not be compiled ad hoc inside this test. The primitive-bound POSITIVE case is
  instead proven against the REAL, already-existing, classpath-resolved `kettle.reach.GRepo`/
  `AppliedIntRepo` fixture pair (via the newly exposed `reachFixtureJar` accessor); the two control cases
  are proven directly against the `primitiveBoundOverridePositions` signature-matching function itself,
  exposed `internal` for exactly this purpose -- matching this test module's own established precedent
  (`MetadataTypeMappingTest`, `MetadataMemberExtractionTest`) of proving pure metadata-shape logic via
  hand-constructed `Km*` objects without a real classfile round-trip.

## Deviations from Plan

### Auto-fixed Issues

None -- every change was anticipated by the plan's own action items; no Rule 1-3 auto-fixes were needed.

### Test-support addition not itemized in the plan's own `files_modified`

`kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CoreFixtureJars.kt` gained a
`reachFixtureJar` accessor. The Gradle-level `-Dkettle.reachFixture.jar` system property was ALREADY
wired for this module (`kettle-metadata-frontend/build.gradle.kts`, added by a prior phase); only the
Kotlin-side `val` reading it was missing. This was necessary to write Task 2's own test against a real,
classpath-resolved fixture (Task 2's own `<action>` item 2 explicitly requires this), and is a minimal,
narrowly-scoped test-infrastructure addition, not a production-code change.

### Concurrent-execution disclosure (not a deviation from THIS plan's own work, but required disclosure)

**A concurrent Phase 62 session (plan 62-01) committed twice into this same working tree while this
plan was executing**, matching this project's own established "disclosed, not reverted" precedent:
- `3dac2a2b` (`test(62-01): measure value-class member-dispatch and constructor-visibility ground
  truth`) -- touches `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt`
  and `kettle-compiler-plugin/build.gradle.kts` (adds a direct `kotlin-metadata-jvm` test dependency).
- `5613f00e` (`docs(62-01): complete wave-0 ground-truth plan...`) -- touches only
  `.planning/phases/62-value-class-deep-cut/62-01-SUMMARY.md`.

Both were verified via `git show --stat` to touch zero files this plan's own `files_modified` names.
While `3dac2a2b` was mid-write, `:kettle-compiler-plugin:compileTestKotlin` transiently failed (the
concurrent agent's own in-progress, not-yet-committed source); this resolved itself once that commit
landed, with no action taken on my part (the file was never touched by me). Disclosed here per this
project's own established convention for this exact class of shared-working-tree race.

### Auth gates

None encountered.

---

**Total deviations:** 0 auto-fixed; 1 minimal test-support addition (not itemized in the plan's own
`files_modified` but required by the plan's own task action items); 1 disclosed foreign/concurrent
commit pair, not affecting any file this plan owns.
**Impact on plan:** None.

## Issues Encountered

A transient compile failure on `:kettle-compiler-plugin:compileTestKotlin` while a concurrent Phase
62-01 session's own test file was mid-write in the shared working tree (see disclosure above) --
resolved itself once that session's commit landed; no code of mine was affected.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The A10 generic-bridge boxing defect is fully fixed: `AppliedIntRepo.of()` executes correctly on a
  real JVM, both Scala legs, with override detection on BOTH front-ends (not a same-module-only
  shortcut) and zero golden-byte movement on every existing reference-typed control fixture.
- Per this plan's own explicit "NOT the closing plan" instruction, `REQUIREMENTS.md`/`ROADMAP.md`/
  `STATE.md` are deliberately left untouched -- VALCLASS-06's tick and any phase-level bookkeeping is
  owned entirely by the closing plan (61-07).
- The parameter-position and nullable-interaction sub-shapes 61-03 measured are both confirmed to need
  NO further mapper work (real kotlinc's own bridge already handles parameter-position conversion; the
  existing `NULLABLE_PRIMITIVE_BOXES` trigger alone already handles the nullable-interaction shape) --
  61-06/61-07 do not need to revisit either.

## Self-Check: PASSED

- FOUND: `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`
- FOUND: `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`
- FOUND: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/OverrideBoxingIrExtractionTest.kt`
- FOUND: `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt`
- FOUND: `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CoreFixtureJars.kt`
- FOUND: `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/OverrideBoxingMetadataExtractionTest.kt`
- FOUND: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`
- FOUND: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ValueClassConsumerProofTest.kt`
- FOUND: `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-05-golden-movement.txt`
- FOUND: commit `52b22286` (Task 1)
- FOUND: commit `74baad69` (Task 2)
- FOUND: commit `831153c7` (Task 3)
- `ValueClassConsumerProofTest` ran green, both legs, with the `AppliedIntRepo` block hard-asserted (no
  `runCatching` remaining in that test method -- verified by reading the diff)
- `grep -n "GOLDEN-MOVEMENT: none" evidence/61-05-golden-movement.txt` matches
- `:kettle-mapper:test :kettle-tasty-emitter:test --rerun-tasks` ran green: 862 tests, 0 failures, 0
  errors, 0 skipped

---
*Phase: 61-inner-class-of-generic-outer-value-class-in-generic-position*
*Completed: 2026-09-29*
