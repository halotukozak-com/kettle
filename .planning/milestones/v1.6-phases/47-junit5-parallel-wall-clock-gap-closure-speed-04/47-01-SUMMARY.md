---
phase: 47-junit5-parallel-wall-clock-gap-closure-speed-04
plan: 01
subsystem: testing
tags: [gradle, junit5, junit-platform, jvm-toolchain, rosetta2, apple-silicon, measurement, benchmarking, python]

# Dependency graph
requires:
  - phase: 45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache
    provides: the committed JUnit5 class-level parallel configuration in kettle-model/kettle-mapper/kettle-metadata-frontend, and the 45-02 measurement (PARALLEL-SPEEDUP-RATIO 0.95) this plan re-examines
provides:
  - A committed, re-runnable measurement harness (two Gradle init scripts + two Python parsers) under the phase's harness/ directory
  - The toolchain probe that records, from the Test task's own javaLauncher, which JDK actually executes this repo's tests
  - SC1's second, materially different measurement — NATIVE-ISOLATED-SPEEDUP-RATIO 1.143, N=9 per leg, zero sample overlap
  - The executed architecture A/B control — CONTROL-ISOLATED-SPEEDUP-RATIO 0.939 on the auto-detected x86_64 JDK, ARCH-RATIO-FLIPS yes
affects: [47-02, 47-03, any future test-execution speed phase that quotes a wall-clock number on this host]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Gradle Test-task configuration variants applied via init script (-I) registered from gradle.projectsEvaluated {}, never via a build-file edit"
    - "Sequential-validity invariant suite_sum <= span * 1.15 from JUnit XML, gating every leg that claims to be sequential"
    - "Attribution-filtered git scope guards (git log --grep) so a concurrently-executing phase cannot false-fail them"

key-files:
  created:
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/harness/47-seq.init.gradle.kts
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/harness/47-par.init.gradle.kts
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/harness/parse-profile.py
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/harness/parse-xml.py
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/evidence/47-01-toolchain-probe.txt
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/evidence/47-01-native-isolated.txt
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/evidence/47-01-arch-control.txt
  modified: []

key-decisions:
  - "Zero build files and zero source files changed — the deliverable of this plan is a measurement, not a diff"
  - "Published the parallel leg as the byte-unchanged committed configuration, with the init script setting no property at all, so the leg measures the repository rather than the harness"
  - "Used the higher-resolution 20-sample JVM startup measurement for the published ratio, with the plan-prescribed /usr/bin/time -p 5-sample set reported alongside, because /usr/bin/time -p quantises to 10 ms"
  - "Reported the compute-loop microbenchmark as measured (no arch gap) rather than tuning it until it reproduced research's 3.5x"

patterns-established:
  - "Every published number is parser output from that run's own profile report / JUnit XML, never typed by hand"
  - "Every measurement leg records the Test task's own javaLauncher installation path, so the number is self-describing about which JVM produced it"

requirements-completed: []  # SPEED-04 stays Pending here by plan design; 47-03 (CLOSING) owns all phase bookkeeping

# Metrics
duration: 16min
completed: 2026-09-22
---

# Phase 47 Plan 01: Measurement Harness, Toolchain Probe and the Native-JVM A/B Summary

**A committed init-script + Python measurement harness that proves Phase 45's `PARALLEL-SPEEDUP-RATIO: 0.95` is a property of the JVM, not the configuration: the byte-unchanged committed JUnit5 setup measures 1.143 on a native aarch64 JDK 21 and 0.939 on the auto-detected x86_64 one, same commit, same hour.**

## Performance

- **Duration:** 16 min
- **Started:** 2026-09-22T15:43:00Z
- **Completed:** 2026-09-22T15:59:00Z
- **Tasks:** 3
- **Files created:** 7 (4 harness, 3 evidence) — zero files modified

## Accomplishments

- **A real, re-runnable harness exists and is committed.** `47-seq.init.gradle.kts` registers its
  `junit.jupiter.execution.parallel.enabled=false` override from `gradle.projectsEvaluated {}`, which is the
  only place it actually wins over each project's own `tasks.test { }` block; `47-par.init.gradle.kts` sets
  no property at all so the parallel leg IS the committed configuration; `parse-profile.py` and
  `parse-xml.py` produce every number this plan publishes.
- **The phase now knows which JDK runs its tests, from evidence rather than assumption.** The only JDK 21
  Gradle's auto-detection sees on this host is `/usr/local/Cellar/openjdk@21/21.0.10`, `os.arch = x86_64`,
  on an arm64 machine. A native aarch64 JDK 21.0.11 exists in the Homebrew Cellar but is invisible to both
  `java_home` and Gradle. The Test task's own `javaLauncher` confirmed both, per run.
