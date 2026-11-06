---
phase: 129
slug: runtimebackingpass-kt-decomposition
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-06
---

# Phase 129 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` task |
| **Config file** | each module's own `build.gradle.kts` (`useJUnitPlatform()`); no central JUnit config file |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.RuntimeBackingPassTest' --rerun` |
| **Full suite command** | `./gradlew :kettle-tasty-emitter:test --rerun` (then the 5-module downstream closure, one `test --rerun` per module, per the gate protocol) |
| **Estimated runtime** | ~10-20s per targeted class; longer for the full 6-module phase gate |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.RuntimeBackingPassTest' --rerun` (pins the 4 directly-covered branches) plus a verbatim-move proof for each moved branch body.
- **After every plan wave:** `./gradlew :kettle-tasty-emitter:test --rerun` (full module, catches the other 8 branches via their own home test files).
- **Before `/gsd:verify-work` / phase close:** the full two-worktree before/after gate across all 6 closure
  modules (`kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-compiler-plugin`,
  `kettle-coroutines-runtime`, `kettle-gradle-plugin`), per-testcase diff.
- **Max feedback latency:** ~20 seconds (targeted test class).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 129-01-01..12 | 01 | 1 | DECOMP-01 (branches 1-4, direct) | unit | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.RuntimeBackingPassTest' --rerun` | ✅ | ⬜ pending |
| 129-01-05..12 | 01 | 1 | DECOMP-01 (branches 5-12, indirect) | integration | `./gradlew :kettle-tasty-emitter:test --rerun` | ✅ (spread across existing suites, no single targeted glob) | ⬜ pending |
| 129-02-01 | 02 | 2 | DECOMP-01 (all) | gate | two-worktree before/after, 6 modules | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements. `RuntimeBackingPassTest.kt` already exercises 4 of
the 12 branches directly; the remaining 8 are already covered by pre-existing test files elsewhere in the
suite. No new test framework or fixture is needed — a before/after verbatim-move proof is the phase's own
primary evidence.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| No function exceeds a reasonable nesting depth | DECOMP-01 (criterion 2) | Structural property, not a runtime behavior — no JUnit test checks indentation | A grep/`awk`-based max-indent check over the rewritten file, confirming no 10-level nesting survives |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (none missing)
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-06
