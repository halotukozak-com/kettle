---
gsd_state_version: 1.0
milestone: v1.3
milestone_name: Build-Tool Delivery Beyond Gradle
status: executing
stopped_at: Completed 25-02-PLAN.md
last_updated: "2026-09-07T06:37:15.813Z"
last_activity: "2026-09-07 — executed 25-02: new Gradle-free DerivedJarCache (content-hash-addressed"
progress:
  total_phases: 5
  completed_phases: 0
  total_plans: 3
  completed_plans: 2
  percent: 67
---

# Project State

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-09-06 — v1.2 shipped; v1.3 roadmap created).

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it directly
from Kettle-generated TASTY, no Java-interop fallback needed. **v1.3 extends** the "one plugin/config line, no
manual step" delivery experience v1.2 proved on Gradle to sbt and Mill, and gives scala-cli an honest,
documented answer — reusing the unchanged, already-shipped `kettle-consumer` headless CLI contract
(`ConsumerMain <plainJar> <outJar> [classpathRoot...]`) as a frozen boundary. Kotlin-fidelity coverage itself
is NOT re-validated this milestone; only delivery correctness is.

**Current focus:** Phase 25 (Shared Consumer-Support Extraction) — executing. Plans 25-01 and 25-02 complete; next `/gsd:execute-phase 25` continues with 25-03.

## Current Position

Phase: 25 of 29 (Shared Consumer-Support Extraction) — Executing
Plan: 2 of 3 in current phase (25-01, 25-02 complete)
Status: Executing
Last activity: 2026-09-07 — executed 25-02: new Gradle-free DerivedJarCache (content-hash-addressed
on-disk cache, temp-then-ATOMIC_MOVE), 8 real @TempDir round-trip tests (19 total in module).

Progress: [███████░░░] 67% (phase 25 plans)

**Phase structure (all Not started):**
- **25 — Shared Consumer-Support Extraction** (SHARE-01/02/03): hoist jar classifier + cache-key logic out of
  `kettle-gradle-plugin` into a new tool-agnostic `kettle-consumer-support` module; zero regression on the
  existing Gradle delivery test suite.
- **26 — Foundation Spikes: sbt/Mill Scope-Lock** (TSPIKE-01/02): real scratch-project probes settle sbt
  major-version scope and shadow-Maven-repository cross-tool feasibility before implementation begins.
- **27 — sbt Delivery** (SBT-01/02/03/04): `kettle-sbt-plugin`, one `addSbtPlugin` line, both Compile/Runtime
  classpaths, forked-subprocess isolation, cached, validated against real published Arrow.
- **28 — Mill Delivery** (MILL-01/02/03): `kettle-mill-plugin`, one trait mixin, both compileClasspath/
  runClasspath targets, `PathRef`-cached, validated against real published Arrow.
- **29 — scala-cli — Honest Answer** (SCALACLI-01): documented `scala-cli export --sbt|--mill` redirect,
  proven to actually work end-to-end.

## Performance Metrics

**Velocity:**
- Total plans completed: 2 (v1.3)
- Average duration: 9 min
- Total execution time: 18 min

**By Phase:**

| Phase | Plans | Total  | Avg/Plan |
|-------|-------|--------|----------|
| 25    | 2/3   | 18 min | 9 min    |

**Recent Trend:**
- Last 5 plans: 25-01 (12 min), 25-02 (6 min)
- Trend: faster

*Updated after each plan completion*

## Accumulated Context

### Decisions

Full decision log lives in `.planning/PROJECT.md` (Key Decisions table). Recent decisions affecting v1.3:

- Roadmap: 5 phases derived directly from research's proposed structure (shared extraction → foundation
  spikes → sbt → Mill → scala-cli-docs) — requirements mapped cleanly onto it with no adjustment needed.
- Frozen-engine boundary carried forward with NO exception this milestone (matching v1.2 Phases 23-24's
  precedent, stricter than the earlier Phase 20-22 pickler-boundary exceptions) — every new delivery layer is
  purely an out-of-process adapter over `kettle-consumer`'s existing CLI contract.
- Phase 26 (spikes) sequenced before Phase 27/28 (implementation) deliberately, mirroring v1.2 Phase 19's
  foundation-blocker discipline — sbt-major-split and shadow-repo feasibility are unmeasured going in.
- [Phase 25]: KotlinJarClassifier is a verbatim hoist of KettleDerivedJarTransform's classifier (reformatting + internal->public only), not a re-derivation; duplicate left in the transform until 25-03 wires delegation
- [Phase 25]: DerivedJarCache uses the (jarContentHash SHA-256, kettleVersion, scalaVersion) triple — same axes Gradle's transform keys on — with flat <hash>-<kettle>-<scala>.jar naming and temp-then-ATOMIC_MOVE writes; not wired into kettle-gradle-plugin (SHARE-03), exists for Phases 27/28

### Pending Todos

None yet.

### Blockers/Concerns

- sbt/Mill mechanisms are documentation-grounded only (MEDIUM-HIGH research confidence, not yet measured with
  a live build in this repo) — this is exactly why Phase 26 exists before Phase 27/28 commit to an
  implementation approach. Not a blocker yet, a known unknown Phase 26 is designed to close.
- Community demand for build-tool-specific Kotlin-jar consumption is genuinely thin per research (one
  skeptical counter-signal found); noted for awareness, not treated as a scope blocker.

## Session Continuity

Last session: 2026-09-07T06:36:55.196Z
Resume file: None
Stopped at: Completed 25-02-PLAN.md
