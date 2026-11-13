# Phase 149 Plan 13: test-support recursion on DeepRecursiveFunction and residual census Summary

The three kettle-compiler-plugin test-support nested-class walks (`allClasses.flatten`, `KModuleNormalizer.normalizeClass`, `classIn.search`) now run as `DeepRecursiveFunction`, each with a RED/GREEN depth test; every other census row owned by this plan is restated keep (a) in `149-RESIDUAL.md`; the second census pass found no new convert row (outcome is NOT BLOCKED-NEEDS-PLAN).

## Changes
- `IrProbeSupport.kt`: `allClasses` local `flatten` is a local `DeepRecursiveFunction<KClassDecl, List<KClassDecl>>`; the `::flatten` function references became lambdas.
- `DifferentialSupport.kt`: `classIn` local `search` is a local `DeepRecursiveFunction<List<KClassDecl>, KClassDecl?>` closing over `simpleName`; `return` became `return@DeepRecursiveFunction`.
- `KModuleNormalizer.kt`: `normalizeClass` (private, 1-arity, no default/override/context, so protocol rule 7 applies) is `private val normalizeClassFunction` plus `private val normalizeClass: KClassDecl.() -> KClassDecl = normalizeClassFunction.asExtension()`; `normalizeFile` calls `it.normalizeClass()`. Public `normalize`, `describe`, `allClasses`, `classIn`, `normalizeStandaloneClass` signatures unchanged. The object's only initialisers are these two vals, declared before any use; nothing calls them during initialisation (module suite green).
- `DeepSupportRecursionTest.kt` (new): three depth tests on `onSmallStack(262144)`, chain built iteratively with `fold`, assertions on counts and name strings only.
- `149-RESIDUAL.md` (new): converted rows, 61 keep rows with reasons, second-pass method and result, D5/D6 out-of-scope lists.

## RED / GREEN (STACK_BYTES = 262144, DEPTH = 20000)
RED against the unmodified support code (worktree, filtered run `--tests 'dev.kettle.plugin.support.DeepSupportRecursionTest'`, 3 tests, 3 failed), all `java.lang.StackOverflowError`:
- `allClasses flattens a nested class chain 20000 deep on a 256 KiB stack`
- `KModuleNormalizer normalize keeps a nested class chain 20000 deep on a 256 KiB stack`
- `classIn finds the deepest class of a nested chain 20000 deep on a 256 KiB stack` (trace: repeated `DifferentialSupportKt.classIn$search(DifferentialSupport.kt:50)`)
Final pair 20000 / 262144 for all three. One RED run per function, not 5 of 5 repeats. My first test version had two off-by-one expected counts, so the first GREEN attempt failed on the assertion (not on a stack overflow); the expectations were corrected, the RED evidence above is from the first version where the overflow occurs inside the production call before any assertion.
GREEN after conversion: filtered run BUILD SUCCESSFUL, 3 passed.

## Parity (`149-junit-tsv.py diff` vs `149-BEFORE/kettle-compiler-plugin.tsv`, `--allow-new-class DeepIrNestingTest --allow-new-class DeepSupportRecursionTest`)
Full `:kettle-compiler-plugin:test --rerun --continue`: BUILD SUCCESSFUL (15 m 4 s), tests=751, failures=0, errors=0, skipped=0 (746 baseline + 2 from 149-12 + 3 new). Diff exit 0: exactly the five NEW testcases, nothing flipped or missing. Only the default `test` task ran; the per-Kotlin-line `testKt19..24` legs were not run locally (CI).

## Verbatim check
`scripts/verify_verbatim_move.py` does not exist; `git diff -w` read. Non-verbatim edits: wrapping in `DeepRecursiveFunction { ... }` with indentation shift; recursive calls as `callRecursive`; `return` as `return@DeepRecursiveFunction`; `::flatten`/`::normalizeClass` references as lambdas / `it.normalizeClass()`; the trailing `return null` as `return@DeepRecursiveFunction null`.

## Disposition
Rows 37, 38, 39: converted. Other 61 rows owned by this plan (kettle-testkit `ClassFileFacts.read` row 269 and `ConsumerJarOracle.compile` row 270 included, plus consumer, consumer-support, gradle-plugin, metadata-frontend, tasty-emitter, kettle-util rows): keep (a), confirmed by reading, reasons in `149-RESIDUAL.md`.

## Second census pass
Seed script re-run (131 hits, 4 not in the census: `ClassFactsMatchers.shouldHaveMethod/shouldNotHaveMethod/shouldHaveField/shouldNotHaveField`, delegating overloads, keep (a)); a fresh call-graph scan over every `.kt` file (33 hits not in the census, all read: 6 are the D5 test-class-local helpers, the rest name collisions, fixture string text, or non-recursive calls); grep for `generateSequence`, `sequence {}`, hand-written `toString`/`equals`/`hashCode`. New convert rows: 0. Details in `149-RESIDUAL.md`. The scan is a heuristic over-approximation by name (it does not model types), so it can miss a recursion that goes through an interface/override dispatch to a differently named method; it cannot prove absence.

## Out of scope (not touched)
D5 (9 test-class-local helpers) and D6 (compiler-generated data-class recursion) are listed in `149-RESIDUAL.md` for the final report and the user decision.

## Deviations
Configuration-cache check not applicable (no build file edit). Pre-existing compiler warnings untouched. The user-owned dirty files `ContextParameterIrProbeTest.kt` and `ExtensionReceiverIrProbeTest.kt` were not touched.

## Known Stubs
None.
