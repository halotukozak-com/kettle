---
phase: 139-fixture-02b-bulk-migration-wave
plan: 06
subsystem: testing
tags: [plugin-derive-fixtures, migration, generics, f-bounds, variance, intersection-bounds, stdlib-comparable]
requires: [139-01, 139-03]
provides:
  - 37 folder fixtures covering 32 string-embedded acceptance tests of 8 classes
affects: [139-08]
key-files:
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ReifiedTypeParameterAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InheritanceAndVarianceAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IntersectionBoundDispatchAcceptanceTest.kt
  deleted:
    - GenericOverrideBoxingAcceptanceTest.kt, GenericConstructorInferenceAcceptanceTest.kt, GenericSignatureAcceptanceTest.kt, StdlibComparableAcceptanceTest.kt (every test of these classes migrated)
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{fbound,genboxing,reified,genctor,gensig,variance,intersect,stdlibcmp}-*
requirements-completed: [FIXTURE-02b]
completed: 2026-11-10
---

# Phase 139 Plan 06: Generics, bounds and stdlib comparables migration Summary

Eight acceptance classes (F-bounds, generic override boxing, reified refusal, generic-constructor inference, generic signatures, inheritance and variance, intersection-bound dispatch, stdlib comparables) now run their Scala-consumer halves as 37 pluginDeriveFixtures folders; the six originals that were failing as [E018] (collapsed Scala indentation) are recovered as passing brace-style fixtures.

## Counts

- Manifest rows: 37 = 32 migrate + 1 split + 4 stays-derive-only; no stays-residue row (every remaining Kotlin test needs no scalac).
- Folders created: 37 (fbound 4, genboxing 1, reified 2, genctor 4, gensig 7, variance 9, intersect 5, stdlibcmp 5).
- Class-restricted runs: factory restricted to the 37 owned folders 37/37 passed; with the four surviving classes 42/42 passed. Final blanket run in the worktree (full factory, 190 folders, plus the four surviving classes): BUILD SUCCESSFUL, all green (189 factory cases PASS, README is not a case).
- Parity against 139-BEFORE-plugin.cases (script exit 0, `removed=32 added=37 fail_to_pass=0 unexplained=0`): the 32 removed lines are the 32 migrated @Tests (26 PASS + 6 FAIL before); the 37 added lines are all PASS factory cases. The six FAIL lines removed are the [E018] cases (genctor 4, `GenericSignatureAcceptanceTest#declaration-site variance...`, `StdlibComparableAcceptanceTest#real stdlib sorted...`): their consumers now run (and pass) as fixtures. The parity script reports them as removals, not FAIL->PASS, because the test names no longer exist.
- manifest_check.py --final with --floor-rev: OK (rows=37, waivers=0).
- Commits: f239b901 (task 1, with the manifest), b9740f98 (task 2).

## Mapping (old class # test -> folder(s) -> expect)

