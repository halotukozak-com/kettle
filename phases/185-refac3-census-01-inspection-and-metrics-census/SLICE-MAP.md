# Slice and conflict map (generated, not committed)

Sources: .planning/tools/code_metrics.py at origin/main e9af640e2; open PRs from `gh pr list` (changed files via `gh pr view --json files`).
(151) marks the Phase 151 PRs: #40, #42 (draft), #48. #52 (deep-chain-cost) and #55 (suppress-warnings) also touch engine files.

## Open PRs and their engine/main-source overlap

| PR | branch | files | main/build sources touched |
|---|---|---|---|
| #63 | chore/unify-publishing | 1 | 0 |
| #62 | chore/apache-2.0-license | 4 | 0 |
| #61 | docs/readme-facts | 33 | 5 |
| #60 | docs/split-user-guide-and-internals | 32 | 5 |
| #59 | chore/scalafmt | 7 | 3 |
| #58 | ci/external-launcher-tests | 19 | 1 |
| #56 | chore/stale-pins | 3 | 0 |
| #55 | chore/suppress-warnings | 8 | 2 |
| #52 | fix/deep-chain-cost | 4 | 2 |
| #48 | feat/151-31-value-class-lane | 6 | 3 |
| #42 | feat/151-36-reified-class-variant | 94 | 16 |
| #40 | feat/151-59-suspend-value-class-reference | 44 | 11 |

## 188 candidates: file, slice, size now, target, blocked-by

