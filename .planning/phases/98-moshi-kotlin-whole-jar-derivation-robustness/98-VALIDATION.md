---
phase: 98
slug: moshi-kotlin-whole-jar-derivation-robustness
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-23
---

# Phase 98 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 via Gradle; direct JVM-side assertions for `kettle-consumer`'s own guard/fixture tests (no scalac needed there); `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution for the moshi-kotlin real-library proof |
| **Config file** | None dedicated; fixture wiring lives in `kettle-testkit/build.gradle.kts` (new `plainOnlyFixture` sourceSet, mirroring `dataEnumSealedFixture` at lines 114-129) and `kettle-consumer/build.gradle.kts` (new `detachedJarProbe("plainOnlyFixture")`, mirroring lines 46-52, 94-112); `moshiKotlinProbe` configuration already exists at `kettle-testkit/build.gradle.kts:1101,1322` |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun` / `./gradlew :kettle-consumer:test --tests "*DerivedJarAssemblerTest*" --tests "*WholeJarSidecarGuard*" --rerun` / `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun` |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick commands: well under 5 minutes each. Full suite: comparable to Phase 97's measured ~15 minutes. |

---

## Sampling Rate

- **After every task commit:** the quick run command for the layer the task touches.
- **After every plan wave:** all three quick commands together.
- **Before `/gsd:verify-work`:** full suite (fresh, `~/.kettle/consumer-cache` cleared) must be green.
- **Max feedback latency:** ~900 seconds (full suite).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 98-01 Task 1 | 98-01 | 0 | REFLECT-01 | unit | `./gradlew :kettle-consumer:test --tests "*DerivedJarAssemblerTest*"` (Fixture A, positive, RED-first) | ✅ | ✅ green |
| 98-01 Task 2 | 98-01 | 0 | REFLECT-01 | unit | `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*"` (measurement: `RuntimeBackingSpec.allFor` == 0) | ✅ | ✅ green |
| 98-02 Task 1/2 | 98-02 | — | REFLECT-01 | unit | `./gradlew :kettle-consumer:test --tests "*DerivedJarAssemblerTest*" --tests "*WholeJarSidecarGuard*"` (the fix + Fixture B negative control) | ✅ | ✅ green |
| 98-03 Task 1/2 (SC1) | 98-03 | — | REFLECT-01 (SC1) | integration | `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun` | ✅ (flipped pinned-gap test) | ✅ green |
| 98-03 Task 1/2 (SC3) | 98-03 | — | REFLECT-01 (SC3) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun` | ✅ (flipped 3 remaining pinned-gap tests) | ✅ green |
| 98-04 Task 1 (gate) | 98-04 | — | REFLECT-01 | full-suite gate | fresh cache-cleared 7-module run, see `98-GATE-EVIDENCE.md` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*(Exact task IDs assigned by gsd-planner; mirrors 98-RESEARCH.md's "Phase Requirements → Test Map" and "Wave 0 Gaps" sections.)*

---

## Wave 0 Requirements

- [x] New `kettle-testkit` sourceSet (`plainOnlyFixture`) + `Jar` task + consumable configuration, mirroring `dataEnumSealedFixture`'s wiring (`kettle-testkit/build.gradle.kts:114-129`). (98-01)
- [x] Matching `detachedJarProbe("plainOnlyFixture")` + system-property wiring in `kettle-consumer/build.gradle.kts` (mirroring lines 46-52, 94-112). (98-01)
- [x] The trivial all-plain Kotlin fixture source file itself (one plain, zero-arg-constructible class, no properties/companion/enum/default/operator member). (98-01, `kettle-testkit/src/plainOnlyFixture/kotlin/kettle/plainonly/Thing.kt`)
- [x] New test(s) in `kettle-consumer/src/test/kotlin/dev/kettle/consumer/`: Fixture A positive case (all-plain jar derives cleanly, zero sidecars, no exception) and Fixture B negative control (a genuinely non-plain `MappedModule` with sidecar deliberately absent still throws the original `IllegalStateException`). (98-01 Fixture A RED-first, 98-02 GREEN + `WholeJarSidecarGuardTest.kt` Fixture B)
- [x] A focused assertion that `RuntimeBackingSpec.allFor` summed over moshi-kotlin's own two real extracted+mapped units is exactly `0` (closes research's Open Question 1 with direct evidence). (98-01, `MOSHI-KOTLIN-EXPECTED-SIDECAR-COUNT: 0`)
- [x] `MoshiKotlinRealLibraryConsumerProofTest.kt`'s 4 existing pinned-gap tests flipped to real value assertions (plan-time edit to an existing file, mirroring Phase 97's precedent for `ExposedCoreRealLibraryConsumerProofTest.kt`), wiring each probe through `ConsumerJarOracle`/`ScalaOracle`. (98-03)

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 900s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-23 (research-derived, orchestrator-transcribed per `kettle-gsd-phase-workflow`); phase closed 2026-10-23 on `PHASE98-GATE: PASS` (`98-GATE-EVIDENCE.md`)
