---
phase: 119-front-end-extractor-pickler-decomposition
plan: 05
subsystem: refactoring
tags: [kotlin-metadata, extractClass, decomposition, refactor-06, kettle-metadata-frontend]

requires:
  - phase: 119-front-end-extractor-pickler-decomposition
    provides: "119-04's GREEN-first secondary-constructor regression pin, the one previously-unpinned hazard on this extraction branch"
provides:
  - "MetadataClassExtractor.extractClass decomposed into 2 named helpers (extractPrimaryConstructorParams, extractSecondaryConstructors), zero behavior change, both carrying the house context(location, scope) header"
  - "A recorded premise correction to ROADMAP SC3: the metadata side has no 3rd 'JVM-internal-name computation' helper -- it is a one-line field read, not a computation, so the metadata side gets 2 helpers where the IR side (119-03) has 3"
affects: [119-06]

tech-stack:
  added: []
  patterns:
    - "Verbatim block extraction into context-headed private fun helpers, proven with verify_verbatim_move.py per block, when the moved code calls a context-requiring member like KmValueParameter.toKotlin()"

key-files:
  created: []
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt

key-decisions:
  - "Both new helpers declare context(location: KSourceLocation, scope: TypeParameterScope), not just the secondary-constructor one: both call KmValueParameter.toKotlin(), which MetadataTypeMapper declares with that same context header (MetadataTypeMapperImpl.kt ~line 209-210). This is a confirmed divergence from the IR twins (119-03), which take irClass/file as plain parameters and need no header -- not something to flatten to match."
  - "No jvmInternalNameOf wrapper added. val classInternalName = classFile.internalName is a field read, not a computation; a wrapper would be pure indirection. This is a premise correction to ROADMAP SC3's 'mirroring the same shape': the metadata side gets 2 helpers where the IR side has 3, by design, not omission."
  - "isOuterGeneric, primaryCtor and isInner stay inline in extractClass at their original positions, matching 119-03's same choice on the IR side."

requirements-completed: []

duration: 25min
completed: 2026-11-05
---

# Phase 119 Plan 05: MetadataClassExtractor.extractClass Decomposition Summary

