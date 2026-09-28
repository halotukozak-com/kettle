---
phase: 56
slug: tech-debt-paydown-kettle-runtime-jvmerasure
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-09-28
---

# Phase 56 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 everywhere (Kotlin: `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`; Scala: `kettle-runtime`'s Scala test classes run through the same JUnit 5 platform) |
| **Config file** | `kettle-runtime/build.gradle.kts` / `kettle-mapper/build.gradle.kts` (existing, no changes needed) |
| **Quick run command** | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.*"` (RUNTIME-01) and `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` (ERASURE-01) |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-runtime:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-consumer:test --rerun-tasks` (both legs — default + `-PscalaTestVersion=3.3.8`) |
| **Estimated runtime** | ~5-8 minutes per leg for the full seven-module gate |

---

## Sampling Rate

- **After every task commit:** the targeted module test filter for whichever fix the task touches
- **After every plan wave:** full module suites for both touched modules (`:kettle-runtime:test`,
  `:kettle-mapper:test`), default leg, plus the `-PscalaTestVersion=3.3.8` leg
- **Before `/gsd:verify-work`:** the seven-module full-suite command, both legs — zero golden-byte movement
  on non-Unit/non-suspend paths
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 56-0X-0Y | TBD | TBD | RUNTIME-01 (did-not-suspend fast path resumes with real `()`) | unit/integration | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.FutureContinuationOutcomesTest"` | ❌ W0 (extend) | ⬜ pending |
| 56-0X-0Y | TBD | TBD | RUNTIME-01 (regression, existing non-Unit CPS outcomes) | unit/integration | `./gradlew :kettle-runtime:test` | ✅ | ⬜ pending |
| 56-0X-0Y | TBD | TBD | ERASURE-01 (overloadKey includes trailingUsingParam) | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` | ✅ (flip assertion) | ⬜ pending |
| 56-0X-0Y | TBD | TBD | SC3 (full v1.7 suspend regression, zero golden-byte movement) | integration | full seven-module command, both legs | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A new `Unit`-returning fixture function in
      `kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt` — none of the existing
      fixtures (`syncSuccess`, `syncThrow`, `asyncSuccess`, `asyncFailure`, `resumesTwice`) returns `Unit`.
- [ ] A new test case in `FutureContinuationOutcomesTest.scala` (or a new dedicated file) asserting
      reference identity (`eq`) between the resumed value and Scala's real `()`, not `isInstanceOf`/`==`.
- [ ] Framework install: none — JUnit 5 already wired in both modules.

*No Wave 0 gap for ERASURE-01 — the exact test to extend already exists (`SuspendMappingTest.kt:284-306`).*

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
