# Phase 149 Plan 11: Scala3TreePickler, AstDecoder and AstQueries on DeepRecursiveFunction Summary

All 15 census rows of this plan (pickler type-nesting, owner-chain and nested-object groups; test decoder and queries) now run as `DeepRecursiveFunction`; public/private wrapper signatures (defaults included) are unchanged.

## Decision (Task 1)
`param-objects` was chosen autonomously by the orchestrator (the user was absent), not by the user. Two private data classes next to the pickler: `SelfBoundLabels(selfName, classLabel, selfLabel)` (selfBoundType becomes DeepRecursiveFunction3) and `SelfAwareMode(methodTypeParamLabels, semantic)` (selfAwareTypeRef/selfAwareApplied become DeepRecursiveFunction3 each).

## Changes
- `Scala3TreePickler.kt`: class-property vals `moduleClassFunction` (2), `nestedObjectMembersFunction` (1) with a local `companionMembers` DeepRecursiveFunction2, local `refs` in `boundReferencesSelf`, `selfBoundTypeFunction`, `typeRefFunction` + `appliedTypeFunction` (3 each), `ownerReferenceFunction` / `ownerModuleTypeRefFunction` / `qualifierFunction`, `selfAwareTypeRefFunction` + `selfAwareAppliedFunction`. Wrappers `moduleClass`, `selfBoundType`, `typeRef`, `ownerReference`, `qualifier`, `selfAwareTypeRef`, `selfAwareApplied` keep name and signature. `nestedObjectMembers`, `appliedType`, `ownerModuleTypeRef` have no wrapper: their only callers are inside the same group (an unused private wrapper would warn). Siblings are reached by `callRecursive(sibling, a, b, c)` / `sibling.callRecursive(x)`. Mutual vals carry explicit types.
- `AstDecoder.kt`: `collectFunction`, `renderNodeFunction`, `readNodeFunction` (read order of the TastyReader unchanged; the body has only inline lambdas: `runCatching`, `require`). Wrappers `collect`, `renderNode`, `readNode` keep signatures.
- `AstQueries.kt`: local `visit` is a local DeepRecursiveFunction; `flatTags` signature unchanged.
- `DeepTreePicklerTest.kt` (new): 6 depth tests, DEPTH 20000 on `onSmallStack(262144)`, flat assertions only (byte count, tag counts, rendered length).

## RED / GREEN (STACK_BYTES = 262144, DEPTH = 20000)
RED against the unmodified pickler (worktree, filtered run, 5 tests, 5 failed), all `java.lang.StackOverflowError`:
- value type nested through type arguments (typeRef/appliedType)
- method result type nested through type arguments (selfAwareTpt/selfAwareApplied/selfAwareTypeRef)
- self-referencing class bound (boundReferencesSelf/refs, selfBoundType)
- value type under an owner chain (ownerReference/ownerModuleTypeRef/qualifier)
- standalone nested objects (moduleClass/nestedObjectMembers/companionMembers)
GREEN after pickler conversion: filtered run BUILD SUCCESSFUL.
Decoder test added afterwards against the unmodified decoder/queries: RED `StackOverflowError` at `AstDecoder.readNode` (AstDecoder.kt:151/169/179). After conversion: filtered run BUILD SUCCESSFUL (6 tests).
Final pair per axis: the probed pair, 20000 on 262144 bytes. Single RED run per axis, not 5 of 5 repeats. The decoder test exercises `readNode`, `tags` (collect), `render` (renderNode) and `flatTags` (visit) together, so RED only proves `readNode` overflowed first; the other three are covered by the GREEN flip. The `selfBound` and `selfAware*` paths were not isolated beyond their own tests (the selfAware path is reached via the method-result test; the `selfAwareCtorParamTpt`/`semantic=true` entry has no depth test of its own).

## Parity (per-testcase diff vs 149-BEFORE/kettle-tasty-emitter.tsv)
Full `:kettle-tasty-emitter:test --rerun`: BUILD SUCCESSFUL, tests=757, failures=0, errors=0, skipped=0 (751 + 6 new). Diff with `--allow-new-class` for DeepTreePicklerTest, DeepNameTableTest, DeepRuntimeBackingSpecTest: exit 0; NEW rows are exactly the 6 of this plan plus the 3 from 149-09/10; nothing flipped or missing. Golden/ground-truth pickle tests stay green, so the TASTY bytes did not change.

## Verbatim check
`git diff -w` read (`verify_verbatim_move.py` does not exist). Non-verbatim edits: wrapping in `DeepRecursiveFunction { ... }` with indentation shift; recursive calls as `callRecursive`; `return` as `return@DeepRecursiveFunction`; `val (selfName, classLabel, selfLabel) = labels` / `mode.` field reads for the parameter objects; in `nestedObjectMembers` the final `return paired + standaloneNested` is the lambda result; `moduleClass` final `return lengthFramedPicked(...)` became `return@DeepRecursiveFunction`. KDoc stays on the wrappers/vals. `defDef` untouched (no hunk inside it).

## Disposition (15 rows)
`moduleClass`, `nestedObjectMembers` (+ `companionMembers`), `refs`, `selfBoundType`, `typeRef`, `appliedType`, `ownerReference`, `ownerModuleTypeRef`, `qualifier`, `selfAwareTypeRef`, `selfAwareApplied`, `AstDecoder.collect`, `renderNode`, `readNode`, `AstQueries.visit`: converted. `Scala3TreePickler.defDef`: keep (a), not edited.

## Deviations
Three wrappers omitted as described. Configuration-cache check not applicable (no build file edit). Pre-existing compiler warnings in test sources untouched.

## Known Stubs
None.
