---
phase: 31
slug: null-aware-with-args-extensions
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-29
---

# Phase 31 — Validation Strategy

> Research-derived per RESEARCH.md "Validation Architecture" section.

## Test Infrastructure

| Property | Value |
|----------|-------|
| Framework | munit 1.x |
| Quick run | `sbt "plugin/testOnly kotlininterop.SkipReductionTest kotlininterop.WrapperGeneratorTest kotlininterop.CodeGeneratorTest"` |
| Full | `sbt plugin/test runtime/test example/test` |
| Estimated runtime | ~10s quick, 2-3min full |

## Sampling Rate

- Per task: `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` (~5s)
- Per wave: `sbt plugin/test`
- Phase gate: `sbt plugin/test runtime/test example/test` all green

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists |
|---------|------|------|-------------|-----------|-------------------|-------------|
| 31-01-* | 01 (UArray) | 1 | NULLARG-01..04 | unit + runtime | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest" runtime/test` | ✅/❌W0 |
| 31-02-* | 02 (CharSeq + filter) | 2 | NULLARG-05, NULLARG-06 (filter) | unit + runtime | `sbt plugin/test runtime/test` | ✅/❌W0 |
| 31-03-* | 03 (Gate flip) | 3 | NULLARG-06 (threshold) | integration | `sbt "plugin/testOnly kotlininterop.SkipReductionTest kotlininterop.MilestoneGateTest"` | ✅ modify |

## Wave 0 Requirements

- [ ] `runtime/src/test/scala/kotlin/collections/UArrayContentEqualsTest.scala` — new file, ≥ 16 munit tests covering 4 UArray contentEquals null/non-null × equal/different
- [ ] `runtime/src/test/scala/kotlin/text/CharSequenceContentEqualsTest.scala` — new file, ≥ 8 munit tests covering CharSequence contentEquals + StringBuffer overload null contracts
- [ ] Update `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` — add NullAwareUArrayContentEqualsTest class
- [ ] Update `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` — SKIP-08e `<= 6` → `== 0`; PostPhaseAvoidableThreshold 28 → 22
- [ ] Update `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` — GATE-01a threshold 28 → 22

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Instructions |
|----------|-------------|------------|---------------|
| 6 generated extensions usable in example/ | NULLARG-01..05 | Cross-module integration; spot-check after phase ships | `sbt example/clean example/compile` exit 0 + add use sites |

## Validation Sign-Off

- [ ] All tasks have automated verify
- [ ] Wave 0 covers Wave 0 gaps from RESEARCH.md
- [ ] Feedback latency < 10s for quick path
- [ ] `nyquist_compliant: true` set after planner finalizes plan-task mapping

**Approval:** pending
