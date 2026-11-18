# 224-01 summary

`Scala3SourceUnit` is a sealed interface with three variants (`Scala3ClassUnit`, `Scala3ObjectUnit`, `Scala3ClassAndObjectUnit`), and the mapper builds the variants directly. A transitional `Scala3SourceUnit(...)` factory keeps the roughly 218 test constructions compiling until plans 224-03 and 224-04 migrate them and 224-05 deletes it.

PR: https://github.com/halotukozak-com/kettle/pull/189 (branch `refactor/sealed-source-unit-variants`, not merged, CI not yet reported when this was written).

## Commits
- `cc224ead2` test: specify the sealed source unit variants (RED).
- `1100bcafd` refactor: sealed interface with three variants, transitional factory, "neither" require removed.
- `94c3d9f1d` refactor: mapper builds variants (CompanionSynthesis, NestedClassRouting, ModuleMapping facade); `asFacadeUnit()` replaces `isFacadeUnit`.

## Measured on origin/main
5 constructions in main (1 declaration, 4 producers), 218 in tests, 3 `.copy(objectDef=...)` sites (all in ModuleMapping), 6 unit `objectDef` unwraps in production; this plan removes the 3 in ModuleMapping.

## Tests run (targeted only)
`:kettle-model:test --tests '*Scala3TreeTest'` 90 pass; `:kettle-mapper:test` CrossFileToplevelMergeTest 16 pass, CompanionFactoryRelocationTest 17 pass. Compile only: model, mapper and tasty-emitter test sources. Emitted-bytes and test-count checks were left to CI.

## Residuals
ModuleMapping keeps two failing `checkNotNull(<re-read unit> as? Variant)` branches (`facadeUnitAt`, companion target re-read); they check the variant, not `objectDef`. The grep gate (at most 1 `checkNotNull(...unit.objectDef`) passes with 0.

No deviations. IDIOM-07 is not in REQUIREMENTS.md; plan 1 of 5, so not complete.
