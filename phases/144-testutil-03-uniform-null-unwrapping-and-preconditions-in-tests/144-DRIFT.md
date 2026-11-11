# Phase 144 drift report (plan 144-01)

Measured from a detached worktree at master 98bf80f3 (Phase 150 landed through 150-36; plan 150-37, a parallel change that only
makes repo matchers infix, committed dd835be6 afterwards and is not in these numbers). Tools: `144-tools/census.py`, `check-lists.py`,
`classify-error.py`, `residual.py`.

## Census per scope (kind: planning HEAD 263870b0 -> now)

| Kind | TEST planning | TEST now | PROD now | FIXT (resources) now |
|------|---------------|----------|----------|----------------------|
| bang `!!` | 594 | 566 | 3 | 0 |
| reqnn (requireNotNull + checkNotNull) | 198 | 200 | 31 | 0 |
| check | 228 | 228 | 8 | 0 |
| require | 10 | 8 | 100 | 2 |
| error (all) | 277 | 277 | 20 | 2 |
| of which `?: error` (elvis_err) | 253 | 253 | 17 | 2 |
| `?: fail` (elvis_fail) | 2 | 2 | 0 | 0 |
| assume | 8 | 8 | 0 | 0 |
| files with sites | 276 | 275 | 49 | 3 |

Edit sites in TEST (bang + reqnn + check + require + error + elvis_fail): planning 1309 -> now 1281 (-2.1 percent, far inside the 20 percent band).
Per module (files, edit sites): kettle-compiler-plugin 39/125, kettle-consumer 7/23, kettle-gradle-plugin 41/172, kettle-mapper 34/279,
kettle-metadata-frontend 17/74, kettle-model 2/18, kettle-tasty-emitter 47/347, kettle-testkit 87/242, kettle-util 1/1 (kettle-consumer-support has none).

Explanations:
- `!!` 594 -> 566 (-28): consistent with Phase 150 `assertNotNull`/`!!` rewrites to `shouldNotBeNull()`; not attributed file by file (the per-file CHANGED lines below show the decreases).
- `require` 10 -> 8 (-2): not attributed; `DataObjectRequireTest.kt` lost its single site (MISSING below).
- `reqnn` 198 -> 200 (+2): reqnn includes `checkNotNull(`; 12 of the 200 are `checkNotNull` in test sources
  (PluginDeriveFixture 6, ValueClassMemberPositionAcceptanceTest 4, DeepIrNestingTest 2). 144-RULES said "checkNotNull 0 at planning time"; that statement is wrong, the mapping for `checkNotNull` is the same as for `requireNotNull`.
- The roadmap's initial numbers (649 / 198 / 228 / 27 / 310 / 289 / 20) included the 49 production files (require 100, reqnn 31, error 20, check 8, `!!` 3) and the three resource files; the TEST column is the in-scope figure.
- Templated sites (`templ`): none remain in the detail file (the one `${...}` site of planning time is gone).

## Batch list drift (`check-lists.py 144-census.tsv batch-lists.tsv`)

Raw output is reproduced below; totals: listed files cover 1276 live sites, census 1281.

```
CHANGED plan 11 kettle-compiler-plugin/.../IrModuleExtractorTest.kt listed 12 now 11
CHANGED plan 12 kettle-compiler-plugin/.../VarargIrProbeTest.kt listed 4 now 1
MISSING plan 18 kettle-consumer-support/.../DerivedJarCacheTest.kt (listed 2)
CHANGED plan 03 kettle-gradle-plugin/.../KettleGradlePluginTest.kt listed 3 now 1
CHANGED plan 03 kettle-gradle-plugin/.../spike/KettleDoctorCrossToolTest.kt listed 5 now 4
CHANGED plan 08 kettle-mapper/.../CrossFileToplevelMergeTest.kt listed 17 now 16
CHANGED plan 08 kettle-mapper/.../DataClassMappingTest.kt listed 14 now 13
CHANGED plan 09 kettle-mapper/.../NestedClassMappingTest.kt listed 17 now 16
CHANGED plan 09 kettle-mapper/.../NestedObjectSealedChildTest.kt listed 8 now 7
CHANGED plan 10 kettle-mapper/.../ValueClassMappingTest.kt listed 47 now 45
CHANGED plan 17 kettle-metadata-frontend/.../ClassifierRefNormalizationTest.kt listed 2 now 1
MISSING plan 17 kettle-metadata-frontend/.../ClasspathIndexTest.kt (listed 2)
CHANGED plan 17 kettle-metadata-frontend/.../MetadataClassExtractionTest.kt listed 9 now 8
CHANGED plan 17 kettle-metadata-frontend/.../MetadataMemberExtractionTest.kt listed 21 now 20
MISSING plan 17 kettle-metadata-frontend/.../MetadataSurfaceProbeTest.kt (listed 1)
CHANGED plan 17 kettle-metadata-frontend/.../MetadataVersionGroundTruthTest.kt listed 4 now 3
MISSING plan 17 kettle-model/.../intermediate/DataObjectRequireTest.kt (listed 1)
CHANGED plan 06 kettle-tasty-emitter/.../ModuleFacadeRuntimeBackingTest.kt listed 99 now 98
CHANGED plan 06 kettle-tasty-emitter/.../OperatorAliasRuntimeBackingTest.kt listed 8 now 6
CHANGED plan 06 kettle-tasty-emitter/.../Scala3ShapeGroundTruthTest.kt listed 2 now 1
CHANGED plan 06 kettle-tasty-emitter/.../Scala3TreePicklerTest.kt listed 23 now 21
CHANGED plan 07 kettle-tasty-emitter/.../TastyFileWriterTest.kt listed 5 now 4
CHANGED plan 07 kettle-tasty-emitter/.../classfile/PropertyNameBridgeClassHostTest.kt listed 2 now 1
MISSING plan 07 kettle-tasty-emitter/src/test/.../support/AstDecoder.kt (listed 1)
CHANGED plan 14 kettle-testkit/.../consumer/DerivedJarAssemblyTest.kt listed 3 now 2
UNLISTED kettle-compiler-plugin/.../ir/DeepIrNestingTest.kt (2)
UNLISTED kettle-compiler-plugin/.../support/KettleCompilationMatchersTest.kt (1)
UNLISTED kettle-metadata-frontend/.../DeepNestedClassExtractionTest.kt (1)
UNLISTED kettle-tasty-emitter/src/testFixtures/.../support/AstDecoder.kt (1)
PLAN 03 92  PLAN 04 80  PLAN 05 60  PLAN 06 142  PLAN 07 144  PLAN 08 122  PLAN 09 111  PLAN 10 46
PLAN 11 64  PLAN 12 58  PLAN 13 71  PLAN 14 60  PLAN 15 63  PLAN 16 48  PLAN 17 91  PLAN 18 24
```

