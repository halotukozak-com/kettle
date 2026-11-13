---
phase: 40
slug: generic-array-vararg-support
status: planned
nyquist_compliant: true
wave_0_complete: true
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
| 40-01 T1 | 40-01 | 1 | VARARG-01 | fixture build | `./gradlew :kettle-testkit:varargFixtureJar` | ✅ created | ✅ green |
| 40-01 T2 | 40-01 | 1 | VARARG-01 | e2e (RED baseline) | `./gradlew :kettle-testkit:test --tests "*VarargFixtureTest*"` | ✅ created | ✅ green |
| 40-01 T3 | 40-01 | 1 | VARARG-01 (Open Question 1) | e2e (synthetic spike) | provisional patch → derive → scalac → `ClassFileFacts.referencesFrom` → execute; verdict in `40-SPIKE-FINDINGS.md` | ✅ `40-SPIKE-FINDINGS.md` | ✅ **VERDICT: C** |
| 40-02 T1/T2 | 40-02 | 2 | VARARG-01 | unit | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMappingTest*"` | ❌ existing pinning test flips negative → positive | ⬜ pending |
| 40-03 T1/T2 | 40-03 | 2 | VARARG-01 | unit + IR probe | `./gradlew :kettle-metadata-frontend:test :kettle-compiler-plugin:test` | ❌ new `VarargIrProbeTest.kt` | ⬜ pending |
| 40-04 T1 | 40-04 | 3 | VARARG-01 | unit (model + descriptor guard) | `./gradlew :kettle-model:test :kettle-tasty-emitter:test --tests "*JvmDescriptorsTest*"` | ✅ existing file, new methods | ⬜ pending |
| 40-04 T2 | 40-04 | 3 | VARARG-01 | real-scalac shape acceptance (COMPILE-ONLY) | `./gradlew :kettle-tasty-emitter:test` | ❌ new `RepeatedParamShapeAcceptanceTest.kt` | ⬜ pending |
| 40-04 T3 | 40-04 | 3 | VARARG-01 | unit (mapper marking + refusals) | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test` | ❌ new `VarargMappingTest.kt` | ⬜ pending |
| 40-05 T1 | 40-05 | 4 | VARARG-01 | unit (spec descriptors + sidecar round-trip + collision fallback) | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*"` | ✅ existing file, new methods | ⬜ pending |
| 40-05 T2 | 40-05 | 4 | VARARG-01 | unit (ASM emission + `CheckClassAdapter` verify) | `./gradlew :kettle-tasty-emitter:test` | ✅ existing file, new methods | ⬜ pending |
| 40-05 T3 | 40-05 | 4 | VARARG-01 (SC3 rehearsal) | e2e (synthetic, both legs) | `./gradlew :kettle-testkit:test --tests "*VarargFixtureTest*"` (default + `-PscalaTestVersion=<LTS>`) | ✅ existing file, RED assertion inverted | ⬜ pending |
| 40-06 T1 | 40-06 | 5 | VARARG-01 (SC1) | e2e (real library) + overload-collision measurement | `./gradlew :kettle-testkit:test --tests "*Http4kConsumerProofTest*"` | ❌ new method, existing file | ⬜ pending |
| 40-06 T2 | 40-06 | 5 | VARARG-01 (SC2, SC3, SC4) | e2e (real library, both legs) + regression | same command on default + `-PscalaTestVersion=<LTS>` | ❌/✅ new method + existing assertions must stay green | ⬜ pending |
| 40-07 T1-T3 | 40-07 | 6 | VARARG-01 | doc/bookkeeping | `grep`-verified gate evidence, REQUIREMENTS/ROADMAP/STATE consistency | ❌ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Task IDs assigned by `/gsd:plan-phase` on 2026-09-16 (7 plans, 6 waves). Wave 0 work is carried by plan 40-01, which is its own isolated wave-1 spike gating the rest of the phase.*

*Revised 2026-09-16 after plan 40-01's `VERDICT: C`: plans 40-04 and 40-05 were rewritten against `40-SPIKE-FINDINGS.md`'s PLAN B (Seq-shaped facade forwarder + Seq→Array bridge in the forwarder body). 40-05 went from 2 tasks to 3; 40-04's three tasks kept their shape but 40-04 T2 is now explicitly COMPILE-ONLY (execution moved to 40-05 T3, where the runtime ABI is actually closed); 40-06 T1 gained a mandatory Step 0 measurement of the `routes` overload Seq-descriptor collision.*

---

## Wave 0 Requirements

- [x] A minimal synthetic Kotlin vararg fixture (concrete element type, `fun echo(vararg s: String): Int`) plus its own derive → compile → `javap`-the-caller → execute spike — resolved Open Question 1 (and Open Question 2) as **VERDICT: C**: dotc erases a TASTY-only `scala.<repeated>[T]` parameter to `scala.collection.immutable.Seq`, never a raw array, and the callee classfile's own `ACC_VARARGS` bit changes nothing. Delivered by plan 40-01; recorded in `40-SPIKE-FINDINGS.md` and four committed arm-evidence files.
- [ ] `Scala3TypeMappingTest`'s existing pinning test (`generic kotlin Array is deliberately NOT primitive-array-mapped`) needs updating once the generalized mapping lands — it currently asserts the OLD (broken) behavior and must become a positive assertion instead.
- [ ] New test method(s) on `Http4kConsumerProofTest.kt` for SC1/SC2's own real-library `T*` call syntax (none exist today — only the non-vararg workaround is currently tested/documented there).
- [x] Framework install: none — JUnit 5/Gradle already fully configured project-wide.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit, synthetic e2e, and real-library e2e against http4k on both Scala 3 matrix legs).*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (spike complete; pinning-test flip and new e2e test methods are owned by plans 40-02/40-06)
- [ ] No watch-mode flags
- [ ] Feedback latency < 10s fast loop / minutes for real-library loop (irreducible, load-bearing)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
