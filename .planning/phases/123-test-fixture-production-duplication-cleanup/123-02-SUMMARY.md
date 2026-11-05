---
phase: 123-test-fixture-production-duplication-cleanup
plan: 02
subsystem: testing
tags: [kotlin, gradle, urlclassloader, dedup, kettle-util, kettle-testkit, kettle-tasty-emitter]

requires: []
provides:
  - "urlClassLoaderOf(paths: List<Path>, parent: ClassLoader?): URLClassLoader in kettle-util, unit-tested"
  - "kettle-testkit main source set depends on kettle-util (implementation, not test-only)"
  - "6 of DEDUP-04's actionable call sites (ScalaOracle.kt x2, InMemoryClassLoader.kt x1,
     ContextReuseOracle.kt, DerivedTastyLoadSweep.kt, DerivedStdlibSelfConsistencyTest.kt) migrated"
affects: [123-03, 123-04]

tech-stack:
  added: []
  patterns: ["one shared URLClassLoader(paths, parent) factory instead of a construction per call site"]

key-files:
  created:
    - kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt
    - kettle-util/src/test/kotlin/dev/kettle/util/ClassLoadingTest.kt
  modified:
    - kettle-testkit/build.gradle.kts
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/InMemoryClassLoader.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseOracle.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedStdlibSelfConsistencyTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt

key-decisions:
  - "The factory lives in kettle-util, not kettle-tasty-emitter's InMemoryClassLoader.kt, because that
     file is in kettle-tasty-emitter's TEST source set, which kettle-testkit:main and
     kettle-compiler-plugin:test cannot depend on without a cycle"
  - "parent: ClassLoader? is nullable and not defaulted, so both the platform-loader call sites migrated
     here and Plan 03's javaClass.classLoader / deferred null-parent sites share the one function"
  - "ScalaOracle.invokeObjectMethod's dedup moved from URL-level (.distinct() on mapped URLs) to
     Path-level (.distinct() on the source paths) -- lookup-equivalent because the JDK's URLClassPath
     already skips a URL whose string form it has already opened, so any duplicate the Path-level
     distinct leaves behind is ignored at lookup; class resolution order is unchanged"

requirements-completed: []

duration: ~25min
completed: 2026-11-05
---

# Phase 123 Plan 02: Shared urlClassLoaderOf Factory (DEDUP-04, part 1) Summary

**Added one shared `urlClassLoaderOf(paths, parent)` factory in kettle-util and migrated 6 of DEDUP-04's 14 actionable `URLClassLoader(...)` construction sites (ScalaOracle.kt x2, the designated InMemoryClassLoader.kt helper, and 3 kettle-testkit test-source sites) to call through it, with a real two-detached-worktree before/after test-parity proof and zero touches inside the live peer-session ASM-migration hazard zone.**

## Performance

- **Duration:** ~25 min (first commit 17:24:03 +0100, last 17:37:31 +0100, plus setup/reading before the first commit)
- **Completed:** 2026-11-05
- **Tasks:** 3/3 completed
- **Files modified:** 2 created, 6 modified

## Premise Corrections (stated per plan's objective)

- The roadmap/requirement count of "23 sites / 14 files" for DEDUP-04 is stale. A fresh 2026-11-05 grep
  found 21 real `URLClassLoader(` construction expressions in 15 files (one old hit in the stale count was
  a KDoc mention, not a construction). Of those 21: 1 is InMemoryClassLoader.kt's own site (migrated here so
  the designated helper genuinely participates), 14 sites / 11 files are actionable (this plan took 5 call
  sites across 4 production/test files; Plan 03 is left with 9 sites / 7 files in kettle-compiler-plugin),
  and 6 sites / 3 files are deferred (below).
- The roadmap's phrase "routed through the existing InMemoryClassLoader.kt helper" doesn't hold literally:
  that file lives in kettle-tasty-emitter's TEST source set, which kettle-testkit:main and
  kettle-compiler-plugin:test cannot depend on (kettle-tasty-emitter's own tests depend on kettle-testkit,
  so the reverse edge would be a cycle). The shared factory was placed in kettle-util instead (the one leaf
  module every consumer already reaches), and InMemoryClassLoader.kt was changed to delegate to it.

## Deferred, Not Dropped

