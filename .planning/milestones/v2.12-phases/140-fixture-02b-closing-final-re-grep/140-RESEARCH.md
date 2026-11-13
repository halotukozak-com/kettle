# Phase 140: FIXTURE-02b Closing & Final Re-grep - Research

**Researched:** 2026-11-10
**Measured at:** git HEAD `62133f95` (main tree clean at the start; Phase 139 plans 01-07 landed; the 139-08 gate is executed by someone else BEFORE Phase 140 execution)
**Confidence:** HIGH on counts and class lists (git grep at HEAD); MEDIUM on per-test dispositions and fixture counts (heuristic scan of assertion text, finalised by each executor against the original)

## Summary

At HEAD there are **79 files / 186 `ScalaOracle.compile(` sites** outside `.planning` (HEAD `46b65c25` at 139 research time: 123 / 266). After Phase 139 the remaining a-verdict migration workload is:

- **kettle-compiler-plugin: 32 test classes / 51 sites** carried by plans 140-01..08 (rows: 161 original `@Test`s, of which 34 stay derive-only, 145 migrate, 16 split, 2 stay as residue; about 175-190 folders expected after multi-compile tests split into `-a/-b`). The coordinator's "~39 classes / ~160 fixtures" figure counted before 139-05/06/07 landed; the real remaining plugin class count is 32 (RuntimeContractGroundTruthTest included; `DataClassRuntimeRoundTripTest` is a named 139 residue and not in a plan).
- **kettle-tasty-emitter: 2 migratable Cluster 4 classes / 3 sites** (`ArrowShapeGroundTruthTest` 2, `AuxConstructorGroundTruthTest` 1) in plan 140-09.
- **Exception list at HEAD** (checker output, with the 8 pending-migration classes still counted as violations): C3 24 files / 91 sites, 137-TRIAGE b-verdict (C2) 26 sites, C5 4 sites (+ the new `fixture/PluginDeriveFixture.kt` with **5** sites, not 4: one more than 139 research recorded), six re-verdicted oracle-comparison C4 files / 8 sites, Phase 139 residue `DataClassRuntimeRoundTripTest` 1 site.

Phase 138's mechanism plus Phase 139-01's runner capabilities (compile-success, kotlincArgs/jvmTarget, consumerClasspath/invokeClasspath, expectFiles/expectNoFiles, expectWarningCount, `re:` warning lines, expectConsumerOutputBlank, no-derived-skips) and the later `skipKotlinLines` key cover every assertion class these 32 classes make except the ones listed under "Runner-key gaps" below. No new runner plan is needed; Phase 140 plans must not edit the runner.

## Changes since 139 research that bind the plans

1. **E018 is gone at HEAD.** Commit `1ffadfa5` restored the line breaks in embedded Scala across the plugin tests. The 139 instruction to recover Scala from `0c221ed1` no longer applies: executors copy the consumer Scala from the HEAD file (and write braces; new Scala is never indentation-collapsed). Some previously failing cases are now PASS in the BEFORE baseline, so FAIL->PASS improvements are expected to be rare.
2. **Kotlin-line ledgers.** `kettle-compiler-plugin/kotlin-line-exclusions/kt19..kt24.txt` exclude whole classes or single tests on older Kotlin lines (Arrow x4: `ExperimentalExtendedContracts`/`holdsIn`; ContextParameter, SuspendAbiConstruction, SuspendExtension, ResultValueClass: context-parameter syntax; SuspendClassMember ground truth: K1-BEHAVIOURAL). A migrated `@Test` loses that protection because dynamic fixture cases cannot be excluded by class name; commit `395d2754` added the fixture key **`skipKotlinLines`** (comma list of 19..24) for exactly this. Every plan therefore sets `skipKotlinLines` on migrated fixtures whose original is ledgered (each manifest note names the lines). The ledger files are not edited by the plans; the closing plan reports ledger entries whose class/method no longer exists.
3. **Parity baseline.** BEFORE for the plugin plans is `139-AFTER-plugin.cases` (the 139-08 gate output, committed before 140 starts); plans 01-08 and 10 start with `test -s` on it and STOP if absent. BEFORE for the emitter is `140-BEFORE-emitter.cases`, rendered by 140-09 Task 1 from a named CI run before any emitter edit.

