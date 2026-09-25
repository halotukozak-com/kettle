---
phase: 50
slug: kettle-runtime-real-type-bindings-future-adapter
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-24
---

# Phase 50 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 Jupiter 5.14.4 (`libs.junit.jupiter`, already pinned project-wide) |
| **Config file** | none dedicated — `tasks.test { useJUnitPlatform() }` in the new `kettle-runtime/build.gradle.kts` (mirrors every other module's own `build.gradle.kts` `tasks.test` block) |
| **Quick run command** | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.*"` |
| **Full suite command** | `./gradlew :kettle-runtime:test` |
| **Estimated runtime** | ~30-60 seconds (quick and full — new, small module) |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.*"`
- **After every plan wave:** Run `./gradlew :kettle-runtime:test` (full module suite)
- **Before `/gsd:verify-work`:** Full module suite green, plus a clean `./gradlew :kettle-runtime:build` proof (SC1)
- **Max feedback latency:** 60 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 50-01-T1 (Wave 0 spike) | 50-01 | 1 | SUSPEND-06 (SC1 precondition) | build smoke-test | `./gradlew :kettle-runtime:test --rerun-tasks` (both legs) against `Ping.scala` + `PingTest.kt`, CC store/reuse | ❌ W0 | ⬜ pending |
| 50-01-T2 | 50-01 | 1 | SUSPEND-06 (SC1) | build + dependency guard | `./gradlew :kettle-runtime:checkRuntimePurity` (scans the 4 module classpaths for kotlinx-coroutines + project deps; falsified twice) | ❌ W0 | ⬜ pending |
| 50-02-T1/T2 | 50-02 | 2 | SUSPEND-06 (SC2) | unit | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.CoroutineSuspendedIdentityTest"` | ❌ W0 | ⬜ pending |
| 50-03-T1/T2 | 50-03 | 3 | SUSPEND-07 (SC3) | unit (real-bytecode-backed) | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.FutureContinuationOutcomesTest"` | ❌ W0 | ⬜ pending |
| 50-03-T1/T2 | 50-03 | 3 | SUSPEND-07 (SC4) | unit | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.DoubleResumeWithTest"` | ❌ W0 | ⬜ pending |
| 50-04-T1..T3 | 50-04 | 4 | SUSPEND-06/07 (phase gate) | clean build + agreement checks | `./gradlew :kettle-runtime:clean :kettle-runtime:build --rerun-tasks` (both legs) + `./gradlew check --dry-run` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Fixtures are ordinary `src/test/kotlin` sources compiled by the module's pinned kotlinc, not kctfork strings:
kctfork/kotlin-compiler put kotlinx-coroutines on testRuntimeClasspath, which SC1 forbids.*

---

## Wave 0 Requirements

- [ ] `kettle-runtime/build.gradle.kts` — does not exist yet; the smoke-build spike (RESEARCH.md Open
  Questions 1 and 2 — does the Gradle 8.13+ `scala { scalaVersion = ... }` incubating property work cleanly
  in this repo's exact Gradle 9.6.1 + configuration-cache + co-applied-Kotlin-plugin setup) is the first
  real exercise of this file, using a one-file `object Ping { def pong(): String = "pong" }` plus a trivial
  Kotlin JUnit5 test calling it, BEFORE any real `Continuation`/`CoroutineSuspended`/`FutureContinuation`
  source is written. If the spike fails, fall back to `ScalaOracle`'s proven reflective-`dotc.Driver`
  pattern (RESEARCH.md Alternatives Considered).
- [ ] `settings.gradle.kts` — needs the new `include("kettle-runtime")` entry.
- [ ] `kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt` +
  `support/RuntimeTestSupport.kt` (50-02) — replaces the planned kctfork `PlainKotlinCompiler.kt` wrapper.
- [ ] Framework install: none beyond what's already pinned (`libs.kctfork.core`, `libs.junit.jupiter`,
  `libs.junit.platform.launcher` all already exist in `gradle/libs.versions.toml`).

---

## Manual-Only Verifications

*None — all four phase success criteria (SUSPEND-06 SC1/SC2, SUSPEND-07 SC3/SC4) have automated, committed-
test verification per `50-RESEARCH.md`'s Validation Architecture section.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (build.gradle.kts smoke spike, settings.gradle.kts entry,
      PlainKotlinCompiler.kt)
- [x] No watch-mode flags
- [x] Feedback latency < 60s for the per-task commands
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved at planning time 2026-09-24 (pending real plan split from the planner)
