---
phase: 47-junit5-parallel-wall-clock-gap-closure-speed-04
plan: 02
subsystem: testing
tags: [gradle, junit5, junit-platform, measurement, benchmarking, amdahl, fork-cost, flake-safety, python]

# Dependency graph
requires:
  - phase: 47-junit5-parallel-wall-clock-gap-closure-speed-04
    plan: 01
    provides: the committed measurement harness (47-seq/47-par init scripts, parse-profile.py, parse-xml.py), the native-JDK toolchain probe, and the isolated result NATIVE-ISOLATED-SPEEDUP-RATIO 1.143 that this plan quotes rather than re-measures
  - phase: 45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache
    provides: the invocation conditions (org.gradle.parallel=true) and the flake-safety bar (N=5, 5 green, 0 new flakes) this plan reproduces
provides:
  - The Phase-45-comparable leg — P45-COMPARABLE-SPEEDUP-RATIO 0.964 under default Gradle parallelism on the native JDK, with GRADLE-OVERLAP-START-SPREAD-MS 52 proving the three test JVMs really do overlap
  - SC2's flake-safety result — REPEAT-GREEN-RUNS 5/5, REPEAT-NEW-FLAKES 0, counts identical, failures read from JUnit XML
  - The measured fixed-cost decomposition — CEILING-FIXED-COST-FRACTION 0.658, CEILING-AMDAHL-MAX-RATIO 1.356, realised saving 0.198 s
  - Two new harness instruments (one-class control, forkEvery=1 pricing run)
affects: [47-03, any future test-execution speed phase that quotes a wall-clock ratio for these three modules]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "One-class-per-module Gradle Test filter applied from an init script as a fixed-cost control instrument"
    - "forkEvery = 1 used strictly as a pricing instrument for the marginal cost of one test JVM, never as a candidate configuration"
    - "Ceiling stated as an Amdahl bound computed from measured fixed cost plus the per-module largest class, with the realised saving published in seconds beside the ratio"

key-files:
  created:
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/harness/47-oneclass.init.gradle.kts
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/harness/47-forkevery1.init.gradle.kts
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/evidence/47-02-phase45-comparable.txt
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/evidence/47-02-repeat-execution.txt
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/evidence/47-02-ceiling.txt
  modified: []

key-decisions:
  - "Published the Phase-45-comparable ratio as measured (0.964, a 0.070 s loss) and recorded the leg's verdict as PARTIAL rather than reframing the ratio to reach PASS"
  - "Chose the CHEAPEST test class per module for the one-class control, and stated that the control still over-states fixed cost because the surviving class absorbs engine warmup — which makes the published ceiling conservative"
  - "Quoted every 47-01 number (SEQ/PAR medians, realised ratio) byte-identically instead of re-measuring, so the two plans cannot drift"
  - "Reported org.gradle.parallel=true purely as measurement context; it predates Phase 45, is unchanged, and is never presented as this phase's lever"

patterns-established:
  - "When two measurement conditions disagree, publish both with the condition named, rather than picking the flattering one"
  - "State the absolute saving in seconds next to every ratio so a small win cannot be read as a large one"

requirements-completed: []  # SPEED-04 stays Pending by plan design; 47-03 (CLOSING) owns all phase bookkeeping

# Metrics
duration: 13min
completed: 2026-09-22
---

# Phase 47 Plan 02: The Phase-45-Comparable Leg, SC2's Flake Bar and the Measured Ceiling Summary

**The 1.143x from 47-01 is real but conditional and tiny: under Phase 45's own `org.gradle.parallel=true`
conditions the same comparison measures 0.964 (a 0.070 s loss), the configuration is 5/5 green with zero new
flakes on the native JVM, and a one-class control plus a `forkEvery=1` pricing run show 65.8% of the Test
task is JVM fork and JUnit discovery — capping any conceivable win at 1.356x, or 0.416 s.**

## Performance

- **Duration:** 13 min
- **Tasks:** 3/3
- **Gradle invocations:** 25 (2 warmups + 10 timed in Task 1, 5 + 1 verification run in Task 2, 1 sequential
  per-class run + 1 smoke + 1 dry-run + 3 one-class + 1 forkEvery=1 in Task 3). All exited 0.

## What Was Built

Nothing in the product. This plan's deliverables are measurements and two measurement instruments.

**Task 1 — the Phase-45-comparable leg** (`evidence/47-02-phase45-comparable.txt`, verdict PARTIAL).
N=5 per leg, order-balanced from a `bash` array, on the same native aarch64 JDK 21.0.11 as 47-01's primary,
with the single difference that `--no-parallel` is dropped so `org.gradle.parallel=true` applies:

| Leg | N | median Test-task SUM | min–max |
|-----|---|----------------------|---------|
| SEQ | 5 | 1.895 s | 1.803 – 2.156 |
| PAR | 5 | 1.965 s | 1.702 – 2.121 |

`P45-COMPARABLE-SPEEDUP-RATIO: 0.964` — the parallel leg is 0.070 s *slower*, the same direction and very
nearly the same magnitude as Phase 45's own 0.95. Both validity guards hold (SEQ `suite_sum/span` max 1.000
≤ 1.15; PAR max 8.229 > 1.15), 45 classes / 481 tests in all 10 runs, all 30 `PROBE` lines on the native
JDK. The verdict is PARTIAL because the gating ratio condition (> 1.00) is genuinely unmet — the plan
anticipated that outcome as legitimate.