## Classification of the remaining classes (HEAD `62133f95`)

| Plan | Wave | Classes (sites at HEAD) | Notes |
|------|------|-------------------------|-------|
| 140-01 | 1 | ExtensionAcceptance (2), ExtensionAmbiguity (2), ExtensionRuntimeRoundTrip (1), ContextParameter (1) | `kotlincArgs=@context-parameters`; blank-output check; ContextParameter is a whole-class ledger entry |
| 140-02 | 1 | OperatorOverload (1), DelegatedProperty (1), MutableProperty (1), InterfaceDelegation (1) | W+S heavy; Operator negative control = 2 folders |
| 140-03 | 1 | PropertyAndAccessorRuntimeBacking (3), NestedPlainClassProperty (1), UnsignedArithmetic (3), UnsignedPrimitive (1) | scoped skip check; multi-entry-point split |
| 140-04 | 2 | ResultValueClassRuntimeRoundTrip (1), ValueClassMangledMember (1), ValueClassMemberPosition (6), ValueClassIrProbe (1), ValueClassMemberBridge (3: only its C1 site migrates; 2 Duration-slice sites are b/residue) | most tests derive-only; the pure-IR `ValueClassMemberBridge` site lives here |
| 140-05 | 2 | ArrowEither, ArrowExtensionFunction, ArrowIor, ArrowOption (1 each) | `arrowCore=true`; dual-outcome originals pinned strictly; whole-class ledger entries |
| 140-06 | 2 | KReflectRichSurface (1), KReflectType (2), NothingErasure (2), InterfaceDelegationMetadataPath (1) | derived-jar mode for metadata-path legs; `invokeClasspath=kotlin-reflect` |
| 140-07 | 3 | SuspendClassMemberRuntimeRoundTrip (3), SuspendAbiConstruction (3), SuspendMilestone (1) | `consumerClasspath=kettle-runtime,kettle-runtime-derived-stdlib`; ground-truth test is residue candidate |
| 140-08 | 3 | SuspendExtensionRuntimeRoundTrip (1), SuspendOverloadRuntimeRoundTrip (1), SuspendResultRuntimeRoundTrip (1), RuntimeContractGroundTruth (1) | two Overload tests read consumer bytecode: residue candidates |
| 140-09 | 3 | emitter: ArrowShapeGroundTruth (2), AuxConstructorGroundTruth (1) | other module; `TastyDumpFixture(SCALA)` goldens; file-layout assertion has no key -> residue |
| 140-10 | 4 | closing | full gates, FIXTURE-03 re-grep, exception list, REQUIREMENTS/ROADMAP |

Waves are file-disjoint (each plan owns its test classes and fixture prefixes) and capped at 3 parallel plans: W1 = 01,02,03; W2 = 04,05,06; W3 = 07,08,09; W4 = 10. `depends_on` between waves exists to enforce the cap, not because files overlap. 140-09 touches only kettle-tasty-emitter.

## Runner-key gaps (known before execution)

- `KReflectTypeAcceptanceTest` / `NothingErasureAcceptanceTest` metadata path: the originals also assert empty `frontEndDiagnostics` and `mapperUnsupported` of the derived jar; the runner exposes `derivedSkips` and runtime-backing skips only. The plan forbids dropping silently: record as a runner-key gap in the SUMMARY (candidate for a follow-up key) and keep the assertion in a Kotlin test only if that test needs no compile site; otherwise the file keeps a named residue.
- Consumer-output bytecode assertions (`ClassFileFacts.referencesFrom`, call-site `ClassReader` on the consumer's own `.class` output): `RuntimeContractGroundTruthTest`, `NothingErasure` Void-host test, `SuspendClassMember` ground truth, `SuspendOverload` call-site tests: expected residue (no bespoke consumer-bytecode key, per 139 decision).
- Emitted-file-layout assertion in `ArrowShapeGroundTruthTest` (two `.tasty` files, none for nested classes): no `TastyDumpFixture` key: residue.

## Exception-list amendment (assigned to the closing plan)

REQUIREMENTS FIXTURE-02b/FIXTURE-03 wording currently names C3 + 137-TRIAGE b-files + C5 + C6. The closing plan amends it to add: (1) C5's new file `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt`; (2) the six oracle-comparison Cluster 4 files re-verdicted b (ClassPicklerTest, CompanionClassWriterTest, TastyFileWriterTest, TastyHeaderVersionTest, TastyGroundTruthTest, Scala3ShapeGroundTruthTest: dotc output compared with Kettle's own typed-model/byte output, the shape kettle-test-authoring keeps in Kotlin); (3) the named residue (consumer-output or determinism assertions that need a compile site, `DataClassRuntimeRoundTripTest#determinism` among them); (4) `ValueClassMemberBridgeAcceptanceTest` stays in the b list for its two jar-slicing sites. `DataClassRuntimeRoundTripTest#determinism` stays in Kotlin by decision. `scripts/fixture03_check.py` (now also cross-checking residue rows against `stays-residue`/`KEPT-IN-KOTLIN:` manifest rows) encodes the list (`140-EXCEPTIONS-EXTRA.tsv` + the b/c rows of 137-TRIAGE) and fails on any live site outside it or any count mismatch.

