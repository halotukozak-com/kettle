# Slice and conflict map (Phase 185-03)

Basis: origin/main bea0ddf0b (2026-11-15, `git fetch` at execution time). Sizes re-measured with `.planning/tools/code_metrics.py` on a clean detached worktree of that commit; this supersedes the earlier map made at e9af640e2 and METRICS.md (a695335b3). Versus METRICS.md only these moved: Scala3TreePickler.kt 1774 to 1779 (PR #52 added ByteRope.kt, 32 lines, and touched the pickler) and buildSrc gained KettleScalafmt.kt (149 lines, no function above 40); the counts are still 13 files above 500 lines and 70 functions above 40 lines (182 tracked non-test files, 30,945 lines).

185-02 (IDE inspection) was not run and nothing here depends on it: no row is joined with `185-inspection.tsv`.

## Open pull requests (`gh pr list --state open`, files from `gh pr view --json files`)

Four are open now. #40, #48, #52, #55, #59 and #61 are MERGED, so the blockers that plans 186-188 still name for them are stale; #66 (metrics script) is CLOSED, the script lives in `.planning/tools` on the planning branch.

| PR | branch | files | census files it touches |
|---|---|---|---|
| #72 | chore/remove-blanket-gate | 3 | none |
| #64 | feat/known-gap-guard | 7 | none (ci.yml and two Deep tests: DeepRuntimeBackingSpecTest, DeepTreePicklerTest) |
| #58 | ci/external-launcher-tests | 19 | none (kettle-gradle-plugin/build.gradle.kts and spike tests; KettleConsumerGradlePlugin.kt is not touched) |
| #42 (draft, Phase 151-36) | feat/151-36-reified-class-variant | 94 (`git diff --name-only origin/main...origin/feat/151-36-reified-class-variant` gives the same set); its merge-base 2b87cad43 is behind main | 10 census files: IrModuleExtractor, FunctionMapping, MetadataMemberExtractor, KotlinDecls, Scala3Tree, ModuleFacadeRuntimeBacking, RuntimeBackingSidecarFormat, RuntimeBackingSpec, RuntimeBackingSpecBuilders, Scala3TreePickler |

## Phase 151 plans not yet executed (no SUMMARY): 151-36 (= PR #42), 151-37, 151-38, 151-39, 151-60..64

Plans 151-60..64 are gated on #42 being merged (151-60 says so explicitly) and chain 60 to 61 to 62 to 63 to 64 (waves 24 to 28). Their `files_modified` intersect the census like this (directory entries in a plan count as every file below them):

| plan | engine/main files in the census |
|---|---|
| 151-60 | FunctionMapping.kt, ValueClassMemberBridgeRuntimeBacking.kt, RuntimeBackingSpec.kt, RuntimeBackingSpecBuilders.kt, RuntimeBackingSpecCodec.kt |
| 151-61 | the same five files |
| 151-62 | FunctionMapping.kt, ValueClassErasureBridgeRuntimeBacking.kt, ValueClassMemberBridgeRuntimeBacking.kt, RuntimeBackingSpec.kt; test dir kettle-mapper/src/test (declared as a directory) |
| 151-63 | Scala3Tree.kt, Scala3TreePickler.kt, CompanionSynthesis.kt (lines ~280-310 of `mapValueClassCompanion`, 261-323); test dirs kettle-model, kettle-tasty-emitter/src/test/.../emitter/ and kettle-mapper/src/test (declared as directories; the plan names no concrete test, so real overlap with 186 test edits is unknown) |
| 151-64 | RuntimeBackingPass.kt (rewords one stale comment only), UnsupportedFeature.kt |

151-37 touches UnsupportedFeature.kt and docs (no census file). 151-38 (optional, context-function DSL) lists FunctionMapping.kt and Scala3TypeMapping.kt under the stale `dev/kettle` package path; if it is ever executed it conflicts with FunctionMapping.kt too. 151-39 is docs only.

## Rule used for the status column
- `waits for #N`: the open PR changes the file (`gh pr view --json files`). `waits for 151-NN (planned)`: a not-yet-executed Phase 151 plan lists the file; this wait is longer than the PR wait because it ends only when the 60-64 chain closes. Both apply to engine and model files; build scripts, consumer, gradle-plugin and testkit files are not engine files and no PR or plan touches them.
- `startable now`: no open PR and no 151 plan lists the file. A recheck of `gh pr list --state open` is still required at the start of each plan.

## File-by-file table (every file above 500 lines or with a function above 40 lines; 45 files)

Slice = the plan that owns it in 186/187/188 (`unassigned` = functions only, in no plan's file list). 30 rows are startable now, 13 wait (whole file), 1 is startable for one function only, 1 is deferred.

| file | lines | funs > 40 (length) | slice | open PR | 151 plans 60-64 | status |
| --- | --- | --- | --- | --- | --- | --- |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/Scala3TreePickler.kt | 1779 (>500) | defDef 97;pickleClass 60;primaryConstructor 42;classLevelTypeParam 41 | 188-01 | #42 | 63 | waits for #42; waits for 151-63 (planned) |
| kettle-testkit/build.gradle.kts | 1384 (>500) | registerRealKotlincSkewBuild 75 | 186-02 | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt | 1367 (>500) | allFor 403;facadeForwarders 315;buildDefaultForwarder 85 | 188-06 | #42 | 60,61 | waits for #42; waits for 151-60/61 (planned) |
| kettle-model/src/main/kotlin/halotukozak/kettle/model/scala3/Scala3Tree.kt | 1050 (>500) | invoke 49 | 188-05 | #42 | 63 | waits for #42; waits for 151-63 (planned) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt | 971 (>500) | apply 419;getterSourcedSuperInit 159 | 188-06 | #42 | - | waits for #42 |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt | 750 (>500) | erasePrimarySignature 112;synthesizeDefaultOverloads 88;toScala3 87;mapErased 52;buildPrimaryDefDef 47;toScala3 44;refuseUnsupportedShapes 43 | 188-03 | #42 | 60,61,62 | waits for #42; waits for 151-60/61/62 (planned) |
| kettle-compiler-plugin/src/main/kotlin/halotukozak/kettle/plugin/ir/IrModuleExtractor.kt | 733 (>500) | extractFile 54;extractFunction 52 | 188-03 | #42 | - | waits for #42 |
| kettle-model/src/main/kotlin/halotukozak/kettle/model/intermediate/KotlinDecls.kt | 699 (>500) | - | 188-05 | #42 | - | waits for #42 |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt | 646 (>500) | parse 396;render 204 | 188-06 | - | 60,61 | waits for 151-60/61 (planned) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/CaseClassRuntimeBacking.kt | 592 (>500) | moduleClass 209;apply 123 | 188-02 | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpec.kt | 583 (>500) | - | 188-06 | #42 | 60,61,62 | waits for #42; waits for 151-60/61/62 (planned) |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataClassExtractor.kt | 569 (>500) | - | 188-03 | - | - | startable now |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataTypeMapperImpl.kt | 514 (>500) | - | 188-03 | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ClassFileEditor.kt | 500 | moduleClass 146 | 188-02 | - | - | startable now |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ClassDefMapping.kt | 499 | mapClassDef 111 | 188-03 | - | - | startable now |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/NestedClassRouting.kt | 499 | mapObjectDef 64;buildCompanionObjectDef 45;promoteOuterTypeParams 43 | unassigned | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingPass.kt | 495 | run 84;applyModuleFacade 52 | 188-04 | - | 64 | 151-64 only rewords one comment here; still deferred (classfile/asm blocker, not verifiable here) |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ModuleMapping.kt | 443 | mergeCrossFileToplevelCollisions 197;resolveNameCollision 112;relocateCompanionNamedFactories 104;toScala3 49 | 188-03 | - | - | startable now |
| kettle-compiler-plugin/build.gradle.kts | 433 | registerKotlinLineTestTask 120;configureKettlePluginTest 49 | 186-02 | - | - | startable now |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/CompanionSynthesis.kt | 420 | mapEnumDecls 87;mapValueClassCompanion 63 | 188-03 | - | 63 | startable now for mapEnumDecls only (lines 95-181; 151-63 edits mapValueClassCompanion, lines 261-323); rest waits for 151-63 (planned) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/DirectBoxBridgeRuntimeBacking.kt | 401 | emitBody 77 | unassigned | - | - | startable now |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataModuleExtractor.kt | 380 | extract 202;processEntries 153;localAliasesOf 48 | 188-03 | - | - | startable now |
| buildSrc/src/main/kotlin/KettleKtlint.kt | 331 | registerKtlintTasks 57 | unassigned | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt | 262 | parseForwarder 62;forwarderLine 57 | unassigned | #42 | - | waits for #42 |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt | 260 | apply 136 | 188-02 | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt | 249 | emitBody 88;apply 41 | unassigned | - | - | startable now |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataMemberExtractor.kt | 245 | extractFunction 62;extractProperty 52 | unassigned | #42 | - | waits for #42 |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/EnumRuntimeBacking.kt | 238 | moduleClass 92;apply 51 | 188-02 | - | - | startable now |
| kettle-consumer/src/main/kotlin/halotukozak/kettle/consumer/DerivedJarAssembler.kt | 209 | assembleFromModule 70 | unassigned | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBacking.kt | 198 | apply 43 | unassigned | - | 62 | waits for 151-62 (planned) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ValueClassMemberBridgeRuntimeBacking.kt | 186 | resolve 61 | unassigned | - | 60,61,62 | waits for 151-60/61/62 (planned) |
| buildSrc/src/main/kotlin/KettleGradleHelpers.kt | 178 | registerPurityGate 48 | 186-02 | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/OperatorAliasRuntimeBacking.kt | 176 | emitBody 56 | unassigned | - | - | startable now |
| kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/ClassFileFacts.kt | 172 | read 57 | unassigned | - | - | startable now |
| kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/ScalaOracle.kt | 172 | compile 80 | unassigned | - | - | startable now |
| kettle-gradle-plugin/src/main/kotlin/halotukozak/kettle/gradle/KettleConsumerGradlePlugin.kt | 148 | apply 80 | unassigned | - | - | startable now |
| kettle-consumer-support/src/main/kotlin/halotukozak/kettle/consumer/support/KettleDoctorReport.kt | 145 | classify 68 | unassigned | - | - | startable now |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/InheritedPropertyNames.kt | 143 | of 53 | unassigned | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/SuspendRuntimeBacking.kt | 135 | resolve 48 | unassigned | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/asm/ClassReader.kt | 134 | visit 45 | unassigned | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/TastyAttributionPass.kt | 134 | run 52 | unassigned | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/Scala3TastyEmitter.kt | 129 | writeTo 63 | unassigned | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/CompanionClassWriter.kt | 123 | addTastyAttributes 69 | unassigned | - | - | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/ClassPickler.kt | 123 | pickle 63 | unassigned | - | - | startable now |
| kettle-consumer/src/main/kotlin/halotukozak/kettle/consumer/MultiReleaseJarSupport.kt | 98 | patchVersionedCopies 42 | unassigned | - | - | startable now |

## Result per slice

| slice | files | startable now | waits |
|---|---|---|---|
| 188-01 | Scala3TreePickler.kt | none | #42, then 151-63 (privateWithin in the pickler); 1779 lines, four functions above 40: defDef 97, pickleClass 60, primaryConstructor 42, classLevelTypeParam 41 |
| 188-02 | CaseClassRuntimeBacking, ClassFileEditor, PlainAccessorRuntimeBacking, EnumRuntimeBacking | all four (no PR and no 151 plan lists them) | none |
| 188-03 | MetadataClassExtractor, MetadataModuleExtractor, MetadataTypeMapperImpl, ClassDefMapping, ModuleMapping; CompanionSynthesis.mapEnumDecls only | those six | FunctionMapping.kt (#42, then 151-60/61/62), IrModuleExtractor.kt (#42), the rest of CompanionSynthesis (151-63) |
| 188-04 | RuntimeBackingPass.kt | no (deferred: classfile/asm blocker; ROADMAP names it but no issue number; I could not verify its state) | 151-64 touches one comment only |
| 188-05 | Scala3Tree.kt, KotlinDecls.kt | none | #42 for both, plus 151-63 for Scala3Tree.kt (#40 and #48 are merged) |
| 188-06 | RuntimeBackingSpecBuilders, ModuleFacadeRuntimeBacking, RuntimeBackingSpecCodec, RuntimeBackingSpec | none | #42; RuntimeBackingSpec/Builders/Codec also 151-60/61(/62); ModuleFacadeRuntimeBacking only #42, so it is the first of the four to unblock; RuntimeBackingSpecCodec is touched by no open PR but is listed by 151-60 and 151-61 |
| 186-01 | test files with `jvmOwnerIsStatic = ` (62 sites in 12 files, 28 `= true`) | all but FunctionMapping.kt (2 sites, #42 and 151-60/61/62) | emitter and mapper test dirs are declared directory-wide by 151-62/63, recheck at the start |
| 186-02 | ClassLoading.kt, ScalaOracle.kt, 3 testkit tests, 2 build.gradle.kts, KettleGradleHelpers.kt | all | emitter tests (ClassFileEditorTest, ModuleFacadeRuntimeBackingTest, InMemoryClassLoader) sit under the 151-63 declared test directory |
| unassigned | consumer/DerivedJarAssembler, MultiReleaseJarSupport, KettleDoctorReport, KettleConsumerGradlePlugin, ClassFileFacts, ScalaOracle (function 80), KettleKtlint, ClassPickler, TastyAttributionPass, Scala3TastyEmitter, ClassReader, CompanionClassWriter, SuspendRuntimeBacking, DirectBoxBridge, OperatorAlias, InheritedPropertyNames, NestedClassRouting (499 lines) and others | startable now | MetadataMemberExtractor (#42), RuntimeBackingSidecarFormat (#42), ValueClassMemberBridgeRuntimeBacking (151-60/61/62), ValueClassErasureBridgeRuntimeBacking (151-62) |

(DefaultForwarderRuntimeBacking.kt is touched by neither an open PR nor a 151-60..64 plan, so it is startable now; the old map's "waits for #40" is gone because #40 merged.)

## Scope changes proposed for plans 186-188 (recorded here only; the plans are NOT edited)

Common: every `blockers:` list that names #40, #48 or #52 is stale; only #42 is open. Replace them with "#42 merged" plus, where listed below, the 151-60..64 chain. Plan 188-01's other blocker ("code_metrics.py (PR #66) merged or on the branch") is met on the planning branch; #66 itself is CLOSED.

- 188-01: blockers become "#42 merged and 151-63 closed" (#52 merged). File is 1779 now; the target of under 800 is unchanged; the four function lengths are unchanged from METRICS.md.
- 188-02: no change; all four files are startable now and are the only 188 plan that can go first.
- 188-03: split the plan into a startable part (MetadataClassExtractor 569, MetadataModuleExtractor extract 202 / processEntries 153, ModuleMapping four functions above 100, ClassDefMapping mapClassDef 111, MetadataTypeMapperImpl accept or split, CompanionSynthesis.mapEnumDecls 87) and a waiting part (FunctionMapping after #42 and 151-62, IrModuleExtractor after #42). The CompanionSynthesis part is disjoint in lines from 151-63 but the same file: run it on a fresh rebase of main right before the PR.
- 188-04: stays deferred; 151-64 only rewords a comment in RuntimeBackingPass.kt, so no further blocker.
- 188-05: blockers become "#42 merged" (Scala3Tree.kt also "151-63 closed"); the Nothing literal at KotlinDecls.kt:210 is still there (verified).
- 188-06: wait for #42; reorder inside the plan so ModuleFacadeRuntimeBacking.kt (apply 419, getterSourcedSuperInit 159) goes first after #42; RuntimeBackingSpec.kt, Builders and Codec wait for 151-60/61/62 as well. Splitting those three before the value-class chain closes would force 151-60/61/62 to be rebased onto moved code, so they are listed as `waits for 151` and are the last items of Phase 188 in time order.
- 186-01: nothing removed; the class-body-constant task is already gone. Both `FunctionMapping.kt` sites wait. The mapper main sites (ClassDefMapping 3, CompanionSynthesis 3, ModuleMapping 1, NestedClassRouting 2) are in no 186-01 file list; judge per site (the default exists only on `toScala3` and the two Scala3 def classes) and add them there or accept. ModuleMapping.kt:308 is startable (no PR touches it).
- 186-02: the helper-literal half is empty (0 hand-rolled Scala3TypeRef constants; KTypeRef constants exist; AnnotationNode.value has one public definition at MetadataReader.kt:65, the testkit matchers file has private `valueOf`/`valueKeys`). What remains is the URLClassLoader helper (10 files, of which 2 are docs) and the Gradle-probe boilerplate in kettle-testkit/build.gradle.kts (1384; registerRealKotlincSkewBuild 75), kettle-compiler-plugin/build.gradle.kts (registerKotlinLineTestTask 120, configureKettlePluginTest 49) and buildSrc KettleGradleHelpers.kt (registerPurityGate 48). None is touched by an open PR (the old map said KettleGradleHelpers conflicted with #48; #48 is merged).
- 187-01: set `wait_flag` from the status column above: engine and model files with `waits` are flagged, everything marked startable is not. Candidates in kettle-util, kettle-model (except Scala3Tree.kt, KotlinDecls.kt) and kettle-testkit are unflagged.
- Unassigned functions-only files (45 rows minus the owned ones): not in any plan. Decide per file: fold into a 188 plan or accept; the largest unassigned are ClassFileFacts.read 57, KettleConsumerGradlePlugin.apply 80, ScalaOracle.compile 80, ClassPickler.pickle 63, TastyAttributionPass.run 52, NestedClassRouting.mapObjectDef 64 (file is 499 lines).
- 187-02 order is unchanged (kettle-util, kettle-model, metadata-frontend, testkit, then unblocked engine modules).

## Verification notes
- PR file sets: #72 3, #64 7, #58 19, #42 94 files; the #42 set was cross-checked with `git diff --name-only origin/main...origin/feat/151-36-reified-class-variant`.
- Counts re-run on bea0ddf0b: `jvmOwnerIsStatic = ` 62 (28 `= true`) and URLClassLoader in 10 files, as in METRICS.md; function lengths come from `code_metrics.py --tsv-dir`.
- Not verified: the state of the classfile/asm blocker; whether 151-63's directory-wide test entries really touch any test that 186 edits.