6 sites / 3 files inside the live peer-session edit zone (uncommitted edits by a concurrent session
migrating an ASM-wrapper to real ASM) were explicitly left untouched, per the plan's objective:

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt` (1 site, l.56)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt` (3 sites, l.555 with
  a `null` parent, l.710, l.1043)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt` (2 sites, l.44, l.108)

These are structurally identical to the sites migrated here; `urlClassLoaderOf`'s `parent` parameter is
nullable precisely so RuntimeBackingPassTest.kt:555's `null` parent is expressible once they are migrated.
Plan 04 is expected to record them in deferred-items.md.

## Foreign Dirty Files Seen at Start

`git status --short | grep -v '^??'` at the start of this plan showed 41 modified-but-uncommitted files,
all inside the hazard zone named in the plan (the concurrent ASM-wrapper migration): every file under
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/{classfile,asm}/`, plus the top-level test files
directly under `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/*.kt` (including its `classfile/`
subdirectory), plus one unrelated single-line dirty file,
`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (a `get()`-to-`by lazy`
conversion, not part of this plan). None of these were staged, committed, reverted, or edited.
`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/InMemoryClassLoader.kt` was re-confirmed
clean (`git status --short` empty for that path) immediately before it was edited, per the plan's
verification protocol.

Separately, a second concurrent GSD executor ran Plan 123-01 in the same shared working tree throughout
this plan's execution (visible as interleaved `refactor(123-01): ...` commits in `git log`, and as its own
in-progress uncommitted edits to `.planning/*`, `kettle-consumer/...`, `kettle-metadata-frontend/...`, and
several `kettle-testkit` fixture-hygiene test files at the time this SUMMARY was written). Every commit in
this plan was staged and committed by explicit pathspec (`git add <own paths>` -> confirm
`git diff --cached --name-only` -> `git commit -- <own paths>`), and `git show --stat` was checked against
each of this plan's own commit hashes (not bare `HEAD`, since `HEAD` moved under 123-01's own commits
between this plan's tasks) to confirm no foreign file was ever swept in.

One file this plan touched, `DerivedStdlibSelfConsistencyTest.kt`, changed on disk between Task 3's own
commit and the final verification run -- an on-disk reformat (collection-literal `[jar]` instead of
`listOf(jar)`, a destructured `for` loop instead of `.forEach`, a trailing comma) consistent with this
module's own `-Xcollection-literals` flag and the project's existing idiom elsewhere. It was accepted as
current rather than reverted (it compiled and the targeted test run already covered that exact file state),
then committed as its own small follow-up commit.

## Task Commits

1. **Task 1: Add urlClassLoaderOf to kettle-util, test-first (TDD)**
   - RED: `00deb4d9` `test(123-02): add failing tests for urlClassLoaderOf`
   - GREEN: `e1784442` `feat(123-02): add urlClassLoaderOf to kettle-util`
2. **Task 2: kettle-testkit main -> kettle-util dependency; ScalaOracle + InMemoryClassLoader migration** -
   `456d3d64` `refactor(123-02): route ScalaOracle and scalaRuntimeClasspath through urlClassLoaderOf`
3. **Task 3: Route the 3 kettle-testkit test-source sites** -
   `3b010a4c` `refactor(123-02): route kettle-testkit test classloaders through urlClassLoaderOf`
   - Follow-up (on-disk reformat, same file): `993e010c`
     `style(123-02): apply collection-literal and for-loop idiom to DerivedStdlibSelfConsistencyTest`

_Note: Task 1 is TDD (RED -> GREEN); no REFACTOR commit was needed._

## Files Created/Modified

- `kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt` - the shared
  `urlClassLoaderOf(paths: List<Path>, parent: ClassLoader?): URLClassLoader` factory
- `kettle-util/src/test/kotlin/dev/kettle/util/ClassLoadingTest.kt` - 4 unit tests: URL order, parent
  pass-through, `null` parent, resource visibility through a listed directory
- `kettle-testkit/build.gradle.kts` - moved `project(":kettle-util")` from `testImplementation` to
  `implementation`, so kettle-testkit's main source set can call the factory too
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` - both loader construction sites
  (the lazy `loader` and `invokeObjectMethod`'s `runLoader`) now call `urlClassLoaderOf`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/InMemoryClassLoader.kt` -
  `scalaRuntimeClasspath()` now delegates to `urlClassLoaderOf`; the `InMemoryClassLoader` class itself is
  untouched
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseOracle.kt` - the companion's lazy
  `loader` now calls `urlClassLoaderOf`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt` - the lazy
  `readerLoader` now calls `urlClassLoaderOf`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedStdlibSelfConsistencyTest.kt` -
  `loadScan`'s loader now calls `urlClassLoaderOf`; the now-unused `java.net.URLClassLoader` import was
  removed

## Verification Evidence

All Gradle runs used `--rerun --no-build-cache` in detached worktrees at the plan's own committed HEAD
(`$SCRATCH/wt-123-02` for this plan's progressing HEAD, `$SCRATCH/wt-123-02-base` pinned at `388d2b84`,
the commit immediately before this plan's first commit), per `kettle-gradle-build-hygiene`. Both worktrees
were removed afterward; `git worktree list` confirmed clean of this plan's own entries (a sibling
`wt-123-01` worktree belonging to the concurrently-running Plan 123-01 executor was left alone).

- **Task 1:** `:kettle-util:test --rerun --no-build-cache` -- RED run failed to compile with 8
  `Unresolved reference` errors naming `urlClassLoaderOf` (confirming the RED criterion); GREEN run
  `BUILD SUCCESSFUL`, `ClassLoadingTest` `tests="4" failures="0" errors="0"`, `FreshNamesTest`
  `tests="5" failures="0" errors="0"`.
- **Task 2:** `:kettle-testkit:compileKotlin :kettle-testkit:compileTestKotlin` and
  `:kettle-tasty-emitter:compileTestKotlin` both `BUILD SUCCESSFUL` on the head worktree. Targeted
  before/after parity, base (`388d2b84`) vs head (`456d3d64`):
  - `kettle-tasty-emitter:test --tests '*CaseClassRuntimeBackingTest*'` (a non-hazard
    `scalaRuntimeClasspath()` consumer): `tests="16" failures="0" errors="0"` identical on both sides.
  - `kettle-testkit:test --tests '*ScalaOracleSmokeTest*' --tests '*RealCompilerRoundTripTest*'`
    (`*ScalaOracle*` itself only matches `ScalaOracleSmokeTest`; `RealCompilerRoundTripTest` added as a
    direct `invokeObjectMethod` caller): both classes `tests="3" failures="0" errors="0"` identical on
    both sides.
- **Task 3:** `:kettle-testkit:compileTestKotlin` `BUILD SUCCESSFUL`. Targeted before/after parity, same
  base vs head (`3b010a4c`):
  - `DerivedStdlibSelfConsistencyTest`, `TargetNameSpikeTest`, `Http4kConsumerProofTest` (both
    `DerivedTastyLoadSweep` callers), and `ContextReuseCanaryTest` (the `ContextReuseOracle` caller): every
    class's `tests=`/`failures=`/`errors=`/`skipped=` counts identical on both sides --
    `DerivedStdlibSelfConsistencyTest` 3/0/0, `TargetNameSpikeTest` 2/0/0, `Http4kConsumerProofTest` 8/0/0,
    `ContextReuseCanaryTest` 4/0/0 with the one pre-existing, already-disclosed skip (paired with the
    standing `MultiFileFacadeFixtureTest` marker) reproduced identically on both sides.
- Phase-scoped `URLClassLoader(` grep (hazard zone and Plan 03's 9 kettle-compiler-plugin sites excluded)
  returns exactly 1 line: `kettle-util/.../ClassLoading.kt`'s own construction -- confirming the 6
  migrated/delegating sites this plan targeted carry zero raw constructions.
- No commit of this plan touches any path under
  `kettle-tasty-emitter/.../emitter/{classfile,asm}/` or the top-level
  `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/*.kt` files (confirmed via
  `git show --name-only` on each of this plan's 5 commit hashes).

Logs: `wt-123-02`/`wt-123-02-base` builds under
`/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/29251c35-5f70-4a3d-b278-5568997fa81a/scratchpad/123-02-t1-red.log`,
`123-02-t1-green.log`, `123-02-t2-compile-testkit.log`, `123-02-t2-compile-emitter.log`,
`123-02-t2-emitter-base.log`, `123-02-t2-emitter-head.log`, `123-02-t2-testkit-base.log`,
`123-02-t2-testkit-head.log`, `123-02-t3-compile.log`, `123-02-t3-testkit-base.log`,
`123-02-t3-testkit-head.log`.

## Deviations from Plan

None - plan executed as written, apart from the already-disclosed on-disk reformat of
`DerivedStdlibSelfConsistencyTest.kt` (accepted, not reverted, committed separately).

## Requirements Bookkeeping

Per the plan's own `<output>` instructions, DEDUP-04 is **not** marked complete: Plan 03 still has 9
sites in kettle-compiler-plugin, and Plan 04 (not yet run) is the one that proves whole-requirement parity.
`REQUIREMENTS.md`'s DEDUP-04 row/checkbox was re-checked after writing this SUMMARY and remains
`[ ] Pending` / `Pending` -- no edit was needed.

## Self-Check: PASSED

- FOUND: `kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt`
- FOUND: `kettle-util/src/test/kotlin/dev/kettle/util/ClassLoadingTest.kt`
- FOUND commit `00deb4d9`, `e1784442`, `456d3d64`, `3b010a4c`, `993e010c` (all present in `git log --oneline --all`)
