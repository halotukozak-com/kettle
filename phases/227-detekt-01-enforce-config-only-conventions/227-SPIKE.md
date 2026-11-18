# 227-SPIKE: detekt measurement (plan 227-01)

Measured in a throwaway worktree, nothing committed or pushed. The orchestrator re-checked two numbers on origin/main and corrected one (see section 6).

## 1. Version pin and plugin id
- detekt `2.0.0-alpha.6`, Gradle plugin id `dev.detekt` (Maven Central has alpha.0 to alpha.6). Gradle 9.9.1, JDK 21, Kotlin 2.5.0-Beta2.
- Stable 1.23.8 (`io.gitlab.arturbosch.detekt`) fails: `detektMain` throws "Exception while analyzing expression" (ConcurrentModificationException in `BuilderInferenceSession.updateCalls`) in `IrModuleExtractor.kt`, `MetadataClassExtractor.kt` and `Scala3TypePickler.kt`.
- Catalog: add a `[plugins]` section: `detekt = { id = "dev.detekt", version = "2.0.0-alpha.6" }`. Root build: `alias(libs.plugins.detekt) apply false`, then in `subprojects {}` apply `dev.detekt` and exclude `**/RuntimeBackingSpecCodecParse.kt` on both `dev.detekt.gradle.Detekt` and `dev.detekt.gradle.DetektCreateBaselineTask` tasks.
- No `gradle/verification-metadata.xml`; the version literal does not trip the ci.yml guard on Kotlin/Scala versions; configuration cache is reused.

## 2. Tasks and defaults
- Type-resolved tasks per module: `detektMain`, `detektTest`, `detektTestFixtures`. Do not wire the roughly 60 extra tasks (`detektMainKt19`..`Kt24`, `detektTestKt19`..`Kt24`, `detekt<Name>Fixture`); `detektMainKt19` alone reports 597 analyzer errors.
- Config defaults to `config/detekt/detekt.yml`; only configured rules fire. There is no `build:` section in 2.x (`maxIssues` is rejected); the task fails on any finding.
- Baselines are auto-discovered at `<module>/detekt-baseline-<sourceSet>.xml`; create them with `detektBaselineMain`, `detektBaselineTest`, `detektBaselineTestFixtures`.
- The default `UnsafeCallOnNullableType` excludes `**/test/**`, so `excludes: []` is required.

## 3. Minimal `config/detekt/detekt.yml`
```yaml
potential-bugs:
  UnsafeCallOnNullableType:
    active: true
    excludes: []
style:
  ForbiddenImport:
    active: true
    forbiddenImports:
      - value: 'java.util.zip.ZipFile'
        reason: 'Use the ZipFile wrapper from kettle-util.'
      - value: 'io.kotest.matchers.shouldBe'
        reason: 'Use shouldEqual.'
      - value: 'io.kotest.matchers.shouldNotBe'
        reason: 'Use shouldNotEqual.'
  ForbiddenMethodCall:
    active: true
    excludes: ['**/kettle-util/src/main/**/ZipFile.kt']
    methods:
      - value: 'kotlin.requireNotNull'
        reason: 'Model the type so null cannot occur; keep requireNotNull only for input validation at a boundary.'
      - value: 'java.util.zip.ZipFile.<init>(java.io.File)'
        reason: 'Use the ZipFile wrapper from kettle-util.'
      - value: 'java.util.zip.ZipFile.<init>(kotlin.String)'
        reason: 'Use the ZipFile wrapper from kettle-util.'
  ForbiddenComment:
    active: true
    comments:
      - value: '\b(?!SIP|SHA|ISO|UTF|JVM)[A-Z][A-Z0-9]+-[0-9]{2}\b'
        reason: 'Planning identifier in a comment.'
      - value: '(?<![0-9-])[0-9]{2}-[0-9]{2}(?![0-9-])'
        reason: 'Plan number in a comment.'
      - value: 'KNOWN-GAP(?!:[^\n]*flips when)'
        reason: 'A known-gap marker needs the form KNOWN-GAP: <reason>; flips when <condition>.'
```
- `ForbiddenComment` values are Java regexes matched with find; lookarounds work.
- `ForbiddenImport` misses the fully qualified `java.util.zip.ZipFile(...)` in `KettleGradlePluginFunctionalTest.kt:117`, hence the two `ForbiddenMethodCall` constructor entries (the wrapper itself is excluded at rule level).
- The naive identifier shape gives 23 false positives (`SIP-54`, `SHA-256`, `ISO-8859-1`); the allowlist removes them, leaving 0 hits. The plan-number shape gives 43 hits, all real citations.
- KNOWN-GAP: all 20 marker lines in `*.kt` carry `flips when`, so the guarded form has 0 hits; the ungated match is 20 hits. User decision 2026-11-18: the rule also covers KNOWN-GAP comments (no exclusion), so use the ungated pattern and baseline the 20.

