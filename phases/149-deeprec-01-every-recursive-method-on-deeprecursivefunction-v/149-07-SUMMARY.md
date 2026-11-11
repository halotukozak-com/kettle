# Phase 149 Plan 07: MetadataTypeMapperImpl mutual group on DeepRecursiveFunction Summary

The five-function mutual group of `MetadataTypeMapperImpl` (census rows 11-15) now runs as five private `DeepRecursiveFunction` class properties cross-calling through `callRecursive`; the public `KmType.toKotlin()` signature (`context(location, scope)`) and the `MetadataTypeMapper` interface are unchanged.

## Decision (Task 1, checkpoint:decision)
No decision was supplied by the orchestrator; per the auto-mode rule the first option (`target-bundle`) was taken. `derive` was rejected on inspection: `packageName` comes from `splitClassName(name)` and `classifierRef` is also called with a `TypeAlias` classifier name, so deriving it is not provably identical.

## Changes
- Two private classes next to the impl: `TypeMappingContext(location, scope)` and `ResolvedTarget(packageName, kmClass)`.
- `toKotlinFunction`: DeepRecursiveFunction2<KmType, TypeMappingContext, KTypeRef>; `override fun KmType.toKotlin()` is a one-line wrapper building the bundle.
- `classifierRefFunction`: DRF3<ClassName, KmType, TypeMappingContext, KTypeRef>.
- `typeArgumentsOfFunction`: DRF3<KmType, ResolvedTarget, TypeMappingContext, List<KTypeRef>>.
- `abbreviationOfFunction`: DRF2<KmType, TypeMappingContext, KTypeAbbreviation?>.
- `valueClassUnderlyingOfFunction`: DRF2<KmClass, KSourceLocation, KTypeRef?>; builds a fresh `TypeMappingContext(location, ownScope)` for the re-entry into `toKotlinFunction`.
- `toKotlinFunction` and `classifierRefFunction` bodies open with `context(bundle.location, bundle.scope) { ... }` (they use `typeParameterRef` / `diagnostics.skip`). The other three need no context.
- The private non-group helpers (`typeParameterRef`, `isKotlinAny`, `expandsToPlatformClass`) are untouched. The two non-recursive `toKotlin` overloads (KmTypeParameter, KmValueParameter; census rows 57-58, keep (a)) are untouched.
- The vals are declared after the top-level tables and nothing in construction calls them; module test run is green.
- KDoc links `[abbreviationOf]` / `[classifierRef]` renamed to the new property names.

## RED / GREEN (STACK_BYTES = 262144, DEPTH = 20000)
RED against unmodified production code (worktree, filtered run): `a type-argument chain 20000 deep maps on a 256 KiB stack` failed with `java.lang.StackOverflowError`. Single RED run, not repeated 5 of 5. GREEN after conversion, then full `:kettle-metadata-frontend:test --rerun`: BUILD SUCCESSFUL, tests=153, failures=0, errors=0, skipped=0.

Only the type-argument axis has a depth test. The abbreviation axis (`abbreviatedType` arguments) and the value-class-underlying axis have no test: reaching them needs a local alias / value-class fixture with deep nesting and no seam exists in `MetadataFixtures.kt`; they are converted by the same mutual-group mechanism but their depth is not proven separately.

## Parity (per-testcase diff vs 149-BEFORE/kettle-metadata-frontend.tsv, `--allow-new-class dev.kettle.metadata.DeepTypeNestingExtractionTest`)
Exit 0: exactly one NEW testcase, nothing flipped or missing. After the final comment-only rewrap of one line, a filtered re-run (DeepTypeNestingExtractionTest, AbbreviatedTypeAliasTest, ValueClassMetadataExtractionTest, MetadataTypeMappingTest) was green; the full module was not re-run after that edit.

## Verbatim check
`git diff -w` read (no `verify_verbatim_move.py` run). Non-verbatim: `this` -> `type`; recursive calls -> `callRecursive(...)` (`it.type?.toKotlin()` -> `projection.type?.let { callRecursive(toKotlinFunction, it, bundle) }`); `return` -> final expression or `return@DeepRecursiveFunction`; `with(ownScope) { param.type.toKotlin() }` -> `callRecursive(toKotlinFunction, param.type, TypeMappingContext(location, ownScope))`; bodies re-indented; one comment line rewrapped for 120 columns; `typeArgumentsOf`'s `packageName`/`target` read from `ResolvedTarget` at body start.

## Deviations
Decision taken without an explicit answer (see above). Configuration-cache check not needed (no build file edited).

## Known Stubs
None.
