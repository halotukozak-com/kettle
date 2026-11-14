# Metrics census (generated, not committed)

Measured on origin/main e9af640e2 (2026-11-14) with `python3 -I .planning/tools/code_metrics.py --fun-rows 0` from branch chore/metrics-script (28 unit tests: `python3 -I -m unittest discover -s tools`). The script's blind spots are in its docstring (text-level parse).

Scope: tracked .kt/.scala/.kts files outside `src/*test*/` and `src/*fixture*/` source sets; this includes examples/, buildSrc/ and the build.gradle.kts files. Kotlin-only for comparison with CONTEXT: 25,486 lines in non-test .kt files (25,358 under src/main) versus 24,696 at planning time.

## Targets (not CI gates)
- file target <= 500 lines, function target <= 40 lines (line of `fun` to the end of its body; an upper bound).
- Result: 13 files above 500 (12 .kt plus kettle-testkit/build.gradle.kts at 1384); 70 functions above 40 (2 of them build-script functions in .kts).

## Duplication candidates re-measured (run at the repo root)

| item | command | now | CONTEXT / 2026-10-23 |
|---|---|---|---|
| `jvmOwnerIsStatic = ` sites | `git grep -c 'jvmOwnerIsStatic = ' -- '*.kt'` summed | 62 (28 `= true`, 30 `= false`, 4 other expressions) | 62 / 74 |
| of which in RuntimeBackingSpecTest.kt | same | 22 | n/a |
| default of jvmOwnerIsStatic | FunctionMapping.kt:65 and :600, Scala3Tree.kt:517 and :649 | default `true`: redundant `= true` can only be dropped on toScala3 calls and on the two def classes | n/a |
| files mentioning URLClassLoader | `git grep -l URLClassLoader` | 10 (kettle-util ClassLoading.kt, ScalaOracle.kt, InMemoryClassLoader.kt, 2 emitter tests, 3 testkit tests, 2 non-.kt) | 20 |
| AnnotationNode.value | `git grep -nE 'fun .*AnnotationNode\.'` | one public `value` (MetadataReader.kt:65); testkit AnnotationNodeMatchers.kt has private `valueOf`/`valueKeys`; PerUnitEmissionRobustnessTest.kt has `setAnnotationValue` | 2 definitions |
| hand-rolled copies of Scala3TypeRef well-known constants | `git grep -nE 'Scala3TypeRef\(NES\("(scala|java.lang)"\), NES\("(Int\|Long\|Short\|Byte\|Float\|Double\|Boolean\|Char\|Unit\|Any\|Nothing\|Null\|String\|Object)"\)'` | 0 | n/a |
| KTypeRef companion constants | KotlinDecls.kt:172-189 | INT LONG SHORT BYTE FLOAT DOUBLE BOOLEAN CHAR STRING CHAR_SEQUENCE UNIT ANY STAR_PROJECTION already exist | memory: none, 220+ literal sites |
| `KTypeRef(` / `Scala3TypeRef(` sites | `git grep -cE 'KTypeRef\(' / 'Scala3TypeRef\('` summed | 388 / 363; `KTypeRef(Named(` 13; kotlin-package literal outside the companion: 1 (KotlinDecls.kt:210, Nothing) | n/a |
| class-body literal constants in tests | `git grep -nE '^\s+private val [A-Z][A-Z_0-9]* *(: *String)? *= *"' -- '*Test.kt'` | 0 | open in memory |
| TODO / FIXME | `git grep -nE 'TODO\|FIXME' -- '*.kt' '*.scala'` | 0 | 0 |

## Differences from the planning-time numbers (these override CONTEXT)
- Scala3TreePickler.kt is still 1774 lines, but defDef is 97 (CONTEXT 104), pickleClass 60 (75), and moduleClass is no longer a long function: it is a one-line forwarder to `moduleClassFunction` (DeepRecursiveFunction2, line 797). typeRef, pickleOwnParamClause and selfBoundIntersection are not above 40. Only 4 pickler functions exceed 40: defDef 97, pickleClass 60, primaryConstructor 42, classLevelTypeParam 41. 188-01's moduleClass target is met; the file-size target (under 800) is the real work.
- RuntimeBackingPass.kt is 495 lines (under 500); only run (84) and applyModuleFacade (52) exceed 40. 188-04's size goal is moot, the function goal remains (and the classfile/asm blocker still decides it).
- The longest functions are in classfile/: ModuleFacadeRuntimeBacking.apply 418, RuntimeBackingSpecBuilders.allFor 402, RuntimeBackingSpecCodec.parse 390, facadeForwarders 314, CaseClassRuntimeBacking.moduleClass 209.
- 186-02 premise is largely met: the KTypeRef companion already has the constants and no literal copy of a Scala3TypeRef constant remains; 186-01 item 1 (class-body literal constants) has 0 sites left.
- Files over 500 that no 188 plan names: KotlinDecls.kt 699, RuntimeBackingSpecCodec.kt 640, RuntimeBackingSpec.kt 562, MetadataTypeMapperImpl.kt 514, Scala3Tree.kt 1040, kettle-testkit/build.gradle.kts 1384.

