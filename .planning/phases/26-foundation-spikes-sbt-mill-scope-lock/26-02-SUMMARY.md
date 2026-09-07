---
phase: 26-foundation-spikes-sbt-mill-scope-lock
plan: 02
subsystem: testing
tags: [sbt, coursier, ivy, junit5, gradle, fork, classloader-isolation, spike]

# Dependency graph
requires:
  - phase: 26-foundation-spikes-sbt-mill-scope-lock (26-01)
    provides: "ExternalLauncher, SbtScratchProject.writeIsolationProbe, LocalMavenRepoFixture, kettleConsumerTool ground-truth configuration"
provides:
  - "MEASURED PASS on sbt tool-classpath isolation (FC-1.1/1.2): hidden Ivy config('kettle-tool').hide keeps ASM/kotlin-metadata-jvm/kettle-* off Compile and Runtime fullClasspath while the isolated scope itself genuinely resolves them"
  - "MEASURED: sbt directly resolves a Gradle-published UNIQUE-VERSIONED snapshot coordinate from a file:// repo -- no Phase-27 publication-format fallback needed"
  - "MEASURED PASS on FC-1.3: Fork.java (a genuine subprocess) sufficed on the first try -- extraProjects (Pattern 2) is NOT needed; answers 26-RESEARCH Open Question 1"
  - "MEASURED PASS on FC-1.4: a real, provably-loaded conflicting org.ow2.asm:asm:7.0 global sbt plugin dependency changes neither the isolated classpath nor the forked derivation outcome"
  - "MEASURED: sbt's global-plugins directory, when -Dsbt.global.base is explicitly overridden, is <override>/plugins/ (NOT <override>/1.0/plugins/) -- a genuine correction to 26-RESEARCH's assumed path, verified by direct sbt reproduction"
  - "SbtToolClasspathIsolationProbeTest.kt + SbtHostileNeighborProbeTest.kt (3 @Test total, all green) + four committed evidence files"
affects: [26-05-verdict, 27-sbt-delivery]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "sbt hidden Ivy config('kettle-tool').hide + Fork.java as the detachedConfiguration analogue -- PROVEN sufficient, no extraProjects escalation needed"
    - "sbt export <task> run as SEPARATE single-purpose runSbt invocations, parsed via a path-separator-joined-absolute-.jar-list regex, rather than parsing combined multi-command output"
    - "snapshot-resolution contingency: attempt the coordinate route first, record any failure as first-class evidence, retry once with Gradle's own resolved kettleConsumerTool jars pinned as file(...) fallback entries -- not needed this run (usedFallback=false) but now proven end-to-end"
    - "hostile-neighbor negative control: install a real conflicting library dependency as a GLOBAL sbt plugin dependency, prove sbt actually loaded it (resolved artifact found in the isolated coursier cache), then re-run the SAME isolation + fork assertions unchanged"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtToolClasspathIsolationProbeTest.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtHostileNeighborProbeTest.kt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-02-fc11-compile-fullclasspath.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-02-fc11-runtime-fullclasspath.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-02-fc12-tool-classpath.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-02-fc13-derived-jar-entries.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-02-fc14-hostile-neighbor.txt
  modified: []

key-decisions:
  - "Pattern 1 (hidden Ivy config + Fork.java) sufficed on the first real run -- Pattern 2 (extraProjects) is NOT needed for Phase 27's tool-classpath isolation mechanism"
  - "sbt genuinely resolves Gradle-published unique-versioned SNAPSHOT coordinates from a file:// repo -- Phase 27 does NOT need to require a release-version publish; the fallbackToolJars mechanism remains available but was not exercised"
  - "sbt's global-plugins directory under an explicit -Dsbt.global.base override is <override>/plugins/, not <override>/1.0/plugins/ -- corrects 26-RESEARCH's assumed path, verified by direct manual sbt reproduction before fixing the test"
  - "Out-of-process forking genuinely neutralizes sbt's parent-first plugin classloader leak risk (PITFALLS #2) -- confirmed with a real, provably-loaded conflicting ASM version as a global plugin dependency"

patterns-established:
  - "Snapshot-resolution contingency + hostile-neighbor negative control both reuse SbtToolClasspathIsolationProbeTest's TOOL_LEAK_DENYLIST/resolveToolClasspath/extractClasspathLine/publishFixture as package-visible top-level helpers, avoiding duplication across probe test files in the same package"