Verdicts:
- CHANGED lines: all are decreases of 1-2 sites (Phase 150 conversions of `!!`/`requireNotNull` into `shouldNotBeNull()`); the batch plan re-inventories its files, no action.
- MISSING `ClasspathIndexTest`, `MetadataSurfaceProbeTest`, `DerivedJarCacheTest`, `DataObjectRequireTest`: no sites left (file rewritten by Phase 150 or the construct was a `!!` converted); the batch skips them.
- MISSING `kettle-tasty-emitter/src/test/.../support/AstDecoder.kt` + UNLISTED `src/testFixtures/.../support/AstDecoder.kt` (1 site, `require(reader.currentAddr() == end)`): the same file moved from `src/test` to `src/testFixtures` in Phase 150. Plan 144-07 (plan 07 lists the old path) must edit the testFixtures path; it is a fixture consumed by other kettle-tasty-emitter tests, so the plan's parity run covers the module (its `scope-tests.py` call takes the new path). 144-19 would otherwise pick it up under the gate-range rule.
- UNLISTED `DeepIrNestingTest` (2, both `checkNotNull`), `KettleCompilationMatchersTest` (1), `DeepNestedClassExtractionTest` (1): new Phase 149/150 files; plan 144-19 migrates them (compiler-plugin: after 144-11/12; metadata-frontend: after 144-17). No batch plan is over 150 sites or 25 files after the drift (largest: plan 07 with 144 sites, plan 06 with 142; planning-time maxima were 150 and 25 files). No regeneration needed.
- Plan 18 sites 24 live (planning 26).

## Name clashes (`git grep -nE 'fun (<[^>]*> )?(check|require|error|requireNotNull|checkNotNull)\('`)

One declaration: `kettle-testkit/src/main/kotlin/dev/kettle/testkit/FixtureDirectories.kt:24`, `fun require(key: String): String` on `SetupProperties`
(`@IgnorableReturnValue`). Calls are always `setup.require("key")` (member call with receiver, excluded by the tool's `(?<![\w.])` pattern), so no bare `require(`
in test sources resolves to it; it is not a stdlib `require`. Its body holds a testkit-main `?: error(..)` (ledger only).
No declaration of `check`, `error`, `requireNotNull` or `checkNotNull` exists. Additional declarations of `fail` that shadow `io.kotest.assertions.fail`
(`fun fail(message: String)` returning a result or Unit; measured in MEASUREMENTS 8): `PluginDeriveFixture.kt:529`, `ScalaExecFixture.kt:82`, `TastyDumpFixture.kt:127`,
`ConsumerFixture.kt:244`, `MillPluginCacheNoOpTest.kt:74`, `MillPluginHostileNeighborTest.kt:107,271`, `SbtPluginCacheNoOpTest.kt:57`, `SbtPluginHostileNeighborTest.kt:300`. In the
classes that contain them, call `io.kotest.assertions.fail(..)` fully qualified.

## Classification result

`classify-error.py`: 253 CONVERT-ELVIS, 15 CONVERT-TAIL-FAIL, 9 CONVERT-WHEN-FAIL, 0 REVIEW (277 rows). Hand read: 24/24 non-elvis, 31 elvis
(every 8th), 8/8 `require`, 14 `check`. Reclassified: none. KEEP: 19 sites (EXCEPTION-TYPE, `144-keep-ledger.tsv`): 18 in PluginDeriveFixture.kt, 1 in BspProbeSupport.kt.
`MetadataVersionGroundTruthTest:135` is a CONVERT with a hoist (see `144-exception-types.md`).

## Production ledger

`144-prod-ledger.tsv`: 49 PROD files, 3 resource files, and 17 per-site rows for kettle-testkit main (`ConsumerJarOracle.kt` 102-133 and 33-34, 75; `ScalaOracle.kt` 35, 48, 57, 133;
`FixtureDescription.kt:14`; `FixtureDirectories.kt:24-25`; `ScalaVersions.kt:25`) with the reason `produkcyjny helper testkit-main, poza zakresem wg CONTEXT`. Open decision for the user:
rewrite these test-side assertions in a later phase or keep. They are also observed by the `catch (e: IllegalStateException)` rewrap blocks and `ScalaVersionsTest`.
