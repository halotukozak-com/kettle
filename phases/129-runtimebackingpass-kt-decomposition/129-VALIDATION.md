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
- **Before `/gsd:verify-work` / phase close:** the full two-worktree before/after gate across all 7 closure
  modules (`kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-compiler-plugin`,
  `kettle-coroutines-runtime`, `kettle-gradle-plugin`, `kettle-runtime` — the last added at planning time
  since it reaches `RuntimeBackingPass.run` via `kettleConsumerTool()`), per-testcase diff.
- **Max feedback latency:** ~20 seconds (targeted test class).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 129-01-01..02 | 01 | 1 | DECOMP-01 (pins for the 6 branches unreached through run()) | unit | per-class `--tests '<home test class>' --rerun`, then full `:kettle-tasty-emitter:test --rerun` baseline | ✅ (home test files exist; pins added) | ⬜ pending |
| 129-02-01..03 | 02 | 2 | DECOMP-01 (all 12 arms) | unit + proof | `--tests 'dev.kettle.emitter.RuntimeBackingPassTest' --rerun` per task + `scripts/arm_body_check.py` + `verify_verbatim_move.py`; full-module diff vs baseline in task 3 | ✅ | ⬜ pending |
| 129-03-01 | 03 | 3 | DECOMP-01 (all) | gate | two-worktree before/after, 7 modules (kettle-runtime added via `kettleConsumerTool()`), derived-jar parity | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Corrected at planning (2026-11-06): 6 of 12 branches are reached through `run()` today (CaseClass, EnumClass,
ModuleFacade, PlainAccessors in `RuntimeBackingPassTest.kt`; SuspendForward in `ClassMemberSuspendRuntimeBackingTest.kt`;
ValueClassMemberBridgeRoot in `ValueClassMemberBridgeRuntimeBackingTest.kt`). Plan 01 adds GREEN-first pins for the
other 6 in their home test files, per the `kotlin-extract-helper-zero-behavior-change` skill. No new framework or
fixture is needed.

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
