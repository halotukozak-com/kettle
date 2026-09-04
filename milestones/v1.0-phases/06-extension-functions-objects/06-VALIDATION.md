---
phase: 6
slug: extension-functions-objects
status: planned
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-26
---

# Phase 6 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`junit-jupiter`), via Gradle `useJUnitPlatform()` — identical across all six modules |
| **Config file** | Per-module `build.gradle.kts` (`kettle-tasty-emitter/build.gradle.kts` for pickler-level ground-truth/acceptance tests; `kettle-mapper/build.gradle.kts` for mapper unit tests; `kettle-compiler-plugin/build.gradle.kts` for real-Kotlin-through-real-pipeline acceptance tests) |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*Extension*"` (mapper unit tests, no Scala oracle, fast) |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test -PscalaTestVersion=3.3.8` then again with `-PscalaTestVersion=3.8.4` |
| **Estimated runtime** | ~ same order as Phase 5's downstream gate (real kotlinc/scalac round trips dominate) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test` (fast legs, default `scalaTestVersion`)
- **After every plan wave:** full suite on both matrix legs (`-PscalaTestVersion=3.3.8` and `=3.8.4`)
- **Before `/gsd:verify-work`:** Full suite green on both legs, plus `:kettle-model:checkModelPurity` — matches Phase 5's closing gate

---

## Per-Task Verification Map

| Req ID | Behavior | Test Type | Automated Command | File Exists |
|--------|----------|-----------|--------------------|-------------|
| EXT-01 | A hand-built `Scala3ClassDef`/`Scala3DefDef` with an extension receiver pickles the measured `PARAM ... EXTENSION` shape | unit (pickler) | `./gradlew :kettle-tasty-emitter:test --tests "*ExtensionGroundTruthTest*" --tests "*Scala3TreePicklerTest*"` | ❌ W0 |
| EXT-01 | A real Kotlin `fun T.foo(): R = ...` compiles through the real kotlinc+plugin pipeline into TASTY a real scalac resolves via dot-syntax and executes correctly | acceptance (real pipeline, tier-3) | `./gradlew :kettle-compiler-plugin:test --tests "*ExtensionAcceptanceTest*"` (both matrix legs) | ❌ W0 |
| EXT-01 | Member extension function (class-body-declared) round-trips identically | acceptance | same file/class as above, additional test method | ❌ W0 |
| EXT-02 | Two Kettle-emitted extension methods, same name, different receiver types, imported together, compile AND execute with the receiver-disambiguated correct value | acceptance (real pipeline, tier-3) | `./gradlew :kettle-compiler-plugin:test --tests "*ExtensionAmbiguityAcceptanceTest*"` (both matrix legs) | ❌ W0 |
| EXT-02 | `KotlinToScala3Mapper` maps two Kotlin extension functions with the same name and different receiver types into two independent `Scala3DefDef`s with correct, distinct receiver types | unit (mapper) | `./gradlew :kettle-mapper:test --tests "*ExtensionMappingTest*"` | ❌ W0 |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — all rows ⬜ pending, no tasks executed yet*

---

## Wave 0 Requirements

- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionGroundTruthTest.kt` — freezes the measured flag/clause-shape constants already found during research (mirrors `SealedGroundTruthTest`/`EnumGroundTruthTest`); re-measures and pins: zero-own-param-with-parens, non-empty-own-params, multi-def-one-clause, member-extension, and the multi-source-resolution execution scenario, on both matrix legs
- [ ] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ExtensionMappingTest.kt` — covers EXT-01/EXT-02 at the mapper level (receiver-type propagation, generic-receiver rejection, extension-property non-handling)
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAcceptanceTest.kt` — real-Kotlin-through-real-pipeline EXT-01 acceptance (top-level, object-member, class-member variants)
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAmbiguityAcceptanceTest.kt` — real-Kotlin-through-real-pipeline EXT-02 acceptance (multi-source, different-receiver import scenario, executed not just compiled)
- [ ] Framework install: none — JUnit 5 + `ScalaOracle`/`AstDecoder`/`TastyDump`/`IrModuleExtractor` test infra already fully wired in every relevant module

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (ground-truth measurement + real-scalac acceptance, matching the pattern established in Phases 2-5).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies — Wave 0 gaps listed above cover every Per-Task Verification Map row
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency acceptable (real-compiler round trips dominate, consistent with Phase 5)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-08-26 (research already measured real-compiler ground truth for the TASTY `EXTENSION` flag shape and EXT-02's ambiguity-resolution behavior — HIGH confidence)

**Note:** Per-Task Verification Map rows above still show `❌ W0` / "no tasks executed yet" — that reflects pre-execution state (test files don't exist on disk yet), not a planning gap. Update those rows to ✅ as each plan's SUMMARY lands.
