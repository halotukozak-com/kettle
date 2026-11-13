# Phase 149 Plan 03: kettle-model recursion on DeepRecursiveFunction Summary

Cross-function `callRecursive` overloads, the shared `onSmallStack` test helper, and the five kettle-model census rows (JvmErasure.internalNameOf, JvmErasure.descriptorOf, Scala3TypeRef.dottedName, Scala3TypeRef.toString, KTypeRef.toString) converted to `DeepRecursiveFunction`, each with RED/GREEN depth tests.

## Changes
- `kettle-util` testFixtures `OnSmallStack.kt`: `onSmallStack(stackBytes, body)`.
- `DeepRecursive.kt`: `callRecursive(function: DeepRecursiveFunction2/3, a, b[, c])` overloads on any `DeepRecursiveScope`.
- `DeepRecursiveTest`: 2- and 3-arity mutual even/odd pairs at depth 20000 on a 256 KiB stack.
- `kettle-model/build.gradle.kts`: `testImplementation(testFixtures(project(":kettle-util")))`.
- `JvmErasure`: `internalNameOfFunction` (1-arity), `descriptorOfFunction` (DeepRecursiveFunction3); public `internalNameOf` / `Scala3TypeRef.descriptor(...)` signatures unchanged and now thin wrappers. descriptorOf reaches internalNameOf via `internalNameOfFunction.callRecursive(ref)`.
- `Scala3Tree.kt`: `dottedName` stays a property (getter calls a file-level private function object); `toString` stays `final override`.
- `KotlinDecls.kt`: `KTypeRef.toString` delegates to a file-level private function object.
- In both `toString` bodies `joinToString` is rewritten as `typeArguments.map { callRecursive(it) }.joinToString(...)` with the same separators.

## RED / GREEN evidence (STACK_BYTES = 262144)
RED against unmodified production code (worktree, `--tests` filtered), all StackOverflowError:
- JvmErasureTest descriptor (array chain, 20000): StackOverflowError at JvmErasureTest.kt:155
- JvmErasureTest internalNameOf (owner chain, 20000): StackOverflowError at JvmErasureTest.kt:165
- Scala3TypeRefDepthTest dottedName (owner chain): overflow at depth 20000 and again at the final 5000
- Scala3TypeRefDepthTest toString (type args): same
- KTypeRefDepthTest toString (type args): same

GREEN after conversion: all five pass, plus the full modules.

Final pairs: descriptor and internalNameOf 20000; dottedName and both toString tests 5000. At 20000 the converted toString test ran out of heap, because it builds a ~100 KB string at each of 20000 levels (quadratic allocation by design of the output). Depth 5000 passes in about 0.3 s and the plain version still overflows (re-verified RED at 5000 with the two source files temporarily restored from HEAD). Not re-measured for 5 of 5 repeats: a single RED run per axis, with margin (about 13 bytes of stack per level at 20000).

## Parity (per-testcase diff vs 149-BEFORE)
- kettle-model: before 178, after 183 (tests=183, failures=0, errors=0, skipped=0); five NEW testcases, nothing flipped or missing. The compare tool exit code is 1 only because it flags the two added methods of the existing class JvmErasureTest as "(not allowed)" (only `--allow-new-class` is supported); they are pure additions.
- kettle-util: tests=21, 0 failures; diff exit 0, only the two new DeepRecursiveTest cases.

## Deviations
- DEPTH 5000 instead of 20000 for the dottedName/toString tests (see above).
- The `foreign-dirty` checkpoint was resolved by the orchestrator (user committed their WIP); the files were edited in the worktree and landed normally, no pending hand-merge.
- Configuration-cache grep after the one-line build.gradle.kts edit was not run separately; the Gradle runs showed no configuration-cache problem output.

## Known Stubs
None.
