---
phase: 123-test-fixture-production-duplication-cleanup
plan: 03
subsystem: testing
tags: [kotlin, gradle, urlclassloader, dedup, kettle-compiler-plugin, kettle-util]

# Dependency graph
requires:
  - phase: 123-test-fixture-production-duplication-cleanup (plan 02)
    provides: dev.kettle.util.urlClassLoaderOf, the shared URLClassLoader factory
provides:
  - All 9 actionable kettle-compiler-plugin DEDUP-04 sites (4 shape-A platform-parent, 5
    shape-B javaClass.classLoader-parent) now route through urlClassLoaderOf
  - A real, previously-latent bug found and fixed: java.nio.file.Path implements
    Iterable<Path>, so appending a bare Path via `listOf(...) + path` silently flattens it
    into its own name-segment Paths instead of adding it as one classpath entry
  - Phase-wide (hazard-excluded) proof that the only raw URLClassLoader( construction left
    outside /build/, /emitter/classfile/, /emitter/asm/, and the 3 deferred hazard files is
    urlClassLoaderOf's own body
affects: [123-test-fixture-production-duplication-cleanup plan 04 (closing gate)]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Never append a bare java.nio.file.Path to a List<Path> with the `+` operator; always
      wrap it in listOf(...) first, because Path implements Iterable<Path> and the Iterable
      `plus` overload will silently win, flattening the path into its own name segments."

key-files:
  created: []
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeBackingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassRuntimeBackingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentGroundTruthTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultGroundTruthTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultGroundTruthTest.kt

key-decisions:
  - "Fixed the Path+Iterable flattening bug inline (Rule 1) rather than asking: it broke a
    real test at runtime (ClassNotFoundException for kotlin.enums.EnumEntriesKt), confirmed
    by base-vs-head worktree comparison, and the fix (wrap in listOf(...)) is a one-line,
    zero-architectural-impact change."
  - "Did not mark DEDUP-04 complete in REQUIREMENTS.md -- re-confirmed it is still [ ] after
    writing this summary, per the plan's own explicit instruction (Plan 04's job after the
    full before/after gate)."
  - "Incorporated one unrelated external edit (Kotlin multi-dollar-string de-escaping in
    DataClassRuntimeBackingTest.kt) in its own commit rather than reverting it, mirroring
    123-01's own established precedent for this exact class of external edit this session."

patterns-established: []

requirements-completed: []  # DEDUP-04 deliberately NOT marked complete here -- see key-decisions

# Metrics
duration: ~55min
completed: 2026-11-05
---

# Phase 123 Plan 03: kettle-compiler-plugin URLClassLoader Migration Summary

**Migrated all 9 remaining kettle-compiler-plugin `URLClassLoader(` test sites to the shared `dev.kettle.util.urlClassLoaderOf` factory, and along the way found and fixed a real Kotlin `Path`-is-`Iterable` footgun that silently broke one migrated test.**

## Performance

- **Duration:** ~55 min
- **Completed:** 2026-11-05
- **Tasks:** 2 (plus one inline Rule-1 bug fix and one external-edit incorporation)
- **Files modified:** 7 (plus 2 extra commits touching 1 of those 7 files again)

## Accomplishments
- All 4 shape-A (platform-parent) sites migrated: `NothingErasureAcceptanceTest.kt`, `EnumRuntimeBackingTest.kt`, `DataClassRuntimeBackingTest.kt`, `SuspendMilestoneAcceptanceTest.kt`
- All 5 shape-B (`javaClass.classLoader`-parent) sites migrated across `DefaultArgumentGroundTruthTest.kt` (3x), `ConstructorDefaultGroundTruthTest.kt` (1x), `AbstractMemberDefaultGroundTruthTest.kt` (1x)
- Found and fixed a genuine, previously-latent bug in the `EnumRuntimeBackingTest.kt` migration: `listOf(a) + b + kotlinStdlibJar` (a bare `Path`) resolves to Kotlin's `Iterable<T>.plus(elements: Iterable<T>)` overload (because `java.nio.file.Path` implements `Iterable<Path>`), silently decomposing the jar path into its own name-segment `Path`s instead of appending it as a single classpath entry -- this threw `java.lang.ClassNotFoundException: kotlin.enums.EnumEntriesKt` at runtime, caught by the plan's own before/after worktree comparison, not missed
- Proved the phase-wide (hazard-excluded) DEDUP-04 grep-to-zero: the *only* raw `URLClassLoader(` construction left outside `/build/`, `/emitter/classfile/`, `/emitter/asm/`, and the 3 deferred hazard files is `urlClassLoaderOf`'s own body in `kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt`
- Call-site count for `urlClassLoaderOf(` outside `ClassLoading.kt`/`ClassLoadingTest.kt`: **15** (ScalaOracle 2 + InMemoryClassLoader 1 + 3 testkit tests + 4 shape-A + 5 shape-B), matching the plan's expected total exactly

