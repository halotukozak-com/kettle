# Phase 149 Plan 05: FunctionMapping type-parameter reference checks on DeepRecursiveFunction Summary

`KTypeRef.referencesTypeParam` and `KTypeRef.referencesOtherTypeParam` now run as private `DeepRecursiveFunction3<KTypeRef, NonEmptyString, KotlinToScala3Mapper, Boolean>` vals (`referencesTypeParamRecursive`, `referencesOtherTypeParamRecursive`); the `context(mapper)` wrappers keep their signatures, KDoc and call syntax.

## Changes
- `FunctionMapping.kt`: two wrappers delegate to the vals via `invoke(this, paramName, mapper)`; recursion is `callRecursive(arg, paramName, mapper)` inside `typeArguments.any {}`. Imports added: `DeepRecursiveFunction3`, `callRecursive`, `invoke`. Vals are not read during file initialisation.
- `DeepNestingMappingTest` (new): one depth test per function (true and false answers each), DEPTH 20000 on `onSmallStack(262144)`, leaf is a type-parameter ref; assertions are plain booleans.

## RED / GREEN (STACK_BYTES = 262144, DEPTH = 20000)
RED on unmodified code (worktree, filtered run, 2 tests, 2 failed), both `java.lang.StackOverflowError`:
- `referencesTypeParam finds a parameter at the end of a type-argument chain 20000 deep on a 256 KiB stack` (top frame `Collections.singletonIterator`)
- `referencesOtherTypeParam finds another parameter at the end of a chain 20000 deep on a 256 KiB stack` (top frame `FunctionMappingKt.referencesOtherTypeParam`, FunctionMapping.kt:767)
GREEN: full `:kettle-mapper:test --rerun`, BUILD SUCCESSFUL, tests=444, failures=0, errors=0, skipped=0. Single RED run per test (not 5 of 5); pair is the probed one.

## Parity (diff vs 149-BEFORE/kettle-mapper.tsv, `--allow-new-class` DeepNestingMappingTest and Scala3TypeMappingTest)
Exit 0. BEFORE 439, after 444: exactly the 2 new depth tests plus the 3 depth tests of plan 149-04; nothing flipped or missing.

## Disposition
- `referencesTypeParam`, `referencesOtherTypeParam`: converted.
- `toScala3` overloads (FunctionMapping.kt) and ModuleMapping.kt: keep (a), delegate to the differently-typed `KTypeRef.toScala3`; not edited.

## Verbatim check
`git diff -w` read (no `verify_verbatim_move.py`: not in the repo). Only edits: `typeArguments` -> `ref.typeArguments`, recursive call -> `callRecursive(arg, paramName, mapper)`, lambda wrapping/indent.

## Deviations
None. Configuration-cache grep not applicable (no build file edit).

## Known Stubs
None.
