---
phase: 135-ktyperef-sealed-hierarchy-remodel
plan: 03
subsystem: kettle-model
tags: [kotlin, sealed-hierarchy, refactor, ktyperef, invariant]

requires: ["135-01"]
provides:
  - "KTypeRef remodeled: a nested sealed interface Shape (Named/TypeParam) replaces the old packageName/isTypeParameterRef cross-field require(), with both now computed properties over shape"
  - "A companion operator fun invoke bridge keeping every existing flat KTypeRef(...) call site (producers, mapper, tests) compiling unchanged, same require() message verbatim"
  - "SealedHierarchySynthesis.jvmInternalName migrated to an exhaustive when (shape) match, the one main-source null-check of the old nullable field"
affects: ["135-04"]

tech-stack:
  added: []
  patterns: ["nested sealed Shape member on an otherwise-flat data class, per kotlin-invariant-sealed-hierarchy skill"]

key-files:
  created: []
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt

key-decisions:
  - "Followed the plan's exact interface literally: KTypeRef stays one data class with shape: Shape as its first constructor parameter; packageName/isTypeParameterRef became computed properties; no init block; the flat 11-arg shape survives only as a companion operator fun invoke."
  - "kettle-consumer-support:compileKotlin fails (21 'e:' lines, all in KotlinJarClassifier.kt) due to an unrelated foreign session's in-progress kettle-util IO.kt rename (uncommitted AM file); reproduced identically in a fresh detached worktree at GATE_BASE, confirming it is fully pre-existing and unrelated to this phase. It blocks :kettle-gradle-plugin:testClasses from even reaching compileKotlin (transitive dependency), but kettle-gradle-plugin's own main/test source has zero KTypeRef references, so this plan's change cannot be at fault there."

requirements-completed: []

duration: 24min
completed: 2026-11-07
---

# Phase 135 Plan 03: KTypeRef Sealed-Hierarchy Remodel Summary

**Replaced KTypeRef's single cross-field invariant (`isTypeParameterRef == (packageName == null)`) with a nested `sealed interface Shape` (`Named`/`TypeParam`), kept the type a single data class with a companion `operator fun invoke` flat-shape bridge, and migrated the one main-source null-check of the old nullable field to an exhaustive `when (shape)`.**

## Performance

- **Duration:** 24 min
- **Started:** 2026-11-07T22:00:00Z (approx; preflight)
- **Completed:** 2026-11-07T22:24:00Z
- **Tasks:** 2/2 completed
- **Files modified:** 3 (1 test file touched twice — RED then verified GREEN unchanged; 2 main-source files)

## Accomplishments

- Added 3 new `@Test` functions to `KTypeRefTest.kt`, exact names:
  - `a Named shape builds the same ref as the flat bridge`
  - `the TypeParam shape builds the same ref as typeParameter`
  - `the flat bridge picks the Named shape for a packaged ref`
