# Phase 149 Plan 08: MetadataClassExtractor.extractClass on DeepRecursiveFunction Summary

`MetadataClassExtractor.extractClass` (census row 16, nested-class axis) now runs as a private class-property `DeepRecursiveFunction3<KotlinClassFile, KmClass, OwnerContext, KClassDecl?>`; the public signature, defaults and call syntax are unchanged and `MetadataModuleExtractor.kt` is untouched.

## Decision (Task 1, checkpoint:decision)
No decision was supplied by the orchestrator; per the auto-mode rule the first option (`nesting-bundle`) was taken: a private nested class `OwnerContext(ownerInternalName, outerScope)` bundles the two trailing parameters, giving arity 3.

## Changes
- `extractClass(...)` is a one-line wrapper: `extractClassFunction(classFile, kmClass, OwnerContext(ownerInternalName, outerScope))`.
- `extractClassFunction` opens with the two bundle fields as locals, then the original `context(locationOf(...)) { ... context(outerScope.push(...)) { ... } }` body. The nested walk inside the inline `mapNotNull` calls `callRecursive(resolved.classFile, nestedKmClass, OwnerContext(classInternalName, contextOf<TypeParameterScope>()))`.
- Declared as a class property after the constructor properties; nothing in construction calls it (module suite green).
- `MetadataModuleExtractor.extract` (not recursive) and `processEntries` (`tailrec`, census D4) are keep rows, not edited.

## RED / GREEN
Pair for this axis: STACK_BYTES = 262144, DEPTH = 2000. The 20000 pair of the probe is not usable here: the fixture is a jar whose level-k entry name and constant pool carry a name of about 2k characters, so 20000 levels would write about 400 MB of names. 2000 levels overflow the plain version on 256 KiB.

RED against unmodified production code (worktree, filtered run): `a nested-class chain 2000 deep extracts on a 256 KiB stack` failed with `java.lang.StackOverflowError` (the XML trace shows 279 `extractClass` frames before the 1024-frame trace cut). One RED run, not 5 of 5.
GREEN after conversion: full `:kettle-metadata-frontend:test --rerun` BUILD SUCCESSFUL, tests=154, failures=0, errors=0, skipped=0.

The test (`DeepNestedClassExtractionTest`) uses no production seam: it writes a temp jar with 2001 generated classes (`deep/Level`, `deep/Level$N`, `deep/Level$N$N`, ... each with a real `@kotlin.Metadata` written by `KotlinClassMetadata.Class`), indexes it with `ClasspathIndex.of`, and calls `extractClass`; the assertion counts the nested chain iteratively (no deep `equals`).

## Parity (per-testcase diff vs 149-BEFORE/kettle-metadata-frontend.tsv, `--allow-new-class dev.kettle.metadata.DeepNestedClassExtractionTest --allow-new-class dev.kettle.metadata.DeepTypeNestingExtractionTest`)
Exit 0: NEW lines are only the two depth tests (this plan's and plan 149-07's), nothing flipped or missing; tests=154 = 153 + 1.

## Verbatim check
`git diff -w` read (no `verify_verbatim_move.py`: the script does not exist in the repo). Non-verbatim edits: wrapper plus bundle locals; `return` -> `return@DeepRecursiveFunction` (two sites); the recursive call -> `callRecursive(..., OwnerContext(...))`; body re-indented by 8 spaces; to stay within 120 columns after the re-indent, several comment lines and expressions were rewrapped, and one condition gained a local (`val position = decl.name.toString() to decl.valueParameters.size`, then `position in primitiveBoundOverridePositions`), which is semantically identical.

## Deviations
Decision taken without an explicit answer (see above); DEPTH 2000 instead of 20000; RED measured once. Configuration-cache check not needed (no build file edit).

## Known Stubs
None.
