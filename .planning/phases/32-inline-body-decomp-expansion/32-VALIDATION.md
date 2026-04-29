---
phase: 32
slug: inline-body-decomp-expansion
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-29
---

# Phase 32 — Validation Strategy

> Research-derived per RESEARCH.md "Validation Architecture" section.

## Test Infrastructure

| Property | Value |
|----------|-------|
| Framework | munit |
| Quick run | `sbt "plugin/testOnly kotlininterop.MilestoneGateTest kotlininterop.SkipReductionTest"` |
| Full | `sbt plugin/test example/test runtime/test` |

## Sampling Rate

- Per task: `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` (~5s)
- Per wave: full plugin/test
- Phase gate: `sbt plugin/test example/test runtime/test` all green

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command |
|---------|------|------|-------------|-----------|-------------------|
| 32-01-* | 01 (Filter) | 1 | DECOMP-01,02,03 | unit | `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` |
| 32-02-* | 02 (HandTemplate) | 2 | DECOMP-04,05 | unit | `sbt "plugin/testOnly kotlininterop.MilestoneGateTest"` |
| 32-03-* | 03 (Threshold + tests) | 3 | DECOMP-06 | integration | `sbt plugin/test example/test runtime/test` |

## Wave 0 Requirements

- [ ] Add `MilestoneGateTest.GATE-01d` assertion block (per RESEARCH.md template) verifying DECOMP-01..05 body contents
- [ ] Update `SkipReductionTest.PostPhaseAvoidableThreshold` 22 → 17
- [ ] Update `MilestoneGateTest.GATE-01a` `<= 22` → `<= 17`
- [ ] Add example/test runtime tests covering inputStream + elementAt + sumOf (≥ 20 munit cases)
- [ ] Update existing MissingFacadeMethod-related skip thresholds (currently `<= 17` → `<= 12` for 5-case drop) — exact assertions per planner

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Instructions |
|----------|-------------|------------|---------------|
| `Array[Byte].inputStream()` works in example/ | DECOMP-01,02 | Cross-module integration | `sbt example/clean example/compile` exit 0 + 1 use site |

## Validation Sign-Off

- [ ] All tasks have automated verify
- [ ] Wave 0 covers RESEARCH.md gaps
- [ ] Feedback latency < 10s
- [ ] `nyquist_compliant: true` after planner finalizes

**Approval:** pending
