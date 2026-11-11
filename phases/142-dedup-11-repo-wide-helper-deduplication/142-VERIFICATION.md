# Phase 142 verification (plan 142-13, DEDUP-11)

Status: PARTIAL. Criterion 3 (re-scan) and the CI parity table are evidenced below. Task 4 (IDE duplicate-fragment sweep) could not run because the IDE MCP server refused the connection (ECONNREFUSED), so `142-IDE-DUPLICATES.tsv` does not exist and DEDUP-11 is not ticked by this plan.

## Re-scan (body-hash tool, clean detached worktree at 3ddb042d)

Command: `142-near-duplicate-scan.py <worktree> 142-final.json`, then `142-group-check.py 142-final.json --keep 142-KEEP.tsv`.

- functions scanned: 2711; exact groups 128 (1 raw-string-only); near groups 105 (LIT=4, SIM=100; 104 outside raw-string-only).
- Without `--keep`: 8 real groups (discover, writeJarDeterministically, record, fail, run, sbt, shapeFixture, compileOnce).
- With `--keep 142-KEEP.tsv`: `unexplained groups: 0`, exit 0.
- Dropped out as expected: sha256, classBytesFromJar (plan 12), classNodeOf, metadataAnnotation, reconstructMetadataAnnotation (136-05), compileConsumer/consumerResult/compile (Phase 140).

## KEEP register by reason

| Reason | Names | Count |
|--------|-------|-------|
| R-EDGE | discover (4 files), writeJarDeterministically (2), record (9), fail (5), sbt (2), compileOnce (2) | 6 |
| R-DIVERGE | run (2) | 1 |
| R-FIXTURE | shapeFixture (2) | 1 |
| KEEP-OWNED / KEEP-OWNED-BY-140 | none | 0 |

The plan expected exactly one R-EDGE name (writeJarDeterministically). Five more are R-EDGE rows: `discover` and `record` are one-line delegates left by plans 11 and 07, `fail` and `sbt` are closures over test-local state (plan 08), `compileOnce` is a pair of `@BeforeAll` methods assigning class-private state (plan 09). They are disclosed here for the owner to accept or send back; the checker accepts them because each has a reason and justification.

## Near-duplicate families left (kinds LIT and SIM, not exact)

- LIT (4): greetTwo (8 files), compileOnce (5 files, 4 variants), Box.described (4 files), readJarEntryBytes (2 files, error message differs). The first three are Kotlin fixture sources under compiler-plugin tests, where the text is the input under test. readJarEntryBytes is KEEP R-DIVERGE from plan 10.
- SIM `derive` (21 files in tasty-emitter and testkit; 10 files in consumer and testkit): per-library derive wrappers that differ in library jar, entry point and assertions. Bigger than literal variation.
- SIM area, resize, middleDefault, total, read, format, Box.double, addU, greetNonNull, ordinaryResultOk, boom, now, pickInt, safe, scaled, stretch, plain, of, ok, isLeft/isRight/map/mapLeft and the Ior/bindAll/mapOrAccumulate extension family: Kotlin source snippets inside compiler-plugin fixtures and examples (the code the plugin consumes), parameterizable only by structure.
- SIM writeUnits (9), writeUnit (3), instructionsOf (4), verify (3), apply (3), opcodeName (2), emit, shapeOf, specFor, templateOf, moduleClassTemplateOf, buildRootBytes, writeClass, writeSidecar, backedFixture, pass: tasty-emitter test helpers with shared skeleton and different emitted structure.
- SIM run (6), runner (3), pluginDir, format: gradle-plugin spike helpers over test-local launcher state (plan 08 KEEPs).
- SIM sha256 (3 signatures), entryBytes (3), accessFlagsOf, boundTable, pipelineTable, open, create, search, recordEvidence: different signatures or return shapes (plans 07, 10, 12 KEEPs).
- Remaining single-pair SIM names (captureIrModule x3, compiledMembers, compiledClasses, compileFixture(s), mapOne, mapHolder, companionClass, extract, topLevelTypeAliasNamed, render, validate, zip, nameOf, edge, getOrNull, lengthPlusOne, compareAndSet, stamp, fail x4, fixture x11, derived, deriveRecording, classEntriesOf, writeJar, currentScalaHasSip54, compileReference, permittedSubclassesOf, MethodVisitor.stubReturn, IrModuleFragment.findClass): similarity above 0.75 with a structural difference; none is a literal-only variant.

## CI parity (JUnit html reports from the `test-reports-scala-3.9.0` artifact)

BEFORE: run 42829971951 on 208ae36e (the commit plan 01 named as its BEFORE; only the `showcase` job failed, every test job passed). 140-08 commits sit between 208ae36e and the first Phase 142 commit ab60795b, so the table includes their effect.
AFTER: run 42907740431 on c7e303e4 (success), which contains every Phase 142 code commit (latest is 07c85d9e). HEAD 3ddb042d is ahead of origin by one docs-only commit and has no run; run 42908334841 on 3b5a0829 was still in progress when read.

| Module | BEFORE tests/fail/skip | AFTER tests/fail/skip | Equal |
|--------|------------------------|-----------------------|-------|
| kettle-mapper | 445/0/0 | 439/0/0 | no, -6 from d3324097 |
| kettle-metadata-frontend | 152/0/0 | 152/0/0 | yes |
| kettle-consumer-support | 29/0/0 | 29/0/0 | yes |
| kettle-tasty-emitter | 746/0/0 | 748/0/0 | no, +2 from 9cf2ada6 |
| kettle-testkit | 408/0/1 | 408/0/1 | yes |
| kettle-gradle-plugin | 84/0/28 | 84/0/28 | yes |
| kettle-compiler-plugin | 741/0/0 | 746/0/0 | no, +5 from dffcbe0f, 03665962, 62519155, d3324097 |

