---
phase: 6
slug: extension-generation
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-11
---

# Phase 6 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | munit 1.0.3 (existing) |
| **Config file** | build.sbt |
| **Quick run command** | `sbt "plugin/testOnly kotlininterop.CodeGeneratorTest kotlininterop.MetadataReaderTest"` |
| **Full suite command** | `sbt "plugin/test; example/test"` |
| **Estimated runtime** | ~30 seconds |

---

## Sampling Rate

- **After every task commit:** Run `sbt "plugin/testOnly kotlininterop.CodeGeneratorTest kotlininterop.MetadataReaderTest"`
- **After every plan wave:** Run `sbt "plugin/test; example/test"`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** 30 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 06-01-01 | 01 | 1 | GEN-01 | unit | `sbt "plugin/testOnly kotlininterop.MetadataReaderTest"` | ✅ add test | ⬜ pending |
| 06-01-02 | 01 | 1 | GEN-02 | unit | `sbt "plugin/testOnly kotlininterop.CodeGeneratorTest"` | ✅ add test | ⬜ pending |
| 06-02-01 | 02 | 2 | GEN-01 | unit | `sbt "plugin/testOnly kotlininterop.CodeGeneratorTest"` | ✅ add test | ⬜ pending |
| 06-03-01 | 03 | 3 | GEN-03 | integration | `sbt "example/testOnly KotlinDurationTest"` | ❌ create | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] Add MetadataReaderTest for Duration member function scanning
- [ ] Add CodeGeneratorTest for -impl body generation
- [ ] Add CodeGeneratorTest for InlineClassMangledMethod skip
- [ ] Create `example/src/test/scala/KotlinDurationTest.scala` for runtime test (GEN-03)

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
