---
phase: 76
slug: compiler-plugin-multi-version-support
status: draft
nyquist_compliant: false
wave_0_complete: false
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
| 76-01-T1 | 01 | 1 | KPLUG-02 | compile-only | `./gradlew :kettle-compiler-plugin:compileKotlin :kettle-compiler-plugin:compileTestKotlin` | ✅ (currently RED — 2.4.20-bump regressions) | ⬜ pending |
| 76-01-T2 | 01 | 1 | KPLUG-03 | integration | `./gradlew :kettle-compiler-plugin:test` (default leg, incl. the 5 Phase-74-excluded files) | ✅ | ⬜ pending |
| 76-02-T1 | 02 | 2 | KPLUG-02 | integration | `./gradlew :kettle-compiler-plugin:test` (seam refactor, unchanged count) | ✅ | ⬜ pending |
| 76-02-T2 | 02 | 2 | KPLUG-02 | compile-only | `./gradlew :kettle-compiler-plugin:compileMainKt19Kotlin :kettle-compiler-plugin:compileMainKt20Kotlin` | ❌ created by task | ⬜ pending |
| 76-03-T1 | 03 | 3 | KPLUG-01 | integration | `./gradlew :kettle-compiler-plugin:dependencies --configuration testKt19RuntimeClasspath` / `testKt20RuntimeClasspath` | ❌ created by task | ⬜ pending |
| 76-03-T2 | 03 | 3 | KPLUG-02 | compile-only | `./gradlew :kettle-compiler-plugin:compileTestKt19Kotlin :kettle-compiler-plugin:compileTestKt20Kotlin` | ❌ created by 76-03-T1 | ⬜ pending |
| 76-04-T1 | 04 | 4 | KPLUG-03 | integration | `./gradlew :kettle-compiler-plugin:testKt19 --tests "dev.kettle.plugin.PluginRegistrarTest"` (+ testKt20) | ❌ created by 76-03 | ⬜ pending |
| 76-04-T2 | 04 | 4 | KPLUG-03 | integration | `./gradlew :kettle-compiler-plugin:testKt19 --continue` / `testKt20 --continue` (census) | ❌ created by 76-03 | ⬜ pending |
| 76-05-T1 | 05 | 5 | KPLUG-02 | integration | `./gradlew :kettle-compiler-plugin:test` + per-class `testKtNN --tests` | ✅ | ⬜ pending |
| 76-05-T2 | 05 | 5 | KPLUG-03 | integration | `./gradlew :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 -PscalaTestVersion=<LTS|LATEST>` | ✅ | ⬜ pending |
| 76-06-T2 | 06 | 6 | KPLUG-01..03 | integration | `./gradlew :kettle-compiler-plugin:testAllKotlinLines -PscalaTestVersion=<LTS|LATEST>` + `./gradlew build --continue` | ❌ created by 76-05 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] Fix the two 2.4.20-bump regressions in `kettle-compiler-plugin/src/main` (`KettleTastyPipeline.kt`'s `MESSAGE_COLLECTOR_KEY` → `@OptIn(MessageCollectorAccess::class)` + `CompilerConfiguration.messageCollector`; `IrModuleExtractor.kt`'s `IrProperty.hasAnnotation(...)` → `JvmStandardClassIds.Annotations.JvmStatic` + the `ClassId` `hasAnnotation` overload) — unblocks the default leg's EXISTING test task, no new test file needed
- [ ] Restore the 5 deleted test files (`ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`, `KettleTastyPipelineTest.kt`, `VarargIrProbeTest.kt`, `ValueClassIrProbeTest.kt`) on the default leg first, confirm they pass there, before touching any per-line variant
- [ ] Gradle source-set/configuration skeleton for the two older-line variants (`mainKt19`/`mainKt20`, `testKt19`/`testKt20`, or subproject equivalent) — wiring only, no Kotlin source changes yet
- [ ] A new, explicit, per-line resolved stdlib/reflect/script-runtime `Configuration` set (mirroring `kettle-testkit`'s `kotlin19Stdlib`/`kotlin20Stdlib`), feeding kctfork's `kotlinStdLibJar`/etc. overrides — this is the classpath/stdlib-ceiling fix candidate, unmeasured as sufficient until attempted

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (real Gradle compiles/tests, no UI).*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers both bump-regression fixes, the 5 restored test files, and the per-line Gradle skeleton
- [ ] No watch-mode flags
- [ ] Feedback latency < ~4 min per leg
- [ ] `nyquist_compliant: true` set in frontmatter once the planner's plans satisfy the above

**Approval:** pending
