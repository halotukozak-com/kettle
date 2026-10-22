---
phase: 98
slug: moshi-kotlin-whole-jar-derivation-robustness
status: draft
nyquist_compliant: true
wave_0_complete: false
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
| 98-01-xx | — | 0 | REFLECT-01 | unit | `./gradlew :kettle-consumer:test --tests "*Moshi*"` | ❌ W0 | ⬜ pending |
| 98-01-xx | — | 0 | REFLECT-01 | unit | `./gradlew :kettle-consumer:test --tests "*DerivedJarAssemblerTest*"` (Fixture A, positive) | ❌ W0 | ⬜ pending |
| 98-01-xx | — | 0 | REFLECT-01 | unit | `./gradlew :kettle-consumer:test --tests "*WholeJarSidecarGuard*"` (Fixture B, negative control) | ❌ W0 | ⬜ pending |
| 98-0x-xx | — | — | REFLECT-01 (SC1) | integration | `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun` | ✅ (flip pinned-gap test) | ⬜ pending |
| 98-0x-xx | — | — | REFLECT-01 (SC3) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*MoshiKotlinRealLibraryConsumerProofTest*" --rerun` | ✅ (flip 3 remaining pinned-gap tests) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*(Exact task IDs assigned by gsd-planner; mirrors 98-RESEARCH.md's "Phase Requirements → Test Map" and "Wave 0 Gaps" sections.)*

---

## Wave 0 Requirements

- [ ] New `kettle-testkit` sourceSet (`plainOnlyFixture`) + `Jar` task + consumable configuration, mirroring `dataEnumSealedFixture`'s wiring (`kettle-testkit/build.gradle.kts:114-129`).
- [ ] Matching `detachedJarProbe("plainOnlyFixture")` + system-property wiring in `kettle-consumer/build.gradle.kts` (mirroring lines 46-52, 94-112).
- [ ] The trivial all-plain Kotlin fixture source file itself (one plain, zero-arg-constructible class, no properties/companion/enum/default/operator member).
- [ ] New test(s) in `kettle-consumer/src/test/kotlin/dev/kettle/consumer/`: Fixture A positive case (all-plain jar derives cleanly, zero sidecars, no exception) and Fixture B negative control (a genuinely non-plain `MappedModule` with sidecar deliberately absent still throws the original `IllegalStateException`).
- [ ] A focused assertion that `RuntimeBackingSpec.allFor` summed over moshi-kotlin's own two real extracted+mapped units is exactly `0` (closes research's Open Question 1 with direct evidence).
- [ ] `MoshiKotlinRealLibraryConsumerProofTest.kt`'s 4 existing pinned-gap tests flipped to real value assertions (plan-time edit to an existing file, mirroring Phase 97's precedent for `ExposedCoreRealLibraryConsumerProofTest.kt`), wiring each probe through `ConsumerJarOracle`/`ScalaOracle`.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 900s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-23 (research-derived, orchestrator-transcribed per `kettle-gsd-phase-workflow`)