| Original | Disposition | Folder(s) | Expect | Checks |
|---|---|---|---|---|
| FBound # class-level applied bound that is one of several bounds is refused | stays-derive-only | - | - | - |
| FBound # class-level multi-bound of PLAIN traits is unaffected | stays-derive-only | - | - | - |
| FBound # CRTP class-level f-bound Builder | migrate | fbound-a-crtp-class-level-f-bound-builder-compiles | success (`5\|7\|11`) | S+scope(Builder,Counter)+files+wm |
| FBound # class-level f-bounded Sorter | migrate | fbound-a-class-level-f-bounded-sorter-compiles-derives | success (`5`) | files+wm |
| FBound # non-self-referential class-level applied bound | migrate | fbound-a-non-self-referential-class-level-applied | success (`1`) | files+wm |
| FBound # single-bound f-bounded method type parameter | migrate | fbound-a-single-bound-f-bounded-method-type-parameter | success (`7`) | S+scope(MaxOf.maxOf)+files+wm |
| GenericOverrideBoxing # multi-level interface hierarchy | migrate | genboxing-a-multi-level-interface-hierarchy-binds-the | success (`6`) | files+wm |
| Reified # every reified function is refused | stays-derive-only | - | - | - |
| Reified # reified function ABSENT from TASTY | migrate | reified-a-reified-function-is-genuinely-absent-from | compile-error (`value classNameOfT is not a member of kettle.sample`) | - |
| Reified # ordinary function in the same module | migrate | reified-an-ordinary-function-in-the-same-module-as-a | success (`hello world`) | wm |
| GenericConstructorInference # explicit type argument | migrate | genctor-an-explicit-type-argument-always-works | success (`1.0`) | W |
| GenericConstructorInference # inferred via new | migrate | genctor-an-inferred-type-argument-via-new-resolves-t | success (`1.0`) | W |
| GenericConstructorInference # bare construction | migrate | genctor-bare-construction-with-no-new-also-resolves-t | success (`1.0`) | W |
| GenericConstructorInference # two-type-parameter | migrate | genctor-a-two-type-parameter-generic-class-infers-both | success (`k:2.0`) | W |
| GenericSignature # applied parameter type | migrate | gensig-an-applied-parameter-type-typechecks-and | success (`hi`) | W |
| GenericSignature # declaration-site variance | migrate | gensig-declaration-site-variance-survives-to-the-use-a (widen) / -b (narrow) | compile-success, compile-error | - |
| GenericSignature # generic extension function | migrate | gensig-a-generic-extension-function-with-its-own-type | success (`hi`) | - |
| GenericSignature # generic top-level function | migrate | gensig-a-generic-top-level-function-with-an-applied | success (`x`) | - |
| GenericSignature # reified declaration refused | migrate | gensig-a-reified-declaration-is-refused-with-a | success (`hi`) | W+wm (expected.warnings: exactly one warning, naming `nameOf`) |
| GenericSignature # multi-upper-bound type parameter | migrate | gensig-a-declaration-with-a-multi-upper-bound-type | compile-success | W |
| InheritanceAndVariance # multi-level interface hierarchy | split | variance-a-multi-level-kotlin-interface-hierarchy-is | compile-success | W+files (Shape/Round/Circle .tasty); the TastyInspector parent-edge half stays Kotlin with no compile call |
| InheritanceAndVariance # supertype direction enforced | migrate | variance-the-supertype-direction-is-enforced-not-merely | compile-error | - |
| InheritanceAndVariance # class with superclass and interface | migrate | variance-a-kotlin-class-with-a-superclass-and-an | compile-success | W |
| InheritanceAndVariance # Cov widen / Cov narrow / Con widen / Con narrow / Inv widen / Inv narrow | migrate | variance-cov-widen-..., variance-cov-narrow-..., variance-con-widen-..., variance-con-narrow-..., variance-inv-widen-..., variance-inv-narrow-... | compile-success, compile-error, compile-error, compile-success, compile-error, compile-error | - |
| IntersectionBound # all-interface value dispatches through T | migrate | intersect-a-kotlin-built-all-interface-intersection-bound | success (`7,ann+bob`) | - |
| IntersectionBound # call into all-interface method bound | migrate | intersect-a-scala-call-into-an-all-interface-method-bound | success (`ann:3`) | - |
| IntersectionBound # mixed class and interface bound | migrate | intersect-a-scala-call-into-a-mixed-class-and-interface | success (`rex:5`) | - |
| IntersectionBound # emits every declaration, no warnings/skips | stays-derive-only | - | - | - |
| IntersectionBound # known limitation | migrate | intersect-known-limitation-a-scala-side-call-or-a (call) / -b (construction) | runtime-error, runtime-error | - |
| StdlibComparable # real stdlib sorted/maxOf/minOf | migrate | stdlibcmp-real-stdlib-sorted-maxof-and-minof-execute-from | success (`[1, 2, 3]\|7\|apple`) | S+scope(StdlibSorting,sortedK)+wm |
| StdlibComparable # stdlib-shaped Iterable extension | migrate | stdlibcmp-the-stdlib-shaped-iterable-extension-sorts-from | success (`[1, 2, 3]`) | - |
| StdlibComparable # stdlib's own multi-file facade statics | migrate | stdlibcmp-the-stdlib-s-own-multi-file-facade-statics-are-a (control) / -b (facade) / -c (part) | success, compile-error, compile-error | - |

## Restored checks

- FBound: noWarningsMentioning (Builder,Counter / Sorter / Labeled / MaxOf), expectFiles for the `.tasty` of each exercised class, `emitChecks=no-runtime-backing-skips` scoped via `runtimeBackingSkipScope` where the original scoped it. The Ranked/Plain/PlainMultiBound located-diagnostic checks stay in the two surviving Kotlin tests (`KEPT-IN-KOTLIN`, not a manifest waiver: they belong to the stays-derive-only rows, not to a migrated row).
- Every scalac option follows the original: `scalaOptions=` (blank) wherever the original called `ScalaOracle.compile` with no `options` (fbound, genboxing, reified absent, intersect-known-limitation, stdlibcmp, gensig narrow, variance supertype); default `-Werror` where the original passed it (reified ordinary, genctor, gensig others, variance widen/narrow, intersect success cases).
- genctor W: the original `compile` helper asserted `kettleWarnings.isEmpty()`; each fixture carries `emitChecks=no-kettle-warnings`.
- The fbound-builder original also asserted `"Cyclic reference"` is absent from the (successful) consumer output; a successful compile cannot contain it, so no token was added.

## Literal and measurement disclosures

