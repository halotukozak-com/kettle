---
phase: 36
slug: per-unit-derivation-robustness
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-09-12
---

# Phase 36 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (JUnit Platform), `tasks.test { useJUnitPlatform() }` (`kettle-consumer/build.gradle.kts:93-94`) |
| **Config file** | `kettle-consumer/build.gradle.kts` (no separate JUnit config file) |
| **Quick run command** | `./gradlew :kettle-consumer:test --tests "dev.kettle.consumer.DerivedJarAssemblerTest" --tests "dev.kettle.consumer.PerUnitEmissionRobustnessTest"` |
| **Full suite command** | `./gradlew :kettle-consumer:test :kettle-testkit:test` |
| **Estimated runtime** | ~2-4 minutes (kettle-testkit's real-scalac oracle tests dominate) |

---

## Sampling Rate

- **After every task commit:** Run the quick run command above
- **After every plan wave:** Run `./gradlew :kettle-consumer:test :kettle-testkit:test`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** ~4 minutes

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 36-01-01 | 01 | 1 | ROBUST-01 | unit | `./gradlew :kettle-consumer:test --tests "dev.kettle.consumer.PerUnitEmissionRobustnessTest"` | ❌ Wave 0 | ⬜ pending |
| 36-01-02 | 01 | 1 | ROBUST-01 | integration | `./gradlew :kettle-consumer:test :kettle-testkit:test` | ✅ existing suites | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt` — new test class
  covering ROBUST-01's three success criteria (located skip recorded, other units survive, `assemble(...)`
  returns normally instead of throwing)
- [ ] `testImplementation(libs.kctfork.core)` added to `kettle-consumer/build.gradle.kts` if not already
  present (check for an existing `check*Purity`-style allowlist task first — 36-RESEARCH.md Open Question 2)

*Real fixture compiled in-process via `kctfork` (already a pinned project dependency, precedent in
`kettle-compiler-plugin`'s `KettleCompilation.kt`) — no new Gradle fixture source-set needed.*

---

## Manual-Only Verifications

*None — all phase behaviors (per-unit catch, located skip, jar completeness, zero regressions) have
automated verification via the new test class + the existing `kettle-consumer`/`kettle-testkit` suites.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 240s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
