---
phase: 2
slug: validation-architecture
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-09
---

# Phase 2 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | munit 1.0.3 |
| **Config file** | `build.sbt` — `testFrameworks += new TestFramework("munit.Framework")` |
| **Quick run command** | `sbt plugin/test` |
| **Full suite command** | `sbt plugin/test && sbt example/test` |
| **Estimated runtime** | ~150 seconds |

---

## Sampling Rate

- **After every task commit:** Run `sbt plugin/test`
- **After every plan wave:** Run `sbt plugin/test && sbt example/test`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** 150 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| VALID-01a | 01 | 1 | VALID-01 | unit | `sbt "plugin/testOnly *CompileTestHarnessTest"` | ❌ W0 | ⬜ pending |
| VALID-01b | 01 | 1 | VALID-01 | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | ✅ | ⬜ pending |
| VALID-02 | 01 | 1 | VALID-02 | unit | `sbt "plugin/testOnly *CompileTestHarnessTest"` | ❌ W0 | ⬜ pending |
| VALID-03 | 01 | 1 | VALID-03 | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | ✅ | ⬜ pending |
| ARCH-01 | 02 | 2 | ARCH-01 | unit | `sbt plugin/compile` | ✅ | ⬜ pending |
| ARCH-02 | 02 | 2 | ARCH-02 | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | ✅ | ⬜ pending |
| ARCH-03 | 02 | 2 | ARCH-03 | integration | `sbt example/test` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `plugin/src/test/scala/kotlininterop/CompileTestHarnessTest.scala` — unit tests for compile-test harness (bad code → CompileTestFailure, good code → clean, ICE → warning)
- [ ] `plugin/src/test/scala/kotlininterop/SkipReportTest.scala` — unit test for skip report stderr format

*Existing infrastructure covers ARCH requirements. Wave 0 adds targeted tests for new compile-test and report logic.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Scala 3 compiler ICE graceful handling | VALID-01 | ICE is non-deterministic | Verify generator logs warning but continues when compiler crashes |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 150s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
