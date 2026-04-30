---
phase: 3
slug: universal-coverage
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-09
---

# Phase 3 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | munit 1.0.3 |
| **Config file** | `build.sbt` |
| **Quick run command** | `sbt example/compile` |
| **Full suite command** | `sbt test` |
| **Estimated runtime** | ~180 seconds |

---

## Sampling Rate

- **After every task commit:** Run `sbt example/compile`
- **After every plan wave:** Run `sbt test`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** 180 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| COV-01 | 01 | 1 | COV-01 | integration | `sbt example/compile` | ✅ | ⬜ pending |
| COV-02 | 01 | 1 | COV-02 | integration | `sbt example/compile` | ✅ | ⬜ pending |
| COV-03 | 01 | 1 | COV-03 | integration | `sbt example/compile` | ✅ | ⬜ pending |
| COV-04 | 01 | 1 | COV-04 | integration | `sbt example/compile` | ✅ | ⬜ pending |
| COV-05 | 01 | 1 | COV-05 | count check | `grep -c "def " generated/*.scala` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements. The compile-test (Phase 2) and existing sbt build provide complete validation.

---

## Manual-Only Verifications

*All phase behaviors have automated verification.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 180s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
