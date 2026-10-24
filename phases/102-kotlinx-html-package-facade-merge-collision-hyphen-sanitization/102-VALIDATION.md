---
phase: 102
slug: kotlinx-html-package-facade-merge-collision-hyphen-sanitization
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| 102-01-01 | 01 | 1 | HTMLDSL-02 | unit (RED-first) | `./gradlew :kettle-model:test --tests "*KotlinDeclsTest*" --rerun` | ✅ file exists; new hyphen test method | ✅ green |
| 102-01-02 | 01 | 1 | HTMLDSL-02 | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` (fixture `kotlinx-html-hyphenated-facade-string-overload`, renamed from `kotlinx-html-string-overload-runtime-gap`) | ✅ flipped to measured result `<html xmlns="en">wrapper</html>` | ✅ green |
| 102-02-01 | 02 | 1 | HTMLDSL-01 | unit (RED-first) | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` | ✅ new `CrossFileToplevelMergeTest.kt`, 10/10 | ✅ green |
| 102-02-02 | 02 | 1 | HTMLDSL-01 | unit | `./gradlew :kettle-mapper:test --rerun` | ✅ 415/415 | ✅ green |
| 102-02-03 | 02 | 1 | HTMLDSL-01 | regression (downstream modules) | `./gradlew :kettle-tasty-emitter:test --rerun --continue` (+ `:kettle-compiler-plugin:test`, `:kettle-consumer:test`) | ✅ | ✅ green, residual: `ArrowModuleCompileSmokeTest`'s ratchet-staleness finding (see Scope Decisions) |
| 102-03-01 | 03 | 2 | HTMLDSL-01 | integration (consumer fixtures) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` (fixtures `kotlinx-html-nested-body-toplevel-collision`, `kotlinx-html-div-toplevel-collision`, new `kotlinx-html-nested-chain-generic-body-root`, `kotlinx-html-generic-receiver-omitted-default-gap`) | ✅ new folders committed | ✅ green, residual: `nested-body-toplevel-collision` re-pinned on the curried-call-shape mechanism (see Scope Decisions); candidate `kotlinx-html-html-receiver-body` explored and dropped |
| 102-03-02 | 03 | 2 | HTMLDSL-01 | regression (cross-library) | `./gradlew :kettle-testkit:test --rerun --continue` | ✅ 356/357 (+1 after 102-04's own Task 1) | ✅ green, residual: kotlinx-datetime's `UtcOffset` open question (see Scope Decisions) |
| 102-04-01 | 04 | 3 | HTMLDSL-01+02, FIDELITY-01 guard | integration (whole-jar gate) | `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` | ✅ new co-location/sanitization/FIDELITY-01-count method | ✅ green, `2/2` |
| 102-04-02 | 04 | 3 | HTMLDSL-01+02 | phase gate | 7 modules, one `--rerun --continue` each, after consumer-cache clear | ✅ `102-GATE-EVIDENCE.md` | ✅ `PHASE102-GATE: PASS` (6/7 modules fully green; `kettle-compiler-plugin` carries one disclosed, already-attributed, non-regressive ratchet-staleness failure) |
| 102-04-03 | 04 | 3 | HTMLDSL-01+02 | bookkeeping | `grep -n "^PHASE102-GATE: PASS" 102-GATE-EVIDENCE.md` | ✅ written by 102-04-02 | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

FIDELITY-01 regression guard (`kotlinx-html-block-overload-gap`, `expect=compile-error`, pinned on `Required: String`) is checked in 102-03-01 and 102-04-01/02: folder diff empty since the pre-phase base, testcase passing.

---

## Scope Decisions

Mirrors `102-GATE-EVIDENCE.md`'s own five Scope Decision sections, written at phase close against measured
evidence:

- **Generic-receiver default bridges.** `html`/`body`/`div`/`p`/`htmlObject`/`htmlVar` each still carry
  exactly 2 `$default` skip entries -- the generic receiver's own type parameter is erased to `Object`
  instead of its `TagConsumer` bound when the `$default` descriptor is computed, a mechanism separate from
  the cross-file toplevel merge this phase fixed. Measured, not fixed here -- a candidate for a later phase.
- **`html` block overload (FIDELITY-01), and the curried-call-shape mechanism that generalizes it.** `html`'s
  own leading-defaulted-parameter overload collision stays untouched and still red. A second, independent
  mechanism (Kettle derives a default-argument function's defaulted trailing parameters as flat-arity
  overloads sharing ONE combined argument list, never two curried lists) blocks the library's own canonical
  curried call shape for every duplicated tag name, not only `html`; the single-combined-argument-list shape
  resolves correctly instead. Not fixed here -- a candidate for the same later phase as above.
- **Property/function name splits and type aliases.** A name colliding between a top-level property and a
  top-level function across files is still refused, not merged -- Scala cannot hold both a `val` and a `def`
  of one name in one object.
- **Sanitization limited to `-` and `.`.** `KFileDecl.facadeBaseName` sanitizes exactly the two characters
  kotlinc itself is measured to sanitize -- no other character class was measured or touched.
- **Co-located names in other libraries.** Arrow's `Either`/`Result`/`Ior` `flatMap` is co-located into
  `EitherKt$package$` and exercised by `ArrowConsumerProofTest`. kotlinx-datetime's `UtcOffset` and
  `ktor-client-core`'s `HttpClient` stay genuinely unmeasured by this phase, not silently assumed either way
  -- no live test calls the `UtcOffset`-producing site, and no derived `$package$` class currently exposes a
  callable `UtcOffset(...)` factory at all. A new, unrelated finding (reaching `body` via a
  directly-constructed `HTML` receiver, blocked by an unrelated derived-constructor parameter-type mismatch)
  was explored and disclosed, never fixed, never pinned as a tripwire.

---

## Wave 0 Requirements

- [x] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` — created RED-first by 102-02 Task 1 (no existing merge-pass test; `CompanionFactoryRelocationTest.kt` is the sibling it mirrors).
- No new framework/config install needed — `ScalaOracle`, `ConsumerFixtureFactoryTest`, and the
  `kotlinxHtmlProbe` Gradle configuration already exist and already resolve the real `0.12.0` jar.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit + real-jar consumer-fixture integration).*

---

## Validation Sign-Off

- [x] All tasks have an automated verify command or a Wave 0 dependency
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers the one MISSING reference (new `kettle-mapper` merge-pass unit test)
- [x] No watch-mode flags
- [x] Feedback latency < 240s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-23 (research-derived, orchestrator-transcribed per `kettle-gsd-phase-workflow`); closed 2026-10-24 (`102-GATE-EVIDENCE.md`: `PHASE102-GATE: PASS`)
