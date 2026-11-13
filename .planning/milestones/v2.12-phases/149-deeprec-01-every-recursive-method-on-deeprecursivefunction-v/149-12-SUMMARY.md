# Phase 149 Plan 12: IrModuleExtractor recursion on DeepRecursiveFunction Summary

`IrModuleExtractor.extractClass` (nested-class axis) and `IrType.toKotlin` (type-argument and value-class-underlying axes) now run as private class-property `DeepRecursiveFunction`s; both original private signatures stay as thin wrappers.

## Decision (Task 1, checkpoint:decision)
No answer was supplied; the first option (`site-bundle`) was taken: a private class `ExtractionSite(pkg, file)` bundles the two unchanging parameters, giving `DeepRecursiveFunction3<IrClass, ExtractionSite, NonEmptyString?, KClassDecl?>`. `extractClass(pkg, irClass, file, ownerInternalName = null)` keeps its signature, default and KDoc and delegates in one line.

## Changes
- `IrModuleExtractor.kt`: `extractClassFunction` (body inside `nullable { }`, nested call `callRecursive(it, site, classInternalName)` from the inline `mapNotNull`); `toKotlinFunction: DeepRecursiveFunction<IrType, KTypeRef>` with body in `with(ref) { }`, three recursive sites (star-substitute path, non-substitute path, value-class underlying) via `toKotlinFunction.callRecursive(...)` inside inline `let`/`mapNotNull`; the two `return`s became `return@DeepRecursiveFunction`. `IrType.toKotlin()` is now `toKotlinFunction(this)`. Nothing initialised earlier calls either val (module suite green).
- `build.gradle.kts`: `testImplementation(testFixtures(project(":kettle-util")))`. Configuration-cache check: no problems, only "Configuration cache entry stored."
- New `DeepIrNestingTest` (no production seam): captures real IR for a tiny fixture, then mutates the IR objects directly (a parameter type wrapped 20000 times in `Box<...>`; 2000 `IrClass` nodes built with `buildClass` chained under `Spine`) and runs `IrModuleExtractor().extract` on `onSmallStack(262144)`; assertions count depth iteratively.

## RED / GREEN (STACK_BYTES = 262144)
Pairs: type arguments DEPTH = 20000; nested classes DEPTH = 2000 (IR class building is cheap but 2000 already overflows plain recursion; not raised further).
RED on unmodified production code (worktree, filtered run, 2 tests, 2 failed), both `java.lang.StackOverflowError`:
- `a nested class chain 2000 deep extracts on a 256 KiB stack`
- `an IrType nested through type arguments 20000 deep converts on a 256 KiB stack` (trace: repeated `IrModuleExtractor.toKotlin(IrModuleExtractor.kt:633)`)
One RED run each, not 5 of 5.
GREEN: filtered run BUILD SUCCESSFUL; full `:kettle-compiler-plugin:test --rerun --continue` BUILD SUCCESSFUL (18m), tests=748, failures=0, errors=0, skipped=0 (746 baseline + 2).

## Parity (`149-junit-tsv.py diff` vs 149-BEFORE/kettle-compiler-plugin.tsv, `--allow-new-class dev.kettle.plugin.ir.DeepIrNestingTest`)
Exit 0: exactly the two NEW depth testcases, nothing flipped or missing. Only the default `test` task was run; the per-Kotlin-line `testKt19..24` legs were not run locally (CI).

## Verbatim check
`scripts/verify_verbatim_move.py` does not exist; bodies re-read via diff. Non-verbatim edits: re-indentation; `pkg`/`file` read from `site` at the top of the extractClass body; `with(ref)` for the toKotlin body; recursive calls to `callRecursive`; `return` to `return@DeepRecursiveFunction`; `it.typeOrNull?.toKotlin()` rewritten as `?.let { callRecursive(it) }` (and `argument ->` named in the `mapNotNull` lambda).

## Seed rows disposition
`extractClass`, `IrType.toKotlin`: converted. `IrTypeParameter.toKotlin`, `IrValueParameter.toKotlin`: keep (a), not edited (they call the IrType overload through the wrapper, no path back to themselves).

## Deviations
Decision taken without an explicit answer; nested-class DEPTH 2000; RED measured once; no verify_verbatim_move.py.

## Known Stubs
None.
