---
phase: 54
slug: overloaded-suspend-non-suspend-pairs
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| 54-01-01 | 54-01 | 1 | SUSPEND-05 (mapper stage) | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` | ✅ | ✅ green |
| 54-01-02 | 54-01 | 1 | SUSPEND-05 (SC1, TASTY shape, Kettle's own emission) | unit/acceptance | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.SuspendOverloadShapeAcceptanceTest"` | ✅ | ✅ green |
| 54-02-01 | 54-02 | 2 | SUSPEND-05 (SC1, real derived facade signed names) | integration | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendOverloadRuntimeRoundTripTest"` | ✅ | ✅ green |
| 54-02-02 | 54-02 | 2 | SUSPEND-05 (SC2, real JVM execution, both CPS outcomes) | integration | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendOverloadRuntimeRoundTripTest"` | ✅ | ✅ green |
| 54-03-01 | 54-03 | 3 | SUSPEND-05 (closing gate, six modules) | integration | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-consumer:test --rerun-tasks` | ✅ | ✅ green (one pre-existing, already-disclosed, unrelated Phase 53 finding; zero Phase 54-authored test failures) |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] A Kotlin fixture source with a same-named suspend/non-suspend pair — kotlinc rejects the identical-own-
      params case (`Conflicting overloads`), so the real natural case is a pair differing in own params
      (`load`), plus the erasure-colliding case (`tally`) and the flagged contrived edge case (a non-suspend
      sibling whose own real signature already ends in a `Continuation`-typed parameter, `edge`).
- [x] Extension of `SuspendMappingTest.kt` asserting both `Scala3DefDef`s survive mapping with correct
      `isSuspend`/`trailingUsingParam` divergence, never dropped by `resolveDefaultOverloadCollisions`.
- [x] A new TASTY-shape test (`kettle-tasty-emitter`) asserting two `DEFDEF` nodes exist under one name with
      diverging clause/return shape — via `AstDecoder`, over a hand-built `Scala3SourceUnit`.
- [x] A new real end-to-end JVM round-trip test (`kettle-compiler-plugin`) proving both overloads execute
      correctly and return distinct correct results, both CPS outcomes.
- [x] Framework install: none — every tool needed (JUnit 5, `AstDecoder`, `ScalaOracle`,
      `KettleEmittedClasspath`, the new additive `TastyInspector.signedNamesOf`) is already pinned and used by
      precedent tests.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** signed off 2026-09-24 — both SC1/SC2 verdicts PASS, SUSPEND-05 Validated via
`54-GATE-EVIDENCE.md`.
