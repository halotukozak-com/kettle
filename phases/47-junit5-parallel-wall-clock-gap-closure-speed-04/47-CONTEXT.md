# Phase 47: JUnit5 Parallel Wall-Clock Gap Closure (SPEED-04) - Context

**Gathered:** 2026-09-22
**Status:** Ready for planning

<domain>
## Phase Boundary

Close SPEED-04's measured gap from Phase 45: JUnit5 class-level parallelism is correctly enabled and
scoped for `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`, provably engaging and flake-free, but
the measured wall-clock effect is a ~5% SLOWDOWN (`PARALLEL-SPEEDUP-RATIO: 0.95`), not the reduction SC2
requires. This phase either finds a genuine, measurable win, or conclusively (via a second, materially
different measurement) rules one out and records that honestly. This is a gap-closure phase created from
the v1.6 milestone audit (`v1.6-MILESTONE-AUDIT.md`, status `tech_debt`), not a fresh feature phase.

</domain>

<decisions>
### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/measurement phase, matching
Phase 44/45/46's own treatment. Every ROADMAP success criterion is a technical, mechanically-verifiable
outcome (a real measured comparison, a named lever if one works, an honest negative finding if none does).
No user-facing behavior. The exact second measurement methodology, and whether to pursue a fix at all once
research clarifies the real ceiling, are technical judgment calls, not user preference — this phase is
explicitly allowed to conclude "no genuine win is achievable" as a valid, complete outcome per its own SC3,
mirroring Phase 46's NO-GO precedent.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- Phase 45's own measurement methodology (`45-02-PLAN.md`, `45-GATE-EVIDENCE.md`) is the baseline to beat
  or definitively rule out: Test-task-own-duration via `--profile`, order-balanced (ABBA), warmed runs,
  N=5 repeat-execution for flake safety. `evidence/45-02-parallel-measurement.txt` has the exact numbers
  (`BASELINE-TESTTASK-SECONDS-MEDIAN: 7.876`, `PARALLEL-TESTTASK-SECONDS-MEDIAN: 8.310`,
  `PARALLEL-SPEEDUP-RATIO: 0.95`) and the reasoning for why raw `--rerun-tasks` wall clock is a diluted,
  non-primary metric (dominated by upstream compile/jar tasks, not test execution).
- The three target modules' current test counts (from Phase 45's inventory): `kettle-model` 7 classes,
  `kettle-mapper` 23 classes, `kettle-metadata-frontend` 15 classes, 481 tests total, under 3 seconds of
  real in-JVM test work summed across all of them (`<testsuite>`-only XML sums: 0.513/0.814/1.315s) — the
  likely root cause of the slowdown: too little real test work to amortize JUnit5's thread-pool startup
  and coordination overhead.
- `kettle-gradle-plugin/build.gradle.kts:301`'s `systemProperty("junit.jupiter.execution.parallel.enabled",
  "false")` is the untouchable sequential-exclusion line (SC4's own explicit constraint) — do not touch it,
  do not extend parallelism to this module.
- Phase 45's escalation attempt (`mode.default=concurrent`, method-level parallelism within already-parallel
  classes) measured WORSE (8.912s median) and was reverted — a real, already-eliminated candidate; don't
  re-try it without a new reason to expect a different result.

### Established Patterns
- "Measured, not forced": a well-evidenced negative result (no genuine win exists) is an acceptable phase
  outcome — see Phase 46's NO-GO. SC3 explicitly builds this in.
- Configuration-cache is flag-only as of Phase 45's close; do not assume `--configuration-cache` works for
  a full `check` when measuring.

### Integration Points
- Independent of Phase 48 (different subsystem — JUnit5 execution tuning vs. configuration-cache/classpath
  resolution). Both phases may touch different regions of different build files
  (`kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`'s `build.gradle.kts` here;
  `kettle-gradle-plugin`/root `build.gradle.kts` in Phase 48) — verify no overlap before running concurrently
  if both are ever executed in parallel; this session's own convention has been to serialize anyway.

</code_context>

<specifics>
## Specific Ideas

No specific requirements — open to standard approaches. Research should investigate real levers (Gradle
`--max-workers`, JUnit5 `forkEvery`-equivalent tuning, a different fair measurement unit, running the three
modules together vs. separately, JVM warmup/GC effects at this scale) before concluding either way.

</specifics>

<deferred>
## Deferred Ideas

- Widening the three-module scope to include modules with heavier test suites — explicitly out of scope;
  Phase 45/ROADMAP already locked this exact three-module boundary and widening it would be scope creep on
  a gap-closure phase, not a genuine fix to the measured claim.

</deferred>

---

*Phase: 47-junit5-parallel-wall-clock-gap-closure-speed-04*
*Context gathered: 2026-09-22*
