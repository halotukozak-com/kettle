---
phase: 4
slug: detection-registry
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-10
---

# Phase 4 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | munit (existing, discovered by sbt) |
| **Config file** | none — discovered by sbt |
| **Quick run command** | `sbt "plugin/testOnly kotlininterop.MetadataReaderTest kotlininterop.TypeMapperTest kotlininterop.BytecodeVerifierTest"` |
| **Full suite command** | `sbt "plugin/test"` |
| **Estimated runtime** | ~30 seconds |

---

## Sampling Rate

- **After every task commit:** Run `sbt "plugin/testOnly kotlininterop.MetadataReaderTest kotlininterop.TypeMapperTest kotlininterop.BytecodeVerifierTest"`
- **After every plan wave:** Run `sbt "plugin/test"`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** 30 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 04-01-01 | 01 | 1 | DET-01 | unit | `sbt "plugin/testOnly kotlininterop.MetadataReaderTest"` | ✅ add new test | ⬜ pending |
| 04-01-02 | 01 | 1 | DET-01 | unit | `sbt "plugin/testOnly kotlininterop.MetadataReaderTest"` | ✅ add assertion | ⬜ pending |
| 04-02-01 | 02 | 1 | DET-02 | unit | `sbt "plugin/testOnly kotlininterop.TypeMapperTest"` | ✅ add new test | ⬜ pending |
| 04-02-02 | 02 | 1 | DET-02 | unit | `sbt "plugin/testOnly kotlininterop.TypeMapperTest"` | ✅ add assertion | ⬜ pending |
| 04-03-01 | 03 | 2 | VER-01 | unit | `sbt "plugin/testOnly kotlininterop.BytecodeVerifierTest"` | ✅ add new test | ⬜ pending |
| 04-03-02 | 03 | 2 | VER-01 | integration | `sbt "plugin/test"` | ✅ add assertion | ⬜ pending |
| 04-04-01 | 04 | 2 | VER-02 | unit | `sbt "plugin/testOnly kotlininterop.TypeMapperTest"` | ✅ add to existing | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements. New tests are additions to existing test files, not new files.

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
