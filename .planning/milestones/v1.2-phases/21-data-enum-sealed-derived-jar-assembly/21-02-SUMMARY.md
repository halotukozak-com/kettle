---
phase: 21-data-enum-sealed-derived-jar-assembly
plan: 02
subsystem: testing
tags: [kotlin-metadata, asm, kettle-metadata-frontend, kettle-compiler-plugin, differential-testing, data-classes, enums]

# Dependency graph
requires:
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "21-01's dataEnumSealedFixture jar/sources, FILTER DECISION (kind-based), and the measured
      Palette InnerClasses shape ([kettle/dataenum/Palette$GREEN] only)"
provides:
  - "MetadataMemberExtractor.isSynthesizedMember -- the kind-based synthesized data-class member filter
    (OwnerFacts threaded through extractFunction/extractProperty), closing 20-03's deferred Open Question 1"
  - "MetadataClassExtractor's KEnumEntry.hasBodyOverride wired from AsmClassFacts.innerClassNamesOf, closing
    the last false-by-default field in the metadata front-end's enum handling"
  - "DataEnumSealedExtractionTest (10 tests) and DataEnumSealedDifferentialTest (4 tests) -- unit + IR-oracle
    differential proof that the metadata front-end's data/enum/sealed extraction matches the shipped
    compiler-plugin path per-construct"
  - "A genuine, previously-latent kettle-compiler-plugin bug fix (IrModuleExtractor property fake-override
    filter) -- benefits every future construct that inherits a property, not just enums"
