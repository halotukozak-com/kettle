---
phase: 37
slug: lens-f-bound-erasure-fixes
status: planned
nyquist_compliant: true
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
| 37-01-01 | 01 | 1 | LENS-01 | emitter acceptance (RED first) | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.EnclosingClassTypeParamBoundShapeAcceptanceTest' --rerun-tasks` | ❌ NEW (Wave 0) | ⬜ pending |
| 37-01-02 | 01 | 1 | LENS-01 | emitter acceptance (GREEN) | same command as 37-01-01 | ❌ created by 37-01-01 | ⬜ pending |
| 37-01-03 | 01 | 1 | LENS-01 | golden-byte | `./gradlew :kettle-tasty-emitter:test --rerun-tasks` | ✅ existing suite | ⬜ pending |
| 37-02-01 | 02 | 2 | LENS-01 | measurement spike | `./gradlew :kettle-consumer:test --tests 'dev.kettle.consumer.PerUnitEmissionRobustnessTest' --rerun-tasks` | ✅ existing (staleness proof) | ⬜ pending |
| 37-02-02 | 02 | 2 | LENS-01 | robustness regression | `./gradlew :kettle-consumer:test --rerun-tasks` | ✅ re-point existing | ⬜ pending |
| 37-03-01 | 03 | 3 | LENS-01 | unit (mapper), flip | `./gradlew :kettle-mapper:test --rerun-tasks` | ✅ flip existing | ⬜ pending |
| 37-03-02 | 03 | 3 | LENS-01 | dead-code removal sweep | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test --rerun-tasks` | ✅ existing suites | ⬜ pending |
| 37-03-03 | 03 | 3 | LENS-01 | real-library (http4k) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Http4kConsumerProofTest' --rerun-tasks` | ✅ flip existing | ⬜ pending |
| 37-04-01 | 04 | 4 | LENS-01 | rung-3 measurement | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Http4kConsumerProofTest' --rerun-tasks` | ✅ existing harness | ⬜ pending |
| 37-04-02 | 04 | 4 | LENS-01 | rung-3, both matrix legs | same command, run on 3.8.4 then 3.3.8 | ❌ NEW test in existing file | ⬜ pending |
| 37-05-01 | 05 | 5 | FBOUND-01 | descriptor unit (RED first) | `./gradlew :kettle-tasty-emitter:compileTestKotlin` (expected RED), then `--tests 'dev.kettle.emitter.JvmDescriptorsTest'` | ✅ add cases to existing | ⬜ pending |
| 37-05-02 | 05 | 5 | FBOUND-01 | descriptor unit (GREEN) | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --rerun-tasks` | ✅ existing suites | ⬜ pending |
| 37-05-03 | 05 | 5 | FBOUND-01 | golden-byte | `./gradlew :kettle-tasty-emitter:test --rerun-tasks` | ✅ existing suite | ⬜ pending |
| 37-06-01 | 06 | 6 | FBOUND-01 | unit (mapper), narrowing guard | `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.FBoundedMethodTypeParamNarrowingTest' --rerun-tasks` | ❌ NEW (Wave 0) | ⬜ pending |
| 37-06-02 | 06 | 6 | FBOUND-01 | unit (mapper), GREEN | `./gradlew :kettle-mapper:test --rerun-tasks` | ✅ created by 37-06-01 | ⬜ pending |
| 37-06-03 | 06 | 6 | FBOUND-01 | acceptance rung-3, both legs | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.FBoundAcceptanceTest' --rerun-tasks` | ✅ flip existing | ⬜ pending |
| 37-07-01 | 07 | 7 | LENS-01, FBOUND-01 | blanket gate, both legs | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test --rerun-tasks` (+ `:kettle-consumer:check`, `:kettle-testkit:test`, each run separately) | ✅ existing suites | ⬜ pending |
| 37-07-02 | 07 | 7 | LENS-01, FBOUND-01 | gate evidence | `test -f .../37-GATE-EVIDENCE.md && grep -c '^## Verdict:' ...` (equals 5) | ❌ NEW doc | ⬜ pending |
| 37-07-03 | 07 | 7 | LENS-01, FBOUND-01 | requirements bookkeeping | `grep -c "| LENS-01 | Phase 37 | Validated |" .planning/REQUIREMENTS.md` | ✅ existing doc | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `FBoundedMethodTypeParamNarrowingTest.kt` (NEW, kettle-mapper) pinning that a MULTI-bound
  self-referencing method type parameter (`where T : Comparable<T>, T : Serializable`) is STILL refused after
  FBOUND-01's narrowing — **owned by plan 37-06 Task 1** (RED-first; 4 cases)
- [ ] A measurement spike confirming the CLASS-level-type-param dangling-bound re-pointing for Phase 36's
  `PerUnitEmissionRobustnessTest.kt` still throws the expected shape before the fixture is edited —
  **owned by plan 37-02 Task 1** (evidence: `evidence/37-02-repoint-spike.txt`)
- [ ] `EnclosingClassTypeParamBoundShapeAcceptanceTest.kt` (NEW, kettle-tasty-emitter) — LENS-01's
  emitter-layer RED proof plus a class-level anti-vacuity control — **owned by plan 37-01 Task 1**
- [ ] New `typeParamBounds` cases in the existing `JvmDescriptorsTest.kt`, plus fresh `kotlinc`+`javap`
  ground truth — **owned by plan 37-05 Task 1** (RED-first: they will not compile until 37-05 Task 2)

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

**Approval:** approved 2026-09-13 (plan-phase 37) — every task in plans 37-01..37-07 carries an `<automated>` verify command; the four Wave 0 items above are each owned by a named RED-first task; no watch-mode flags; max feedback latency ~6 min.