## Task Commits

Each task was committed atomically, plus one inline bug fix and one external-edit incorporation:

1. **Task 1: Migrate the 4 shape-A (platform-parent) sites** - `1ce8ea07` (refactor)
2. **[Rule 1 bug fix found during Task 1 verification] Path+Iterable flattening fix** - `bebb09d1` (fix)
3. **[External edit incorporated] Multi-dollar-string de-escape in `DataClassRuntimeBackingTest.kt`** - `94594fde` (style)
4. **Task 2: Migrate the 5 shape-B sites and prove the phase-wide grep-to-zero** - `27f0f854` (refactor)

_No separate plan-metadata commit required beyond this SUMMARY/STATE/ROADMAP commit below._

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt` - platform-parent loader now via `urlClassLoaderOf`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeBackingTest.kt` - platform-parent loader via `urlClassLoaderOf`; fixed the `Path`-as-`Iterable` flattening bug (`+ listOf(kotlinStdlibJar)`, not `+ kotlinStdlibJar`)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassRuntimeBackingTest.kt` - platform-parent loader via `urlClassLoaderOf`; plus an unrelated external multi-dollar-string de-escape incorporated separately
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt` - platform-parent loader via `urlClassLoaderOf`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentGroundTruthTest.kt` - 3 `javaClass.classLoader`-parent loaders via `urlClassLoaderOf`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultGroundTruthTest.kt` - 1 `javaClass.classLoader`-parent loader via `urlClassLoaderOf`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AbstractMemberDefaultGroundTruthTest.kt` - 1 `javaClass.classLoader`-parent loader via `urlClassLoaderOf`

## Decisions Made
- Fixed the `Path`+`Iterable` flattening bug inline under Rule 1 (auto-fix bugs): it is a real, reproducible runtime break (not a style nit), isolated to one site, and the fix is a single `listOf(...)` wrap with zero architectural impact. Verified empirically with a throwaway debug build (printed both the flattened and non-flattened path lists and loader outcomes side by side) before committing the real fix without the debug scaffolding.
- Left `DEDUP-04` as `[ ]`/Pending in `REQUIREMENTS.md` -- re-confirmed after writing this summary, per the plan's explicit instruction that Plan 04 owns the full 5-module before/after gate and the bookkeeping flip.
- Incorporated the external multi-dollar-string de-escape found mid-plan on `DataClassRuntimeBackingTest.kt` in its own `style(123-03):` commit rather than reverting it (zero behavior change; Kotlin never required escaping `$` before a non-identifier character there), mirroring the exact precedent 123-01 set this same session for the same class of external edit.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `Path`/`Iterable` overload collision silently flattened the stdlib jar entry in `EnumRuntimeBackingTest.kt`**
- **Found during:** Task 1 verification (targeted test run showed `EnumRuntimeBackingTest > the emitted classes execute correctly on a real JVM` FAILED with `ClassNotFoundException: kotlin.enums.EnumEntriesKt`, while the plan's own `<interfaces>` block and base-worktree run both expected PASS)
- **Issue:** The plan's own suggested rewrite was `listOf(out.classesDir) + ScalaOracle.classpathEntries + kotlinStdlibJar` (a bare `Path` appended with `+`). Since `java.nio.file.Path` implements `Iterable<Path>`, Kotlin's `Iterable<T>.plus(elements: Iterable<T>)` overload won over `Iterable<T>.plus(element: T)`, silently decomposing the single jar `Path` into its own name-segment `Path`s (`Users`, `bartlomiejkozak`, `.gradle`, `caches`, ... , `kotlin-stdlib-2.5.0-Beta2.jar`), each then resolved relative to the working directory via `toUri().toURL()` -- none of which pointed at the real jar, so the classloader never found `kotlin.enums.EnumEntriesKt`.
- **Fix:** Wrapped the appended value in `listOf(kotlinStdlibJar)` instead of a bare `kotlinStdlibJar`, and added a short comment explaining the Kotlin `Path`-is-`Iterable` gotcha so it is not silently reintroduced. Confirmed with a disposable debug build that printed the old-style URL array, the new-style path-derived URL array, and the per-array `loadClass` outcome side by side: `oldLoader loadClass SUCCESS` / `newLoader loadClass FAILED` before the fix, both `SUCCESS` and byte-identical per-testcase XML after.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeBackingTest.kt`
- **Verification:** Fresh `--rerun --no-build-cache` run of all 4 shape-A classes in a detached worktree, diffed per-testcase against the same 4 classes run in a worktree at the pre-123-02 base commit (`5fca028a`): byte-identical `<testcase>` XML for all 17 tests across the 4 classes (`NothingErasureAcceptanceTest` 3, `EnumRuntimeBackingTest` 5, `DataClassRuntimeBackingTest` 4, `SuspendMilestoneAcceptanceTest` 5), zero failures/errors/skips on either side.
- **Committed in:** `bebb09d1`

