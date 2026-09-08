---
phase: 28-mill-delivery
plan: 04
subsystem: build-tooling
tags: [mill, scala3, kotlin-interop, task-caching, kettle-consumer-support]

# Dependency graph
requires:
  - phase: 28-mill-delivery
    plan: 02
    provides: "KettleClasspathOverride.substitute (real classify/cache/derive/substitute mechanism), KettleModule.compileClasspath/.runClasspath, MillPluginFixture.writeDataEnumConsumer"
  - phase: 28-mill-delivery
    plan: 03
    provides: "Mill's persistent-daemon isolation CONFIRMED PASS (not directly used by this plan, which is deliberately --no-daemon throughout, but confirms no isolation-hardening is owed by this plan's own no-op mechanism)"
provides:
  - "MILL-02, MEASURED PASS: a three-run (cold/warm/cache-deleted) real --no-daemon Mill subprocess proof that the derived jar's on-disk mtime+SHA-256 are byte-identical across the warm run, with a cold-cache negative control proving genuine re-derivation, not a silently skipped task"
  - "MEASURED FINDING closing 28-RESEARCH Pitfall 6: Mill's OWN disk-based, project-scoped Task-level evaluator cache -- distinct from DerivedJarCache -- skips re-executing the compileClasspath/runClasspath override Task body ENTIRELY on an unchanged warm run; this required an additional 'mill clean <target>' invocation ahead of the cache-deleted negative control to force genuine Task re-evaluation, since Mill's own cache has no dependency edge on the external KETTLE_CACHE_DIR env var"
  - "28-RESEARCH Open Question 4 / Pattern 2 CLOSED with a measured decision: the monolithic per-classpath Task shape is RETAINED (Rung 1) -- recorded in-source in KettleClasspathOverride's own scaladoc, not only in this SUMMARY"
  - "MillPluginCacheNoOpTest -- the committed cold/warm/cache-deleted-control evidence 28-06's gate cites for MILL-02"
