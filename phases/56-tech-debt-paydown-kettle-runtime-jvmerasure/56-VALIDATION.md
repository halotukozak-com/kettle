---
phase: 56
slug: tech-debt-paydown-kettle-runtime-jvmerasure
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| 56-01-01 | 56-01 | 1 | RUNTIME-01 (did-not-suspend fast path resumes with real `()`) | unit/integration | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.FutureContinuationOutcomesTest"` | ✅ | ✅ green |
| 56-01-01 | 56-01 | 1 | RUNTIME-01 (regression, existing non-Unit CPS outcomes) | unit/integration | `./gradlew :kettle-runtime:test` | ✅ | ✅ green |
| 56-01-02 | 56-01 | 1 | ERASURE-01 (overloadKey includes trailingUsingParam) | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` | ✅ (flipped assertion) | ✅ green |
| 56-02-01 | 56-02 | 2 | SC3 (full v1.7 suspend regression, zero golden-byte movement) | integration | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-runtime:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-consumer:test --rerun-tasks`, both legs | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] A new `Unit`-returning fixture function in
      `kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt` — added `syncUnit()` and
      `asyncUnit(gate, resumer)`, none of the pre-existing fixtures returned `Unit`.
- [x] A new test case in `FutureContinuationOutcomesTest.scala` asserting reference identity (`assertSame`,
      AnyRef `eq`) between the resumed value and Scala's real `()`, not `isInstanceOf`/`==` — three new cases
      added (sync, async cross-thread, equals-trap negative control).
- [x] Framework install: none needed — JUnit 5 already wired in both modules.

*No Wave 0 gap for ERASURE-01 — the exact test to extend already exists (`SuspendMappingTest.kt:284-306`).*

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

**Approval:** approved 2026-09-28
