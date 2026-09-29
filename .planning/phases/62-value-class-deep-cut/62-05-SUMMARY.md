---
phase: 62-value-class-deep-cut
plan: 05
subsystem: mapper
tags: [kotlin, scala3, value-class, tasty, jvminline, runtime-backing, box-impl]

# Dependency graph
requires:
  - phase: 62-value-class-deep-cut plan 04
    provides: "A value class derives as a real, forced-abstract Scala3ClassDef through the same
      superClass/superInterfaces/methods/properties machinery an ordinary class uses -- primaryConstructorParams
      stays populated, giving this plan a real ctorParams entry to build the construction path from."
  - phase: 62-value-class-deep-cut plan 01
    provides: "The measured ground truth that box-impl stays real-bytecode-public even for a
      private-constructor value class, so the construction-refuse boundary must be enforced by Kettle's own
      IR/metadata-level primaryConstructorVisibility signal, never by bytecode access flags."
provides:
  - "A new RuntimeBackingKind.VALUE_CLASS that AUGMENTS an already-written companion module class with a
    real apply(underlying): V method whose body INVOKESTATICs the real, kotlinc-compiled box-impl and
    returns directly -- the ONLY construction path a derived value class's real ABI supports."
  - "KotlinToScala3Mapper.mapValueClassCompanion: synthesizes that companion apply only when the class's
    primary constructor is public; when not, synthesizes nothing and records a located
    UnsupportedConstruct.VALUE_CLASS diagnostic while the class itself still derives and ships."
  - "Scala3ClassDef.isValueClass and Scala3DefDef.isValueClassConstructor -- two new marker fields
    (kettle-model) that let kettle-tasty-emitter recognize a derived value-class root and its own
    synthesized construction entry point without re-deriving either fact."
affects: [62-06-real-jvm-acceptance-proof, 62-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "RuntimeBackingKind.VALUE_CLASS AUGMENTS an already-written companion module class (via
      ClassFileEditor.augment) rather than building one fresh the way CASE_CLASS/ENUM/MODULE_FACADE do --
      relies on its own sidecar filename ('value_class') sorting AFTER MODULE_FACADE's ('module_facade') in
      RuntimeBackingPass's alphabetical sidecar walk, so MODULE$ and any ordinary companion members already
      exist on disk by the time this runs."
    - "A synthesized value-class construction member is excluded from the ordinary facadeForwarders walk via
      a dedicated Scala3DefDef.isValueClassConstructor marker field, mirroring the existing
      defaultForward/operatorAlias/isSuspend exclusions -- without it, the SAME 'apply' member would also be
      (incorrectly) treated as an ordinary same-named companion forwarder targeting a host method that never
      exists, producing spurious skip noise."

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBackingSpecTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ValueClassGroundTruthTest.kt

key-decisions:
  - "VALUE_CLASS augments the companion module RuntimeBackingPass already wrote for MODULE_FACADE, instead
    of building it fresh a second time -- avoids duplicating CaseClassRuntimeBacking's ~120-line
    forwarder-emission loop for what is, for almost every real value class, an otherwise-empty companion.
    Depends on an implicit but now-documented sidecar-filename sort-order guarantee."
  - "Construction-refuse is recorded with UnsupportedConstruct.VALUE_CLASS (FUTURE-05), reusing the existing
    category rather than adding a new one -- the plan explicitly sanctioned reuse unless genuinely
    ambiguous, and the message text distinguishes it as a construction-specific refusal."
  - "Two new marker fields added to kettle-model (Scala3ClassDef.isValueClass,
    Scala3DefDef.isValueClassConstructor) outside the plan's literal files_modified list -- unavoidable:
    RuntimeBackingSpec.allFor has no other way to recognize a derived value-class root or distinguish its
    synthesized apply from a user's own same-named companion method, and RuntimeBackingPass's exhaustive
    `when` over RuntimeBackingKind would not compile without a VALUE_CLASS branch there either."

requirements-completed: [VALCLASS-03, VALCLASS-04]

# Metrics
duration: ~90min
completed: 2026-09-29
---

# Phase 62 Plan 05: Value-Class Construction (Companion apply -> box-impl) Summary

**A derived `@JvmInline value class` is now Scala-constructible through a synthesized companion `apply` that
`INVOKESTATIC`s the real, kotlinc-compiled `box-impl` allocator -- gated on the primary constructor's
Kotlin-level visibility, since real bytecode's `box-impl` stays public even when the constructor is not.**

