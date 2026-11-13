---
phase: 38
slug: companion-surface-backing
status: approved
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-13
---

# Phase 38 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| **Config file** | Each module's own `build.gradle.kts` — no separate JUnit config file |
| **Quick run command** | `./gradlew :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test` |
| **Full suite command** | `./gradlew check` (root, whole-build sweep) plus `./gradlew :kettle-testkit:test --tests '*Http4kConsumerProofTest*'` for the real-http4k-core rung-3 proof |
| **Estimated runtime** | ~4-6 minutes per matrix leg for the full sweep, matching Phase 37's own gate |

---

## Sampling Rate

- **After every task commit:** the relevant module's own `./gradlew :<module>:test` — avoid `--rerun-tasks`
  per this project's current testing-cadence convention unless confirming a fresh, cache-stale-suspicious
  result
- **After every plan wave:** `./gradlew :kettle-mapper:test :kettle-metadata-frontend:test :kettle-tasty-emitter:test :kettle-testkit:test`
- **Before `/gsd:verify-work`:** full blanket gate (`./gradlew check` root sweep, both Scala 3 matrix legs)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 38-01-01 | 01 | 1 | COMPANION-01 | unit (synthetic fixture) | `./gradlew :kettle-mapper:test --tests '*Companion*'` | ❌ Wave 0 | ⬜ pending |
| 38-01-02 | 01 | 1 | COMPANION-01 | unit (backing) | `./gradlew :kettle-tasty-emitter:test --tests '*Companion*'` | ❌ Wave 0 | ⬜ pending |
| 38-02-01 | 02 | 2 | COMPANION-02 | unit (synthetic fixture) | `./gradlew :kettle-mapper:test --tests '*Companion*'` | ❌ Wave 0 | ⬜ pending |
| 38-03-01 | 03 | 3 | COMPANION-01, COMPANION-02 | integration (real-jar rung-3) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Http4kConsumerProofTest'` | ❌ Wave 0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky. Exact plan/wave breakdown TBD by planner.*

---

## Wave 0 Requirements

- [ ] A synthetic fixture exercising `@JvmField` on a companion property (mirrors `kettle-testkit`'s existing
  `coreFixture`/`dataObjectFixture` synthetic-fixture convention) — covers COMPANION-01 without a network
  dependency
- [ ] A synthetic fixture exercising `operator fun invoke` with an explicit `@JvmName` rename on a companion
  — covers COMPANION-02's `apply`/real-name-exposure half without a network dependency
- [ ] `kettle-mapper`/`kettle-metadata-frontend` unit tests for the new `JvmSignatureFacts`-consuming code
  path (no existing test file covers `@JvmField`/`@JvmName` companion backing specifically)
- [ ] `kettle-tasty-emitter` unit test(s) for the new field-backed-accessor runtime-backing mechanism,
  following `ModuleFacadeRuntimeBackingTest.kt`'s established shape
- [ ] Extend `Http4kConsumerProofTest.kt` with dedicated, hard-asserted test method(s) for `Status.OK` and
  `Response(status, version)`/`Response.create(...)` — rung-3, real derive → real scalac compile → real JVM
  execution, both Scala 3 matrix legs

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification via the new synthetic fixtures + the extended
real-jar rung-3 proof.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 360s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
