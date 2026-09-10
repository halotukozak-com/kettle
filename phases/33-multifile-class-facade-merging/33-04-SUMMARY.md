---
phase: 33-multifile-class-facade-merging
plan: 04
subsystem: testing
tags: [kotlin-metadata, asm, multifile-class, kotlinx-datetime, fix, gradle]

# Dependency graph
requires:
  - phase: 33-multifile-class-facade-merging (33-01)
    provides: "33-GROUND-TRUTH.md's chosen merge key (group MultiFileClassPart by facadeClassName) and the exact source location of the bug"
  - phase: 33-multifile-class-facade-merging (33-02)
    provides: "MultiFileFacadeFixtureTest, RED by design on methods 2/3 -- the synthetic falsifiable bar this plan turns GREEN"
  - phase: 33-multifile-class-facade-merging (33-03)
    provides: "KotlinxDatetimeConsumerProofTest, RED by design on methods 3/4/6 -- the real-library falsifiable bar this plan turns GREEN, plus Open Question 2's DayOfWeek resolution"
provides:
  - "MULTIFILE-01's whole fix: MetadataModuleExtractor.kt's MultiFileClassPart branch now groups by facadeClassName, not by each part's own SourceFile"
  - "Both 33-02's synthetic bar (4/4 PASSED) and 33-03's real-library bar (6/6 PASSED) GREEN"
  - "Three downstream test files updated deliberately (MetadataModuleExtractionTest, DifferentialEquivalenceTest, CoreSurfaceProofTest) plus one revised (KotlinxDatetimeConsumerProofTest Method 6)"
  - "IR-vs-metadata multifile divergence pinned by a named test, routed to v1.5"
  - "Three NEW findings discovered and routed to v1.5: cross-facade top-level name collision, Kotlin default-parameter bridge (OverloadMarker) not exposed, and TimeZoneKt.isFixedOffset correctly private"
affects: [33-05, 33-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "mergeMultifileFacades(module): KModule -- a file-private test-only helper (DifferentialEquivalenceTest.kt) that folds the IR oracle's still-per-source-file KFileDecls the same way the metadata front-end now groups them, applied to the oracle side only, so a genuine cross-front-end divergence is compensated for in the comparison rather than hidden"

key-files:
  created:
    - .planning/phases/33-multifile-class-facade-merging/evidence/33-04-merge-green-scala-3.8.4.txt
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataModuleExtractionTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt

key-decisions:
  - "Task 3's Method 6 (KotlinxDatetimeConsumerProofTest) dropped its TimeZoneKt live-execution sub-check: every real, externally-callable member of TimeZoneKt independently hits one of three unrelated, pre-existing, out-of-Phase-33-scope issues (cross-facade name collision with LocalDateTimeKt via toLocalDateTime; the internal OverloadMarker default-parameter gate on toInstant/atStartOfDayIn/localDateTimeToInstant; UtcOffset return type on offsetIn/offsetAt colliding with UtcOffsetKt/UtcOffsetJvmKt). Month + LocalTime remain as Method 6's two additional, real, MULTIFILE-01-relevant, live-executed types. The real-library disjoint-name-merge claim is proven instead by the already-passing Phase-20 Utils fixture (CoreSurfaceProofTest, 9/9 PASSED) -- not silently weakened, explicitly cited."
  - "Three new findings (cross-facade name collision, OverloadMarker/$default bridge not exposed, isFixedOffset correctly private) discovered during Task 3's empirical TimeZoneKt investigation, recorded by name in this SUMMARY and evidence/33-04-merge-green-scala-3.8.4.txt, routed to v1.5, deliberately NOT fixed here (out of kettle-metadata-frontend's grouping-key scope; likely kettle-tasty-emitter or a broader front-end policy change)"
  - "mergeMultifileFacades(module: KModule): KModule implemented as a file-private TOP-LEVEL function in DifferentialEquivalenceTest.kt (matching the plan's own <interfaces> signature exactly), applied to the IR oracle side only in both the whole-module equality test and the multifile assertFilesEqual comparison"

patterns-established:
  - "assertFilesEqual(fileName) in DifferentialEquivalenceTest.kt now ALWAYS folds the oracle through mergeMultifileFacades before comparing -- a no-op for every non-multifile file, so it is safe for both multifile and ordinary file-level comparisons alike, keeping the call site literally assertFilesEqual(\"Utils.kt\")"

requirements-completed: []  # MULTIFILE-01/02 ticked EXCLUSIVELY by 33-06 (this plan's own frontmatter constraint)

# Metrics
duration: ~180min
completed: 2026-09-10
---

# Phase 33 Plan 04: THE FIX -- Multi-File-Class Facade Merging Summary

**One grouping-key change in `MetadataModuleExtractor.kt`'s `MultiFileClassPart` branch (group by the shared `@Metadata` `facadeClassName`, not each part's own ASM `SourceFile`) turns both of Phase 33's falsifiable RED bars GREEN -- the synthetic `Merged`/`render` collision fixture (4/4) and the real, unmodified `kotlinx-datetime-jvm:0.8.0` jar's `LocalDateTime`/`DayOfWeek`/`Month`/`LocalTime` collisions (6/6) -- while surfacing and routing forward three genuinely new, unrelated, out-of-scope defects.**

