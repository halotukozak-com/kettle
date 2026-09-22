---
phase: 46-dotc-context-reuse-canary-spike-high-risk-canary-gated
plan: 02
subsystem: testing
tags: [dotc, scala3, junit5, benchmark, evidence, spike, measurement]

# Dependency graph
requires:
  - phase: 46-01
    provides: "ContextReuseOracle, ContextReuseCanaryTest with both canaries, and the
      -PkettleContextReuseMode / -PkettleContextReuseBench forwarding"
provides:
  - "evidence/46-02-canary-modes.txt: the four real canary runs (isolated/reuse x 3.9.0/3.3.8) with real exit
     statuses, JUnit XML attributes and dotc's own failure text verbatim"
  - "evidence/46-02-timing.txt: the order-balanced, warmed, single-JVM wall-clock comparison on both legs"
  - "The gated benchmark testcase in ContextReuseCanaryTest that produced the timing report"
  - "TIMING-CANARY-GREEN-UNDER-REUSE: no -- the line plan 46-03 gates the GO/NO-GO on"
affects: [46-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A benchmark testcase lives in the same class as the canaries but is gated by
       @EnabledIfSystemProperty, so the committed suite skips it and never pays for it"
    - "Timing methodology: both modes in one JVM, both warmed, both orders run, unique package per compile,
       per-compile averages reported, nothing asserted about the ratio"
    - "Gradle build-cache hits must be defeated with --rerun before an evidence run, or the transcript
       records a cache entry rather than an execution"

key-files:
  created:
    - .planning/phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/evidence/46-02-canary-modes.txt
    - .planning/phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/evidence/46-02-timing.txt
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseCanaryTest.kt

key-decisions:
  - "Every Gradle invocation in this plan carries --rerun: org.gradle.caching=true made the plan's literal
     command lines return FROM-CACHE, which would have written evidence from a cache entry"
  - "The benchmark report is not a declared task output, so a cache-restored test task reproduces the JUnit
     XML but no report file -- recorded as a finding and the reason --rerun is load-bearing"
  - "Per-window noise (bimodal fresh compiles, a slow first sample per reuse window) is disclosed in the
     transcript rather than smoothed; the combined per-leg ratio is named as the durable number"
  - "The repo-wide extrapolation is computed and then explicitly ruled out as a rollout the ROADMAP forbids"

patterns-established:
  - "Evidence transcripts carry the real exit status of every invocation, including the ones expected to fail"
  - "A gate line in one transcript (TIMING-CANARY-GREEN-UNDER-REUSE) is derived from another transcript's
     machine-readable block and checked by the plan's own verification"

requirements-completed: []  # SPEED-06 spans the whole phase; plan 46-03 owns the bookkeeping.

# Metrics
duration: 25min
completed: 2026-09-22
---

# Phase 46 Plan 02: Canary Red/Green Evidence and the Wall-Clock Comparison Summary

**Both canaries go RED under a shared dotc `ContextBase` and GREEN under per-compile isolation on BOTH Scala
legs, with dotc's own `[E007] Found: (Int, String) / Required: Int` on record — and the reuse arm that
produces those leaks is measured at 4.9–5.8x faster per compile, order-balanced and warmed, in one JVM.**

## Performance

- **Duration:** ~25 min
- **Tasks:** 2
- **Files modified:** 3 (2 created, 1 modified)

## Accomplishments

- **ROADMAP SC1's "real, shown red run" now exists as a committed transcript.** Four real Gradle invocations
  (isolated/reuse x latest 3.9.0 / LTS 3.3.8), each with its real exit status (0, 1, 0, 1), each JUnit XML
  copied aside before the next run could overwrite it.
- **Research Open Question 1 is answered by measurement:** the 3.3.8 LTS leg behaves identically to 3.9.0 —
  both controls GREEN, both reuse arms RED with the same 2 failures / 0 errors and byte-identical `[E007]`
  text. `LTS-MATCHES-LATEST: yes`.
- **One real divergence found between the legs and recorded:** 3.9.0 emits `Option -d was updated` /
  `Option -classpath was updated` under reuse; 3.3.8 emits `Flag -d set repeatedly` /
  `Flag -classpath set repeatedly` / `Flag -color set repeatedly`. Different text, different warning count,
  same behaviour — and independent corroboration that the LTS runs really used a different compiler build.
- **ROADMAP SC3's wall-clock comparison exists**, satisfying all six of the research's methodology points,
  each stated in the transcript with how the run satisfied it: 3.9.0 fresh 724 ms/compile vs reuse
  143 ms/compile (**5.06x**); 3.3.8 fresh 758 ms vs reuse 131 ms (**5.79x**).
- **The benchmark is genuinely gated off by default.** With no flag the class runs green with
  `tests="4" skipped="1"` and writes no report file at all; with `-PkettleContextReuseBench=true` it runs
  green with `skipped="0"` and writes the report.

## Task Commits

1. **Task 1: the canary red/green pair, both modes, both legs** — `6036cf6e` (test)
2. **Task 2a: the order-balanced benchmark testcase** — `f1113bfb` (test)
3. **Task 2b: the wall-clock transcript for both legs** — `c8e72665` (test)

## Files Created/Modified

- `.planning/phases/46-.../evidence/46-02-canary-modes.txt` — four invocations with real exit statuses,
  per-testcase tables from the XML, verbatim dotc failure text for both reuse arms, the "what actually
  leaked" reading, the LTS-vs-latest comparison, the warning-noise counts, and the 14-line machine-readable
  block.
- `.planning/phases/46-.../evidence/46-02-timing.txt` — the six-point methodology with per-point evidence,
  both legs' report blocks verbatim, the per-order ratio table, an explicit noise disclosure, the
  scope-honest per-class saving against Phase 45's baselines, and the 13-line machine-readable block.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseCanaryTest.kt` — one new
  `@EnabledIfSystemProperty`-gated testcase plus its private helpers and three constants. No existing
  testcase was touched.

## Verification Evidence

Task 1's automated verify, run as written in the plan (including its own fresh reuse-mode re-run):

```
TASK1-VERIFY: PASS (OBS=RED FN=2 EN=0)
```

Task 2's automated verify, run as written except that `--rerun` was added to its two Gradle invocations
(see Deviations):

```
TASK2-VERIFY: PASS
--- regenerated report ---
BENCH-SCALA-VERSION: 3.9.0
BENCH-WARMUP-PER-MODE: 4
BENCH-MEASURED-PER-WINDOW: 8
window=1 mode=fresh order=fresh-first n=8 totalMs=6769 avgMs=846.1
window=2 mode=reuse order=fresh-first n=8 totalMs=801 avgMs=100.1
window=3 mode=reuse order=reuse-first n=8 totalMs=1557 avgMs=194.6
window=4 mode=fresh order=reuse-first n=8 totalMs=4852 avgMs=606.5
BENCH-FRESH-AVG-MS: 726
BENCH-REUSE-AVG-MS: 147
BENCH-RATIO: 4.93
```

The independently regenerated 4.93 against the recorded 5.06 is the reproducibility check.

Scope proofs, at the two base shas the plan specifies:

- `git log 82b72a2b..HEAD -- .../ScalaOracle.kt` — empty
- `git log 826bc4f9..HEAD --name-only -- .planning/REQUIREMENTS.md .planning/ROADMAP.md .planning/STATE.md` — empty
- `git status --porcelain` — empty after every run and after every commit

## Decisions Made

- **`--rerun` on every invocation.** `org.gradle.caching=true` (`gradle.properties:3`) plus plan 46-01 having
  already executed this exact configuration meant the plan's literal Run 1 came back
  `> Task :kettle-testkit:test FROM-CACHE / BUILD SUCCESSFUL in 3s`. The `rm -f` of the XML before each run
  is what exposed it. Every run in this plan therefore reports `1 executed` and takes 13–16 s (canaries) or
  34–35 s (benchmark) rather than 3 s.
- **The benchmark report is not declared as a Gradle task output**, and that is left as-is and recorded. The
  observable consequence: a cache-restored test task reproduces `skipped="0" failures="0"` in the XML while
  the report file stays absent, because no JVM executed. This makes `--rerun` the stronger check, not a
  weaker one.
- **Noise is disclosed, not smoothed.** The per-order ratios span 3.08x to 11.42x; the fresh series are
  bimodal (~300–550 ms interleaved with ~1300–1440 ms) and each reuse window's first sample is sometimes an
  outlier. The transcript names both sources and points at the combined per-leg ratio as the durable number.
- **The forbidden extrapolation is stated and then ruled out.** 224 `ScalaOracle.compile` call sites x
  ~0.58–0.63 s ≈ 130–141 s is the tempting number; the ROADMAP goal forbids that rollout, so the available
  saving is the scoped ~2.9–5.0 s per test class.
- The benchmark builds its OWN oracle pair rather than using the class-scoped `oracle`, so benchmark packages
  can never pollute the canaries' symbol table or vice versa.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Gradle build cache served `:kettle-testkit:test` instead of executing it**
- **Found during:** Task 1, Step 1, Run 1
- **Issue:** `org.gradle.caching=true` and an identical prior execution by plan 46-01 made the plan's literal
  command line return `> Task :kettle-testkit:test FROM-CACHE / BUILD SUCCESSFUL in 3s`. Writing the
  evidence file from that would have recorded a cache entry as a measurement. In Task 2 the same cause
  produced a harder failure: the verify's bench invocation returned exit 0 with `skipped="0" failures="0"`
  in the XML and NO report file, because the benchmark report is not a declared task output.
- **Fix:** `--rerun` (the per-task built-in option, which bypasses both up-to-date checking and the build
  cache) added to every Gradle invocation in this plan, including the two inside Task 2's own verification
  command. Nothing else in either verify command changed.
- **Files modified:** none — this is an invocation change, disclosed in both evidence transcripts under
  `## Invocations`.
- **Commits:** `6036cf6e`, `c8e72665`

### Not deviations, recorded for completeness

- The `-d`/`-classpath` warning-text divergence between 3.9.0 and 3.3.8 is a real finding, written into
  `## LTS leg vs. latest leg` and `## Compiler-warning noise under reuse`.
- The benchmark was exercised once before its source commit as its green check (`BENCH-RATIO: 7.59`). Those
  numbers are disclosed in the timing transcript and used nowhere.

## Issues Encountered

- None beyond the build-cache interaction above. The known `kettle.*Evidence.dir` regeneration hazard did NOT
  trigger: every invocation here is filtered with
  `--tests 'dev.kettle.testkit.spike.ContextReuseCanaryTest'`, so no evidence-writing test class ran, and
  `git status --porcelain` was empty after all nine Gradle runs. No `rm -rf` and no `git clean` was run.

## Next Phase Readiness

- Plan 46-03 has both halves of SC3's sentence on disk: the measured comparison, and
  `TIMING-CANARY-GREEN-UNDER-REUSE: no` derived from `CANARY-REUSE-LATEST-RESULT: RED` and
  `CANARY-REUSE-LTS-RESULT: RED`. That line is the GO/NO-GO gate.
- SC1 is satisfied by a committed transcript carrying dotc's own diagnostic text, on both legs.
- Research Open Question 1 is closed by measurement, so the verdict can cite two legs of evidence.
- Untouched by design, for 46-03: `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`.

## Self-Check: PASSED

Both claimed evidence files and the modified test source exist on disk; all three task commits (`6036cf6e`,
`f1113bfb`, `c8e72665`) are present in `git log`.

---
*Phase: 46-dotc-context-reuse-canary-spike-high-risk-canary-gated*
*Completed: 2026-09-22*
