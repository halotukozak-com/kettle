# Phase 150 Verification (TESTUTIL-03)

Closing plan 150-22. Measured at master d3e77dff (all plans 150-01 .. 150-36 landed), worktree `wt-150-22-after` (HEAD plus the
150-22 edits), PRE = f6b3560d (parent of the first 150 commit 7919ceea). Date 2026-11-11.

Status: complete except CI. Light modules verified locally; the four heavy modules are left to CI (and could not even be compiled
locally: Maven Central returned HTTP 429 for `org.scala-lang:scala-library:3.8.4`, offline mode has no cached copy). Nothing is
deferred as foreign-dirty: the main tree was clean at the start, so `QualifiedNameTest.kt` was migrated here.

## 1. Success criteria

| # | Criterion | Verdict | Evidence |
|---|-----------|---------|----------|
| 1 | Repo-wide re-grep for JUnit assertion imports and calls returns zero unexplained matches | PASS | section 2 (a)-(d) |
| 2 | Files with calls no earlier plan listed are migrated | PASS | census at HEAD listed exactly one file, `QualifiedNameTest.kt` (4 `assertEquals`); migrated in this plan, 4/4 cases PASS before and after |
| 3 | Dotted one-argument infix-capable matcher calls return only the documented source-string hits | FAIL as worded, explained | section 2 (e): 220 finder lines, not 9; only 9 of them are source strings; the rest are repo matchers declared without `infix` (see below) |
| 4 | Annotation, Assumptions, DynamicTest, `@TestFactory` counts unchanged | PASS | section 2 (f) |
| 5 | Repo-wide withClue count measured, written as `withclue-final.tsv`, reconciled with the kept TSVs, every survivor justified | PASS with named exceptions | section 7 |
| 6 | Light modules pass full-module per-testcase comparison against PRE | PASS | section 3 |