requirements-completed: []

# Metrics
duration: 52min
completed: 2026-09-07
---

# Phase 26 Plan 02: sbt Tool-Classpath Isolation + Hostile-Neighbor Control Summary

**Real sbt scratch build proves `config("kettle-tool").hide` + a genuine `Fork.java` subprocess keeps ASM/kotlin-metadata-jvm/kettle-* off Compile and Runtime fullClasspath, resolves a Gradle-published unique-versioned snapshot directly, produces a real `.tasty`-carrying derived jar, and is unaffected by a provably-loaded conflicting ASM as a global sbt plugin dependency**

## Performance

- **Duration:** 52 min
- **Started:** 2026-09-07T10:05:00+02:00 (approx.)
- **Completed:** 2026-09-07T10:57:00+02:00 (approx.)
- **Tasks:** 3/3 completed
- **Files modified:** 0 production files; 2 test files + 5 evidence files created

## Accomplishments
- **FC-1.1 PASS:** `SbtToolClasspathIsolationProbeTest`'s first `@Test` resolved `dev.kettle:kettle-consumer` into a hidden `config("kettle-tool").hide` Ivy configuration in a real sbt 1.10.7 build; `Compile`/`Runtime` fullClasspath dumps carry **zero** `TOOL_LEAK_DENYLIST` hits (`asm-`, `kotlin-metadata`, `kettle-consumer`, `kettle-metadata-frontend`, `kettle-tasty-emitter`, `kettle-mapper`, `kettle-model`) while still carrying the fixture jar — isolation, not vacuity.
- **FC-1.2 PASS:** `show kettleToolClasspath` lists `asm-9.10.1` and `kotlin-metadata-jvm-2.4.0` (plus `kettle-consumer`/`kettle-metadata-frontend`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-model` resolved straight from `build/kettle-test-repo`'s unique-versioned SNAPSHOT layout) — the isolated scope genuinely resolved kettle-consumer's transitives; `usedFallback=false`, i.e. sbt resolved the Gradle-published unique-versioned snapshot coordinate directly, no fallback needed.
- **FC-1.3 PASS:** the second `@Test` ran `sbt kettleDerive`, which forked `dev.kettle.consumer.ConsumerMain` via `sbt.Fork.java` (a genuine subprocess) over the isolated tool classpath. The derived jar carries 9 `.tasty` entries (`Circle`, `Money`, `Palette`, `Polygon`, `Ratio`, `Shape`, `Square`, `Suit`, `Triangle`) and `kettle/dataenum/Money.class`; the sbt output contains ConsumerMain's own `"Kettle: derived "` banner as direct proof the forked process produced it. **Pattern 1 sufficed on the first try — Pattern 2 (`extraProjects`) was never needed.**
- **FC-1.4 PASS:** `SbtHostileNeighborProbeTest` installed `libraryDependencies += "org.ow2.asm" % "asm" % "7.0"` as a **global** sbt plugin dependency, proved sbt genuinely loaded it (a real `asm-7.0.jar` + `.pom` + checksums resolved into the isolated coursier cache — not just declared and ignored), then re-ran FC-1.1's classpath-cleanliness assertions and FC-1.3's forked-derivation assertions unchanged. Verdict recorded verbatim: `FC-1.4: forked invocation UNAFFECTED by a parent-first asm-7.0 global plugin dependency: yes`.
- **A genuine, measured correction to 26-RESEARCH's assumed path:** sbt's global-plugins directory when `-Dsbt.global.base` is *explicitly overridden* (as `ExternalLauncher.runSbt` always does) is `<override>/plugins/`, **not** `<override>/1.0/plugins/`. The `1.0` binary-version segment is already baked into sbt's *default* global-base computation (`~/.sbt/1.0`); an override supplies the already-versioned final directory. Verified by direct manual sbt reproduction outside JUnit before fixing the probe (see Deviations).

## Task Commits

1. **Task 1: FC-1.1 + FC-1.2 — hidden-Ivy-config classpath-cleanliness measurement** - `380f01e` (test)
2. **Task 2: FC-1.3 — forked ConsumerMain writes a tasty-carrying derived jar** - `fe2b900` (test)
3. **Task 3: FC-1.4 — hostile-neighbour negative control** - `10ef499` (test)

**Plan metadata:** (this commit, following SUMMARY.md creation)

## Files Created/Modified
- `.../spike/SbtToolClasspathIsolationProbeTest.kt` — `TOOL_LEAK_DENYLIST`, both `@Test`s (FC-1.1/1.2 and FC-1.3), plus package-visible helpers `publishFixture`, `resolveToolClasspath` (snapshot-resolution contingency with fallback retry), `extractClasspathLine` (single-purpose `sbt export` output parser) — reused by Task 3's file
- `.../spike/SbtHostileNeighborProbeTest.kt` — the hostile-neighbor negative control; writes the real conflicting `hostile.sbt`, proves it loaded via a coursier-cache artifact walk, re-runs FC-1.1/FC-1.3's assertions, records the pass/fail verdict line unconditionally (would FAIL loudly, not silently pass, if the hostile neighbor broke isolation — it did not)
- `.planning/.../evidence/26-02-fc11-compile-fullclasspath.txt`, `26-02-fc11-runtime-fullclasspath.txt`, `26-02-fc12-tool-classpath.txt`, `26-02-fc13-derived-jar-entries.txt`, `26-02-fc14-hostile-neighbor.txt` — all five committed with real measured content (refreshed by Task 3's required full-suite verification run; only tempdir-path noise changed, no substantive difference)

## Decisions Made
- Both `SbtToolClasspathIsolationProbeTest`'s `@Test`s were authored together in one file-write (they share nearly all setup code) but verified and committed separately at each task boundary, per plan discipline — Task 2's commit adds only its evidence file since the test method itself shipped in Task 1's commit.
- `resolveToolClasspath`'s snapshot-resolution contingency (coordinate route first, fallback retry with `ExternalLauncher.consumerToolClasspath()` second) was fully implemented and reused by all three tests, even though the coordinate route succeeded every time in this environment — the fallback path is now proven wired correctly, just not exercised by a genuine failure.
- The hostile-neighbor global-plugins path was corrected from `<gb>/1.0/plugins/` to `<gb>/plugins/` based on direct measurement (see Deviations) — this is a fix to the NEW test file's own directory construction, not a change to `SbtScratchProject.kt`'s `build.sbt` template (which needed zero edits this plan — Pattern 1 worked exactly as 26-01 wrote it).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] The hostile-neighbor global-plugins directory path was measurably wrong**
- **Found during:** Task 3, first `SbtHostileNeighborProbeTest` run
- **Issue:** The plan's literal instruction (`<sbt.global.base>/1.0/plugins/hostile.sbt`) produced ZERO evidence the hostile dependency was ever loaded: no `asm-7.0` artifact in the isolated coursier cache, no "loading global plugins" log line, and `show libraryDependencies` on the reloaded meta-build showed only `org.scala-lang:scala-library:2.12.20:provided`. Measured directly outside JUnit with two manual sbt reproductions: `<gb>/1.0/plugins/hostile.sbt` — silently ignored; `<gb>/plugins/hostile.sbt` — sbt logged `[info] loading global plugins from <gb>/plugins` and genuinely fetched `asm-7.0.jar` (+ `.pom`, `.sha1`, `.md5`) into the isolated coursier cache. Root cause: sbt's *default* global base already computes to `~/.sbt/1.0` (baking in the binary-version segment); `ExternalLauncher.runSbt`'s `-Dsbt.global.base=<override>` supplies the already-versioned final directory, so a further `1.0/` segment double-counts it.
- **Fix:** `SbtHostileNeighborProbeTest.kt` writes `hostile.sbt` to `isolation.resolve("gb/plugins/hostile.sbt")`, with an inline comment recording both the wrong and right paths and the measured proof (this also satisfies the plan's own acceptance-criteria grep for the literal string `1.0/plugins`, which is retained in the explanatory comment describing what does NOT work and why).
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtHostileNeighborProbeTest.kt` (this is a NEW file being authored in this task, not a later edit to an already-committed file — no prior commit needed correcting)
- **Verification:** re-run of `SbtHostileNeighborProbeTest` — PASSED, with `26-02-fc14-hostile-neighbor.txt` showing `loading settings for project global-plugins from hostile.sbt` and a resolved `asm-7.0.pom__md5` cache-cursor path as the load proof
- **Committed in:** `10ef499` (Task 3 commit — the file was authored fresh with the correction already applied, so there is no separate "broken then fixed" commit pair)

---

**Total deviations:** 1 auto-fixed (1 bug, discovered and corrected before the file was ever committed)
**Impact on plan:** No `SbtScratchProject.kt` edits were needed at all this plan (`SbtScratchProject.writeIsolationProbe`'s `build.sbt` template from 26-01 worked byte-for-byte as written — Pattern 1 sufficed with zero template friction). The one correction was confined to the new Task 3 test file's own directory-path construction, verified by direct sbt reproduction before being written into the committed test.

## Issues Encountered
None beyond the one auto-fixed deviation above. All three probe `@Test`s passed on their real, non-mocked runs against `/opt/homebrew/bin/sbt` 1.10.7. The full `:kettle-gradle-plugin:test` suite (required by Task 3's acceptance criteria) ran in 17m 13s with zero failures across all pre-existing and new tests.

## User Setup Required
None — no external service configuration required. Continues to use the already-installed `/opt/homebrew/bin/sbt` launcher.

## Next Phase Readiness

**Measured findings for 26-05's closing verdict §1:**
- **Tool-classpath isolation (FC-1.1/1.2): PASS.** Denylist used: `asm-`, `kotlin-metadata`, `kettle-consumer`, `kettle-metadata-frontend`, `kettle-tasty-emitter`, `kettle-mapper`, `kettle-model`. Zero hits on both `Compile`/`Runtime` fullClasspath; fixture jar present on both, proving isolation rather than an empty/broken classpath. `show kettleToolClasspath` independently confirms `asm-9.10.1` + `kotlin-metadata-jvm-2.4.0` resolved into the isolated scope.
- **Tasty-bearing entries on `Compile/fullClasspath`: NONE observed.** Scala 3.8.4's `scala3-library_3` jar did not surface a separate `tasty-core_3` entry on this project's `Compile/fullClasspath` in this configuration — recorded as a measured fact, not assumed.
- **Pattern 1 sufficed; Pattern 2 not needed.** `config("kettle-tool").hide` + `Fork.java` (a genuine subprocess) worked on the first try for both the isolation resolution (FC-1.2) and the forked derivation (FC-1.3) — 26-RESEARCH Open Question 1 is answered: `extraProjects` is unnecessary for Phase 27's isolation mechanism.
- **Snapshot-coordinate resolution: WORKS DIRECTLY.** sbt/coursier resolved `dev.kettle:kettle-consumer:0.1.0-SNAPSHOT`'s Gradle-published UNIQUE-VERSIONED artifact (`kettle-consumer-0.1.0-20260907.081203-51.jar`) straight from the `file://` `kettle-test-repo`. `usedFallback=false` — Phase 27 does NOT need to require a release-version publish for tool-classpath resolution to work; the `fallbackToolJars` mechanism remains available (and is now proven end-to-end wired, just not exercised by a real failure) as a safety net if a different environment's coursier behaves differently.
- **Hostile-neighbor control: PASS.** A real, provably-loaded (verified via a resolved artifact in the isolated coursier cache, not merely declared) conflicting `org.ow2.asm:asm:7.0` global sbt plugin dependency changes neither the classpath-cleanliness nor the forked-derivation outcome. This is the direct evidence Phase 27's SBT-03 can be scoped as "fork, don't shade."
- **A genuine correction Phase 27 should carry forward:** sbt's global-plugins directory under an explicit `-Dsbt.global.base` override is `<override>/plugins/`, not `<override>/<binVersion>/plugins/` — relevant if Phase 27's own test harness or documentation ever needs to simulate or describe global-plugin behavior.
- 26-03 (sbt major-version split) and 26-04 (shadow-repo + Mill) can proceed independently; this plan's evidence and helpers (`TOOL_LEAK_DENYLIST`, `resolveToolClasspath`, `extractClasspathLine`, `publishFixture`) are available in-package if either needs them, though neither plan's own scope requires them.

---
*Phase: 26-foundation-spikes-sbt-mill-scope-lock*
*Completed: 2026-09-07*

## Self-Check: PASSED

All 8 created files verified present on disk; all 3 task commit hashes (`380f01e`, `fe2b900`, `10ef499`)
verified present in `git log --all`.