---

**Total deviations:** 1 auto-fixed (Rule 1 - bug), plus 1 incorporated external edit (not a deviation from the plan's own scope, but disclosed per project convention)
**Impact on plan:** The Rule-1 fix was essential -- without it, the migration would have shipped a real runtime regression in `EnumRuntimeBackingTest`. No scope creep: the fix touches only the one already-in-scope file and only the one already-in-scope line.

## Issues Encountered
None beyond the Rule-1 bug documented above, which was found, fixed, and verified within Task 1's own verification step before moving to Task 2.

## Hazard Disclosure (required by plan)

`git status --short | grep -v '^??'` at plan start and throughout showed only foreign dirty files, none touched, none staged, none committed by this plan:
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`
- All `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/{asm,classfile}/*.kt` files (peer session's ASM-wrapper migration; grew by 2 more files -- `RuntimeBackingSidecarFormat.kt`, `RuntimeBackingSpecCodec.kt` -- between plan start and plan end, confirming the peer session is still active)
- All `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/**/*.kt` files, including the hazard-named `EnumRuntimeBackingTest.kt` under `kettle-tasty-emitter` (NOT this plan's `kettle-compiler-plugin` file of the same simple name -- confirmed untouched by this plan via `git status --short` before/after and by `git log --name-only` showing zero `kettle-tasty-emitter` paths across all 4 of this plan's commits)
- `kettle-util/src/main/kotlin/dev/kettle/util/NonEmptyString.kt` (new foreign dirty file that appeared mid-plan, unrelated to `urlClassLoaderOf`/`ClassLoading.kt`; not touched)

No worktree or stash operation ever touched any of these paths. All 4 of this plan's commits (`1ce8ea07`, `bebb09d1`, `94594fde`, `27f0f854`) were made with explicit pathspecs, never `git add -A`/`.`.

## Phase-wide DEDUP-04 grep-to-zero (pasted verbatim)

```
$ grep -rn "URLClassLoader(" --include="*.kt" . | grep -v "/build/" | grep -v "/emitter/classfile/" | grep -v "/emitter/asm/" | grep -v -E "kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/(ModuleFacadeRuntimeBackingTest|RuntimeBackingPassTest|ClassFileEditorTest)\.kt" | grep -vE ":[0-9]+:\s*(\*|//|/\*\*)"
kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt:8:    URLClassLoader(paths.map { it.toUri().toURL() }.toTypedArray(), parent)
expect-exactly-1-line-kettle-util-ClassLoading.kt-above

$ grep -rn "urlClassLoaderOf(" --include="*.kt" . | grep -v "/build/" | grep -v "ClassLoading.kt" | grep -v "ClassLoadingTest.kt" | wc -l
15
```

Both match the plan's own expected acceptance criteria exactly (1 line = the factory's own body; 15 call sites outside it).

## Deferred, Not Dropped (restated per plan instruction, unchanged from Plan 02)

6 sites / 3 files remain in the live peer-session hazard zone, untouched by this plan:
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt` -- 1 site
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt` -- 3 sites
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt` -- 2 sites

Confirmed still present and unchanged by this plan: `grep -c "URLClassLoader(" ...` returned `1`, `3`, `2` respectively, matching the counts carried forward from Plan 02's own SUMMARY.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- DEDUP-04's full actionable scope (14 sites / 11 files + the designated `urlClassLoaderOf` helper) is now migrated across both Plan 02 (kettle-testkit + ScalaOracle) and this plan (kettle-compiler-plugin). The phase-wide hazard-excluded grep confirms zero raw `URLClassLoader(` construction remains outside the factory itself and the deferred hazard zone.
- `REQUIREMENTS.md`'s `DEDUP-04` row is deliberately still `[ ]`/Pending -- Plan 04 (closing gate) owns the full 5-module before/after parity proof and the bookkeeping flip to `[x]`.
- No blockers. The only open concern carried forward is the live peer session's continued activity under `kettle-tasty-emitter/.../emitter/{classfile,asm}/`, which Plan 04 must account for the same way this plan did (detached worktrees, explicit pathspecs, never touching that zone).

---
*Phase: 123-test-fixture-production-duplication-cleanup*
*Completed: 2026-11-05*

## Self-Check: PASSED

All 7 modified source files and this SUMMARY.md confirmed present on disk; all 4 commits
(`1ce8ea07`, `bebb09d1`, `94594fde`, `27f0f854`) confirmed present in `git log --oneline --all`.
