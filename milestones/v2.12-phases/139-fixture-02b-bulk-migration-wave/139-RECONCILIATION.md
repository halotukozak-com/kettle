# Phase 139 reconciliation: `ScalaOracle.compile(` sites after the bulk wave

Measured at HEAD `8aa53dbb` (CI-tested tree `4bd8fafb` has identical counts: `git grep -c -F 'ScalaOracle.compile(' <rev> -- '*.kt' ':!.planning'` gives 186 in 79 files at both). No test was run; this is grep and count only. `git diff aa6f7f7a HEAD -- kettle-compiler-plugin/src/main` is empty (production untouched).

## Totals

| | sites | files |
|---|---|---|
| Phase 139 start (plan 01 base `aa6f7f7a`, and the planning snapshot `aa8a73d8`/`7248aca7`) | 266 | 123 |
| Migrated away by plans 02-07 (45 classes, table below) | -81 | |
| Runner file `fixture/PluginDeriveFixture.kt`: 4 -> 5 plumbing sites (plan 01 added the compile-success path) | +1 | |
| Expected at HEAD (266 - 81 + 1) | 186 | |
| Measured at HEAD | 186 | 79 |

Drift: zero. The only non-migration change is the +1 runner site (the plan text said the runner's 4 plumbing sites stay Cluster 5; it is now 5, all Cluster 5). Of the 82 sites in the 45 classes, 81 are gone; the 82nd is the single disclosed residue (below). Files: 123 -> 79 = 44 = the 45 migrated classes minus DataClassRuntimeRoundTripTest, which keeps its one site.

Note: counting without the `':!.planning'` exclusion gives 269/124 at the same base and 189/80 at HEAD, because one `.planning` file carries 3 literal occurrences; the plan's 266 excludes it.

## Per-class table (45 classes)

| plan | class | before (aa6f7f7a) | HEAD |
|---|---|---|---|
| 139-02 | DefaultArgumentAcceptanceTest | 2 | 0 |
| 139-02 | DefaultArgumentCollisionAcceptanceTest | 1 | 0 |
| 139-02 | ConstructorDefaultGroundTruthTest | 1 | 0 |
| 139-02 | NamedArgumentAcceptanceTest | 1 | 0 |
| 139-02 | AppliedParentAcceptanceTest | 1 | 0 |
| 139-03 | CopyPartialApplicationAcceptanceTest | 2 | 0 |
| 139-03 | CompanionFactoryAcceptanceTest | 2 | 0 |
| 139-03 | CompanionFactoryRelocationAcceptanceTest | 1 | 0 |
| 139-03 | CallableReferenceAcceptanceTest | 2 | 0 |
| 139-03 | ExpectActualDefaultAcceptanceTest | 1 | 0 |
| 139-03 | ActualTypeAliasAcceptanceTest | 1 | 0 |
| 139-03 | DottedSourceFileFacadeAcceptanceTest | 1 | 0 |
| 139-03 | AbstractMemberDefaultArgumentAcceptanceTest | 2 | 0 |
| 139-04 | DataClassAcceptanceTest | 2 | 0 |
| 139-04 | DataClassRuntimeRoundTripTest | 1 | 1 |
| 139-04 | DataClassUnapplyAcceptanceTest | 1 | 0 |
| 139-04 | EnumClassCaseAcceptanceTest | 2 | 0 |
| 139-04 | EnumRuntimeRoundTripTest | 3 | 0 |
| 139-04 | SimpleEnumAcceptanceTest | 2 | 0 |
| 139-04 | MirrorAcceptanceTest | 1 | 0 |
| 139-05 | SealedHierarchyAcceptanceTest | 2 | 0 |
| 139-05 | MultiFileSealedHierarchyAcceptanceTest | 2 | 0 |
| 139-05 | NestedSealedHierarchyAcceptanceTest | 2 | 0 |
| 139-05 | NestedSubtypeAcceptanceTest | 4 | 0 |
| 139-05 | SealedObjectIdentityAcceptanceTest | 1 | 0 |
| 139-05 | SealedObjectJvm17AcceptanceTest | 1 | 0 |
| 139-05 | WhenOverSealedAcceptanceTest | 5 | 0 |
| 139-06 | FBoundAcceptanceTest | 4 | 0 |
| 139-06 | GenericOverrideBoxingAcceptanceTest | 1 | 0 |
| 139-06 | ReifiedTypeParameterAcceptanceTest | 2 | 0 |
| 139-06 | GenericConstructorInferenceAcceptanceTest | 1 | 0 |
| 139-06 | GenericSignatureAcceptanceTest | 1 | 0 |
| 139-06 | InheritanceAndVarianceAcceptanceTest | 2 | 0 |
| 139-06 | IntersectionBoundDispatchAcceptanceTest | 2 | 0 |
| 139-06 | StdlibComparableAcceptanceTest | 5 | 0 |
| 139-07 | InnerClassAcceptanceTest | 2 | 0 |
| 139-07 | NullableTypeAcceptanceTest | 1 | 0 |
| 139-07 | TypeAliasAcceptanceTest | 1 | 0 |
| 139-07 | FunInterfaceAcceptanceTest | 1 | 0 |
| 139-07 | FunctionLiteralWithReceiverAcceptanceTest | 1 | 0 |
| 139-07 | FunctionTypeAcceptanceTest | 1 | 0 |
| 139-07 | MethodBodyAcceptanceTest | 4 | 0 |
| 139-07 | UnsupportedFeatureSkipAcceptanceTest | 1 | 0 |
| 139-07 | TopLevelAndObjectAcceptanceTest | 2 | 0 |
| 139-07 | InternalVisibilityAcceptanceTest | 3 | 0 |
TOTAL 82 1 classes 45
residue [('DataClassRuntimeRoundTripTest', 1)]

## Residue: tests that still own a compile site

| Test | Class | Why it cannot be a folder |
|---|---|---|
| `the round trip is deterministic across fresh temp dirs` | `DataClassRuntimeRoundTripTest` | byte-compares two consumer compiles; the fixture runner compiles once per fixture, so the comparison has no folder shape (plan 04 disclosure) |

No other migrated class owns a site. Classes that keep Kotlin tests with no compile call (`stays-derive-only` / the Kotlin half of a `split`): AbstractMemberDefaultArgumentAcceptance (the `[1] 1.8` / `[2] 21` call test and the `-Xjvm-default=disable` fallback test as derive halves), ActualTypeAlias (2), DottedSourceFileFacade (1), CopyPartialApplication (1), DataClassAcceptance (2), DataClassRuntimeRoundTrip (`missingFrom`, split), SimpleEnum (`tasty-query`), SealedHierarchy (3, incl. split half), FBound (2), Reified (1), InheritanceAndVariance (TastyInspector half), IntersectionBoundDispatch (1), MethodBody (1), UnsupportedFeatureSkip (2), TopLevelAndObject (1), DefaultArgumentCollision (located-diagnostic test), ConstructorDefaultGroundTruth (8 ASM/extraction tests). Details are in each plan SUMMARY under "Residue / kept in Kotlin".

## Waivers (manifest_check --final, floor rev `7248aca7`: all six OK at HEAD)

| Plan | rows | waivers | note |
|---|---|---|---|
| 02 | 39 | 0 | |
| 03 | 31 | 1 | `REREAD-NOT-IN-ORIGINAL:files` on AbstractMember `Scala calls interface and abstract-class default-valued members`: the original never asserted the emitted file list |
| 04 | 43 | 0 | |
| 05 | 33 | 5 | all `REREAD-NOT-IN-ORIGINAL:blank` (original asserted blank consumer output only on the compiling leg; diagnosed legs are compile-error folders) |
| 06 | 37 | 0 | |
| 07 | 38 | 1 | `REREAD-NOT-IN-ORIGINAL:files` on `TopLevelAndObject#a function the dollar-package facade never declared` (original asserted only `!success` and `errorCount >= 1`) |

Check lost with no runner key: plan 07 `TopLevelAndObject#top-level function and property` also asserted the consumer source never names `TopsKt` / `Tops$package`; static fixture source names neither (holds by construction, not enforced).

## Dual-outcome originals pinned stricter (plan 06; measured once)

- `GenericOverrideBoxingAcceptanceTest`: not refused, executes to 6 (original also accepted a located refusal of IntLeaf).
- `StdlibComparable # stdlib-shaped Iterable extension`: compiles and returns `[1, 2, 3]` (original tolerated a compile failure).
- `StdlibComparable # facade statics`: control compiles and runs; the direct facade call is rejected (`value sorted is not a member of object kotlin.collections.CollectionsKt`); the part-class call is rejected (`private[collections] object CollectionsKt___CollectionsKt can only be accessed from package kotlin.collections`).

Other stricter pins: plan 03 (`NoSuchMethodError` class now asserted too; leading-copy `-b` pins the scalac message), plan 04 (negative-compile substrings), plan 05 (`match may not be exhaustive`, `E029`, `Unreachable case`, ... replacing `exhaustiv|match`), plan 07 (negative messages; `NullPointerException` where the original accepted NPE or IAE). Plans 02 and 04-05 report no dual-outcome originals.

## E018 recoveries (BEFORE FAIL lines of migrated classes)

The phase-wide parity run is the authority: 54 BEFORE FAIL lines were removed with their migrated tests (their consumers now run as PASS fixtures) and 5 FAIL lines healed in place (AbstractMemberDefaultArgument 3 in plan 03, DataClassRuntimeRoundTrip 2 in plan 04): 59 recovered, all 59 PASS in the CI AFTER set. Removed FAIL by class: Mirror 7, CompanionFactoryRelocation 6, CopyPartialApplication 6, GenericConstructorInference 4, DefaultArgument 3, CompanionFactory 2, EnumRuntimeRoundTrip 2, FunInterface 2, FunctionType 2, InnerClass 2, MethodBody 2, NamedArgument 2, NullableType 2, TypeAlias 2, WhenOverSealed 2, and 1 each for ConstructorDefaultGroundTruth, DataClassRuntimeRoundTrip, DottedSourceFileFacade, ExpectActualDefault, GenericSignature, InternalVisibility, NestedSubtype, StdlibComparable. Per-plan SUMMARY figures (02: 6, 03: 16 + 3 in place, 04: 10 + 2 in place, 05: 3, 06: 6, 07: 12 removed) sum to 53 removed against the parity run's 54; the 1-line difference is plan 04's DataClassRuntimeRoundTrip (3 BEFORE FAIL there: 1 removed with its test, 2 in place), which SUMMARY 04 accounts under its in-place count only. It is a per-plan bookkeeping difference, not an unexplained case diff.

## Input list for Phase 140

- Outstanding a-verdict workload derived from the research table: 141 a-verdict sites minus 81 migrated = 60 (this is arithmetic from the research table; it was not re-derived file by file). Plugin-module sites still present: 57 total = 5 runner plumbing (Cluster 5) + 1 residue (`DataClassRuntimeRoundTripTest`, exception-list candidate) + 51 in the 28 other plugin test files (extensions/operators: ExtensionAcceptance 2, ExtensionAmbiguity 2, ExtensionRuntimeRoundTrip 1, OperatorOverload 1; properties and value classes: MutableProperty, NestedPlainClassProperty, DelegatedProperty, PropertyAndAccessorRuntimeBacking 3, ValueClassIrProbe, ValueClassMangledMember, ValueClassMemberBridge 3 (incl. L194), ValueClassMemberPosition 6, ResultValueClassRuntimeRoundTrip, UnsignedArithmetic 3, UnsignedPrimitive; arrow / interop / derived-jar: Arrow{Either,ExtensionFunction,Ior,Option}, ContextParameter, InterfaceDelegation, InterfaceDelegationMetadataPath, KReflectRich, KReflectType 2, NothingErasure 2; suspend A/B: SuspendAbiConstruction 3, SuspendClassMemberRuntimeRoundTrip 3, SuspendExtensionRuntimeRoundTrip, SuspendMilestone, SuspendOverloadRuntimeRoundTrip, SuspendResultRuntimeRoundTrip; RuntimeContractGroundTruth 1, whose verdict is Phase 140's call). Some of these 51 may be b/C3 per 137-TRIAGE; the per-file verdicts are in the research table.
- kettle-tasty-emitter: 108 sites at HEAD, of which the two migratable tasty-emitter classes plus the six C4 files re-verdicted to b are Phase 140's concern; kettle-testkit 18, kettle-gradle-plugin 3 (Cluster 3/b/6 candidates, only counted here).
- Docs dangling after deletions (plan 06 disclosure): `docs/FEATURE_PARITY.md` lines 80, 81, 122, 240; `examples/feature-showcase/README.md:155`; `kettle-mapper/.../AppliedGenericMappingTest.kt:27` KDoc; `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md:55`.
