---
phase: 45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache
plan: 02
subsystem: testing
tags: [junit5, parallel-execution, gradle, build-config, benchmarking, profiling]

# Dependency graph
requires:
  - phase: 44
    provides: "An unmodified build configuration (Phase 44 closed having touched zero `build.gradle.kts` /
      `gradle.properties`), so this plan's BEFORE baseline is a genuine pre-change measurement"
  - phase: 45
    provides: "45-01 completed and committed (d2d1c41e) before this plan started, satisfying the
      SEQUENTIAL-ONLY concurrency requirement that makes these timing numbers meaningful"
provides:
  - "Class-level JUnit5 parallel execution (`enabled=true`, `mode.default=same_thread`,
    `mode.classes.default=concurrent`, `config.strategy=dynamic`) live in exactly kettle-model,
    kettle-mapper and kettle-metadata-frontend"
  - "A git-verified exclusion proof: kettle-gradle-plugin's deliberate `parallel.enabled=false` line is
    byte-identical, kettle-testkit and kettle-compiler-plugin carry zero parallel configuration"
  - "evidence/45-02-parallel-baseline.txt: the real sequential BEFORE baseline (Test-task median 7.876s,
    wall-clock median 11.00s, per-module inventory of 45 classes / 481 tests)"
  - "evidence/45-02-parallel-measurement.txt: the AFTER measurement (Test-task median 8.310s,
    PARALLEL-SPEEDUP-RATIO 0.95), verbatim-XML proof that parallelism engaged, a 5/5-green N=5 flake check,
    a measured-and-reverted method-level escalation, and Verdict PARTIAL"
  - "The measured finding that SC2's speedup half is NOT met on these suites: they are too small for
    class-level parallelism to pay for its own scheduling overhead"
