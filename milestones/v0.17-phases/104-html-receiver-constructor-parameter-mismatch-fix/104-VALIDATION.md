---
phase: 104
slug: html-receiver-constructor-parameter-mismatch-fix
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-24
---

# Phase 104 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle |
| **Config file** | each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no separate test-framework config file |
| **Quick run command** | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataTypeMappingTest*" --rerun` (metadata-path unit fixture) |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:test --tests "*DifferentialEquivalenceTest*" --rerun` then `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --tests "*ConsumerFixtureFactoryTest*" --rerun` |
| **Estimated runtime** | ~30s (unit + differential) + ~3 min (real-jar consumer gate, warm cache) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-metadata-frontend:test --tests "*MetadataTypeMappingTest*" --rerun`
- **After every plan wave:** `./gradlew :kettle-compiler-plugin:test --tests "*DifferentialEquivalenceTest*" --tests "*IrModuleExtractorTest*" --rerun`
  then `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun`
- **Before `/gsd:verify-work`:** Full suite green — `./gradlew :kettle-metadata-frontend:test :kettle-compiler-plugin:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test --continue --rerun`
- **Max feedback latency:** ~180 seconds (one targeted Gradle test task).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 104-01-01 | 01 | 1 | HTMLDSL-06 | unit RED (metadata + IR star extraction, controls, differential) | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataTypeMappingTest*" --rerun` and `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --tests "*DifferentialEquivalenceTest*" --rerun` | ✅ Wave 0 delivered (`StarProbe`/`Shelf`/`Labelled` in `Variance.kt`, new test methods) | ✅ green |
| 104-01-02 | 01 | 1 | HTMLDSL-06 | integration RED (real jar + core fixture, compile-error tripwires; plain-JVM lifecycle probe) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` | ✅ Wave 0 delivered (`kotlinx-html-direct-html-receiver-body/`, `core-star-projected-parameter/`) | ✅ green |
| 104-02-01 | 02 | 2 | HTMLDSL-06 | unit GREEN (shared rule + metadata path) | `./gradlew :kettle-model:test --rerun` and `./gradlew :kettle-metadata-frontend:test --rerun --continue` | ✅ | ✅ green |
| 104-02-02 | 02 | 2 | HTMLDSL-06 | unit + differential GREEN (IR path, Kotlin lines 1.9/2.0/default) | `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --tests "*DifferentialEquivalenceTest*" --rerun` (+ testKt19/testKt20 filtered) | ✅ | ✅ green |
| 104-03-01 | 03 | 3 | HTMLDSL-06 | integration GREEN (real jar, real Scala caller, real JVM) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` | ✅ | ✅ green |
| 104-03-02 | 03 | 3 | HTMLDSL-06 | integration GREEN (core generality) + kotlinx-html proof suite | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` | ✅ | ✅ green |
| 104-04-01 | 04 | 4 | HTMLDSL-06 | regression (fresh 9-task module + Kotlin-line gate, cross-library reach) | one `--rerun --continue` per task: model, metadata-frontend, mapper, consumer, compiler-plugin (+testKt19/testKt20), testkit; tasty-emitter in a clean worktree | ✅ existing suites | ✅ green (9/9 tasks run; 2/9 show the two pre-existing, base-reproduced `ResultValueClassRuntimeRoundTripTest` failures, not a regression) |
| 104-04-02 | 04 | 4 | HTMLDSL-06 | bookkeeping/disclosure | `grep -n "^PHASE104-GATE: PASS" 104-GATE-EVIDENCE.md` | n/a | ✅ green (`PHASE104-GATE: PASS`) |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Map rebuilt by the planner on 2026-10-24 from the four plans' own `<verify><automated>` commands (4 plans / 4 waves).
Finalized by the closing plan (104-04) on 2026-10-24 against `104-GATE-EVIDENCE.md`'s own measured rows --
`status: complete`, `nyquist_compliant: true`.*

---

## Wave 0 Requirements

- [x] New star-projected use sites in `kettle-testkit/src/coreFixture/kotlin/kettle/core/Variance.kt` as MEMBER
  functions of a new `class StarProbe` (plus new `Shelf<T>`, `Labelled<out T : CharSequence>`) -- not top-level
  functions, which `MetadataModuleExtractionTest` forbids in `Variance.kt` (planning-time correction) — the single source-level change that unlocks the already-wired `DifferentialEquivalenceTest`
  parity check for free, per the research's own finding. Delivered 104-01.
- [x] A new unit test method in `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt`
  covering the metadata-path star-projection substitution. Delivered 104-01, flipped GREEN 104-02.
- [x] A new unit test method in `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt`
  covering the IR-path substitution against the same new fixture use site. Delivered 104-01, flipped GREEN 104-02.
- [x] A new `kettle-testkit/src/test/resources/consumerFixtures/core-star-projected-parameter/` folder (generality
  probe: `Crate[String]`/`Sink[String]` into star-projected parameters), RED then flipped. Delivered 104-01,
  flipped to `expect=success` (`1|2`) 104-03.
- [x] A new `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-direct-html-receiver-body/` folder
  (`setup.properties`, real `.scala` source, `expected.check`) exercising a directly-constructed `HTML` reaching
  `body` on a real JVM against the real published `kotlinx-html-jvm:0.12.0` jar. Per `kettle-test-authoring`'s
  "never hand-write `expected.check`" rule, capture the pre-fix RED state first (the measured compile error),
  then the real post-fix value. Delivered 104-01, flipped to `expect=success` (`true`) 104-03.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit + differential + real-jar consumer-fixture
integration).*

---

## Scope Decisions

- **Invariant star projections** stay dropped: no single type is sound for both read and write positions.
  Pinned by `Shelf<*>` (coreFixture control); measured at real-library scale too (exposed-core's own
  `Column<T>`/`Expression<T>`, 414 kept-drop occurrences). See `104-GATE-EVIDENCE.md`'s "Scope Decision --
  invariant star projections".
- **Explicitly bounded covariant star projections** stay dropped: `kotlin.Any` is not assignable to a real,
  non-`Any` upper bound. Pinned by `Labelled<*>` (coreFixture control). See `104-GATE-EVIDENCE.md`'s "Scope
  Decision -- explicitly bounded covariant star projections".
- **`kotlin`/`kotlin.*` targets** stay excluded on both producer paths: the metadata path never resolves a
  built-in classifier to a `KmClass`, so its declared variance is unreachable. Pinned by `List<*>`; measured
  at scale across 8 distinct `kotlin.*` classifiers (234 kept-drop occurrences) plus a separate 138-occurrence
  genuinely-unresolved bucket. See `104-GATE-EVIDENCE.md`'s "Scope Decision -- kotlin and kotlin.* targets".
- **All-or-nothing per reference**: every star in one type-argument list is substituted together or none are
  -- never a partial-arity applied type. Measured directly via the probe: 1207 kept-drop firings, none mixed
  with a substituted slot at the same call site. See `104-GATE-EVIDENCE.md`'s "Scope Decision -- all-or-nothing
  per reference".
- **Cross-library reach is real, not speculative**: the shared substitution rule resolves 581 star slots
  across 11 outer classifiers in 7 real libraries beyond kotlinx-html (http4k, Arrow,
  kotlinx-serialization-core, kotlinx-datetime, exposed-core), confirmed with zero undisclosed
  skip/mapperUnsupported/diagnostic-level change in a 37-suite base-vs-HEAD sweep.
- Plan 103's end-to-end proof found no second, distinct gap on either flipped fixture, so this phase ticks
  HTMLDSL-06 fully, not PARTIAL.

---

## Validation Sign-Off

- [x] All tasks have an automated verify command or a Wave 0 dependency
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (new fixture use site, new unit tests, new consumer fixture)
- [x] No watch-mode flags
- [x] Feedback latency < 240s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-24 -- `104-GATE-EVIDENCE.md` reads `PHASE104-GATE: PASS`; every Per-Task row
above is green against fresh, cache-cleared evidence; the closing plan's own cross-library reach measurement
(Step 3) corroborates the shared substitution rule's correctness at real-library scale with zero undisclosed
behavior change.
