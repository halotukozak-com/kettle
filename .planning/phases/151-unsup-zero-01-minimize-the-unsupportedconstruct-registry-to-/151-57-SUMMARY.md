---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 57
subsystem: model, front ends, erasure, pickler
tags: [UNNAMED_PACKAGE, empty-package, model]
requirements: [UNSUP-ZERO-01]
status: complete (representation only; no run-time behaviour change)
completed: 2026-11-12
---

# Phase 151 Plan 57: empty-package type reference Summary

The empty (default) package is now a first-class case of both type-reference models, populated by both front ends, erased by `JvmErasure` and pickled as scalac does. The mapper refusal for package-less files (ModuleMapping.kt) is untouched, so nothing changes at run time until plan 58.

## What landed

- `KTypeRef.Shape.EmptyPackage` (+ `isInEmptyPackage`); `KTypeRef.invoke(..., inEmptyPackage)` accepts a null package only with that flag. A named type without it is still rejected with the original message.
- `Scala3TypeRef.EmptyPackageTopLevel` and `EmptyPackageAlias` (the TopLevel and Alias of the default package); `Scala3TypeRef.invoke(..., inEmptyPackage)` and `Scala3TypeRef.inPackage(nullablePackage, ...)` helper. Rejected with a package, an owner or a type-parameter flag.
- `JvmErasure`: descriptor `LPlain;`, internal name `Plain`, alias through its expansion, applied head erases to the bare class.
- Front ends: `MetadataTypeMapperImpl` (every parameter/return/parent type), `MetadataClassExtractor.outerTypeRefOf`, `IrModuleExtractor` (`toKotlin`, sealed subclasses; star-projection substitutes only for a named package).
- Mapper consumers: `Scala3TypeMapping` (`ownerQualified`, final branch), `NestedClassRouting.buildCompanionObjectDef` owner, `SealedHierarchySynthesis` (sealed `when`).
- Pickler: Alias/TopLevel writers and `qualifierFunction` emit `TERMREFpkg <empty>` through `names.qualified(null)`; `selfRef` and the standalone-nested-object owner use `inPackage`.

SURFACE: 26 rows (model 8, mapper 6, metadata-frontend 3, compiler-plugin 3, emitter 6), see 151-57-SURFACE.md.

## Tests

- `EmptyPackageTypeRefTest` (9 cases, kettle-model): construction, equality, rejection, erasure, alias, `inPackage`, nested owner.
- `EmptyPackageExtractionTest` (2 cases, metadata front end): a metadata type naming `Plain` and a package-less class extracted with an empty-package parent.
- `IrModuleExtractorTest`: default-package `Plain`/`Base` parameter, return type, parent and constructor parameter.
- `Scala3TreePicklerTest`: `TYPEREF Base -> TERMREFpkg <empty>` and the same-package alias shape through `TERMREF <module> -> TERMREFpkg <empty>`.

Results (offline, worktree detached at de4a63e2, force36 init script): kettle-model 256/0 failed, kettle-metadata-frontend 165/0, kettle-mapper 537/0, `Scala3TreePicklerTest` 75/0, `IrModuleExtractorTest` 54/0; `compileKotlin compileTestKotlin` for all modules BUILD SUCCESSFUL. No separate base-worktree parity run: no existing case changed outcome (all suites green, only the added cases are new).

## Deviations

- Files outside the plan list edited because the sealed `when` or the producer path forced it: `SealedHierarchySynthesis.kt` (exhaustive `when` over `KTypeRef.Shape`), `MetadataTypeMapperImpl.kt` (the metadata producer for every parameter/return/parent type). No other plan of wave 15 (33) touches them.
- Production edits were made before the tests were committed (single commit as instructed), so RED was not recorded separately; the new tests do not compile against the previous model (no `inEmptyPackage`).
- The pickler golden bytes were not compared against scalac output from this session; the case asserts the measured SPIKE-C shape (`<empty>` simple name, TERMREFpkg). A pinned-compiler fixture belongs with plan 58's fixtures.

## What still fails after this lands

Every package-less Kotlin file is still refused as UNNAMED_PACKAGE (ModuleMapping.kt). Plan 58 must also switch the remaining nullable-package `Scala3TypeRef(pkg, name)` producers to `Scala3TypeRef.inPackage`: `CompanionSynthesis.kt` (lines 45, 129) and `RuntimeBackingSpecBuilders.kt` (line 596), neither of which is in this plan's file list.