| file | size | funs > 40 (longest) | owner slice | target / action | blocked-by |
|---|---|---|---|---|---|
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/Scala3TreePickler.kt | 1774 | 4: defDef 97; pickleClass 60; primaryConstructor 42; classLevelTypeParam 41 | 188-01 | split defDef/moduleClass/pickleClass/typeRef; file under 800 | waits: #42 (151), #52 |
| kettle-testkit/build.gradle.kts | 1384 | 1: registerRealKotlincSkewBuild 75 | 186-02 | Gradle probe boilerplate (kettle-gradle-build-hygiene), not an engine file | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt | 1351 | 3: allFor 402; facadeForwarders 314; buildDefaultForwarder 84 | 188-06 | split by builder family, each <= 500 | waits: #40 (151), #42 (151) |
| kettle-model/src/main/kotlin/halotukozak/kettle/model/scala3/Scala3Tree.kt | 1040 | 1: invoke 49 | 188 (no plan owns it) | sealed model: split by family only if same package/module; else accepted | waits: #40 (151), #42 (151) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt | 969 | 2: apply 418; getterSourcedSuperInit 159 | 188-06 | split or accept with reason | waits: #40 (151), #42 (151) |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt | 760 | 7: erasePrimarySignature 112; synthesizeDefaultOverloads 88; toScala3 87; mapErased 54 | 188-03 | <= 500 | waits: #40 (151), #42 (151) |
| kettle-compiler-plugin/src/main/kotlin/halotukozak/kettle/plugin/ir/IrModuleExtractor.kt | 733 | 2: extractFile 54; extractFunction 52 | 188-03 | <= 500 | waits: #42 (151) |
| kettle-model/src/main/kotlin/halotukozak/kettle/model/intermediate/KotlinDecls.kt | 699 | 0:  | 188-05 | model file; 188-05 is its only owner in 186-188 (the Nothing literal at :210 moved there from 186-02): accept or split by family | waits: #42 (151), #48 (151) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt | 640 | 2: parse 390; render 204 | 188-06 | parse 390 / render 204: owned by 188-06 | waits: #40 (151) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/CaseClassRuntimeBacking.kt | 592 | 2: moduleClass 209; apply 123 | 188-02 | listed in 188-02 files | startable now (no open PR touches it) |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataClassExtractor.kt | 569 | 0:  | 188-03 | <= 500 | startable now (no open PR touches it) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpec.kt | 562 | 0:  | 188-06 | 562: owned by 188-06 or accept | waits: #40 (151), #42 (151) |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataTypeMapperImpl.kt | 514 | 0:  | 188 (not in any plan's files) | 514, 14 over the target: accept | startable now (no open PR touches it) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/EnumRuntimeBacking.kt | 238 | 2: moduleClass 92; apply 51 | 188-02 | moduleClass 92: owned by 188-02 | startable now (no open PR touches it) |
| kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/ClassFileFacts.kt | 172 | 1: read 57 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now |
| kettle-gradle-plugin/src/main/kotlin/halotukozak/kettle/gradle/KettleConsumerGradlePlugin.kt | 148 | 1: apply 80 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt | 238 | 2: parseForwarder 61; forwarderLine 57 | 188 (unassigned) | functions only; accept or add to a 188 plan | waits: #40 (151), #42 (151) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingPass.kt | 495 | 2: run 84; applyModuleFacade 52 | 188-04 | deferred while the classfile/asm blocker is open | startable now (no open PR touches it) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ClassFileEditor.kt | 500 | 1: moduleClass 146 | 188-02 | moduleClass 146: owned by 188-02 | startable now (no open PR touches it) |
| kettle-consumer/src/main/kotlin/halotukozak/kettle/consumer/DerivedJarAssembler.kt | 209 | 1: assembleFromModule 70 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now |
| kettle-consumer/src/main/kotlin/halotukozak/kettle/consumer/MultiReleaseJarSupport.kt | 98 | 1: patchVersionedCopies 42 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt | 243 | 2: emitBody 83; apply 41 | 188 (unassigned) | functions only; accept or add to a 188 plan | waits: #40 (151) |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataModuleExtractor.kt | 380 | 3: extract 202; processEntries 153; localAliasesOf 48 | 188-03 | extract 202 / processEntries 153: add to 188-03 | startable now (no open PR touches it) |
| kettle-compiler-plugin/build.gradle.kts | 433 | 2: registerKotlinLineTestTask 120; configureKettlePluginTest 49 | 186-02 | Gradle probe boilerplate (kettle-gradle-build-hygiene), not an engine file | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/TastyAttributionPass.kt | 134 | 1: run 52 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now (no open PR touches it) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/ClassPickler.kt | 123 | 1: pickle 63 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now (no open PR touches it) |
| buildSrc/src/main/kotlin/KettleGradleHelpers.kt | 178 | 1: registerPurityGate 48 | 188 (unassigned) | functions only; accept or add to a 188 plan | conflicts with #48 (151) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBacking.kt | 191 | 1: apply 43 | 188 (unassigned) | functions only; accept or add to a 188 plan | waits: #40 (151) |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/CompanionSynthesis.kt | 420 | 2: mapEnumDecls 87; mapValueClassCompanion 63 | 188-03 | mapEnumDecls 87: add to 188-03 | startable now (no open PR touches it) |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ModuleMapping.kt | 443 | 4: mergeCrossFileToplevelCollisions 197; resolveNameCollision 112; relocateCompanionNamedFactories 104; toScala3 49 | 188-03 | 4 functions > 100: add to 188-03 | startable now (no open PR touches it) |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/NestedClassRouting.kt | 499 | 3: mapObjectDef 64; buildCompanionObjectDef 45; promoteOuterTypeParams 43 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now (no open PR touches it) |
| kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/ScalaOracle.kt | 172 | 1: compile 80 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/OperatorAliasRuntimeBacking.kt | 176 | 1: emitBody 56 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now (no open PR touches it) |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/InheritedPropertyNames.kt | 143 | 1: of 53 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now (no open PR touches it) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/CompanionClassWriter.kt | 123 | 1: addTastyAttributes 69 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now (no open PR touches it) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ValueClassMemberBridgeRuntimeBacking.kt | 186 | 1: resolve 61 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now (no open PR touches it) |
| buildSrc/src/main/kotlin/KettleKtlint.kt | 331 | 1: registerKtlintTasks 57 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now |
| kettle-consumer-support/src/main/kotlin/halotukozak/kettle/consumer/support/KettleDoctorReport.kt | 145 | 1: classify 68 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataMemberExtractor.kt | 245 | 2: extractFunction 62; extractProperty 52 | 188 (unassigned) | functions only; accept or add to a 188 plan | waits: #42 (151) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/DirectBoxBridgeRuntimeBacking.kt | 401 | 1: emitBody 77 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now (no open PR touches it) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/asm/ClassReader.kt | 134 | 1: visit 45 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now (no open PR touches it) |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ClassDefMapping.kt | 499 | 1: mapClassDef 111 | 188-03 | mapClassDef 111: add to 188-03 | startable now (no open PR touches it) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt | 260 | 1: apply 136 | 188-02 | apply 136: owned by 188-02 | startable now (no open PR touches it) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/SuspendRuntimeBacking.kt | 79 | 1: resolve 48 | 188 (unassigned) | functions only; accept or add to a 188 plan | waits: #40 (151) |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/Scala3TastyEmitter.kt | 129 | 1: writeTo 63 | 188 (unassigned) | functions only; accept or add to a 188 plan | startable now (no open PR touches it) |

## Test-source sites for 186 (jvmOwnerIsStatic, const literals, URLClassLoader)

