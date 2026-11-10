# Phase 140 reconciliation: ScalaOracle.compile( re-grep

Checked at worktree HEAD 9b216249 (identical sources to CI run 42853684303).

## Result

`fixture03_check.py` (all 15 manifests of 139-02..07 and 140-01..09) reports: live files=51 sites=139.

| Group | Sites |
|-------|-------|
| C2 (137-TRIAGE b-verdict rows) | 25 |
| C3 | 91 |
| C4-reverdict-b | 8 |
| C5 (137-TRIAGE) | 4 |
| C5-new | 5 |
| residue | 6 (see below) |

Zero live sites sit outside the exception list once the five residue rows named in the Phase 140 SUMMARYs are added to 140-EXCEPTIONS-EXTRA.tsv. The checker still exits 1 (FIXTURE-03 CHECK FAILED) for two of those rows:

- `NothingErasureAcceptanceTest.kt`: residue row has no manifest row with disposition stays-residue or a `KEPT-IN-KOTLIN:` note (the 140-06 manifest row carries `DISPOSITION-KEPT split`, and 140-06-SUMMARY names the residue).
- `ArrowShapeGroundTruthTest.kt`: same (the 140-09 manifest row is disposition `split`; 140-09-SUMMARY names the residue).

The manifests are plan-owned and were not edited. FIXTURE-03 therefore is NOT green by the plan's own checker.

## Exception list beyond 137-TRIAGE (140-EXCEPTIONS-EXTRA.tsv)

| File | Group | Sites | Reason |
|------|-------|-------|--------|
| kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt | C5-new | 5 | the plugin-derive fixture runner's own compile call sites |
| kettle-tasty-emitter/.../ClassPicklerTest.kt | C4-reverdict-b | 1 | dotc oracle compared with Kettle's ClassPickler tag sequence |
| kettle-tasty-emitter/.../CompanionClassWriterTest.kt | C4-reverdict-b | 1 | TASTY attribute/UUID search over a dotc oracle compared with Kettle output |
| kettle-tasty-emitter/.../TastyFileWriterTest.kt | C4-reverdict-b | 1 | UUID hash of a dotc oracle compared with Kettle output |
| kettle-tasty-emitter/.../TastyHeaderVersionTest.kt | C4-reverdict-b | 1 | dotc header version compared with the emitter constant |
| kettle-tasty-emitter/.../TastyGroundTruthTest.kt | C4-reverdict-b | 3 | header/section layout, retainSections and JavaClassStub checks against emitter output |
| kettle-tasty-emitter/.../Scala3ShapeGroundTruthTest.kt | C4-reverdict-b | 1 | class-file TASTY attribute placement compared with Kettle output |
| kettle-compiler-plugin/.../DataClassRuntimeRoundTripTest.kt | residue | 1 | determinism test byte-compares the consumer .class output of two compiles |
| kettle-compiler-plugin/.../NothingErasureAcceptanceTest.kt | residue | 1 | metadata-path test asserts the consumer's own bytecode references; needs consumer output (140-06) |
| kettle-compiler-plugin/.../RuntimeContractGroundTruthTest.kt | residue | 1 | asserts referencesFrom(consumerOut) equals RuntimeContract.REQUIRED (140-08) |
| kettle-compiler-plugin/.../SuspendClassMemberRuntimeRoundTripTest.kt | residue | 1 | reads the consumer's output bytecode and compares it to kotlinc descriptors (140-07) |
| kettle-compiler-plugin/.../SuspendOverloadRuntimeRoundTripTest.kt | residue | 1 | SC2 asserts the consumer's own output bytecode (140-08) |
| kettle-tasty-emitter/.../ArrowShapeGroundTruthTest.kt | residue | 1 | asserts the emitted file set; no TastyDumpFixture key expresses a file layout (140-09) |

The last five rows were appended by this plan; each is named as residue with its reason in the cited SUMMARY.

## Success criterion 1 (Cluster 1/2/4 coverage)

Each manifest row of 140-01..09 (and 139-02..07) passes `manifest_check.py --final` (140-01..08 re-run: OK rows 26/21/12/35/21/21/32/29, waivers 0), so each row is migrated to a folder fixture or carries a stays-derive-only/residue/KEPT-IN-KOTLIN disposition with a reason. Rows kept in Kotlin are exactly the residue and C4-reverdict-b entries above. A per-T-id enumeration against 137-TRIAGE was not independently re-derived beyond the checker's per-group totals; no silently dropped row was found by the manifests or the checker.

## Drift versus 137-TRIAGE

- New file with live sites: `fixture/PluginDeriveFixture.kt` (5, Cluster 5 by the path rule).
- Six Cluster 4 emitter oracle-comparison files re-verdicted b (8 sites).
- Five Cluster 1/4 files keep one residue site each (listed above); the Phase 139 determinism residue keeps one.

## Production diff

`git diff 140-01-plan-commit..HEAD -- kettle-compiler-plugin/src/main kettle-tasty-emitter/src/main` is NOT empty (25 files, +74/-81), but it consists of foreign non-Phase-140 commits: d3324097, 9204f6c9, e1466a1d, 8aa53dbb, 65927056. No Phase 140 commit touches production sources.
