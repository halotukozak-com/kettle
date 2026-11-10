# Phase 139: FIXTURE-02b Bulk Migration Wave - Research

**Researched:** 2026-11-10
**Domain:** Test-infrastructure migration (string-embedded Kotlin/Scala test sources to folder fixtures); Kotlin/JUnit 5, Gradle, real kotlinc + Kettle plugin + real scalac
**Confidence:** HIGH on counts, clusters, runner gaps and tooling (all measured at git HEAD `46b65c25`); MEDIUM on per-fixture counts (heuristic, +-15%) and on the "residual with compile site" list (needs plan-time reading per test)

<user_constraints>
## User Constraints (no CONTEXT.md exists for this phase; binding constraints below come from the orchestrator brief and the REQUIREMENTS correction)

### Locked Decisions
- REQUIREMENTS FIXTURE-02b: every Cluster-1 site is migrated using FIXTURE-02a's new mechanism (`pluginDeriveFixtures`), and every Cluster-2/4 site into the existing `ConsumerFixture`/`TastyDumpFixture`/`ScalaExecFixture` folders, in batches, each batch committed with its validation count; the original `@Test` is deleted once its folder fixture is green; none is deleted while red or unverified. Cluster 3 is NOT migrated.
- REQUIREMENTS/ROADMAP correction of 2026-11-07: the allowed exception list for the final re-grep is Cluster 3 + every b-verdict file named in 137-TRIAGE.md (35 files / 117 sites) + Cluster 5 + Cluster 6. Cluster 2 files with an a-verdict whose target is a new mode (derived-jar-mode) use FIXTURE-02a's new family.
- FIXTURE-02b stays Pending unless Phase 139 fully delivers it; Phase 140 closes FIXTURE-02b and FIXTURE-03. Interim plans never touch REQUIREMENTS.md / ROADMAP.md / STATE.md; only the closing plan ticks things (and only the orchestrator edits those files).
- Coverage-loss lesson from Phase 138: EVERY migrated site must restore exactly the emit-time assertions its original test had (derived from the ORIGINAL source at HEAD), never fewer; plans make this an explicit per-fixture acceptance criterion. Derived-jar mode cannot check warnings/files (fails loudly).
- Per-batch before/after per-case parity in the style of 138-GATE-EVIDENCE.md (`.cases` method). FAIL->PASS for the `[E018]` family is an allowed, recorded improvement; anything else is a regression.
- Single Scala leg (3.9.0); no `-PscalaTestVersion` second leg in any gate command.
- NEW inline Scala in Kotlin strings must use braces. A separate last phase (user-deferred) converts remaining embedded Scala to braces: do NOT plan it.
- No Gradle in the main tree; executors run Gradle only in their own detached worktrees; work from HEAD via `git worktree add --detach`; land patches against HEAD via a temporary index; never overwrite a dirty working-tree copy; never `git checkout` a dirty file.
- Commits use a temporary index and explicit paths; trailer `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`. No GSD phase/plan/task IDs, file:line pointers or change-history narration in SOURCE/TEST comments (planning docs may cite them).
- Parallel plans need disjoint `files_modified`; wave plans by test class/file; <= ~12 test files per plan. The Kotest migration (Phase 143) waits for 139/140 for kettle-compiler-plugin and kettle-testkit test files, so `files_modified` lists must be precise.
- VALIDATION.md at plan time: `status: draft`, `nyquist_compliant: false`, `wave_0_complete: false`, Approval pending, all Sign-Off boxes unticked; Per-Task map from each plan's `<verify><automated>` commands. Never mark rows green from research text.
- Acceptance greps must be anchored so legends/headers cannot satisfy them; `grep -F` for literals; `python3 -B`.

### Claude's Discretion
- Phase 139 vs 140 split of the remaining a-verdict workload, batching, wave structure, and whether a runner-capability plan comes first (all decided below from measurement).

### Deferred Ideas (OUT OF SCOPE)
- Converting remaining embedded Scala in Kotlin strings to braces (last project phase).
- Kotest migration (Phase 143), comment-citation sweep (Phase 141), near-duplicate scan (Phase 142).
- Migrating Cluster 3 / b-verdict files (they are the exception list).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| FIXTURE-02b | Every Cluster-1 site migrated via the new plugin-derive mechanism; every Cluster-2/4 a-verdict site migrated into the family 137-TRIAGE names; batches committed with validation count; no original deleted while red | Re-measured workload (84 a-verdict files / 141 sites), per-file table, batching, runner gaps, per-case parity tooling below |
| FIXTURE-03 (Phase 140 only; informs 139 residue rules) | Final re-grep shows zero matches outside the named exception list | Exception-list drift analysis (new C5 file, C4 and "stays Kotlin" residue) below |
</phase_requirements>

## Summary

At git HEAD `46b65c25` there are **123 files / 266 `ScalaOracle.compile(` sites** outside `.planning` (137-TRIAGE: 127/292 including the `.planning` spike). Reconciled per file against 137-TRIAGE: 4 files left the universe entirely (ActualDeclarationKind -2, ConstructorDefault -2, JvmStaticObjectMember -2, ValueClass -20), DataClassUnapply went 2 -> 1, and one file entered (`fixture/PluginDeriveFixture.kt`, +4, Cluster 5 by the `/fixture/` path rule). Net: 289 live sites in the snapshot - 27 removed + 4 added = 266 (exact; see Measurement). **The migration workload that remains is 84 a-verdict files / 141 sites** (C1 127 sites + 3 derived-jar-mode C2 sites = 130 sites in 76 plugin files, plus 11 C4 sites in 8 tasty-emitter files); the exception list is unchanged at 35 b-files / 117 sites, plus Cluster 5 (now 4 files / 8 sites) and Cluster 6 (1 file / 3 sites).

The mechanism from Phase 138 is sound but is **not sufficient for the remaining sites**. Measured gaps in the runner (`PluginDeriveFixture.kt`): no compile-only expectation (about 100 of ~355 compiling tests assert only `success`/failure of the consumer compile, never execute anything), no kotlinc args / `jvmTarget` (7 files), no extra runtime classpath (kettle-runtime jar for 6 suspend files, kotlin-reflect for 1), no generic emitted-file presence/absence check (about 29 files assert `.tasty`/`.class` presence), no bounded warning counts/regex (3-4 files). These must land first in one runner plan (139-01) so the six migration plans that follow only add folders and delete `@Test`s.

