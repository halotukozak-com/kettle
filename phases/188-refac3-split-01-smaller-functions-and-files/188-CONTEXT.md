# Phase 188: Smaller Functions and Files - Context

Milestone v0.26 item (5): split large functions and files, including `Scala3TreePickler.defDef`, and the RuntimeBackingPass.kt decomposition when the classfile/asm blocker clears. Trimming comment prose moves to v0.27 (Phase 190) so the two milestones do not both touch the same comments.

## Measured at planning time
Scala3TreePickler.kt 1774 lines, defDef about 104 lines, moduleClass about 98, pickleClass 75, typeRef 73; RuntimeBackingSpecBuilders.kt 1351; Scala3Tree.kt 1040 (a model file of sealed types: a split is by sealed branch, one file per family, only if all subclasses stay in the same package and module as Kotlin requires for sealed hierarchies); ModuleFacadeRuntimeBacking.kt 969; FunctionMapping.kt 760; IrModuleExtractor.kt 733.

## Blocking
All of these are engine files. This phase waits until the Phase 151 PRs that touch them have merged (185-03 gives the per-file list; check `gh pr list` again at the start of each plan). RuntimeBackingPass.kt decomposition is additionally blocked on the classfile/asm migration cited at ROADMAP.md lines 160 and 745 and in METRICS.md; the plan that needs it carries the check and is skipped (not weakened) if the blocker is still open.

## Targets (not CI gates)
Target functions <= 40 lines and files <= 500 lines wherever a natural seam exists; the census lists the exceptions that stay (for example a generated-style table), each with a reason. 500 lines per file and 40 lines per function are targets, not CI gates (user decision); each plan reports against them with an explicit ACCEPTED list checked by `.planning/tools/code_metrics.py`.

## Technique
Skill kotlin-extract-helper-zero-behavior-change: extract with identical argument order and evaluation order, no signature change on public API, no reordering of side effects (the pickler's `patchScopeCounter` scopes are side-effect order dependent). Use `return`-based early exit helpers instead of continue/break (kotlin-continue-break-removal).

## Corrections from the 185 slice map (2026-11-14, supersede the measured line above where they differ)
- Pickler: `moduleClass` is now a forwarder and meets the target; remaining are `defDef` 97 and `pickleClass` 60 (also `primaryConstructor` 42, `classLevelTypeParam` 41), and the file size 1774 to under 800. Waits for #42 and #52.
- Owners for files that had none: RuntimeBackingSpecCodec.kt (parse 390, render 204) and RuntimeBackingSpec.kt (562) go to 188-02 (startable files) and 188-06 (files waiting for PRs #40/#42): 188-02 owns CaseClassRuntimeBacking, ClassFileEditor, PlainAccessorRuntimeBacking and EnumRuntimeBacking; 188-06 owns RuntimeBackingSpecBuilders, ModuleFacadeRuntimeBacking, RuntimeBackingSpecCodec and RuntimeBackingSpec. Originally together with ClassFileEditor.kt (moduleClass 146), PlainAccessorRuntimeBacking.kt (apply 136) and EnumRuntimeBacking.kt (moduleClass 92); MetadataTypeMapperImpl.kt (514, accepted unless a seam exists), MetadataModuleExtractor.kt, ModuleMapping.kt, ClassDefMapping.kt and CompanionSynthesis.kt go to 188-03; KotlinDecls.kt (699) and Scala3Tree.kt (1040) go to the new 188-05 (split by sealed family inside the same package and module, or accept).
- Startable now (no open PR touches them): CaseClassRuntimeBacking, ClassFileEditor, EnumRuntimeBacking, PlainAccessorRuntimeBacking, RuntimeBackingPass (still blocked by classfile/asm), MetadataClassExtractor, MetadataModuleExtractor, MetadataTypeMapperImpl, ClassDefMapping, ModuleMapping, CompanionSynthesis, and the Gradle probe files owned by 186. Waiting: Scala3TreePickler (#42, #52), RuntimeBackingSpecBuilders, ModuleFacadeRuntimeBacking, RuntimeBackingSpecCodec, RuntimeBackingSpec, FunctionMapping, Scala3Tree (#40, #42), KotlinDecls (#42, #48), IrModuleExtractor (#42). Recheck `gh pr list` at the start of each plan.
- RuntimeBackingPass.kt is 495 lines; only `run` 84 and `applyModuleFacade` 52 remain; 188-04 stays deferred while the classfile/asm blocker is open.
- Files with only long functions and no owner (for example DerivedJarAssembler, ScalaOracle, ClassFileFacts, DirectBoxBridgeRuntimeBacking, NestedClassRouting, KettleConsumerGradlePlugin) are accepted in the table by default, with the longest function and a reason, unless a plan above already lists them.
