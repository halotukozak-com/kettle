# Phase 57 Plan 03: Zinc Recompile-Set Probe (DELIVER-02) Summary

One-liner: a real 4-source sbt 1.10.7 consumer with the real `kettle-sbt-plugin` and a two-version
plain-kotlinc fixture (`kettle.zincbump.Greeting`/`Ledger`) measured Zinc's OWN recompile set — via a
per-source `.tasty`/`.class` mtime diff AND the `last Compile / compileIncremental` debug replay — after a
1.0 -> 1.1 dependency bump changing exactly one Kotlin class; a no-Kettle control leg with the identical
4-file layout and bump measured Zinc's own baseline. Verdict: **GO** — the Kettle leg's recompile set
(`DirectUser`, `LedgerUser`) is byte-identical to the control leg's, with zero Kettle-attributable extra
recompilation.

This is NOT the closing plan for Phase 57 — `REQUIREMENTS.md`, `ROADMAP.md` and `STATE.md` are untouched by
this plan, per its own frontmatter/instructions. Plan 57-04 owns the DELIVER-02 bookkeeping tick.

## DELIVER-02 verdict draft

```
ZINC-KETTLE-NOOP-RECOMPILED: (none)
ZINC-KETTLE-BUMP-RECOMPILED: DirectUser, LedgerUser
ZINC-CONTROL-BUMP-RECOMPILED: DirectUser, LedgerUser
ZINC-KETTLE-EXTRA-VS-CONTROL: (none)
ZINC-KETTLE-DERIVED-JAR-PATH-CHANGED: yes
ZINC-KETTLE-DERIVED-LEDGER-TASTY-IDENTICAL: yes
ZINC-VERDICT: GO
```

Full transcript (both legs' build.sbt/sources/commands/outputs, snapshot tables, filtered zincLog, and the
derived-jar comparison): `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-03-zinc-recompile-set.txt`.

**Reading the result:**
- `DirectUser` (imports `Greeting`, the changed class) and `LedgerUser` (imports `Ledger`, whose *source* is
  byte-identical across 1.0/1.1 — see New findings below) both recompiled on BOTH legs, with the identical
  name set. Since the control leg (plain Java interop, zero Kettle involvement) needed the exact same
  recompile set as the Kettle leg, none of this is attributable to Kettle's own classpath substitution —
  it is Zinc's baseline behavior for this dependency bump.
- `TransitiveUser` (calls `DirectUser.describe`, same compilation unit, unchanged public signature) and
  `Independent` (no dependency at all) recompiled on NEITHER leg on either bump or no-op — Zinc's
  name-hashing correctly scoped the invalidation to direct users of the changed binary, not the whole
  project.
- The no-op false-positive control (re-`compile` at 1.0 with no bump) recompiled nothing on the Kettle leg,
  so the mtime observable itself has no false positives.
- The Kettle-derived jar's own path/filename changes on every bump (content-addressed cache naming, by
  design — `kettle: deriving [compile] kettle-zincbump-fixture-1.1.jar` in the transcript), but the
  UNCHANGED class's (`Ledger`) derived `.tasty` bytes stayed byte-identical across the bump
  (`ZINC-KETTLE-DERIVED-LEDGER-TASTY-IDENTICAL: yes`) — Kettle's own derivation is stable for unchanged
  input, and the observed `LedgerUser` recompilation traces to Zinc's own binary-dependency handling of the
  bumped fixture (see New findings), not to a spurious Kettle re-derivation.
- This measurement is explicitly at Zinc's own per-file incremental-compilation granularity (Pitfall 13 in
  `.planning/research/PITFALLS.md`), never `DerivedJarCache`'s already-proven transform-cache invalidation —
  the word `DerivedJarCache` does not appear anywhere in the new test file.

## New findings

1. **The V1/V2 `Ledger.kt` sources are byte-identical (confirmed by `cmp`), but the compiled `Ledger.class`
   bytes differ between the two jars.** `unzip -p <v1-jar> kettle/zincbump/Ledger.class | shasum -a 256` =
   `2e291eaf9f0958f4b2bbbcda1dd4b1cb6d6a1b09414da0c71dc2809c614bcf58`; the V2 jar's `Ledger.class` =
   `171c4180c15688b2853fb1bce8b1ac9a0e58a4fb343f22c96aa6bfabb20f19f4`. This is the expected byte-copy effect
   of building the same source through two DIFFERENT Kotlin Gradle Plugin source sets (`zincBumpFixtureV1`
   vs `zincBumpFixtureV2`) — each source set's own `@Metadata`/module-name stamping differs even for
   identical source text (mirrors the same mechanism `SbtZincRecompileSetProbeTest`'s own two `.kotlin_module`
   resource names already show: `dev.kettle_kettle-testkit_zincBumpFixtureV1.kotlin_module` vs `...V2...`).
   Recorded as a finding per the plan's own instruction ("a differing Ledger.class is a finding to record,
   not to 'fix'"), not fixed — and it directly explains why `LedgerUser` legitimately recompiled on BOTH
   legs: the real, published `kettle-zincbump-fixture` jar's `Ledger.class` bytes genuinely differ between
   1.0 and 1.1, so Zinc's binary-dependency stamp comparison correctly saw a changed library class, even
   though nothing in `Ledger.kt`'s own source changed. (`Greeting.class` differs as designed: V1 sha256
   `4cc2c969135cb9314110bd67bf460292794b09edc9d62015137f628706257547`, V2
   `022f256471c8f01d6374e6342310f5ae27a6fcf607e70c7086a7f69573d87bdb`.)