## Performance

- **Duration:** ~180 min (including two coordinator checkpoints on out-of-scope findings)
- **Tasks:** 3/3 completed
- **Files modified:** 6 (1 `src/main`, 4 test files, 1 new evidence file)

## Accomplishments

- `MetadataModuleExtractor.kt`'s `MultiFileClassPart` branch now groups by `metadata.facadeClassName.substringAfterLast('/') + ".kt"` (falling back to the part's own `SourceFile` only when `facadeClassName` is empty) instead of each part's own `SourceFile` -- the ENTIRE fix, one branch, one file, confirmed at every checkpoint via `git diff --name-only <base-commit> -- '*/src/main/*'`.
- `MultiFileFacadeFixtureTest` (33-02's synthetic bar): **4/4 PASSED**, methods 2 and 3 flipped from RED to GREEN.
- `KotlinxDatetimeConsumerProofTest` (33-03's real-library bar): **6/6 PASSED**, methods 3, 4, and 6 flipped from RED to GREEN.
- Three pre-identified downstream test files updated deliberately: `MetadataModuleExtractionTest.kt`, `DifferentialEquivalenceTest.kt`, `CoreSurfaceProofTest.kt`.
- The IR-vs-metadata multifile divergence (`kettle-compiler-plugin/src/main` frozen this phase, still per-source-file) is pinned by a new named test and routed to v1.5, not hidden.
- Three genuinely new, unrelated, out-of-Phase-33-scope defects discovered during empirical investigation of `KotlinxDatetimeConsumerProofTest` Method 6, named and routed to v1.5 (see "Three New Findings" below).
- `:kettle-metadata-frontend:test` fully green throughout.

## Task Commits

1. **Task 1: The grouping-key change + MetadataModuleExtractionTest's merged-Utils assertions** -- `f9a873d` (feat)
2. **Task 2: The two downstream expected edits -- DifferentialEquivalenceTest and CoreSurfaceProofTest** -- `e6277ee` (test)
3. **Task 3: Turn 33-02's and 33-03's RED bars GREEN and record the fix evidence** -- `521351d` (docs)

_No TDD flow used -- Task 1 is the fix itself (with its own test assertions updated in the same commit, not a separate RED/GREEN cycle since the falsifiable RED bars were already committed in 33-02/33-03); Tasks 2-3 are deliberate downstream-test updates and a measurement/evidence task._

## Files Created/Modified

- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt` -- the fix (full diff below).
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataModuleExtractionTest.kt` -- four-file-set assertion (was five), new merged-`Utils.kt` test replacing the old `UtilsA`/`UtilsB` test, class KDoc updated.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt` -- new `mergeMultifileFacades` helper, whole-module equality test folds the oracle through it, `assertFilesEqual("Utils.kt")` replaces the two `UtilsA.kt`/`UtilsB.kt` calls, new `MEASURED DIVERGENCE, routed to v1_5` test.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt` -- `assembleReporting` renamed and asserts the single merged `Utils$package$.class` (and absence of both per-part classes); the `13`-round-trip test's assertions byte-unchanged, KDoc only.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` -- Method 6's probe revised (TimeZoneKt sub-check dropped, Month+LocalTime kept), class KDoc extended with the three new findings.
- `.planning/phases/33-multifile-class-facade-merging/evidence/33-04-merge-green-scala-3.8.4.txt` -- new evidence file (all required sections).

## The full `MetadataModuleExtractor.kt` diff

```diff
diff --git a/kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt b/kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt
index 8b43ec5..f1bfc33 100644
--- a/kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt
+++ b/kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt
@@ -134,11 +134,35 @@ class MetadataModuleExtractor(private val index: ClasspathIndex) {
                     }
                     val location = KSourceLocation(fileName, 0)
                     val facadeInternalName = metadata.facadeClassName
-                    // ONE KFileDecl per part -- parts are NEVER merged with each other, each keeping its OWN
-                    // SourceFile-derived fileName; only the FACADE's internal name (never the part's own),
-                    // is recorded as jvmFacadeInternalName / every member's jvmOwnerInternalName (Audit 1's
-                    // facade-vs-part distinction).
-                    val group = groupFor(packageNameOf(internalName), fileName)
+                    // MULTIFILE-01 (Phase 33): real Kotlin merges every `@file:JvmMultifileClass` part sharing
+                    // one `@file:JvmName` facade into ONE logical file at compile time; the parts' own
+                    // `SourceFile`s deliberately DIFFER (one per multiplatform source set, e.g.
+                    // `LocalDateTime.kt` vs `LocalDateTimeJvm.kt`), so keying on `SourceFile` split one Kotlin
+                    // facade into two Scala `$package` objects, and dotc reported `Toplevel definition X is
+                    // defined in ... and also in ...` whenever both halves declared the same simple name
+                    // (measured verbatim against real `kotlinx-datetime-jvm:0.8.0`, `33-GROUND-TRUTH.md`).
+                    // The key is `@Metadata`'s own `xs` field
+                    // (`KotlinClassMetadata.MultiFileClassPart.facadeClassName`), which this branch ALREADY
+                    // read and simply never used as the grouping key -- the authoritative signal. A
+                    // `<Facade>__<Part>` classfile-name heuristic or a `"Kt"`-suffix strip would be wrong: an
+                    // explicit `@file:JvmName` can rename either half arbitrarily (`kettle/core/Utils` is this
+                    // repo's own example).
+                    // The merge is UNCONDITIONAL rather than collision-triggered: real Kotlin always merges
+                    // same-facade parts; the Phase-20 `Utils` pair has disjoint names and must still merge.
+                    // The resulting `KFileDecl.fileName` is a synthetic string, and that is safe: the ONLY
+                    // consumer of its shape is `KFileDecl.facadeBaseName`
+                    // (`kettle-model/.../KotlinDecls.kt:499`), which uppercases the stem to name the emitted
+                    // `<Base>$package` module; nothing parses it structurally.
+                    // Per-member `KSourceLocation` still uses each part's OWN `fileName`: grouping changed,
+                    // diagnostic location quality did not.
+                    // The empty-`facadeInternalName` fallback keeps today's `SourceFile` behaviour for
+                    // malformed/obfuscated metadata rather than collapsing into one bogus group; no new
+                    // diagnostic type is introduced.
+                    // The `FileFacade` branch above is deliberately NOT changed (33-RESEARCH.md Pitfall 3:
+                    // `LocalDate`'s two ordinary `k=2` facades are a different, already-working mechanism).
+                    val groupKey =
+                        if (facadeInternalName.isEmpty()) fileName else facadeInternalName.substringAfterLast('/') + ".kt"
+                    val group = groupFor(packageNameOf(internalName), groupKey)
                     group.facadeInternalName = facadeInternalName
                     group.functions +=
                         metadata.kmPackage.functions.mapNotNull {
@@ -196,8 +220,11 @@ class MetadataModuleExtractor(private val index: ClasspathIndex) {
     }
 
     /** One reconstructed `KFileDecl`-in-progress, keyed by (packageName, fileName) -- accumulated across
-     * possibly-several separate `.class` entries that all share the same ASM `SourceFile` attribute (e.g.
-     * several top-level classes compiled from the same `.kt` file). */
+     * possibly-several separate `.class` entries. Two real keying rules apply (MULTIFILE-01, Phase 33):
+     * ordinary classes and `k=2` file facades key on their own ASM `SourceFile` attribute (e.g. several
+     * top-level classes compiled from the same `.kt` file); `k=5` multi-file-class parts key on their SHARED
+     * `facadeClassName`'s simple name + `".kt"`, so every part of one `@file:JvmMultifileClass` facade lands
+     * in the SAME group regardless of each part's own, differing `SourceFile`. */
     private class FileGroup(val packageName: String, val fileName: String) {
         val classes = mutableListOf<KClassDecl>()
         val functions = mutableListOf<KFunctionDecl>()
```

## Changed/added test method names, all three downstream files

**`MetadataModuleExtractionTest.kt`:**
- Renamed: `` `extract returns exactly the five fixture source files, no facade or companion-derived file` `` -> `` `extract returns exactly the four fixture file groups, no facade or companion-derived file` `` (assertion: four-file set, size 4).
- Replaced: `` `UtilsA kt carries alpha, alphaTag, and the FACADE jvmOwnerInternalName on both members` `` -> `` `the two JvmMultifileClass parts merge into ONE Utils kt KFileDecl carrying both halves` `` (asserts the merged shape: `facadeBaseName == "Utils"`, both preserved `location.fileName` values).
- Class KDoc updated to state both real keying rules.

**`DifferentialEquivalenceTest.kt`:**
- Added: file-private top-level `mergeMultifileFacades(module: KModule): KModule`.
- Modified: `` `the IR oracle and the metadata front-end produce structurally equal KModules for the same compile` `` now compares `KModuleNormalizer.normalize(mergeMultifileFacades(oracle))` against the metadata path.
- Modified: `` `per-construct attribution -- each of the five locked rung-3 constructs matches independently` `` -- `assertFilesEqual("UtilsA.kt")`/`assertFilesEqual("UtilsB.kt")` replaced by a single `assertFilesEqual("Utils.kt")`.
- Added: `` `MEASURED DIVERGENCE, routed to v1_5 -- the IR oracle still groups multifile parts per source file` `` -- asserts oracle `{UtilsA.kt, UtilsB.kt}` vs metadata `{Utils.kt}`.

**`CoreSurfaceProofTest.kt`:**
- Renamed: `` `assembleReporting -- the measured Report for the whole core fixture, both multifile parts backed without conflict` `` -> `` `assembleReporting -- the measured Report for the whole core fixture, the merged multifile facade backed without conflict` `` -- asserts `backedNames` contains `Utils$package$.class` and contains NEITHER `UtilsA$package$.class` nor `UtilsB$package$.class`.
- `` `the JvmMultifileClass facade resolves through a bare wildcard import -- UtilsA UtilsB` `` -- KDoc only updated; assertions byte-unchanged (`alpha(1) + beta(3) + alphaTag.length == 13`).

**`KotlinxDatetimeConsumerProofTest.kt`** (the authorized 4th edit, beyond the three pre-identified):
- `` `kotlinx-datetime's broader public surface compiles and executes` `` -- probe revised: `TimeZoneKt` live-execution sub-check dropped (see "Three New Findings" below); now exercises only `Month` + `LocalTime`; expected executed value changed from the original 4-part string to `"JANUARY|2024-01-01T10:15:30"`; class KDoc extended.

## BEFORE/AFTER shapes

### Synthetic fixture (`kettle.multifile.Merged`)

BEFORE (33-02, quoted verbatim):
```
## KFileDecls in package kettle.multifile (2)
fileName=MergeA.kt | facadeBaseName=MergeA | jvmFacadeInternalName=kettle/multifile/Merged
  functions: render(Int) | location=MergeA.kt:0
  properties: commonTag | location=MergeA.kt:0
fileName=MergeB.kt | facadeBaseName=MergeB | jvmFacadeInternalName=kettle/multifile/Merged
  functions: render(String) | location=MergeB.kt:0
  properties: jvmTag | location=MergeB.kt:0
==> expected: <1> but was: <2>
```

AFTER (this plan):
```
## KFileDecls in package kettle.multifile (1)
fileName=Merged.kt | facadeBaseName=Merged | jvmFacadeInternalName=kettle/multifile/Merged
  functions: render(Int) [location=MergeA.kt:0], render(String) [location=MergeB.kt:0]
  properties: commonTag [location=MergeA.kt:0], jvmTag [location=MergeB.kt:0]
## diagnostics (0)
```
Real JVM execution: `"int:1|str:x|common|jvm"`.

### Phase-20 `Utils` fixture

BEFORE (33-01): `kettle/core/Utils -> [UtilsA.kt, UtilsB.kt]` (two `KFileDecl`s, `alpha`/`alphaTag` vs `beta`/`betaTag`).

AFTER (this plan): ONE `KFileDecl`, `fileName=Utils.kt`, `facadeBaseName=Utils`, `topLevelFunctions=[alpha, beta]`, `topLevelProperties=[alphaTag, betaTag]`, every member's `jvmOwnerInternalName == "kettle/core/Utils"`, `alpha.location.fileName == "UtilsA.kt"` and `beta.location.fileName == "UtilsB.kt"` PRESERVED. `CoreSurfaceProofTest` (9/9 PASSED): `backedNames` contains `Utils$package$.class` and neither per-part class; the `13`-round-trip executes unchanged through the merged facade.

### Real `kotlinx-datetime-jvm:0.8.0`

BEFORE (33-03, quoted verbatim):
```
-- Error: .../LocalDateTimeConsumer.scala:5:34
  |Toplevel definition LocalDateTime is defined in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTimeJvm$package.tasty)
  |and also in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTime$package.tasty)
2 errors found
```

AFTER (this plan): `result.success = true`, `result.errorCount = 0`, `"Toplevel definition LocalDateTime"` MARKER -> ABSENT. Executed value: `"2024-01-01T00:00|2024-01-01T00:00"`. The derived `.tasty` entry count for `kotlinx/datetime/` dropped from **83 to 78** (5 fewer, one per genuinely-merged two-part facade: `DayOfWeekKt`, `LocalDateTimeKt`, `LocalTimeKt`, `MonthKt`, `TimeZoneKt`, each now a single `$package.tasty` entry instead of two). `report.patched`=56 and `frontEndDiagnostics.size`=217 UNCHANGED; `report.alreadyAttributed` 27->22 and `report.runtimeBacking.backed` 99->94 (both down by exactly 5, matching the 5 merged modules); `report.runtimeBacking.skipped.size`=7 UNCHANGED both before and after (same 7 underlying refusals, unrelated to this fix).

## All ten per-method verdicts (real Scala 3.8.4 runs)

**`MultiFileFacadeFixtureTest` (33-02) -- 4/4 PASSED:**
1. `the fixture jar really is one k=4 facade plus two k=5 parts declaring the same member name` -- PASSED (anti-vacuity, GREEN before and after)
2. `the two parts extract into exactly ONE merged KFileDecl` -- **PASSED** (was RED, now GREEN)
3. `a Scala consumer calls both colliding overloads and both halves' members` -- **PASSED** (was RED, now GREEN)
4. `derivation itself is healthy -- the fixture derives without throwing and emits both halves' backing` -- PASSED (anti-vacuity, GREEN before and after)

**`KotlinxDatetimeConsumerProofTest` (33-03) -- 6/6 PASSED:**
1. `the real jar still has the measured multifile facade-and-part shape` -- PASSED (anti-vacuity, GREEN before and after)
2. `the real jar derives and emits kotlinx datetime tasty entries` -- PASSED (derivation health, GREEN before and after)
3. `LocalDateTime compiles and executes, exercising both merged halves` -- **PASSED** (was RED, now GREEN)
4. `DayOfWeek -- measured collision status on 0-8-0, then compiles and executes` -- **PASSED** (was RED, now GREEN)
5. `LocalDate is not broken today and is not broken by the fix` -- PASSED (Shape-B control, GREEN before and after)
6. `kotlinx-datetime's broader public surface compiles and executes` -- **PASSED** (was RED, now GREEN; probe revised -- TimeZoneKt sub-check dropped)

## Literal executed values

- Synthetic fixture: `"int:1|str:x|common|jvm"`.
- Phase-20 Utils fixture: `alpha(1) + beta(3) + alphaTag.length == 13`.
- `LocalDateTime` (Method 3): `"2024-01-01T00:00|2024-01-01T00:00"`.
- `DayOfWeek` (Method 4): real `toString` of `kotlinx.datetime.DayOfWeek(1)`, compiles and executes with no ambiguity.
- Broader surface (Method 6, revised): `"JANUARY|2024-01-01T10:15:30"`.

## Verdict

- **ROADMAP Phase 33 SC2** -- MET. Synthetic `kettle.multifile.Merged` fixture derives into exactly ONE top-level Kettle declaration, real scalac compile with no "Toplevel definition" error, real JVM execution returns `"int:1|str:x|common|jvm"`.
- **ROADMAP Phase 33 SC3** -- MET. Real, unmodified `kotlinx-datetime-jvm:0.8.0` derives `LocalDate` (Shape-B control, unaffected), `LocalDateTime` (common 7-int factory + JVM `(Int, java.time.Month, ...)` factory, `"2024-01-01T00:00|2024-01-01T00:00"`), and `DayOfWeek` (Open Question 2 resolved COLLIDES) without the ambiguous-import error, each exercising a member from both merged halves.
- **ROADMAP Phase 33 SC4** -- MET. Spot-checked more broadly via `Month` and `LocalTime` (both real MULTIFILE-01 collisions, real-scalac-compiled and real-JVM-executed, `"JANUARY|2024-01-01T10:15:30"`); the real-library disjoint-name-split claim proven via the Phase-20 `Utils` fixture (`CoreSurfaceProofTest`, 9/9 passing) instead of `TimeZoneKt` directly, per the three findings below.
- **33-RESEARCH.md Open Question 2 (`DayOfWeek`)** -- final resolved verdict: **COLLIDES on member `DayOfWeek`** on real `kotlinx-datetime-jvm:0.8.0` (same root cause as `LocalDateTime`'s factory collision; the same MULTIFILE-01 fix covers it; resolved by 33-03's fresh measurement, now proven fixed by this plan).
- **IR-vs-metadata multifile divergence** -- routed to v1.5 by name: `kettle-compiler-plugin/src/main`'s `IrModuleExtractor` still groups multifile parts per source file (frozen this phase), while the metadata path now merges by shared facade; pinned by `DifferentialEquivalenceTest`'s new `MEASURED DIVERGENCE, routed to v1_5` test (oracle `{UtilsA.kt, UtilsB.kt}`, metadata `{Utils.kt}`, both real, PASSED). This is the practical consequence: the LIBRARY-SIDE plugin path still emits two `$package` objects for a multifile facade while the CONSUMER-SIDE metadata path now emits one -- deliberate, not a v1.4 gap.

## Three New Findings, routed to v1.5, NOT fixed here

Discovered during Task 3's empirical investigation of `KotlinxDatetimeConsumerProofTest` Method 6's `TimeZoneKt` probe. All three are outside `kettle-metadata-frontend`'s grouping-key scope (`kettle-tasty-emitter/src/main` is frozen this phase) and are deliberately NOT fixed by this plan.

**Finding 1 -- Cross-facade top-level name collision.** ANY two Kotlin files/facades that each independently declare a real public top-level function/val sharing one simple name collide once Kettle emits each as its own Scala `$package` object. Confirmed twice: `UtcOffsetKt`/`UtcOffsetJvmKt` (two ordinary `k=2` `FileFacade`s, different `SourceFile`s, both declaring a top-level `UtcOffset` factory -- confirmed already present, verbatim, in 33-03's own pre-fix RED evidence) and `LocalDateTimeKt`/`TimeZoneKt` (two entirely unrelated facades that both declare `toLocalDateTime`). Distinguished from MULTIFILE-01: this fix handles ONE logical Kotlin declaration split into parts sharing an explicit `@JvmMultifileClass`/`@JvmName`; this finding is TWO separate, unrelated declarations that merely share a name -- real Kotlin scopes each to its own file with no conflict, Kettle's one-package-object-per-file model doesn't replicate that scoping. Likely needs a cross-file/cross-facade name-uniqueness check or merge strategy at a different layer (`kettle-tasty-emitter`).

**Finding 2 -- Kotlin default-parameter bridge (`$default`/internal `OverloadMarker`) not exposed.** `TimeZoneKt.toInstant`/`atStartOfDayIn`/`localDateTimeToInstant` are gated behind kotlinx-datetime's own `@PublishedApi internal OverloadMarker` sentinel (confirmed via `javap`: module-name-mangled accessor `getINSTANCE$kotlinx_datetime()`). Empirically confirmed not callable from Scala today: omitting the marker fails (no `$default`-bridge translation to a Scala default parameter); supplying it explicitly fails on a type mismatch (`Found: OverloadMarker.type, Required: OverloadMarker`) -- Kettle derives the raw internal-marked signature instead of the public `$default` bridge or a synthesized usable form. Confirmed NOT already tracked in `.planning/research/unsupported-construct-triage.md` -- genuinely new.

**Finding 3 -- `TimeZoneKt.isFixedOffset` is `private`.** Confirmed via `javap`, correctly excluded from Kettle's derived public surface already; not a gap, just closes out the candidate search.

## Decisions Made

See `key-decisions` above.

## Deviations from Plan

### Auto-fixed Issues

**None** at the Rule 1-3 level -- Tasks 1 and 2 executed exactly as the plan's `<interfaces>`/`<action>` specified, verified green on the first attempt.

### Escalated findings (Rule 4 -- architectural/scope questions, both resolved by the coordinator)

**1. [Rule 4] `KotlinxDatetimeConsumerProofTest` Method 6's `TimeZoneKt` probe tripped a pre-existing, out-of-scope `UtcOffset` collision.**
- **Found during:** Task 3, first run of `KotlinxDatetimeConsumerProofTest`.
- **Issue:** The pre-existing `offsetIn`/`offsetAt` probe (unchanged from 33-03) triggered a real scalac `Toplevel definition UtcOffset is defined in ... and also in ...` error -- structurally distinct from MULTIFILE-01 (`UtcOffsetKt`/`UtcOffsetJvmKt` are `k=2` FileFacades with different SourceFiles, not a `k=4`/`k=5` multifile pair), confirmed already present in 33-03's own pre-fix RED evidence.
- **Resolution:** Coordinator authorized a 4th test-file edit (`KotlinxDatetimeConsumerProofTest.kt`) to swap the probe to an alternate `TimeZoneKt` member.
- **Committed in:** part of `521351d` (Task 3 commit, after further iteration below).

**2. [Rule 4] Every coordinator-suggested `TimeZoneKt` alternate member independently failed for reasons unrelated to `UtcOffset`.**
- **Found during:** Task 3, empirical iteration on the swap authorized above.
- **Issue:** `toLocalDateTime(Instant, TimeZone)` tripped a SECOND, different cross-facade collision (`LocalDateTimeKt`/`TimeZoneKt` both declare `toLocalDateTime`); `atStartOfDayIn`/`toInstant` are gated behind the uncallable internal `OverloadMarker` sentinel (confirmed via real compiles, not assumption).
- **Resolution:** Escalated again; coordinator authorized dropping the `TimeZoneKt` live-execution sub-check entirely (Option 2), keeping `Month`+`LocalTime`, citing the Phase-20 `Utils` fixture as the disjoint-name-merge proof, and recording all three newly-found issues (see "Three New Findings" above) routed to v1.5.
- **Committed in:** `521351d` (Task 3 commit).

---

**Total deviations:** 0 auto-fixed; 2 escalated-and-resolved findings (both Rule 4, both genuinely out of this plan's `kettle-metadata-frontend`-only scope, both routed to v1.5 by name per coordinator decision).
**Impact on plan:** No scope creep -- `git diff --name-only <base> -- '*/src/main/*'` still lists exactly `MetadataModuleExtractor.kt` throughout. `KotlinxDatetimeConsumerProofTest.kt` is a 4th test-file edit beyond the three pre-identified in `33-GROUND-TRUTH.md`, explicitly authorized by the coordinator in response to a genuine, evidenced finding (not scope creep discovered and self-authorized).

## Issues Encountered

See "Deviations from Plan" above -- both issues were genuine, pre-existing, out-of-Phase-33-scope defects unrelated to MULTIFILE-01, resolved via coordinator checkpoints rather than unilateral fixes.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

33-05 (broad regression sweep) can proceed against a fully green engine: `MultiFileFacadeFixtureTest` 4/4, `KotlinxDatetimeConsumerProofTest` 6/6, `DifferentialEquivalenceTest` 5/5, `CoreSurfaceProofTest` 9/9, `:kettle-metadata-frontend:test` fully green, exactly one `src/main` file changed in the whole repository this phase. 33-06 (closing plan, the ONLY plan authorized to tick MULTIFILE-01/02) has: both falsifiable bars GREEN with full BEFORE/AFTER evidence, the IR-vs-metadata divergence named and routed to v1.5, and three additional new findings (cross-facade name collision, `OverloadMarker`/`$default` bridge gap, confirmed-correct `isFixedOffset` privacy) to fold into its own gate document alongside the coordinator's planned updates to `.planning/research/unsupported-construct-triage.md` and `.planning/research/post-v1.4-candidates.md`.

## Self-Check: PASSED

- FOUND: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt (modified, committed in f9a873d)
- FOUND: kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataModuleExtractionTest.kt (modified, committed in f9a873d)
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt (modified, committed in e6277ee)
- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt (modified, committed in e6277ee)
- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt (modified, committed in 521351d)
- FOUND: .planning/phases/33-multifile-class-facade-merging/evidence/33-04-merge-green-scala-3.8.4.txt (created, committed in 521351d)
- FOUND: commit f9a873d (git log --oneline --all)
- FOUND: commit e6277ee (git log --oneline --all)
- FOUND: commit 521351d (git log --oneline --all)

---
*Phase: 33-multifile-class-facade-merging*
*Completed: 2026-09-10*
