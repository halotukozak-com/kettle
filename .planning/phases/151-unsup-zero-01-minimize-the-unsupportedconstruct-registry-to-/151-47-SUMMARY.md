---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 47
subsystem: emitter, mapper
tags: [UNNAMED_PACKAGE, empty-package, NO-GO, PARTIAL]
status: PARTIAL (emitter half landed, mapper lift NO-GO within the plan's file list)
requirements: [UNSUP-ZERO-01]
completed: 2026-11-12
---

# Phase 151 Plan 47: Default package (UNNAMED_PACKAGE) Summary

Result: PARTIAL. The pickler half is done and committed; the mapper lift and the enum deletion are not done because the plan's file list cannot carry the change. UNNAMED_PACKAGE stays refused and stays in the registry.

## Landed

- `NameTableWriter.qualified(null)` now interns the simple name `<empty>` (scalac's spelling for the empty package) instead of a blank name. Named-package output is untouched.
- `Scala3TreePicklerTest`: `a package-less class pickles its package as the simple name empty` (RED on the blank name: name-table size changed on interning `<empty>`; GREEN after the change). The whole `Scala3TreePicklerTest` class and the NameTable tests pass offline (force36, log `p47-g2.log`), so the golden/named-package controls are unchanged.

## NO-GO measurement (mapper side)

With the refusal block removed from `KFileDecl.toScala3`, a package-less file still cannot map. Mapping a package-less `class Plain` crashes in `NestedClassRouting.buildCompanionObjectDef` -> `Scala3TypeRef(null, Plain)`:

`a named top-level type needs a package ... got packageName='null'`

The type models cannot name a type in the empty package:

- `Scala3TypeRef.TopLevel` / `Alias` (`PackageRooted`) carry a non-null `NonEmptyString` package; the validating factory rejects a null package for any non-owner, non-type-parameter ref.
- `KTypeRef` is `Named(packageName: NonEmptyString)` or `TypeParam`; `invoke` requires `isTypeParameterRef == (packageName == null)`, so neither front end (`IrModuleExtractor`, `MetadataClassExtractor`, which derives a null package from an internal name with no slash) can express a reference to a default-package class: a `Plain` used in any signature, parent or companion link has no representation.
- Self references, parent references, `JvmErasure` (`packageName.replace('.', '/')`), and runtime-backing owner names all assume a package-rooted ref.

Needed change: a new empty-package variant (or sentinel) in `Scala3TypeRef` and `KTypeRef`, populated by both front ends, and handled in erasure and the pickler's type-reference writers. That touches `Scala3Tree.kt`, `KotlinDecls.kt`, `NestedClassRouting.kt`, `JvmErasure.kt`, `IrModuleExtractor.kt`, `MetadataClassExtractor.kt` and others, none in the plan's `files_modified`, and is a model change across both front ends (Rule 4 territory). Per the plan's hard constraint ("if a consumer-visible naming problem appears that needs another file, stop and report") I stopped.

Under RULES section 6, this is a liftable (b) shape that the plan cannot lift as scoped: the orchestrator should insert a model plan (empty-package type reference in both models and front ends) followed by the mapper/fixture/enum-deletion work of this plan. The SPIKE-C finding (scalac TASTY shape `TERMREFpkg <empty>`) is confirmed as implementable in the emitter.

## Not done (and why)

- RED/GREEN fixtures `unsup151-47-*` (empty-package run, named-package consumer compile error, hierarchy run, each plus `-jar`) and `UnnamedPackageMappingTest`: written and RED-verified (mapper test failed on the refusal) but not committed, since they cannot go GREEN in this plan. They were saved at `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p47-saved/` for the follow-up plan to reuse.
- `UNNAMED_PACKAGE` deletion, ARROW baseline, docs rows, parity compare: not performed; its last production reference (`ModuleMapping.kt`) remains.

## What still fails after this lands

Every package-less Kotlin file is still refused as UNNAMED_PACKAGE (unchanged). CI-PENDING: none claimed.

## Deviations

Plan stopped after Task 2's emitter half; Tasks 1 (fixtures), 2 (mapper), 3 (deletion) incomplete as above. No auto-fixes.