Untouched modules for context: kettle-consumer 45/0/0, kettle-coroutines-runtime 15/0/0, kettle-model 180/0/0 to 178/0/0 (d3324097 -3, c7e303e4 +1), kettle-runtime 35/0/0, kettle-util 19/0/0.

Per-class attribution of every difference (all from commits that are not Phase 142):

- kettle-mapper -6: d3324097 (remove unsupported-construct categories) AppliedGenericMappingTest -2, Scala3TypeMappingTest -1, KotlinToScala3MapperTest -1, UnsupportedFeatureRegistryTest -2. Phase 142 commit ab60795b also touched the last two files, and its diff changes zero `@Test` annotations (`@Test` count 35 and 11 on both sides of ab60795b).
- kettle-compiler-plugin +5: IrModuleExtractorTest -1 (d3324097); fixture migrations dffcbe0f, 03665962, 62519155 (Phase 140-07/08) remove 46 methods from six Suspend* classes and add 52 to PluginDeriveFixtureFactoryTest (365 to 417). Phase 142 commit 303b4630 also touched SuspendClassMemberRuntimeRoundTripTest and SuspendOverloadRuntimeRoundTripTest and changed no `@Test` annotation.
- kettle-tasty-emitter +2: 9cf2ada6 (140-09) ArrowShapeGroundTruthTest -1, AuxConstructorGroundTruthTest -1, TastyDumpFixtureFactoryTest +4.
- kettle-model -2: d3324097 KotlinDeclsTest -3, c7e303e4 JvmErasureTest +1.

Annotation check over all 14 Phase 142 code commits (ab60795b, 57a2b69f, 4962d8ad, 05679bb6, b5b3f4b0, 41869926, 65f4e498, 89836ddf, 81b0f4e6, 7b4a4077, de3516e7, 303b4630, adabff8c, 07c85d9e): `git show -U0` shows +0/-0 lines for `@Test`, `@ParameterizedTest` and `@TestFactory` in every one.

The CI artifacts are html reports, not JUnit XML, so this comparison is per-class totals from `index.html`, not a per-testcase diff. Phase 142 added or removed no test method, so the parity statement holds only through the per-class attribution above plus the annotation check.

## Not verified

- Task 4 IDE sweep (Duplicated code fragment): attempted, UNMEASURED, see the IDE sweep section below.
- Run on 3b5a0829 and any run on 3ddb042d: not available at read time.
- The 142-01 plan's own BEFORE parent (093252be) has no CI run; 208ae36e is the nearest.

## IDE sweep (Task 4, Duplicated code fragment)

Result: UNMEASURED. The sweep could not be performed because the IDE inspection does not report through the MCP tools. No module was counted clean and no fragment was counted.

Positive-control evidence (2026-11-11, IntelliJ MCP connected, projectPath /Users/bartlomiejkozak/IdeaProjects/kettle):

- `mcp__idea__lint_files` and `mcp__idea__get_file_problems` (errorsOnly false) do work and do return WEAK WARNING items: a probe of QualifiedRef.kt returned 5 ERROR and 5 WEAK WARNING items, and QualifiedNameTest.kt returned one WEAK WARNING.
- None of the probed files returned a "Duplicated code fragment" item, including known-duplicate controls from 142-KEEP.tsv: the `fail` closures in kettle-gradle-plugin SbtPluginCacheNoOpTest.kt / MillPluginCacheNoOpTest.kt (a 77-line group), and `shapeFixture` in kettle-compiler-plugin WhenOverSealedAcceptanceTest.kt / SealedHierarchyAcceptanceTest.kt (124 lines). Also empty: CaseClassRuntimeBacking.kt and EnumRuntimeBacking.kt.
- No result carried timedOut true; the responses were simply empty. A known duplicate not being reported means empty results cannot be read as clean. The duplicates inspection is evidently not enabled in the profile used by these tools, or it is a project-scope inspection that file-level linting does not run.

Counts per module: files measured 0 of roughly 500 (src/main 119 Kotlin files, src/test 400 Kotlin files outside resources); fragments found 0 (not meaningful); UNMEASURED: every file in the scope listed in 142-13-PLAN.md Task 4. Only the ~11 control files above were probed, to prove the method does not work.

Dirty-working-copy note: not applicable, no fragment was located in the user's modified files.

142-IDE-DUPLICATES.tsv contains the header only. By the plan's own task verify, a header-only file passes the mechanical check, but that pass is vacuous: it must not be read as "no duplicate fragments". The 142-RESEARCH.md seeds (IOOBE block, ready, skipped, receiverText, NameTableWriter) were not re-verified by this run.

To unblock: enable "Duplicated code fragment" (Settings > Editor > Inspections > General) in the project inspection profile and re-run, or run Code > Analyze Code > Run Inspection by Name on the project and export the result.

## Waiver (2026-11-11, user decision)

The IDE duplicate-fragment sweep (Task 4) is waived by the user ("to na razie pominmy te inspekcje IDE"). Phase 142 and DEDUP-11 are closed on the strength of the script-based re-scan (0 unexplained duplicate groups, KEEP table), per-class CI test-count parity, and the 143 baselines. The IDE static gate stayed UNMEASURED; no duplicate-fragment result, clean or otherwise, is claimed. Open if wanted later: enable the "Duplicated code fragment" inspection in the IDE profile, or run Analyze > Run Inspection by Name on the project and triage the export into 142-IDE-DUPLICATES.tsv.
