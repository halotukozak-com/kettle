---
gsd_state_version: 1.0
milestone: v1.3
milestone_name: Build-Tool Delivery Beyond Gradle
status: >-
  ROADMAP CREATED 2026-09-06. 5 phases (25-29), 13/13 requirements mapped, 100% coverage, zero orphans.
  Ready for `/gsd:plan-phase 25`.
stopped_at: ROADMAP.md / REQUIREMENTS.md traceability written — awaiting Phase 25 planning
last_updated: "2026-09-06T22:00:00.000Z"
last_activity: 2026-09-06 — v1.3 roadmap created (Phases 25-29), traceability updated in REQUIREMENTS.md
progress:
  total_phases: 5
  completed_phases: 0
  total_plans: 0
  completed_plans: 0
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

**Current focus:** Phase 25 (Shared Consumer-Support Extraction) — not yet planned. Run `/gsd:plan-phase 25`
next.

## Current Position

Phase: 25 of 29 (Shared Consumer-Support Extraction) — Ready to plan
Plan: 0 of ? in current phase
Status: Ready to plan
Last activity: 2026-09-06 — ROADMAP.md created for v1.3 (Phases 25-29), REQUIREMENTS.md traceability updated,
100% requirement coverage confirmed (13/13, zero orphans).

Progress: [░░░░░░░░░░] 0%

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
- Total plans completed: 0 (v1.3 not yet planned)
- Average duration: N/A
- Total execution time: N/A

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| - | - | - | - |

**Recent Trend:**
- Last 5 plans: N/A (v1.3 phases not yet planned)
- Trend: N/A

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

### Pending Todos

None yet.

### Blockers/Concerns

- sbt/Mill mechanisms are documentation-grounded only (MEDIUM-HIGH research confidence, not yet measured with
  a live build in this repo) — this is exactly why Phase 26 exists before Phase 27/28 commit to an
  implementation approach. Not a blocker yet, a known unknown Phase 26 is designed to close.
- Community demand for build-tool-specific Kotlin-jar consumption is genuinely thin per research (one
  skeptical counter-signal found); noted for awareness, not treated as a scope blocker.

## Session Continuity

Last session: 2026-09-06
Resume file: none
Stopped at: v1.3 ROADMAP.md + REQUIREMENTS.md traceability written (Phases 25-29, 13/13 requirements mapped,
100% coverage). Next: `/gsd:plan-phase 25`.