## Totals per module

| module | files | lines | files > 500 | functions > 40 |
|---|---|---|---|---|
| (root) | 2 | 325 | 0 | 0 |
| buildSrc | 4 | 586 | 0 | 2 |
| examples | 21 | 1295 | 0 | 0 |
| kettle-compiler-plugin | 17 | 1576 | 1 | 4 |
| kettle-consumer | 5 | 618 | 0 | 2 |
| kettle-consumer-support | 4 | 366 | 0 | 1 |
| kettle-coroutines-runtime | 1 | 154 | 0 | 0 |
| kettle-gradle-plugin | 5 | 788 | 0 | 1 |
| kettle-mapper | 13 | 3826 | 1 | 17 |
| kettle-metadata-frontend | 13 | 2551 | 2 | 6 |
| kettle-mill-plugin | 2 | 291 | 0 | 0 |
| kettle-model | 9 | 2219 | 2 | 1 |
| kettle-runtime | 6 | 283 | 0 | 0 |
| kettle-sbt-plugin | 2 | 210 | 0 | 0 |
| kettle-tasty-emitter | 52 | 12781 | 6 | 33 |
| kettle-testkit | 13 | 2245 | 1 | 3 |
| kettle-util | 11 | 501 | 0 | 0 |
| total | 180 | 30615 | 13 | 70 |

## Files above 500 lines (13)

| file | module | lines |
|---|---|---|
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/Scala3TreePickler.kt | kettle-tasty-emitter | 1774 |
| kettle-testkit/build.gradle.kts | kettle-testkit | 1384 |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt | kettle-tasty-emitter | 1351 |
| kettle-model/src/main/kotlin/halotukozak/kettle/model/scala3/Scala3Tree.kt | kettle-model | 1040 |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt | kettle-tasty-emitter | 969 |
| kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt | kettle-mapper | 760 |
| kettle-compiler-plugin/src/main/kotlin/halotukozak/kettle/plugin/ir/IrModuleExtractor.kt | kettle-compiler-plugin | 733 |
| kettle-model/src/main/kotlin/halotukozak/kettle/model/intermediate/KotlinDecls.kt | kettle-model | 699 |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt | kettle-tasty-emitter | 640 |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/CaseClassRuntimeBacking.kt | kettle-tasty-emitter | 592 |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataClassExtractor.kt | kettle-metadata-frontend | 569 |
| kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpec.kt | kettle-tasty-emitter | 562 |
| kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataTypeMapperImpl.kt | kettle-metadata-frontend | 514 |

## Functions above 40 lines (70; showing 70)