**Split `MetadataClassExtractor.extractClass` (kettle-metadata-frontend) into 2 named, verbatim-moved, context-headed private helpers -- `extractPrimaryConstructorParams`, `extractSecondaryConstructors` -- zero behavior change, full module suite unchanged at 152/0/0/0 (including 119-04's new pin), plus the compiler-plugin differential suite and testkit's InnerClassConsumerProofTest both green.**

## Performance

- **Duration:** 25 min
- **Started:** 2026-11-05T04:10:00Z (approx, worktree setup)
- **Completed:** 2026-11-05T04:36:00Z
- **Tasks:** 2
- **Files modified:** 1 (production); evidence only for Task 2

## Accomplishments
- Extracted `extractSecondaryConstructors(kmClass: KmClass): List<KSecondaryConstructor>` -- the secondary-constructor param/location-fixing read -- moved verbatim (comment included, exactly once), carrying `context(location: KSourceLocation, scope: TypeParameterScope)`.
- Extracted `extractPrimaryConstructorParams(primaryCtor: KmConstructor?, isInner: Boolean, ownerInternalName: String?): List<KValueParam>` -- the declared-ctor-params read plus the inner-class outer-param folding -- moved verbatim, carrying the same context header.
- Added the `kotlin.metadata.KmConstructor` import in sorted position among the existing `kotlin.metadata.*` imports.
- Left `val classInternalName = classFile.internalName` and its comment untouched inline -- no `jvmInternalNameOf` wrapper, per the plan's confirmed research correction that this is a field read, not a computation.
- Left `isOuterGeneric`, `primaryCtor`, and `isInner` inline in `extractClass` at their original call-order positions, mirroring 119-03's same choice on the IR side.
- Ran the full `kettle-metadata-frontend` suite (152 tests including 119-04's pin), the `kettle-compiler-plugin` `*Differential*` suite (28 tests across 6 classes), and `kettle-testkit`'s `InnerClassConsumerProofTest` (4 tests) in a detached worktree: all 3 `BUILD SUCCESSFUL`, 0 failures/errors across all three gates.

## Task Commits

Each task was committed atomically:

1. **Task 1: Extract the 2 metadata helpers with their context headers, compiling after each** - `c4ac704d` (refactor)
2. **Task 2: Gate kettle-metadata-frontend in full, plus the differential and inner-class consumer-proof guards** - no commit (evidence-only task; no repo files changed)

**Plan metadata:** (this SUMMARY's own commit)

## Files Created/Modified
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - `extractClass`'s constructor section now orchestrates 2 named helpers via `val ctorParams = extractPrimaryConstructorParams(primaryCtor, isInner, ownerInternalName)` and `val secondaryConstructors = extractSecondaryConstructors(kmClass)`; both helper declarations follow `extractClass`'s closing brace, before `ClassName.toKSealedSubclass`. 29 insertions / 16 deletions.

## Decisions Made
- Both new helpers carry `context(location: KSourceLocation, scope: TypeParameterScope)`, confirmed against `MetadataTypeMapper`'s own declaration of `KmValueParameter.toKotlin()` (MetadataTypeMapperImpl.kt lines 209-210) -- both helper bodies call `toKotlin()`, so both need the full header, unlike the IR twins which take no context at all.
- No `jvmInternalNameOf` helper added; the metadata side's "JVM internal name" step stays the direct one-line field read it always was. Recorded here as the premise correction to ROADMAP SC3's "mirroring the same shape" for 119-06 to pick up: **the metadata side gets 2 helpers where the IR side (119-03) has 3, because there is no 3rd computation to extract on this side -- `classFile.internalName` is a self-reported ASM field read, not a derivation.**
- `isOuterGeneric`, `primaryCtor`, and `isInner` stay inline in `extractClass`, each at its original position, each called/read exactly once by its helper plus any later inline use (`primaryCtor?.visibility` at the end of `extractClass`, `isInner` by the inline `isOuterGeneric` expression).

## Deviations from Plan

None - plan executed exactly as written. The only "divergence" from the IR sibling shape (both helpers needing the context header; only 2 helpers instead of 3) was explicitly called out and pre-resolved by the plan itself, not discovered during execution.

## Issues Encountered
None. WARN_AFTER (0) equaled WARN_BEFORE (0) on the first compile after each extraction; no "unused context parameter" warning appeared, so no `_` rename was needed.

## User Setup Required
None - no external service configuration required.

## Verification Evidence

- Compile-per-step gate (detached worktree `git worktree add --detach "$SCRATCH/wt" HEAD`): `:kettle-metadata-frontend:compileKotlin` succeeded after extracting `extractSecondaryConstructors` alone (`BUILD SUCCESSFUL in 11s`), then succeeded again after extracting `extractPrimaryConstructorParams` plus the `KmConstructor` import and rewriting the constructor section (`:kettle-metadata-frontend:compileKotlin :kettle-metadata-frontend:compileTestKotlin --rerun`, `BUILD SUCCESSFUL in 11s`). `grep -c '^w: .*MetadataClassExtractor.kt'` was `0` both before and after.
- Acceptance-criteria grep line (run from the main repo root) printed, in order: `1`, `1`, `3`, `1`, `1`, `4`, `1`, `0`, `1` -- exactly as required (1 each helper declaration, 3 context headers total [2 new + the pre-existing `toKSealedSubclass` one], 1 each call site, 4 total declaration+call occurrences, 1 `classInternalName` line, 0 `jvmInternalNameOf`, 1 new import).
- `grep -B1 -nE` confirmed the line directly above each of `private fun extractPrimaryConstructorParams(` (line 418) and `private fun extractSecondaryConstructors(` (line 435) is the `context(location: KSourceLocation, scope: TypeParameterScope)` header (lines 417, 434).
- All 3 `verify_verbatim_move.py` calls against `$PLAN_START` (`541cb178`) printed `hits=1`.
- Line-order check: `val ctorParams = extractPrimaryConstructorParams(...)` (line 224) precedes `val isOuterGeneric = isInner && ...` (line 225), which precedes `val secondaryConstructors = extractSecondaryConstructors(kmClass)` (line 227), which precedes `val classInternalName = classFile.internalName` (line 232) -- original relative order preserved exactly.
- `git show --stat c4ac704d` lists only `MetadataClassExtractor.kt`.
- Full-module suite (`:kettle-metadata-frontend:test --rerun --continue`, same worktree): `BUILD SUCCESSFUL in 18s`; aggregated JUnit XML totals across the module: 152 tests, 0 failures, 0 errors, 0 skipped -- matches 119-04's own measured post-pin baseline exactly (151 + the 1 new pin). The pin's own testcase, `secondary constructors extract their params and the class source location`, is present with no `<failure` child.
- Compiler-plugin differential suite (`:kettle-compiler-plugin:test --tests "*Differential*" --rerun --continue`): `BUILD SUCCESSFUL in 1m 26s`; 28 tests aggregated across 6 classes (`DataEnumSealedDifferentialTest`, `DifferentialEquivalenceTest`, `FidelityReachDifferentialTest`, `InnerClassDifferentialTest`, `NestedClassifierDifferentialTest`, `SuspendDetectionDifferentialTest`), 0 failures, 0 errors.
- Testkit guard (`:kettle-testkit:test --tests "*InnerClassConsumerProofTest*" --rerun --continue`, after confirming the `DerivedJarCache`/`defaultCacheRoot` consumer-cache-staleness grep printed nothing, so no cache clear was needed): `BUILD SUCCESSFUL in 50s`; 4 testcases, 0 failures, 0 errors, XML timestamp `2026-11-05T04:35:41Z` -- later than this plan's own commit (`c4ac704d`).
- `git diff --stat "$PLAN_START" HEAD -- '*/src/test/*'` printed nothing for this plan's own range.
- Detached worktree removed with `git worktree remove --force`; `git worktree list` afterward showed only the main tree plus sibling in-flight plan 119-02's own worktree, confirming this plan's own worktree is gone.
- This plan ran concurrently with 119-02 (`kettle-tasty-emitter/.../Scala3TreePickler.kt`) in the same shared working tree. `git diff --name-only "$PLAN_START"..HEAD` shows both this plan's `MetadataClassExtractor.kt` and 119-02's disjoint `Scala3TreePickler.kt`, landed interleaved with no conflicts -- the expected outcome of two parallel, file-disjoint plans, not a scope deviation of this plan's own commit (`git show --stat c4ac704d` confirms this plan's commit touches only its own file).

## Next Phase Readiness
- `extractClass` is now decomposed on both the IR side (119-03) and the metadata side (this plan) per ROADMAP SC2/SC3 -- `extractPrimaryConstructorParams`/`extractSecondaryConstructors` share names across both files, with the metadata twins additionally carrying the context header their `toKotlin()` calls require.
- **Premise correction for 119-06 to record against ROADMAP SC3:** the metadata side's decomposition has 2 named helpers, not 3. There is no metadata-side equivalent of the IR side's `jvmInternalNameOf` helper -- `classFile.internalName` is a direct field read, not a computation, so wrapping it would be pure indirection under this milestone's idiomatic-Kotlin lens. SC3's "mirroring the same shape" should be read as "mirroring the helper names that exist on both sides", not "identical helper count".
- Per this plan's own protocol, REFACTOR-06 stays Pending in REQUIREMENTS.md -- only 119-06 (the closing plan) ticks it. STATE.md and ROADMAP.md are deliberately left untouched by this plan, matching this phase's established pattern (117-04/118-03/119-01/119-03/119-04) of deferring that bookkeeping to the orchestrator.

---
*Phase: 119-front-end-extractor-pickler-decomposition*
*Completed: 2026-11-05*

## Self-Check: PASSED
- FOUND: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
- FOUND: .planning/phases/119-front-end-extractor-pickler-decomposition/119-05-SUMMARY.md
- FOUND commit: c4ac704d
- FOUND commit: 5e3e06b7
