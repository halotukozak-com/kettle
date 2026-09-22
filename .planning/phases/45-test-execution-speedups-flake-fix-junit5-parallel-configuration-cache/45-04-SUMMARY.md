---
phase: 45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache
plan: 04
subsystem: build-config
tags: [gradle, configuration-cache, blanket-gate, evidence-driven, bookkeeping, closing-plan]

# Dependency graph
requires:
  - phase: 45
    provides: "45-01's flake fix, 45-02's class-level parallelism and 45-03's configuration-cache work, all
      committed — this plan is the only one that exercises the three together at full scale"
  - phase: 44
    provides: "`scripts/blanket-gate.sh` itself, plus the two classified non-Kettle failure modes (external
      HTTP 429 rate-limiting; the ConsumerTransformCachingTest teardown race) that had to be checked for by
      name and neither of which occurred"
  - phase: 41
    provides: "The 268 classes / 1800 tests / 0 failures / 0 errors per-module baseline (+3 version-gated
      skips on the LTS leg) this gate's counts are compared against cell-for-cell"
provides:
  - "The project's FIRST `OVERALL: PASS` from `scripts/blanket-gate.sh` — both legs green, 268 classes /
    1800 tests / 0 failures per leg, 124/124 actionable tasks executed per leg, 00:54:03 wall clock"
  - "evidence/45-04-blanket-gate.txt: both full-scale attempts in full, the failing --configuration-cache
    one and the passing one"
  - "45-GATE-EVIDENCE.md: SC1 PASS, SC2 PARTIAL, SC3 PARTIAL, SC4 FAIL, with a git-computed frozen boundary"
  - "A reverted repo-wide configuration-cache opt-in (gradle.properties back to flag-only), removing a
    build-breaking default that had been live since affb4277"
  - "deferred-items.md: the structural `:kettle-gradle-plugin:test` configuration-cache blocker with three
    measured failed fix attempts and three ranked follow-up options"
  - "SPEED-03 Validated; SPEED-04 and SPEED-05 honestly Pending with their single measured gaps named"
affects: [46]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Reproducing a 2-hour full-gate failure in 3 seconds by finding the phase it actually fails in — the
      configuration cache stores at the END of configuration, so `--dry-run` on one task is a complete
      harness for a store-time incompatibility"
    - "Testing a build-configuration hypothesis inside the throwaway gate worktree rather than the main
      checkout, which is also the only place the bug is visible"
    - "Treating checkout state (`build/kettle-test-repo` populated or not) as a first-class variable when a
      build-level claim is made: the same command, same commit, passes on a warm checkout and fails on a
      fresh one"
    - "Using a deliberate diagnostic that REMOVES the suspected construct to prove a fix is impossible
      narrowly, instead of stopping after two failed candidate fixes"
    - "Reading every gate count from the JUnit XML per module per leg, never from console grep"

key-files:
  created:
    - .planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/evidence/45-04-blanket-gate.txt
    - .planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/45-GATE-EVIDENCE.md
    - .planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/deferred-items.md
  modified:
    - gradle.properties
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Reverted plan 45-03's repo-wide `org.gradle.configuration-cache=true` to flag-only. Gradle's default
    problems mode is `fail`, so the persisted opt-in made `./gradlew check` — no flags — fail in 3 seconds
    on every fresh clone, CI checkout and gate worktree. Reverting also costs nothing measurable: SC4 shows
    the cache was never reused across consecutive `check` runs, so the opt-in was carrying total breakage
    risk for zero measured benefit"
  - "Did NOT force a narrow code fix. Three candidates were measured and all failed, including Gradle's own
    documented CommandLineArgumentProvider shape and a diagnostic that removed the argument provider
    entirely — the configuration is unserializable however it is referenced from task state. A correct fix
    changes how SbtToolClasspathIsolationProbeTest obtains its ground truth, which is a design change with
    its own verification cost; recorded in deferred-items.md instead"
  - "Ran attempt 2 WITHOUT --configuration-cache, deliberately and disclosed. The flag's failure had already
    reproduced twice (once per leg) and reproduces on demand in 3 seconds; per the FIX ATTEMPT LIMIT
    convention, spending another ~2 h reproducing it at full scale would have bought nothing, while a real
    gate at the project's actual default invocation was still owed"
  - "Downgraded SC3 from 45-03's honestly-earned PASS to PARTIAL at phase-closing scope. 45-03's
    measurement was correct for the checkout it ran on; SC3's own wording says 'the project's real Gradle
    invocations', and the project's real gate reports 1 unresolved problem on BOTH legs"
  - "Left SPEED-04 Pending even though its own literal wording (mechanism and scope only) is fully
    satisfied and Phase 44's SPEED-01/02 precedent would argue for a tick, because 45-04-PLAN.md states
    without qualification that SPEED-04 gates on SC2 and that a PARTIAL gate leaves the requirement
    Pending. The tension is written down in 45-GATE-EVIDENCE.md rather than resolved quietly"
  - "Used a phase-attributed frozen boundary instead of the plan's own suggested anchor command, which
    over-reaches into Phase 43; both results are reported so the discrepancy is visible"