## Tooling reused from Phase 139 (not copied)

- `.planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py` (floor + fixture/manifest agreement; plugin module paths) and `parity_diff.py` (case-level parity, scoped by `--classes`, `--full` for the gate).
- `.planning/milestones/v2.10-phases/118-classdefmapping-kt-file-split/scripts/cases.py <module>` (archived location) with `LC_ALL=C sort`.
- Manifests are TSV with the 139 7-column format; the seeds written at planning time are the floor (`--floor-rev` = the commit that added the manifest). `140-09` uses `golden` as its expect value and is not checked by the plugin checker.
- `scripts/fixture03_check.py` is new in Phase 140.

## Protocol (inherited from 139, unchanged)

Own detached worktree from HEAD; Gradle only there; never touch dirty main-tree files; land via temp `GIT_INDEX_FILE` with blob ids from the worktree and explicit owned paths; bash; no `gsd-tools commit --files`; trailer `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`; single Scala leg; always `--continue` on blanket gates; no GSD IDs / file:line / history narration in source or test comments; Kotest migration is Phase 143 and the braces sweep is Phase 146 (new Scala written with braces anyway). Only the closing plan edits REQUIREMENTS.md and ROADMAP.md; nobody but the orchestrator edits STATE.md.

## Open questions (all RESOLVED by orchestrator decisions)

1. RESOLVED: the exception list MAY grow by the six oracle-comparison Cluster 4 files and the named residue; 140-10 writes it into REQUIREMENTS only on green evidence.
2. RESOLVED: no new runner key now; any assertion the runner cannot express (dual-outcome pinned strictly; `frontEndDiagnostics`/`mapperUnsupported`; consumer-output bytecode) is recorded in the SUMMARY and any leftover compile site is named residue.
3. RESOLVED: stale kotlin-line ledger entries are only reported by 140-10 (never edited).

## Full-suite evidence comes from CI (standing user decision)

No local full Gradle suites. `.github/workflows/ci.yml` uploads `test-reports-scala-<ver>` with `if: always()` and path `**/build/reports/tests/**`: the artifact holds the Gradle HTML report only (no JUnit XML, so `cases.py` does not apply). `scripts/html_cases.py` renders `<class>#<name> PASS|FAIL|SKIP` lines from `<module>/build/reports/tests/test/<class>/index.html` (dynamic-test containers expanded and reported under the parent class); validated against run 42791209081 (732 plugin cases, 410 names identical to `139-BEFORE-plugin.cases`). Only the `test` task directory is read; `testKt19..24` directories are other Kotlin lines. The emitter baseline (140-09) and the closing gate (140-10) record `CI run: <id> sha: <sha>`; the orchestrator pushes (plans never push), and plans STOP if no completed CI run exists for the needed commit. Class-restricted local loops in 01-08 and 140-09 Task 3 remain.

## Sources

HEAD `62133f95` git grep; `139-RESEARCH.md`, 139 plans/summaries/manifests/scripts; `137-TRIAGE.md`; `PluginDeriveFixture.kt` + fixture README; `kotlin-line-exclusions/kt19..24.txt`; test sources of the 32 classes (assertion-text scan, scripts in the planner scratchpad).