The leg also produced the mechanism: the three modules' first `<testsuite>` timestamps in a PAR run span
**52 ms** (`GRADLE-OVERLAP-START-SPREAD-MS: 52`; 32–67 ms across all ten runs). All three test JVMs are
resident simultaneously for essentially the whole task, so Gradle-level parallelism has already consumed
the machine concurrency JUnit-level parallelism would otherwise exploit. The in-JVM span compresses only
1.29x here versus 1.91x in the isolated leg, and the sample ranges overlap almost completely.

**Task 2 — SC2's flake-safety bar** (`evidence/47-02-repeat-execution.txt`, verdict PASS).
Five runs of the three modules on the native JDK against the byte-unchanged committed configuration (no init
script at all), `test-results/test` deleted before each run, exit status read directly off `./gradlew` (never
through a pipe), failures and errors read from the JUnit XML's own attributes:

`REPEAT-GREEN-RUNS: 5`, `REPEAT-FAILURES: 0`, `REPEAT-ERRORS: 0`, `REPEAT-NEW-FLAKES: 0`,
`REPEAT-COUNTS-IDENTICAL-ACROSS-RUNS: yes` — 45 classes / 481 tests every run, matching Phase 45's
`PARALLEL-REPEAT-GREEN-RUNS: 5` bar exactly. No `HTTP 429` appeared (`grep -ci 429` = 0 in all five logs;
this invocation does not run `kettle-gradle-plugin`'s network fixture probes), and no run was lost to daemon
or lock contention, so `## Discarded runs` is `None.`

**Task 3 — the honest ceiling** (`evidence/47-02-ceiling.txt`, verdict PASS), plus two new harness files:

- `harness/47-oneclass.init.gradle.kts` — filters each module to its cheapest single test class
  (`KTypeRefTest`, `JvmAbiFactMappingTest`, `MetadataReaderTest`) with JUnit parallelism off, so the JVM is
  still forked and discovery still runs but almost no test work happens. N=3, median **1.042 s**
  (`TOTAL classes=3 tests=12` in each run).
- `harness/47-forkevery1.init.gradle.kts` — `forkEvery = 1L`, run **once**, purely to price a test JVM:
  **21.614 s over 45 forks**, a 13.65x slowdown that matches research's ~13x. Marginal cost
  `(21.614 − 1.583)/(45 − 3) = 0.477 s` per additional JVM.

Decomposition against 47-01's quoted sequential median of 1.583 s: **65.8% fixed cost** (1.042 s), 34.2%
compressible (0.541 s). An independent span-based cross-check from 47-01's own XML says 68.5%; research's
x86_64 numbers said 66–76%. Three instruments, same structure.

Amdahl bound from measured fixed cost plus the per-module largest class (0.024 + 0.042 + 0.059 = 0.125 s):
`1.583 / (1.042 + 0.125) = 1.356x`, i.e. **at most 0.416 s**. The realised 1.143x is worth **0.198 s**, about
48% of the maximum conceivable saving, and does not exceed the model
(`CEILING-REALISED-EXCEEDS-MODEL: no`).

## Key Decisions

**Published the unflattering ratio.** Task 1's 0.964 could have been presented as "within noise of parity"
and the verdict argued to PASS. It is recorded as PARTIAL with the unmet condition named, and the file says
plainly that the win is not visible under Gradle-level contention. That is the finding SC3 asks for.

**Both conditions published, neither suppressed.** 1.143 (isolated) and 0.964 (Phase-45-comparable) are both
real measurements of different things — what the JUnit-level mechanism is worth when it is given the machine
versus when Gradle has already given the machine away. 47-03 has to weigh them; this plan does not pre-judge.

**The ceiling is conservative on purpose.** The one-class control's surviving class absorbs the engine's
first-class warmup (0.019/0.041/0.064 s here versus 0.002/0.001/0.001 s inside the full suite), so the
control over-states fixed cost and therefore understates the Amdahl ratio. Stated explicitly in the evidence
rather than corrected away.

## Deviations from Plan

None — the plan executed exactly as written. Every `<automated>` verification block passed unmodified,
including Task 2's independent re-run of the three modules from a cleared `test-results` directory
(45 classes, 0 failures).

One methodological note carried from 47-01 and honoured: the order-balanced run sequence was driven from a
`bash` array, because `zsh` does not word-split an unquoted variable and silently collapses such a loop to a
single iteration.

## What Didn't Work

Nothing failed. The negative result — no measurable win under default Gradle parallelism — is a measurement
outcome, not a failure of the method: both validity guards held, so the leg is valid evidence of a real
absence of improvement.

## Issues Found

None new. The two known failure modes were checked for and did not appear: `HTTP 429` rate-limiting against
`kettle-gradle-plugin`'s fixture probes (Phase 44's carried risk) and Phase 45's two configuration-cache
deferred items (neither this plan's modules nor this plan's flags).

## Scope Discipline

Zero `*.gradle.kts`, zero `gradle.properties`, zero `kettle-*/src` files changed. Proved
attribution-filtered, so Phase 48's concurrent edits in the same range cannot be misattributed:

    $ git log 7f19de51..HEAD -E --grep='\((47|47-0[0-9])\)' --format= --name-only | grep -v '^\.planning/'
    (no output)

`git status --porcelain --untracked-files=no` was empty after every one of the 25 invocations.

## User Setup Required

None.

## Bookkeeping

**Deliberately untouched, per this plan's `<output>` block:** `.planning/REQUIREMENTS.md`,
`.planning/ROADMAP.md`, `.planning/STATE.md`. SPEED-04 stays `[ ]` / Pending. Plan 47-03 (CLOSING) owns all
phase bookkeeping and the SC1–SC4 verdicts, which now have all three of this wave's transcripts to weigh.

## Self-Check: PASSED