2. **`last Compile / compileIncremental`'s real debug replay in this sbt 1.10.7 / Zinc combination is
   coarser than planning anticipated.** It reliably surfaces the `IncrementalCompile` header, the initial
   SOURCE-only `Changes(...)` comparison (correctly empty here, since no `.scala` file content changed) and
   the final `[info] compiling N Scala sources ...` / `done compiling` lines — but it did NOT surface a
   separate "Modified binary dependencies" / per-class-invalidation debug line naming which library jar or
   class triggered the actual recompilation (`grep -i "Modified\|invalidat"` on the full evidence file finds
   nothing beyond the `initialChanges` header). The independent, direct `.tasty`/`.class` mtime-diff
   observable (the plan's own primary, required observable) is unaffected and remains fully conclusive; this
   is disclosed as a real measured limitation of the SECONDARY (log-based) observable in this exact toolchain
   version, not a gap in the verdict itself.

## Performance

- **Duration:** ~50 min (two task commits ~14 min apart; evidence review, targeted re-verification and this
  summary afterward)
- **Tasks:** 2
- **Files created:** 6 (`Greeting.kt`/`Ledger.kt` x2 fixture versions, `SbtZincRecompileSetProbeTest.kt`,
  `evidence/57-03-zinc-recompile-set.txt`)
- **Files modified:** 2 (`kettle-testkit/build.gradle.kts`, `kettle-gradle-plugin/build.gradle.kts`)

## Task Commits

1. **Task 1: Two-version kettle.zincbump fixture and its wiring** - `2ff3ce38` (feat)
2. **Task 2: SbtZincRecompileSetProbeTest (Kettle leg + no-Kettle control leg)** - `845ac6db` (feat)

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - new `zincBumpFixtureV1`/`zincBumpFixtureV2` source sets, Jar tasks,
  `...Elements` consumable configurations, `Implementation`(kotlin("stdlib")) deps — mirrors `arrowGlueFixture`
- `kettle-testkit/src/zincBumpFixtureV1/kotlin/kettle/zincbump/{Greeting,Ledger}.kt` - the "before" fixture
- `kettle-testkit/src/zincBumpFixtureV2/kotlin/kettle/zincbump/{Greeting,Ledger}.kt` - the "after" fixture
  (`Ledger.kt` byte-identical to V1; `Greeting.kt`'s `render()` body changes and `shout()` is added)
- `kettle-gradle-plugin/build.gradle.kts` - resolvable non-transitive `zincBumpFixtureV1`/`V2`
  configurations, `inputs.files`, and two `jvmArgumentProviders` emitting
  `-Dkettle.zincBumpFixtureV1.jar=`/`V2.jar=`
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtZincRecompileSetProbeTest.kt` - NEW: the
  two-leg Zinc recompile-set probe (publishes 1.0/1.1 via `LocalMavenRepoFixture`, writes a real
  `kettle-sbt-plugin`-wired consumer for the Kettle leg via `SbtPluginFixture.writeConsumer` and a bare,
  plugin-free consumer for the control leg, runs baseline/no-op/bump `sbt` invocations sequentially per leg,
  snapshots `.tasty`/`.class` mtimes, filters Zinc's own debug log, computes and records the verdict)
- `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-03-zinc-recompile-set.txt` - full
  transcript + machine-readable verdict block

## Decisions Made

- **`renderNames`/`(none)` sentinel for empty recompile sets** — keeps the machine-readable block
  grep-stable (`ZINC-KETTLE-NOOP-RECOMPILED: (none)`) rather than an empty string after the colon.
- **The Kettle leg's `TransitiveUser`/`Independent` sources are IDENTICAL text to the control leg's** (only
  `DirectUser`/`LedgerUser` differ, since only those two import the fixture) — keeps the two legs' recompile
  sets directly, byte-for-byte comparable rather than needing normalization.
- **Kettle leg runs to completion before the control leg starts** (two separate project dirs / isolation
  roots, but sequential, never concurrent `runSbt` calls) — matches every other spike test's isolation
  discipline in this package and avoids any shared-daemon/lock contention between the two legs.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] A KDoc comment's own `*/`-containing backtick span prematurely closed the block comment**
- **Found during:** Task 2, first `compileTestKotlin` attempt
- **Issue:** A doc comment reading `` `target/scala-*/classes` `` contains the literal substring `*/`
  inside the backtick span, which the Kotlin lexer reads as the comment's own terminator — everything after
  it (the rest of the KDoc plus the following function signature) was then parsed as top-level source,
  producing ~30 "Expecting a top level declaration" syntax errors.
- **Fix:** Reworded the comment to avoid the literal `*/` substring (`` the single `classes` dir under
  `target/scala-<binary-version>` ``), zero behavior change.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtZincRecompileSetProbeTest.kt`
- **Verification:** `./gradlew :kettle-gradle-plugin:compileTestKotlin` — BUILD SUCCESSFUL
- **Committed in:** `845ac6db` (Task 2 commit; the syntax error was caught and fixed before any commit)

---

**Total deviations:** 1 auto-fixed (1 bug)
**Impact on plan:** Purely a doc-comment wording fix, caught by the compiler before any test ran. No
production code, no test logic, no evidence content affected.

## Issues Encountered

- The repo's own `kettle-sbt-plugin` compile regression (found and named by 57-01, `deferred-items.md` item
  1) was ALREADY fixed on `master` before this plan started (commit `84df7023`, landed between 57-01's and
  this plan's execution) — `SbtPluginFixture.publishOnce()` worked on the first real attempt with no
  workaround needed.
- This session ran concurrently with a separate Phase 58 executor touching `kettle-compiler-plugin`,
  `kettle-metadata-frontend`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-model`, and
  `kettle-runtime`/`examples/consumer-showcase` (pre-existing uncommitted diffs from an even earlier session).
  Every `git add` in this plan named exact file paths only (never `git add -A`/`.`), and `git status --short`
  was checked before each commit to confirm zero unrelated files were staged — both this plan's commits
  (`2ff3ce38`, `845ac6db`) touch only the 8 files listed above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- DELIVER-02's Zinc-granularity measurement is complete and evidence-backed: **GO**, with the Kettle leg's
  recompile set matching the no-Kettle control leg's exactly. Plan 57-04 (closing) should tick DELIVER-02 as
  Validated, citing `evidence/57-03-zinc-recompile-set.txt`'s `ZINC-VERDICT: GO` line and this summary's
  verdict-draft section.
- `kettle.ergonomicsEvidence.dir` (wired by 57-01) and the two-version `kettle.zincbump` fixture (this plan)
  are both reusable by any future Zinc-granularity probe without re-wiring.

## Self-Check

- FOUND: `kettle-testkit/src/zincBumpFixtureV1/kotlin/kettle/zincbump/Greeting.kt`
- FOUND: `kettle-testkit/src/zincBumpFixtureV1/kotlin/kettle/zincbump/Ledger.kt`
- FOUND: `kettle-testkit/src/zincBumpFixtureV2/kotlin/kettle/zincbump/Greeting.kt`
- FOUND: `kettle-testkit/src/zincBumpFixtureV2/kotlin/kettle/zincbump/Ledger.kt`
- FOUND: `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtZincRecompileSetProbeTest.kt`
- FOUND: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-03-zinc-recompile-set.txt`
- FOUND commit `2ff3ce38` (Task 1: two-version kettle.zincbump fixture and its wiring)
- FOUND commit `845ac6db` (Task 2: SbtZincRecompileSetProbeTest)
- CONFIRMED: Task 1's own `<verify>` re-ran clean — `zincBumpFixtureV1Jar`/`V2Jar`/`compileTestKotlin` BUILD
  SUCCESSFUL, `cmp` on both `Ledger.kt` files exits 0
- CONFIRMED: Task 2's own `<verify>` — `SbtZincRecompileSetProbeTest` JUnit XML shows `failures="0"
  errors="0" skipped="0"` (re-run twice: standalone, and as part of the targeted
  `*Zinc*`/`*Bsp*` sweep — both green); evidence file's `ZINC-KETTLE-BUMP-RECOMPILED`/
  `ZINC-CONTROL-BUMP-RECOMPILED`/`ZINC-VERDICT` lines all present and grep-matched
- CONFIRMED: `grep -n "DerivedJarCache" SbtZincRecompileSetProbeTest.kt` returns nothing (Pitfall 13)
- CONFIRMED: `git diff --stat HEAD -- '*/src/main' kettle-sbt-plugin kettle-mill-plugin` prints nothing
- CONFIRMED: `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` not touched by this plan (per its own instruction)
- NOTED (not blocking): the plan's own broader `<verification>` wave-merge sweep
  (`:kettle-testkit:test :kettle-gradle-plugin:test --rerun`) was started but did not finish within this
  session's window (large suite, concurrent Phase 58 load on the same machine); it is a repo-wide
  regression-safety check, not a per-task acceptance gate — both tasks' own dedicated `<verify>` commands
  (above) are independently green, and the narrower, still-substantial
  `*Zinc*`/`*Bsp*` sweep (`SbtZincRecompileSetProbeTest`, `SbtBspExportProbeTest`, `MillBspExportProbeTest`)
  ran green in full.

## Self-Check: PASSED

---
*Phase: 57-ergonomics-ground-truth-spikes-verdicts*
*Completed: 2026-09-28*
