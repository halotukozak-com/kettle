---
phase: 04-data-classes-enums
plan: 03
subsystem: compiler-plugin
tags: [kotlin-ir, data-class, enum, IrDeclarationOrigin, kctfork]

# Dependency graph
requires:
  - phase: 04-data-classes-enums (04-02)
    provides: "KClassDecl.isData / primaryConstructorParams / enumEntries and KEnumEntry, KDeclKind.ENUM_CLASS"
provides:
  - "IrModuleExtractor reads isData, primaryConstructorParams (for every class, not just data classes) and enumEntries from real Kotlin IR"
  - "ClassKind.ENUM_CLASS no longer throws UnsupportedOperationException in IrGenerationExtension.generate -- a Kotlin project with an enum and the Kettle plugin applied no longer fails its whole build"
  - "Kotlin's synthesized data-class members (equals/hashCode/toString when Fir2Ir-generated, copy, componentN) and enum statics (values/valueOf/entries) are excluded from the extracted model; a user override of equals/hashCode/toString is preserved"
  - "Measured, frozen IrDeclarationOrigin ground truth: GENERATED_DATA_CLASS_MEMBER (synthesized) vs DEFINED (user-authored), and IrEnumEntry.correspondingClass nullability for entries with/without an anonymous body"
affects: [04-04, 04-05, 04-06, 04-07, 04-08]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "onIrModule test seam on KettlePluginRegistrar/KettleIrGenerationExtension/KettleCompilation.compile: hands raw IrModuleFragment to a test callback before Kettle's own extraction runs, defaulted to a no-op so no production call site changes"
    - "IR snapshot-before-lowering: IrEnumEntry nodes (and likely other pre-lowering-only IR shapes) must be read and copied to a plain data snapshot synchronously inside the onIrModule callback -- backend enum-class lowering rewrites each entry into a static IrField (origin FIELD_FOR_ENUM_ENTRY) before KotlinCompilation.compile() returns to the caller, so holding a live IrClass reference past generate() and inspecting it later silently observes post-lowering IR instead"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassIrOriginTest.kt
  modified:
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettlePluginRegistrar.kt (onIrModule seam, added in an earlier session as part of this same plan)
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleIrGenerationExtension.kt (onIrModule seam, added in an earlier session as part of this same plan)
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt (onIrModule param, added in an earlier session as part of this same plan)

key-decisions:
  - "Measured IrDeclarationOrigin names match the plan's expectation exactly: SYNTHESIZED_MEMBER_ORIGIN_NAME = GENERATED_DATA_CLASS_MEMBER, USER_DEFINED_MEMBER_ORIGIN_NAME = DEFINED. No discrepancy to reconcile."
  - "copy and component1 origins are identical between a plain data class and one with a user-overridden toString (both cases exercised) -- confirms Kotlin forbids overriding copy/componentN, so they can be discarded unconditionally regardless of origin"
  - "KettlePluginRegistrar gained the optional onIrModule: (IrModuleFragment) -> Unit = {} constructor parameter (plus KettleIrGenerationExtension and KettleCompilation.compile), threaded through in an earlier session of this same plan before the session-limit interruption; confirmed still present, wired, and covered by PluginRegistrarTest (unedited, still green) at execution time"
  - "primaryConstructorParams is extracted for every class (not just data classes) per the plan's explicit interface note -- Phase 5's sealed subtypes need it"

# Metrics
duration: 77min (across several session-limit interruptions; net active edit+test time this session was roughly 20min)
completed: 2026-08-17
---

# Phase 4 Plan 3: Kotlin data-class and enum-class IR extraction Summary

**IrModuleExtractor now reads isData/primaryConstructorParams/enumEntries from real Kotlin IR, no longer throws on
ClassKind.ENUM_CLASS, and excludes Kotlin's synthesized data-class/enum members using a measured (not assumed)
IrDeclarationOrigin discriminator.**

## Performance

- **Duration:** ~77 min wall-clock across the plan (interrupted by session usage limits at least twice); this session's
  net active work was roughly 20 min (two commits: the extractor fix and the test additions/fix)