- Literals: every original `assertEquals` literal equals the fixture's `expected.check` (and passes against the real `actual:`): 5, 7, 11, 1, 6, hi, x, 1.0, k:2.0, `7,ann+bob`, `ann:3`, `rex:5`, `[1, 2, 3]|7|apple`, `[1, 2, 3]`, `hello world`, `kotlin.collections.CollectionsKt`. Three originals asserted several calls of one object (`Builder` run/inherited/scalaSide); the fixture returns them joined (`5|7|11`) from one entry point. No literal mismatch found.
- Negative expected.check values were PLACEHOLDER-first and pasted from the real scalac diagnostic (one `Required: ...` line per type-mismatch fixture; the facade/part rejections; the runtime-error cause chains: `java.lang.NoSuchMethodError: 'java.lang.String kettle.sample.DescribeReversed$.describe(kettle.sample.Aged)'` and `'void kettle.sample.Pick.<init>(kettle.sample.Aged, kettle.sample.Aged)'`).
- Dual-outcome originals pinned stricter than the originals (measured once):
  - `GenericOverrideBoxingAcceptanceTest`: not refused, executes to 6 (the original also accepted a located refusal of IntLeaf).
  - `StdlibComparable # stdlib-shaped Iterable extension`: compiles and returns `[1, 2, 3]` (the original tolerated a compile failure).
  - `StdlibComparable # facade statics`: control compiles and runs; the direct facade call is rejected (`value sorted is not a member of object kotlin.collections.CollectionsKt`); the part-class call is rejected (`private[collections] object CollectionsKt___CollectionsKt can only be accessed from package kotlin.collections`). The original accepted either outcome.
- Fixture-shape changes (disclosed, behaviour-preserving): the stdlibcmp facade fixtures carry a placeholder `Unused.kt` because the runner requires at least one Kotlin file; the original compiled with no Kotlin derivation and the stdlib jar on the classpath alone. The runner adds the stdlib itself. The `intersect-known-limitation` original compiled two Scala files in one scalac run and executed both; the fixtures compile and run one each (-a call, -b construction). Each fixture keeps the full shared Kotlin source of its original class (so fbound fixtures still contain the refused `Ranked`); the surviving FBound Kotlin tests had their shared source trimmed to the classes they use (Ranked, Plain, Named, Aged, PlainMultiBound).
- Waivers used: none.
- Residue (Phase 140 exception list): none. No `ScalaOracle.compile(` remains in the four surviving classes; the four deleted-or-trimmed classes verify trivially (the verify command's `grep -c` on a deleted file errors, as in plan 139-03).
- Assertions kept in Kotlin: FBound two derive-only tests (Ranked located refusal, Plain sibling, PlainMultiBound), Reified refusal-warning test, Intersection emit/descriptor/ground-truth-copy test, Inheritance TastyInspector parent-edge assertions (split half). Nothing was dropped for lack of a runner key.
- Dangling references to deleted test files, outside this plan's scope and not edited: `docs/FEATURE_PARITY.md` lines 80, 81, 122 and 240 and `examples/feature-showcase/README.md:155` name `GenericConstructorInferenceAcceptanceTest`/`InheritanceAndVarianceAcceptanceTest`/`ReifiedTypeParameterAcceptanceTest`; `kettle-mapper/.../AppliedGenericMappingTest.kt:27` links `GenericSignatureAcceptanceTest` in a KDoc; `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md:55` mentions Reified. Candidates for a docs sweep.

## Deviations from Plan

None - plan executed as written. Worktree base was b7697761; the main branch advanced (4 docs commits touching only .planning/STATE and REQUIREMENTS) before landing, with no overlap with owned paths, so landing on the new HEAD with a temporary index was safe. The scratchpad directory differs from the one named in the plan (own session scratchpad used; the shared land lock path from the plan was kept so concurrent plans serialise).

## Foreign dirty files observed

At start the main tree showed 79 status lines belonging to others (IDE modifications): .planning/REQUIREMENTS.md and STATE.md, buildSrc/build.gradle.kts and DeriveKettleJar.kt, staged buildSrc/settings.gradle.kts, docs/FEATURE_PARITY.md, kettle-compiler-plugin main files (KettleCommandLineProcessor, KettleIrGenerationExtension, KettleTastyPipeline, IrModuleExtractor), a long list of test files (AbstractMemberDefaultArgument..., ExtensionAmbiguity..., ValueClassIrProbe, VarargIrProbe, support/ArrowSourceFixture, KModuleNormalizer, kettle-consumer, kettle-gradle-plugin, kettle-mapper tests), untracked .planning/phases/142-*. None overlapped this plan's owned paths. Before landing the main tree was clean (those changes had been committed by their owner in the meantime). After landing, the owned paths in the main tree were refreshed from HEAD (all were clean), and the shared index was reset for them only.

## Commands run (wall-clock)

- `./gradlew :kettle-compiler-plugin:test --rerun --tests PluginDeriveFixtureFactoryTest` (first, 11 fixtures, full 163-case factory): 10m 3s; restricted to owned fixtures (37): 2m 20s then 3m 42s; with surviving classes: 6m 18s.
- Final blanket gate (`--continue --rerun`, factory + FBound/Reified/InheritanceAndVariance/IntersectionBoundDispatch): 9m 4s, BUILD SUCCESSFUL.
- `manifest_check.py --final --floor-rev` OK; `cases.py` (from the archived v0.19 phase 118 scripts) + `parity_diff.py`: exit 0, unexplained=0.

## Self-Check: PASSED

Fixture folders, both task commits (f239b901, b9740f98), manifest and parity result verified as stated above.
