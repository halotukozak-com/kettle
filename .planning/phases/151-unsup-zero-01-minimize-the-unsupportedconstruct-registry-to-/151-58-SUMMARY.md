---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 58
subsystem: mapper, emitter, docs
tags: [UNNAMED_PACKAGE, empty-package, lift]
requirements: [UNSUP-ZERO-01]
status: complete locally; CI-PENDING (no push)
completed: 2026-11-12
---

# Phase 151 Plan 58: lift UNNAMED_PACKAGE Summary

A package-less Kotlin file is now mapped, pickled (`<empty>`) and run end to end; the `UNNAMED_PACKAGE` refusal and its registry entry are gone.

## What landed

- `ModuleMapping.kt`: the UNNAMED_PACKAGE raise in `KFileDecl.toScala3` removed.
- Producers switched from the nullable-package `Scala3TypeRef(pkg, ...)` to `Scala3TypeRef.inPackage`: `CompanionSynthesis.kt` (owner of the companion handle, enum self type, case-class and value-class companion self types), `ClassDefMapping.kt` (class self type, same nullable `pkg`), `RuntimeBackingSpecBuilders.kt` (`ownRef`). Files outside the plan list: `ClassDefMapping.kt` (same defect, no other wave-16 plan touches it), `CompanionSynthesis.kt` and `RuntimeBackingSpecBuilders.kt` (requested follow-up of plan 57).
- `UnsupportedFeature.kt`: `UNNAMED_PACKAGE` deleted. ARROW baseline row removed; `UnsupportedFeatureRegistryTest` refusal case removed; docs: summary counts (14 categories, 4 refused), table row removed, default-package section rewritten with the empty-package reach limit.
- Restored from the plan 47 scratchpad: `UnnamedPackageMappingTest` and the six `unsup151-47-*` fixtures (no rebuild needed).

## Grep protocol (`git grep -nw UNNAMED_PACKAGE`, outside .planning, before deletion)

| Hit | Disposition |
|-----|-------------|
| `ModuleMapping.kt` raise | removed |
| `UnsupportedFeature.kt` entry | deleted |
| `UnsupportedFeatureRegistryTest.kt` refusal case | removed (superseded by `UnnamedPackageMappingTest`) |
| `docs/UNSUPPORTED_CONSTRUCTS.md` summary row, table row, section | updated / removed / rewritten |
| ARROW-COVERAGE-BASELINE.md "default (unnamed) package" row (label text) | removed |
| `UnsupportedFeatureTest`, `UnsupportedFeatureMatchersTest`, `expected.warnings` | no hit |

After the change: zero hits outside `.planning`.

## Tests

- RED (before the mapper change): `UnnamedPackageMappingTest` default-package case FAILED (assertion on the refusal), named-package control passed.
- GREEN: `UnnamedPackageMappingTest` 2/2, `UnsupportedFeatureRegistryTest`, `UnsupportedFeature*` in model pass; `:kettle-tasty-emitter:compileKotlin` OK.
- Parity: `:kettle-model:test` 256/0 (unchanged), `:kettle-mapper:test` 538/0 (537 before: +2 restored cases, -1 removed refusal case). No base-worktree snapshot compare.
- Fixtures (offline, force36 init script, discovery filtered to `unsup151-47*` by a temporary local edit that was reverted): all six pass: `empty-package-run`, `empty-package-run-jar`, `empty-package-hierarchy-run`, `-run-jar`, `named-package-consumer` (scalac error `Not found: Plain`), `-jar`.

## Deviations

- Single commit instead of RED then GREEN (orchestrator instruction); RED was verified locally.
- Hierarchy fixtures: the saved `Use.scala` called `Shapes.color().name`, which does not compile. Measured with a throwaway named-package twin: `value name is not a member of Color` there too, so it is an existing enum gap, not an empty-package one. The fixtures now use `Shapes.color() == Color.GREEN` and `expected.check` is `circle2,1,true` (hand-adjusted, not regenerated from a Kotlin-direct run).
- The enum `name` gap should be logged as a candidate engine gap (Kotlin enum `name`/`ordinal` not visible from the Scala view).

## What still fails after this lands

A Scala consumer in a named package cannot name empty-package classes (scalac rule, pinned by `named-package-consumer` fixtures; class (c) by scalac). `ArrowModuleCompileSmokeTest` and the full plugin fixture suite were not run locally: CI-PENDING, prediction: unchanged (the removed baseline row was count 0). Real-library re-measurement: CI-PENDING.
