---
phase: 5
slug: wrapper-generation
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-10
---

# Phase 5 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | munit 1.0.3 (existing, discovered by sbt) |
| **Config file** | none — discovered by sbt |
| **Quick run command** | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest kotlininterop.CompileTestHarnessTest"` |
| **Full suite command** | `sbt "plugin/test"` |
| **Estimated runtime** | ~30 seconds |

---

## Sampling Rate

- **After every task commit:** Run `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest kotlininterop.CompileTestHarnessTest"`
- **After every plan wave:** Run `sbt "plugin/test"`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** 30 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 05-01-01 | 01 | 0 | REP-01 | unit | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ❌ Wave 0 | ⬜ pending |
| 05-01-02 | 01 | 1 | REP-01 | unit | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ❌ Wave 0 | ⬜ pending |
| 05-01-03 | 01 | 1 | REP-02 | unit | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ❌ Wave 0 | ⬜ pending |
| 05-02-01 | 02 | 2 | REP-01+02 | unit | `sbt "plugin/testOnly kotlininterop.CompileTestHarnessTest"` | ✅ add test | ⬜ pending |
| 05-02-02 | 02 | 2 | REP-01+02 | compile | `sbt "plugin/testOnly kotlininterop.CompileTestHarnessTest"` | ✅ add test | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` — stubs for REP-01, REP-02

*(No new framework install needed — munit already configured)*

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 30s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
