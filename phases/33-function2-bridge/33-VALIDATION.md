---
phase: 33
slug: function2-bridge
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-29
---

# Phase 33 — Validation Strategy

> Research-derived. Phase scope is 2 line-level fixes + threshold ratchet (no new architecture).

## Test Infrastructure

| Property | Value |
|----------|-------|
| Framework | munit |
| Quick run | `sbt "plugin/testOnly kotlininterop.SkipReductionTest kotlininterop.MilestoneGateTest"` |
| Full | `sbt plugin/test runtime/test example/test` |

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command |
|---------|------|------|-------------|-----------|-------------------|
| 33-01-* | 01 (Fixes) | 1 | FUNC2-01..03 | unit + integration | `sbt plugin/test example/compile` |
| 33-02-* | 02 (Threshold + tests) | 2 | FUNC2-04 | integration | `sbt plugin/test runtime/test example/test` |

## Wave 0 Requirements

- [ ] Update `CodeGenerator.scala:1291` `isSimpleType` predicate: `arguments.size <= 2` → `arguments.nonEmpty`
- [ ] Update `CodeGenerator.scala:902` `adaptFunctionArg`: add `arity >= 2 && arity <= 22` branch calling `functionNWrapper(arity, pName)`
- [ ] Add MilestoneGateTest assertion: zip + zipWithNext extensions present in `kotlin_text_extensions.scala` with Function2 bridge instantiation
- [ ] Threshold ratchet: PostPhaseAvoidableThreshold 17 → 15; GATE-01a `<= 17` → `<= 15`; MissingFacadeMethod `<= 12` → `<= 10`
- [ ] Add runtime test file (≥ 10 munit cases for zip + zipWithNext with various transforms)
- [ ] PROJECT.md Out-of-Scope add Function3+ deferral entry

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Instructions |
|----------|-------------|------------|---------------|
| `"abc".zip("123", (a, b) => s"$a$b")` works in example/ | FUNC2-02 | Cross-module integration | Add use site in example, `sbt example/compile + run` |

## Validation Sign-Off

- [ ] All tasks have automated verify
- [ ] Wave 0 covers RESEARCH.md fixes
- [ ] Feedback latency < 10s
- [ ] `nyquist_compliant: true` after planner finalizes

**Approval:** pending
