---
phase: 104-html-receiver-constructor-parameter-mismatch-fix
plan: 02
subsystem: compiler-plugin
tags: [kotlin-metadata, ir-extraction, star-projection, kotlinx-html, type-mapping]

# Dependency graph
requires:
  - phase: 104-01
    provides: "StarProbe coreFixture class and the four RED extraction tests (M1/M2, I1/I2) this plan flips GREEN"
provides:
  - "KTypeRef.starProjectionSubstitute in kettle-model: one shared, pure substitution rule (Any for an Any-only-bounded covariant star, Nothing for a contravariant star, null otherwise) called from both producer paths"
  - "MetadataTypeMapper.classifierRef resolves its target KmClass before computing typeArguments and substitutes star slots through the shared rule, all-or-nothing per reference"
  - "IrModuleExtractor's private IrType.toKotlin applies the identical rule against the IR classifier's own typeParameters/superTypes"
  - "Both producer paths now agree: TagConsumer<*> keeps one type argument (kotlin.Any) and reaches the emitter as an applied type instead of a bare type constructor"
affects: [104-03, 104-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "All-or-nothing per-reference star substitution: compute every slot's candidate substitute first, then either use all of them or fall back to today's drop for the whole typeArguments list -- never a partial-arity applied type"
    - "Shared pure helper in kettle-model consumed identically by the metadata KmClass path and the IR classSymbol/IrTypeParameter path, so a 'bounded only by Any' check is expressed once and the two producers only differ in how they read variance/upperBounds off their own native representation"

key-files:
  created:
    - .planning/phases/104-html-receiver-constructor-parameter-mismatch-fix/deferred-items.md
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt

key-decisions:
  - "Followed the plan's rule exactly as specified at planning time: covariant-bounded-only-by-Any -> kotlin.Any, contravariant -> kotlin.Nothing, everything else (invariant, explicitly-bounded covariant, any kotlin/kotlin.* target, an out-of-range slot) keeps today's drop -- no deviation from the planned decision table"
  - "ResultValueClassRuntimeRoundTripTest's two testKt19/testKt20 failures (a kotlinc PARSE error in its own fixture, 'Expecting comma or )'') are a pre-existing, unrelated, Kotlin-compiler-line-specific issue -- confirmed by stashing this plan's IrModuleExtractor.kt change and reproducing the identical failure, and by the default (non-line-pinned) :kettle-compiler-plugin:test task passing that same class with zero failures. Logged to deferred-items.md rather than fixed, per the scope boundary (parsing happens before any IR extraction code runs, so it cannot be caused by a change inside IrType.toKotlin())."

requirements-completed: [HTMLDSL-06]

# Metrics
duration: 50min
completed: 2026-10-24
---

# Phase 104 Plan 02: Shared star-projection substitution rule, both producer paths Summary

**Added `KTypeRef.starProjectionSubstitute` in kettle-model and called it from both `MetadataTypeMapper.classifierRef` and `IrModuleExtractor`'s private `IrType.toKotlin`, so a star-projected type argument against a covariant-bounded-only-by-Any or contravariant parameter survives extraction as `kotlin.Any`/`kotlin.Nothing` instead of being silently dropped -- flipping plan 01's four RED tests GREEN with zero test-file edits on both paths.**

## Performance

- **Duration:** 50 min
- **Started:** 2026-10-24T19:46:00Z (approx, right after 104-01's own commit)
- **Completed:** 2026-10-24T20:36:00Z
- **Tasks:** 2
- **Files modified:** 4 (3 production `src/main` files, 1 new test file in `kettle-model`)

## Accomplishments
- Added `KTypeRef.starProjectionSubstitute(targetPackageName, variance, boundedOnlyByAny)` to `KotlinDecls.kt`'s `KTypeRef` companion -- a pure function with its own full-decision-table unit test coverage in a new `KTypeRefTest.kt` cases block (covariant-bounded-only-by-Any, contravariant regardless of bound, covariant with a real bound, invariant, and the `kotlin`/`kotlin.*`-prefix exclusion including the `kotlinx.html` non-exclusion edge case).
- Reordered `MetadataTypeMapper.classifierRef` to resolve the target `KmClass` before computing `typeArguments` (keeping the `diagnostics.skip` call where it was, after `typeArguments`, so diagnostic order is unchanged) and extracted a new private `typeArgumentsOf` that substitutes every star slot through the shared rule, all-or-nothing per reference.
- Applied the identical all-or-nothing substitution inside `IrModuleExtractor`'s private `IrType.toKotlin`, reading `classSymbol.owner.typeParameters`/`.superTypes` instead of `KmClass.typeParameters`/`KmTypeParameter.upperBounds`, plus a new private `IrType.isKotlinAnyClassifier()` helper mirroring the metadata path's `KmType.isKotlinAny()`.
- Flipped plan 01's four RED tests (M1/M2 on the metadata path, I1/I2 on the IR path) to GREEN with zero edits to `MetadataTypeMappingTest.kt` or `IrModuleExtractorTest.kt`; the six controls (M3-M5/I3-I5) and `DifferentialEquivalenceTest` stayed green throughout, confirming both producer paths still agree pointwise on every `StarProbe` use site.
- Confirmed the IR-path change compiles cleanly on both `mainKt19` and `mainKt20` (the project's two pinned Kotlin compiler lines) and that the targeted `IrModuleExtractorTest`/`DifferentialEquivalenceTest` classes pass on both `testKt19` and `testKt20` as well.
- Measured the Arrow coverage ratchet (`ArrowModuleCompileSmokeTest > arrow coverage does not regress()`): it stayed green, with no movement in emitted-TASTY count or unsupported-construct count -- the IR-path fix did not change Arrow's own measured coverage in this run.

## Task Commits

Each task was committed atomically:

1. **Task 1: Shared substitution rule in kettle-model and the metadata-path fix** - `cd5c66fc` (fix)
2. **Task 2: The same rule on the IR path, parity proof, and Kotlin-line compile check** - `364f3272` (fix)

**Plan metadata:** (this SUMMARY is committed separately, alone, per this plan's own explicit instruction -- STATE.md/ROADMAP.md/REQUIREMENTS.md are NOT touched by this interim plan)

## Files Created/Modified
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - added `KTypeRef.starProjectionSubstitute` to the companion object
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt` - added six `@Test` methods covering the helper's full decision table
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` - reordered `classifierRef`'s resolution, extracted `typeArgumentsOf`, removed the stale "DROPPED here, mirroring IR's own" comment
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - rewrote `IrType.toKotlin`'s `typeArguments` computation to the same all-or-nothing substitution shape, added `IrType.isKotlinAnyClassifier()`
- `.planning/phases/104-html-receiver-constructor-parameter-mismatch-fix/deferred-items.md` - new; records the pre-existing, unrelated testKt19/testKt20 `ResultValueClassRuntimeRoundTripTest` parse failure found while running the Kotlin-line gates

## Decisions Made
- Followed the plan's own pre-decided substitution rule and its planning-time corrections exactly (narrowed "bounded only by Any" rather than the research's broader "substitute the bound", excluded every `kotlin`/`kotlin.*` target on both paths, kept diagnostic ordering unchanged on the metadata path). No deviation from the plan's own design.
- Kept the metadata-path ordering fix narrowly scoped to moving `resolved`/`kmClass` above `typeArguments`, per the plan's explicit instruction, rather than reordering anything else in `classifierRef`.
- Used `checkNotNull` instead of `!!` in both `typeArgumentsOf` (metadata) and `IrType.toKotlin` (IR) for the "every star has a substitute" branch, per the plan's own suggestion to avoid `!!` where the module's conventions might forbid it (no detekt/ktlint config was found enforcing this in-repo, but the substitution preserves the exact same logic with a clearer failure message).

## Deviations from Plan

### Auto-fixed Issues

None -- no production-code deviation from the plan's own exact instructions was needed; both files matched the plan's described snippets closely enough that only the `!!` -> `checkNotNull` substitution (itself suggested by the plan) was applied.

---

**Total deviations:** 0 auto-fixed.
**Impact on plan:** None -- the plan's own measured design worked exactly as specified; no bug, missing-critical, or blocking fix was required beyond what the plan already prescribed.

## Issues Encountered

- `./gradlew :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --tests "*IrModuleExtractorTest*" --tests "*DifferentialEquivalenceTest*" --rerun` did not actually restrict execution to the two named classes -- the full `src/test/kotlin` suite ran on both Kotlin lines regardless of the `--tests` filter (a pre-existing property of how these custom per-line `Test` tasks are registered in `kettle-compiler-plugin/build.gradle.kts`, not something this plan's files touch). Within that unfiltered run, `IrModuleExtractorTest` and `DifferentialEquivalenceTest` themselves were still both fully green on both lines (96/96 and 10/10 test methods passed respectively, summed across testKt19+testKt20), which is what this plan's own acceptance criteria require. Two unrelated `ResultValueClassRuntimeRoundTripTest` methods failed on both lines with a kotlinc PARSE error in their own fixture source (`OrdinaryResult.kt:10:12 Expecting comma or ')'`) -- confirmed pre-existing and unrelated to this plan's IR-path change (see Measured Evidence below), logged to `deferred-items.md`, not fixed here.

## Measured Evidence

### GREEN confirmation, default lines

`./gradlew :kettle-model:test --rerun --continue --console=plain`: `BUILD SUCCESSFUL`, fresh XML for `kettle-model` 0 failures/0 errors (`KTypeRefTest` 10/10 passing, including the six new star-substitution cases).

`./gradlew :kettle-metadata-frontend:test --rerun --continue --console=plain`: `BUILD SUCCESSFUL`, fresh XML-summed totals across `kettle-model`+`kettle-metadata-frontend`: **297 tests, 0 failures, 0 errors** -- `MetadataTypeMappingTest` included, M1/M2 flipped GREEN, M3-M5 still green; `git diff 83bc49b6..HEAD -- kettle-metadata-frontend/src/test` empty.

`./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --tests "*DifferentialEquivalenceTest*" --rerun --console=plain`: `BUILD SUCCESSFUL`. Fresh XML: `TEST-dev.kettle.plugin.IrModuleExtractorTest.xml` `tests="54" failures="0" errors="0"` (I1/I2 flipped GREEN, I3-I5 still green); `TEST-dev.kettle.plugin.DifferentialEquivalenceTest.xml` `tests="5" failures="0" errors="0"`. `git diff 83bc49b6..HEAD -- kettle-compiler-plugin/src/test kettle-metadata-frontend/src/test` empty.

`./gradlew :kettle-compiler-plugin:test --rerun --continue --console=plain` (full module, default `kettleKotlinVersion` line): `BUILD SUCCESSFUL` in 13m 54s. Fresh XML-summed across all 157 result files: **666 tests, 0 failures, 0 errors** -- includes `ArrowModuleCompileSmokeTest > arrow coverage does not regress()` `PASSED` (`tests="5" failures="0" errors="0"`), i.e. the Arrow ratchet did not move at all on this run.

### Kotlin-compiler-line compile/test gates

`./gradlew :kettle-compiler-plugin:compileMainKt19Kotlin :kettle-compiler-plugin:compileMainKt20Kotlin --console=plain`: `BUILD SUCCESSFUL in 5s` -- the IR-path change compiles cleanly against both `kettleKotlinLine19Version` and `kettleKotlinLine20Version`.

`./gradlew :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --tests "*IrModuleExtractorTest*" --tests "*DifferentialEquivalenceTest*" --rerun --console=plain`: `BUILD FAILED in 10m 31s` overall (see Issues Encountered), but within that run every `IrModuleExtractorTest`/`DifferentialEquivalenceTest` method logged `PASSED` on both lines (96 `IrModuleExtractorTest >` lines all `PASSED`, 10 `DifferentialEquivalenceTest >` lines all `PASSED`; zero non-`PASSED` lines for either class name). The only `FAILED` lines in the whole run were `ResultValueClassRuntimeRoundTripTest`'s two methods, on `testKt19` (`:kettle-compiler-plugin:testKt19 FAILED`); `testKt20`'s own task completed without being individually flagged `FAILED` in the log (Gradle stopped the overall build at the first failing task in dependency order).

### Pre-existing-failure confirmation (stash check)

`git stash push -- kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (reverting this plan's IR-path fix to its 104-01 state), then `./gradlew :kettle-compiler-plugin:testKt19 --tests "*ResultValueClassRuntimeRoundTripTest*" --rerun --console=plain`: `BUILD FAILED in 47s`, with the IDENTICAL two methods failing at the IDENTICAL `OrdinaryResult.kt:10:12 Expecting comma or ')'` parse error. `git stash pop` restored the fix; `git diff` confirmed the restored file is byte-identical to the pre-stash version (`isKotlinAnyClassifier` grep count still 2).

### Scope guard confirmation

```
$ git diff --stat ae121d61c3da724247fa6809d1c446e928c30343..HEAD -- '*/src/main/*'
 kettle-compiler-plugin/.../IrModuleExtractor.kt | 41 +++++++++++++++++++---
 kettle-metadata-frontend/.../MetadataTypeMapper.kt | 41 ++++++++++++++++++----
 kettle-model/.../KotlinDecls.kt | 14 ++++++++
 3 files changed, 84 insertions(+), 12 deletions(-)
$ git diff --stat ae121d61c3da724247fa6809d1c446e928c30343..HEAD -- .planning/REQUIREMENTS.md .planning/ROADMAP.md .planning/STATE.md docs/
(empty)
$ git status --short
 M docs/FEATURE_PARITY.md
 M gradle.properties
 M kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CoroutineTypesTest.scala
 M kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowReifiedNegativeControlTest.scala
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassLevelFBoundShapeAcceptanceTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/GenericTypeAliasGroundTruthTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt
 M kettle-tasty-emitter/src/test/resources/runtimeBackingSpecFixtures/README.md
?? .planning/phases/38-companion-surface-backing/
?? .planning/phases/39-default-parameter-bridge-exposure/
?? .planning/phases/40-generic-array-vararg-support/
?? .planning/phases/40.1-query-facade-supertype-fix/
```
No `*/src/main/*` file changed outside the three named files; no `.planning`/`docs` metadata file changed; the owner's pre-existing dirty files and untracked legacy phase directories are byte-identical to the state found at plan start -- none were staged, reverted, or committed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Both producer paths now substitute a star projection with its sound bound instead of dropping it, closing ROADMAP Success Criterion 1 at the code level and putting the type-level precondition for Success Criteria 2-3 in place. `TagConsumer<*>` now reaches the emitter with one type argument (`kotlin.Any`) on both the metadata and IR paths, so `Scala3TypeRef.isApplied` should now be true for it -- plan 03 (not yet started) can flip the two compile-error consumer fixture tripwires from plan 01 (`kotlinx-html-direct-html-receiver-body`, `core-star-projected-parameter`) from `expect=compile-error` to `expect=success`, measure the real compiled/rendered value, and confirm the downstream symptom (the HTML-receiver constructor-parameter mismatch) is actually resolved end to end through the pickler/emitter, not just at the extraction layer this plan fixed. The `ResultValueClassRuntimeRoundTripTest` testKt19/testKt20 pre-existing failure (see deferred-items.md) is unrelated and does not block plan 03/04. No other blockers found.

## Self-Check: PASSED

All four created/modified source files confirmed present on disk with `[ -f ]`; `deferred-items.md` confirmed present; both task commits (`cd5c66fc`, `364f3272`) confirmed present with `git log --oneline --all | grep`.
