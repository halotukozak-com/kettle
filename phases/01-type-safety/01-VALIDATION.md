---
phase: 1
slug: type-safety
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-08
---

# Phase 1 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | munit 1.0.3 |
| **Config file** | `build.sbt` — `testFrameworks += new TestFramework("munit.Framework")` |
| **Quick run command** | `sbt plugin/test` |
| **Full suite command** | `sbt test` |
| **Estimated runtime** | ~120 seconds |

---

## Sampling Rate

- **After every task commit:** Run `sbt plugin/test`
- **After every plan wave:** Run `sbt test`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| TYPE-01 | 01 | 1 | TYPE-01 | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | ✅ | ⬜ pending |
| TYPE-02 | 01 | 1 | TYPE-02 | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | ✅ | ⬜ pending |
| TYPE-03 | 02 | 1 | TYPE-03 | unit | `sbt "plugin/testOnly *TypeMapperTest"` | ✅ | ⬜ pending |
| TYPE-04 | 01 | 1 | TYPE-04 | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | ❌ W0 | ⬜ pending |
| OVER-01 | 02 | 1 | OVER-01 | integration | `sbt "example/test"` | ✅ | ⬜ pending |
| OVER-02 | 02 | 2 | OVER-02 | integration | `sbt "example/test"` | ✅ | ⬜ pending |
| OVER-03 | 02 | 1 | OVER-03 | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — test for TYPE-04 ($-named class constructor skip)
- [ ] `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — test for OVER-03 (deprecated overload detection)
- [ ] `plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala` — test asserting `isDeprecated = true` for known deprecated stdlib function

*Existing infrastructure covers most phase requirements. Wave 0 adds targeted tests for new detection logic.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Scala 3 compiler ICE avoidance | All | Compiler ICE is non-deterministic | Run `sbt example/compile` and verify no stack traces in output |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
