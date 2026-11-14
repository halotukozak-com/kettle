# Phase 185: Inspection and Metrics Census - Context

Milestone v0.26 (plan-only; scope approved to plan 2026-11-14; items (4) idiomatic Kotlin and (6) type-driven migration are v0.30 and NOT planned here).

## Why a census first
Per the measurement-first rule, no refactor slice is written before the numbers exist. The IDE integration (idea MCP) was unreachable when v0.26 was drafted (ECONNREFUSED), so the way to run IDEA inspections headless is itself an open question this phase settles.

## Measured at planning time (main @ c483fe20a, non-test Kotlin, `git ls-files`)
- 24,696 lines in non-test .kt files; 13 files above 500 lines.
- Largest: Scala3TreePickler.kt 1774, RuntimeBackingSpecBuilders.kt 1351, Scala3Tree.kt 1040, ModuleFacadeRuntimeBacking.kt 969, FunctionMapping.kt 760, IrModuleExtractor.kt 733, KotlinDecls.kt 698, RuntimeBackingSpecCodec.kt 640, CaseClassRuntimeBacking.kt 592, MetadataClassExtractor.kt 569, RuntimeBackingSpec.kt 562.
- Longest functions in Scala3TreePickler.kt (gap between `fun` lines, an upper bound): defDef 104, moduleClass 98, pickleClass 75, typeRef 73, pickleOwnParamClause 58, selfBoundIntersection 54.
- Duplication list from the memory audit, re-measured: `jvmOwnerIsStatic = ` literal at 62 sites (74 on 2026-10-23); `URLClassLoader` in 20 files; `AnnotationNode.value` helper now defined in 2 places (MetadataReader.kt production, testkit AnnotationNodeMatchers.kt) so it is mostly deduplicated already and the census must confirm before any work is planned.
- No tracked TODO/FIXME in .kt/.scala.
The numbers are planning-time; plan 185-01 re-measures and its output overrides them.

## Decisions
- Census output lives in the phase directory (TSV plus a short MEASUREMENTS.md), like 148-census.tsv.
- The inspection step is reported, not fixed here: fixes are the following phases. Only IDEA-reported findings that are real (unused, redundant, always-true, platform-type misuse) are kept; style-only findings stay with v0.30.
- Engine files (kettle-tasty-emitter, kettle-mapper, kettle-compiler-plugin main sources) are only READ in this phase, so it can run while Phase 151 PRs are open.