## Performance

- **Duration:** ~90 min
- **Tasks:** 2/2 completed
- **Files modified:** 8 total (2 created, 6 modified)

## Accomplishments

- `RuntimeBackingKind.VALUE_CLASS` (new enum entry) patches a real companion `apply(underlying): V` method
  whose bytecode is exactly `<load underlying>; INVOKESTATIC root.box-impl(descriptor)Lroot;; ARETURN` --
  measured, real-shape-matching (see `ValueClassGroundTruthTest`'s new pinned assertion), not guessed.
- `ValueClassRuntimeBacking.kt` (new file) builds that bytecode by AUGMENTING the companion module class
  `RuntimeBackingPass`'s own `MODULE_FACADE` branch already wrote (MODULE$ plus any ordinary companion
  members), rather than constructing the module fresh a second time -- the root class itself needs zero
  change for construction specifically, confirmed and left untouched.
- `KotlinToScala3Mapper.mapValueClassCompanion` synthesizes the companion `apply` `Scala3DefDef` (marked
  `isValueClassConstructor = true`) only when `primaryConstructorVisibility == PUBLIC`; merges into an
  existing Kotlin companion exactly like `mapDataClassCompanion`'s own apply/unapply synthesis (a user's own
  colliding `apply` wins, with a `MEMBER_NAME_COLLISION` diagnostic). When the constructor is not public, no
  `apply` is synthesized and a located `UnsupportedConstruct.VALUE_CLASS` diagnostic names construction
  specifically as refused -- the class itself still derives (proven by class-level assertions in the new
  mapper tests).
- `RuntimeBackingSpec.allFor` builds a `VALUE_CLASS`-kind spec (one accessor: the underlying field's
  name+descriptor, reusing the existing `Accessor` shape) exactly when the companion's own `objectDef`
  declares the `isValueClassConstructor`-marked member -- i.e. exactly when the mapper decided construction
  is allowed. `facadeForwarders`'s ordinary-member walk is extended to EXCLUDE that same marked member (a
  new `!def.isValueClassConstructor` clause alongside the pre-existing `defaultForward`/`operatorAlias`/
  `isSuspend` exclusions), so it is never also treated as a bogus same-named ordinary forwarder.
- `RuntimeBackingPass.kt` gained the required `RuntimeBackingKind.VALUE_CLASS ->` branch (Kotlin's
  exhaustive `when` over the enum would not otherwise compile): reads the already-written companion module
  class from disk, augments it, writes the result back; skips loudly (never crashes) if that module class is
  missing.

## Task Commits

1. **Task 1 + Task 2 (combined, single commit):** New `RuntimeBackingKind.VALUE_CLASS`,
   `ValueClassRuntimeBacking.kt`, mapper companion synthesis, and the construction-refuse diagnostic -
   `8c11ac71` (feat)

