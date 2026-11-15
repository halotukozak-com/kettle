# Pin census (refresh at origin/main a695335b3, 2026-11-15)

Source: origin/main a695335b3 (fetched, read with `git grep` / `git show`; no checkout, no Gradle). The guard command
`git grep -nE 'KNOWN-GAP:|^knownGapReason=' -- '*.kt' '*.scala' '*setup.properties'` returns 62 hits: 23 source-marker lines
(22 pins plus one doc comment) and 39 fixture `knownGapReason=` keys. The table has 63 rows: 22 source markers, 39 fixture
keys and 2 `@Disabled` tests that carry no marker.

`@Disabled` / `@Ignore` outside `/spike/`: 2 (`DeepRuntimeBackingSpecTest`, `DeepTreePicklerTest`; neither has a `KNOWN-GAP:` marker on main). 16 further `@Disabled` files under `kettle-gradle-plugin/.../spike/` are allow-listed for the guard (owner v0.29 Phase 163, backlog 999.4); the 2026-11-14 census said 17, the tree has 16 (18 `@Disabled` files in total).

Evidence: `ran` = assertion flipped and symptom reproduced in the 2026-11-14 run (8 rows, carried over; the reasons are unchanged on main). `read` = classified from the reason text only. This pass was read-only and ran no Gradle, so Task 2 of the plan (run the -jar twins, the three kotlinx-html fixtures, the two ktor star-projection fixtures with the assertion flipped) is NOT done: those rows stay `read` and need one CI/scratch-branch leg. No row is left without a classification.

## Change since the 2026-11-14 census (ea1a51511 / e9af640e2)

