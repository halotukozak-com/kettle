---
phase: 28-mill-delivery
plan: 02
subsystem: build-tooling
tags: [mill, scala3, kotlin-interop, classpath-substitution, kettle-consumer-support]

# Dependency graph
requires:
  - phase: 28-mill-delivery
    plan: 01
    provides: "kettle-mill-plugin module skeleton (KettleModule mixin, kettleToolClasspath, repositories append), MillPluginFixture/MillPluginPurityTest harness, measured published coordinate dev.kettle:kettle-mill-plugin_mill1_3:0.1.0-SNAPSHOT"
provides:
  - "KettleClasspathOverride.substitute -- the real classify/cache/derive/substitute mechanism, delegating to KotlinJarClassifier + DerivedJarCache + Mill's own Jvm.callProcess"
  - "KettleModule.compileClasspath and .runClasspath, both real T[Seq[PathRef]] overrides delegating to substitute() with their own Task.dest"
  - "MillPluginFixture.writeDataEnumConsumer + resolveClasspathPaths -- shared Phase 28 harness additions for 28-03/28-04"
  - "MillPluginSubstitutionTest -- MILL-01's rung-3 acceptance evidence (both targets, real compile, real JVM run)"
affects: [28-03, 28-04, 28-05, 28-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Mill classpath substitution via a private[mill] object (KettleClasspathOverride) shared by two independent T[Seq[PathRef]] overrides, each passing its own Task.dest -- mirrors the sbt sister's shape but with a MILL-ONLY content-based already-derived guard (carriesTasty) since Mill lacks a single shared upstream override point equivalent to sbt's managedClasspath"
    - "Jvm.callProcess's implicit mill.api.TaskCtx parameter threaded explicitly through a plain (non-Task-block) helper function, since Task.ctx()'s default-argument summon only works lexically inside a Task{...} block"
    - "ConsumerMain's classpathRoot args filtered to only-existing paths before invocation, since Mill's classpath may carry PathRefs to directories it never actually creates (e.g. compile-resources for a module with no resources)"

key-files:
  created:
    - kettle-mill-plugin/src/dev/kettle/mill/KettleClasspathOverride.scala
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginSubstitutionTest.kt
    - .planning/phases/28-mill-delivery/evidence/28-02-mill01-compileclasspath.txt
    - .planning/phases/28-mill-delivery/evidence/28-02-mill01-runclasspath.txt
    - .planning/phases/28-mill-delivery/evidence/28-02-mill01-run-output.txt
  modified:
    - kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginFixture.kt

key-decisions:
  - "mill.util.Jvm.callProcess's implicit ctx parameter (mill.api.TaskCtx) cannot be summoned via Task.ctx() outside a Task{...} block -- fixed by adding an explicit ctx: mill.api.TaskCtx parameter to KettleClasspathOverride.substitute and passing it via a second parameter list with `using` at the KettleModule call sites (Task.ctx() is only valid lexically inside Task{...})"
  - "Named-argument call form for callProcess works for mainClass/classPath/mainArgs but its implicit ctx parameter must be supplied positionally in a separate parameter list -- discovered via the real Mill 1.0.6 compiler's own signature-echo error text, not guessed"
  - "The log parameter's real type is mill.api.daemon.Logger (obtained via Task.log), not a bare mill.api.Logger -- no such class exists; Rung 1 of the plan's logger fallback ladder was skipped in favor of directly using the real compiled type"
  - "ConsumerMain's classpathRoot arguments must be filtered to paths that exist on disk -- Mill's compileClasspath/runClasspath can carry a PathRef to a directory (e.g. compile-resources) that is never actually created when a module has no resources, and ConsumerMain's ClasspathIndex opens any non-directory root as a ZipFile, throwing NoSuchFileException on a genuinely absent path. sbt's classpath entries are always pre-created directories/jars so kettle-sbt-plugin's sister KettleClasspathOverride never needed this guard."
  - "A `mill show` JSON array of Seq[PathRef] entries is Mill's own PathRef serialization (`ref:v0:<hash>:<path>` / `qref:v1:<hash>:<path>`), NOT a bare filesystem path -- MillPluginFixture.resolveClasspathPaths strips the ref/hash prefix before any File/ZipFile-based content inspection; MillPluginPurityTest's substring-only checks (28-01) never needed this since they never opened files"
  - "The already-derived guard (carriesTasty, a `.tasty`-zip-entry content check) is MILL-ONLY and load-bearing, not defensive -- unlike sbt's single shared managedClasspath override point (27-02), Mill's compileClasspath and runClasspath are two fully independent overrides that could each see the same artifact and, absent this guard, each independently re-derive it (a Kettle-derived jar still carries the original @Metadata, so carriesKotlinMetadata alone would return true for it)"

requirements-completed: []  # 28-02 carries requirements: [] -- MILL-01/02/03 tick in the phase-closing plan (28-06)

# Metrics
duration: ~55min
completed: 2026-09-08
---

# Phase 28 Plan 02: KettleModule real substitution + MILL-01 acceptance Summary

**Wrote `KettleClasspathOverride.substitute` (classify via `KotlinJarClassifier`, cache via `DerivedJarCache`, derive out-of-process via Mill's own `Jvm.callProcess`) and wired it into BOTH `KettleModule.compileClasspath` and `.runClasspath`, then proved a from-scratch Mill consumer gets the TASTY-carrying derived jar on both targets and runs `KETTLE-MILL-RUN=8` on a real forked JVM.**

## Performance

- **Duration:** ~55 min
- **Tasks:** 3/3 completed
- **Files modified:** 6 (2 new Scala/Kotlin files, 2 modified, 3 new evidence files)
- **Real wall-clock cost of one full `MillPluginSubstitutionTest` run:** ~1m40s warm (four sequential Mill invocations: two `show`, one `compile`, one `run`)
- **Full `dev.kettle.gradle.spike.*` suite (22 tests):** `BUILD SUCCESSFUL in 22m 5s`

## Accomplishments
- `KettleClasspathOverride.substitute` exists and compiles under real Mill 1.0.6: classification and caching are fully delegated to `kettle-consumer-support` (zero second denylist, zero hand-rolled cache), derivation runs via Mill's own documented out-of-process `Jvm.callProcess`, and a content-based `.tasty`-entry guard makes double-derivation across `compileClasspath`/`runClasspath` impossible by construction.
- `KettleModule` overrides BOTH `compileClasspath` and `runClasspath` from the start -- no compile-only intermediate state -- each delegating to `substitute()` with its own `Task.dest` (PITFALLS #7).
- `MillPluginSubstitutionTest` (MILL-01's rung-3 acceptance evidence): a from-scratch Mill consumer with exactly one header-import line and one `KettleModule` mixin gets the content-identified (never filename-matched), `.tasty`-carrying derived jar on BOTH `compileClasspath` and `runClasspath` (each entry's `PathRef` rooted in a `.dest` directory), the original plain fixture jar absent from both, `kotlin-stdlib` byte-identical across both targets, zero `TOOL_LEAK_DENYLIST`/`tasty-core` hits, a green real compile of `Money(5,"USD").copy(amount=8)` + `case Money(amount,_)` (TASTY-only, unreachable via Java interop), and a real forked-JVM `probe.run` printing `KETTLE-MILL-RUN=8`.
- Three evidence files committed under `.planning/phases/28-mill-delivery/evidence/28-02-mill01-*` recording the full `show` outputs, the identified derived entries, kotlin-stdlib SHA-256s, tool-leak counts, the verbatim `build.mill`, and the final `MILL-01 both-target substitution + rung-3 execution: PASS` line.
- Full `dev.kettle.gradle.spike.*` suite (22 tests, all three Phase 26/27/28 build-tool layers plus the shared spike harness) green in one sequential run.

## Task Commits

Each task was committed atomically:

1. **Task 1: KettleClasspathOverride.substitute -- classify, cache, derive out-of-process, substitute** - `760f83f` (feat)
2. **Task 2: Wire BOTH compileClasspath and runClasspath on the KettleModule mixin** - `f8b0301` (feat)
3. **Task 3: MILL-01 acceptance -- real consumer, both targets inspected, real JVM run** - `d9bff01` (feat)

_No separate plan-metadata commit was made per this execution's instructions -- STATE.md/ROADMAP.md are hand-edited directly per the project's gsd-tools-corruption workaround; see the STATE.md update accompanying this SUMMARY._

## Files Created/Modified
- `kettle-mill-plugin/src/dev/kettle/mill/KettleClasspathOverride.scala` - the substitution mechanism: alreadyDerived (`.tasty`) guard -> `isKotlinRuntimeJar` -> `carriesKotlinMetadata` -> `DerivedJarCache` lookup/store -> `mill.util.Jvm.callProcess` (out-of-process `ConsumerMain`) -> `PathRef(dest / name)`
- `kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala` - added `override def compileClasspath`/`override def runClasspath`, both `T[Seq[PathRef]]`, both delegating to `KettleClasspathOverride.substitute` with their own `Task.dest` and an explicit `Task.ctx()`; reworded one 28-01 KDoc line that quoted `Jvm.withClassLoader` in prose (tripped this plan's own literal tool-leak-API grep check)
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginFixture.kt` - added `writeDataEnumConsumer` (the Mill twin of `SbtPluginFixture`'s dataenum consumer, hoisted for 28-03/28-04 reuse) and `resolveClasspathPaths` (resolves a `show` output's `PathRef` ref-strings down to real filesystem paths)
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginSubstitutionTest.kt` - MILL-01's rung-3 acceptance test
- `.planning/phases/28-mill-delivery/evidence/28-02-mill01-compileclasspath.txt` / `28-02-mill01-runclasspath.txt` / `28-02-mill01-run-output.txt` - the three committed measurement records

## Decisions Made
- `Jvm.callProcess`'s implicit `ctx: mill.api.TaskCtx` parameter cannot rely on its own default (`Task.ctx()`), since that default's `Task.ctx()` call is only valid lexically inside a `Task{...}` block, and `KettleClasspathOverride.substitute` is a plain function called FROM one, not written inside one -- fixed by threading an explicit `ctx: mill.api.TaskCtx` parameter through `substitute` and passing it via `(using ctx)` at the call site, both discovered via the real Mill 1.0.6 compiler's own error text ("Task.ctx() / Task.* APIs can only be used within a Task{...} block", then the compiler's own signature echo showing `ctx` is not a nameable argument -- it must be positional in a second parameter list).
- The `log` parameter's real type is `mill.api.daemon.Logger` (obtained via `Task.log`) -- no `mill.api.Logger` class exists in real Mill 1.0.6; the plan's Rung 1 guess was skipped once the real compiled type was visible via `Task.log`'s own signature.
- `KettleClasspathOverride.substitute`'s `roots` (ConsumerMain's `classpathRoot` args) must be filtered to paths that genuinely exist on disk. A real `probe.compileClasspath` run failed with `NoSuchFileException` on a `compile-resources` PathRef whose directory Mill never created (the module has no resources) -- `ConsumerMain`'s `ClasspathIndex.tocOf` checks `Files.isDirectory` and otherwise unconditionally opens the root as a `ZipFile`, which throws on a genuinely absent path. sbt's classpath entries are always pre-created directories/jars, so `kettle-sbt-plugin`'s sister `KettleClasspathOverride` never needed this guard -- a genuine Mill-vs-sbt difference, not a latent sbt bug.
- `mill show <module>.compileClasspath`/`.runClasspath`'s JSON array entries are Mill's own `PathRef` serialization (`ref:v0:<hash>:<path>` / `qref:v1:<hash>:<path>`), not bare filesystem paths -- a naive `File(rawEntry)` is silently never a valid file, which made the derived jar invisible to a content-based (`ZipFile`) filter until `MillPluginFixture.resolveClasspathPaths` was added to strip the ref/hash prefix. 28-01's `MillPluginPurityTest` never hit this because its own assertions were pure substring checks on the raw ref-string, never file-content checks.
- The already-derived `.tasty`-entry guard (`carriesTasty`) in `KettleClasspathOverride` is MILL-ONLY and load-bearing, not defensive scaffolding left over from the sbt port: unlike sbt's single shared `managedClasspath` override point (27-02) that feeds `compile`+`run`+`test` through ONE substitution pass, Mill's `compileClasspath` and `runClasspath` are two fully independent overrides. A Kettle-derived jar still carries the original Kotlin `@Metadata` annotations, so `carriesKotlinMetadata` alone would return `true` for it and a naive second pass would genuinely re-derive an already-derived jar.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `Jvm.callProcess`'s implicit `ctx` parameter cannot be named or defaulted outside a `Task{...}` block**
- **Found during:** Task 1 (real `mill --no-daemon compile` of the plugin module)
- **Issue:** The plan's literal template called `mill.util.Jvm.callProcess(mainClass = ..., classPath = ..., mainArgs = ...)` with no `ctx` argument, relying on its default value. Real Mill 1.0.6 rejected this with `Task.ctx() / Task.* APIs can only be used within a Task{...} block` (the default expression itself calls `Task.ctx()`, which is only valid lexically inside a `Task{...}` macro block -- `substitute` is a plain method called FROM one, not written inside one). A first fix attempt (`ctx = ctx` as a named argument) failed with a second, more informative compiler error confirming `ctx` is a real but un-nameable (separate-parameter-list) implicit parameter.
- **Fix:** Added an explicit `ctx: mill.api.TaskCtx` parameter to `KettleClasspathOverride.substitute`, and passed it to `callProcess` via a second parameter list: `)(using ctx)`. `KettleModule`'s two overrides supply `Task.ctx()` (valid there, since they ARE `Task{...}` blocks).
- **Files modified:** `kettle-mill-plugin/src/dev/kettle/mill/KettleClasspathOverride.scala`, `kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala`
- **Verification:** `mill --no-daemon compile` succeeds cleanly (no warnings after switching from positional `(ctx)` to `(using ctx)`).
- **Committed in:** `760f83f` (Task 1), call-site wiring in `f8b0301` (Task 2)

**2. [Rule 1 - Bug] KDoc wording change to avoid tripping this task's own literal tool-leak-API grep**
- **Found during:** Task 2 (running the plan's own acceptance-criteria checks after a clean compile)
- **Issue:** `KettleModule.scala`'s pre-existing (28-01-authored) trait scaladoc quotes Mill's own docs contrasting `Jvm.callProcess` against `Jvm.withClassLoader` -- but Task 2's own acceptance criterion `grep -cE 'withClassLoader|createClassLoader|ProcessBuilder|Runtime\.getRuntime' KettleModule.scala` must print `0`. The literal quoted API name and the literal acceptance grep contradict each other, the same authoring-bug shape 28-01 already documented for the `compileClasspath`/`runClasspath` tokens.
- **Fix:** Reworded the KDoc to describe "Mill's in-process classloader-based alternative" without naming the specific API, preserving the documented isolation rationale.
- **Files modified:** `kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala`
- **Verification:** `grep -cE 'withClassLoader|createClassLoader|ProcessBuilder|Runtime\.getRuntime' KettleModule.scala` prints `0`; `mill compile` still succeeds; the documented contrast is preserved in substance.
- **Committed in:** `f8b0301` (Task 2)

**3. [Rule 1 - Bug] Second denylist substring found in a KDoc comment**
- **Found during:** Task 1 (running the plan's own acceptance-criteria checks after a clean compile)
- **Issue:** `KettleClasspathOverride.scala`'s own KDoc for the `toolClasspath` parameter mentioned "ASM / kotlin-metadata-jvm" in prose describing what the isolated tool classpath contains -- tripping the plan's own `grep -c 'asm\|kotlin-metadata'` acceptance check (which must print `0`, guarding against a second hand-rolled denylist).
- **Fix:** Reworded to "tool-side classification/metadata-reading engine transitives" -- same meaning, no denylist-token substring.
- **Files modified:** `kettle-mill-plugin/src/dev/kettle/mill/KettleClasspathOverride.scala`
- **Verification:** `grep -c 'asm\|kotlin-metadata' KettleClasspathOverride.scala` prints `0`.
- **Committed in:** `760f83f` (Task 1)

**4. [Rule 1 - Bug] ConsumerMain's classpathRoot args included a non-existent Mill-managed directory**
- **Found during:** Task 3 (first real `mill show probe.compileClasspath` run against the acceptance-test consumer)
- **Issue:** `substitute`'s `roots` (the FULL original classpath, passed as `ConsumerMain`'s `[classpathRoot...]` args) included every classpath entry verbatim, including Mill's `compile-resources` `PathRef` for the `probe` module -- which has no resources, so Mill never actually creates that directory. `ConsumerMain`'s `ClasspathIndex.tocOf` checks `Files.isDirectory` and otherwise unconditionally opens the root as a `ZipFile`, which threw a real `NoSuchFileException` on the genuinely absent path, failing the whole `show` task.
- **Fix:** Filtered `roots` to only paths that exist on disk (`os.exists`) before building `ConsumerMain`'s argument list.
- **Files modified:** `kettle-mill-plugin/src/dev/kettle/mill/KettleClasspathOverride.scala`
- **Verification:** `mill show probe.compileClasspath` succeeds; the derivation still receives every REAL classpath root (jars and populated directories), only the phantom entry is dropped.
- **Committed in:** `d9bff01` (Task 3)

**5. [Rule 1 - Bug] `mill show` classpath entries are `PathRef` ref-strings, not bare paths**
- **Found during:** Task 3 (the acceptance test's first real run, after fixing deviation 4)
- **Issue:** `probe.compileClasspath`/`.runClasspath`'s `show` JSON array entries are Mill's own `PathRef` serialization (`ref:v0:<hash>:<path>` / `qref:v1:<hash>:<path>`), not bare filesystem paths. The test's content-based derived-jar filter (`File(entry).isFile`) was always false on the raw ref-string, so the real derived jar (genuinely present in the classpath, confirmed by a real `Kettle: deriving` log line) was invisible to the assertion, which reported `found 0` candidates.
- **Fix:** Added `MillPluginFixture.resolveClasspathPaths`, which strips the `(q)ref:v<n>:<hash>:` prefix via regex before any `File`/`ZipFile`-based inspection; the test now resolves both `compileCp`/`runCp` through this helper instead of the raw `showJsonEntries` list.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginFixture.kt`, `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginSubstitutionTest.kt`
- **Verification:** the derived jar is found (exactly one candidate per target), its path is confirmed rooted under a `.dest` directory, and `kotlin-stdlib`/tool-leak/`tasty-core` checks all resolve correctly against real files.
- **Committed in:** `d9bff01` (Task 3)

**6. [Rule 1 - Bug] Mill's task-id output prefix broke an exact-line match on the run marker**
- **Found during:** Task 3 (first real `probe.run` acceptance run, after fixing deviation 5)
- **Issue:** Mill prefixes each line of forked-process output with its own `[<taskId>] ` marker (e.g. `[77] KETTLE-MILL-RUN=8`), so the test's exact-line-match assertion (`.lines().map{it.trim()}.any{it == "KETTLE-MILL-RUN=8"}`) failed even though the real forked JVM genuinely printed the correct value.
- **Fix:** Switched to a substring check (`runResult.output.contains("KETTLE-MILL-RUN=8")`), mirroring the sbt sister test's own assertion style.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginSubstitutionTest.kt`
- **Verification:** `MillPluginSubstitutionTest` passes; the real run output (recorded in evidence) shows the exact `[77] KETTLE-MILL-RUN=8` line.
- **Committed in:** `d9bff01` (Task 3)

---

**Total deviations:** 6 auto-fixed, all Rule 1 (bugs found via real compilation/execution against a genuine Mill 1.0.6 -- never simulated). No architectural changes; no Rule 4 escalations.
**Impact on plan:** All six fixes were required for the plan's own stated acceptance criteria to pass for real. No scope creep -- classification/caching/derivation remain fully delegated to `kettle-consumer-support` and Mill's own subprocess API throughout.

## Issues Encountered
- The mandatory full-spike-suite verification run (`./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"`, 22 tests, `BUILD SUCCESSFUL in 22m 5s`) cosmetically regenerated 22 already-committed Phase 26/27/28 evidence files (fresh temp-path/timestamp content, identical measured outcomes) -- reverted via `git checkout --`, the same precedent `26-04/26-05/27-01-SUMMARY.md` already documented. This plan's own three new 28-02 evidence files (genuinely new, not regenerated duplicates) were kept and committed.

## Next Phase Readiness
- `KettleClasspathOverride.substitute` and both `KettleModule` overrides are the real, working MILL-01 substitution mechanism -- 28-03 (hostile-neighbour + fork-isolation measurement) and 28-04 (cache no-op) both build directly on this without further mechanism changes.
- `MillPluginFixture.writeDataEnumConsumer` and `resolveClasspathPaths` are the canonical Phase 28 harness additions 28-03/28-04 should reuse rather than re-authoring.
- The still-open Mill-isolation question from `26-SPIKE-VERDICT.md`/28-01 (does the forked `Jvm.callProcess` invocation of `ConsumerMain` keep ASM/`kotlin-metadata-jvm` out of the Mill daemon's classloader under a hostile-neighbour conflict) remains 28-03's job to measure directly -- this plan proved derivation works correctly under normal conditions but did not yet stress-test isolation against a conflicting dependency.

---
*Phase: 28-mill-delivery*
*Completed: 2026-09-08*

## Self-Check: PASSED

All 7 cited files found on disk; all 3 cited commit hashes (`760f83f`, `f8b0301`, `d9bff01`) found in `git log`.
