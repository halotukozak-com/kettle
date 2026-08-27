---
phase: 7
slug: method-body-ir-translation
status: planned
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-27
---

# Phase 7 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter:junit-jupiter`), via Gradle `test` tasks per module — identical across all six modules |
| **Config file** | none — Gradle's default JUnit Platform wiring, established Phase 1 |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.<TestClass>" -PscalaTestVersion=3.3.8` |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test -PscalaTestVersion=3.3.8` then again with `-PscalaTestVersion=3.8.4` |
| **Estimated runtime** | ~ same order as Phase 5/6's downstream gate (real kotlinc/scalac round trips dominate) |

---

## Sampling Rate

- **After every task commit:** targeted `--tests` run of the new acceptance test class, one matrix leg (3.3.8)
- **After every plan wave:** whole-module `:kettle-compiler-plugin:test` on both matrix legs (3.3.8 and 3.8.4)
- **Before `/gsd:verify-work`:** Full downstream gate (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test`) green on both legs, matching Phase 5/6's closing discipline

---

## Per-Task Verification Map

| Req ID | Behavior | Test Type | Automated Command | File Exists |
|--------|----------|-----------|--------------------|-------------|
| BODY-01 | Real Kotlin instance method with `if`/call control flow, called from real Scala 3, typechecks and executes correctly (real scalac compile + real JVM execution) | acceptance (real pipeline, tier-3) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.MethodBodyAcceptanceTest" -PscalaTestVersion=3.3.8` (both matrix legs) | ❌ W0 — promote research's `ResearchBodylessExperimentTest` methodology into a permanent test class |
| BODY-02 | Real Kotlin `when`-over-sealed-hierarchy dispatch method, called from real Scala 3, typechecks and executes correctly; a Scala 3 consumer's own `match` over the same hierarchy is genuinely exhaustiveness-checked | acceptance (real pipeline, tier-3, reusing Phase 5's exhaustiveness-checking test pattern for the second half) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.WhenOverSealedAcceptanceTest" -PscalaTestVersion=3.3.8` (both matrix legs) | ❌ W0 — promote research's `ResearchWhenOverSealedBodylessExperimentTest` methodology; exhaustiveness half already covered by `SealedHierarchyAcceptanceTest`, reuse rather than duplicate |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — all rows ⬜ pending, no tasks executed yet*

---

## Wave 0 Requirements

- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MethodBodyAcceptanceTest.kt` — permanent BODY-01 acceptance test, promoted from research's real-execution experiment (instance method, `if`/call control flow, real scalac compile + real JVM execution, asserting the correct runtime result)
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/WhenOverSealedAcceptanceTest.kt` — permanent BODY-02 acceptance test, promoted from research's real-execution experiment (instance method dispatching via `when`-over-sealed, real scalac compile + real JVM execution; remember the `kotlin-stdlib` classpath addition for `NoWhenBranchMatchedException`, research's Pitfall 2)
- [ ] Framework install: none — reuses `KettleEmittedClasspath`, `ScalaOracle`, `AstDecoder`/`TastyDump`, and Phase 5's `SealedGroundTruthTest`/`SealedHierarchyAcceptanceTest` fixtures verbatim

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (real-scalac-compile-and-execute acceptance, matching the pattern established in Phases 2-6).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies — Wave 0 gaps listed above cover every Per-Task Verification Map row
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency acceptable (real-compiler round trips dominate, consistent with Phase 5/6)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-08-27 (research already gathered real scalac-compile-and-EXECUTE ground truth for both BODY-01 and BODY-02's runtime behavior — HIGH confidence)

**Note:** Per-Task Verification Map rows above still show `❌ W0` / "no tasks executed yet" — that reflects pre-execution state (test files don't exist on disk yet), not a planning gap. Update those rows to ✅ as each plan's SUMMARY lands.