affects: [28-05, 28-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "'mill clean <target>' (a real Mill task, not a flag) is required to force genuine Task re-evaluation across separate --no-daemon invocations of the SAME projectDir when the change under test (an external env var like KETTLE_CACHE_DIR) is invisible to Mill's own Task-input hashing -- a bare re-run of the same 'show' command is NOT sufficient once Mill's own on-disk out/ cache already holds an up-to-date result"
    - "Mill's compileClasspath and runClasspath, evaluated within the SAME cold invocation (runClasspath depends on compile, which depends on compileClasspath), can legitimately produce BOTH a 'Kettle: deriving' (cache miss) AND a 'Kettle: cache hit' log line in one single subprocess run -- this is correct cross-target DerivedJarCache reuse WITHIN one process, not evidence of a pre-warm cache, and must not be asserted against"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginCacheNoOpTest.kt
    - .planning/phases/28-mill-delivery/evidence/28-04-mill02-cache-noop.txt
  modified:
    - kettle-mill-plugin/src/dev/kettle/mill/KettleClasspathOverride.scala

key-decisions:
  - "Per-jar cache-granularity Open Question 4: Rung 1 fired -- the monolithic Task shape from 28-02 is RETAINED unchanged. This plan's own measurement went further than merely confirming the no-op bar: it showed Mill's OWN Task-level cache already skips the ENTIRE override Task on an unchanged build, one layer above DerivedJarCache. The two layers are complementary (Mill: 'does this Task need to re-run', DerivedJarCache: 'has THIS jar already been derived') -- a Task.traverse-per-jar decomposition would add real API-surface cost with no observable caching benefit for either layer's bar."
  - "Run 1's own output legitimately contains BOTH a cache-miss ('Kettle: deriving') and a cache-hit ('Kettle: cache hit') line for the SAME artifact -- because 'show probe.runClasspath' transitively evaluates compileClasspath (which derives) and then runClasspath (whose DerivedJarCache lookup then hits, moments later, in the SAME subprocess). This is correct within-run reuse mirroring 28-02's own carriesTasty double-derivation guard, not a test bug or a pre-warm cache; the test does NOT assert cache-hit absence on run 1."
  - "A bare re-run of the SAME 'show probe.runClasspath' command is NOT sufficient to prove the cache-deleted negative control (run 3), because Mill's own disk-based Task-level cache (persisted in the SAME projectDir's out/ across all three --no-daemon invocations) has no dependency edge on the external KETTLE_CACHE_DIR env var read inside the Task body -- deleting that directory alone left Mill's own cached Task output untouched, and run 3 silently skipped just like run 2. Fixed by adding an explicit 'mill clean probe.runClasspath' invocation immediately before run 3, forcing Mill to forget its own cached result and genuinely re-execute the Task body, which then reads the now-deleted KETTLE_CACHE_DIR and re-derives for real."

requirements-completed: []  # 28-04 carries requirements: [] -- MILL-01/02/03 tick in the phase-closing plan (28-06)

# Metrics
duration: ~55min
completed: 2026-09-08
---

# Phase 28 Plan 04: MILL-02 three-run cache no-op proof + per-jar cache-granularity decision Summary

**Proved, via three real sequential `--no-daemon` Mill subprocess invocations, that the cached derived jar's on-disk mtime and SHA-256 are byte-identical across a warm run and that a cache-deleted control genuinely re-derives -- and discovered along the way that Mill's OWN disk-based Task-level cache (not just `DerivedJarCache`) is what makes the warm run a no-op, which required a `mill clean` step to genuinely re-test the cold-cache negative control, and closes 28-RESEARCH's per-jar decomposition question by keeping the monolithic Task shape.**

## Performance

- **Duration:** ~55 min
- **Tasks:** 2/2 completed
- **Files modified:** 3 (1 new Kotlin test file, 1 new evidence file, 1 modified Scala file)
- **Real wall-clock cost of `MillPluginCacheNoOpTest` alone:** ~1m40s-2m10s (four sequential `mill --no-daemon` invocations: three `show probe.runClasspath` + one `clean probe.runClasspath`)
- **Full `dev.kettle.gradle.spike.*` suite (28 tests):** `BUILD SUCCESSFUL in 25m 17s`

## Accomplishments

- **MILL-02 is MEASURED PASS, not assumed.** `MillPluginCacheNoOpTest`: run 1 (cold) genuinely derives (`Kettle: deriving [compileClasspath] ... (cache miss key=...)`); run 2 (warm, identical command/project/isolation/env) leaves the cached entry's `lastModifiedTime` and SHA-256 EXACTLY unchanged; run 3 (cache root deleted, plus a forced `mill clean probe.runClasspath`) genuinely regenerates the SAME `(hash, kettleVersion, scalaVersion)`-keyed filename with a fresh mtime and identical content. Verbatim `MILL-02 second consecutive build is a no-op: PASS` recorded in the committed evidence.
- **A real, previously-unmeasured finding closes 28-RESEARCH Pitfall 6 authoritatively, not merely "confirmed either way":** run 2 shows NEITHER a `Kettle: deriving` NOR a `Kettle: cache hit` line -- Mill's own disk-based, project-scoped Task-level evaluator cache (persisted in `out/` across separate `--no-daemon` invocations of the SAME `projectDir`) skips re-executing the `compileClasspath`/`runClasspath` override `Task` body ENTIRELY once its inputs are unchanged. This is one layer ABOVE `DerivedJarCache` -- Mill's own cache decides whether the Task runs at all; `DerivedJarCache` is only ever consulted if it does.
- **This same finding initially broke the plan's literal cold-cache negative control**, and was diagnosed rather than silently worked around: deleting the external `KETTLE_CACHE_DIR` directory alone left run 3 ALSO silently skipped (Mill's own cache has no dependency edge on that env var, since it is a plain `sys.env` read inside the Task body, not a declared Task input). Fixed by inserting a real `mill clean probe.runClasspath` invocation (a genuine Mill task, not a flag -- confirmed via `mill --help`) immediately before run 3, forcing Mill to forget its own cached Task output and genuinely re-execute the override, which then observes the deleted cache and re-derives for real.
- **A second, correctness-only test fix:** run 1's own output legitimately contains a `Kettle: cache hit [runClasspath]` line alongside its `Kettle: deriving [compileClasspath]` line, because `show probe.runClasspath` transitively evaluates BOTH targets within the SAME cold subprocess (`runClasspath` depends on `compile`, which depends on `compileClasspath`) -- `compileClasspath` derives first; `runClasspath`'s own `DerivedJarCache` lookup then legitimately hits the entry `compileClasspath` just stored, moments earlier, in the same process. This is correct within-run cache reuse (28-02's `carriesTasty` guard makes a genuine double-derivation impossible), not evidence the cache was pre-warm -- the test does not assert cache-hit absence on run 1, only that a genuine cache-miss derivation line is present somewhere.
- **28-RESEARCH Open Question 4 (per-jar cache-granularity) CLOSED: Rung 1 fired, monolithic form RETAINED.** The measurement above made the decision even more clear-cut than the plan's own default framing: since Mill's own Task-level cache already skips the WHOLE override on an unchanged build, a per-jar `Task.traverse` decomposition would only matter for the case where the Task DOES re-run (e.g. a new sibling dependency) -- and in that case, `DerivedJarCache` already gives already-processed entries an instant hit regardless of whether the surrounding Task is monolithic or per-jar-decomposed. The decision, with full reasoning, is recorded in-source in `KettleClasspathOverride`'s own scaladoc (not only in this SUMMARY), satisfying the plan's own "recorded both in-source and in the SUMMARY" bar.
- **Full `dev.kettle.gradle.spike.*` suite (28 tests, all of Phase 26/27/28's build-tool layers plus the shared spike harness) green** in one sequential run, including `MillPluginSubstitutionTest` and `MillPluginHostileNeighborTest` with zero regression from the Task 2 scaladoc-only source change.

## Task Commits

Each task was committed atomically:

1. **Task 1: MillPluginCacheNoOpTest -- cold/warm/cache-deleted three-run proof** - `24f2649` (test)
2. **Task 2: per-jar cache-granularity decision (Rung 1, monolithic retained) recorded in-source** - `f10d741` (docs)

_No separate plan-metadata commit was made per this execution's instructions -- STATE.md/ROADMAP.md are hand-edited directly per the project's gsd-tools-corruption workaround; see the STATE.md update accompanying this SUMMARY. This plan does NOT touch REQUIREMENTS.md (carries `requirements: []`)._

## Files Created/Modified

- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginCacheNoOpTest.kt` - new file: the three-run (cold/warm/cache-deleted, with an inserted `mill clean` step ahead of run 3) cache no-op proof, mirroring `SbtPluginCacheNoOpTest`'s shape (read-only, never copied)
- `kettle-mill-plugin/src/dev/kettle/mill/KettleClasspathOverride.scala` - added a scaladoc block recording the per-jar cache-granularity decision (Rung 1: monolithic retained) with its full measured justification, satisfying the plan's in-source acceptance bar (`grep -qE 'MILL-02|Pitfall 6|per-artifact cache granularity'`)
- `.planning/phases/28-mill-delivery/evidence/28-04-mill02-cache-noop.txt` - the committed evidence: header, three per-run `Kettle:`-line dumps, the measured "Mill task-level re-execution on the warm run: skipped-entirely" finding, the cache-entry filename, the run 1/2/3 mtime+SHA-256 table, and the verbatim `MILL-02 second consecutive build is a no-op: PASS` line

## Decisions Made

- **Rung 1 fired for the per-jar cache-granularity question** (see key-decisions above and the in-source scaladoc) -- the monolithic `compileClasspath`/`runClasspath` Task shape from 28-02 needed no change; `DerivedJarCache`'s real per-artifact granularity is sufficient underneath Mill's own whole-Task caching layer.
- **`mill clean <target>` is the correct mechanism** to force genuine Task re-evaluation across separate `--no-daemon` invocations of the same `projectDir` when the variable under test is invisible to Mill's own Task-input hashing (an external env var read via `sys.env` inside the Task body, not a declared Task dependency) -- a real Mill task (verified via `mill --help`: "delete the output of `foo.assembly` to force re-evaluation"), not a CLI flag or a workaround.
- **Run 1's own output is allowed to contain a `Kettle: cache hit` line** alongside its `Kettle: deriving` line, since Mill's `runClasspath` transitively evaluates through `compile` -> `compileClasspath` within the SAME cold subprocess -- the test does not assert cache-hit absence on run 1, only that a genuine cache-miss line is present.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] The plan's literal "run the SAME command a third time" cold-cache negative control did not force real re-derivation**
- **Found during:** Task 1's first real test run
- **Issue:** Deleting `cacheDir` and re-running the identical `mill show probe.runClasspath --no-daemon` command a third time produced NO `Kettle:` log lines at all and left the (now-empty) cache directory with zero entries -- the assertion `expected exactly one cache entry after run 3, found 0` failed. Root cause: Mill's own disk-based Task-level evaluator cache (persisted in the SAME `projectDir`'s `out/` directory across all three `--no-daemon` invocations) considered `compileClasspath`/`compile`/`runClasspath` already up-to-date from run 1/2's inputs (which never changed from Mill's own Task-input-hashing perspective -- `KETTLE_CACHE_DIR` is a plain `sys.env` read inside the Task body, not a declared Task input), so it silently skipped re-executing the override Task body entirely, exactly as it had for run 2 -- but this time defeating the negative control rather than merely proving the no-op.
- **Fix:** Inserted a real `ExternalLauncher.runMill(..., args = listOf("clean", "probe.runClasspath"), ...)` invocation immediately before run 3, forcing Mill to delete its own cached Task output and genuinely re-execute the override on the next `show` -- which then reads the (still-deleted) `KETTLE_CACHE_DIR`, observes a real cache miss, and re-derives.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginCacheNoOpTest.kt`
- **Verification:** run 3's own output now contains `Kettle: deriving [runClasspath] ... (cache miss key=...)`; a new cache entry with the SAME `(hash, kettleVersion, scalaVersion)` filename reappears with a fresh mtime and identical SHA-256 content.
- **Committed in:** `24f2649` (Task 1)

**2. [Rule 1 - Bug] Run 1's own assertion incorrectly treated a legitimate within-run cache hit as a failure**
- **Found during:** Task 1's first real test run (same run as deviation 1)
- **Issue:** The initial assertion `if (run1.output.contains("Kettle: cache hit ["))  fail(...)` fired on run 1's own genuine, correct output -- `show probe.runClasspath` transitively evaluates `compileClasspath` (derives, cache miss) then `compile` then `runClasspath` (looks up `DerivedJarCache`, gets a legitimate hit against the entry `compileClasspath` just stored moments earlier in the SAME cold subprocess). This is correct cross-target reuse WITHIN one run, not evidence of a pre-warm cache.
- **Fix:** Removed the "run 1 must not contain cache hit" assertion, replacing it with an explanatory code comment; kept the assertion that a genuine `Kettle: deriving [` cache-miss line is present somewhere in run 1's output.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginCacheNoOpTest.kt`
- **Verification:** `MillPluginCacheNoOpTest` passes cleanly with run 1's own legitimate cache-hit line present and unasserted-against.
- **Committed in:** `24f2649` (Task 1)

---

**Total deviations:** 2 auto-fixed, both Rule 1 (bugs found via real subprocess execution against genuine Mill 1.0.6 -- never simulated). No architectural changes; no Rule 4 escalations. Both fixes were required for the plan's own stated acceptance criteria to pass for real, and both are themselves valuable, disclosed MEASURED FINDINGS about Mill's own task-caching model (28-RESEARCH Pitfall 6), not merely bugs to route around silently.

## Issues Encountered

- One genuinely orphaned sbt 2.x thin-client server process (`/tmp/k26sbt2x-...`, from the pre-existing Phase 26 `SbtMajorVersionSplitProbeTest`, unrelated to this plan's own Mill-only code) was left running after the mandatory full-spike-suite verification run, driving free host memory down to ~64MB. Killed it (`kill -9`) after confirming no active Gradle/test process depended on it, restoring ~940MB free RAM -- the same documented environmental hygiene pattern `27-05-SUMMARY.md`/`28-01-SUMMARY.md`/STATE.md already carry forward, not a defect introduced by this plan.
- The mandatory full-spike-suite verification run (`./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"`, 28 tests, `BUILD SUCCESSFUL in 25m 17s`) cosmetically regenerated 28 already-committed Phase 26/27/28 evidence files (fresh temp-path/timestamp content, identical measured outcomes, confirmed via `git diff` before reverting) -- reverted via `git checkout --`, the same precedent `26-04`/`27-01..05`/`28-01..03-SUMMARY.md` already documented. This plan's own new `28-04-mill02-cache-noop.txt` evidence file was likewise cosmetically regenerated by the same run and reverted to its Task-1-committed content (byte-identical measured outcome, only the temp path and timestamps differed).

## Next Phase Readiness

- MILL-02 is now proven the way SBT-02 already is: a genuine three-run cache no-op with a real cache-deleted negative control, byte-identical mtime+SHA-256 across the warm run. 28-05 (Arrow validation) and 28-06 (phase gate) can cite `28-04-mill02-cache-noop.txt` directly.
- **The per-jar cache-granularity question (28-RESEARCH Open Question 4) is CLOSED for the whole phase:** the monolithic Task shape is retained; no further caching-mechanism work is owed by 28-05's Arrow run (multiple sibling dependencies) -- it can be interpreted directly against this plan's measured baseline (Mill's own Task-level cache handles the "did anything change" question; `DerivedJarCache` handles "has this specific jar been derived" with real per-artifact granularity regardless of Task shape).
- **A new reusable harness pattern for any future Phase 28 plan needing to force genuine Mill Task re-evaluation across separate invocations:** `mill clean <target>` before a same-project re-run, whenever the variable under test is not a declared Mill Task input (e.g. an env-var-driven override like `KETTLE_CACHE_DIR`).

---
*Phase: 28-mill-delivery*
*Completed: 2026-09-08*

## Self-Check: PASSED

All 3 cited files found on disk; both cited commit hashes (`24f2649`, `f10d741`) found in `git log`.
