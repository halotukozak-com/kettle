---
phase: 78
slug: kfunctionn-type-mapping-fix-reflect-fallthrough-confirmation
status: draft
nyquist_compliant: false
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
| 78-0x-xx | TBD | 1+ | KREFLECT-01 | unit | `./gradlew :kettle-mapper:test --tests "Scala3TypeMappingTest"` | ❌ W0 — new test method in existing file | ⬜ pending |
| 78-0x-xx | TBD | 1+ | KREFLECT-01 | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "KReflectFunctionTypeAcceptanceTest"` | ❌ W0 — new file | ⬜ pending |
| 78-0x-xx | TBD | 1+ | KREFLECT-01 | acceptance | `./gradlew :kettle-testkit:test --tests "KReflectConsumerAcceptanceTest"` | ❌ W0 — new file (consumer-metadata-frontend path) | ⬜ pending |
| 78-0x-xx | TBD | 1+ | KREFLECT-02 | acceptance | same two acceptance files above, additional test methods | ❌ W0 — extends the two new files | ⬜ pending |
| 78-0x-xx | TBD | 1+ | KREFLECT-03 | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "KReflectRichSurfaceAcceptanceTest"` | ❌ W0 — new file + new Gradle wiring | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] New test method in `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` — covers KREFLECT-01's mapper-level contract (existing file, mirrors the existing `isKotlinFunctionType` test shape)
- [ ] New file `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectFunctionTypeAcceptanceTest.kt` — covers KREFLECT-01/02 (compiler-plugin path), mirrors `CallableReferenceAcceptanceTest.kt`'s harness shape (`KettleEmittedClasspath` + a real Scala consumer)
- [ ] New file `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KReflectConsumerAcceptanceTest.kt` — covers KREFLECT-01/02 (consumer-metadata-frontend path), uses `DerivedJarAssembler` + `ConsumerJarOracle` since `kettle-consumer` cannot depend on `kettle-testkit`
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
