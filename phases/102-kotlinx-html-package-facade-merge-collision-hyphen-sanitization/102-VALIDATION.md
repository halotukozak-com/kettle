---
phase: 102
slug: kotlinx-html-package-facade-merge-collision-hyphen-sanitization
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-23
---

# Phase 102 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

> 2026-10-23 planning correction (measured): `ConsumerFixtureFactoryTest` has no per-fixture filter --
> `-Dkettle.fixture.filter` does not exist, and Gradle `--tests` cannot select a single `@TestFactory`
> DynamicTest. Run the whole factory (89 fixtures, measured 135.6 s on HEAD 269b0c0d, all green) and read the
> one fixture's verdict from `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml`.

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Kotlin test sources) + real `scalac` 3.9.0 via `ScalaOracle` (in-process `dotty.tools.dotc.Driver`) |
| **Config file** | `kettle-testkit/build.gradle.kts` (existing `kotlinxHtmlProbe` configuration, `ScalaOracle` wiring already present — no new Gradle wiring needed) |
| **Quick run command** | `./gradlew :kettle-model:test --tests "*KotlinDeclsTest*" --rerun` (HTMLDSL-02 unit); `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` (HTMLDSL-01 unit) |
| **Full suite command** | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` then `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` (single Scala leg) |
| **Estimated runtime** | ~2.5 min (fixture factory) + ~15 s (proof test, warm) |

---

## Sampling Rate

- **After every task commit:** Run the relevant command from the Per-Task map below.
- **After every plan wave:** Clear `~/.kettle/consumer-cache`, then run both full-suite commands above.
- **Before `/gsd:verify-work`:** 102-04's fresh, cache-cleared 7-module gate must read `PHASE102-GATE: PASS`, including the unchanged `FIDELITY-01` guard fixture staying red-as-expected.
- **Max feedback latency:** ~180 seconds (one targeted Gradle test task).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 102-01-01 | 01 | 1 | HTMLDSL-02 | unit (RED-first) | `./gradlew :kettle-model:test --tests "*KotlinDeclsTest*" --rerun` | ✅ file exists; new hyphen test method | ⬜ pending |
| 102-01-02 | 01 | 1 | HTMLDSL-02 | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` (fixture `kotlinx-html-hyphenated-facade-string-overload`, renamed from `kotlinx-html-string-overload-runtime-gap`) | ✅ exists as runtime-error tripwire; flip to measured result | ⬜ pending |
| 102-02-01 | 02 | 1 | HTMLDSL-01 | unit (RED-first) | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` | ❌ Wave 0 — new `CrossFileToplevelMergeTest.kt` (sibling of `CompanionFactoryRelocationTest.kt`) | ⬜ pending |
| 102-02-02 | 02 | 1 | HTMLDSL-01 | unit | `./gradlew :kettle-mapper:test --rerun` | ✅ | ⬜ pending |
| 102-02-03 | 02 | 1 | HTMLDSL-01 | regression (downstream modules) | `./gradlew :kettle-tasty-emitter:test --rerun --continue` (+ `:kettle-compiler-plugin:test`, `:kettle-consumer:test`) | ✅ | ⬜ pending |
| 102-03-01 | 03 | 2 | HTMLDSL-01 | integration (consumer fixtures) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` (fixtures `kotlinx-html-nested-body-toplevel-collision`, `kotlinx-html-div-toplevel-collision`, new `kotlinx-html-nested-chain-generic-body-root`, conditional `kotlinx-html-html-receiver-body` / `kotlinx-html-generic-receiver-omitted-default-gap`) | ✅ / ❌ new folders | ⬜ pending |
| 102-03-02 | 03 | 2 | HTMLDSL-01 | regression (cross-library) | `./gradlew :kettle-testkit:test --rerun --continue` | ✅ | ⬜ pending |
| 102-04-01 | 04 | 3 | HTMLDSL-01+02, FIDELITY-01 guard | integration (whole-jar gate) | `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` | ✅ exists; new co-location/sanitization/FIDELITY-01-count method | ⬜ pending |
| 102-04-02 | 04 | 3 | HTMLDSL-01+02 | phase gate | 7 modules, one `--rerun --continue` each, after consumer-cache clear | ✅ | ⬜ pending |
| 102-04-03 | 04 | 3 | HTMLDSL-01+02 | bookkeeping | `grep -n "^PHASE102-GATE: PASS" 102-GATE-EVIDENCE.md` | ❌ written by 102-04-02 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

FIDELITY-01 regression guard (`kotlinx-html-block-overload-gap`, `expect=compile-error`, pinned on `Required: String`) is checked in 102-03-01 and 102-04-01/02: folder diff empty since the pre-phase base, testcase passing.

---

## Wave 0 Requirements

- [ ] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` — created RED-first by 102-02 Task 1 (no existing merge-pass test; `CompanionFactoryRelocationTest.kt` is the sibling it mirrors).
- No new framework/config install needed — `ScalaOracle`, `ConsumerFixtureFactoryTest`, and the
  `kotlinxHtmlProbe` Gradle configuration already exist and already resolve the real `0.12.0` jar.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit + real-jar consumer-fixture integration).*

---

## Validation Sign-Off

- [ ] All tasks have an automated verify command or a Wave 0 dependency
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers the one MISSING reference (new `kettle-mapper` merge-pass unit test)
- [ ] No watch-mode flags
- [ ] Feedback latency < 240s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
