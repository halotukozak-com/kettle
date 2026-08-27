---
phase: 8
slug: arrow-real-world-validation
status: planned
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-27
---

# Phase 8 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter:junit-jupiter`), via Gradle `test` tasks per module — unchanged from every prior phase |
| **Config file** | none — Gradle's default JUnit Platform wiring, established Phase 1 |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.<TestClass>" -PscalaTestVersion=3.3.8` |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test -PscalaTestVersion=3.3.8` then again with `-PscalaTestVersion=3.8.4` |
| **New fixture asset** | a pinned, vendored subset of real Arrow `.kt` source files (location TBD by planning), checked into the repo at a fixed commit/tag, JVM-source-set-only (KMP `commonMain`+`jvmMain`, no `expect`-only files without their `actual`) |
| **Estimated runtime** | Longer than any prior phase — real external-library-scale compilation added to the usual real kotlinc/scalac round trips |

---

## Sampling Rate

- **After every task commit:** targeted `--tests` run of the new/changed acceptance test class, one matrix leg (3.3.8)
- **After every plan wave:** whole-module `:kettle-compiler-plugin:test` (and `:kettle-tasty-emitter:test` for the `MODULE$` fix waves) on both matrix legs (3.3.8 and 3.8.4)
- **Before `/gsd:verify-work`:** Full downstream gate (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test`) green on both legs, matching every prior phase's closing discipline (04-13/05-06/06-06/07-02)

---

## Per-Task Verification Map

| Req ID | Behavior | Test Type | Automated Command | File Exists |
|--------|----------|-----------|--------------------|-------------|
| (prerequisite) | A generated module/companion facade class executes correctly when a Scala 3 caller invokes a forwarded top-level/extension function (`MODULE$` runtime-backing fix) | acceptance (real pipeline, tier-3) | `./gradlew :kettle-compiler-plugin:test --tests "*ModuleFacadeRuntimeBackingTest*"` (both matrix legs) | ❌ W0 — does not exist; must land before Arrow-specific tests per 08-CONTEXT.md's sequencing note |
| (prerequisite) | An out-of-v1-scope construct encountered during whole-module compilation degrades to skip+diagnostic, not module-abort (unsupported-feature registry) | integration (small multi-declaration fixture) | `./gradlew :kettle-mapper:test --tests "*UnsupportedFeatureRegistryTest*"` or `:kettle-compiler-plugin:test` equivalent | ❌ W0 — does not exist |
| ARROW-01 | A real Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac` resolves/typechecks it via generated TASTY with no Java-interop fallback | acceptance (real pipeline, tier-3, including a genuine Gradle-based "add as a dependency" smoke test) | `./gradlew :kettle-compiler-plugin:test --tests "*ArrowDependencyAcceptanceTest*"` (both matrix legs) | ❌ W0 — does not exist; new test-infrastructure territory (no existing test compiles a real external library's actual source tree) |
| ARROW-02 | Kettle successfully processes Arrow's stable core surface (`Either`, `Option`, `Ior`, extension functions, generics-with-variance), excluding `Raise`/context-receiver APIs | acceptance (real pipeline, tier-3) per curated call site, plus a whole-module compile-with-registry smoke test | `./gradlew :kettle-compiler-plugin:test --tests "*ArrowEitherAcceptanceTest*" --tests "*ArrowOptionAcceptanceTest*" --tests "*ArrowIorAcceptanceTest*" --tests "*ArrowExtensionFunctionAcceptanceTest*" --tests "*ArrowModuleCompileSmokeTest*"` (both matrix legs) | ❌ W0 — does not exist |
| ARROW-03 | An automated test suite covers each supported Kotlin feature individually, not just happy-path cases | same test classes as ARROW-02, each with an explicit negative/edge case (e.g. `Either.Left` executed and pattern-matched, not just `Right`) | same commands as ARROW-02 | ❌ W0 — does not exist |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — all rows ⬜ pending, no tasks executed yet*

---

## Wave 0 Requirements

- [ ] A vendored, pinned subset of real Arrow `.kt` source under version control — the concrete fixture asset every test below depends on; obtaining and correctly scoping this (JVM source set only, `Raise`-packaging question resolved per 08-RESEARCH.md Open Question 2) is the first Wave 0 task, since every other test in this phase depends on it existing
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ModuleFacadeRuntimeBackingTest.kt` (or equivalent) — permanent, real-pipeline proof that a Kettle-synthesized module/facade class (`$package$`, or a plain `object` with non-data/non-enum methods) EXECUTES correctly for a real Scala 3 caller — the load-bearing prerequisite for everything else in this phase, wiring `ClassFileEditor.moduleClass()`'s existing primitive (already proven for `Point$`/`Color$`) to the facade path with forwarding method bodies
- [ ] `UnsupportedFeatureRegistryTest.kt` (or equivalent, `kettle-mapper` or `kettle-compiler-plugin`) — permanent proof the "skip with warning, don't abort" registry works on a small deliberate fixture before it's trusted against Arrow's real, larger source tree
- [ ] `ArrowEitherAcceptanceTest.kt`, `ArrowOptionAcceptanceTest.kt`, `ArrowIorAcceptanceTest.kt`, `ArrowExtensionFunctionAcceptanceTest.kt` (naming illustrative) — the curated ARROW-02/ARROW-03 call-site suite, each with positive + negative/edge cases, reusing `KettleCompilation`/`ScalaOracle`/`KettleEmittedClasspath` verbatim but pointed at real vendored Arrow source instead of inline fixtures
- [ ] `ArrowDependencyAcceptanceTest.kt` (or a small standalone Gradle integration-test project) — the literal ARROW-01 end-to-end criterion: a real Scala 3 project depending on a Kettle-built jar; new test-infrastructure territory, scope carefully in planning
- [ ] Framework install: none beyond the vendored Arrow source fixture — `KettleCompilation`, `ScalaOracle`, `KettleEmittedClasspath`, `AstDecoder`/`TastyDump` are all reused verbatim from Phase 1-7 infrastructure

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (real-scalac-compile-and-execute acceptance, matching the pattern established in Phases 2-7). Note: three Open Questions from 08-RESEARCH.md (Arrow version/Kotlin-compat re-confirmation, `Raise` DSL packaging inside `arrow-core`, kctfork `SourceFile.fromPath` availability) must be resolved during planning/Wave 0 — each has a bounded verification step and a low-severity fallback, none block starting planning.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies — Wave 0 gaps listed above cover every Per-Task Verification Map row
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency acceptable given real external-library-scale compilation (longer than prior phases, but bounded — real-compiler round trips already dominate every phase's runtime)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-08-27 (research grounded the `MODULE$` fix mechanism and unsupported-registry gap directly against this repo's own source — HIGH confidence; live Arrow ecosystem facts are MEDIUM confidence and explicitly flagged for re-verification during planning, not blocking)

**Note:** Per-Task Verification Map rows above still show `❌ W0` / "no tasks executed yet" — that reflects pre-execution state (test files don't exist on disk yet), not a planning gap. Update those rows to ✅ as each plan's SUMMARY lands.
