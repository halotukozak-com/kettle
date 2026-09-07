---
gsd_state_version: 1.0
milestone: v1.3
milestone_name: Build-Tool Delivery Beyond Gradle
status: executing
stopped_at: Completed 25-03-PLAN.md — Phase 25 CLOSED
last_updated: "2026-09-07T06:52:36.000Z"
last_activity: "2026-09-07 — executed 25-03: wired KettleDerivedJarTransform to KotlinJarClassifier + deleted duplicate; :kettle-gradle-plugin suite green unmodified (30 tests, 0/0); SHARE-01/02/03 Validated; Phase 25 closed"
progress:
  total_phases: 5
  completed_phases: 1
  total_plans: 3
  completed_plans: 3
  percent: 100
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

**Current focus:** Phase 25 CLOSED (2026-09-07). Phase 26 (Foundation Spikes — sbt/Mill Scope-Lock) next —
not yet planned. Run `/gsd:plan-phase 26`.

## Current Position

Phase: 25 of 29 (Shared Consumer-Support Extraction) — CLOSED 2026-09-07; Phase 26 (Foundation Spikes) next
Plan: 3 of 3 in phase 25 complete (25-01, 25-02, 25-03)
Status: Phase 25 closed — SHARE-01/02/03 Validated
Last activity: 2026-09-07 — executed 25-03: wired KettleDerivedJarTransform to the shared KotlinJarClassifier
and deleted the now-duplicated classifier; full :kettle-gradle-plugin suite green unmodified (30 tests, 0/0
— SHARE-03 zero regression); frozen five-module src/main boundary byte-unchanged; 25-GATE-EVIDENCE.md written;
SHARE-01/02/03 Validated.

Progress: [██████████] 100% (phase 25 plans)

### Phase 25 close (25-03, 2026-09-07)

- **New module `kettle-consumer-support`** (25-01/25-02): `dev.kettle.consumer.support.KotlinJarClassifier`
  (verbatim Gradle-free hoist of `KettleDerivedJarTransform`'s `carriesKotlinMetadata` + `isKotlinRuntimeJar`
  three-signal denylist, 11 real hand-built-jar tests) + `DerivedJarCache` (new `(jarContentHash,
  kettleVersion, scalaVersion)`-keyed on-disk cache, SHA-256 + temp-then-`ATOMIC_MOVE`, 8 real `@TempDir`
  round-trip tests). ZERO project-internal deps; own `checkConsumerSupportPurity` gate.
- **Delegation (25-03):** `KettleDerivedJarTransform.transform()` now calls
  `KotlinJarClassifier.isKotlinRuntimeJar`/`.carriesKotlinMetadata`; its private `carriesKotlinMetadata` /
  `indexOfBytes` + companion `isKotlinRuntimeJar` + 5 denylist constants DELETED (grep → 0 residual; file
  −91 lines). `kettle-gradle-plugin` gained `implementation(project(":kettle-consumer-support"))` +
  `:kettle-consumer-support` in `kettleTestRepoPublishTasks`.
- **Zero-regression proof (SHARE-03):** `./gradlew :kettle-gradle-plugin:test --rerun` `BUILD SUCCESSFUL in
  8m 11s` — 10 classes / 30 tests / 0 failures / 0 errors, forced fresh. All four purity gates green.
- **Boundary proof:** `git diff --stat 8645f99..HEAD` on `kettle-model` / `kettle-mapper` /
  `kettle-tasty-emitter` / `kettle-metadata-frontend` / `kettle-consumer` `src/main` — COMPLETELY EMPTY.
- **Ticks:** SHARE-01, SHARE-02, SHARE-03 Validated in `REQUIREMENTS.md` (3 Validated / 10 Pending), cited
  to `25-GATE-EVIDENCE.md` (SC1-SC4 + boundary). The only requirement tick of Phase 25.
- **Bookkeeping:** REQUIREMENTS.md / ROADMAP.md / STATE.md hand-edited directly — `gsd-tools` NOT invoked
  (its STATE/ROADMAP corruption bug avoided by not running `state advance-plan` / `phase complete`).

**Phase structure:**
- **25 — Shared Consumer-Support Extraction** (SHARE-01/02/03): DONE 2026-09-07 — new `kettle-consumer-support`
  module, transform delegates, zero regression on the existing Gradle delivery suite.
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
- Total plans completed: 3 (v1.3)
- Average duration: 11 min
- Total execution time: 33 min

**By Phase:**

| Phase | Plans | Total  | Avg/Plan |
|-------|-------|--------|----------|
| 25    | 3/3   | 33 min | 11 min   |

**Recent Trend:**
- Last 5 plans: 25-01 (12 min), 25-02 (6 min), 25-03 (15 min)
- Trend: steady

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
- [Phase 25 / 25-03]: SC2's "cache-key logic" half is satisfied by REUSABILITY (proven by SC4's on-disk round-trip), NOT by Gradle adoption — kettle-gradle-plugin deliberately keeps Gradle's own @CacheableTransform cache; there is no extractable duplicated cache-key code in the transform to replace

### Pending Todos

None yet.

### Blockers/Concerns

- sbt/Mill mechanisms are documentation-grounded only (MEDIUM-HIGH research confidence, not yet measured with
  a live build in this repo) — this is exactly why Phase 26 exists before Phase 27/28 commit to an
  implementation approach. Not a blocker yet, a known unknown Phase 26 is designed to close.
- Community demand for build-tool-specific Kotlin-jar consumption is genuinely thin per research (one
  skeptical counter-signal found); noted for awareness, not treated as a scope blocker.

## Session Continuity

Last session: 2026-09-07T06:52:36.000Z
Resume file: None
Stopped at: Completed 25-03-PLAN.md — Phase 25 CLOSED (SHARE-01/02/03 Validated). Next: /gsd:plan-phase 26.