affects: [21-03, 21-04, 21-05, 21-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "OwnerFacts(isData, kind) data class threaded through a member extractor as an explicit parameter with
      a safe NONE default -- lets every pre-existing call site stay source-compatible while new call sites
      opt in to owner-conditioned filtering"
    - "Split a single interleaved plan into per-task commits by temporarily reverting the next task's own
      code/tests, committing, then re-applying -- used here because Task 1 and Task 2 both touch
      MetadataClassExtractor.kt's extractClass"

key-files:
  created:
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/DataEnumSealedExtractionTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataEnumSealedDifferentialTest.kt
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt

key-decisions:
  - "Filter is purely kind-based (owner.isData && kind == MemberKind.SYNTHESIZED), per 21-01's measured FILTER
     DECISION -- no name heuristic at all, simpler than IrModuleExtractor's own two-signal
     (name-match + origin-check) rule, because the metadata surface's own MemberKind already answers the
     question both IR-side signals exist to approximate."
  - "Rule 1 auto-fix in MetadataClassExtractor: kotlin/Enum recognized by name in the supertype partition
     (mirroring the existing kotlin/Any special case) -- it has no physical .class file in kotlin-stdlib
     (measured, same evidence class as KOTLIN_BUILTIN_CLASSIFIERS), so every enum extraction was previously
     emitting a spurious 'unresolved supertype' diagnostic. Narrowly scoped to kotlin/Enum -- the one
     built-in-as-supertype case this phase's fixture actually measures."
  - "Rule 1 auto-fix in IrModuleExtractor (the IR ORACLE itself, not the metadata front-end): property
     extraction never filtered IrProperty.isFakeOverride, so every enum's inherited kotlin.Enum name/ordinal
     fake-override properties leaked into KClassDecl.properties. Fixed with the same !isFakeOverride guard
     the sibling function-eligibility check (isEligibleMember) already has. Confined to
     kettle-compiler-plugin/src/main, outside this plan's kettle-model/mapper/tasty-emitter 'do not touch'
     boundary."

patterns-established:
  - "A differential test's oracle can itself be the buggy side -- 'IR path is the oracle by default' does not
     mean the IR path is infallible; this plan's own new enum construct surfaced a real,
     previously-undetected IrModuleExtractor gap that a pure metadata-front-end-only test suite never could."

requirements-completed: []

# Metrics
duration: 55min
completed: 2026-09-05
---

# Phase 21 Plan 02: Metadata Front-End Extraction Gaps (Data/Enum/Sealed) Summary

**Kind-based synthesized-member filter in `MetadataMemberExtractor` plus the ASM `InnerClasses`
`KEnumEntry.hasBodyOverride` fallback in `MetadataClassExtractor`, both proven byte-for-byte equal to the
shipped IR-plugin oracle by a new `DataEnumSealedDifferentialTest` -- which along the way caught and fixed a
genuine, previously-latent bug in the oracle itself (`IrModuleExtractor` never filtered fake-override
properties).**

## Performance

- **Duration:** ~55 min
- **Tasks:** 3 completed
- **Files modified:** 6 (3 metadata-frontend src/main, 1 compiler-plugin src/main, 2 new test files)

## Accomplishments

- **Task 1 -- the synthesized data-class member filter.** `MetadataMemberExtractor.isSynthesizedMember(kind,
  owner)` implements 21-01's measured `FILTER DECISION: kind-based` exactly: `owner.isData && kind ==
  MemberKind.SYNTHESIZED`, no name heuristic at all (simpler than `IrModuleExtractor`'s two-signal rule,
  because metadata's own `MemberKind` already carries the answer). `OwnerFacts(isData, kind)` is threaded
  through `extractFunction`/`extractProperty` with a safe `OwnerFacts.NONE` default so every pre-existing
  Phase-20 test call site stayed source-compatible; all four production call sites
  (`MetadataClassExtractor`'s two, `MetadataModuleExtractor`'s file-facade four) now pass explicit owner
  context. Filtered members are dropped silently (never touch `diagnostics`), matching the IR path's own
  "expected, not a refusal" behavior.
- **Task 2 -- `KEnumEntry.hasBodyOverride`.** Replaced the hardcoded `false` default with
  `AsmClassFacts.innerClassNamesOf(classFile.node)` (the same `ClassNode` already parsed, no second ASM
  read): `hasBodyOverride = "<Owner>$<Entry>" in innerNames`. `Palette`'s entries extract in ordinal order as
  `RED(false)`, `GREEN(true)`, `BLUE(false)`; `Suit`'s three entries are all `false`.
- **Task 3 -- `DataEnumSealedDifferentialTest`.** A new sibling of `DifferentialEquivalenceTest` (Phase 20
  evidence untouched), compiling the `kettle.dataenum.*` fixture once through the shipped IR-plugin oracle and
  diffing it against the metadata front-end's own extraction of the SAME compile output. 4/4 tests green:
  structural equality, zero metadata-path diagnostics, per-construct attribution across `Money`/`Ratio`,
  `Palette`/`Suit` (including `hasBodyOverride`), and the full `Shape`/`Circle`/`Polygon`/`Square`/`Triangle`
  sealed hierarchy, plus a falsifiability control.
- **Two genuine, previously-latent bugs found and fixed, both directly exposed by extracting an `ENUM_CLASS`
  for the first time anywhere in this project's test history:**
  1. `MetadataClassExtractor`'s supertype partition treated `kotlin/Enum` as an ordinary resolvable
     classifier; it has no physical `.class` file in `kotlin-stdlib` (like `kotlin/Any`), so every enum
     extraction emitted a spurious "unresolved supertype" diagnostic. Fixed by recognizing `kotlin/Enum` by
     name, mirroring the existing `kotlin/Any` special case.
  2. `IrModuleExtractor` (the compiler-plugin's own IR path, the differential test's ORACLE) never filtered
     `IrProperty.isFakeOverride` when building `KClassDecl.properties`, unlike its sibling function filter
     (`isEligibleMember` already excludes fake-override functions). Every real Kotlin `enum class` genuinely
     inherits `name`/`ordinal` as real, materialized `FAKE_OVERRIDE` `IrProperty` declarations from
     `kotlin.Enum<T>`, so both leaked into `Palette`/`Suit`'s `properties` on the IR side. Fixed with the same
     `!isFakeOverride` guard the function path already has. Confirmed harmless downstream: `mapEnumClass`
     (`kettle-mapper`) never reads `KClassDecl.properties` for an `ENUM_CLASS` at all, so no
     `kettle-mapper`/`kettle-tasty-emitter` change was needed -- the full regression suite for both modules
     plus `kettle-compiler-plugin` (including every acceptance test) re-ran green after the fix.

## Task Commits

Each task was committed atomically (Tasks 1 and 2 both touch `MetadataClassExtractor.extractClass`; committed
by temporarily reverting Task 2's `enumEntries` block, committing Task 1, then re-applying Task 2):

1. **Task 1: the synthesized data-class / enum member filter** - `320af04` (test)
2. **Task 2: `KEnumEntry.hasBodyOverride` via the ASM `InnerClasses` fallback** - `9b90855` (feat)
3. **Task 3: `DataEnumSealedDifferentialTest`** - `998d9b7` (test)

**Plan metadata:** commit for this SUMMARY/STATE/ROADMAP update follows separately.

## Files Created/Modified

- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` - `OwnerFacts`
  data class + `isSynthesizedMember`, threaded through `extractFunction`/`extractProperty`; KDoc's stale
  "DEFERRED to Phase 21" paragraph replaced with the measured, cited implementation.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - `ownerFacts` val
  passed to both member-extraction call sites; `enumEntries` now reads `hasBodyOverride` from
  `AsmClassFacts.innerClassNamesOf`; the supertype partition recognizes `kotlin/Enum` by name (Rule 1 fix).
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt` - the four
  file-facade `extractFunction`/`extractProperty` call sites now pass `owner = OwnerFacts.NONE` explicitly.
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - added
  `!it.isFakeOverride` to the property-extraction filter chain (Rule 1 fix, the oracle's own latent bug).
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/DataEnumSealedExtractionTest.kt` - 10 tests:
  Task 1's filter behavior (Money/Ratio/Palette/Suit, the owner-conditioning negative control, zero
  diagnostics) and Task 2's `hasBodyOverride` ordering, all driving the real
  `MetadataModuleExtractor.extractFrom` over the real fixture jar.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataEnumSealedDifferentialTest.kt` - 4 tests:
  structural equality, zero diagnostics, per-construct attribution, falsifiability control.

## Measured `Palette` enumEntries (verbatim, both front-ends agree post-fix)

```
[KEnumEntry(name=RED, hasBodyOverride=false), KEnumEntry(name=GREEN, hasBodyOverride=true), KEnumEntry(name=BLUE, hasBodyOverride=false)]
```

## Differential test per-construct result (Task 3, verbatim)

```
the IR oracle and the metadata front-end produce structurally equal KModules for the same compile() PASSED
the metadata path reports zero diagnostics on the clean dataEnumSealed fixture() PASSED
per-construct attribution -- data class, both enums (with hasBodyOverride), and the whole sealed hierarchy match independently() PASSED
falsifiability control -- perturbing one field of the metadata module surfaces exactly one named divergence() PASSED
```

Per-construct attribution covers `Money`, `Ratio`, `Palette`, `Suit`, `Shape`, `Circle`, `Polygon`, `Square`,
`Triangle` -- every one of the 21-01 fixture's locked constructs, matched independently between the IR oracle
and the metadata front-end.

## Decisions Made

- **FILTER DECISION consumed verbatim from 21-01**: kind-based (`owner.isData && kind ==
  MemberKind.SYNTHESIZED`), no name heuristic, no enum-specific branch.
- **`kotlin/Enum` recognized by name** in `MetadataClassExtractor`'s supertype partition, mirroring the
  existing `kotlin/Any` special case (Rule 1 auto-fix, see Deviations).
- **`IrModuleExtractor`'s property filter gains `!isFakeOverride`**, mirroring its own sibling function filter
  (Rule 1 auto-fix, see Deviations) -- confined to `kettle-compiler-plugin/src/main`, which is NOT inside this
  plan's `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` "hard production-code boundary".

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `MetadataClassExtractor`'s supertype partition never recognized `kotlin/Enum`**
- **Found during:** Task 1 (`DataEnumSealedExtractionTest`'s zero-diagnostics assertion)
- **Issue:** Every real Kotlin `enum class` extends `kotlin.Enum<T>` at the metadata level, but `kotlin/Enum`
  -- like every other Kotlin compiler built-in -- has no physical `.class` file in `kotlin-stdlib`.
  `extractClass`'s supertype partition already special-cased `kotlin/Any` by name but tried to `index.resolve`
  every other classifier, so `kotlin/Enum` always failed resolution and emitted a spurious "unresolved
  supertype" diagnostic on every single enum this front-end ever extracts.
- **Fix:** Recognized `kotlin/Enum` by name, exactly like the existing `kotlin/Any` branch, narrowly scoped to
  this one measured case (the other 33 `KOTLIN_BUILTIN_CLASSIFIERS` entries are carried forward unaddressed --
  none is used as an actual supertype by any fixture through Phase 21).
- **Files modified:** `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt`
- **Verification:** `DataEnumSealedExtractionTest`'s zero-diagnostics test green; full
  `checkFrontendPurity`/`checkModelPurity` green.
- **Committed in:** `320af04` (Task 1 commit)

**2. [Rule 1 - Bug] `IrModuleExtractor` (the IR oracle) never filtered fake-override properties**
- **Found during:** Task 3 (`DataEnumSealedDifferentialTest`'s structural-equality and per-construct tests)
- **Issue:** `IrSimpleFunction.isEligibleMember()` already excludes fake overrides for FUNCTIONS, but the
  sibling property-extraction filter chain (`irClass.declarations.filterIsInstance<IrProperty>()...`) had no
  equivalent `!isFakeOverride` guard. Every real `enum class` genuinely inherits `name`/`ordinal` from
  `kotlin.Enum<T>` as real, materialized `FAKE_OVERRIDE` `IrProperty` declarations, so both leaked into
  `Palette`/`Suit`'s `KClassDecl.properties` on the IR (oracle) side -- a divergence the metadata path (which
  correctly reported empty properties, matching 21-01's own measurement) then correctly flagged.
- **Fix:** Added `!it.isFakeOverride` to the property filter chain, mirroring the function-side filter
  exactly. Confirmed harmless downstream (`kettle-mapper`'s `mapEnumClass` never reads `properties` for an
  `ENUM_CLASS`) and confirmed by re-running the FULL `kettle-compiler-plugin`/`kettle-mapper`/
  `kettle-tasty-emitter` regression suites (all green, no other test depended on the buggy leak).
- **Files modified:** `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`
- **Verification:** `DataEnumSealedDifferentialTest` 4/4 green; `DifferentialEquivalenceTest` 4/4 green
  (Phase-20 oracle regression); `IrModuleExtractorTest` full suite green; full
  `kettle-compiler-plugin`/`kettle-mapper`/`kettle-tasty-emitter` test suites green.
- **Committed in:** `998d9b7` (Task 3 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 - bug, both directly exposed by this plan's own first-ever
`ENUM_CLASS` extraction through either front-end)
**Impact on plan:** Both fixes were necessary for Task 1's and Task 3's own acceptance criteria
(zero-diagnostics, structural equality). Neither touched `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
`src/main`. No scope creep -- both are narrowly scoped to the exact measured gap, not a speculative
generalization.

## Issues Encountered

None beyond the two deviations above, both resolved within their own task with no rework needed on a later
task.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `kettle-model` is now populated faithfully for every data/enum/sealed construct this phase's fixture
  carries, proven equal to the shipped IR-plugin oracle per-construct -- the assembler/rung-3 plans (21-03
  onward) can build on `kettle-model` output with confidence.
- The `hasBodyOverride=true` GREEN entry is now genuinely reachable from the metadata path; if a later plan's
  mapper/assembler integration finds it gets refused (per `KEnumEntry.isOutOfScope`), that is an expected,
  already-designed-for outcome (`Suit`'s plain enum independently proves CPARITY-02's `values`/`fromOrdinal`
  bar regardless), not a regression.
- No blockers identified. `checkFrontendPurity`/`checkModelPurity` both green; zero production code changed
  in `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`; `.planning/REQUIREMENTS.md` untouched (this plan
  ticks nothing, `requirements: []` matching the plan's own frontmatter).

---
*Phase: 21-data-enum-sealed-derived-jar-assembly*
*Completed: 2026-09-05*

## Self-Check: PASSED

All 6 created/modified source files plus this SUMMARY.md found on disk; all 3 task commits
(`320af04`, `9b90855`, `998d9b7`) found in git history.
