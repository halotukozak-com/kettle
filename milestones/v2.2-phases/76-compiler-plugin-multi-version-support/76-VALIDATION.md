---
phase: 76
slug: compiler-plugin-multi-version-support
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-09
---

# Phase 76 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter:junit-jupiter`), via Gradle's `useJUnitPlatform()` — `kettle-compiler-plugin/build.gradle.kts` |
| **Config file** | `kettle-compiler-plugin/build.gradle.kts` (no separate JUnit config file) |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.PluginRegistrarTest"` (single-class, current/default leg) |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:test` (default leg); per-line equivalents depend on the Gradle task-naming scheme this phase's plans adopt (e.g. `:kettle-compiler-plugin:testKt19`) |
| **Estimated runtime** | ~2-4 min per leg (real kctfork in-process compiles) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-compiler-plugin:test --tests "<ClassJustTouched>"`
- **After every plan wave:** `./gradlew :kettle-compiler-plugin:test` (default leg) plus whichever new per-line task(s) that wave introduced
- **Before `/gsd:verify-work`:** full `:kettle-compiler-plugin:test` + per-line equivalents green (or the honestly-disclosed-partial subset explicitly named in the phase's closing docs)
- **Max feedback latency:** ~4 min (single real compiler-plugin test leg)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 76-01-T1 | 01 | 1 | KPLUG-02 | compile-only | `./gradlew :kettle-compiler-plugin:compileKotlin :kettle-compiler-plugin:compileTestKotlin` | ✅ | ✅ green |
| 76-01-T2 | 01 | 1 | KPLUG-03 | integration | `./gradlew :kettle-compiler-plugin:test` (default leg, incl. the 5 Phase-74-excluded files) | ✅ | ✅ green (601/601) |
| 76-02-T1 | 02 | 2 | KPLUG-02 | integration | `./gradlew :kettle-compiler-plugin:test` (seam refactor, unchanged count) | ✅ | ✅ green (601/601) |
| 76-02-T2 | 02 | 2 | KPLUG-02 | compile-only | `./gradlew :kettle-compiler-plugin:compileMainKt19Kotlin :kettle-compiler-plugin:compileMainKt20Kotlin` | ✅ | ✅ green |
| 76-03-T1 | 03 | 3 | KPLUG-01 | integration | `./gradlew :kettle-compiler-plugin:dependencies --configuration testKt19RuntimeClasspath` / `testKt20RuntimeClasspath` | ✅ | ✅ green |
| 76-03-T2 | 03 | 3 | KPLUG-02 | compile-only | `./gradlew :kettle-compiler-plugin:compileTestKt19Kotlin :kettle-compiler-plugin:compileTestKt20Kotlin` | ✅ | ✅ green |
| 76-04-T1 | 04 | 4 | KPLUG-03 | integration | `./gradlew :kettle-compiler-plugin:testKt19 --tests "dev.kettle.plugin.PluginRegistrarTest"` (+ testKt20) | ✅ | ✅ green (RED 5/7 -> GREEN 7/7, both lines) |
| 76-04-T2 | 04 | 4 | KPLUG-03 | integration | `./gradlew :kettle-compiler-plugin:testKt19 --continue` / `testKt20 --continue` (census) | ✅ | ✅ green (classified: 76/62 failures, 0 CEILING-blocked) |
| 76-05-T1 | 05 | 5 | KPLUG-02 | integration | `./gradlew :kettle-compiler-plugin:test` + per-class `testKtNN --tests` | ✅ | ✅ green |
| 76-05-T2 | 05 | 5 | KPLUG-03 | integration | `./gradlew :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 -PscalaTestVersion=<LTS|LATEST>` | ✅ | ✅ green (514/514, 528/528, both legs) |
| 76-06-T2 | 06 | 6 | KPLUG-01..03 | integration | `./gradlew :kettle-compiler-plugin:testAllKotlinLines -PscalaTestVersion=<LTS|LATEST>` + `./gradlew build --continue` | ✅ | ✅ green (testAllKotlinLines both legs exit 0; `build --continue` 3 pre-existing/untraced failures, 0 new, see `76-GATE-EVIDENCE.md`) |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] Fix the two 2.4.20-bump regressions in `kettle-compiler-plugin/src/main` (`KettleTastyPipeline.kt`'s `MESSAGE_COLLECTOR_KEY` → `@OptIn(MessageCollectorAccess::class)` + `CompilerConfiguration.messageCollector`; `IrModuleExtractor.kt`'s `IrProperty.hasAnnotation(...)` → `JvmStandardClassIds.Annotations.JvmStatic` + the `ClassId` `hasAnnotation` overload) — unblocks the default leg's EXISTING test task, no new test file needed — delivered 76-01 (`4b2ce2c7`)
- [x] Restore the 5 deleted test files (`ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`, `KettleTastyPipelineTest.kt`, `VarargIrProbeTest.kt`, `ValueClassIrProbeTest.kt`) on the default leg first, confirm they pass there, before touching any per-line variant — delivered 76-01, all 5 confirmed present and passing (44 tests total)
- [x] Gradle source-set/configuration skeleton for the two older-line variants (`mainKt19`/`mainKt20`, `testKt19`/`testKt20`, or subproject equivalent) — wiring only, no Kotlin source changes yet — delivered 76-02 (`mainKt19`/`mainKt20`) + 76-03 (`testKt19`/`testKt20`)
- [x] A new, explicit, per-line resolved stdlib/reflect/script-runtime `Configuration` set (mirroring `kettle-testkit`'s `kotlin19Stdlib`/`kotlin20Stdlib`), feeding kctfork's `kotlinStdLibJar`/etc. overrides — this is the classpath/stdlib-ceiling fix candidate, unmeasured as sufficient until attempted — delivered 76-04 (`kctforkFixtureKt19`/`kctforkFixtureKt20` + `applyStdlibClasspathOverride()`), measured sufficient on the first real attempt

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (real Gradle compiles/tests, no UI).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers both bump-regression fixes, the 5 restored test files, and the per-line Gradle skeleton
- [x] No watch-mode flags
- [x] Feedback latency < ~4 min per leg
- [x] Nyquist-compliance frontmatter flag set once the planner's plans satisfy the above

**Approval:** complete — all Per-Task Verification Map rows green at the Phase 76 closing HEAD; see `76-GATE-EVIDENCE.md`.