- **Started:** 2026-08-17T11:10:57+02:00 (Task 1 commit)
- **Completed:** 2026-08-17T12:27:19+02:00
- **Tasks:** 2/2
- **Files modified:** 3 (1 created, 2 modified in this session; the onIrModule seam files were already committed by an
  earlier session of this same plan)

## Accomplishments

- `ClassKind.ENUM_CLASS -> KDeclKind.ENUM_CLASS` replaces the throwing branch; `ClassKind.ENUM_ENTRY`/
  `ClassKind.ANNOTATION_CLASS` still throw loudly, confirmed by a real-kotlinc regression test
- `extractClass` now extracts `primaryConstructorParams` for every class (not just data classes) and `enumEntries`
  (name + `hasBodyOverride` from `IrEnumEntry.correspondingClass != null`) for `ENUM_CLASS`
- `isEligibleMember` extended with `isSynthesizedDataClassMember()`/`isSynthesizedEnumMember()`, keyed off the measured
  `GENERATED_DATA_CLASS_MEMBER` origin, so Kotlin's synthesized `equals`/`hashCode`/`toString`/`copy`/`componentN`/
  `values`/`valueOf`/`entries` never reach the model while a user override of `equals`/`hashCode`/`toString` is
  preserved
- `DataClassIrOriginTest` (7 tests, already present from an earlier session) freezes the measured origin ground truth as
  literal constants `SYNTHESIZED_MEMBER_ORIGIN_NAME = "GENERATED_DATA_CLASS_MEMBER"` and
  `USER_DEFINED_MEMBER_ORIGIN_NAME = "DEFINED"`
- `IrModuleExtractorTest` extended with 9 new tests driving the extractor through real `KettleCompilation.compile` over
  data-class, plain-class, plain-enum, constructor-enum, anonymous-body-enum and annotation-class fixtures

## Task Commits

Each task was committed atomically (across sessions, due to repeated interruptions):

1. **Task 1: Measure the IrDeclarationOrigin ground truth for data-class members** - `b3f6464` (test) — committed in a
   prior session
2. **Task 2: Extract data-class and enum-class shape from Kotlin IR** - `fafc29a` (feat, extractor changes) + `5c2433a`
   (test, IrModuleExtractorTest additions and a fix to DataClassIrOriginTest's two enum tests) — completed this session
   after resuming from the `084e855` WIP commit

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - `ClassKind.ENUM_CLASS` no longer
  throws; primary-constructor params and enum entries extracted; synthesized data-class/enum members filtered out via
  new `isSynthesizedDataClassMember`/`isSynthesizedEnumMember` and companion constants (`COMPONENT_N`,
  `DATA_CLASS_OVERRIDABLE`, `ENUM_SYNTHETIC_NAMES`, `SYNTHESIZED_MEMBER_ORIGIN`)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassIrOriginTest.kt` - 7 tests measuring
  `IrDeclarationOrigin`/`IrEnumEntry` shape against real kotlinc; fixed this session (see Deviations) so the two
  enum-entry tests snapshot entry shape synchronously inside the `onIrModule` callback instead of inspecting a stale
  `IrClass` reference after `compile()` returns
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt` - 9 new tests covering data-class
  shape/exclusion, non-data-class ctor params, plain/constructor'd/anonymous-body enums, enum-statics exclusion, and the
  annotation-class regression

## Decisions Made

- Measured origin names matched the plan's expected literals exactly (`GENERATED_DATA_CLASS_MEMBER` / `DEFINED`) — no
  constant needed correcting.
- `primaryConstructorParams` extraction is unconditional (every `IrClass`, not gated on `isData`), per the plan's
  explicit note that Phase 5's sealed subtypes need it too.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `DataClassIrOriginTest`'s two enum tests inspected post-lowering IR and both failed with an empty
entry list**

- **Found during:** Task 2 verification run
  (`./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --tests "*DataClassIrOriginTest*"`), before
  any SUMMARY was written
- **Issue:** `captureIrModule` (Task 1, committed in a prior session) stores a live reference to the `IrModuleFragment`
  and both enum tests navigated to the `IrClass` and read `declarations.filterIsInstance<IrEnumEntry>()` AFTER
  `KettleCompilation.compile()` returned. But `IrGenerationExtension.generate` (where `onIrModule` fires) runs before
  real backend lowering — and Kotlin's enum-class lowering rewrites every `IrEnumEntry` into a static `IrField` (origin
  `FIELD_FOR_ENUM_ENTRY`) as part of that later lowering, which still runs within the same `compile()` call since
  kotlin-compile-testing always drives the full pipeline to real class-file output. By the time the test resumed,
  `declarations.filterIsInstance<IrEnumEntry>()` was empty on both fixtures — confirmed by the actual failure dump,
  which showed `RED`/`GREEN` present only as `FIELD_FOR_ENUM_ENTRY` fields, not `IrEnumEntry` nodes.
