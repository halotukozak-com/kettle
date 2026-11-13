---
phase: 55
slug: milestone-acceptance-real-end-to-end-proof
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| 55-01-01 | 55-01 | 1 | SUSPEND-08 (SC1/SC2/SC3, derivation + fast path + suspend/resume, default leg) | integration | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendMilestoneAcceptanceTest" --rerun` | ✅ | ✅ green |
| 55-01-02 | 55-01 | 1 | SUSPEND-08 (SC4 cross-thread failure, plus both legs incl. `-PscalaTestVersion=3.3.8`) | integration | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendMilestoneAcceptanceTest" --rerun -PscalaTestVersion=3.3.8` | ✅ | ✅ green |
| 55-02-01 | 55-02 | 2 | SUSPEND-08 (milestone-end blanket gate, both legs, isolated worktrees) | integration | `KETTLE_GATE_ALLOW_DIRTY=1 KETTLE_GATE_KEEP_WORKTREES=1 KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --continue" ./scripts/blanket-gate.sh` (plus a re-run of the cancelled leg and one flake re-run, see `55-GATE-EVIDENCE.md`) | ✅ | ✅ green (`SuspendMilestoneAcceptanceTest` 5/5 both legs; one pre-existing disclosed finding + one disclosed out-of-pipeline network flake, neither blocking) |
| 55-02-02 | 55-02 | 2 | SUSPEND-08 (SC1-SC4 rendered gate evidence) | doc | `grep -c "^### Verdict:" 55-GATE-EVIDENCE.md` (= 4) | ✅ | ✅ green |
| 55-02-03 | 55-02 | 2 | SUSPEND-08 bookkeeping (hand-edited REQUIREMENTS/ROADMAP/STATE) | doc | `grep -n "SUSPEND-08-CALL:" 55-GATE-EVIDENCE.md` and `grep -n "\- \[x\] \*\*SUSPEND-08\*\*" REQUIREMENTS.md` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt` — built as a
      single file (55-01's own judgment), covers SUSPEND-08 SC1-SC4, following the
      `SuspendOverloadRuntimeRoundTripTest.kt`/`SuspendClassMemberRuntimeRoundTripTest.kt` harness pattern.
- [x] No new fixtures/conftest/shared setup files needed — `KettleEmittedClasspath`, `ScalaOracle`, and
      `dev.kettle.testkit.*` helpers were reused unmodified.
- [x] Framework install: none — JUnit 5 + the existing `scalaOracle` Gradle configuration were already wired
      at the `kettle-compiler-plugin` module level.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-25 (55-02, CLOSING plan) — all five Per-Task Verification Map rows green,
SUSPEND-08 ticked Validated via `55-GATE-EVIDENCE.md`.