affects: [45-03, 45-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Measuring a test-level optimisation by the Test tasks' OWN durations from Gradle's `--profile` report
      rather than the `--rerun-tasks` aggregate wall clock, which is dominated by the upstream
      compile/jar/fixture graph and here pointed the OPPOSITE way (1.13x) from the truth (0.95x)"
    - "Proving a JUnit configuration actually applied via overlapping `<testsuite timestamp=/time=>`
      intervals in the real XML, instead of trusting that the config edit took effect"
    - "Three runs with the MEDIAN reported (never the minimum), on a daemon-warmth-checked idle machine"
    - "Pinning a task's base SHA to a file up front so scope assertions survive a possible second commit,
      instead of relying on `HEAD~1`"

key-files:
  created:
    - .planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/evidence/45-02-parallel-baseline.txt
    - .planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/evidence/45-02-parallel-measurement.txt
  modified:
    - kettle-model/build.gradle.kts
    - kettle-mapper/build.gradle.kts
    - kettle-metadata-frontend/build.gradle.kts

key-decisions:
  - "Reported the measured 0.95x SLOWDOWN as the headline result instead of the secondary 1.13x wall-clock
    figure that was available and would have manufactured a PASS — the plan's own measurement discipline
    made the Test-task duration primary precisely to prevent that"
  - "Took the plan's single permitted escalation to `mode.default=concurrent` (method-level), measured it at
    8.912s median — worse than both the class-level 8.310s and the sequential 7.876s — and reverted it as a
    measured NO even though its N=5 check was 5/5 green; zero-flakiness was treated as a necessary but not
    sufficient condition for keeping a configuration whose whole purpose was speed"
  - "Kept the class-level configuration despite the 0.95x result rather than reverting the whole plan: SC2's
    configuration half (parallel where safe, provably sequential where not) is real and delivered, the
    overhead is ~0.4s on a 10-CPU machine, and the setting will pay off as these suites grow — but the
    summary and evidence both state plainly that the speedup half is unmet"
  - "kettle-metadata-frontend has 15 test classes, not the 17 the plan estimated; recorded the real count"
  - "REQUIREMENTS.md / ROADMAP.md / STATE.md deliberately left untouched — SPEED-04 stays `[ ]`/Pending
    here; plan 45-04 (CLOSING) owns all phase bookkeeping"

patterns-established:
  - "Primary-vs-secondary measurement discipline: name which number gates the verdict BEFORE measuring, so a
    contradictory secondary number cannot be retrofitted into a pass"
  - "Escalation attempts are bounded (exactly one), fully measured on both sides, and leave the tree in one
    of the two MEASURED states — never an unmeasured third"

requirements-completed: []

# Metrics
duration: ~13 min of measured Gradle activity (3 BEFORE + 3 AFTER + 3 ESCALATED timed runs, 2x N=5 repeat loops, 2 confirmation runs)
completed: 2026-09-21
---

# Phase 45 Plan 02: JUnit5 Class-Level Parallel Execution Summary

**Class-level JUnit5 parallelism is live in exactly kettle-model/kettle-mapper/kettle-metadata-frontend with
kettle-gradle-plugin's sequential exception git-proven byte-identical — and the honest measurement is a 0.95x
Test-task result (a ~5% slowdown), 5/5 green, zero new flakes, verdict PARTIAL.**

## Performance

- **Duration:** ~13 min of measured Gradle activity
- **Started:** 2026-09-21T16:48Z
- **Completed:** 2026-09-21T17:02Z
- **Tasks:** 3 of 3
- **Files modified:** 3 build files + 2 evidence transcripts created

## Accomplishments

- **SC2's configuration half: delivered and git-proven.** All four
  `junit.jupiter.execution.parallel.*` properties are set in exactly three `build.gradle.kts` files.
  `git diff --name-only <base> HEAD -- '*.gradle.kts'` returns those three and nothing else;
  `git diff d2d1c41e HEAD -- kettle-gradle-plugin/build.gradle.kts` is EMPTY (byte-identical `"false"` line,
  still at line 301); kettle-testkit and kettle-compiler-plugin return zero `git grep` hits.
- **SC2's speedup half: measured and NOT met.** BEFORE Test-task median 7.876s, AFTER 8.310s →
  `PARALLEL-SPEEDUP-RATIO: 0.95`. Consistent across all three AFTER samples (the fastest AFTER run, 8.153s,
  is still slower than the BEFORE median).
- **Parallelism provably engaged**, so the 0.95 is a real overhead result and not a silently-inapplied
  config: verbatim JUnit XML shows 3 kettle-model classes, 10 kettle-mapper classes and 10
  kettle-metadata-frontend classes each starting within 1-2 ms of one another with fully overlapping
  intervals — impossible sequentially.
- **Zero new flakes:** N=5 repeat check 5/5 GREEN, 0 failures and 0 errors across all 45 classes on every
  run, read from the XML rather than console grep. No `@Execution(SAME_THREAD)` opt-out was needed anywhere.
- **The permitted escalation was taken, measured, and honestly reverted** (8.912s median, worse still).

## Task Commits

1. **Task 1: Measure the BEFORE sequential baseline** — `c0860343` (test)
2. **Task 2: Enable JUnit5 class-level parallel execution in exactly three build files** — `baaa7fd8` (perf)
3. **Task 3: Measure AFTER + N=5 zero-new-flakes repeat check** — `bd0ec9c9` (test)

All three tasks' `<automated>` verification commands were executed for real and each exited 0.

## Files Created/Modified

- `kettle-model/build.gradle.kts` — four parallel systemProperty lines in `tasks.test { }`; `checkModelPurity` untouched
- `kettle-mapper/build.gradle.kts` — same four lines
- `kettle-metadata-frontend/build.gradle.kts` — same four lines, added to the FIRST `tasks.test { }` block (line 25), leaving the second block (line 186, fixture inputs/jvmArgumentProviders) untouched
- `evidence/45-02-parallel-baseline.txt` — the sequential BEFORE transcript
- `evidence/45-02-parallel-measurement.txt` — the AFTER transcript, scope proof, parallelism proof, N=5 check, escalation record, Verdict PARTIAL

## Decisions Made

- **Reported the slowdown.** The wall-clock secondary reads 1.13x (faster) while the gating Test-task
  primary reads 0.95x (slower). The plan pre-committed to the primary; the verdict follows it.
- **Escalation reverted despite being green.** `mode.default=concurrent` was 5/5 green but measurably
  slower than both alternatives, so it was recorded as a measured NO and reverted to the exact class-level
  commit (`baaa7fd8`). Both configurations' full numbers are in the evidence.
- **Named the summed-`time=` control's 6.8x jump as a finding** (4.639s → 31.551s) and explained it: it is
  elapsed-time double-counting across concurrent classes, and it corroborates that classes really overlapped.
  Per-test counts are identical on both sides (45 classes / 481 tests), so nothing was skipped or dropped.
- **Left bookkeeping alone** per the plan and repo convention: REQUIREMENTS.md, ROADMAP.md and STATE.md are
  untouched; SPEED-04 stays Pending for 45-04.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed an exit-status-masking bug in my own N=5 repeat-loop script**
- **Found during:** Task 3 (Step 3, the zero-new-flakes check)
- **Issue:** The loop was first written as `if ./gradlew ... | tail -5; then`. Under zsh a pipeline's exit
  status is the LAST command's, so `tail`'s 0 would have been scored — every run would have been recorded
  GREEN regardless of whether the build actually failed. The N=5 check would have been worthless.
- **Fix:** Killed the loop during its first run, before any run produced a recorded verdict, and rewrote it
  to capture Gradle's status directly (`./gradlew ... > log 2>&1; RC=$?`) plus an independent per-module XML
  failure/error scan. Re-ran the whole loop from scratch. This is the same trap 45-01's summary already
  flagged as a pattern.
- **Files modified:** None in the repo (a scratchpad script only)
- **Verification:** The rewritten loop prints the real exit code per run; both N=5 loops (class-level and
  escalated) reported `GREEN (exit 0)` alongside independent XML counts of 0 failures / 0 errors.
- **Committed in:** No repo change; disclosed in the measurement transcript's `## Idle-machine precondition`
  section so the discarded attempt is on the record rather than hidden.

---

**Total deviations:** 1 auto-fixed (1 bug, in tooling rather than in the repo)
**Impact on plan:** None on scope — it protected the integrity of the flake measurement. No repo file
outside the three planned `build.gradle.kts` and the two planned evidence files was touched.

## Issues Encountered

- **The headline result is a slowdown, not a speedup.** The plan anticipated this possibility explicitly
  ("A speedup at or below 1.00 is a real, publishable measurement — write it, do not hide it") and it
  happened. Root reading: there is almost nothing to parallelise. The sequential `<testsuite>`-only totals
  were 0.513s / 0.814s / 1.315s — under 2.7s of real in-JVM test execution across all 481 tests — against
  test tasks of 2.0-3.1s each that are dominated by test-JVM fork and JUnit discovery. Spreading <1s of
  per-module work across a `dynamic`-sized pool on 10 CPUs costs more in thread-pool setup and scheduling
  than it recovers.
- **Escalation run 1 was a cold-daemon outlier** (`Starting a Gradle Daemon, 1 busy and 1 stopped Daemons
  could not be reused`, 32.59s wall). Reported rather than discarded; the median of three absorbs it. The
  two GATING run sets (BEFORE and class-level AFTER) emitted zero such lines, so they are directly
  comparable.
- **No HTTP 429 rate-limiting** appeared (Phase 44's known hazard): this plan's invocation never runs
  kettle-gradle-plugin's network-dependent fixture probes.
- **The Phase 37-03 evidence-regeneration hazard did not trigger.** `git status --porcelain` was empty after
  every one of the ~20 Gradle invocations; no stale `.planning/phases/{38,39,40,40.1}-*/evidence/` directory
  reappeared, because those paths come from kettle-testkit's injected `kettle.*Evidence.dir` properties and
  kettle-testkit's test task was never invoked here. No `rm -rf` and no `git clean` was needed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- **45-03 (configuration cache) is unblocked and uncontended:** `gradle.properties` is untouched by this
  plan (git-verified), and the three modified `build.gradle.kts` files changed only inside `tasks.test { }`.
  Note for 45-03: every one of this plan's runs printed Gradle's own
  `Consider enabling configuration cache to speed up this build` hint — a real, repeated signal that the
  opt-in is still absent.
- **45-04 (closing) inherits an open question it must adjudicate, not paper over:** ROADMAP SC2 requires
  "a real measured wall-clock reduction for the parallelized modules". The primary measurement is 0.95x, so
  as measured today SC2 is PARTIAL. 45-04 must decide between (a) accepting PARTIAL with the measurement on
  the record, or (b) reverting `baaa7fd8` on the grounds that a config that costs ~0.4s and buys nothing
  today is not worth carrying. This summary makes no attempt to pre-empt that call.
- **If the configuration is kept**, its value is forward-looking: the mechanism is proven applied and
  flake-free, so it pays off automatically as these three modules' suites grow past the point where JVM-fork
  overhead dominates.

## Self-Check: PASSED

- All 3 modified build files and both evidence transcripts exist on disk.
- All 3 task commits exist in git history: `c0860343`, `baaa7fd8`, `bd0ec9c9`.
- `kettle-metadata-frontend`'s second `tasks.test { }` block is intact (`jvmArgumentProviders` still at
  line 196); only the first block was edited.
- All three tasks' `<automated>` verification commands were re-run at final state and exited 0.
- `git status --porcelain` empty; `gradle.properties`, REQUIREMENTS.md, ROADMAP.md and STATE.md all
  unmodified across the whole plan.

---
*Phase: 45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache*
*Completed: 2026-09-21*