- **Fix:** Added `captureEnumEntries`, which runs entirely inside the `onIrModule` callback and snapshots each entry's
  name, `initializerExpression != null` and `correspondingClass != null` into a plain `CapturedEnumEntry` data class
  before `generate()` returns and lowering can run. Rewrote both enum tests to use it instead of holding a live
  `IrClass` reference past `compile()`.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassIrOriginTest.kt`
- **Verification:**
  `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --tests "*DataClassIrOriginTest*"` — all 27
  tests green (was 25 passing / 2 failing before the fix)
- **Committed in:** `5c2433a` (part of the Task 2 test commit)

---

**Total deviations:** 1 auto-fixed (1 Rule-1 bug fix in test infrastructure, not production code)
**Impact on plan:** The bug was in Task 1's own test file, surfaced only once Task 2's real
`ClassKind.ENUM_CLASS -> KDeclKind.ENUM_CLASS` branch stopped short-circuiting the enum fixtures via the try/catch. No
architectural changes; no impact on `IrModuleExtractor.kt` production code or the measured origin constants themselves
(`GENERATED_DATA_CLASS_MEMBER`/`DEFINED`, which were unaffected — only the enum-entry nullability tests were
timing-broken).

## Issues Encountered

- This plan was interrupted twice by session usage limits (once mid-Task-1, once mid-Task-2's `extractClass` edit,
  leaving a `wip(04-03)` commit `084e855`). Resumed cleanly both times by reading the plan fresh and diffing
  `IrModuleExtractor.kt` against the plan's must_haves; no rework was needed on already-committed pieces (Task 1, the
  `onIrModule` seam).
- Two other in-progress `wip` commits for later plans (`66d37b7` for 04-04, `a9774dc` for 04-05) exist on top of this
  plan's history in the repo, plus uncommitted working-tree changes to `.planning/STATE.md`,
  `.planning/phases/04-data-classes-enums/04-05-SUMMARY.md` (untracked) and
  `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` from a prior session's 04-05 work.
  These are out of this plan's scope and were left untouched (not committed, not reverted) — a future 04-04/04-05
  execution pass should review them.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `IrModuleExtractor` now produces a fully-populated `KClassDecl` for real data classes and enum classes, and no longer
  crashes on an enum — 04-05 (Scala 3 case-class/enum synthesis from Kotlin IR) can now drive real extractor output
  instead of hand-built `KClassDecl` fixtures.
- The measured `SYNTHESIZED_MEMBER_ORIGIN_NAME`/`USER_DEFINED_MEMBER_ORIGIN_NAME` constants in `DataClassIrOriginTest`
  are the frozen discriminator 04-05 was told to depend on.
- Per this plan's own objective, `.planning/REQUIREMENTS.md` was left UNCHANGED — DATA-01/DATA-02 remain open for
  whichever plan actually maps/emits/consumes this shape.
- Uncommitted leftovers from a prior 04-04/04-05 session (see Issues Encountered) should be reviewed before those plans
  are next executed, to avoid losing or double-doing that work.

---
*Phase: 04-data-classes-enums*
*Completed: 2026-08-17*

## Self-Check: PASSED

All claimed files found on disk; all claimed commits (`b3f6464`, `fafc29a`, `5c2433a`) found in git history.
