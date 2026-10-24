---
phase: 104
slug: html-receiver-constructor-parameter-mismatch-fix
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-24
---

# Phase 104 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle |
| **Config file** | each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no separate test-framework config file |
| **Quick run command** | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataTypeMappingTest*" --rerun` (metadata-path unit fixture) |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:test --tests "*DifferentialEquivalenceTest*" --rerun` then `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --tests "*ConsumerFixtureFactoryTest*" --rerun` |
| **Estimated runtime** | ~30s (unit + differential) + ~3 min (real-jar consumer gate, warm cache) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-metadata-frontend:test --tests "*MetadataTypeMappingTest*" --rerun`
- **After every plan wave:** `./gradlew :kettle-compiler-plugin:test --tests "*DifferentialEquivalenceTest*" --tests "*IrModuleExtractorTest*" --rerun`
  then `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun`
- **Before `/gsd:verify-work`:** Full suite green — `./gradlew :kettle-metadata-frontend:test :kettle-compiler-plugin:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test --continue --rerun`
- **Max feedback latency:** ~180 seconds (one targeted Gradle test task).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 104-01-01 | 01 | 1 | HTMLDSL-06 | unit (metadata path, new star-projected use site) | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataTypeMappingTest*" --rerun` | ❌ Wave 0 (new `Variance.kt` use site + new test method) | ⬜ pending |
| 104-01-02 | 01 | 1 | HTMLDSL-06 | unit (IR path, parity) | `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --rerun` | ❌ Wave 0 (new test method, same fixture use site) | ⬜ pending |
| 104-01-03 | 01 | 1 | HTMLDSL-06 | differential (IR vs metadata parity, already wired) | `./gradlew :kettle-compiler-plugin:test --tests "*DifferentialEquivalenceTest*" --rerun` | ✅ existing suite, exercises the new use site automatically | ⬜ pending |
| 104-02-01 | 02 | 2 | HTMLDSL-06 | integration (real-jar, real Scala caller, RED-first) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` | ❌ Wave 0 (new `consumerFixtures/kotlinx-html-direct-html-receiver-body/`) | ⬜ pending |
| 104-03-01 | 03 | 3 | HTMLDSL-06 | regression (fresh module gate) | `./gradlew :kettle-metadata-frontend:test :kettle-compiler-plugin:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test --continue --rerun` | ✅ existing suites | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Map transcribed from `104-RESEARCH.md`'s own "Phase Requirements → Test Map" on 2026-10-24; the planner
must confirm/correct this against its own real plan/wave structure before `nyquist_compliant: true`.*

---

## Wave 0 Requirements

- [ ] A new star-projected use site in `kettle-testkit/src/coreFixture/kotlin/kettle/core/Variance.kt`
  (e.g. `fun acceptAnyCrate(c: Crate<*>): Int = 1`, mirroring the file's existing `Crate<out T>`/`Sink<in T>`
  idioms) — the single source-level change that unlocks the already-wired `DifferentialEquivalenceTest`
  parity check for free, per the research's own finding.
- [ ] A new unit test method in `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt`
  covering the metadata-path star-projection substitution.
- [ ] A new unit test method in `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt`
  covering the IR-path substitution against the same new fixture use site.
- [ ] A new `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-direct-html-receiver-body/` folder
  (`setup.properties`, real `.scala` source, `expected.check`) exercising a directly-constructed `HTML` reaching
  `body` on a real JVM against the real published `kotlinx-html-jvm:0.12.0` jar. Per `kettle-test-authoring`'s
  "never hand-write `expected.check`" rule, capture the pre-fix RED state first (the measured compile error),
  then the real post-fix value.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit + differential + real-jar consumer-fixture
integration).*

---

## Validation Sign-Off

- [ ] All tasks have an automated verify command or a Wave 0 dependency
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (new fixture use site, new unit tests, new consumer fixture)
- [ ] No watch-mode flags
- [ ] Feedback latency < 240s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending — research-derived, orchestrator-transcribed per `kettle-gsd-phase-workflow`; the
planner must confirm/correct the Per-Task map above against its own real plan structure before this is
marked `nyquist_compliant: true`.
