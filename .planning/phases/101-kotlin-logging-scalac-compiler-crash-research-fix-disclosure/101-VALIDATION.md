---
phase: 101
slug: kotlin-logging-scalac-compiler-crash-research-fix-disclosure
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-23
---

# Phase 101 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 via Gradle; a new local `mutableObjectFixture` Gradle source set in `kettle-tasty-emitter` (mirrors `kettle-metadata-frontend`'s `collectionSupertypeFixture`/Phase 99 precedent — a local per-module fixture, NOT a reuse of any frozen `kettle-testkit` fixture), derived through the REAL production `dev.kettle.consumer.DerivedJarAssembler.assemble` entry point; `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution for both the new fixture's round trip and the real `kotlin-logging-jvm:8.0.4` proof |
| **Config file** | None dedicated for the fix itself. One new local Gradle source set in `kettle-tasty-emitter/build.gradle.kts` (`mutableObjectFixture`: SourceSet + Jar task + `-Dkettle.mutableObjectFixture.jar=` system property on `tasks.test`), plus one new `testImplementation(project(":kettle-consumer"))` dependency (not previously present in this module — needed for the real `DerivedJarAssembler` entry point) |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "*MutableObject*" --tests "*MutablePropertyGroundTruthTest*" --rerun` (fixture + fix + ground-truth control) / `./gradlew :kettle-testkit:test --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun` (real-jar proof flip) |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick commands: well under 5 minutes each (no new real-library classpath resolution needed for the new fixture; `kotlin-logging-jvm`'s own classpath has been resolved/wired since the library was first exercised). Full suite: comparable to Phase 99/100's measured baseline — this fix touches `kettle-tasty-emitter`'s pickler AND runtime-backing layers (both consumed by EVERY downstream real-library derivation), so the full-suite gate is a load-bearing safety net; any OTHER real-library proof test whose library exposes a mutable object/module/companion `var` could change behavior and must be disclosed, not silently absorbed. |

---

## Sampling Rate

- **After every task commit:** the quick run command for the layer the task touches.
- **After every plan wave:** both quick commands, plus `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpec*" --tests "*ModuleFacadeRuntimeBacking*" --tests "*ObjectShapeAcceptanceTest*" --tests "*OperatorAliasRuntimeBackingSpecTest*" --tests "*ValueClassRuntimeBackingSpecTest*" --tests "*DirectBoxBridgeRuntimeBackingSpecTest*"` (confirm every existing object-shape/runtime-backing round-trip in the module is genuinely unaffected for every non-mutable-var case).
- **Before `/gsd:verify-work`:** full suite (fresh, `~/.kettle/consumer-cache` cleared) must be green.
- **Max feedback latency:** ~900 seconds (full suite).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 101-01-xx | — | 1 | LOGCRASH-01 (SC1, genericity) | unit/round-trip | `./gradlew :kettle-tasty-emitter:test --tests "*MutableObjectRuntimeBackingTest*"` | ❌ W0 | ⬜ pending |
| 101-01-xx | — | 1 | LOGCRASH-01 (real-scalac ground truth, object-body `var`) | unit | `./gradlew :kettle-tasty-emitter:test --tests "*MutablePropertyGroundTruthTest*"` | ❌ W0 (new permanent assertion) | ⬜ pending |
| 101-02-xx | — | 2 | LOGCRASH-01 (SC2/SC3, the fix, both locations together) | unit/round-trip | `./gradlew :kettle-tasty-emitter:test --tests "*MutableObjectRuntimeBackingTest*"` (flipped to GREEN) | ✅ (flip 101-01's own test) | ⬜ pending |
| 101-03-xx | — | 3 | LOGCRASH-01 (SC3, real-library proof) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun` | ✅ (flip existing `SetterGapProbe`) | ⬜ pending |
| 101-04-xx | — | 4 | LOGCRASH-01 (close, gate + disclosure) | gate evidence | full suite command above | N/A | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*(Exact task IDs assigned by gsd-planner; mirrors 101-RESEARCH.md's "Phase Requirements → Test Map" and "Wave 0 Gaps".)*

---

## Wave 0 Requirements

- [ ] New local `mutableObjectFixture` Gradle source set in `kettle-tasty-emitter/build.gradle.kts` (SourceSet/Jar task/system-property wiring, mirroring `collectionSupertypeFixture`'s exact Phase 99 precedent), plus a new `testImplementation(project(":kettle-consumer"))` dependency (not previously present in this module).
- [ ] New fixture source (`kettle.mutableobj.MutableObjectFixture` — every member mutable; `MixedMutableAndImmutableObjectFixture` — one mutable, one immutable member on the SAME object) — exact recipe confirmed by research (compiled + derived this session).
- [ ] New round-trip test file (`MutableObjectRuntimeBackingTest.kt`) asserting: the read path already round-trips pre-fix (unaffected); assigning either fixture's own mutable member crashes `scalac` with the exact `undeclared phase getters` assertion, pre-fix (RED, generalized beyond `KotlinLoggingConfiguration`).
- [ ] A permanent object-body-`var` ground-truth assertion added to `MutablePropertyGroundTruthTest.kt` (this phase's own research temporary probe, reverted out at the end of that session — re-added here for real, already proven to pass against genuine scalac output).
- [ ] `KotlinLoggingRealLibraryConsumerProofTest.kt`'s existing `SetterGapProbe` (lines ~228-275) flipped from an `assertThrows` tripwire to a real value assertion (plan-time edit to an existing file, mirroring Phases 95/97/98/99/100's precedent).
- [ ] `docs/FEATURE_PARITY.md`'s existing kotlin-logging Known-gap bullet (lines ~418-430) closed, moving the construct past-tense into the "Engine fidelity and interop fixes" table.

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
