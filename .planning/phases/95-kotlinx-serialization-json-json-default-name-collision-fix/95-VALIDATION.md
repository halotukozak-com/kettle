---
phase: 95
slug: kotlinx-serialization-json-json-default-name-collision-fix
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-21
---

# Phase 95 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 via Gradle. Scala consumers compiled by `ScalaOracle`/`ConsumerJarOracle.compileAgainst` (scalac 3.9.0, `-Werror` default) and run with `ConsumerJarOracle.run` |
| **Config file** | None dedicated; `kettle-testkit/build.gradle.kts:954-1098,1320` wires `kotlinxSerializationJsonProbe` → `-Dkettle.kotlinxSerializationJsonJvm.files` |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*CompanionFactoryRelocation*"` (new) / `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --tests "*DefaultForwarderRuntimeBackingTest*"` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun --continue` |
| **Estimated runtime** | Not yet measured end-to-end; individual module runs are fast (mapper/emitter unit tests), the real-library proof test and compiler-plugin acceptance test dominate |

---

## Sampling Rate

- **After every task commit:** the module's quick command (mapper or emitter unit tests). For the real-library proof, the single test class with `--rerun`.
- **After every plan wave:** the full suite command above with `--continue` (never without it — a gate without `--continue` stops at the first pre-existing failure), with `~/.kettle/consumer-cache` cleared before any Gradle-plugin-based run.
- **Before `/gsd:verify-work`:** full suite green (or pre-existing failures attributed to base `820ddc50`/the phase's own start commit), a cache-cleared fresh derivation of `kotlinx-serialization-json-jvm-1.11.0`, `javap -c` showing `Json$.apply` bodies INVOKESTATIC `JsonKt.Json`/`JsonKt.Json$default`, and an end-to-end RED proof by checking out the fix files at `FIX_SHA~1`.
- **Max feedback latency:** full suite run, estimated well under 600s per module batch.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 95-01-01 | 01 | TBD | SERFIX-01 (mapper post-pass) | unit | `./gradlew :kettle-mapper:test --tests "*CompanionFactoryRelocation*"` | ❌ W0 | ⬜ pending |
| 95-01-02 | 01 | TBD | SERFIX-01 (backing) | unit | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --tests "*DefaultForwarderRuntimeBackingTest*"` | ✅ files exist, new cases needed | ⬜ pending |
| 95-01-03 | 01 | TBD | SERFIX-01 (fixture) | compiler-plugin acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*CompanionFactoryRelocationAcceptanceTest*"` | ❌ W0 | ⬜ pending |
| 95-01-04 | 01 | TBD | SERFIX-01 (SC1-SC4, generality, regression) | real-library integration | `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --tests "*KotlinxDatetime*" --tests "*Coroutines*" --tests "*AllLibrariesCollision*" --tests "*DerivedStdlibSelfConsistency*" --rerun` | ✅ files exist | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*(Exact task IDs/plan numbers above are provisional — the planner assigns real ones; this map's requirement/command/file-exists columns are the binding contract.)*

---

## Wave 0 Requirements

- [ ] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CompanionFactoryRelocationTest.kt` (name at the planner's choice) — covers the post-pass contract: enum/no-companion/extension/erasure-collision/empty-facade cases, following `CompanionHandleMappingTest.kt`'s `KModule`-literal style
- [ ] New `DefaultForwarder.hostName` cases in `RuntimeBackingSpecTest.kt` (render→parse round trip) and `DefaultForwarderRuntimeBackingTest.kt` (the `$default` INVOKESTATIC uses `hostName`)
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryRelocationAcceptanceTest.kt`: the synthetic fixture plus enum/no-companion negative controls
- [ ] New SC2, SC3-explicit and `JsonPrimitive` probes in `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`, the tripwire flip, and the dead `JsonKt$package$.Json` forbidden entry replaced with the real facade name (`Json$package$`)

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 600s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