- **SC1's second measurement was executed, not inherited.** 18 order-balanced timed runs on the native JVM,
  N=9 per leg: SEQ median 1.583 s, PAR median 1.385 s, **ratio 1.143**, with the slowest parallel run
  (1.446 s) still faster than the fastest sequential one (1.561 s) — zero sample overlap.
- **The sequential leg was proved sequential before its number was used.** Max `suite_sum/span` across all
  9 SEQ runs and all 3 modules: **0.993** against the 1.15 threshold. The parallel leg's counterpart is
  **7.956**. This is the check Phase 45 did not have, and the one the research's own first attempt failed.
- **The architecture control names the variable by experiment.** Same commit, same configuration, same
  harness, same hour, only the JDK changed: **0.939** on the x86_64 JVM vs **1.143** on the aarch64 one,
  `ARCH-RATIO-FLIPS: yes`. A no-Gradle startup microbenchmark (2.74x) rules out the JDK patch level.

## Task Commits

1. **Task 1: Build the measurement harness and capture which JDK really runs the tests** — `17209fcc` (test)
2. **Task 2: SC1's second measurement — sequential vs committed-parallel on the native-arch test JVM** — `ab7e64be` (test)
3. **Task 3: The architecture control — the same comparison on the auto-detected JDK** — `a7f63f5e` (test)

## Files Created/Modified

Created (all inside the phase directory; nothing outside `.planning/` changed):

- `harness/47-seq.init.gradle.kts` — sequential leg, override registered from `projectsEvaluated`, plus the launcher PROBE
- `harness/47-par.init.gradle.kts` — parallel leg, no properties at all, identical PROBE instrumentation
- `harness/parse-profile.py` — PRIMARY metric: the three `:kettle-*:test` own durations + `SUM`, non-zero exit if fewer than three are found
- `harness/parse-xml.py` — per module `classes`/`tests`/`suite_sum`/`span`/`ratio`, the validity instrument
- `evidence/47-01-toolchain-probe.txt` — the JDK inventory, both PROBE runs, the harness self-check, 10 machine-readable keys
- `evidence/47-01-native-isolated.txt` — the 18-run native measurement, guards, medians, verdict PASS
- `evidence/47-01-arch-control.txt` — the 10-run x86_64 control + microbenchmark, verdict PASS

Modified: none. `git log 7f19de51..HEAD -E --grep='\((47|47-0[0-9])\)' --format= --name-only | grep -v '^\.planning/'` is empty.

## Measured Results

| Leg | test JVM `os.arch` | N/leg | SEQ median (s) | PAR median (s) | ratio | span SEQ (s) | span PAR (s) |
|-----|--------------------|-------|----------------|----------------|-------|--------------|--------------|
| Native (`JAVA_HOME` → 21.0.11) | aarch64 | 9 | 1.583 | 1.385 | **1.143** | 0.498 | 0.261 |
| Default auto-detected toolchain | x86_64 | 5 | 6.539 | 6.965 | **0.939** | 2.234 | 2.277 |

- SEQ range native 1.561–1.612, PAR range native 1.360–1.446 → `ZERO-SAMPLE-OVERLAP: yes`
- `SEQ-SUITESUM-OVER-SPAN-MAX: 0.993` · `PAR-SUITESUM-OVER-SPAN-MAX: 7.956`
- `CONTROL-SEQ-SUITESUM-OVER-SPAN-MAX: 0.984` · `CONTROL-PAR-SUITESUM-OVER-SPAN-MAX: 7.857`
- `RUN-CLASSES: 45` / `RUN-TESTS: 481` on all 28 timed runs, both legs, both JVMs
- `JVM-STARTUP-RATIO: 2.74` (0.0235 s native vs 0.0644 s control, 20 samples each, no Gradle)
- `P45-QUOTED-SPEEDUP-RATIO: 0.95` — quoted, not re-measured

Absolute saving on the native JVM: ~0.198 s per full run of the three modules. Real, reproducible, small.

## Decisions Made

- **Nothing in the build was changed.** 47-RESEARCH.md had already measured every candidate build-file
  lever (`strategy=fixed` at 2/3/4/5/6/8/16, `maxParallelForks`, `forkEvery`, `--max-workers`) and found
  them at best inside noise; `forkEvery=1` measured a 13x slowdown. The committed configuration is at its
  measured optimum, so this plan measured rather than edited.
- **The parallel leg's init script sets no property whatsoever.** Overriding anything there would have
  measured the harness rather than the repository. It carries only the launcher PROBE, so both legs are
  instrumented identically and no per-leg difference can be blamed on instrumentation.