## 4. Excludes
- `**/RuntimeBackingSpecCodecParse.kt` (kettle-tasty-emitter): crashes the analyzer (Kotlin 2.4.10 analyzer vs 2.5.0-Beta2 syntax). It must be excluded on both `Detekt` and `DetektCreateBaselineTask`. It holds 4 boundary `requireNotNull` calls that are therefore not analysed.
- Accuracy caveat: the analyzer reports about 134,718 compiler errors on 2.5 syntax (companion blocks, `-Xcollection-literals`), yet no real finding was missed: all 28 `requireNotNull` sites in analysed files and all `!!` sites were found. Re-check when the analyzer moves to 2.5.

## 5. Red path (`:kettle-util:detektMain`)
Green (exit 0) -> added `internal fun redPathProbe(text: String?): Int = text!!.length` -> red (exit 1, `UnsafeCallOnNullableType`, "Analysis failed with 1 issues") -> removed -> green. Type resolution is real.

## 6. Counts (detektMain, detektTest, detektTestFixtures; raw 112 findings, 97 baseline IDs)
| Rule | Findings | Main | Test and fixtures |
|---|---|---|---|
| `!!` (UnsafeCallOnNullableType) | 34 | 3 | 31 |
| ForbiddenImport | 5 | 0 | 5 |
| `requireNotNull` | 23 | 23 | 0 |
| ZipFile constructor | 7 (+1 excluded wrapper) | 0 | 7 |
| Plan-number comments | 43 (29 files) | 0 | 43 |
| Identifier comments | 0 | 0 | 0 |
| KNOWN-GAP (guarded form) | 0 | 0 | 0 |

ROADMAP figures that differ: about 70 baseline IDs -> 97; 29 comment hits -> 43 findings in 29 files; 32 `requireNotNull` -> 28 real call sites (23 analysed, 4 in the excluded file, 1 in buildSrc); `ZipFile` 6 files -> 5.

Correction by the orchestrator: the spike reported 2 remaining `shouldBe` imports. A grep of origin/main (2026-11-18) finds 4 real imports: `ArrowSecondModuleTransformAcceptanceTest.kt:12` and `BuildToolOutcomeTest.kt:5` in kettle-gradle-plugin, plus `DerivedSurfaceSmokeTest.kt:12` and `ReifiedClassTagSmokeTest.kt:6` in kettle-testkit. The spike's ForbiddenImport count of 5 (2 `shouldBe` + 3 ZipFile) predates this; re-measure in plan 227-02 before baselining. Hits in the kettle-compiler-plugin arrow test resources are KDoc text inside vendored library sources and are not imports.

Per-file baseline IDs: compiler-plugin test 6, gradle-plugin test 19, mapper main 2, mapper test 7, metadata-frontend main 1, tasty-emitter main 21, tasty-emitter test 29, tasty-emitter testFixtures 1, testkit main 1, testkit test 7, testkit testFixtures 2, util test 1.

