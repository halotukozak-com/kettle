---
phase: 40
slug: generic-array-vararg-support
status: planned
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-16
---

# Phase 40 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Gradle `test` task, `useJUnitPlatform()` — already configured project-wide |
| **Config file** | `build.gradle.kts` (root) + per-module `build.gradle.kts` (`libs.junit.jupiter`, `libs.junit.platform.launcher`) |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMappingTest*"` |
| **Full suite command** | `./gradlew check` |
| **Estimated runtime** | Quick: <10s. Full: this project's established full-blanket-gate run (historically tens of minutes; see prior phases' evidence files) |

---

## Sampling Rate

- **After every task commit:** Run the targeted unit test (`Scala3TypeMappingTest`) plus, once it exists, the synthetic vararg e2e fixture — both fast.
- **After every plan wave:** Run `Http4kConsumerProofTest`'s full class (real http4k derive, real scalac, real JVM execution — already `@Timeout`-guarded at 20 minutes per real-library test per this file's existing convention).
- **Before `/gsd:verify-work`:** Full `./gradlew check` on both Scala 3 matrix legs (default + LTS floor, per Phase 37/38 closing-plan precedent) — unless explicitly deferred per direct user instruction and disclosed in `deferred-items.md`, mirroring Phase 39's own precedent.
- **Max feedback latency:** ~10s for the fast loop; minutes for the real-library loop (unavoidable — real `scalac` compiles and real JVM execution are load-bearing evidence for this phase's SC1-4, not optional).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 40-01 T1 | 40-01 | 1 | VARARG-01 | fixture build | `./gradlew :kettle-testkit:varargFixtureJar` | ❌ W0 | ⬜ pending |
| 40-01 T2 | 40-01 | 1 | VARARG-01 | e2e (RED baseline) | `./gradlew :kettle-testkit:test --tests "*VarargFixtureTest*"` | ❌ W0 | ⬜ pending |
| 40-01 T3 | 40-01 | 1 | VARARG-01 (Open Question 1) | e2e (synthetic spike) | provisional patch → derive → scalac → `ClassFileFacts.referencesFrom` → execute; verdict in `40-SPIKE-FINDINGS.md` | ❌ W0 | ⬜ pending |
| 40-02 T1/T2 | 40-02 | 2 | VARARG-01 | unit | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMappingTest*"` | ❌ existing pinning test flips negative → positive | ⬜ pending |
| 40-03 T1/T2 | 40-03 | 2 | VARARG-01 | unit + IR probe | `./gradlew :kettle-metadata-frontend:test :kettle-compiler-plugin:test` | ❌ new `VarargIrProbeTest.kt` | ⬜ pending |
| 40-04 T1/T2/T3 | 40-04 | 3 | VARARG-01 | unit + real-scalac shape acceptance | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test` | ❌ new `RepeatedParamShapeAcceptanceTest.kt`, `VarargMappingTest.kt` | ⬜ pending |
| 40-05 T1 | 40-05 | 4 | VARARG-01 | unit (ASM access flags) | `./gradlew :kettle-tasty-emitter:test --tests "*ModuleFacadeRuntimeBackingTest*"` | ✅ existing file, new methods | ⬜ pending |
| 40-05 T2 | 40-05 | 4 | VARARG-01 (SC3 rehearsal) | e2e (synthetic, both legs) | `./gradlew :kettle-testkit:test --tests "*VarargFixtureTest*"` (default + `-PscalaTestVersion=<LTS>`) | ❌ W0 | ⬜ pending |
| 40-06 T1 | 40-06 | 5 | VARARG-01 (SC1) | e2e (real library) | `./gradlew :kettle-testkit:test --tests "*Http4kConsumerProofTest*"` | ❌ new method, existing file | ⬜ pending |
| 40-06 T2 | 40-06 | 5 | VARARG-01 (SC2, SC3, SC4) | e2e (real library, both legs) + regression | same command on default + `-PscalaTestVersion=<LTS>` | ❌/✅ new method + existing assertions must stay green | ⬜ pending |
| 40-07 T1-T3 | 40-07 | 6 | VARARG-01 | doc/bookkeeping | `grep`-verified gate evidence, REQUIREMENTS/ROADMAP/STATE consistency | ❌ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Task IDs assigned by `/gsd:plan-phase` on 2026-09-16 (7 plans, 6 waves). Wave 0 work is carried by plan 40-01, which is its own isolated wave-1 spike gating the rest of the phase.*

---

## Wave 0 Requirements

- [ ] A minimal synthetic Kotlin vararg fixture (concrete element type, e.g. `fun echo(vararg s: String): Int`) plus its own derive → compile → `javap`-the-caller → execute spike — resolves Open Question 1 (does dotc erase a `T*` call against a TASTY-only `<repeated>[T]` symbol to a raw array or a `Seq`?) BEFORE the rest of the plan's tasks are finalized. This gates the whole phase's technical approach.
- [ ] `Scala3TypeMappingTest`'s existing pinning test (`generic kotlin Array is deliberately NOT primitive-array-mapped`) needs updating once the generalized mapping lands — it currently asserts the OLD (broken) behavior and must become a positive assertion instead.
- [ ] New test method(s) on `Http4kConsumerProofTest.kt` for SC1/SC2's own real-library `T*` call syntax (none exist today — only the non-vararg workaround is currently tested/documented there).
- [ ] Framework install: none — JUnit 5/Gradle already fully configured project-wide.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit, synthetic e2e spike, and real-library e2e against http4k on both Scala 3 matrix legs).*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (spike, pinning-test flip, new e2e test methods)
- [ ] No watch-mode flags
- [ ] Feedback latency < 10s fast loop / minutes for real-library loop (irreducible, load-bearing)
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
