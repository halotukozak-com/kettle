---
phase: 31
slug: data-object-derivation
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-09
---

# Phase 31 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter`), via Gradle `useJUnitPlatform()` |
| **Config file** | `kettle-testkit/build.gradle.kts` (test-task wiring; `-D` resolved-file-list injection like `kettle.okhttpJvm.files`) |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.Http4kConsumerProofTest"` (new file — Wave 0) |
| **Model quick run** | `./gradlew :kettle-model:test --tests "*DataObject*"` (new test — Wave 0) |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test`, then the same with `-PscalaTestVersion=3.3.8` — strictly sequential, never concurrent |
| **Estimated runtime** | ~10 min per matrix leg (engine suites + real http4k-core resolution/derivation) |

---

## Sampling Rate

- **After every task commit:** the specific new test method(s) via `--tests`.
- **After every plan wave:** `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test` (default leg).
- **Before `/gsd:verify-work`:** full engine suite green on BOTH matrix legs (`3.8.4` + `3.3.8`), strictly sequential.
- **Max feedback latency:** ~10 minutes (one matrix-leg run).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 31-01-0x | 01 | 0 | DATAOBJ-01 | unit | `./gradlew :kettle-model:test --tests "*DataObjectRequireTest*"` | ❌ W0 | ⬜ pending |
| 31-01-0x | 01 | 0 | DATAOBJ-01 | integration | `./gradlew :kettle-testkit:test --tests "*DataObjectFixtureTest*"` | ❌ W0 | ⬜ pending |
| 31-02-0x | 02 | 0 | DATAOBJ-02 | integration | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.Http4kConsumerProofTest"` | ❌ W0 | ⬜ pending |
| 31-0x-0x | TBD | 1 | DATAOBJ-01 | unit+integration | `:kettle-model:test` + `*DataObjectFixtureTest*bare*`/`*sealed*` | ✅ (post-W0) | ⬜ pending |
| 31-0x-0x | TBD | 1+ | DATAOBJ-01/02 | integration | `*DataObjectFixtureTest*nested*` + `Http4kConsumerProofTest` (mapper nested-sealed route + `fun<R:OUT>` refuse) | ✅ (post-W0) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*Exact task IDs assigned by the planner. Requirements → command detail is in 31-RESEARCH.md § "Phase Requirements → Test Map".*

---

## Wave 0 Requirements

- [ ] `kettle-testkit/build.gradle.kts` — `http4kProbe` resolvable config (`org.http4k:http4k-core:6.58.0.0` + `kotlin("stdlib")` → `http4k-core-6.58.0.0.jar`, `kotlin-stdlib-2.4.0.jar`, `annotations-13.0.jar`), `inputs.files(http4kProbe)`, `-Dkettle.http4kJvm.files=…` — mirroring `okhttpProbe` verbatim. Plus a `dataObjectFixture` source set (package `kettle.dataobj`) + `-Dkettle.dataObjectFixture.jar=…` (mirror `corruptFixture`).
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` — new file, mirroring `OkHttpConsumerProofTest.kt`: real `DerivedJarAssembler` derivation; a derivation-health test (records `frontEndDiagnostics`/`skipped`/`mapperUnsupported` verbatim — expect non-empty); a `BodyMode` term-ref + exhaustive-`match` probe (`-Werror`, `ConsumerJarOracle`); a `Wildcard` bare-singleton probe; a whole-jar `.tasty` load sweep. Assertions split like 30-02 did for the pre-existing `Handshake` defect — the `fun <R : ClassTypeParam>` blocker on `LensExtractor`/`LensInjector`/`BiDiLens` is pre-existing / out of scope (`kettle-mapper` `refuse` per user decision 2026-09-09), recorded not fatal.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectFixtureTest.kt` — synthetic half of the regression bar (mirrors `CorruptedClassfileFixtureTest`): `BareSingleton`; `sealed interface Shape2` + top-level `data object Dot` + `data class Line`; `sealed class Body2 { data object Mem/Str }`.
- [ ] `kettle-model/src/test/kotlin/dev/kettle/model/.../DataObjectRequireTest.kt` — `KClassDecl(isData=true, kind=OBJECT, primaryConstructorParams=emptyList())` constructs; `kind=CLASS` + empty params still throws. Plus a `kettle-metadata-frontend` unit test asserting `kotlin-metadata-jvm 2.4.0` reads a real `data object`'s `isData`/`ClassKind.OBJECT`.

---

## Manual-Only Verifications

*None: all phase behaviors (relaxed `require`, bare/sealed-sibling/nested-sealed `data object` derivation, real http4k-core end-to-end, whole-jar sweep) have automated integration verification.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (`http4kProbe`, `Http4kConsumerProofTest`, `dataObjectFixture` set, `DataObjectFixtureTest`, `DataObjectRequireTest`)
- [x] No watch-mode flags
- [x] Feedback latency ~10 min (one matrix leg)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-09
