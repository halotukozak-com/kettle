---
phase: 103
slug: generic-receiver-default-bridge-erasure-fix
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-24
---

# Phase 103 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle |
| **Config file** | each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no separate test-framework config file |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun` (unit-level RED/GREEN fixture) |
| **Full suite command** | `./gradlew :kettle-tasty-emitter:test --rerun` then `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` (real-jar gate) |
| **Estimated runtime** | ~90s (unit) + ~3 min (real-jar gate, warm cache) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun`
- **After every plan wave:** Clear `~/.kettle/consumer-cache`, then
  `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --tests "*ConsumerFixtureFactoryTest*" --rerun`
- **Before `/gsd:verify-work`:** Full suite green — `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-testkit:test --continue --rerun`
- **Max feedback latency:** ~180 seconds (one targeted Gradle test task).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 103-01-01 | 01 | 1 | HTMLDSL-03 | unit (RED-first) | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun` | ❌ Wave 0 (new test method) | ⬜ pending |
| 103-01-02 | 01 | 1 | HTMLDSL-03 | integration (real-jar gate) | `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` | ✅ existing file, `gapped` list needs updating | ⬜ pending |
| 103-01-03 | 01 | 1 | HTMLDSL-03 | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` | ❌ Wave 0 (new/updated fixture folder) | ⬜ pending |
| 103-01-04 | 01 | 1 | HTMLDSL-03 | regression | `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-testkit:test --continue --rerun` | ✅ existing suites | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Exact task/plan/wave numbering above is a placeholder pending the planner's own breakdown — the planner
must confirm or correct this map against the real plan structure it creates.*

---

## Wave 0 Requirements

- [ ] A new unit test method in `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt`
  (mirroring the existing "a top-level function's trailing-default overload gets a MODULE_FACADE
  defaultForwarders entry" idiom at line 1048, but with a BOUNDED generic receiver) — covers HTMLDSL-03's
  own RED-first unit-level proof.
- [ ] A new or updated `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-*` folder calling
  one of the 6 tag-builder functions while omitting its defaulted trailing parameter, asserting a real
  measured value — covers Success Criterion 3's real-Scala-caller proof. Per `kettle-test-authoring`'s own
  "never hand-write `expected.check`" rule, run once with a `PLACEHOLDER` first and copy the real `actual:`
  text.
- [ ] `KotlinxHtmlRealLibraryConsumerProofTest.kt`'s own `gapped`/`clean` split needs an edit once the fix
  lands — not a new file.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit + real-jar consumer-fixture integration).*

---

## Validation Sign-Off

- [ ] All tasks have an automated verify command or a Wave 0 dependency
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (new unit test method, new/updated consumer fixture)
- [ ] No watch-mode flags
- [ ] Feedback latency < 240s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending — research-derived, orchestrator-transcribed per `kettle-gsd-phase-workflow`; the
planner must confirm/correct the Per-Task map above against its own real plan structure before this is
marked `nyquist_compliant: true`.