Two systemic facts the planner must build into every migration plan: (1) **48 of the 84 target classes currently have `[E018]` failures (143 of the plugin's 146 failing cases are in target classes)** because commit `8313d887` collapsed embedded Scala indentation; the uncollapsed Scala is recoverable from `git show 0c221ed1:<path>` (parent of the sweep) and migrating to real `.scala` files turns those FAIL into PASS (allowed, recorded). (2) The measured split is **139 = runner plan + 6 migration plans (~210 fixtures, 44 files) + gate; 140 = 6 migration plans (~160 fixtures, 33 plugin files + the 2 migratable C4 files, incl. the hard suspend/arrow/interop batches) + closing gate + FIXTURE-03 re-grep**. ROADMAP's provisional "140 = closing batch + re-grep" must be corrected: Phase 140 carries ~43% of the migration fixtures, not a "closing batch".

**Primary recommendation:** Plan 139-01 extends the runner (compile-success, kotlincArgs/jvmTarget, runtime classpath tokens, generic file checks, bounded/regex warning checks, blank-output check) with runner tests; then six file-disjoint migration plans of ~35 fixtures each (three parallel per wave); every fixture carries an explicit per-fixture emit-check list taken from the original at HEAD; phase gate = full `:kettle-compiler-plugin:test` (+ `:kettle-tasty-emitter:test` once any C4 plan lands) with a case-level parity diff.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Folder-fixture contract (`setup.properties`, `*.kt`, `*.scala`, `expected.*`) | Test resources (`kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/`) | - | Data, one folder per test; no Kotlin per fixture |
| Derive + compile + run + emit checks | Test runner (`fixture/PluginDeriveFixture.kt`) | `support/KettleEmittedClasspath`, `ScalaOracle` (kettle-testkit main) | Single place that owns the derivation, observation and assertion logic |
| Plugin pipeline under test | kettle-compiler-plugin main (untouched) | kettle-consumer `DerivedJarAssembler` (derived-jar mode) | Phase is test-only; `git diff --stat <base>..HEAD -- '*/src/main/*'` must stay empty |
| Golden AST dumps / pure-Scala exec (C4) | kettle-tasty-emitter test resources (`tastyDumpFixtures/`, `scalaExecFixtures/`) | `AstDecoder`, `TastyDump` | Existing families, no new infra |
| Bytecode/inspector-only assertions that survive migration | Kotlin test classes (derive-only, no scalac) | `ClassFileFacts`, `TastyInspector` | Not expressible as folders; keep them in Kotlin WITHOUT a `ScalaOracle.compile(` call so the site disappears |

## Standard Stack

No new libraries. Everything used is already in the repo and gated by `kettle-compiler-plugin/build.gradle.kts` / `kettle-tasty-emitter/build.gradle.kts`.

### Core
| Component | Version | Purpose | Why Standard |
|-----------|---------|---------|--------------|
| `PluginDeriveFixtureRunner` / `PluginDeriveFixtureFactoryTest` | repo (Phase 138) | Dynamic-test runner for `pluginDeriveFixtures/*` folders | 49 folders PASS today; modes `new-plugin-derive`, `new-plugin-derive(derived-jar-mode)`; expects success/compile-error/crash/runtime-error; `arrowCore`; emit checks |
| `KettleEmittedClasspath.from` / `.fromFiles`, `ArrowEmittedClasspath`, `compilePlainFixtureJar` | repo | Derivation entry points the runner wraps | The originals' own entry points |
| `ScalaOracle` (kettle-testkit main) | Scala 3.9.0 (single leg, `gradle.properties`) | scalac in-process compile + `invokeObjectMethod` | Unchanged |
| JUnit Jupiter 5 `@TestFactory` | repo | Fixture discovery | Existing |
| `TastyDumpFixture` / `ScalaExecFixture` (kettle-tasty-emitter) | repo | C4 targets (`tastyDumpFixtures/` 70 folders, `scalaExecFixtures/` 8) | Existing families |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Extending the one runner | A second runner per capability | Splits discovery and duplicates emit logic; rejected |
| Forcing compile-only tests to execute an invented entry point | `expect=compile-success` | Invented execution is a stricter, different test; compile-only keeps the original contract exactly |

**Installation:** none. **Package Legitimacy Audit:** no external packages are installed or recommended; slopcheck not applicable. (Package-name provenance rule satisfied by omission.)

## Architecture Patterns

### System Architecture Diagram

```
 original @Test (string-embedded Kotlin + Scala, file at HEAD)
        |  recover uncollapsed Scala: git show 0c221ed1:<path>   (E018 files)
        v
 fixture folder  pluginDeriveFixtures/<prefix>-<name>/
   setup.properties (mode, expect, entryPoint, scalaOptions, description,
                     emit checks, [NEW keys from 139-01])
   *.kt  (1 file => KettleEmittedClasspath.from ; 2+ => fromFiles ; derived-jar => 1 file only)
   *.scala (real consumer, braces)         expected.check (/ expected.warnings)
        |
        v   PluginDeriveFixtureFactoryTest (one DynamicTest per folder)
 deriveFor():  arrowCore ? cached ArrowEmittedClasspath
             : IR_PLUGIN  -> kotlinc+Kettle registrar -> .tasty -> TastyAttributionPass
             : DERIVED_JAR-> plain kotlinc jar -> DerivedJarAssembler.assemble
        |  EmitObservation (kettleWarnings?, runtimeBacking.skipped, files?)
        v
 EmitChecks.violations()  --fail fast, before any scalac-->  report
        |
        v
 ScalaOracle.compile(*.scala, classpath=[derived, stdlib (+ NEW tokens)])
        |
   expect= success | compile-success(NEW) | compile-error | runtime-error | crash
        |
   invokeObjectMethod(entryPoint) -> toString() == expected.check
```

### Recommended Project Structure
```
kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/
  <family-prefix>-<case>/   # prefix = source test class family, e.g. defarg-, sealed-, suspend-
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/   # runner: ONLY plan 139-01 edits
.planning/phases/139-.../139-BEFORE-plugin.cases, 139-AFTER-*.cases, 139-GATE-EVIDENCE.md
```

### Pattern 1: one migrated test = 1..n folders, plus a mapping row
A test with 2+ derivations or 2+ compile outcomes becomes 2+ folders (138: 42 methods -> 48 folders, ratio 1.14). Every deleted `@Test` gets a row `old class#name -> folder(s)` in the plan SUMMARY; the gate checks it against the `.cases` diff.

### Pattern 2: derive-only remainder stays Kotlin, without the compile call
Original tests that mix a scalac consumer with `ClassReader`/`ClassFileFacts`/`TastyInspector`/`assertThrows` on the derivation are split: the consumer half becomes a fixture, the inspection half stays in the Kotlin class and drops its `ScalaOracle.compile(` use (so the file's site count falls to zero). Only where the inspection needs the consumer's own output (see "Residual" below) does a site survive.

### Pattern 3: expected values
Where the original asserted a literal (`assertEquals("hi", result)`), `expected.check` must equal that literal; run the fixture, compare the real `actual:` line with the original literal, and stop and report on mismatch (E018 originals never validated their literals after `8313d887`, so a mismatch is a finding, not something to paste over). `PLACEHOLDER`-then-paste is only for fixtures whose original had no value assertion.

### Anti-Patterns to Avoid
- **Dropping an emit-time assertion because the runner lacks the key.** Extend the runner in 139-01 or keep the assertion in a Kotlin test without a compile site; never silently drop it.
- **Executing an invented entry point for a compile-only original** (makes the fixture a different, stricter test): use `expect=compile-success`.
- **Editing the shared runner/README from a migration plan.** Only 139-01 touches `PluginDeriveFixture.kt`, `PluginDeriveEmitChecksTest.kt`, `README.md`.
- **Sharing a folder prefix across parallel plans.** Disjoint prefixes keep `files_modified` disjoint.
- **New Scala in indentation syntax inside Kotlin strings.** Real `.scala` fixture files use braces (kettle-test-authoring); no new embedded Scala is expected at all.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Per-case before/after | A new diff tool | `.planning/phases/118-classdefmapping-kt-file-split/scripts/cases.py` + `LC_ALL=C sort` + `diff`/`comm` | Proven in 138-GATE-EVIDENCE |
| Folder discovery/runner | A second `@TestFactory` | `PluginDeriveFixtureRunner.discover` | One contract |
| Parsing `expected.warnings` | New format | Existing paragraph format (+ regex lines only if 139-01 adds them) | Already tested by `PluginDeriveEmitChecksTest` |
| Recovering uncollapsed Scala | Re-typing consumers by hand | `git show 0c221ed1:<path>` (parent of `8313d887`) | Original layout is exact; hand-typing re-introduces E018 risk |
| Context-parameters flag | A hard-coded `-Xcontext-parameters` | `contextParametersFlagArgs()` (reads `kettle.kctfork.contextParametersFlag`) | Flag is conditional per Kotlin line |

## Runtime State Inventory

Not a rename/refactor/migration of runtime state: this phase moves test sources only. None -- verified: no datastore, service config, OS registration or env var embeds any renamed identifier; build artifacts (`build/test-results`) are regenerated per worktree. One stateful hazard: `~/.kettle/consumer-cache` (kettle-test-authoring) is relevant only to kettle-testkit consumer fixtures, not to this phase.

## Measurement

### Counts at HEAD `46b65c25` (excluding `.planning`)

| Cluster | Files | Sites | Verdict | Target / disposition |
|---------|------:|------:|---------|----------------------|
| C1 compiler-plugin-derived | 75 a-files (+1 C1 site inside b-file ValueClassMemberBridge) | **128** (127 in a-files + 1 in b-file ValueClassMemberBridge L194) | a (default) | `pluginDeriveFixtures`, mode `new-plugin-derive` |
| C2 a-verdict (derived-jar mode) | 1 file + 2 mixed sites | **3** (InterfaceDelegationMetadataPath L182; KReflectType L188; NothingErasure L120) | a | `pluginDeriveFixtures`, mode `new-plugin-derive(derived-jar-mode)` |
| C2 b-verdict | 11 | 25 (+1 C1 site above in the same b-file) = 26 file-level | b | exception list (stays) |
| C3 typed model | 24 | 91 | b | exception list (stays) |
| C4 pure ground truth | 8 | **11** | a (see re-verdict note) | `TastyDumpFixture(SCALA)` / `ScalaExecFixture` |
| C5 plumbing | **4** (3 + new `fixture/PluginDeriveFixture.kt`) | **8** (4 + 4) | c | exception list (add the new file) |
| C6 dead | 1 (`.planning/.../63-00-Spike.kt`) | 3 | c | exception list; excluded from the 266 |
| **Total (live, excl. C6)** | **123** | **266** | | |

- **Remaining a-verdict workload: 84 files / 141 sites** (= 127 C1 + 3 C2-a + 11 C4). b-verdict: 35 files / 117 sites (unchanged, per-file counts verified identical to 137-TRIAGE). C3: 24/91. C5: 4/8. C6: 1/3.
- Arithmetic reconciliation vs 137-TRIAGE (292): -3 C6 spike (outside live count) -2 ActualDeclarationKind -2 ConstructorDefault -2 JvmStaticObjectMember -20 ValueClass -1 DataClassUnapply +4 PluginDeriveFixture = 266. Source: `git grep -c 'ScalaOracle.compile(' HEAD -- '*.kt'` against the 137 snapshot.
- Fixture workload (heuristic from per-test compile calls): **~355 compile calls in tests across the ~74 scanned plugin files ~ 360-420 fixtures** (138 ratio 1.14 per method), plus ~6-10 `tastyDumpFixtures` for the two migratable C4 files. 49 fixtures exist today.
- **Phase 138 left two a-verdict files with a surviving site by its own disclosure** (gap 4): `DataClassUnapplyAcceptanceTest` (1 site; 4 compile-success-only methods) and `ArrowEitherAcceptanceTest` (1 site; 2 methods branching on live state). Both are in the 84; `expect=compile-success` resolves the first, the strict-measurement decision (Open Question 2) the second.

### Cluster/verdict reconciliation of the "migrated classes" the brief names
ActualDeclarationKind, ConstructorDefaultAcceptance, JvmStaticObjectMember, ValueClassAcceptance: gone (0 sites). DataClassUnapply: compile-error legs migrated (2 -> 1). ArrowEither: static legs migrated; its 1 site stays pending Open Question 2. Runtime-error proof: `runtime-error-consumer-throws` (no source site).

### Exception-list drift (137-check.sh style logic, recomputed at HEAD)
1. REQUIREMENTS names 35 b-files / 117 sites: **still exact** (every b-file count equals 137-TRIAGE). 
2. **Cluster 5 drift:** the three C5 files plus `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt` (4 sites) which the same R5 `/fixture/` path rule makes C5. The closing plan/orchestrator must name it explicitly. (`137-check.sh` now reports `live_drift_vs_snapshot=yes`, expected.)
3. **C6:** unchanged (1 file; outside the live 266).
4. **C4 re-verdict (decision needed, Open Question 1):** of the 8 C4 files only `ArrowShapeGroundTruthTest` (2 sites, AST-shape predicates on `Poly.scala`/`Outer.scala`) and `AuxConstructorGroundTruthTest` (1 site) have the "decode dotc output and assert AST shape" form that `TastyDumpFixture(SCALA)` goldens express. The other six compile a tiny reference `class Foo/Bar` as an *oracle compared against Kettle's own typed-model output or byte-level facts* (ClassPicklerTest L209 tag sequence vs `ClassPickler`; CompanionClassWriterTest L72 TASTY attribute/UUID byte search; TastyFileWriterTest L24 UUID hash; TastyHeaderVersionTest L69 header version vs emitter constant; TastyGroundTruthTest L39/L75/L93 header/section layout, `retainSections` + `JavaClassStub` accept checks; Scala3ShapeGroundTruthTest L62 class-file `TASTY` attribute placement). No existing family expresses those; they are the typed-model-comparison shape that kettle-test-authoring says stays Kotlin. Recommendation: migrate the two; re-verdict the six (6 files / 8 sites) to b and add them to the named exception list, with the orchestrator amending the REQUIREMENTS wording.
5. **Residual with compile site (Open Question 3):** tests that need a scalac consumer AND assertions on the consumer's own output or on repeated compiles cannot be folders: `RuntimeContractGroundTruthTest` (1 site; `ClassFileFacts.referencesFrom(consumerOut, ...)`), `DataClassRuntimeRoundTripTest` determinism test (byte compare of two compiles), `NothingErasureAcceptanceTest` metadata-path test (consumer refs), and the consumer-call-site tests in `SuspendClassMember`/`SuspendOverload` ground-truth tests. Expected residue: **~4-6 files / ~6-8 sites** unless 139-01 adds a consumer-bytecode-reference check (not recommended: bespoke). Plans must try the split first and report any survivor; 140 closing names the survivors in the exception list.

## Batching Decision (from measurement)

ROADMAP's provisional split ("139 bulk wave, 140 = closing batch + final re-grep") is **corrected**: 84 files / ~370-430 fixtures cannot be one phase of ~12-file plans, and the hardest batches (suspend, arrow, interop, C4, residue decisions) belong with the closing re-grep.

**Phase 139 (7 plans + gate):** 139-01 runner capabilities; migration plans 139-02..139-07 (~210 fixtures, 44 files); 139-08 phase gate (so 8 plan documents). FIXTURE-02b stays Pending.
**Phase 140 (6 plans + closing):** 140-01..140-06 (~160 fixtures, 33 plugin files + 2 C4 files); 140-07 closing gate + FIXTURE-03 re-grep + exception reconciliation; ticks FIXTURE-02b/FIXTURE-03.

Wave structure (<= 3 parallel agents, per usage-limit memory): 139 -- W1: 01; W2: 02, 03, 04; W3: 05, 06, 07; W4: 08. 140 -- W1: 01, 02, 03; W2: 04, 05, 06; W3: 07. Files are disjoint across plans (each owns its test classes and its folder prefixes); the runner/README are touched by 139-01 only (140 plans needing a missing key must stop and request it, not edit the runner).

| Plan | Files (test classes, <= 12) | Est. fixtures | Notes |
|------|------------------------------|--------------:|-------|
| 139-01 | `fixture/PluginDeriveFixture.kt`, `fixture/PluginDeriveEmitChecksTest.kt`, `pluginDeriveFixtures/README.md` (+ BEFORE baseline) | 0 (+~15 runner cases) | Runner capabilities R1-R6 below |
| 139-02 (defaults) | DefaultArgumentAcceptance (25), DefaultArgumentCollision (2), ConstructorDefaultGroundTruth (4), NamedArgument (4) | ~35 | 4 files; ConstructorDefaultGT: only the 2 consumer tests migrate (omit x2, partial copy x2), 8 derive-only ClassReader tests stay |
| 139-03 (defaults/companion/kmp) | CopyPartialApplication, CompanionFactory, CompanionFactoryRelocation, ExpectActualDefault, ActualTypeAlias, DottedSourceFileFacade, CallableReference, **AbstractMemberDefaultArgument [DIRTY, needs jvmTarget+kotlincArgs]** | ~33 | 8 files |
| 139-04 (data/enum) | DataClass, DataClassRuntimeRoundTrip, DataClassUnapply, EnumClassCase, EnumRuntimeRoundTrip, SimpleEnum, Mirror | ~35 | 7 files; compile-success heavy; residue: determinism test |
| 139-05 (sealed) | SealedHierarchy, MultiFileSealedHierarchy, NestedSealedHierarchy, NestedSubtype, SealedObjectIdentity, SealedObjectJvm17 (jvmTarget), WhenOverSealed | ~35 | 7 files; multi-.kt order (runner sorts by name) |
| 139-06 (generics) | FBound, GenericConstructorInference, GenericOverrideBoxing, GenericSignature, InheritanceAndVariance, IntersectionBoundDispatch, StdlibComparable, ReifiedTypeParameter | ~37 | 8 files; many warning-match checks |
| 139-07 (functions/types) | InnerClass, NullableType, TypeAlias, FunInterface, FunctionLiteralWithReceiver, FunctionType, MethodBody, UnsupportedFeatureSkip, TopLevelAndObject, InternalVisibility | ~35 | 10 files |
| 139-08 | gate evidence (no source files) | - | full-suite parity vs `139-BEFORE-plugin.cases` |
| 140-01 (extensions/ops) | Extension, **ExtensionAmbiguity [DIRTY]**, ExtensionRuntimeRoundTrip, OperatorOverload, ContextParameter (kotlincArgs) | ~33 | 5 files |
| 140-02 (properties/value classes) | DelegatedProperty, MutableProperty, PropertyAndAccessorRuntimeBacking, InterfaceDelegation, NestedPlainClassProperty, UnsignedArithmetic, UnsignedPrimitive, ResultValueClassRuntimeRoundTrip (kotlincArgs), ValueClassMangledMember, ValueClassMemberPosition, **ValueClassIrProbe [DIRTY]**, ValueClassMemberBridge (its 1 C1 site L194 only) | ~34 | 12 files |
| 140-03 (arrow/interop/derived-jar) | ArrowEither, ArrowExtensionFunction, ArrowIor, ArrowOption (arrowCore), KReflectRichSurface (kotlin-reflect token), KReflectType (derived-jar), NothingErasure (derived-jar), InterfaceDelegationMetadataPath (derived-jar) | ~38 | 8 files; Open Question 2 |
| 140-04 (suspend A) | SuspendClassMemberRuntimeRoundTrip (1097 lines, 19), SuspendAbiConstruction, SuspendMilestone | ~28 | kettle-runtime tokens; 17+1+3 E018 fails |
| 140-05 (suspend B) | SuspendExtensionRuntimeRoundTrip, SuspendOverloadRuntimeRoundTrip (785 lines), SuspendResultRuntimeRoundTrip | ~22 | 5+8+6 E018 fails |
| 140-06 (C4, other module) | tasty-emitter: ArrowShapeGroundTruth, AuxConstructorGroundTruth (+ decision on the other six) | ~6 TastyDump folders | Different module; needs its own BEFORE baseline |
| 140-07 | closing: full gate, FIXTURE-03 re-grep, exception reconciliation | - | only plan that ticks requirements (via orchestrator) |

Unassigned single site: `RuntimeContractGroundTruthTest` (1 site, residue candidate) -- 140-07 decides (exception list) unless a split is found.

## Per-File Table: remaining a-verdict targets (HEAD `46b65c25`)

Legend. **Sites** = `ScalaOracle.compile(` line numbers at HEAD. **E018** = failing cases of that class in 138-AFTER-plugin.cases (FAIL->PASS candidates; 0 = none). **DIRTY** = modified in the main working tree (work from HEAD in a detached worktree). Emit-time assertions of the ORIGINAL (the per-fixture check list the plan must reproduce): `W` = `kettleWarnings.isEmpty()` -> `emitChecks=no-kettle-warnings`; `S` = `runtimeBacking.skipped.isEmpty()` -> `no-runtime-backing-skips`; `files` = emitted-file presence/absence (new `expectFiles/expectNoFiles`, or `expectClassWithoutTasty`); `wm` = warning text/count assertion (`noWarningsMentioning` / `expected.warnings` / new bounded check); `co` = compile-only (`expect=compile-success`, new); `ce` = negative compile (`expect=compile-error`, usually blank `scalaOptions=` when original used `werror=false`); `re` = runtime failure (`expect=runtime-error`); `xa`/`jt` = kotlinc args / jvmTarget (new); `rt` = kettle-runtime classpath (new); `dj` = derived-jar mode (no W/files). "derive-only stays" = test needs no scalac: stays Kotlin, no site. Counts after a symbol are occurrences in the file, not fixtures. Sources: HEAD file reads, digest of assertion lines; per-test details must be re-read by the plan author from the HEAD file.

### Plan 139-02
| File | Sites | Est. fx | E018 | Original emit-time assertions / special needs |
|------|-------|--------:|-----:|------------------------------------------------|
| DefaultArgumentAcceptanceTest | L114, L144 | 25 | 3 | W+S in the shared fixture helper (L129-L140) and again in the non-trailing fixture (L293): carry on every fixture of those sources; several full-arity regression legs; no ce |
| DefaultArgumentCollisionAcceptanceTest | L61 | 2 | 0 | test 1: exactly 1 Kettle warning containing `clash`, `Clash.kt`, regex `Clash\.kt:\d+`, `[default argument; tracked as FIXTURE-01]` -> `expected.warnings` (+regex line, R5b) AND `no-runtime-backing-skips`; tests 2-3: compile+exec, no W/S asserted |
| ConstructorDefaultGroundTruthTest | L151 | 4 | 1 | only the two consumer tests (DEFARG-03 omit + full arity = 2 compiles; partial `copy` + full copy = 2 compiles); no W/S asserted in them; the 8 ClassReader/derive-only tests stay (no compile call) |
| NamedArgumentAcceptanceTest | L58 | 4 | 2 | S on the shared fixture (L52); no W |

### Plan 139-03
| File | Sites | Est. fx | E018 | Original emit-time assertions / special needs |
|------|-------|--------:|-----:|------------------------------------------------|
| CopyPartialApplicationAcceptanceTest | L72, L94 | 7 | 6 | W+S in fixture (L86-90) and again L249; leading-omit test is `ce` (rejected); the "no warning and no skip for any fixture" test (L271-283) is derive-only -> stays or becomes the W+S check on each fixture |
| CompanionFactoryAcceptanceTest | L71, L130 | 2 | 2 | W+S in both tests |
| CompanionFactoryRelocationAcceptanceTest | L93 | 8 | 6 | W+S for every one of the 8 outcomes (helper lines 113-119); prints evidence |
| ExpectActualDefaultAcceptanceTest | L71 | 8 | 1 | multi-file kmp (`common` + `jvm`, `fromFiles`); W+S (L63-65); 4 tests / 8 compile calls |
| ActualTypeAliasAcceptanceTest | L77 | 1 | 0 | kmp; W+S in test 1 only. Tests 2-3 (`Clock.class`/`Lock.class` absent; kmp vs plain tasty set equal, 2 derivations) are derive-only: stay |
| DottedSourceFileFacadeAcceptanceTest | L84 | 1 | 1 | W+S in the compile test; the `files` test (`Handlers_common$package.tasty` present, no dotted name) is derive-only: stays or becomes `expectFiles/expectNoFiles` on the same fixture |
| CallableReferenceAcceptanceTest | L75, L134 | 2 | 0 | W+S in both tests |
| AbstractMemberDefaultArgumentAcceptanceTest **DIRTY** | L92, L233 | 4 | 3 | param legs jvm 1.8 / 21 (`jt`) and `-Xjvm-default=disable` (`xa`) each W+S then exec; `assertPatchedBytecode` (ClassFileFacts: ACC_ABSTRACT/ACC_PUBLIC, INVOKESTATIC `bar$default`) is derive-only: stays; 3rd test W+S then two `assertThrows<InvocationTargetException>` -> two `re` fixtures |

### Plan 139-04
| File | Sites | Est. fx | E018 | Original emit-time assertions / special needs |
|------|-------|--------:|-----:|------------------------------------------------|
| DataClassAcceptanceTest | L38, L50 | 5 | 0 | `co` x4, `ce` x2 ("synthetic members NOT exposed", "TASTY is really read"); W first test + last; the `files` test (Point.tasty/.class/`Point$.class`) and tasty-query test (TastyInspector) are derive-only: stay |
| DataClassRuntimeRoundTripTest | L52 | 2-3 | 3 | exec + enum/`RuntimeContract.missingFrom` (derive-only); determinism test (byte-identical consumer `.class` across two compiles) cannot be a folder: **residue** |
| DataClassUnapplyAcceptanceTest | L35 | 4 | 0 | all four `co`; nested-destructuring test also `files` (`Point.tasty`, `Line.tasty`) -> closes Phase 138's disclosed gap |
| EnumClassCaseAcceptanceTest | L43, L55 | 6 | 0 | W on 2; test 3: `kettleWarnings.count{"anonymous-class body is dropped"} >= 2` (bounded count, R5) + `files` (State.tasty); "no nested case-class type" mixes `files`-absent + TastyInspector + a `ce` -> split |
| EnumRuntimeRoundTripTest | L72, L98, L125 | 2-3 | 2 | exec compare incl. `toString`; exhaustive match under -Werror; missingFrom test derive-only |
| SimpleEnumAcceptanceTest | L31, L43 | 6 | 0 | W + `compilerMessages` must not contain `UnsupportedOperationException` (pre-fix crash regression) + files(Color.tasty/.class/`Color$.class`); many `co`/`ce`; `ok.output.isBlank()` (R6); TastyInspector tests derive-only; mixed-module test W + 4 files |
| MirrorAcceptanceTest | L90 | 7 | 7 | exec; W on two derive tests (flat and nested sealed) + files(Point.tasty) |

### Plan 139-05
| File | Sites | Est. fx | E018 | Original emit-time assertions / special needs |
|------|-------|--------:|-----:|------------------------------------------------|
| SealedHierarchyAcceptanceTest | L41, L53 | 9 | 0 | W + files (Shape/Circle/Square.tasty); `co`; `ce` x5; output-blank (R6) x3; TastyInspector (derive-only); nested-subclass test `wm`: a warning containing `exhaustiveness` and `Leaf` |
| MultiFileSealedHierarchyAcceptanceTest | L37, L48 | 7 | 0 | multi-file; W; files (Shape/Circle/Square/Triangle.tasty); `ce` x4; output-blank x3; "does not depend on source file order": runner sorts `.kt` by name, so name files so the root sorts last |
| NestedSealedHierarchyAcceptanceTest | L33, L44 | 7 | 0 | W; `ce` x4; output-blank x3 |
| NestedSubtypeAcceptanceTest | L37, L49, L112, L152 | 4 | 1 | W; files: Outcome.tasty present, `Outcome$Failure/Success/Partial.tasty` absent, `Outcome$$inner(.class)` present (12 file checks); `ce` x2 |
| SealedObjectIdentityAcceptanceTest | L67 | 1 | 0 | W (ensure it is carried) |
| SealedObjectJvm17AcceptanceTest | L63 | 2 | 0 | `jt`=17 on the `from(...)` call; W |
| WhenOverSealedAcceptanceTest | L132, L147, L172, L191, L213 | 5 | 2 | W + files (Shape/Circle/Square/Describer.tasty); `ce` (missing Square) |

### Plan 139-06
| File | Sites | Est. fx | E018 | Original emit-time assertions / special needs |
|------|-------|--------:|-----:|------------------------------------------------|
| FBoundAcceptanceTest | L143, L197, L242, L306 | 4+ | 0 | 14 `wm` + 14 `files` checks: Ranked refused with located `[at FBound.kt:`, no warning mentions `Plain.`/`.Plain:`, `Plain.tasty` still emitted; `PlainMultiBound`/`Builder`/`Counter`/`Sorter`/`Labeled`/`MaxOf` not warned, their `.tasty` present, `count{"MaxOf"}` bound, S scoped to `Builder|Counter` and `MaxOf.maxOf` (`runtimeBackingSkipScope`) |
| GenericConstructorInferenceAcceptanceTest | L83 | 4 | 4 | W in shared fixture; exec |
| GenericOverrideBoxingAcceptanceTest | L87 | 1 | 0 | conditional: if any warning mentions `IntLeaf` it must be located `[at MultiLevel.kt:`; `IntLeaf.tasty` present |
| GenericSignatureAcceptanceTest | L105 | 7 | 1 | W on several; widen=`co`/exec, narrow=`ce`; reified refused: exactly 1 warning naming `nameOf`; multi-bound: W |
| InheritanceAndVarianceAcceptanceTest | L31, L43 | 9 | 0 | W (x2); 6 variance fixtures (Cov/Con/Inv widen/narrow): `co` or `ce`; TastyInspector derive-only |
| IntersectionBoundDispatchAcceptanceTest | L77, L248 | 4+2 | 0 | derive-only: no warning mentions the bound names, no skip, forwarder erasure via ClassReader (stays); "known limitation" test: two `assertThrows<InvocationTargetException>` -> two `re` fixtures |
| StdlibComparableAcceptanceTest | L63, L97, L133, L158, L187 | 5 | 1 | `wm` none of `StdlibSorting`/`sortedK`; S; the facade-statics test has `if (success)` branches over 3 compiles: dual outcome, measure real behaviour first (Open Question 2) |
| ReifiedTypeParameterAcceptanceTest | L85, L112 | 2 | 0 | reified refusal: warnings with `isInstanceOfT`+`FUTURE-01`, `classNameOfT`+`FUTURE-01`, none for `greet`; absent-from-TASTY `ce`; sibling still works |

### Plan 139-07
| File | Sites | Est. fx | E018 | Original emit-time assertions / special needs |
|------|-------|--------:|-----:|------------------------------------------------|
| InnerClassAcceptanceTest | L94, L197 | 4 | 2 | W+S (x3); omitting outer = `ce` |
| NullableTypeAcceptanceTest | L83 | 4 | 2 | S (shared fixture); non-null parameter given null -> `re` |
| TypeAliasAcceptanceTest | L79 | 4 | 2 | S shared |
| FunInterfaceAcceptanceTest | L69 | 3 | 2 | W+S |
| FunctionLiteralWithReceiverAcceptanceTest | L79 | 2 | 0 | W+S |
| FunctionTypeAcceptanceTest | L86 | 4 | 2 | W shared fixture |
| MethodBodyAcceptanceTest | L99, L114, L147, L176 | 4 | 2 | W + files (Calc.tasty); `ce` x2 (return type read, missing member) |
| UnsupportedFeatureSkipAcceptanceTest | L102 | 1 | 0 | derive-only tests (tasty total > 0 and Supported.tasty; exactly 1 located warning) stay or become checks on the same fixture; compile+exec test |
| TopLevelAndObjectAcceptanceTest | L30, L42 | ~4 | 0 | W + files (`Tops$package.tasty/.class`, TopsKt.class untouched, Solo.tasty/`Solo$.class`, Config.tasty present / `Config$.tasty` absent); `co`; `ce` x2; TastyInspector derive-only |
| InternalVisibilityAcceptanceTest | L77, L92, L177 | 5 | 1 | S; `ce` x3 (internal names absent); one run with `werror`-style flag in the helper (`expectSuccess=false` -> blank `scalaOptions`) |

### Plan 140-01
| File | Sites | Est. fx | E018 | Original emit-time assertions / special needs |
|------|-------|--------:|-----:|------------------------------------------------|
| ExtensionAcceptanceTest | L46, L58 | 6 | 0 | W + files (`Ext$package.tasty`, Box.tasty, Holder.tasty); `co`; `ce` (non-extension not dot-callable); "consumer never names ExtKt" is a source-text check (no compile: stays); TastyInspector derive-only |
| ExtensionAmbiguityAcceptanceTest **DIRTY** | L92, L104 | 3 | 0 | W + files (BoxExt/MoneyExt.tasty); `assumeTrue(currentScalaHasSip54())` x3: gate is always true on 3.9.0 (single leg), the version-arithmetic test needs no scalac (stays); output-blank (R6) + `Ambiguous` not in output; `ce` (receiver discriminates) |
| ExtensionRuntimeRoundTripTest | L73 | 5 | 0 | no W/S; one negative control `ce` (blank options) |
| OperatorOverloadAcceptanceTest | L95 | 12 | 7 | S (helper); negative control `get` has no `apply` alias = `ce` + plain still compiles |
| ContextParameterAcceptanceTest | L117 | 7 | 6 | `xa` = `contextParametersFlagArgs()`; W in class-member and contextual-extension fixtures (L250, L297); W + `Ctx$package.tasty` file in the first test (derive-only: stays); negative control `ce` |

### Plan 140-02
| File | Sites | Est. fx | E018 | Original emit-time assertions / special needs |
|------|-------|--------:|-----:|------------------------------------------------|
| DelegatedPropertyAcceptanceTest | L94 | 3 | 3 | W+S |
| MutablePropertyAcceptanceTest | L78 | 3 | 3 | S |
| PropertyAndAccessorRuntimeBackingAcceptanceTest | L82, L126, L165 | 3 | 2 | W x3; S scoped to companion forwarder ("runtime backing skipped the companion forwarder") |
| InterfaceDelegationAcceptanceTest | L99 | 4 | 1 | W+S |
| NestedPlainClassPropertyAcceptanceTest | L133 | 1 | 1 | W; ClassReader accessor/`getDoubled` tests are derive-only (stay) |
| UnsignedArithmeticAcceptanceTest | L79, L206, L264 | 3 | 2 | W+S on 2; the "naive-signed WRONG" test pins a permanent gap (exec) |
| UnsignedPrimitiveAcceptanceTest | L70 | 4 | 0 | W+S in helper; 4 `co`-like round trips |
| ResultValueClassRuntimeRoundTripTest | L88 | 4 | 1 | `xa`; assertNoSkips (S) on 3; W+S "Result receivers" |
| ValueClassMangledMemberAcceptanceTest | L83 | 1 | 0 | W+S; ClassReader mangled/plain signatures test derive-only (stays) |
| ValueClassMemberPositionAcceptanceTest | L152, L206, L261, L318, L361, L394 | 6 | 1 | S (shared evidence string); ClassReader tests derive-only; enum value-class param `co` (-Werror) |
| ValueClassIrProbeTest **DIRTY** | L744 | 1 | 0 | 14 tests, 1 compile (rest are probes/derive-only): one fixture; `files`/`wm` checks (5 `wm`) belong to the derive-only tests |
| ValueClassMemberBridgeAcceptanceTest (b-file; migrate its 1 C1 site only) | L194 (C1); L351, L380 stay | 1 | 3 (file) | W (zero diagnostics) + S for the Distance/Label fixture, exec; the 2 Duration-slice sites stay (jar-slicing setup) |

### Plan 140-03
| File | Sites | Est. fx | E018 | Original emit-time assertions / special needs |
|------|-------|--------:|-----:|------------------------------------------------|
| ArrowEitherAcceptanceTest | L54 | 2 | 0 | arrowCore; the discovery test (`emittedTasty("Either")`, no `Left`/`Right` tasty) has no compile: stays; 2 dual-outcome tests (`wm` gate on "exhaustiveness"/"open type"; `!compiled.success` branch) -> strict measured fixtures, disclosed stricter |
| ArrowExtensionFunctionAcceptanceTest | L47 | 4 | 1 | arrowCore; `ce` wrong receiver (blank options); facade-presence tests derive-only; `mapLeft(_.length)` exec -> `Either.Left(4)` |
| ArrowIorAcceptanceTest | L46 | 6 | 4 | arrowCore; missing-Both dual-outcome; variance widen/narrow = 2 fixtures; `IorNel` typealias warning (`wm`, exactly one located generic-typealias refusal) is derive-only |
| ArrowOptionAcceptanceTest | L62 | 5 | 1 | arrowCore; missing-None dual-outcome; wrong type argument `ce` |
| KReflectRichSurfaceAcceptanceTest | L86 | 2-3 | 2 | W+S; `rt`=kotlin-reflect on invoke classpath only for the present leg; absent leg = `re` containing `KotlinReflectionNotSupportedError`, plus a second entry point `light`; precondition "scalaOracle classpath carries no kotlin-reflect" stays Kotlin |
| KReflectTypeAcceptanceTest | L139, L188 (dj) | 4 | 4 | IR path: S (L133); metadata path (`dj`): `derived.skipped` empty and `runtimeBacking.skipped` empty -- the `derived.skipped` check is NOT among runner observations (check R1b) |
| NothingErasureAcceptanceTest | L120 (dj), L226 | 2-3 | 2 | metadata path: `derived.skipped`/`runtimeBacking.skipped` empty; consumer-ref + facade-fact assertions via ClassFileFacts on the consumer output: **residue** (Open Question 3); IR path: S |
| InterfaceDelegationMetadataPathAcceptanceTest | L182 (dj) | 11 | 2 | `dj`; S on the derived report; 9 `co`-like shapes; generality probe `assertThrows` -> `re`/`ce` by measurement; 2 diagnostic-only tests (no compile) stay |

### Plans 140-04 / 140-05 (suspend family; kettle-runtime tokens; uncollapse via `0c221ed1`)
| File | Sites | Est. fx | E018 | Original emit-time assertions / special needs |
|------|-------|--------:|-----:|------------------------------------------------|
| SuspendClassMemberRuntimeRoundTripTest (1097 lines) | L174, L480, L1070 | 19 | 17 | `rt`; S (10 occurrences incl. `runtimeBacking.verified` key set test = derive-only); ground-truth descriptor test mixes ClassReader on derived classes with consumer call-site refs -> residue candidate; value-class refusal test: exactly 1 warning naming `lengthPlusOneSuspend` + skips + `ce` leg |
| SuspendAbiConstructionAcceptanceTest | L126, L278, L341 | 6 | 1 | `rt`, `xa` (context params); W+S; scenario 1: exactly one warning naming `greetDefault` + `ce` (options empty); scenario 3: exactly one warning naming `addMeter`, S, `ce` |
| SuspendMilestoneAcceptanceTest | L97 | 3 | 3 | `rt`; S; files (StockLedger.tasty, LoadingDock.tasty, one facade); no-kotlinx-coroutines URLClassLoader test is derive-only; cross-thread resume failure surfaces as failed Future (exec result string) |
| SuspendExtensionRuntimeRoundTripTest | L126 | 6-7 | 5 | `rt`, `xa`; S; SC1 descriptor ClassReader test derive-only; value-class receiver: 2 warnings (`plusOne:`, `plusOneSuspend:`), S; consumer-missing-suspend `ce` |
| SuspendOverloadRuntimeRoundTripTest (785 lines) | L154 | 9 | 8 | `rt`; S x6; facade file lookup (`$package.tasty`); front-end comparison test uses KClassDecl (derive-only); "consumer call sites target two distinct real host methods" and "edge case" read consumer output: residue candidates |
| SuspendResultRuntimeRoundTripTest | L93 | 6 | 6 | `rt`; S; SC1-3 sync/async exec strings |

### Plan 140-06 (kettle-tasty-emitter, C4)
| File | Sites | Disposition |
|------|-------|-------------|
| ArrowShapeGroundTruthTest | L152, L161 | migrate: `tastyDumpFixtures/` goldens for `Poly.scala` (two tasty entries: `Poly.tasty`, `Poly$package.tasty`) and `Outer.scala`/`User.scala` |
| AuxConstructorGroundTruthTest | L67 | migrate: `tastyDumpFixtures/` (aux constructor vs ordinary method delta; defaulted case class `HASDEFAULT`) |
| ClassPicklerTest L209, CompanionClassWriterTest L72 **DIRTY**, TastyFileWriterTest L24, TastyHeaderVersionTest L69, TastyGroundTruthTest L39/L75/L93, Scala3ShapeGroundTruthTest L62 | 8 sites | recommend b re-verdict (reference oracle compared to Kettle output / byte-level facts); if the user insists on `a`, each needs a new tasty-header/byte check key in `TastyDumpFixture`, which contradicts "no new infra" |

## Runner Capabilities Needed (first plan 139-01)

Measured against `PluginDeriveFixture.kt` (448 lines) and the 84 targets. Each item lists who needs it.

| # | Capability | Needed by | Proposed key |
|---|------------|-----------|--------------|
| R1 | Compile-only expectation (entry point optional) | ~100 tests: DataClass(Unapply), sealed/enum/extension/variance families | `expect=compile-success` (entryPoint not required, like compile-error) |
| R1b | Derived-jar observation of `DerivedJar.skipped` (KReflectType, NothingErasure assert it empty) | 3 derived-jar files | extend `EmitObservation` for derived-jar mode with a `derivedSkips` list and a token `no-derived-skips` |
| R2 | kotlinc args and jvmTarget on the derivation | AbstractMember (jt, xa), SealedObjectJvm17 (jt), ContextParameter, ResultValueClass, SuspendAbi, SuspendExtension (xa) | `kotlincArgs=` (space list; allow the token `@context-parameters` resolving through `contextParametersFlagArgs()`), `jvmTarget=`; single-file `from(...)` accepts them, `fromFiles` does not today |
| R3 | Extra consumer classpath for compile and invoke | 6 suspend files (kettle-runtime jar + `kettle.runtime.derivedStdlibJar`), KReflectRichSurface (kotlin-reflect on invoke only) | `consumerClasspath=kettle-runtime,kettle-runtime-derived-stdlib` ; `invokeClasspath=+kotlin-reflect` (named tokens, fail fast on unknown) |
| R4 | Generic emitted-file checks | ~29 files (`.tasty`/`.class` present or absent; exact ones like `Outcome$Failure.tasty` absent) | `expectFiles=a,b` / `expectNoFiles=c,d` (IR-plugin and arrowCore; fail loudly in derived-jar mode); supersedes `expectClassWithoutTasty` use |
| R5 | Bounded warning count | EnumClassCase (`>= 2`), FBound (`count`), others | `expectWarningCount=<text>:<min>[:<max>]` |
| R5b | Regex line in `expected.warnings` | DefaultArgumentCollision (`Clash\.kt:\d+`) | lines prefixed `re:` match as regex; plain lines stay substrings |
| R6 | Scalac consumer output blank on success | SealedHierarchy, MultiFile, NestedSealed, SimpleEnum, ExtensionAmbiguity (`ok.output.isBlank()`) | `expectConsumerOutputBlank=true` (additionally `Ambiguous`-absent checks can use `compile-success` + this) |
| R7 | None needed | multiple entry points / multi-compile tests | split into folders (138 precedent); runner stays 1 derivation + 1 consumer |

Each new key: unknown keys already fail fast; add cases to `PluginDeriveEmitChecksTest` (positive, negative control through the real runner, mode restrictions). Update `README.md`. 139-01 changes no production code. Note the runner sorts `.kt` files by name and routes 1 file -> `from`, 2+ -> `fromFiles` (KMP auto-detect); originals using `from(tmp, a to .., b to ..)` multi-source need verification that `fromFiles` yields the same outcome (MultiFileSealedHierarchy, RuntimeContract-style fixtures).

## Common Pitfalls

### Pitfall 1: E018-collapsed Scala is not valid input
**What goes wrong:** 48 target classes embed Scala whose indentation was collapsed into one line by `8313d887` (`def run: String =     val l = ...`); copying it into `.scala` reproduces the failure.
**How to avoid:** take the consumer from `git show 0c221ed1:<path>` (all 47 affected target files exist there with 0 collapsed lines), diff against HEAD for any later edit, write braces-style real files; verify `expected.check` equals the original literal.
**Warning signs:** `[E018]` in fixture diagnostics; a fixture passing with a different result than the original literal.

### Pitfall 2: Dropping emit-time assertions (Phase 138 lesson)
**How to avoid:** per fixture, a check list from the original (table above is a start; the plan author re-reads each test); acceptance criterion greps `setup.properties` for each required key; a fixture whose original asserted W/S must contain `emitChecks=...`.

### Pitfall 3: Derived-jar mode silently weaker
`no-kettle-warnings`, `expectClassWithoutTasty`, `expectFiles` fail loudly there. For the 3 derived-jar files assert only what the original asserted on `derived.report`.

### Pitfall 4: Dirty files in the main tree
Dirty targets: AbstractMemberDefaultArgumentAcceptanceTest, ExtensionAmbiguityAcceptanceTest, ValueClassIrProbeTest, CompanionClassWriterTest (plus support files `ArrowSourceFixture.kt`, `KModuleNormalizer.kt`, and testkit main `ScalaOracle.kt`, `ConsumerJarOracle.kt`, `ClassFileFacts.kt`, `ScalaVersion*.kt`). The IDE edits there are unreviewed and may differ from HEAD; plans must say: create the worktree from HEAD, patch against HEAD, commit via a temporary index and explicit paths, never copy the dirty file over, never `git checkout` it.

### Pitfall 5: Deleting a shared helper still used
After removing `@Test`s a class keeps `companion` fixtures and helpers used by derive-only survivors; remove only now-dead helpers (compile helpers, `kotlinStdlibJar`) and verify the file still compiles (`:kettle-compiler-plugin:compileTestKotlin`). Grep each removed helper before deleting.

### Pitfall 6: Parity script blind to renamed dynamic tests
Fixture cases appear as `dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest#<folder> -- <description>`. Parity is by mapping row, not by name equality; the gate verifies (a) every removed BEFORE line is in the plan's mapping table, (b) every added line is PASS, (c) no other line changed except recorded FAIL->PASS.

### Pitfall 7: Shared runner/README edits from parallel plans
Only 139-01 edits them; others must request keys via a new plan.

### Pitfall 8: Per-run cost
A new-plugin-derive fixture costs hundreds of ms plus scalac ~1-2 s; `arrowCore=true` fixtures share one cached ~40 s derivation. Net suite time is roughly neutral (migrated tests did the same work). `@Timeout(20 min)` on the factory covers the factory method, not each dynamic test.

## Code Examples

### compile-success fixture (new key, R1)
```properties
# setup.properties
mode=new-plugin-derive
expect=compile-success
scalaOptions=-Werror
emitChecks=no-kettle-warnings,no-runtime-backing-skips
expectFiles=kettle/sample/Point.tasty,kettle/sample/Line.tasty
description=Nested destructuring of the emitted data classes compiles under -Werror
```
(Keys other than `expect=compile-success` and `expectFiles` exist today; names of new keys are proposals for plan 139-01 to finalise.)

### Per-case parity gate (single module, from the Phase 138 method)
```bash
# in the plan's detached worktree, after the fixture + @Test removals
./gradlew :kettle-compiler-plugin:test --continue --rerun-tasks --console=plain
python3 -I .planning/phases/118-classdefmapping-kt-file-split/scripts/cases.py kettle-compiler-plugin \
  | LC_ALL=C sort > .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases
diff .planning/phases/139-fixture-02b-bulk-migration-wave/139-BEFORE-plugin.cases \
     .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases
```
Source: 138-05-PLAN.md / 138-GATE-EVIDENCE.md (wall clock 887 s for plugin + testkit).

### Quick per-plan loop (class-restricted)
```bash
./gradlew :kettle-compiler-plugin:test \
  --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' \
  --tests 'dev.kettle.plugin.<TouchedClass>' --console=plain
```
then render cases and diff only lines whose class is in the plan's class set plus the factory class.

## Build-module closure and gating commands

- Modules containing `ScalaOracle.compile(` at HEAD: kettle-compiler-plugin (78 files), kettle-tasty-emitter (36), kettle-testkit (8), kettle-gradle-plugin (1). Migration targets live only in **kettle-compiler-plugin** (76 a-files, plus 1 site in the b-file ValueClassMemberBridge) and **kettle-tasty-emitter** (C4, 140-06).
- `kettle-compiler-plugin` test deps (`build.gradle.kts` L93-106): kettle-testkit, kettle-metadata-frontend, kettle-runtime, kettle-consumer. `kettle-tasty-emitter` test deps: kettle-testkit, kettle-mapper, kettle-metadata-frontend, kettle-consumer. kettle-testkit main (ScalaOracle, ConsumerJarOracle, ClassFileFacts) is not edited by this phase, so kettle-testkit is not in the gate closure for 139; the two modules above are. (Phase 143 later edits testkit; not here.)
- **Phase 139 gate:** `:kettle-compiler-plugin:test` full run, BEFORE = `139-BEFORE-plugin.cases` captured by 139-01 in a detached worktree at its base (identical to `138-AFTER-plugin.cases` today: `git diff --stat c4cd5080 HEAD -- kettle-compiler-plugin kettle-tasty-emitter kettle-testkit kettle-consumer kettle-mapper` is empty -- re-capture anyway if other phases have landed test changes by then). Expected final plugin numbers if every target class converts: FAIL 146 -> ~3 (only the ValueClassMemberBridge Duration cases remain) plus any residue; recorded as FAIL->PASS.
- **Phase 140 gate:** same plus `:kettle-tasty-emitter:test` with a new `140-BEFORE-emitter.cases` (the existing `129-emitter-baseline.cases` is stale).
- No `-PscalaTestVersion` leg. Gradle only in detached worktrees under the scratchpad/worktree area, removed with `git worktree remove --force --force`.
- Always `--continue`: pre-existing failures stop a blanket gate early (kettle-test-authoring "Blanket gates that stop early").

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Embedded Scala in Kotlin triple-quoted strings | Real `.scala` files in folders + `setup.properties` | Phase 138 | Fixes the E018 family incidentally |
| Hand-written warnings/skips assertions after derivation | Opt-in emit checks in `setup.properties` / `expected.warnings` | Phase 138-06 | Coverage parity; extended by 139-01 |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Fixture counts (~360-420 plugin, ~6-10 C4) are heuristic from per-test compile-call counts and the 1.14 ratio of 138 | Measurement | Plan sizes drift +-15%; mitigated by re-counting at plan time |
| A2 | The `compile-only` count (~100-122) is a regex heuristic (tests with no `run`/`invokeObjectMethod`), not exact | Runner Capabilities | R1 still needed; magnitude only |
| A3 | Six C4 files are better re-verdicted to b than forced into `TastyDumpFixture` | Drift item 4 | If the user wants `a`, 140-06 grows and needs new tasty-byte check keys |
| A4 | Residue files (RuntimeContractGroundTruth, DataClassRuntimeRoundTrip determinism, NothingErasure, two Suspend ground-truth tests) cannot be folders | Drift item 5 | Could shrink if a split avoids the compile call |
| A5 | `fromFiles` and `from(tmp, a to .., b to ..)` behave identically for multi-source originals | Runner Capabilities | A migrated multi-file fixture could differ from its original; plan must verify on the first multi-file fixture |
| A6 | `0c221ed1` holds the uncollapsed Scala for every affected target file with no later semantic edit | Pitfall 1 | Verified for the 47 files by a grep for collapsed lines (0 at `0c221ed1`); later semantic edits would show in a `git diff 0c221ed1 HEAD -- <file>` that the plan author must read |
| A7 | Gradle wall-clock for the full plugin run is ~10-14 min (138 measured 887 s for plugin + testkit) | Gate | Plan timeouts |

## Open Questions

1. **C4 scope (decision for the user/orchestrator).**
   - Known: only ArrowShape (2 sites) and AuxConstructor (1 site) fit `TastyDumpFixture(SCALA)`; six files (8 sites) compare dotc output with Kettle's emitted bytes/typed model.
   - Unclear: whether the REQUIREMENTS exception list may grow by 6 files / 8 sites.
   - Recommendation: re-verdict the six to b, migrate the two; orchestrator amends the REQUIREMENTS correction.
2. **Dual-outcome originals (Arrow* x4, StdlibComparable facade test).** Their assertions accept either of two outcomes (`if (refusedToSeal) return` / `if (!compiled.success) assert warnings`). A static `expect=` cannot express that. Recommendation: measure the real current outcome once, pin it strictly (disclosed stricter, as 138 did for 5 fixtures); record in the SUMMARY.
3. **Residue sites.** Expected ~4-6 files / ~6-8 sites that must keep `ScalaOracle.compile(` (consumer-output bytecode assertions, repeated-compile determinism). Recommendation: plans try the split; 140-07 names survivors as an additional disclosed exception group; the orchestrator updates REQUIREMENTS wording. No bespoke consumer-bytecode runner key.
4. **ValueClassMemberBridge L194 (C1 site in a b-file).** Recommend migrating that one site (it is a pure IR-plugin C1 site) while the file stays in the exception list for its two jar-slicing sites; alternative is to leave it and disclose.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK | Gradle worktree runs | yes | OpenJDK 21.0.10 | - |
| python3 | `cases.py`, helpers (`python3 -B` / `-I`) | yes | 3.13.1 | - |
| git (worktrees, temp index) | all plans | yes | 2.47.0 | - |
| Gradle (`./gradlew`) | gates | wrapper present; NOT run in the main tree by rule | - | detached worktree only |
| Network / Maven cache | first Gradle run in a fresh worktree | not probed (no Gradle run in this research) | - | executors verify; dependency cache is shared in `~/.gradle` |

**Missing dependencies with no fallback:** none identified. No Gradle probe was run (constraint 4).

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 5 (`@TestFactory` dynamic tests for fixtures) on Gradle; Scala 3.9.0 single leg |
| Config file | `kettle-compiler-plugin/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts`, `gradle.properties` |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.fixture.*' --console=plain` (in a detached worktree) |
| Full suite command | `./gradlew :kettle-compiler-plugin:test --continue --rerun-tasks --console=plain` (+ `:kettle-tasty-emitter:test` in 140) |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| FIXTURE-02b | each migrated site has a PASS folder fixture; original `@Test` removed | integration | quick command above + case parity diff | folders created per plan |
| FIXTURE-02b | emit-time assertions restored per fixture | integration | `grep -F` anchored checks on `setup.properties` (`^emitChecks=`) per fixture + runner negative controls | Wave 0: new runner cases |
| FIXTURE-02b | E018 FAIL -> PASS recorded, no other outcome change | regression | `diff 139-BEFORE-plugin.cases 139-AFTER-plugin.cases` classified in GATE-EVIDENCE | 139-01 captures BEFORE |
| FIXTURE-03 (140) | zero `ScalaOracle.compile(` outside the named exception list | grep | `git grep -F 'ScalaOracle.compile(' -- '*.kt'` filtered against the exception list file | 140-07 |

### Sampling Rate
- **Per task commit:** class-restricted run (factory + touched classes) in the plan's worktree.
- **Per wave merge:** the same, run on each merged plan's classes.
- **Phase gate:** full plugin suite green except the frozen failing set; parity diff classified; `git diff --stat <base>..HEAD -- '*/src/main/*'` empty.

### Wave 0 Gaps
- [ ] `139-BEFORE-plugin.cases` (capture at 139-01 base; for 140 recapture; plus `140-BEFORE-emitter.cases`)
- [ ] Runner cases in `PluginDeriveEmitChecksTest` for every new key (R1-R6) with negative controls
- [ ] A reusable parity helper (plain `diff`/`comm` is sufficient; no new tool)
- [ ] `{phase}-VALIDATION.md` per phase at plan time (draft, unticked)

## Security Domain

`security_enforcement` is not set in `.planning/config.json` (treated as enabled). The phase changes test sources and test resources only, no production code, no network input, no secrets, no deserialisation of untrusted data.

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | - |
| V3 Session Management | no | - |
| V4 Access Control | no | - |
| V5 Input Validation | marginal | runner already fails fast on unknown keys/tokens; new keys must do the same |
| V6 Cryptography | no | - |

### Known Threat Patterns
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Path traversal in `expectFiles`/classpath tokens | Tampering | tokens resolve to fixed known jars; file checks compare relative names only, never open arbitrary paths |
| Vacuous pass (check cannot observe the channel) | Repudiation | fail loudly in derived-jar mode (existing behaviour) |

## Sources

### Primary (HIGH confidence, read in this session)
- `/Users/bartlomiejkozak/IdeaProjects/kettle` at HEAD `46b65c25`: `git grep` counts; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt`; `pluginDeriveFixtures/README.md`; all 84 target files (HEAD) -- assertion digests; `support/KettleEmittedClasspath.kt`, `KettleCompilation.kt`
- `.planning/phases/137-*/137-TRIAGE.md` (T/S/V/M rows), `137-check.sh`, `137-HANDREAD.tsv`; `138-GATE-EVIDENCE.md`, `138-06-SUMMARY.md`, `138-AFTER-plugin.cases` (E018 fail set); `.planning/REQUIREMENTS.md` FIXTURE-0x; `.planning/ROADMAP.md` Phases 139/140
- `.claude/skills/kettle-test-authoring/SKILL.md`
- git history: `8313d887` (idiom sweep that collapsed embedded Scala), parent `0c221ed1`

### Secondary (MEDIUM)
- Heuristic scripts (scratchpad `methods.py`, `calls.py`, `digest.py`): per-test compile-call and assertion-kind counts

### Tertiary (LOW)
- none

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH -- nothing new; all components read in source
- Counts/clusters/exception drift: HIGH -- measured at HEAD against the 137 snapshot, arithmetic reconciled
- Runner gaps: HIGH on existence (read from source), MEDIUM on magnitudes (heuristic)
- Batching/fixture counts: MEDIUM
- Residue list: MEDIUM (needs plan-time per-test reading)

**Research date:** 2026-11-10
**Valid until:** until a commit changes any of the 84 target files or the runner (counts); otherwise 30 days
