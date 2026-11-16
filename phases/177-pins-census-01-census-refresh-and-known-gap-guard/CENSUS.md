# Pin census (refresh at origin/main aa97aaf33, 2026-11-16)

Source: origin/main aa97aaf33, read from a detached worktree under the session scratchpad (the main checkout and its
working tree were not touched). No Gradle suite was run.

## Count and method

`.github/known-gaps-budget.txt` on main holds 48. I counted with the guard's own scanner (`scan()` from
`.github/scripts/check_known_gaps.py`, run in the detached worktree: 48 pins, 0 violations, exit 0) and cross-checked with
`git grep -nE 'KNOWN-GAP:|^knownGapReason=' origin/main -- '*.kt' '*.scala' '*setup.properties'`:

- 24 source lines with `KNOWN-GAP:`: 23 are pinning tests (two of them, in `DeepRuntimeBackingSpecTest` and
  `DeepTreePicklerTest`, sit above a `@Disabled`), and 1 is the doc comment `FixtureKnownGap.kt:10`, which quotes the marker
  syntax and is counted by the guard but is not a pin.
- 24 fixture `knownGapReason=` keys in `setup.properties` (19 under `kettle-compiler-plugin`, 5 under `kettle-testkit`).
- `@Disabled` / `@Ignore` on main: 3 test declarations, all in the Deep tests above and all carrying a marker; the spike
  `@Disabled` files and the guard allow-list are gone (`ALLOW_LIST = {}`).

The table has 48 rows = the budget: 47 real pins plus the doc-comment row, kept so the row count matches the guard. Real
pins: 47.

## Change since the previous census (a695335b3, 63 rows)

- Phases 178, 179 and 180 flipped every row that was carried as `ran` in the 2026-11-14 run: both abstractdefault rows,
  `ctordefault-new-companion-apply-gap`, `ifacedelegmeta-...`, `unsup151-52-real-class-unreachable` and the three
  `unsup151-54-*` companion-nested fixtures. They are removed.
- Also removed: `unsup151-50-control-class-java`, `unsup151-50-control-is-check` and `-is-check-jar` (reified lane),
  `ValueClassMappingTest.kt` (two markers) and the other rows that no longer exist at the marker or fixture level; the
  pre-refresh table had 63 rows, main has 48.
- Line numbers moved by -1 to -6 in several files; the table uses main's current lines.
- Deep tests now carry markers (the previous census flagged this as missing).
- Because every previously `ran` row is gone, no surviving row has a recorded run of its own symptom.

## Status meaning

- `ran`: I executed the pin or hold recorded evidence of its symptom. None of the 48 rows qualifies in this pass.
- `read`: classified from the marker or `setup.properties` text and the fixture sources; not run. A pin test that is
  committed and green on CI asserts its own symptom, but I did not check a CI run for this refresh, so I do not claim it.

## Rows

Owners: Phase 181 triages every engine row it can still flip or reclassifies it as an intended negative; Phase 182 owns
the Deep rows; `upstream` rows wait for scala/scala3#27176 (do not build a workaround facade).

