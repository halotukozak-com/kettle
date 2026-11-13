# Phase 149 Plan 06: NestedClassRouting.renamed on DeepRecursiveFunction Summary

The local `KTypeRef.renamed` inside `promoteOuterTypeParams` (census row 10, type-argument axis) now runs as a local `val renamedRef = DeepRecursiveFunction<KTypeRef, KTypeRef>` closing over `renames`; `fun KTypeRef.renamed(): KTypeRef = renamedRef(this)` stays as a one-line wrapper, so both call sites are untouched.

## Decision (Task 1, checkpoint:decision)
The blocker is lifted: the user's former uncommitted change to `NestedClassRouting.kt` landed in 4bd3dc62 (`git log -- <file>` shows it as the latest commit; `git status --short` prints nothing for the file). Option `wait-resolved` applies; the worktree-rebase option was not used. The file is therefore synced in the main tree like any owned path, and there is no pending hand-merge.

## RED / GREEN (STACK_BYTES = 262144, DEPTH = 20000)
Test: `NestedClassMappingTest."promoting an outer type parameter renames a bound nested 20000 deep on a 256 KiB stack"` (calls the internal `promoteOuterTypeParams` directly with an owner whose `T` bound is a List chain 20000 deep ending in `T`, and an inner class that declares its own `T`, so `renames` is non-empty; assertions are an iterative depth count and the leaf renamed to `TOuter`).
RED on unmodified code (worktree, filtered run): `java.lang.StackOverflowError`, top frames `Collections$SingletonList.iterator` in `NestedClassRoutingKt.promoteOuterTypeParams$renamed`. One RED run, not 5 of 5.
GREEN after conversion: filtered run BUILD SUCCESSFUL, then full `:kettle-mapper:test --rerun` BUILD SUCCESSFUL, tests=445, failures=0, errors=0, skipped=0.

## Parity (per-testcase diff vs 149-BEFORE/kettle-mapper.tsv, `--allow-new-class` NestedClassMappingTest, DeepNestingMappingTest, Scala3TypeMappingTest)
Exit 0. Only NEW lines: this plan's depth test plus the five depth tests of earlier plans (DeepNestingMappingTest x2, Scala3TypeMappingTest x3). Nothing flipped or missing.

## Verbatim check
`git diff -w` read. Non-verbatim edits: `renamed` body moved into the lambda with `this` -> `ref.` qualification, the `if` expression wrapped in braces over several lines (120 columns), and `it.renamed()` -> `callRecursive(it)`. No `verify_verbatim_move.py` (script does not exist in the repo).

## Deviations
Uses the stdlib one-argument `DeepRecursiveFunction` directly (no extra-argument helper needed). RED measured once. Config-cache check not needed (no build file edit). One stray gradle invocation ran in the main tree by mistake (a failed `cd` in an earlier command): it only wrote ignored build outputs, no tracked file changed.

## Known Stubs
None.
