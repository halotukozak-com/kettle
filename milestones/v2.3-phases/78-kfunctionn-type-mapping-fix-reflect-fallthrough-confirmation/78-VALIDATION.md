---
phase: 78
slug: kfunctionn-type-mapping-fix-reflect-fallthrough-confirmation
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-09
---

# Phase 78 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `useJUnitPlatform()` — every module in this phase's scope already uses this |
| **Config file** | Per-module `build.gradle.kts` (`kettle-mapper`, `kettle-compiler-plugin`, `kettle-testkit`) — no central config file |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "Scala3TypeMappingTest"` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test` |
| **Estimated runtime** | ~2-4 min (real kctfork in-process compiles for the acceptance tests) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-mapper:test --tests "Scala3TypeMappingTest"` (fast unit-level signal for the one real mapper code change)
- **After every plan wave:** `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test`
- **Before `/gsd:verify-work`:** Full suite green
- **Max feedback latency:** ~4 min

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 78-01-01 | 01 | 1 | KREFLECT-01, KREFLECT-02 | acceptance (RED for KFunctionN, GREEN for fallthrough) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.KReflectTypeAcceptanceTest"` | ❌ W0 — new file (both paths in one file) | ⬜ pending |
| 78-01-02 | 01 | 1 | KREFLECT-01 | unit + acceptance | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test --tests "dev.kettle.plugin.KReflectTypeAcceptanceTest"` (+ testKt19/testKt20) | ❌ W0 — new methods in Scala3TypeMappingTest.kt | ⬜ pending |
| 78-02-01 | 02 | 2 | KREFLECT-03 | build wiring | `./gradlew :kettle-compiler-plugin:dependencies --configuration kotlinReflectProbe` | ❌ W0 — new Gradle configuration | ⬜ pending |
| 78-02-02 | 02 | 2 | KREFLECT-03 | acceptance | `./gradlew :kettle-compiler-plugin:test :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --tests "dev.kettle.plugin.KReflectRichSurfaceAcceptanceTest"` | ❌ W0 — new file | ⬜ pending |
| 78-02-03 | 02 | 2 | KREFLECT-01/02/03 | phase gate | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test` + testKt19/testKt20 | ✅ | ⬜ pending |

Planner correction: the consumer-metadata-frontend tests live in `kettle-compiler-plugin` (`KReflectTypeAcceptanceTest`), not a new `kettle-testkit` file — `kettle-testkit`'s test classpath has no kctfork, while `kettle-compiler-plugin` already drives the production `DerivedJarAssembler` from a plain kctfork jar (`JvmStaticObjectMemberAcceptanceTest` precedent).

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] New test method in `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` — covers KREFLECT-01's mapper-level contract (existing file, mirrors the existing `isKotlinFunctionType` test shape)
- [ ] New file `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectTypeAcceptanceTest.kt` — covers KREFLECT-01/02 (both paths), mirrors `CallableReferenceAcceptanceTest.kt`'s harness shape (`KettleEmittedClasspath` + a real Scala consumer)
- [ ] (superseded) consumer-metadata-frontend path is covered inside `KReflectTypeAcceptanceTest.kt` in `kettle-compiler-plugin` — see planner correction above
- [ ] New file `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectRichSurfaceAcceptanceTest.kt` — covers KREFLECT-03, one shared compiled Scala object executed twice via `ScalaOracle.invokeObjectMethod` with two different runtime classpaths (with/without `kotlin-reflect.jar`)
- [ ] New Gradle detached configuration (`kotlinReflectProbe`) + wiring in `kettle-compiler-plugin/build.gradle.kts` — resolves the version-matched `org.jetbrains.kotlin:kotlin-reflect:$kettleKotlinVersion` jar (mirroring the existing `okhttpProbe` detached-configuration pattern), required before KREFLECT-03's "present" leg can run — confirmed absent from every default test classpath today via a real `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath` run (only a stale, unmatched transitive `kotlin-reflect:1.6.10` resolves)

*No framework-install gap: JUnit 5 + Gradle Test tasks are already fully wired for every module this phase touches.*

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (real Gradle compiles/tests, no UI, no external account/billing fact to confirm).*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all five MISSING references above
- [ ] No watch-mode flags
- [ ] Feedback latency < ~4 min
- [ ] `nyquist_compliant: true` set in frontmatter once the planner's plans satisfy the above

**Approval:** pending
