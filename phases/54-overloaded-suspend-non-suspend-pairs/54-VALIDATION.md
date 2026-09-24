---
phase: 54
slug: overloaded-suspend-non-suspend-pairs
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-09-24
---

# Phase 54 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 Jupiter, via Gradle `test` tasks per module (`libs.junit.jupiter` + `libs.junit.platform.launcher`) |
| **Config file** | Per-module `build.gradle.kts` — no central JUnit config, no dedicated Phase 54 config yet |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*Suspend*Overload*"` (once the new test class exists) |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test` |
| **Estimated runtime** | ~4-6 minutes |

---

## Sampling Rate

- **After every task commit:** the specific new/extended test class's own Gradle test task, `--tests`-filtered.
- **After every plan wave:** full suites for every module touched in that wave.
- **Before `/gsd:verify-work`:** all four candidate modules' full suites green on the default Scala leg at
  minimum — blanket both-legs gate reserved for Phase 55, per Phase 51-53's own precedent.
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 54-0X-0Y | TBD | TBD | SUSPEND-05 (mapper stage) | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` (extend) | ✅ (extend) | ⬜ pending |
| 54-0X-0Y | TBD | TBD | SUSPEND-05 (SC1, TASTY shape) | unit/acceptance | `./gradlew :kettle-tasty-emitter:test --tests "*SuspendOverload*"` (new) | ❌ W0 | ⬜ pending |
| 54-0X-0Y | TBD | TBD | SUSPEND-05 (SC2, real JVM execution) | integration | `./gradlew :kettle-compiler-plugin:test --tests "*SuspendOverload*"` (new) | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A Kotlin fixture source with a same-named suspend/non-suspend pair — the natural case (matching
      ordinary parameter lists) plus the flagged contrived edge case (a non-suspend sibling whose own real
      signature already ends in a `Continuation`-typed parameter or already returns `Object`-erased).
- [ ] Extension of `SuspendMappingTest.kt` asserting both `Scala3DefDef`s survive mapping with correct
      `isSuspend`/`trailingUsingParam` divergence, never dropped by `resolveDefaultOverloadCollisions`.
- [ ] A new TASTY-shape test (`kettle-tasty-emitter`) asserting two `DEFDEF` nodes exist under one name with
      diverging clause/return shape — via `AstDecoder`, over a hand-built `Scala3SourceUnit` and/or TASTY
      pulled from a real pipeline run.
- [ ] A new or extended real end-to-end JVM round-trip test (`kettle-compiler-plugin`, per default
      recommendation) proving both overloads execute correctly and return distinct correct results.
- [ ] Framework install: none — every tool needed (JUnit 5, `AstDecoder`, `ScalaOracle`,
      `KettleEmittedClasspath`) is already pinned and used by precedent tests.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
