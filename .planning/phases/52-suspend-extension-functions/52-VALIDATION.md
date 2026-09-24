---
phase: 52
slug: suspend-extension-functions
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-24
---

# Phase 52 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 Jupiter (already pinned project-wide, `libs.junit.jupiter`) |
| **Config file** | none dedicated — existing `tasks.test { useJUnitPlatform() }` blocks in each module's `build.gradle.kts` |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.*SuspendExtension*"` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test` |
| **Estimated runtime** | ~3-5 minutes |

---

## Sampling Rate

- **After every task commit:** Run the targeted `--tests` filter for the file(s) touched (quick run command above).
- **After every plan wave:** Run `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test`
- **Before `/gsd:verify-work`:** Full suite must be green on the default Scala leg at minimum. This phase's
  predicted scope is test-only (no `src/main` change), so the repo-wide both-legs blanket gate stays
  reserved for Phase 55's milestone-closing acceptance run, per `51-VALIDATION.md`'s own precedent — unless
  a Wave 0 investigation surfaces an actual `src/main` gap.
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 52-01-01 | 52-01 | 1 | SUSPEND-03 (SC1) | unit (mapper) | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` | ✅ | ✅ green |
| 52-01-02 | 52-01 | 1 | SUSPEND-03 (SC1 + SC2, did-not-suspend) | integration (real kotlinc → plugin → scalac → JVM) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendExtensionRuntimeRoundTripTest"` | ✅ | ✅ green |
| 52-01-03 | 52-01 | 1 | SUSPEND-03 (SC2, did-suspend-and-resumed) | integration (real kotlinc → plugin → scalac → JVM) | same test class, two additional `@Test` methods | ✅ | ✅ green |
| 52-02-01 | 52-02 | 2 | SUSPEND-03 (value-class-receiver measurement) | integration (real kotlinc → plugin → scalac → JVM) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendExtensionRuntimeRoundTripTest"` (new value-class-receiver `@Test`) | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt` —
      does not exist; SC1+SC2's own real end-to-end proof (both CPS outcomes), modeled on
      `SuspendAbiConstructionAcceptanceTest.kt` + `ExtensionRuntimeRoundTripTest.kt` combined.
- [ ] A mapper-level composed-case test (new test method in `SuspendMappingTest.kt` or a new sibling) proving
      `KFunctionDecl.map` itself produces the composed `receiverParam`+`trailingUsingParam` output for a real
      `isSuspend = true, extensionReceiver = ...` input — currently only proven via a hand-built
      `Scala3DefDef` in `VarargOverloadDisambiguationSuspendTest.kt`.
- [ ] A new, purpose-built genuinely-suspending Kotlin extension-function fixture (stdlib-only
      `kotlin.coroutines.suspendCoroutine`, resumed from a background thread) — no existing fixture anywhere
      in this repo combines an extension receiver with genuine suspension.
- [ ] Framework install: none — every framework needed (JUnit 5, `ScalaOracle`, `KettleEmittedClasspath`) is
      already pinned and already used by the exact precedent tests this phase's new tests are modeled on.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** complete — all 4 tasks (52-01-01/02/03, 52-02-01) ran green; see `52-GATE-EVIDENCE.md` for the
closing gate's full, real-measured evidence.