| file | site | open PR touching it |
|---|---|---|
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ClassDefMapping.kt | jvmOwnerIsStatic = x3 | none |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/CompanionSynthesis.kt | jvmOwnerIsStatic = x3 | none |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt | jvmOwnerIsStatic = x2 | #40 (151), #42 (151) |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ModuleMapping.kt | jvmOwnerIsStatic = x1 | none |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/NestedClassRouting.kt | jvmOwnerIsStatic = x2 | none |
| kettle-mapper/src/test/kotlin/halotukozak/kettle/mapper/DefaultArgumentMappingTest.kt | jvmOwnerIsStatic = x2 | none |
| kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/NonIdentifierNameBackingSpecTest.kt | jvmOwnerIsStatic = x1 | none |
| kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/RuntimeBackingSpecTest.kt | jvmOwnerIsStatic = x38 | none |
| kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/SuspendOverloadShapeAcceptanceTest.kt | jvmOwnerIsStatic = x1 | none |
| kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/VarargOverloadDisambiguationSuspendTest.kt | jvmOwnerIsStatic = x1 | none |
| kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/VarargOverloadDisambiguationTest.kt | jvmOwnerIsStatic = x2 | none |
| kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/classfile/ClassMemberSuspendRuntimeBackingTest.kt | jvmOwnerIsStatic = x6 | none |
| kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/ClassFileEditorTest.kt | URLClassLoader | none |
| kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt | URLClassLoader | none |
| kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/support/InMemoryClassLoader.kt | URLClassLoader | none |
| kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/ScalaOracle.kt | URLClassLoader | none |
| kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/consumer/DerivedStdlibSelfConsistencyTest.kt | URLClassLoader | none |
| kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/consumer/DerivedTastyLoadSweep.kt | URLClassLoader | none |
| kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/spike/ContextReuseOracle.kt | URLClassLoader | none |
| kettle-util/src/main/kotlin/halotukozak/kettle/util/ClassLoading.kt | URLClassLoader | none |

## Scope changes proposed for plans 186-188 (recorded here only; the plans are not edited)
- 186-01 task 1 (class-body literal constants): 0 sites remain; drop it. Task 2: 62 sites, 28 `= true`; 22 are in RuntimeBackingSpecTest.kt, and the default exists only on toScala3 (FunctionMapping.kt:65, :600) and the two Scala3 def classes, so judge per site.
- 186-02 (well-known constants): KTypeRef constants already exist and no literal copy of a Scala3TypeRef constant remains; the slice is empty or reduces to KotlinDecls.kt:210 (Nothing). Candidate for removal.
- 186-02: AnnotationNode.value is already one public definition; URLClassLoader is in 10 files. The Gradle-probe part owns kettle-testkit/build.gradle.kts (1384) and kettle-compiler-plugin/build.gradle.kts (registerKotlinLineTestTask 120).
- 188-01: moduleClass target already met; defDef 97, pickleClass 60 remain, plus file size 1774 -> under 800. Waits for #42 and #52 (both change Scala3TreePickler.kt).
- 188-02: add RuntimeBackingSpecCodec.kt (parse 390, render 204), RuntimeBackingSpec.kt (562), ClassFileEditor.kt (moduleClass 146), PlainAccessorRuntimeBacking.kt (apply 136), EnumRuntimeBacking.kt (moduleClass 92). CaseClassRuntimeBacking.kt, ClassFileEditor.kt, EnumRuntimeBacking.kt are untouched by open PRs and startable now; the rest wait for #40/#42.
- 188-03: add ModuleMapping.kt (4 functions > 100), ClassDefMapping.kt (mapClassDef 111), CompanionSynthesis.kt (mapEnumDecls 87), MetadataModuleExtractor.kt (extract 202, processEntries 153). MetadataClassExtractor.kt, MetadataModuleExtractor.kt, ClassDefMapping.kt, ModuleMapping.kt, CompanionSynthesis.kt are untouched by open PRs (startable now); FunctionMapping.kt waits for #40/#42, IrModuleExtractor.kt for #42.
- 188-04: RuntimeBackingPass.kt is 495 lines, only functions run 84 and applyModuleFacade 52 remain; still blocked by the classfile/asm issue.
- Unassigned functions-only files (accept or fold into a plan): see rows marked "188 (unassigned)".


## Update 2026-11-14 (plan check)
- 188-02 now owns only the four startable classfile files (CaseClassRuntimeBacking, ClassFileEditor, PlainAccessorRuntimeBacking, EnumRuntimeBacking; confirmed untouched by open PRs via `gh pr list`); the four files waiting for #40/#42 moved to the new 188-06. The Nothing literal at KotlinDecls.kt:210 moved from 186-02 to 188-05. 185-02 (IDE inspection) is optional/deferred; nothing in this map depends on it.