**Plan metadata:** this SUMMARY.md's own commit (docs, to follow)

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - Added
  `Scala3ClassDef.isValueClass: Boolean` and `Scala3DefDef.isValueClassConstructor: Boolean`, both new
  marker fields defaulting `false` (zero behavior change for every non-value-class shape).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `mapClassDef` now sets
  `isValueClass` on the derived `Scala3ClassDef`; new `mapValueClassCompanion` function wired into `map()`'s
  `objectDef` assembly alongside `isData`'s own `mapDataClassCompanion` branch.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` - Three new tests: a
  public-constructor value class gets a marked companion `apply`; an internal-constructor one gets none plus
  the located diagnostic (class still derives); a private-constructor value class with a pre-existing
  companion member keeps that member and still gets no `apply`.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - New
  `VALUE_CLASS` `RuntimeBackingKind` entry (with sidecar-ordering KDoc); `facadeForwarders`'s exclusion
  clause extended; new `valueClassConstructionSpec` built in `allFor`; sidecar `KIND_VALUE_CLASS` constant
  wired into `render`/`parse`.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBacking.kt` (new) -
  Builds the `apply` bytecode body via `ClassFileEditor.augment`, with the same descriptor-safety discipline
  (`spec.accessors` rebuilt/verified, never assumed) every other `*RuntimeBacking` file already follows.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` - New
  `RuntimeBackingKind.VALUE_CLASS ->` branch (compile-forced by the enum's exhaustive `when`), augmenting the
  already-written companion module class and writing the result back, or skipping loudly if it is missing.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ValueClassGroundTruthTest.kt` - New pinned
  constant `MEASURED_BOX_IMPL_DESCRIPTOR = "(D)Lvc/Meters;"` (from 62-01's own real `javap` measurement) plus
  a test confirming the construction forwarder's own built descriptor matches it exactly.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBackingSpecTest.kt`
  (new) - Five tests driving `RuntimeBackingSpec.allFor`/`ValueClassRuntimeBacking.apply` end to end from a
  hand-built `KModule`: the `VALUE_CLASS` spec's shape, the `MODULE_FACADE` sibling spec's own exclusion, the
  no-spec-at-all case for a non-public constructor, the real emitted bytecode instruction sequence
  (`DLOAD 1; INVOKESTATIC Meters.box-impl(D)LMeters;; ARETURN`), and a skip-not-crash negative control.

## Decisions Made

See `key-decisions` frontmatter. In short: augment the already-written companion module rather than
duplicate ~120 lines of forwarder-emission machinery for what is almost always an otherwise-empty companion;
reuse the existing `VALUE_CLASS` diagnostic category for the construction-refuse case; two small,
unavoidable `kettle-model` marker-field additions outside the plan's literal file list.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Added `Scala3ClassDef.isValueClass`/`Scala3DefDef.isValueClassConstructor` marker
fields to `kettle-model/.../Scala3Tree.kt`, outside the plan's declared `files_modified` list**
- **Found during:** Task 1, designing `RuntimeBackingSpec.allFor`'s new branch.
- **Issue:** The plan's own interfaces section explicitly anticipated this ("a new predicate on
  `Scala3ClassDef` if none exists yet -- check 62-04's own `Scala3ClassDef` shape first"). Reading 62-04's
  actual shape confirmed no `isValueClass` (or any construction-entry marker) exists on the Scala3 model at
  all -- `RuntimeBackingSpec.allFor` operates purely on `Scala3ClassDef`/`Scala3ObjectDef` and has no other
  way to recognize a derived value-class root, or to distinguish its own synthesized `apply` from a user's
  same-named companion method (which would need a completely different, non-box-impl forwarding path).
- **Fix:** Added the two fields, both defaulting `false` (zero behavior change for any existing shape).
  Verified via the full `kettle-mapper`/`kettle-tasty-emitter` suites (881 tests, zero failures) that no
  pre-existing fixture's behavior moved.
- **Files modified:** `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`
- **Verification:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test` full suite green.
- **Committed in:** `8c11ac71`

**2. [Rule 3 - Blocking] Added a `RuntimeBackingKind.VALUE_CLASS ->` branch to
`kettle-tasty-emitter/.../RuntimeBackingPass.kt`, outside the plan's declared `files_modified` list**
- **Found during:** Task 1, adding `VALUE_CLASS` to the `RuntimeBackingKind` enum.
- **Issue:** `RuntimeBackingPass.run`'s dispatch is an exhaustive Kotlin `when (spec.kind)` with no `else`
  branch -- adding a new enum entry without a corresponding branch there is a compile error, not a runtime
  gap. The plan's own declared file list did not include this file.
- **Fix:** Added the branch: reads the already-written companion module class (a precondition documented in
  `RuntimeBackingKind.VALUE_CLASS`'s own KDoc and relied on by the augment-not-build-fresh design), augments
  it via `ValueClassRuntimeBacking.apply`, writes the result back, or skips loudly if the module class is
  missing.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt`
- **Verification:** Compiles; exercised indirectly by `ValueClassRuntimeBackingSpecTest`'s direct calls into
  `ValueClassRuntimeBacking.apply` (the same code path this branch calls) and the full green suite.
- **Committed in:** `8c11ac71`

**3. [Rule 3 - Necessary test-file scope extension, mirroring 62-04's own precedent] Added a new test file
`ValueClassRuntimeBackingSpecTest.kt` and extended `ValueClassMappingTest.kt` beyond the plan's declared
`ValueClassGroundTruthTest.kt`-only test scope**
- **Found during:** Both tasks, verifying the new mechanism end to end.
- **Issue:** The plan's declared test file was `ValueClassGroundTruthTest.kt` (a measurement-record file);
  the mapper-level construction/refuse behavior and the emitter-level spec-building/bytecode-emission
  behavior each needed their own direct unit coverage to be genuinely verified rather than assumed correct.
- **Fix:** Extended `ValueClassMappingTest.kt` (kettle-mapper) with three tests covering the public/
  non-public/existing-companion construction-synthesis paths; added `ValueClassRuntimeBackingSpecTest.kt`
  (kettle-tasty-emitter) with five tests covering spec-building, the `MODULE_FACADE` sibling's own
  exclusion, the real emitted instruction sequence, and a skip-not-crash negative control.
- **Files modified:** `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt`,
  `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBackingSpecTest.kt`
- **Verification:** All 8 new tests pass; full suite (881 tests across both modules) green.
- **Committed in:** `8c11ac71`

---

**Total deviations:** 3, all Rule 3 (blocking/necessary), zero architectural scope creep. Each was either
explicitly anticipated by the plan's own text (deviation 1) or mechanically forced by Kotlin's exhaustive
`when` (deviation 2) or necessary to genuinely verify rather than assume the new mechanism's correctness
(deviation 3).

## Issues Encountered

- A concurrent process was observed running `./gradlew :kettle-compiler-plugin:test --tests
  "*ScratchReproTest*"` directly in this SAME main working tree (not a `.gate-worktrees/` path), touching
  `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt` and a new untracked
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ScratchReproTest.kt` -- outside the scope this
  session's own instructions described (which named only Phase 61's closing plan, expected to use
  `.gate-worktrees/`). Confirmed zero file overlap with this plan's own scope (`kettle-compiler-plugin` is
  untouched by this plan) before proceeding; staged and committed ONLY this plan's own files (never `git add
  -A`/`git add .`), and left that concurrent agent's uncommitted work untouched, per this project's
  disclose-don't-revert precedent for confirmed-safe concurrent changes.
- No Maven Central rate-limiting (HTTP 429) was encountered this session -- all dependency resolution used
  the already-warm local cache.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- 62-06 (real-JVM acceptance proof) can now build a real end-to-end fixture: construct a derived value class
  via `Meters(5.0)`/`UserId("abc")` on a real Scala consumer and invoke on it, proving the whole
  derive-then-construct pipeline this plan and 62-04 together built. This plan's own verification stayed at
  the mapper-model and emitter-bytecode-shape level (per its own declared verification commands), not a real
  kotlinc+scalac+JVM round trip -- that proof is explicitly 62-06's own scope.
- The `VALUE_CLASS_MEMBER_BRIDGE` residual (a value class's own static-only-real-ABI members, e.g.
  `Duration`'s arithmetic operators) remains explicitly out of this plan's scope, as stated in the plan's own
  objective -- still refused via 62-04's diagnostic, an explicitly disclosed follow-on-phase item.
- `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` deliberately left untouched, owned exclusively by this
  phase's closing plan (62-07).

---
*Phase: 62-value-class-deep-cut*
*Completed: 2026-09-29*

## Self-Check: PASSED

- FOUND commit: `8c11ac71` (`git log --oneline --all | grep 8c11ac71`)
- FOUND: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBacking.kt`
  exists on disk (created).
- FOUND: `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBackingSpecTest.kt`
  exists on disk (created).
- `git show --stat 8c11ac71` confirms exactly 8 files changed: the 2 created files above plus the 6 modified
  files listed under "Files Created/Modified", matching this summary's own claims.
- `git diff --stat HEAD~1 HEAD -- kettle-compiler-plugin` (against this plan's own commit) prints nothing --
  confirms the concurrent agent's `KettleTastyPipeline.kt`/`ScratchReproTest.kt` changes were never touched
  or included.
- `./gradlew :kettle-mapper:test --tests "*ValueClass*"` and `./gradlew :kettle-tasty-emitter:test --tests
  "*ValueClass*"` both green (16 mapper tests, 10 tasty-emitter tests, all PASSED, grep-verified via
  `tests="..." skipped="0" failures="0" errors="0"` in the JUnit XML).
- `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test` (full, unfiltered suites for both modules) --
  green: 881 tests total across both modules, zero failures/errors (verified via XML
  `tests=".." skipped="0" failures="0" errors="0"` aggregation), including every pre-existing
  CASE_CLASS/ENUM/DEFAULT_FORWARD/OPERATOR_ALIAS/CTOR_DEFAULT_FORWARD fixture (`CaseClassRuntimeBackingTest`,
  `EnumRuntimeBackingTest`, `DefaultForwarderRuntimeBackingTest`, `OperatorAliasRuntimeBackingTest`,
  `CtorDefaultForwarderRuntimeBackingTest`) -- zero golden-byte movement on any of them.