- Gone (fixed): `vcposition-a-parameterised-enum-s-value-class-typed` and `CoroutineTypesTest.scala:63` (PR #56, chore/stale-pins), `unsup151-49-control-suspend-value-class-reference-return` and `SuspendValueClassReturnMappingTest.kt:109` (PR #40, suspend value-class reference lane). The Stale section is therefore empty.
- Moved: `Scala3TypeMappingTest.kt` direct-position marker 774 -> 771.
- Total pins 66 -> 61 (22 source + 39 fixture); guard-visible hits 62 because `FixtureKnownGap.kt:10` quotes the marker syntax in a doc comment.
- Deep `@Disabled` tests had markers on the draft branch used for the previous pass; on main they have none, so 177-02 must add markers (or the guard fails them).

## Stale

None. Both stale pins from the previous census were removed by PR #56. The only leftover is `FixtureKnownGap.kt:10`, a doc comment quoting the marker syntax; reword it so the guard counts 61, not 62 (not a pin, not in the table).

## Owners

178-181 = fix phases for the engine gaps (54 rows), 182 = Deep (2), upstream = scala/scala3#27176 (6), negative = intended (1).

## Rows

| id | kind | evidence | gap group | owner | reason; flip condition |
|---|---|---|---|---|---|
| DifferentialEquivalenceTest.kt:126 | source marker | read | naming | Phases 178-181 | IR path still emits two $package objects for a multifile facade while metadata path emits one; flips when the IR path groups multifile parts like the metadata path |
| FBoundAcceptanceTest.kt:39 | source marker | read | upstream-27176 | upstream | End-to-end refusal of Ranked multi-bound class; flips when scala/scala3#27176 is fixed upstream |
| IrModuleExtractorTest.kt:179 | source marker | read | star-projection | Phases 178-181 | Invariant star projection dropped on IR path; flips when invariant star projection gets a safe representation |
| IrModuleExtractorTest.kt:188 | source marker | read | star-projection | Phases 178-181 | Bounded covariant star projection dropped; flips when invariant star projection gets a safe representation |
| IrModuleExtractorTest.kt:196 | source marker | read | star-projection | Phases 178-181 | Stdlib star projection dropped; flips when invariant star projection gets a safe representation |
| ReifiedTypeParameterAcceptanceTest.kt:44 | source marker | read | reified-markers | Phases 178-181 | All reified functions refused; flips when reified inline functions are supported |
| abstractdefault-a-scala-class-implementing-the-interface-calls-a | fixture key | ran | interface-static-forwarder | Phases 178-181 | Scala class implementing a Kotlin interface hits NoSuchMethodError calling a plain interface member (missing static forwarder); flips when Kettle emits the missing $-static forwarder |
| abstractdefault-a-scala-class-implementing-the-interface-calls-b | fixture key | ran | interface-static-forwarder | Phases 178-181 | The defaulted overload (Svc.bar$) hits the same NoSuchMethodError for a missing static forwarder; flips when Kettle emits the missing $-static forwarder |
| copypartial-a-same-jvm-type-data-class-keeps-the-documented-b | fixture key | read | naming | Phases 178-181 | Leading-field copy overload deliberately unavailable on same-JVM-type data class; flips when Kettle disambiguates same-erasure copy overloads (e.g. @targetName) |
| ctordefault-new-companion-apply-gap | fixture key | ran | reduced-arity-apply | Phases 178-181 | Companion apply Point(1) with a defaulted ctor param is full-arity only; scalac reports missing argument; flips when Kettle derives reduced-arity companion apply overloads |
| gensig-a-reified-declaration-is-refused-with-a | fixture key | read | reified-markers | Phases 178-181 | Reified declaration refused with a warning (expected.warnings pins the text); flips when reified inline functions are supported |
| ifacedelegmeta-a-delegated-primitive-bound-generic-var-getter | fixture key | ran | delegated-setter-box | Phases 178-181 | Delegated primitive-bound generic var setter links against unboxed overload -> NoSuchMethodError; flips when Kettle extends the box flag to delegated generic var setters |
| intersect-known-limitation-a-scala-side-call-or-b | fixture key | read | intersection-bound-order | Phases 178-181 | Scala construction with interface order differing from dotc choice for an intersection bound fails to link; flips when Kettle emits a constructor for either interface order or picks dotc's order |
| reified-a-reified-function-is-genuinely-absent-from | fixture key | read | reified-markers | Phases 178-181 | A reified function is absent from emitted TASTY (REIFIED_TYPE_PARAMETER refusal); flips when reified inline functions are supported |
| unsignedarith-a-scala-consumer-s-own-direct-comparison-of-two | fixture key | read | intended-negative | negative | Scala consumer comparing two UInt values directly is naive-signed and wrong; flips when never: a Scala comparison of unsigned values cannot be made unsigned-aware |
| unsup151-12-control-secondary-ctor-collision | fixture key | read | default-omission | Phases 178-181 | Secondary-ctor omission whose erasure equals the primary ctor stays refused; flips when Kettle disambiguates colliding ctor overloads |
| unsup151-12-secondary-ctor-no-default | fixture key | read | default-omission | Phases 178-181 | Secondary ctor without defaults stays unrepresented with no warning; flips when Kettle derives secondary constructors |
| unsup151-15-control-nested-class-name | fixture key | read | naming | Phases 178-181 | Nested class whose own name is not an identifier stays refused; flips when Kettle can name or quote such nested classes for scalac |
| unsup151-17-control-enum-reified-member | fixture key | read | reified-markers | Phases 178-181 | Reified member of an enum with a body entry stays refused; flips when reified inline functions are supported |
| unsup151-19-control-nested-object-reified-member | fixture key | read | reified-markers | Phases 178-181 | Reified member of a nested object stays refused; flips when reified inline functions are supported |
| unsup151-25-control-extension-named-like-companion | fixture key | read | default-omission | Phases 178-181 | Extension function named like its class stays at package level (cannot be re-homed as apply); flips when Kettle re-homes extension factories onto companion apply |
| unsup151-30-control-alias-to-generic-value-class | fixture key | read | generic-value-class | Phases 178-181 | Alias to a generic value class stays refused; flips when Kettle represents generic value classes |
| unsup151-32-control-multi-bound-interfaces | fixture key | read | upstream-27176 | upstream | Class type param with several interface bounds (one applied) stays refused; flips when scala/scala3#27176 is fixed upstream |
| unsup151-33-control-class-member | fixture key | read | upstream-27176 | upstream | Class member with multi-bound self-naming type param stays refused; flips when scala/scala3#27176 is fixed upstream |
| unsup151-50-control-class-java | fixture key | read | reified-markers | Phases 178-181 | A reified type parameter used by T::class.java needs call-site inlining; flips when marker-bearing reified functions are supported |
| unsup151-50-control-delegation | fixture key | read | reified-markers | Phases 178-181 | A reified type parameter forwarded to a marker-bearing callee needs call-site inlining; flips when marker-bearing reified functions are supported |
| unsup151-50-control-is-check-jar | fixture key | read | reified-markers | Phases 178-181 | A reified type parameter used in an is-check needs call-site inlining; flips when marker-bearing reified functions are supported |
| unsup151-50-control-is-check | fixture key | read | reified-markers | Phases 178-181 | A reified type parameter used in an is-check needs call-site inlining; flips when marker-bearing reified functions are supported |
| unsup151-50-control-type-of-jar | fixture key | read | reified-markers | Phases 178-181 | A reified type parameter used by typeOf needs call-site inlining; flips when marker-bearing reified functions are supported |
| unsup151-50-control-type-of | fixture key | read | reified-markers | Phases 178-181 | A reified type parameter used by typeOf needs call-site inlining; flips when marker-bearing reified functions are supported |
| unsup151-52-nested-class-name-refused-jar | fixture key | read | naming | Phases 178-181 | Function taking a nested class with non-identifier name stays refused; flips when nested classes with non-identifier names are reachable from Scala |
| unsup151-52-nested-class-name-refused | fixture key | read | naming | Phases 178-181 | Function taking a nested class with non-identifier name stays refused; flips when nested classes with non-identifier names are reachable from Scala |
| unsup151-52-real-class-unreachable-jar | fixture key | read | real-class-name | Phases 178-181 | Real nested class with non-identifier name compiles from Scala but NoClassDefFoundError at run time (scalac flat-encodes); flips when Kettle emits the name scalac will look up or refuse earlier |
| unsup151-52-real-class-unreachable | fixture key | ran | real-class-name | Phases 178-181 | Real nested class with non-identifier name compiles from Scala but NoClassDefFoundError at run time (scalac flat-encodes); flips when Kettle emits the name scalac will look up or refuse earlier |
| unsup151-54-class-in-companion-jar | fixture key | read | companion-nested-type | Phases 178-181 | Class declared inside a class companion is not a member of the Scala companion object (real class Widget$Companion$Row); flips when Kettle re-homes companion-nested types onto the Scala companion |
| unsup151-54-class-in-companion | fixture key | ran | companion-nested-type | Phases 178-181 | Class declared inside a class companion is not a member of the Scala companion object (real class Widget$Companion$Row); flips when Kettle re-homes companion-nested types onto the Scala companion |
| unsup151-54-enum-in-companion-jar | fixture key | read | companion-nested-type | Phases 178-181 | Enum declared inside a class companion is not a member of the Scala companion object; flips when companion-nested types are re-homed onto the Scala companion |
| unsup151-54-enum-in-companion | fixture key | ran | companion-nested-type | Phases 178-181 | Enum declared inside a class companion is not a member of the Scala companion object; flips when companion-nested types are re-homed onto the Scala companion |
| unsup151-54-enum-in-interface-companion-jar | fixture key | read | companion-nested-type | Phases 178-181 | Enum declared inside an interface companion is not a member of the Scala companion object; flips when companion-nested types are re-homed onto the Scala companion |
| unsup151-54-enum-in-interface-companion | fixture key | ran | companion-nested-type | Phases 178-181 | Enum declared inside an interface companion is not a member of the Scala companion object; flips when companion-nested types are re-homed onto the Scala companion |
| ClassLevelFBoundNarrowingTest.kt:155 | source marker | read | upstream-27176 | upstream | Class-level multi-bound with applied bound refused (erasure differs from Scala); flips when scala/scala3#27176 is fixed upstream |
| DefaultArgumentMappingTest.kt:404 | source marker | read | default-omission | Phases 178-181 | Class-member extension functions get no default-omission overloads; flips when default omission is extended to class-member extension functions |
| FBoundedMethodTypeParamNarrowingTest.kt:93 | source marker | read | upstream-27176 | upstream | Multi-bound self-referencing method type param refused; flips when scala/scala3#27176 is fixed upstream |
| JvmErasureBoundsTest.kt:133 | source marker | read | upstream-27176 | upstream | F-bound plus interface bound refused; flips when scala/scala3#27176 is fixed upstream |
| Scala3TypeMappingTest.kt:493 | source marker | read | generic-value-class | Phases 178-181 | Value class with own type parameter refused; flips when Kettle represents generic value classes |
| Scala3TypeMappingTest.kt:613 | source marker | read | generic-value-class | Phases 178-181 | Other generic value class refused at reference level (narrow-scope guard); flips when Kettle represents generic value classes |
| Scala3TypeMappingTest.kt:771 | source marker | read | generic-value-class | Phases 178-181 | Direct-position generic value class refused while type-argument position works; flips when Kettle represents generic value classes |
| ValueClassMappingTest.kt:902 | source marker | read | value-class-member-compound | Phases 178-181 | Value-class member compounds (suspend+default, Result) refused per member; flips when the member bridge covers suspend+default and Result compounds |
| ValueClassMappingTest.kt:1070 | source marker | read | generic-value-class | Phases 178-181 | Generic value class in direct position refused (VALUE_CLASS); flips when Kettle represents generic value classes |
| RuntimeBackingSpecTest.kt:2404 | source marker | read | vararg | Phases 178-181 | Same-erasure vararg overloads revert to array descriptors (Scala T* call links to wrong method); flips when colliding vararg overloads are disambiguated via @targetName |
| VarargOverloadDisambiguationTest.kt:303 | source marker | read | vararg | Phases 178-181 | Colliding vararg overloads decline disambiguation; flips when colliding vararg overloads are disambiguated via @targetName |
| FidelityReachProofTest.kt:504 | source marker | read | default-omission | Phases 178-181 | Prefs(fontSize = 20) fails to compile (companion apply is full-arity only); flips when companion apply gets default-omission overloads |
| FidelityReachProofTest.kt:597 | source marker | read | default-omission | Phases 178-181 | Omitting defaulted arg on nested-class ctor fails to compile; flips when nested-class constructors get reduced-arity overloads |
| KoinCoreRealLibraryConsumerProofTest.kt:87 | source marker | read | reified-markers | Phases 178-181 | koin-core's seven reified inline functions are refused; flips when reified inline functions are supported |
| KotestAssertionsCoreRealLibraryConsumerProofTest.kt:269 | source marker | read | reified-markers | Phases 178-181 | Reified shouldBeInstanceOf is absent; asserts compile failure; flips when reified inline functions are supported |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:216 | source marker | read | companion-nested-type | Phases 178-181 | QueryResult.Value[T] cannot be constructed from Scala (no companion apply for class nested in companion); flips when companion apply exists for nested value classes |
| kotlinx-html-block-overload-gap | fixture key | read | kotlinx-html | Phases 178-181 | Reduced forms colliding with the deprecated content overload stay refused (only block form works); flips when overload disambiguation exists for kotlinx-html tag builders |
| kotlinx-html-lone-null-leading-default | fixture key | read | kotlinx-html | Phases 178-181 | div(null) is ambiguous between the classes-only and block-only overloads; flips when a future disambiguation mechanism ships (restore expect=success) |
| kotlinx-html-nested-body-toplevel-collision | fixture key | read | kotlinx-html | Phases 178-181 | explicit leading argument plus a braced block needs a genuinely curried method, which Kettle does not derive; flips when curried derivation ships (restore expect=success with "true/true/true") |
| ktor-client-core-httpclient-block-only-overload-gap | fixture key | read | star-projection | Phases 178-181 | HttpClient(block)'s HttpClientConfig<*> invariant type parameter has no sound single substitution; flips when invariant star-projection gets a safe representation (restore expect=success with "compiled") |
| ktor-client-core-httpclient-engine-block-star-projection-gap | fixture key | read | star-projection | Phases 178-181 | HttpClient(engine, block)'s star-projected invariant HttpClientConfig<*> parameter is dropped to a bare unapplied type; flips when invariant star-projection gets a safe representation (restore expect=success with "compiled") |
| DeepRuntimeBackingSpecTest.kt:16 | disabled (no marker) | read | deep | Phase 182 | class-level @Disabled: each 20000-deep case takes tens of minutes in RuntimeBackingSpec.allFor (backlog 999.2); flips when the superlinear cost is removed |
| DeepTreePicklerTest.kt:84 | disabled (no marker) | read | deep | Phase 182 | method-level @Disabled: quadratic owner-chain walk in Scala3TreePickler.ownerReference at 20000 deep (backlog 999.2); flips when the walk is linear |
