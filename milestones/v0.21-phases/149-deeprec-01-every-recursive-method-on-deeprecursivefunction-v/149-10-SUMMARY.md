# Phase 149 Plan 10: NameTableWriter.qualified on DeepRecursiveFunction Summary

`NameTableWriter.qualified` (dotted-name axis) now runs as a private `DeepRecursiveFunction<NonEmptyString?, Int>` class property closing over the writer instance; the public `qualified(dottedName)` is a one-line wrapper with its original signature and KDoc.

## Changes
- `NameTableWriter.kt`: `qualifiedFunction` declared right after `interned` (before `init`, which only calls `utf8`); body moved verbatim with the recursive call as `callRecursive(...)`. `when` stays the lambda result, so no `return@DeepRecursiveFunction`.
- `pickle/DeepNameTableTest.kt` (new): one depth test, a 20000-segment dotted name on `onSmallStack(262144)`, asserting the flat `writer.size == DEPTH + 1`.

## RED / GREEN (STACK_BYTES = 262144, DEPTH = 20000)
RED against unmodified production code (worktree, filtered run): `qualified interns a dotted name 20000 segments deep on a 256 KiB stack` failed with `java.lang.StackOverflowError` (single run, not 5 of 5). GREEN after conversion: filtered run BUILD SUCCESSFUL, then full `:kettle-tasty-emitter:test --rerun` BUILD SUCCESSFUL, tests=751, failures=0, errors=0, skipped=0.

## Parity (per-testcase diff vs 149-BEFORE/kettle-tasty-emitter.tsv)
With `--allow-new-class dev.kettle.emitter.pickle.DeepNameTableTest --allow-new-class dev.kettle.emitter.classfile.DeepRuntimeBackingSpecTest`: exit 0. NEW rows are exactly the one depth test of this plan and the two from 149-09; nothing flipped or missing.

## Verbatim check
`git diff -w` read (`scripts/verify_verbatim_move.py` does not exist). Non-verbatim: wrapped in `DeepRecursiveFunction { dottedName -> ... }` with indentation shift; `qualified(NES(...))` became `callRecursive(NES(...))`. The c7e303e4 change was inspected conceptually only, not blind-reverted.

## Disposition
- `NameTableWriter.qualified`: converted.
- `TastyFileWriter.assemble` / `uuidBytes`, `TastyAttributionPass.run`: keep (a), not edited.

## Deviations
None. The foreign `QualifiedRef.kt` / `MinimalClassDef.kt` diffs do not touch the type used here (`NonEmptyString`). Configuration-cache check not applicable (no build file edit).

## Known Stubs
None.