| id / location | symptom | flip condition | gap group | owner | status |
|---|---|---|---|---|---|
| DifferentialEquivalenceTest.kt:125 (source marker) | IR path still emits two $package objects for a multifile facade while metadata path emits one | the IR path groups multifile parts like the metadata path | naming | Phase 181 | read |
| FBoundAcceptanceTest.kt:39 (source marker) | End-to-end refusal of Ranked multi-bound class | scala/scala3#27176 is fixed upstream | upstream-27176 | upstream | read |
| IrModuleExtractorTest.kt:178 (source marker) | Invariant star projection dropped on IR path | invariant star projection gets a safe representation | star-projection | Phase 181 | read |
| IrModuleExtractorTest.kt:186 (source marker) | Bounded covariant star projection dropped | invariant star projection gets a safe representation | star-projection | Phase 181 | read |
| IrModuleExtractorTest.kt:194 (source marker) | Stdlib star projection dropped | invariant star projection gets a safe representation | star-projection | Phase 181 | read |
| ReifiedTypeParameterAcceptanceTest.kt:46 (source marker) | a typeOf marker is refused | reified functions needing a generic KType are supported | reified-markers | Phase 181 | read |
| copypartial-a-same-jvm-type-data-class-keeps-the-documented-b (fixture key) | Leading-field copy overload deliberately unavailable on same-JVM-type data class | Kettle disambiguates same-erasure copy overloads (e.g. @targetName) | naming | Phase 181 | read |
| gensig-a-reified-declaration-is-refused-with-a (fixture key) | Reified declaration refused with a warning (expected.warnings pins the text) | reified inline functions are supported | reified-markers | Phase 181 | read |
| intersect-known-limitation-a-scala-side-call-or-b (fixture key) | Scala construction with interface order differing from dotc choice for an intersection bound fails to link | Kettle emits a constructor for either interface order or picks dotc's order | intersection-bound-order | Phase 181 | read |
| reified-a-reified-function-is-genuinely-absent-from (fixture key) | A reified function is absent from emitted TASTY (REIFIED_TYPE_PARAMETER refusal) | reified inline functions are supported | reified-markers | Phase 181 | read |
| unsignedarith-a-scala-consumer-s-own-direct-comparison-of-two (fixture key) | Scala consumer comparing two UInt values directly is naive-signed and wrong | never: a Scala comparison of unsigned values cannot be made unsigned-aware | intended-negative | Phase 181 | read |
| unsup151-12-control-secondary-ctor-collision (fixture key) | Secondary-ctor omission whose erasure equals the primary ctor stays refused | Kettle disambiguates colliding ctor overloads | default-omission | Phase 181 | read |
| unsup151-12-secondary-ctor-no-default (fixture key) | Secondary ctor without defaults stays unrepresented with no warning | Kettle derives secondary constructors | default-omission | Phase 181 | read |
| unsup151-15-control-nested-class-name (fixture key) | Nested class whose own name is not an identifier stays refused | Kettle can name or quote such nested classes for scalac | naming | Phase 181 | read |
| unsup151-17-control-enum-reified-member (fixture key) | Reified member of an enum with a body entry stays refused | reified inline functions are supported | reified-markers | Phase 181 | read |
| unsup151-19-control-nested-object-reified-member (fixture key) | Reified member of a nested object stays refused | reified inline functions are supported | reified-markers | Phase 181 | read |
| unsup151-25-control-extension-named-like-companion (fixture key) | Extension function named like its class stays at package level (cannot be re-homed as apply) | Kettle re-homes extension factories onto companion apply | default-omission | Phase 181 | read |
| unsup151-30-control-alias-to-generic-value-class (fixture key) | Alias to a generic value class stays refused | Kettle represents generic value classes | generic-value-class | Phase 181 | read |
| unsup151-32-control-multi-bound-interfaces (fixture key) | Class type param with several interface bounds (one applied) stays refused | scala/scala3#27176 is fixed upstream | upstream-27176 | upstream | read |
| unsup151-33-control-class-member (fixture key) | Class member with multi-bound self-naming type param stays refused | scala/scala3#27176 is fixed upstream | upstream-27176 | upstream | read |
| unsup151-50-control-delegation (fixture key) | A reified type parameter forwarded to a marker-bearing callee needs call-site inlining | marker-bearing reified functions are supported | reified-markers | Phase 181 | read |
| unsup151-50-control-type-of-jar (fixture key) | A reified type parameter used by typeOf needs call-site inlining | marker-bearing reified functions are supported | reified-markers | Phase 181 | read |
| unsup151-50-control-type-of (fixture key) | A reified type parameter used by typeOf needs call-site inlining | marker-bearing reified functions are supported | reified-markers | Phase 181 | read |
| unsup151-52-nested-class-name-refused-jar (fixture key) | Function taking a nested class with non-identifier name stays refused | nested classes with non-identifier names are reachable from Scala | real-class-name | Phase 181 | read |
| unsup151-52-nested-class-name-refused (fixture key) | Function taking a nested class with non-identifier name stays refused | nested classes with non-identifier names are reachable from Scala | real-class-name | Phase 181 | read |
| ClassLevelFBoundNarrowingTest.kt:155 (source marker) | Class-level multi-bound with applied bound refused (erasure differs from Scala) | scala/scala3#27176 is fixed upstream | upstream-27176 | upstream | read |
| DefaultArgumentMappingTest.kt:404 (source marker) | Class-member extension functions get no default-omission overloads | default omission is extended to class-member extension functions | default-omission | Phase 181 | read |
| FBoundedMethodTypeParamNarrowingTest.kt:93 (source marker) | Multi-bound self-referencing method type param refused | scala/scala3#27176 is fixed upstream | upstream-27176 | upstream | read |
| JvmErasureBoundsTest.kt:133 (source marker) | F-bound plus interface bound refused | scala/scala3#27176 is fixed upstream | upstream-27176 | upstream | read |
| Scala3TypeMappingTest.kt:487 (source marker) | Value class with own type parameter refused | Kettle represents generic value classes | generic-value-class | Phase 181 | read |
| Scala3TypeMappingTest.kt:607 (source marker) | Other generic value class refused at reference level (narrow-scope guard) | Kettle represents generic value classes | generic-value-class | Phase 181 | read |
| Scala3TypeMappingTest.kt:764 (source marker) | Direct-position generic value class refused while type-argument position works | Kettle represents generic value classes | generic-value-class | Phase 181 | read |
| RuntimeBackingSpecTest.kt:2367 (source marker) | Same-erasure vararg overloads revert to array descriptors (Scala T* call links to wrong method) | colliding vararg overloads are disambiguated via @targetName | vararg | Phase 181 | read |
| VarargOverloadDisambiguationTest.kt:302 (source marker) | Colliding vararg overloads decline disambiguation | colliding vararg overloads are disambiguated via @targetName | vararg | Phase 181 | read |
| DeepRuntimeBackingSpecTest.kt:49 (source marker + @Disabled) | each nested object's spec holds owner-chain-length internal names, about 2.8 GB at 20000 deep | specs share the owner chain instead of copying it | deep | Phase 182 | read |
| DeepRuntimeBackingSpecTest.kt:62 (source marker + @Disabled) | each nested object's spec holds owner-chain-length internal names, about 2.8 GB at 20000 deep | specs share the owner chain instead of copying it | deep | Phase 182 | read |
| DeepTreePicklerTest.kt:86 (source marker + @Disabled) | the owner-chain walk in Scala3TreePickler.ownerReference is quadratic at 20000 deep | the walk is linear | deep | Phase 182 | read |
| FixtureKnownGap.kt:10 (doc comment (guard counts it)) | <reason> | <condition>`, tags a pinning | not-a-pin | none | read |
| FidelityReachProofTest.kt:501 (source marker) | Prefs(fontSize = 20) fails to compile (omitting a leading and a trailing default at once is not derived) | arbitrary-subset default omission is derived | default-omission | Phase 181 | read |
| FidelityReachProofTest.kt:625 (source marker) | Omitting defaulted arg on nested-class ctor fails to compile | nested-class constructors get reduced-arity overloads | default-omission | Phase 181 | read |
| KoinCoreRealLibraryConsumerProofTest.kt:87 (source marker) | koin-core's seven reified inline functions are refused | reified inline functions are supported | reified-markers | Phase 181 | read |
| KotestAssertionsCoreRealLibraryConsumerProofTest.kt:456 (source marker) | Reified shouldBeInstanceOf is absent; asserts compile failure | reified inline functions are supported | reified-markers | Phase 181 | read |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:206 (source marker) | QueryResult.Value[T] cannot be constructed from Scala (no companion apply for class nested in companion) | companion apply exists for nested value classes | companion-nested-type | Phase 181 | read |
| kotlinx-html-block-overload-gap (fixture key) | Reduced forms colliding with the deprecated content overload stay refused (only block form works) | overload disambiguation exists for kotlinx-html tag builders | kotlinx-html | Phase 181 | read |
| kotlinx-html-lone-null-leading-default (fixture key) | div(null) is ambiguous between the classes-only and block-only overloads | a future disambiguation mechanism ships (restore expect=success) | kotlinx-html | Phase 181 | read |
| kotlinx-html-nested-body-toplevel-collision (fixture key) | explicit leading argument plus a braced block needs a genuinely curried method, which Kettle does not derive | curried derivation ships (restore expect=success with "true\|true\|true") | kotlinx-html | Phase 181 | read |
| ktor-client-core-httpclient-block-only-overload-gap (fixture key) | HttpClient(block)'s HttpClientConfig<*> invariant type parameter has no sound single substitution | invariant star-projection gets a safe representation (restore expect=success with "compiled") | star-projection | Phase 181 | read |
| ktor-client-core-httpclient-engine-block-star-projection-gap (fixture key) | HttpClient(engine, block)'s star-projected invariant HttpClientConfig<*> parameter is dropped to a bare unapplied type | invariant star-projection gets a safe representation (restore expect=success with "compiled") | star-projection | Phase 181 | read |

## Why every row is `read`, and the commands a CI leg needs

Nothing here could be classed without a Gradle run, and the brief forbade Gradle suites. A CI or scratch-branch leg should run:

- Source markers in `kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-testkit`: the module test
  tasks, `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test :kettle-testkit:test`
  (each marker sits on a test that asserts the symptom; flipping the assertion in a scratch branch shows the symptom).
- Fixture keys under `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures`: `./gradlew :kettle-compiler-plugin:test`
  (the `PluginDeriveFixture*` tests); under `kettle-testkit/src/test/resources/consumerFixtures`:
  `./gradlew :kettle-testkit:test` (the consumer fixture tests). To confirm a symptom, set the fixture's `expect=` to the
  flipped value on a scratch branch and expect the run to fail with the reason text.
- Deep rows: the three tests are `@Disabled` on purpose (tens of minutes each); enabling them is Phase 182's job.

Open observations for the Phase 181 triage, not conclusions: `SqldelightRuntimeRealLibraryConsumerProofTest.kt:206`
(class nested in a companion has no companion apply) and the two `unsup151-52-nested-class-name-refused*` fixtures
survived Phase 180; check whether they are still real gaps or only stale reasons. The two `FidelityReachProofTest.kt` rows
survived Phase 179 for the arbitrary-subset and nested-class constructor cases it did not cover.
