---
phase: 100
slug: koin-core-static-only-object-runtime-backing-forwarder
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-23
---

# Phase 100 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 via Gradle; direct JVM-side assertions for `kettle-metadata-frontend`'s own unit-level regression fixture (mirrors `CollectionSupertypeClassifierExtractionTest.kt`'s exact pattern); `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution for the koin-core real-library proof |
| **Config file** | None dedicated for the fix itself. One new local Gradle source set in `kettle-metadata-frontend/build.gradle.kts` (`staticOnlyObjectFixture`), mirroring `collectionSupertypeFixture`'s exact Phase 99 wiring — NOT a reuse of any `kettle-testkit` fixture |
| **Quick run command** | `./gradlew :kettle-metadata-frontend:test --tests "*StaticOnlyObject*" --rerun` (fix + unit fixture) / `./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun` (real-jar proof flip) |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick commands: well under 5 minutes each. Full suite: comparable to Phase 99's measured baseline. |

---

## Sampling Rate

- **After every task commit:** the quick run command for the layer the task touches.
- **After every plan wave:** both quick commands, plus `./gradlew :kettle-tasty-emitter:test --tests "*ModuleFacadeRuntimeBacking*" --tests "*RuntimeBackingSpec*"` (confirm the emitter module is genuinely untouched — this phase should produce a zero-diff under `kettle-tasty-emitter/src/main`).
- **Before `/gsd:verify-work`:** full suite (fresh, `~/.kettle/consumer-cache` cleared) must be green.
- **Max feedback latency:** ~900 seconds (full suite).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 100-01-xx | — | 0 | DI-01 (SC2) | unit | `./gradlew :kettle-metadata-frontend:test --tests "*StaticOnlyObject*"` (generality + per-member granularity) | ❌ W0 | ⬜ pending |
| 100-01-xx | — | 0 | DI-01 (SC3, companion stability control) | unit | same command | ❌ W0 | ⬜ pending |
| 100-0x-xx | — | — | DI-01 (SC1) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun` | ✅ (flip existing gap test) | ⬜ pending |
| 100-0x-xx | — | — | DI-01 (SC3, real-library negative control) | real-library consumer proof | same command (file's other 3 tests must stay green) | ✅ | ⬜ pending |
| 100-0x-xx | — | — | DI-01 (SC4, both legs) | real-library consumer proof | same command (single leg currently, 3.9.0==3.9.0) | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*(Exact task IDs assigned by gsd-planner; mirrors 100-RESEARCH.md's "Phase Requirements → Test Map" and "Wave 0 Gaps".)*

---

## Wave 0 Requirements

- [ ] New local `staticOnlyObjectFixture` Gradle source set in `kettle-metadata-frontend/build.gradle.kts` (SourceSet/Jar task/system-property wiring, mirroring `collectionSupertypeFixture`'s exact Phase 99 precedent).
- [ ] New fixture source (`kettle.staticonly.StaticOnlyObject`, `MixedStaticAndInstanceObject`, plus a companion stability control) — exact recipe confirmed by research (compiled + `javap`-ed this session).
- [ ] New unit test file (e.g. `StaticOnlyObjectExtractionTest.kt`) asserting: `StaticOnlyObject`'s members have `hasDispatchableTwin == false`; `MixedStaticAndInstanceObject.staticOnly` is `false` while `.ordinary` stays `true`; a companion's own `@JvmStatic fun` member stays `hasDispatchableTwin == true`.
- [ ] `KoinCoreRealLibraryConsumerProofTest.kt`'s existing dedicated gap test (lines ~166-211) flipped from a `NoSuchMethodError` tripwire to a real value assertion (plan-time edit to an existing file, mirroring Phases 95/97/98/99's precedent).
- [ ] `docs/FEATURE_PARITY.md`'s koin-core `KoinJavaComponent` Known-gap bullet (~lines 463-477) closed, while PRESERVING the separate, still-open seven-reified-refusals bullet immediately above it (out of this phase's scope).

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