| function | file | line | length |
|---|---|---|---|
| apply | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt | 550 | 418 |
| allFor | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt | 77 | 402 |
| parse | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt | 243 | 390 |
| facadeForwarders | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt | 674 | 314 |
| moduleClass | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/CaseClassRuntimeBacking.kt | 168 | 209 |
| render | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt | 37 | 204 |
| extract | kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataModuleExtractor.kt | 47 | 202 |
| mergeCrossFileToplevelCollisions | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ModuleMapping.kt | 48 | 197 |
| getterSourcedSuperInit | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt | 341 | 159 |
| processEntries | kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataModuleExtractor.kt | 74 | 153 |
| moduleClass | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ClassFileEditor.kt | 284 | 146 |
| apply | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt | 124 | 136 |
| apply | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/CaseClassRuntimeBacking.kt | 447 | 123 |
| registerKotlinLineTestTask | kettle-compiler-plugin/build.gradle.kts | 258 | 120 |
| erasePrimarySignature | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt | 225 | 112 |
| resolveNameCollision | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ModuleMapping.kt | 91 | 112 |
| mapClassDef | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ClassDefMapping.kt | 39 | 111 |
| relocateCompanionNamedFactories | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ModuleMapping.kt | 259 | 104 |
| defDef | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/Scala3TreePickler.kt | 398 | 97 |
| moduleClass | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/EnumRuntimeBacking.kt | 57 | 92 |
| synthesizeDefaultOverloads | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt | 443 | 88 |
| mapEnumDecls | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/CompanionSynthesis.kt | 95 | 87 |
| toScala3 | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt | 644 | 87 |
| run | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingPass.kt | 27 | 84 |
| buildDefaultForwarder | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt | 1037 | 84 |
| emitBody | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt | 102 | 83 |
| apply | kettle-gradle-plugin/src/main/kotlin/halotukozak/kettle/gradle/KettleConsumerGradlePlugin.kt | 28 | 80 |
| compile | kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/ScalaOracle.kt | 68 | 80 |
| emitBody | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/DirectBoxBridgeRuntimeBacking.kt | 188 | 77 |
| registerRealKotlincSkewBuild | kettle-testkit/build.gradle.kts | 430 | 75 |
| assembleFromModule | kettle-consumer/src/main/kotlin/halotukozak/kettle/consumer/DerivedJarAssembler.kt | 77 | 70 |
| addTastyAttributes | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/CompanionClassWriter.kt | 47 | 69 |
| classify | kettle-consumer-support/src/main/kotlin/halotukozak/kettle/consumer/support/KettleDoctorReport.kt | 47 | 68 |
| mapObjectDef | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/NestedClassRouting.kt | 436 | 64 |
| mapValueClassCompanion | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/CompanionSynthesis.kt | 261 | 63 |
| writeTo | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/Scala3TastyEmitter.kt | 66 | 63 |
| pickle | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/ClassPickler.kt | 42 | 63 |
| extractFunction | kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataMemberExtractor.kt | 76 | 62 |
| parseForwarder | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt | 178 | 61 |
| resolve | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ValueClassMemberBridgeRuntimeBacking.kt | 43 | 61 |
| pickleClass | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/Scala3TreePickler.kt | 90 | 60 |
| registerKtlintTasks | buildSrc/src/main/kotlin/KettleKtlint.kt | 275 | 57 |
| forwarderLine | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt | 117 | 57 |
| read | kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/ClassFileFacts.kt | 59 | 57 |
| emitBody | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/OperatorAliasRuntimeBacking.kt | 84 | 56 |
| extractFile | kettle-compiler-plugin/src/main/kotlin/halotukozak/kettle/plugin/ir/IrModuleExtractor.kt | 117 | 54 |
| mapErased | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt | 113 | 54 |
| of | kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/InheritedPropertyNames.kt | 89 | 53 |
| extractFunction | kettle-compiler-plugin/src/main/kotlin/halotukozak/kettle/plugin/ir/IrModuleExtractor.kt | 391 | 52 |
| extractProperty | kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataMemberExtractor.kt | 157 | 52 |
| applyModuleFacade | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingPass.kt | 443 | 52 |
| run | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/TastyAttributionPass.kt | 69 | 52 |
| apply | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/EnumRuntimeBacking.kt | 187 | 51 |
| configureKettlePluginTest | kettle-compiler-plugin/build.gradle.kts | 192 | 49 |
| toScala3 | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/ModuleMapping.kt | 365 | 49 |
| invoke | kettle-model/src/main/kotlin/halotukozak/kettle/model/scala3/Scala3Tree.kt | 202 | 49 |
| registerPurityGate | buildSrc/src/main/kotlin/KettleGradleHelpers.kt | 129 | 48 |
| localAliasesOf | kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataModuleExtractor.kt | 280 | 48 |
| resolve | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/SuspendRuntimeBacking.kt | 31 | 48 |
| buildPrimaryDefDef | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt | 394 | 47 |
| buildCompanionObjectDef | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/NestedClassRouting.kt | 384 | 45 |
| visit | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/asm/ClassReader.kt | 75 | 45 |
| toScala3 | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt | 598 | 44 |
| refuseUnsupportedShapes | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt | 170 | 43 |
| promoteOuterTypeParams | kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/NestedClassRouting.kt | 61 | 43 |
| apply | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBacking.kt | 132 | 43 |
| patchVersionedCopies | kettle-consumer/src/main/kotlin/halotukozak/kettle/consumer/MultiReleaseJarSupport.kt | 52 | 42 |
| primaryConstructor | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/Scala3TreePickler.kt | 304 | 42 |
| apply | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt | 202 | 41 |
| classLevelTypeParam | kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/Scala3TreePickler.kt | 1103 | 41 |
