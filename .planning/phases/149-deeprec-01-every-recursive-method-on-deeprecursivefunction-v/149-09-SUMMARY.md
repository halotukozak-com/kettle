# Phase 149 Plan 09: runtime-backing spec recursion on DeepRecursiveFunction Summary

`RuntimeBackingSpecBuilders.nestedSpecsFor` and `standaloneNestedModuleSpecsFor` (mutual pair, plus the direct companion self-call) now run as two private `DeepRecursiveFunction<Scala3ObjectDef, List<RuntimeBackingSpec>>` vals; the private wrappers keep their names, signatures and KDoc.

## Changes
- `RuntimeBackingSpecBuilders.kt`: `nestedSpecsForFunction` and `standaloneNestedModuleSpecsForFunction` (explicit property types are required: the mutual forward reference makes inference fail). Siblings are reached through `fn.callRecursive(arg)`, the companion branch through `nestedSpecsForFunction.callRecursive(it)`. Neither val is read during file initialisation (only `allFor` reaches them at call time); module suite green.
- `DeepRuntimeBackingSpecTest`: two depth tests through `RuntimeBackingSpec.allFor` (no production seam added): a standalone nested-object chain (the mutual path) and a nested case class + companion chain (the direct companion self-call plus the mutual call), both DEPTH 20000 on `onSmallStack(262144)`, asserting `specs.size == DEPTH + 1` (flat list, no deep equals).

## RED / GREEN (STACK_BYTES = 262144, DEPTH = 20000)
RED against unmodified production code (worktree, filtered run, 2 tests, 2 failed): both `java.lang.StackOverflowError`
- `allFor builds a spec per standalone nested object in a chain 20000 deep on a 256 KiB stack`
- `allFor builds a spec per nested case class in a companion chain 20000 deep on a 256 KiB stack`
GREEN after conversion: filtered run BUILD SUCCESSFUL, then full `:kettle-tasty-emitter:test --rerun` BUILD SUCCESSFUL, tests=750, failures=0, errors=0, skipped=0. Final pair is the probed one; a single RED run per test (not 5 of 5 repeats). The reported top frames of the overflow are in `JvmErasure`/`dottedName` (already converted, hit at the end of the deep stack), not proof that the plain nested*SpecsFor frames are the deepest; the RED-then-GREEN flip on the same test is the evidence.

## Parity (per-testcase diff vs 149-BEFORE/kettle-tasty-emitter.tsv, `--allow-new-class dev.kettle.emitter.classfile.DeepRuntimeBackingSpecTest`)
Exit 0: exactly the two NEW depth testcases, nothing flipped or missing; tests=750.

## Verbatim check
`git diff -w` read (no `verify_verbatim_move.py`: the script does not exist in the repo). Bodies are unchanged apart from: wrapping in `DeepRecursiveFunction { objectDef -> ... }` with indentation shift; `nestedSpecsFor(nested)` / `nestedSpecsFor(it)` / `standaloneNestedModuleSpecsFor(objectDef)` replaced by `<fn>.callRecursive(...)`. The final expression stays the lambda result, so no `return@DeepRecursiveFunction` was needed (the original `return`-free nested body; the standalone body's original last expression is the `flatMap` result).

## Seed rows disposition
- `standaloneNestedModuleSpecsFor`, `nestedSpecsFor`: converted.
- `RuntimeBackingSpec.isEmpty`, `EnumRuntimeBacking.moduleClass`, the `ClassFileEditor.kt` and `InlineBodyTransplantRuntimeBacking.kt` visitor overrides: keep (a), not edited, per the plan/census verdicts (delegates to differently-typed ASM wrappers / non-recursive); not re-audited here.

## Deviations
Explicit property types on the two vals (compiler requirement). No `verify_verbatim_move.py` run. Configuration-cache grep not applicable (no build file edit).

## Known Stubs
None.