# Metrics
metrics:
  duration: "~1h10m (of which 00:54:03 is the passing gate; attempt 1's 02:09:31 was run in a prior session)"
  completed: 2026-09-22
  tasks: 3
  gate-attempts: 2
---

# Phase 45 Plan 04: Closing Gate and Bookkeeping Summary

Ran the project's real blanket gate at full scale twice — the first, with `--configuration-cache`, failed on
both legs and exposed a build-breaking regression the phase had introduced two plans earlier; after
reverting it, the second reached `scripts/blanket-gate.sh`'s first-ever `OVERALL: PASS` — then wrote
`45-GATE-EVIDENCE.md` with one measured verdict per criterion and ticked exactly one of three requirements.

## What was done

**Task 1 — the gate (`2f157902`, plus the fix commit `df94d7b6`).**

Attempt 1 (`KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --configuration-cache"`, at HEAD 69eaec73) reached
`OVERALL: FAIL` with **zero test XML produced on either leg**. Both legs died at configuration-cache store
time, which happens at the end of the configuration phase, before any task runs. Gradle's own attribution:

```
field `$kettleConsumerToolFiles` of `Build_gradle$7$5` bean found in field `jvmArgumentProviders` of ...
task `:kettle-gradle-plugin:test` ... > Could not find dev.kettle:kettle-consumer:0.1.0-SNAPSHOT.
```

`kettleConsumerTool` resolves that artifact by Maven coordinate from the build-local
`build/kettle-test-repo`, which an in-build publish task fills at EXECUTION time — deliberately a coordinate
rather than a project dependency, because `SbtToolClasspathIsolationProbeTest` uses it as ground truth
(FC-1.2). Reproduced deterministically in **3 seconds** in a fresh worktree. The contrast that explains why
plan 45-03 could not have caught it was measured directly with the identical command:

```
main checkout   $ ./gradlew check --dry-run   -> BUILD SUCCESSFUL in 5s / Configuration cache entry stored.
fresh worktree  $ ./gradlew check --dry-run   -> 1 problem was found storing the configuration cache. / BUILD FAILED
```

Attempt 2, on the fixed tree with default args, reached `OVERALL: PASS`: both legs `BUILD SUCCESSFUL`,
`124 actionable tasks: 124 executed` each, 268 classes / 1800 tests / 0 failures / 0 errors per leg matching
the 41-05 baseline cell-for-cell per module, 00:54:03 wall clock for both legs together. Neither of Phase
44's two classified failure modes occurred (`grep -ci 429` = 0 per leg; `ConsumerTransformCachingTest`
passed). `TargetNameSpikeTest` was green on both legs with no re-run — a first for this project.

**Task 2 — `45-GATE-EVIDENCE.md` (`01e881cd`).** SC1 PASS, SC2 PARTIAL, SC3 PARTIAL, SC4 FAIL, each quoting
committed evidence verbatim with its source file named per quote; a git-computed frozen boundary (14
non-`.planning` files, **zero `kettle-*/src/main`**, the parallel-exclusion line byte-unchanged,
`gradle.properties` comment-only in net); three new findings; and a status for each carried-forward risk.

**Task 3 — bookkeeping (`8c11821f`).** SPEED-03 ticked `[x]`/Validated (Coverage 7/11 → 8/11); SPEED-04 and
SPEED-05 left `[ ]`/Pending, each with a one-sentence measured note naming exactly what is missing.
ROADMAP's Phase 45 checklist line, all four plan entries and Progress row flipped to 4/4 Complete; Phase
46's `**Depends on**` block now records the three build changes Phase 45 leaves behind. All three planning
files hand-edited — **no `gsd-tools` state/roadmap/requirements-mutating subcommand was invoked.**

## Deviations from Plan

### Auto-fixed issues

**1. [Rule 2 — missing critical functionality / safety] Reverted the repo-wide configuration-cache opt-in**