Ratchet notes: comment IDs embed the comment text, so editing a baselined comment changes its ID (which also removes the entry once the citation is deleted); a baselined `!!` or `requireNotNull` hides a new identical occurrence in the same file, so the ratchet should count baseline IDs per file.

## 7. `requireNotNull` classification (28 sites)
- Invariant by construction (22): kettle-mapper `CompanionSynthesis.kt:342`, `SealedHierarchySynthesis.kt:50`; kettle-metadata-frontend `MetadataModuleExtractor.kt:201`, `:208`; kettle-tasty-emitter `Scala3TastyEmitter.kt:99`, `CaseClassRuntimeBacking.kt:153`, `EnumRuntimeBacking.kt:59`, `ClassMemberTable.kt:76`, `:79`, `ModuleFacadeRuntimeBacking.kt:900`, `:965`, `RuntimeBackingPass.kt:200`, `:377`, `:428`, `:524`, `RuntimeBackingSpecBuilders.kt:117`, `:336`, `RuntimeBackingSpecBuildersForwarders.kt:81`, `RuntimeBackingSpecBuildersNested.kt:136`, `PickledFragments.kt:74`, `Scala3TreePickler.kt:195`, `:226`.
- Borderline (1): `Scala3TypePickler.kt:397`, a validation guard asserted by `EnclosingClassTypeParamBoundShapeAcceptanceTest`.
- Boundary (5): `RuntimeBackingSpecCodecParse.kt:275`, `:278`, `:281`, `:283` (not analysed) and `buildSrc/.../KettleScalafmt.kt:31` (buildSrc not scanned).
- Spike recommendation was to baseline the 23 analysed hits. User decision 2026-11-18 (`suppress`): no baseline for `requireNotNull`; each justified site carries `@Suppress("ForbiddenMethodCall")` with a one-line justification, and invariant sites are fixed by typing. The `RuntimeBackingPass` spec-module group (about 8 sites) shares one fix: type the module as non-null on the spec classes.

## 8. Timings (local, warm daemon, `--no-build-cache`)
Detekt only: 20 s cold, 17 s warm (failing tasks always re-execute). Full rerun including compilation (88 tasks): 45 s. CI wall clock not measured (no PR allowed in the spike); the `lint` job needs only `matrix`, not `build`, so detekt there compiles every module cold and relies on the persistent `~/.gradle` build cache of the self-hosted runners. Measure on the first real PR.

## 9. Overlap with existing guards
`.github/scripts/check_known_gaps.py` (marker form, budget ceiling, `@Disabled`) overlaps the KNOWN-GAP comment rule and stays (budget ratchet and `knownGapReason=` fixture check are not expressible in detekt). `check_suppress_justification.py` is unrelated and stays. No script checked planning identifiers in comments before; detekt becomes the first enforcement.

## 10. Decisions for plan 227-02
1. Pin `2.0.0-alpha.6`, plugin `dev.detekt`, via `[plugins]` in the catalog; apply in `subprojects {}`.
2. Config `config/detekt/detekt.yml` as in section 3 (KNOWN-GAP ungated per the user decision); baselines at `<module>/detekt-baseline-<sourceSet>.xml`, committed, with no baseline entries for `requireNotNull`.
3. Run only `detektMain detektTest detektTestFixtures`.
4. Crash exclude on both `Detekt` and `DetektCreateBaselineTask`.
5. CI: its own `detekt` job (user decision), primary-version leg only, running `./gradlew detektMain detektTest detektTestFixtures --console=plain`.
6. Handle the 4 remaining `shouldBe` imports (migrate or baseline).
7. Expect about 97 baseline IDs minus the `requireNotNull` ones, plus the 20 KNOWN-GAP comments.
8. Revisit when the detekt analyzer moves to 2.5: the analyzer errors and the crash exclude should disappear.
