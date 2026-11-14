# Phase 188: Smaller Functions and Files - Context

Milestone v0.26 item (5): split large functions and files, including `Scala3TreePickler.defDef`, and the RuntimeBackingPass.kt decomposition when the classfile/asm blocker clears. Trimming comment prose moves to v0.27 (Phase 190) so the two milestones do not both touch the same comments.

## Measured at planning time
Scala3TreePickler.kt 1774 lines, defDef about 104 lines, moduleClass about 98, pickleClass 75, typeRef 73; RuntimeBackingSpecBuilders.kt 1351; Scala3Tree.kt 1040 (a model file of sealed types: a split is by sealed branch, one file per family, only if all subclasses stay in the same package and module as Kotlin requires for sealed hierarchies); ModuleFacadeRuntimeBacking.kt 969; FunctionMapping.kt 760; IrModuleExtractor.kt 733.

## Blocking
All of these are engine files. This phase waits until the Phase 151 PRs that touch them have merged (185-03 gives the per-file list; check `gh pr list` again at the start of each plan). RuntimeBackingPass.kt decomposition is additionally blocked on the classfile/asm issue recorded in the v2.10/v2.11 notes; the plan that needs it carries the check and is skipped (not weakened) if the blocker is still open.

## Gate numbers
Target functions <= 40 lines and files <= 500 lines wherever a natural seam exists; the census lists the exceptions that stay (for example a generated-style table), each with a reason. These are targets, not a build gate, unless 185-03 decides otherwise.

## Technique
Skill kotlin-extract-helper-zero-behavior-change: extract with identical argument order and evaluation order, no signature change on public API, no reordering of side effects (the pickler's `patchScopeCounter` scopes are side-effect order dependent). Use `return`-based early exit helpers instead of continue/break (kotlin-continue-break-removal).
