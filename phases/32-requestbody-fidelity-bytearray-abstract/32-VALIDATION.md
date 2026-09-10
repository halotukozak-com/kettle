---
phase: 32
slug: requestbody-fidelity-bytearray-abstract
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-10
---

# Phase 32 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter`), via Gradle `useJUnitPlatform()` — unchanged from Phase 30/31 |
| **Config file** | `kettle-testkit/build.gradle.kts` (test-task wiring; `-D` resolved-file-list injection) |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.RequestBodyFixtureTest"` and `--tests "dev.kettle.testkit.consumer.RequestBodyConsumerProofTest"` (both new — Wave 0) |
| **Mapper/emitter quick run** | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*"` (ByteArray table); `./gradlew :kettle-tasty-emitter:test --tests "*Abstract*"` (naming TBD by planner) |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test`, then the same with `-PscalaTestVersion=3.3.8` — strictly sequential |
| **Estimated runtime** | ~20 min per matrix leg (engine suites + real okhttp-jvm resolution/derivation, reusing cached `okhttpProbe`) |

---

## Dependency-Scoped Gate — how it applies to THIS phase

Per the v1.4 cross-cutting rule (PROJECT.md/ROADMAP.md § Constraints, user decision 2026-09-09): module scope
= every module this phase's `src/main` changes touch + their build-graph reverse-dependencies + `kettle-testkit`;
matrix scope = scalac-invoking suites run BOTH legs, pure Kettle-output unit suites run ONCE.

**This phase touches `kettle-model/src/main`** (a new `isAbstract` field on `Scala3DefDef`/`Scala3ValDef`), so
its reverse-dependency set is nearly the WHOLE project — the module-scope half of the rule saves little here.
The genuine savings come from the MATRIX-scope half.

**CORRECTION (found by the planner, to be re-measured and recorded by 32-02):** `kettle-tasty-emitter`'s own
test suite DOES resolve the Scala oracle (`kettle-tasty-emitter/build.gradle.kts` has ~7 `scalaOracle` refs)
— so it is NOT "pure Kettle-output, no scalac invoked" and must run on BOTH matrix legs, alongside
`kettle-testkit` and `kettle-compiler-plugin`. Only `kettle-model` and `kettle-mapper` (and
`kettle-metadata-frontend`, `kettle-consumer`, `kettle-consumer-support`, delivery plugins) genuinely run
once, default-leg-only. 32-02 measures the real split with raw proof and 32-06 applies it; `32-GATE-EVIDENCE.md`
must state the per-module once-vs-both-legs table with measured reasons, per the rule's own requirement.

---

## Sampling Rate

- **After every task commit:** the specific new test method(s) via `--tests`.
- **After every plan wave:** `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test` (default leg).
- **Before `/gsd:verify-work`:** scoped-per-the-rule-above gate green on both matrix legs where applicable.
- **Max feedback latency:** ~20 minutes (one matrix-leg run).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 32-01-0x | 01 | 0 | BYTEARRAY-01/02 | unit+integration | `RequestBodyFixtureTest`/`RequestBodyConsumerProofTest` bytearray cases (RED) | ❌ W0 | ⬜ pending |
| 32-01-0x | 01 | 0 | ABSTRACT-01/02 | unit+integration | `RequestBodyFixtureTest`/`RequestBodyConsumerProofTest` abstract cases (RED) | ❌ W0 | ⬜ pending |
| 32-0x-0x | TBD | 1+ | BYTEARRAY-01 | unit | `:kettle-mapper:test --tests "*Scala3TypeMapping*"` (8-entry table fix) | ✅ (post-W0) | ⬜ pending |
| 32-0x-0x | TBD | 1+ | ABSTRACT-01 | unit | `:kettle-model:test` + `:kettle-mapper:test` + `:kettle-tasty-emitter:test` (isAbstract threading + placeholder rhs) | ✅ (post-W0) | ⬜ pending |
| 32-0x-0x | TBD | 1+ | BYTEARRAY-02/ABSTRACT-02 | integration | `RequestBodyConsumerProofTest` fully green | ✅ (post-W0) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*Exact task IDs assigned by the planner; see 32-RESEARCH.md § "Phase Requirements → Test Map" for full command detail.*

---

## Wave 0 Requirements

- [ ] `kettle-model/src/main/.../Scala3Tree.kt` — add `isAbstract: Boolean = false` to `Scala3DefDef` and `Scala3ValDef`.
- [ ] `kettle-testkit/build.gradle.kts` — new `requestBodyFixture` SourceSet/Jar/Elements triple (package `kettle.requestbody`), mirroring `corruptFixture`/`dataObjectFixture` verbatim. Reuse the existing `okhttpProbe` configuration verbatim — no second okhttp probe config.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyFixtureTest.kt` — synthetic half: a 3-overload String/ByteArray/IntArray cluster (BYTEARRAY-01) + an open/final/abstract method cluster (ABSTRACT-01), each real-scalac-compiled + real-JVM-executed.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyConsumerProofTest.kt` — real-library half, mirroring `OkHttpConsumerProofTest`/`Http4kConsumerProofTest`, reusing `okhttpProbe`.
- [ ] Extended/new unit tests in `kettle-mapper` (`Scala3TypeMappingTest`, `KotlinToScala3MapperTest`) and `kettle-tasty-emitter` (`Scala3TreePickler`-adjacent, e.g. an `AbstractFlagGroundTruthTest` mirroring `EnumGroundTruthTest`/`CaseClassGroundTruthTest`).

---

## Manual-Only Verifications

*None: all phase behaviors (ByteArray table fix, abstract-flag threading + placeholder-rhs emission, real okhttp-jvm RequestBody end-to-end) have automated integration verification.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (fixture set, both consumer-proof test files, mapper/emitter unit test extensions)
- [x] No watch-mode flags
- [x] Feedback latency ~20 min (one matrix leg)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-10
