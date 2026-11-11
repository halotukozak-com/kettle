# Phase 149 Plan 04: Scala3TypeMapping recursion on DeepRecursiveFunction Summary

`Scala3TypeMapping.unrepresentableInfo` and `KTypeRef.toScala3` now run as private `DeepRecursiveFunction<KTypeRef, ...>` (`unrepresentableInfoOf`, `toScala3`); the public wrappers keep their signatures and call syntax.

## Changes
- `kettle-mapper/build.gradle.kts`: `testImplementation(testFixtures(project(":kettle-util")))`.
- `Scala3TypeMapping.kt`: `unrepresentableInfo(ref)` is a one-line wrapper over `unrepresentableInfoOf`; `fun KTypeRef.toScala3() = toScala3(this)` keeps its KDoc over the private `toScala3` function object. `unrepresentableReason` / `unrepresentableConstruct` untouched (they call the wrapper). Both vals are declared after the BUILTINS/NULLABLE_PRIMITIVE_BOXES/PRIMITIVE_ARRAY_ELEMENTS tables and read them at call time; nothing in object init calls them (module test run green).
- `Scala3TypeMappingTest`: three depth tests (type-argument axis, DEPTH 20000, 256 KiB stack): toScala3 maps a List chain (result depth counted iteratively), unrepresentableReason accepts a representable chain, unrepresentableReason refuses a chain whose leaf is a generic value class (reason contains "Box"). The abbreviation (alias) chain was not added as a separate axis: `abbreviation` has the same single-recursion shape and no census row asks for it.

## RED / GREEN evidence (STACK_BYTES = 262144, DEPTH = 20000)
RED against unmodified production code, worktree run of `Scala3TypeMappingTest` (77 tests, 3 failed), all `java.lang.StackOverflowError`:
- `toScala3 maps a type-argument chain 20000 deep on a 256 KiB stack`: top frame `KTypeRef.getDottedName` via `Scala3TypeMapping.unrepresentableInfo(Scala3TypeMapping.kt:257)`
- `unrepresentableReason accepts a representable chain 20000 deep on a 256 KiB stack`: top frame `kotlin.text.indexOf` inside `unrepresentableInfo`
- `unrepresentableReason refuses a chain 20000 deep with an unrepresentable leaf`: same as the first

GREEN after conversion: full `:kettle-mapper:test --rerun`, BUILD SUCCESSFUL, tests=442, failures=0, errors=0, skipped=0.

Final pair is the probed one (20000 / 262144), unchanged: all three tests overflowed on the first RED run. Not re-run 5 of 5 (single RED run with all three tests overflowing; margin not measured).

## Parity (per-testcase diff vs 149-BEFORE/kettle-mapper.tsv, `--allow-new-class dev.kettle.mapper.Scala3TypeMappingTest`)
Exit 0. BEFORE 439 testcases, after 442 (tests=442): exactly the three NEW depth testcases, nothing flipped or missing.

## Verbatim check
`git diff -w` read (no `verify_verbatim_move.py` run). Non-verbatim tokens only: former receiver `this` -> `ref.` qualification (`abbreviation`, `typeArguments`, `isNullable`, `overridesPrimitiveGenericSupertypeMember`, `dottedName`, `simpleName`, `packageName`, `isTypeParameterRef`, `isKotlinFunctionType`, `isKotlinReflectFunctionType()`, `copy`); `unrepresentableReason(this)` -> `unrepresentableReason(ref)`; the three recursive `toScala3()` calls and two `unrepresentableInfo(it)` calls -> `callRecursive(...)`; `return` -> `return@DeepRecursiveFunction` and the final `return when` -> `when` (last expression); the `else` constructor call wrapped to 4 lines for the 120-column limit; `unrepresentableInfo` body indented one level inside the lambda. `toScala3` still calls `unrepresentableReason(ref)` through the public wrapper on every level, as before (same per-level cost, now heap-based).

## Deviations
None beyond the above. Configuration-cache grep after the one-line build.gradle.kts edit was not run separately.

## Known Stubs
None.
