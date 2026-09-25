---
phase: 55
slug: milestone-acceptance-real-end-to-end-proof
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-09-25
---

# Phase 55 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Kotlin side, `kettle-compiler-plugin`); Scala consumer execution goes through `ScalaOracle`'s reflective JVM invocation, not a Scala test framework directly |
| **Config file** | `kettle-compiler-plugin/build.gradle.kts` (existing, no changes needed) |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendMilestoneAcceptanceTest"` |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-consumer:test --rerun-tasks` (per-leg, matching 54-GATE-EVIDENCE.md's own gate command), plus `./scripts/blanket-gate.sh` for the milestone-end repo-wide closing gate |
| **Estimated runtime** | ~5-8 minutes per leg for the module gate; `blanket-gate.sh` is longer (full repo, both legs, isolated worktrees) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendMilestoneAcceptanceTest*"` (default leg only — fast feedback)
- **After every plan wave:** same command with `-PscalaTestVersion=3.3.8` added (second leg), plus the full six-module gate command
- **Before `/gsd:verify-work`:** `./scripts/blanket-gate.sh` (full repo, both legs, isolated worktrees) — this is the one phase in the milestone where this repo-wide gate is expected to actually run, per every prior phase (51-54) deliberately deferring it here
- **Max feedback latency:** ~60 seconds (targeted test filter, default leg)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 55-0X-0Y | TBD | TBD | SUSPEND-08 (SC1, both legs, real pipeline) | integration | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendMilestoneAcceptanceTest*"` (run twice: default + `-PscalaTestVersion=3.3.8`) | ❌ W0 | ⬜ pending |
| 55-0X-0Y | TBD | TBD | SUSPEND-08 (SC2, fast path) | integration | same test class, dedicated `@Test` method | ❌ W0 | ⬜ pending |
| 55-0X-0Y | TBD | TBD | SUSPEND-08 (SC3, genuine suspend/resume) | integration | same test class, dedicated `@Test` method | ❌ W0 | ⬜ pending |
| 55-0X-0Y | TBD | TBD | SUSPEND-08 (SC4, cross-thread failure) | integration | same test class, dedicated `@Test` method | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt` (or two
      files, per the planner's own split-vs-single judgment) — covers SUSPEND-08 SC1-SC4, following the
      `SuspendOverloadRuntimeRoundTripTest.kt`/`SuspendClassMemberRuntimeRoundTripTest.kt` harness pattern.
- [ ] No new fixtures/conftest/shared setup files needed — `KettleEmittedClasspath`, `ScalaOracle`, and
      `dev.kettle.testkit.*` helpers are already present and require zero modification.
- [ ] Framework install: none — JUnit 5 + the existing `scalaOracle` Gradle configuration are already wired
      at the `kettle-compiler-plugin` module level.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