- Confirmed RED: compiling these against the pre-remodel flat `KTypeRef` fails with `Unresolved reference 'Named'`/`'TypeParam'`/`'shape'` (captured in a detached worktree log).
- Rewrote `KTypeRef` in `KotlinDecls.kt`: `shape: Shape` is now the first constructor parameter; `packageName`/`isTypeParameterRef` are computed properties over `shape`; the nested `sealed interface Shape` has exactly two members, `data class Named(val packageName: NonEmptyString)` and `data object TypeParam`; no `init {}` block remains. The companion gained `operator fun invoke(packageName, simpleName, ..., isTypeParameterRef = false, ...)`, which runs the verbatim former `require()` message and picks `Named`/`TypeParam` via a smart cast, then delegates to the primary constructor — every existing flat call site across the 5 modules that construct `KTypeRef` (317 sites per 135-01's census) keeps compiling unchanged through this bridge.
- Migrated `SealedHierarchySynthesis.jvmInternalName` (the one main-source null-check of the old nullable `packageName` outside `KTypeRef` itself) to an exhaustive `when (val refShape = shape) { is KTypeRef.Named -> ...; KTypeRef.TypeParam -> "" }`, producing byte-identical strings (confirmed by 3 targeted mapper test classes passing unchanged).
- Verified both tasks in a disposable detached worktree (`git worktree add --detach`, own-path patch applied, worktree removed after), never touching the ~41 foreign-dirty files in the shared main tree.
- Found, reproduced, and classified a pre-existing cross-module compile blocker (see Deviations) rather than patching around it.

## Task Commits

1. **Task 1, RED: failing KTypeRef Shape tests** - `e0501261` (test)
2. **Task 1, GREEN: KTypeRef remodeled with nested Shape and invoke bridge** - `f4ca64ab` (refactor)
3. **Task 2: jvmInternalName migrated to exhaustive when-over-shape** - `70f945c6` (refactor)

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `KTypeRef` remodeled: `shape: Shape` constructor parameter, nested `sealed interface Shape { Named, TypeParam }`, computed `packageName`/`isTypeParameterRef`, companion `operator fun invoke` flat bridge, 12 named constants (`INT`..`ANY`) and `starProjectionSubstitute`'s `Nothing` reference rewritten through `Named(kotlinPkg)`, `typeParameter` rewritten as `KTypeRef(TypeParam, name)`.
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt` — 3 new `@Test` functions (now 21 total: 10 pre-existing + 8 Plan-01 pins + 3 new).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt` — `jvmInternalName` rewritten as an exhaustive `when (shape)`.

## Verification Evidence

- RED (worktree, `:kettle-model:compileTestKotlin --rerun`): `BUILD FAILED`, 3 `Unresolved reference 'Named'`/`'TypeParam'`/`'shape'` errors.
- GREEN compile (worktree, `:kettle-model:compileKotlin :kettle-model:compileTestKotlin --rerun-tasks --no-build-cache`): `BUILD SUCCESSFUL`.
- GREEN test (worktree, `:kettle-model:test --rerun`): `BUILD SUCCESSFUL`. JUnit XML: `KTypeRefTest` `tests="21" failures="0" errors="0"`; `KotlinDeclsTest` `tests="41" failures="0" errors="0"` (unchanged from 135-01's baseline).
- `:kettle-model:checkModelPurity`: `BUILD SUCCESSFUL`.
- Task 2 targeted mapper tests (worktree, `--tests "*PermittedSubclassesPrecedenceTest*" --tests "*SealedMappingTest*" --tests "*NestedObjectSealedChildTest*" --rerun`): `BUILD SUCCESSFUL`. JUnit XML: `PermittedSubclassesPrecedenceTest` 7/0/0, `SealedMappingTest` 15/0/0, `NestedObjectSealedChildTest` 8/0/0 (tests/failures/errors).
- Compile sweep over all 10 `GATE_MODULES` (`:M:testClasses --rerun-tasks --no-build-cache --continue`): 9 of 10 reached and completed `testClasses` successfully (`kettle-model`, `kettle-mapper`, `kettle-metadata-frontend`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-runtime`, `kettle-testkit`, `kettle-compiler-plugin`, `kettle-coroutines-runtime`). `kettle-gradle-plugin:testClasses` never reached `compileKotlin` because its transitive dependency `:kettle-consumer-support:compileKotlin` failed — see Deviations. All 21 `grep -c '^e: '` hits are confined to `kettle-consumer-support/src/main/.../KotlinJarClassifier.kt`; zero `e:` lines anywhere else.
- `w:` counts recorded for Plan 04's before/after comparison: `kettle-model` (`:clean :compileKotlin :compileTestKotlin --no-build-cache`) = **50**; `kettle-mapper` (same) = **6**.
- `git diff --name-only $GATE_BASE HEAD -- '*/src/*'` = exactly `KotlinDecls.kt`, `KTypeRefTest.kt`, `SealedHierarchySynthesis.kt`. One foreign commit (`98bc750b`, Phase 137's own docs-only work) sits inside the commit range but touches no `*/src/*` path, named here per the shared-worktree-foreign-dirty-files skill.
- Acceptance-criteria greps (Task 1 and Task 2, all exact-count checks from the plan): all passed — `sealed interface Shape`=1, `data class Named(val packageName: NonEmptyString) : Shape`=1, `data object TypeParam : Shape`=1, `val shape: Shape,`=1, computed `packageName`/`isTypeParameterRef` lines=1 each, `operator fun invoke(`=1, `typeParameter` factory line=1, invariant message prefix=1, 0 `init {`/old flat fields inside the class body, 13 `KTypeRef(Named(kotlinPkg), NES(` constants; Task 2's `when (val refShape = shape) {`=1, `is KTypeRef.Named -> ...`=1, `KTypeRef.TypeParam -> ""`=1, `packageName == null`=0; citation-cleanup grep (`[Pp]hase [0-9]|INVARIANT-|...`) over the diff = 0 hits.
- `git worktree list` after both cleanups: only the main tree plus Plan 02's own `wt-135-base` (untouched, confined to its own detached worktree per the dispatch brief).

## Deviations from Plan

### Pre-existing, out-of-scope blocker (not fixed, not a regression)

**`kettle-consumer-support:compileKotlin` fails; blocks `kettle-gradle-plugin:testClasses` from running at all**
- **Found during:** Task 2, step 4b (compile sweep over all `GATE_MODULES`)
- **Issue:** `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt` imports `dev.kettle.util.ZipFile`, which does not exist in `kettle-util`'s committed `HEAD` state — it exists only in the foreign-dirty, uncommitted `kettle-util/src/main/kotlin/dev/kettle/util/IO.kt` (staged `AM`, belonging to a different concurrently-running session's in-progress rename). 21 `e:` compiler errors result, all confined to that one file.
- **Reproduced on base:** Checked out `GATE_BASE` (`2bac46b2`) in a fresh, unpatched detached worktree and ran `:kettle-consumer-support:compileKotlin` directly — it fails identically (`Unresolved reference 'util'` at the same import line). This confirms the breakage predates this phase entirely and is not caused by the `KTypeRef` remodel.
- **Why not fixed:** `kettle-util/IO.kt` and `kettle-consumer-support` are foreign-dirty / not in this plan's `files_modified`; per protocol and the `shared-worktree-foreign-dirty-files` skill, neither is touched, staged, or worked around.
- **Residual risk assessed as none:** `grep -rl "KTypeRef" kettle-gradle-plugin/src` returns zero files — `kettle-gradle-plugin`'s own main and test source never reference `KTypeRef`, so this plan's change cannot be the cause of, or be validated/invalidated by, that module's compile outcome. The other 9 `GATE_MODULES` (including every module that does reference `KTypeRef`) compiled and tested clean.
- **Files modified:** none (read-only investigation; a disposable second detached worktree at `GATE_BASE` was created and removed).
- **Commit:** none (no source change associated with this finding).
- **Carried forward:** Noted here for Plan 04 (the phase's closing plan) to decide whether it needs separate tracking outside this phase.

### Auto-fixed issues

None — the plan's exact interface and action steps were followed as written; no Rule 1-3 fixes were needed.

### Auth gates

None.

### Foreign-dirty disclosure

41 tracked foreign-dirty entries present throughout this plan's run (the same ~40-entry set 135-01 recorded, growing by one as other concurrent sessions continued their own work, e.g. Phase 137's own docs commits `98bc750b`/`385b5913`/`50ecfdbe` landing on `master` mid-plan). None were staged, inspected-as-ours, reverted, or committed by this plan. `kettle-util/src/main/kotlin/dev/kettle/util/IO.kt` was confirmed unchanged (`AM`, exactly as found) via `git status --short` immediately after both of this plan's commits.

## Self-Check: PASSED

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — FOUND, contains `sealed interface Shape`, `data class Named`, `data object TypeParam`, `operator fun invoke`
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KTypeRefTest.kt` — FOUND, contains the 3 new `@Test` functions by exact name
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt` — FOUND, contains `when (val refShape = shape) {`
- Commit `e0501261` (test(135-03): add failing KTypeRef Shape tests) — FOUND in `git log --oneline --all`
- Commit `f4ca64ab` (refactor(135-03): model KTypeRef package/type-param invariant as a sealed Shape) — FOUND in `git log --oneline --all`
- Commit `70f945c6` (refactor(135-03): read sealed-child JVM names through KTypeRef shape) — FOUND in `git log --oneline --all`
- Re-ran `:kettle-model:test --tests "dev.kettle.model.intermediate.KTypeRefTest" --tests "dev.kettle.model.intermediate.KotlinDeclsTest"` in a detached worktree: `BUILD SUCCESSFUL`; JUnit XML `KTypeRefTest` tests=21 failures=0 errors=0, `KotlinDeclsTest` tests=41 failures=0 errors=0
- Re-ran `:kettle-mapper:test --tests "*PermittedSubclassesPrecedenceTest*" --tests "*SealedMappingTest*" --tests "*NestedObjectSealedChildTest*"` in a detached worktree: `BUILD SUCCESSFUL`; JUnit XML all three classes failures=0 errors=0
- `git diff --name-only $GATE_BASE HEAD -- '*/src/*'` — exactly the 3 declared files
- `git worktree list` — shows only the main tree and Plan 02's own untouched `wt-135-base`; no leftover `wt-135-verify`
- `git status --short -- kettle-util/src/main/kotlin/dev/kettle/util/IO.kt` — `AM`, unchanged from plan start