- **Published the 20-sample JVM startup medians rather than the 5-sample `/usr/bin/time -p` ones.**
  `/usr/bin/time -p` quantises to 10 ms, which at ~24 ms is a 40% quantisation error. Both sets are in the
  evidence and they agree; the finer one is what `JVM-STARTUP-RATIO` is computed from.
- **The compute-loop microbenchmark is reported as it measured, not as research predicted.** See Issues.

## Deviations from Plan

None — plan executed exactly as written. No deviation rule fired: no bug, no missing critical
functionality, no blocking issue, no architectural question. All three `<automated>` verification blocks
were run verbatim and passed on the first attempt after their task commit.

## Issues Encountered

1. **The timed block's driver loop silently ran once instead of 18 times** — the exact `zsh` word-splitting
   trap the plan's `<important_context>` warns about, hit in the measurement driver rather than in a scope
   guard. `for E in $ORDER` over an unquoted multi-element string executes a single iteration in `zsh`. The
   one run it produced was clean, but the whole block was discarded and restarted under a `bash` array
   driver so the order-balancing would be intact. Recorded as a discarded run in the evidence with its real
   reason; `DISCARDED-RUNS: 3` (2 budgeted warmups + this one).

2. **The no-Gradle compute loop does not reproduce 47-RESEARCH.md's 3.5x architecture gap.** A warmed
   60M-iteration integer/hash/allocation loop measures 73 ms native vs 77 ms x86_64 — 1.05x, essentially
   parity; cold-first-repetition is 1.13x. This is written into `47-01-arch-control.txt` as measured, with
   no attempt to re-shape the loop until it agreed with research. It does not weaken the control: the
   startup benchmark independently shows 2.74x with no Gradle involved, which is what rules out the patch
   level, and the Test-task totals (6.539 s vs 1.583 s for the identical 481 tests) locate the gap in the
   startup / class-loading / JIT-warmup regime rather than in steady-state compute. It does mean the phase
   must not quote research's compute-loop number as its own.

3. **No contention, no lock errors, no failures.** All 30 Gradle invocations in this plan (2 probes,
   4 warmups, 18 + 10 timed, plus the aborted one) exited 0 with `BUILD SUCCESSFUL` and
   `30 actionable tasks: 3 executed, 27 up-to-date`. `git status --porcelain --untracked-files=no` was
   empty after every single one — the historical-evidence rewrite hazard never fired, so the hygiene
   revert never had anything to revert. Phase 48 did not run concurrently during any timed block.

## User Setup Required

None.

## Bookkeeping

**Deliberately untouched, per this plan's `<output>` block:** `.planning/REQUIREMENTS.md`,
`.planning/ROADMAP.md`, `.planning/STATE.md`. SPEED-04 stays `[ ]` / Pending. Plan 47-03 (CLOSING) owns
all phase bookkeeping, and SC2 still needs 47-02's repeat-execution and ceiling evidence before any tick
is earned.

## Next Phase Readiness

Ready for wave 2 (47-02):

- The harness is committed and re-runnable; 47-02 extends it with `47-oneclass.init.gradle.kts` and
  `47-forkevery1.init.gradle.kts` and reuses both parsers unchanged (their CLI contract and output format
  were held exactly to spec for that reason).
- The native JDK home 47-02 needs is published as `NATIVE-JDK-HOME` in `47-01-toolchain-probe.txt`.
- `NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143`, `SEQ-SUITESUM-OVER-SPAN-MAX: 0.993`,
  `PAR-SUITESUM-OVER-SPAN-MAX: 7.956`, `RUN-CLASSES: 45`, `RUN-TESTS: 481` and `ARCH-RATIO-FLIPS: yes` are
  the keys 47-03's gate evidence re-reads.

Open concerns carried forward:

- The 1.143 is scoped to this development host under `--no-parallel` on a native aarch64 JDK. It is **not**
  a CI number; CI already runs a native Linux JVM and was never running the translated configuration.
- The named lever (`JAVA_HOME` / `org.gradle.java.installations.paths` → a native-arch JDK) is a
  developer-environment fact, not something the repository can portably encode. 47-02/47-03 decide how far
  to document it.

## Self-Check: PASSED

All 7 created files verified present on disk; all 3 task commits verified present in `git log`. The three
task commits together touch exactly the 7 files above and nothing else — `git show --stat` per commit
confirms 5 + 1 + 1 files, all under the phase directory. `.planning/REQUIREMENTS.md`, `.planning/STATE.md`
and `.planning/ROADMAP.md` are untouched by this plan's commits.

All three `<automated>` verification blocks were executed verbatim and printed their PASS sentinel;
Task 1's block and Task 2's arithmetic re-check were additionally re-run at the final HEAD and still pass.

---
*Phase: 47-junit5-parallel-wall-clock-gap-closure-speed-04*
*Completed: 2026-09-22*