Criterion 3 detail. `dotted-infix.py` at HEAD prints 220 lines: 7 are the source-string hits of the three Kotest-as-input fixtures
(Community2AllEightCollisionTest:209/210, KotestAssertionsCoreRealLibraryConsumerProofTest:143/144/187 (+230, 260 which are
`shouldBeInstanceOf(kClass)` inside the same string), KotestOkioSqldelightKotlinxIoCollisionTest:120/121; line numbers moved since
planning), 43 are the declaration lines of repo matchers that ARE infix (the finder matches `.shouldX(arg: T)` in a declaration),
and about 170 are call sites of repo-defined matchers (plans 23-33, 36) that were declared as plain `fun X.shouldY(arg)` without
`infix` and are therefore called dotted (shouldHaveSucceeded 32, shouldHaveAllAccessBits 15, shouldBeFreeOfKettleMarkers 14,
shouldContainClassEntry 14, shouldHaveNoEntryContaining 11, shouldHaveNoAccessBits 11, shouldHaveSingleEntryContaining 9,
shouldContainTastyUuid 8, shouldNotReferenceOwner 8, shouldContainPath 8, shouldHaveValueFor 8, and about 40 others with 1-6
sites each). Rule 6.1 says one-argument matchers are infix; the batch plans 23-33 declared many matchers that return a value or
chain without `infix`. Not changed here (it spans the heavy modules' fixtures and cannot be compiled locally). Follow-up
candidate: add `infix` to those declarations and rewrite the call sites. Raw output: scratchpad `greps/e.txt`.

Addendum (plan 150-37): closed. 15 matchers made `infix`, 140 call sites rewritten, finder fixed to skip declarations; it now prints 15 lines:
the 8 Kotest-as-input source-string lines and 7 single-element vararg calls (matchers that cannot be infix).

## 2. Closing greps (after worktree)

(a) `git grep -nE 'import org\.junit\.jupiter\.api\.(Assertions|assert[A-Za-z]*|fail)' -- '*.kt'`: 1 line,
`.planning/milestones/v2.0-phases/63-unsigned-arithmetic-semantics/evidence/63-00-Spike.kt:5` (archived, uncompiled evidence; the
only tolerated hit).

(b) `git grep -nE '[^[:alnum:]_]Assertions\.' -- '*.kt'`: the same single archived line.

(c0) `git grep -ln 'org.junit.jupiter.api.Assertions' -- '*.kt' ':!.planning/milestones'`: 0 files.

(c) call grep over `kettle-*/src/test` and `src/testFixtures` (comment lines filtered): 0 hits. The helper
`dev.kettle.util.assertThrows` no longer exists (commit 76fee5bc, Phase 149 follow-up, replaced by `shouldThrow`), so there is no
repo helper left to list. `assertTrue/assertFalse`: 3 hits, all in the archived 63-00-Spike.kt; 0 in live sources.

(d) `fail(` outside `.planning/milestones` and `src/test/resources`: 9 files, 100% member `fun fail(...)` calls on fixture result
builders (PluginDeriveFixture, ScalaExecFixture, TastyDumpFixture, ConsumerFixture, Mill/Sbt spike probes) except
MetadataVersionGroundTruthTest, which imports `io.kotest.assertions.fail`.

(e) see criterion 3.

(f) annotation parity, PRE vs HEAD (`git grep -h`, line counts): `@TestFactory` 4/4, `@ParameterizedTest` 15/15, `@Nested` 1/1,
`Assumptions` 14/14, `DynamicTest` 12/12, `@BeforeAll` 14/14, `@Timeout` 138/138. `@Test` 2177 -> 2416 (+239) and `@TempDir`
746 -> 760 (+14). Attribution: the 150 commits add 215 `@Test` and remove 0 (3 of them in the existing ClassFactsMatchersTest, 212
in new matcher test classes of plans 02, 04, 05, 06, 23-33, 36, incl. KotlinDeclMatchersTest from 150-32 and
RuntimeBackingSpecMatchersTest); the remaining +24 come from Phase 149 depth tests and follow-ups (commits 68a08d26 .. 510b85f3,
`Deep*Test`, `KTypeRefDepthTest`, extra cases in NestedClassMappingTest and Scala3TypeMappingTest). `@TempDir` +13 net in 150
commits, all in new matcher test classes (KotlinJarMatchersTest, EmitterMatchersPart2/3Test, DirectoryMatchersTest,
JarEntryMatchersTest) and DeepNestedClassExtractionTest (+1, Phase 149).

(g) Scala untouched: `.scala` files changed by any `(150-` commit: 0.

(h) full test+fixtures compile: light modules compiled as part of the full test runs (section 3), `e:` 0 everywhere, warnings in
section 3. Heavy modules: NOT compiled locally, see Unverified.

## 3. Light-module full parity (PRE vs HEAD, `--rerun-tasks --no-daemon --continue`)

| Module | PRE tests | HEAD tests | `e:` PRE/HEAD | `w:` PRE/HEAD | Verdict |
|--------|-----------|-----------|----------------|----------------|---------|
| kettle-util | 19 | 16 | 0/0 | 0/0 | all 16 remaining cases identical PASS; -5 `AssertThrowsTest` (helper and its test dropped by 76fee5bc), +2 `DeepRecursiveTest` (Phase 149) |
| kettle-model | 178 | 229 | 0/0 | 52/0 | 0 cases lost; +51 new: UnsupportedFeatureMatchersTest 11, Scala3MatchersTest 22, KModuleMatchersTest 4, KotlinDeclMatchersTest 9 (150), KTypeRefDepthTest 1, Scala3TypeRefDepthTest 2, JvmErasureTest 2 (Phase 149) |
| kettle-mapper | 439 | 453 | 0/0 | 5/2 | 0 cases lost; +14: MapperMatchersTest 8 (150), DeepNestingMappingTest 2, NestedClassMappingTest 1, Scala3TypeMappingTest 3 (Phase 149) |
| kettle-metadata-frontend | 152 | 163 | 0/0 | 2/0 | 0 cases lost; +11: MetadataDiagnosticMatchersTest 9 (150), DeepNestedClassExtractionTest 1, DeepTypeNestingExtractionTest 1 (Phase 149) |
| kettle-consumer-support | 29 | 40 | 0/0 | 5/5 | 0 cases lost; +11: KotlinJarMatchersTest 4, TastyAttributeMatchersTest 7 (150) |
| kettle-consumer | 45 | 45 | 0/0 | 2/3 | 1 case renamed by 76fee5bc (`assertThrows is callable` -> `onSmallStack is callable`), the extra `w:` ("Unused return value of 'toInt'", UtilTestFixturesConsumptionTest) comes from that same non-150 commit |

Every PRE case that still exists is PASS before and after; all HEAD cases are PASS (0 failures, 0 errors, 0 skipped in all six).
`compare` exit codes with every added class allowed (`--allow-added-class` for each class in the "+" column): kettle-model 0,
kettle-mapper 0, kettle-metadata-frontend 0, kettle-consumer-support 0. kettle-util and kettle-consumer exit 1 solely because of the
removed `AssertThrowsTest` cases and the renamed consumer case (commit 76fee5bc, not a 150 commit); no 150 commit changed or lost an
existing case. Snapshots: `150-baselines/{module}-150-22-full.{before,after}.{totals,cases}`.
Scoped run for the one file migrated here: `kettle-util-150-22.{before,after}` (QualifiedNameTest, 4 cases PASS, `compare` exit 0).

## 4. Per-plan table (plans 01 .. 36)

Calls = JUnit assertion calls migrated (census, `150-tools/batch-lists.tsv`). Parity = class-scoped `test-counts.py compare` of the
plan (all exit 0 unless noted). Sum: 2868 (plans 07-21) + 4 (this plan) = 2872 = census total; plan 34 adds 23 calls found after
the census (Phase 149 depth tests).

| Plan | Subject | Calls | Parity | Compile | SUMMARY |
|------|---------|-------|--------|---------|---------|
| 01 | census, drift, helpers, measurements | - | n/a | n/a | 150-01-SUMMARY.md |
| 02 | kettle-model testFixtures, UnsupportedFeature matchers | 0 | exit 0 | e 0 | 150-02-SUMMARY.md |
| 03 | 18 dotted calls to infix | 0 | exit 0 | e 0 | 150-03-SUMMARY.md |
| 04 | Scala3 tree matchers | 0 | exit 0 | e 0 | 150-04-SUMMARY.md |
| 05 | KModule and MetadataDiagnostic matchers | 0 | exit 0 | e 0 | 150-05-SUMMARY.md |
| 06 | ClassFacts and RuntimeBackingSpec matchers | 0 | exit 0 | e 0 | 150-06-SUMMARY.md |
| 07 | tasty-emitter batch (21 files) | 296 | 228 tests, exit 0 | e 0 | 150-07-SUMMARY.md |
| 08 | tasty-emitter batch (5) | 291 | 121 tests, exit 0 | e 0 | 150-08-SUMMARY.md |
| 09 | tasty-emitter batch (12) | 286 | 142 tests, exit 0 | e 0 | 150-09-SUMMARY.md |
| 10 | tasty-emitter batch (9) | 142 | 100 tests, exit 0 | e 0, w 53->51 | 150-10-SUMMARY.md |
| 11 | mapper batch (16) | 257 | 157 tests, exit 0 | e 0 | 150-11-SUMMARY.md |
| 12 | mapper batch (11) | 227 | 187 tests, exit 0 | e 0, w 5->3 | 150-12-SUMMARY.md |
| 13 | mapper batch (5) | 113 | 89 tests, exit 0 | e 0 | 150-13-SUMMARY.md |
| 14 | compiler-plugin batch (26) | 191 | 163 tests, exit 0 | e 0 | 150-14-SUMMARY.md |
| 15 | compiler-plugin batch (18) | 159 | 132 tests, exit 0 | e 0 | 150-15-SUMMARY.md |
| 16 | testkit batch (40) | 101 | 175 tests, exit 0 | e 0 | 150-16-SUMMARY.md |
| 17 | testkit batch (32) | 120 | 115 tests, 1 skipped, exit 0 | e 0 | 150-17-SUMMARY.md |
| 18 | model batch (8) | 233 | 180 tests, exit 0 | e 0, w 52->0 | 150-18-SUMMARY.md |
| 19 | metadata-frontend batch (22) | 271 | 145 tests, exit 0 | e 0, w 2->0 | 150-19-SUMMARY.md |
| 20 | gradle-plugin batch (28) | 104 | exit 0 (BUILD FAILED both sides, the known environment failure) | e 0 | 150-20-SUMMARY.md |
| 21 | consumer-support, consumer, util + assertThrows helper (15) | 77 | exit 0 (3 modules) | e 0 | 150-21-SUMMARY.md |
| 22 | this plan: QualifiedNameTest (1) + 5 withClue | 4 | exit 0 (util scoped, six modules full) | e 0 | 150-22-SUMMARY.md |
| 23 | tasty-emitter withClue pass 1 | 0 | exit 0 | e 0 | 150-23-SUMMARY.md |
| 24 | tasty-emitter withClue pass 2 | 0 | exit 0 | e 0, w 50->49 | 150-24-SUMMARY.md |
| 25 | tasty-emitter withClue pass 3 + 8 loops | 0 | 242->249 tests, exit 0 | e 0 | 150-25-SUMMARY.md |
| 26 | mapper withClue | 0 | exit 0 | e 0 | 150-26-SUMMARY.md |
| 27 | compiler-plugin withClue pass 1 | 0 | exit 0 | e 0, w 11=11 | 150-27-SUMMARY.md |
| 28 | compiler-plugin withClue pass 2 | 0 | 145->157 tests, exit 0 | e 0, w 11 | 150-28-SUMMARY.md |
| 29 | testkit withClue pass 1 | 0 | exit 0 | e 0, w 5->4 | 150-29-SUMMARY.md |
| 30 | testkit withClue pass 2 + loops | 0 | exit 0 | e 0, w 5=5 | 150-30-SUMMARY.md |
| 31 | testkit withClue pass 3 + loops | 0 | exit 0 | e 0, w identical | 150-31-SUMMARY.md |
| 32 | metadata-frontend and model withClue | 0 | exit 0 | e 0, w 0 | 150-32-SUMMARY.md |
| 33 | gradle-plugin, consumer, util withClue | 0 | exit 0 | e 0 | 150-33-SUMMARY.md |
| 34 | Phase 149 depth tests | 23 (11 assertEquals, 10 assertTrue, 2 assertFalse) | exit 0 | e 0 | 150-34-SUMMARY.md |
| 35 | assert-only loops, 7 modules | 0 | 14 scoped runs, exit 0 | e 0, w 74=74 | 150-35-SUMMARY.md |
| 36 | AstMatchers with rendered tree | 0 | 214->257 tests, exit 0 | e 0, w 50->49 | 150-36-SUMMARY.md |

## 5. Type ledger (aggregated)

`assertEquals`/`assertNotEquals` sites checked, as stated in each SUMMARY: plan 07 223, 08 213, 09 all 286 calls, 10 122, 11 247,
12 181, 13 110, 14 184, 15 130, 16 85, 17 120, 18 150, 19 220, 20 97, 21 53, 22 4, 34 11 (plans 03-06, 35, 36 rewrote none) = about
2430 sites. Every site whose static types differ (literal widths written in the actual's type, `NonEmptyString`/`Name` vs `String`,
nullable vs non-null, `Collection` vs `List`) is itemised in the SUMMARY of its plan; no plan reports a vacuous `shouldNotBe`.
Plan 22 (QualifiedNameTest): 4 sites, both operands `NonEmptyString`, no mismatch.

## 6. Non-infix matchers (aggregated)

Plans 03, 07, 09, 10, 11, 13, 14, 15, 16, 17, 18, 19, 20, 21, 34: none (only zero-argument dot forms). Plan 08: `shouldHaveNames`,
`shouldHaveRootAndModule` (2-3 args). Plan 12: `shouldHaveRefusals(construct, n)` (2 args). Plan 36: `shouldBeAstBytes(expected, names)`,
`shouldContainTag(tag, names)`, `shouldNotContainTag(tag, names)`, `shouldHaveChildTagAt(index, tag)` (2 args). The batch plans
23-33 defined further repo matchers without `infix`; see criterion 3 for the count and the follow-up.

## 7. withClue

Baseline: `150-baselines/withclue-final.tsv` (path, call count; last line TOTAL). Measured as `git grep -n 'withClue('` minus import
lines: **610 calls in 166 files** at the end of this plan (615 in 168 files before the 5 restating clues in
ContextParameterIrProbeTest and ExtensionReceiverIrProbeTest were dropped here). Census at d840da77 was about 2293 uses in 290 files.

Per-plan table (calls, from the Withclue ledgers; before = calls in the plan's files, kept = calls left by that plan):

| Plan | Module | Before | Dropped | Kept | Split of kept |
|------|--------|--------|---------|------|---------------|
| 20 | gradle-plugin | 94 wrapped by migration | 6 | 88 | re-pruned by 33 |
| 21 | consumer-support, consumer, util | 28 added by migration | 20 | 8 | re-pruned by 33 |
| 23 | tasty-emitter 1 | 160 | 116 | 44 (40 + 4 in a file deferred then) | dump 32, reason 8 |
| 24 | tasty-emitter 2 | 218 | 71 | 147 | dump 128, reason 14, loop 5 |
| 25 | tasty-emitter 3 | 116 | 92 | 24 | reason 19, dump 4, loop 1 |
| 26 | mapper | 196 | 174 | 22 | dump 7+, loop 3, reason 6 (HEAD) |
| 27 | compiler-plugin 1 | 201 | 110 | 91 | dump 48, loop 12, reason 31 |
| 28 | compiler-plugin 2 | 188 | 146 | 42 | dump 27, loop 7, reason 8 |
| 29 | testkit 1 | 194 | 139 | 55 | dump 26, reason 19, loop 10 |
| 30 | testkit 2 | 200 | 103 | 97 | dump 71, reason 19, loop 7 |
| 31 | testkit 3 | 208 | 135 | 73 | see TSV |
| 32 | metadata-frontend, model | 119 | 88 | 31 | dump 11, reason 10, loop 10 |
| 33 | gradle-plugin, consumer, util | 323 | 183 | 140 | dump 105, reason 23, loop 12 |
| 35 | 52 files, loop conversion | 265 | 22 | 243 | (inside the module plans' kept rows) |
| 36 | tasty-emitter AST | 152 | 136 (135 net) | 17 | dump 16, loop 1 |

Reconciliation at HEAD (script `scratchpad/wc-reconcile.py`, TSVs consumed newest first so a row pruned by a later plan is not
counted twice; `150-24` and `150-23` rows were superseded by 25/36, `150-33` rows carry the message text only and are matched per
file by count):

- 610 surviving calls = 458 matched to a kept row of plans 23-32 and 36 + 140 matched to `150-33-withclue-kept.tsv` (all 37 files
  reconcile by count, 0 mismatches) + 12 in files that no kept TSV lists (named exceptions below).
- 181 TSV rows are obsolete (the call no longer exists): 133 of plan 24, 25 of plan 23, 6 of 26, 5 of 27, 5 of 29, 6 of 32 and 1 of
  36, pruned by later plans. The row called out in the hand-off, `AbstractFlagGroundTruthTest.kt:179` in
  `150-36-withclue-kept.tsv`, is that 1 of plan 36: the `forEach` became an inspector and its element clue went with it.
- Category split of the 610 survivors: dump 365, reason 193, loop 52 (458 matched rows: reason 160, dump 259, loop 39; plan 33 rows:
  dump 105, reason 23, loop 12; named exceptions: reason 10, dump 1, loop 1).

Named exceptions (12 calls in files no TSV lists; kept, categories by inspection):

| File | Calls | Category |
|------|-------|----------|
| kettle-tasty-emitter/.../ClassFileEditorTest.kt | 4 (lines 92, 438, 768, 776) | reason ("must be a real copy of the host's, not fabricated") |
| kettle-tasty-emitter/.../RuntimeBackingSpecTest.kt | 5 (2205, 2245, 2248, 2287, 2313) | reason (why disambiguation is expected to decline); 2245/2248 sit inside a `forAll` |
| kettle-tasty-emitter/.../Scala3ShapeGroundTruthTest.kt | 1 (57) | dump (measured `scalaVersion`) |
| kettle-tasty-emitter/src/testFixtures/.../HostStateMatchers.kt | 1 (8) | reason (the matcher's message) |
| kettle-testkit/.../SkewFixtureHygieneTest.kt | 1 (107) | loop (`$label jar, category '$category'` inside a table loop) |

Five further calls were pruned in this plan as pure restatements of the matcher (section 8 first rule): ContextParameterIrProbeTest
(4) and ExtensionReceiverIrProbeTest (1), `expected A to precede B` over `a shouldBeLessThan b`.

## 8. Section 12.3 residual-loop check

`150-tools/loops.py --detail` at HEAD: 41 `for` + 8 `forEach` = 49 candidate loops in 34 files. 24 are exactly the `loop-kept`
rows of `150-35-loops-kept.tsv`. The other 25 are outside that TSV; reviewed by hand:

- 1 is `Effect.kt:377`, a vendored Arrow source resource under `src/test/resources` (not a test, ignore).
- 22 are arrange/branch/state loops that sit in files of plans 25, 28, 30, 31, 33 and keep the per-element clue in the `loop` category
  of their withClue ledgers: KotlinJarClassifierTest:29 (write jar, assert, delete), StdlibPassThroughTest:118/139 (writes jars),
  SuspendOverloadRuntimeRoundTripTest:316/326/357, SuspendClassMemberRuntimeRoundTripTest:392 (branch on member name),
  ValueClassIrProbeTest:551, KettleDoctorGradleTest:94, KettleKmpGroundTruth(DualTarget)Test:123/343, KettleDoctorCrossToolTest:137,
  MillPluginArrowValidationTest:310/323, SbtPluginArrowValidationTest:307/319, MillPluginHostileNeighborTest:112/116,
  Mill/SbtPluginPurityTest:151/80, VarargOverloadDisambiguationTest:409 (interning side effect), ExtensionOperatorAliasProofTest:119.
- 2 are `allRuns.forEach(::assertHeaders)` and `allRuns.forEach(::assertRowsMatchPattern)` in KettleDoctorCrossToolTest:129/132:
  loops over private assertion helpers, not converted (candidate for a follow-up with `forAll`).

Residual assert-only loops that should still be converted: 2 (both KettleDoctorCrossToolTest, helper references). Everything else
is loop-kept for arrange/branch/state reasons.

## 9. Matcher catalogue index (testFixtures wiring)

Counts are `fun X.shouldY` declarations per file at HEAD. kettle-model: Scala3Matchers 9, UnsupportedFeatureMatchers 5,
KotlinDeclMatchers 4, KModuleMatchers 2 (plans 02, 04, 05, 32). kettle-mapper: DiagnosticMatchers 2, MethodNameMatchers 2 (26).
kettle-metadata-frontend (test source set): MetadataDiagnosticMatchers 4 (05). kettle-consumer-support: KotlinJarMatchers 2,
TastyAttributeMatchers 3 (21, 33). kettle-compiler-plugin: AccessBitsMatchers 2, DiagnosticMatchers 2, LookupMatchers 3,
KettleCompilationMatchers 1, PluginDeriveFixtureMatchers 1 (27, 28). kettle-tasty-emitter: AstMatchers 22, BackingShapeMatchers 4,
CompilerDiagnosticMatchers 1, HostStateMatchers 1, RuntimeBackingMatchers 2, ScalaCompileResultMatchers 2, RuntimeBackingSpecMatchers 2,
ForwarderMatchers 2 (06, 23-25, 36). kettle-testkit: ClassFactsMatchers 12 (main source set, 06), CallSiteMatchers 2,
ClassNodeMatchers 3, DirectoryMatchers 1, JarEntryMatchers 1, JarHygieneMatchers 3, MethodNodeMatchers 4, PackageFacadeMatchers 1,
ScalaCompileMatchers 2, TastyAttributeMatchers 2 (29-31). kettle-gradle-plugin: BuildResultMatchers 4, ToolLeakMatchers 1 (33).
`java-test-fixtures` is now applied in kettle-compiler-plugin, consumer-support, gradle-plugin, mapper, model, tasty-emitter,
testkit and util.

## 10. Deferred and Unverified

Deferred: foreign-dirty: none (main tree clean at start; `QualifiedNameTest.kt` migrated in this plan).

Deferred (not done, named): converting the 2 helper-reference loops in KettleDoctorCrossToolTest; making the ~170 dotted
single-argument repo-matcher calls infix.

Unverified:
- Heavy modules (kettle-tasty-emitter, kettle-compiler-plugin, kettle-testkit, kettle-gradle-plugin) were not compiled or tested
  in this plan. `./gradlew :kettle-compiler-plugin:compileTestKotlin` fails at configuration with HTTP 429 from Maven Central
  (`scala-library-3.8.4.pom`), offline mode has no cached copy. The 5 `withClue` removals in ContextParameterIrProbeTest and
  ExtensionReceiverIrProbeTest (kettle-compiler-plugin) are therefore compile-unverified; they only unwrap a `shouldBeLessThan` /
  `forAll` call and drop the now unused `withClue` import.
- IDE inspections, and the failure render of new `withClue`/matcher text in the plans that added them.

## 11. CI hand-off

The orchestrator pushes (once) and watches the full CI run. Heavy modules to confirm green:
`./gradlew :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-gradle-plugin:test --continue`.
Known pre-existing environment failure in kettle-gradle-plugin: `SbtPluginArrowValidationTest` (1 failure in the module baseline,
BUILD FAILED on both sides in plan 20). TESTUTIL-03 is NOT ticked here; the orchestrator ticks it after green CI.
