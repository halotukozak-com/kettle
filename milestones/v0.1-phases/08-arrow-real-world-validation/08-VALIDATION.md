---
phase: 8
slug: arrow-real-world-validation
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| (prerequisite) | A generated module/companion facade class executes correctly when a Scala 3 caller invokes a forwarded top-level/extension function (`MODULE$` runtime-backing fix) | acceptance (real pipeline, tier-3) | `./gradlew :kettle-compiler-plugin:test --tests "*ModuleFacadeRuntimeBackingTest*"` (both matrix legs) | ✅ `ModuleFacadeRuntimeBackingTest.kt` (kettle-tasty-emitter, reflective execution) + `ExtensionRuntimeRoundTripTest.kt` (kettle-compiler-plugin, real pipeline) |
| (prerequisite) | An out-of-v1-scope construct encountered during whole-module compilation degrades to skip+diagnostic, not module-abort (unsupported-feature registry) | integration (small multi-declaration fixture) | `./gradlew :kettle-mapper:test --tests "*UnsupportedFeatureRegistryTest*"` or `:kettle-compiler-plugin:test` equivalent | ✅ `UnsupportedFeatureRegistryTest.kt` (kettle-mapper) + `UnsupportedFeatureSkipAcceptanceTest.kt` (kettle-compiler-plugin) |
| ARROW-01 | A real Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac` resolves/typechecks it via generated TASTY with no Java-interop fallback | acceptance (real pipeline, tier-3, including a genuine Gradle-based "add as a dependency" smoke test) | `./gradlew :kettle-compiler-plugin:test --tests "*ArrowDependencyAcceptanceTest*"` (both matrix legs) | ✅ `ScalaConsumerDependencyTest.kt` (kettle-gradle-plugin) — a real Gradle-built jar on a real scalac classpath, executed, with a stripped-TASTY negative control |
| ARROW-02 | Kettle successfully processes Arrow's stable core surface (`Either`, `Option`, `Ior`, extension functions, generics-with-variance), excluding `Raise`/context-receiver APIs | acceptance (real pipeline, tier-3) per curated call site, plus a whole-module compile-with-registry smoke test | `./gradlew :kettle-compiler-plugin:test --tests "*ArrowEitherAcceptanceTest*" --tests "*ArrowOptionAcceptanceTest*" --tests "*ArrowIorAcceptanceTest*" --tests "*ArrowExtensionFunctionAcceptanceTest*" --tests "*ArrowModuleCompileSmokeTest*"` (both matrix legs) | ✅ `ArrowEitherAcceptanceTest.kt`, `ArrowOptionAcceptanceTest.kt`, `ArrowIorAcceptanceTest.kt`, `ArrowExtensionFunctionAcceptanceTest.kt`, `ArrowModuleCompileSmokeTest.kt` (all kettle-compiler-plugin) |
| ARROW-03 | An automated test suite covers each supported Kotlin feature individually, not just happy-path cases | same test classes as ARROW-02, each with an explicit negative/edge case (e.g. `Either.Left` executed and pattern-matched, not just `Right`) | same commands as ARROW-02 | ✅ same five classes as ARROW-02, each carrying explicit negative/edge cases (opposite branches, exhaustiveness-negative controls, variance-narrowing rejection, wrong-receiver-type rejection, registry-refusal proof) |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — all rows ✅ green as of 08-11's full downstream gate (both matrix legs)*

---

## Wave 0 Requirements

- [x] A vendored, pinned subset of real Arrow `.kt` source under version control — landed in 08-01 as
  `kettle-compiler-plugin/src/test/resources/arrow/` (28 files, Arrow 2.2.3, provenance in `ARROW-PIN.md`)
- [x] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionRuntimeRoundTripTest.kt` +
  `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt` — landed in 08-05;
  permanent, real-pipeline proof that a Kettle-synthesized module/facade class EXECUTES correctly for a real
  Scala 3 caller
- [x] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/UnsupportedFeatureRegistryTest.kt` +
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsupportedFeatureSkipAcceptanceTest.kt` — landed in
  08-04; permanent proof the "skip with warning, don't abort" registry works
- [x] `ArrowEitherAcceptanceTest.kt`, `ArrowOptionAcceptanceTest.kt`, `ArrowIorAcceptanceTest.kt` (landed in 08-08),
  `ArrowExtensionFunctionAcceptanceTest.kt` (landed in 08-09) — the curated ARROW-02/ARROW-03 call-site suite,
  each with positive + negative/edge cases, against real vendored Arrow source
- [x] `ScalaConsumerDependencyTest.kt` (`kettle-gradle-plugin`, landed in 08-10) — the literal ARROW-01 end-to-end
  criterion: a real Scala 3 project depending on a Kettle-built jar, with a stripped-TASTY negative control
- [x] Framework install: none beyond the vendored Arrow source fixture — `KettleCompilation`, `ScalaOracle`,
  `KettleEmittedClasspath`, `AstDecoder`/`TastyDump` were all reused verbatim from Phase 1-7 infrastructure, as
  planned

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

**Note (post-execution, 08-11):** All 11 plans executed; every Per-Task Verification Map row above is ✅ green on
both matrix legs (3.3.8/3.8.4), confirmed by 08-11's own full downstream gate
(`:kettle-model:test :kettle-model:checkModelPurity :kettle-mapper:test :kettle-tasty-emitter:test
:kettle-compiler-plugin:test :kettle-gradle-plugin:test`). ARROW-01, ARROW-02, and ARROW-03 are all `[x]` Complete
in `.planning/REQUIREMENTS.md`, each with real-Arrow-through-real-pipeline evidence cited inline. The measured
suite runtime (08-09-SUMMARY.md): `:kettle-compiler-plugin:test` standalone — the module carrying every Arrow
test — is 4m 42s on `-PscalaTestVersion=3.3.8` and 5m 39s on `-PscalaTestVersion=3.8.4`, longer than earlier
phases but not yet impractical for CI; `ArrowEmittedClasspath`'s once-per-JVM cached compile keeps the real Arrow
compile from running once per test class. One honest, tracked limitation survives closure: Kotlin function-typed
members (`.map`/`.fold`/`.flatMap`/...) are not representable — 239 of 241 measured refusals in
`kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md` — now tracked as `FIDELITY-07` in
REQUIREMENTS.md, plus `FIDELITY-08` for the separately-discovered silent `typealias` gap. Neither blocks
ARROW-01/02/03's own literal wording.