- **Found during:** Task 1, analysing attempt 1's failure
- **Issue:** `gradle.properties` carried `org.gradle.configuration-cache=true` (committed by 45-03,
  honestly earned against the evidence then available). Gradle's default problems mode is `fail`, and the
  store-time incompatibility above is unconditional on a fresh checkout — so the project's own gate
  command, with no flags at all, failed in 3 seconds on every fresh clone, CI checkout and gate worktree
- **Fix:** commit `df94d7b6` removed the opt-in and replaced it with a comment recording the measurement.
  This is exactly the flag-only fallback 45-03's own plan anticipated for a residual-problem scenario.
  Verified after the revert on a fresh worktree: `./gradlew check --dry-run` → `BUILD SUCCESSFUL in 2s`,
  exit 0; the same command with `--configuration-cache` still fails, as expected and documented
- **Files modified:** `gradle.properties`
- **Commit:** `df94d7b6`

**2. [Rule 4-adjacent — architectural, deliberately NOT actioned] The structural CC blocker**

Three candidate narrow fixes were measured on a 3-second loop and all reproduced the failure: (A)
`kettleConsumerTool.incoming.files`; (B) a dedicated
`class ConsumerToolClasspathArgumentProvider(@get:Classpath val classpath: FileCollection)`, Gradle's own
documented CC-friendly shape; (C) the decisive diagnostic — removing the `jvmArgumentProviders` entry
entirely, leaving only `inputs.files(kettleConsumerTool)`, which still fails against
`DefaultLegacyConfiguration`. A correct fix changes how the sbt probe obtains its ground-truth classpath,
which is a design change requiring that network-dependent probe to be run for real. Recorded in
`deferred-items.md` with three ranked options rather than forced in here.

### Plan-text deviations

**3. Attempt 2 ran without `--configuration-cache`.** The plan's must-have says the three changes must be
exercised together through the real gate *with* `--configuration-cache`. That run was made (attempt 1) and
is reported in full; it proved the flag cannot be used at `check` scope at all. Re-passing it would have
spent ~2 h reproducing a 3-second-reproducible failure. Disclosed in the evidence file's `## Invocation`.

**4. The frozen-boundary anchor command was replaced.** The plan's own
`git log --grep='docs(45)' ...` resolves to `02c12472`, and Phase 43's closing commits landed after that
point, so a plain diff wrongly attributes `docs/FEATURE_PARITY.md` and three Phase 43 planning files to
Phase 45. A phase-attributed union over the 24 matching commits was used instead; both results are reported.

**5. `deferred-items.md` was created.** Not in the plan's `files_modified`, but this project's own scope
convention requires out-of-scope discoveries to be logged there, and the plan forbids forcing a fix.

## Findings

**Pre-existing, not introduced here:** `.planning/STATE.md`'s YAML frontmatter has not been strict-YAML
parseable since at least 2026-09-18 — an unquoted plain scalar in `last_activity` contains `: ` sequences
(`Test Execution Speedups: Flake Fix, ...`). Confirmed by parsing the pre-edit file from git. The file's
`---` delimiters and all eight top-level keys are intact, which is the bar this project's own verification
applies, and every prior closing plan left it this way. Not restructured here: converting the fields to
quoted or block scalars means rewriting ~600 lines of accumulated history in a file this project has
documented tooling corrupting twice. One wording change was made so this plan did not add a NEW `: ` to
`stopped_at`, a field that previously had none.

## Self-Check: PASSED

Every file this summary claims to have created or modified exists on disk, and every commit hash it names
resolves in `git log`:

```
FOUND: evidence/45-04-blanket-gate.txt · 45-GATE-EVIDENCE.md · deferred-items.md · 45-04-SUMMARY.md
FOUND: gradle.properties · .planning/REQUIREMENTS.md · .planning/ROADMAP.md · .planning/STATE.md
FOUND: df94d7b6 · 2f157902 · 01e881cd · 8c11821f
```

Load-bearing claims re-verified against the real tree rather than restated:

```
functional org.gradle.configuration-cache lines in gradle.properties : 0
SPEED-03 `- [x]` / SPEED-04 `- [ ]` / SPEED-05 `- [ ]`               : 1 / 1 / 1
REQUIREMENTS.md Coverage `Validated: 8/11`                           : present, equals the real [x] count
kettle-*/src/main files changed across the whole phase               : 0
`junit.jupiter.execution.parallel` lines in the phase's diff of
  kettle-gradle-plugin/build.gradle.kts                              : 0
.gate-worktrees entries in `git worktree list`                       : 0
```
