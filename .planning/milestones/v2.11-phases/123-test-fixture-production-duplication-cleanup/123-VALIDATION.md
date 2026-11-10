---
phase: 123
slug: test-fixture-production-duplication-cleanup
status: approved
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-05
---

# Phase 123 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), confirmed in every touched file (`org.junit.jupiter.api.*`) |
| **Config file** | Each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no root-level shared config file |
| **Quick run command** | `./gradlew :MODULE:test --tests '*ClassName*' --rerun` |
| **Full suite command** | `./gradlew :MODULE:test --rerun` (per module — this phase touches 5 modules; run each separately, never a combined multi-module `--rerun --tests` call, per `kettle-gradle-build-hygiene`) |
| **Estimated runtime** | ~25-60s per module's targeted run; full 5-module gate (Plan 123-04, two detached worktrees) several minutes |

---

## Sampling Rate

- **After every task commit:** Run the targeted `--tests` filter for the one file just migrated, `--rerun`.
- **After every plan wave:** Run the full suite (`--rerun`, no `--tests` filter) for every module touched in that wave.
- **Before `/gsd:verify-work`:** Full suite must be green — enforced by Plan 123-04's two-detached-worktree (phase-base vs HEAD) gate across all 5 named modules (`kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, `kettle-compiler-plugin`, `kettle-tasty-emitter`), diffed test-by-test per `kettle-gradle-build-hygiene`'s phase-wide-proof protocol.
- **Max feedback latency:** ~60s (one module's targeted test run).

---

## Per-Task Verification Map

This phase is a pure zero-behavior-change refactor: there is no new behavior to pin with a new test. The
"test" for every requirement is the existing module suite staying byte-identical in pass/fail/skip counts
before and after each plan's edits.

| Plan | Requirement | Test Type | Automated Command | File Exists | Status |
|------|-------------|-----------|--------------------|-------------|--------|
| 123-01 | DEDUP-01, DEDUP-02 | unit (existing) | `./gradlew :kettle-metadata-frontend:test :kettle-consumer:test :kettle-testkit:test --rerun` | ✅ existing suites | ⬜ pending |
| 123-02 | DEDUP-04 | unit (existing) + 1 new unit test for `urlClassLoaderOf` (TDD, written failing first) | `./gradlew :kettle-util:test :kettle-testkit:test --rerun` | ✅ existing suites + 1 new | ⬜ pending |
| 123-03 | DEDUP-04 | unit/integration (existing) | `./gradlew :kettle-compiler-plugin:test --rerun` | ✅ existing suites | ⬜ pending |
| 123-04 | DEDUP-01, DEDUP-02, DEDUP-04 | phase gate (two detached worktrees, base vs HEAD) | `./gradlew :kettle-metadata-frontend:test :kettle-consumer:test :kettle-testkit:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test --rerun` run on both worktrees, diffed | ✅ existing suites | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements. Plan 123-02 adds exactly one new unit test (for the
new `urlClassLoaderOf` helper in `kettle-util`, written failing first per TDD) — no new framework install,
fixture, or config file is needed for it; it uses the same JUnit 5 infrastructure already present in
`kettle-util`.

---

## Manual-Only Verifications

All phase behaviors have automated verification. This phase's success criteria (shared helper exists, old
duplicated logic is gone via grep-to-zero, tests stay byte-identical) are each mechanically checkable.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (none missing — existing infra sufficient, one new test added in 123-02)
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-05
