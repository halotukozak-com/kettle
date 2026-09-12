---
phase: 37
slug: lens-f-bound-erasure-fixes
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-09-12
---

# Phase 37 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5, via Gradle (`./gradlew :module:test`) |
| **Config file** | none — per-module `build.gradle.kts`, unchanged by this phase |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.EnclosingClassTypeParamBoundRefusalTest' --rerun-tasks` (LENS-01) / `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.FBoundAcceptanceTest' --rerun-tasks` (FBOUND-01) |
| **Full suite command** | `./gradlew :kettle-tasty-emitter:test --rerun-tasks` (golden-byte gate) then `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks` |
| **Estimated runtime** | ~4-6 minutes (kettle-testkit's real-scalac oracle tests dominate) |

---

## Sampling Rate

- **After every task commit:** the single most relevant test class for the file just touched
- **After every plan wave:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test --rerun-tasks`
- **Before `/gsd:verify-work`:** full `:kettle-testkit:test` (real-library proofs) green, golden-byte
  `UNEXPECTED: 0` recorded in an evidence file
- **Max feedback latency:** ~6 minutes

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 37-01-01 | 01 | 1 | LENS-01 | unit (mapper) | `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.EnclosingClassTypeParamBoundRefusalTest' --rerun-tasks` | ✅ flip existing | ⬜ pending |
| 37-01-02 | 01 | 1 | LENS-01 | golden-byte | `./gradlew :kettle-tasty-emitter:test --rerun-tasks` | ✅ existing suite | ⬜ pending |
| 37-01-03 | 01 | 1 | LENS-01 | real-library rung-3 | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Http4kConsumerProofTest' --rerun-tasks` | ✅ flip existing | ⬜ pending |
| 37-02-01 | 02 | 2 | FBOUND-01 | acceptance | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.FBoundAcceptanceTest' --rerun-tasks` | ✅ flip existing | ⬜ pending |
| 37-02-02 | 02 | 2 | FBOUND-01 | unit (mapper) | new test asserting multi-bound self-referencing case STILL refused | ❌ Wave 0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] New mapper unit test pinning that a MULTI-bound self-referencing method type parameter (`where T :
  Comparable<T>, T : Serializable`) is STILL refused after FBOUND-01's narrowing (regression guard) — no
  existing test proves this negative case in isolation
- [ ] A small, isolated measurement spike confirming the CLASS-level-type-param dangling-bound re-pointing
  for Phase 36's `PerUnitEmissionRobustnessTest.kt` still throws the expected shape, before committing the
  addendum task's final fixture code

*Framework and most test files already exist and only need targeted flips/additions — not a from-scratch
Wave 0.*

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification via existing test flips + the two new Wave 0 items.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 360s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
