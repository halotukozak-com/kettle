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

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Kotlin test sources) + real `scalac` 3.9.0 via `ScalaOracle` (in-process `dotty.tools.dotc.Driver`) |
| **Config file** | `kettle-testkit/build.gradle.kts` (existing `kotlinxHtmlProbe` configuration, `ScalaOracle` wiring already present — no new Gradle wiring needed) |
| **Quick run command** | `./gradlew :kettle-model:test --tests "*KotlinDeclsTest*"` (HTMLDSL-02 unit level); `./gradlew :kettle-mapper:test --tests "*KotlinToScala3MapperTest*"` (HTMLDSL-01 unit level) |
| **Full suite command** | `./gradlew :kettle-testkit:test --tests "*KotlinxHtml*"` (whole-fixture + consumer-proof gate, single Scala leg per `kettle-test-authoring`) |
| **Estimated runtime** | ~2-4 minutes (single-leg matrix, targeted filter) |

---

## Sampling Rate

- **After every task commit:** Run the relevant filtered `--tests` command for whichever requirement the task touches (see Per-Task map below).
- **After every plan wave:** Run `./gradlew :kettle-testkit:test --tests "*KotlinxHtml*"` (full fixture family + whole-jar gate).
- **Before `/gsd:verify-work`:** Full suite must be green, including the unchanged `FIDELITY-01` guard fixture staying red-as-expected.
- **Max feedback latency:** ~240 seconds (one targeted Gradle test task).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 102-01-xx | 01 | 1 | HTMLDSL-02 | unit | `./gradlew :kettle-model:test --tests "*KotlinDeclsTest*"` | ✅ file exists; add one new assertion beside the existing dot-sanitization test | ⬜ pending |
| 102-01-xx | 01 | 1 | HTMLDSL-02 | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" -Dkettle.fixture.filter=kotlinx-html-string-overload-runtime-gap` | ✅ exists as a pinned-failure fixture (`expect=runtime-error`); flip to `expect=success` + real value assertion | ⬜ pending |
| 102-02-xx | 02 | 2 | HTMLDSL-01 | unit | new test in `kettle-mapper/src/test/kotlin/dev/kettle/mapper/` mirroring `relocateCompanionNamedFactories`'s own existing test coverage shape | ❌ Wave 0 — new test file/method needed | ⬜ pending |
| 102-02-xx | 02 | 2 | HTMLDSL-01 | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" -Dkettle.fixture.filter=kotlinx-html-nested-body-toplevel-collision` | ✅ exists as a pinned-failure fixture (`kotlinx-html-nested-body-toplevel-collision`); flip to a real value assertion | ⬜ pending |
| 102-02-xx | 02 | 2 | HTMLDSL-01 | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" -Dkettle.fixture.filter=kotlinx-html-div-toplevel-collision` | ✅ exists as a pinned-failure fixture; flip to value assertion | ⬜ pending |
| 102-03-xx | 03 (closing) | 3 | HTMLDSL-01+02 | integration (whole-fixture) | `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*"` | ✅ exists; its `gapped` list (currently `html, body, div, p, htmlObject, htmlVar`) must be re-split once `body`/`div`/`p` clear their own gap while `html` stays gapped for `FIDELITY-01` | ⬜ pending |
| 102-03-xx | 03 (closing) | 3 | FIDELITY-01 regression guard | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" -Dkettle.fixture.filter=kotlinx-html-block-overload-gap` | ✅ exists (`expect=compile-error`, pinned on `"Required: String"`) — must stay red-as-expected, unmodified | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A new unit test file/method for the cross-file merge pass itself, in
  `kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt` (confirm exact existing file
  name before creating a new one — grep for `relocateCompanionNamedFactories` tests first, since the new
  pass's tests belong beside them).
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
