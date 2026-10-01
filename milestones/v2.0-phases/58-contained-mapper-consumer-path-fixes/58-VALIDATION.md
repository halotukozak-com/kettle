---
phase: 58
slug: contained-mapper-consumer-path-fixes
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-28
---

# Phase 58 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` tasks per module (unchanged project-wide convention) |
| **Config file** | none dedicated — standard Gradle `test` task per subproject, per this repo's existing `build.gradle.kts` files |
| **Quick run command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-metadata-frontend:test :kettle-consumer-support:test` (the four modules this phase's `src/main` changes land in) |
| **Full suite command** | `./gradlew check` (root sweep, both Scala 3 matrix legs per this project's established convention) |
| **Estimated runtime** | ~5-8 minutes per leg for the module set; full `check` matches Phase 39/53 precedent |

---

## Sampling Rate

- **After every task commit:** the relevant module's own `./gradlew :<module>:test` filtered to the touched test class
- **After every plan wave:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-metadata-frontend:test :kettle-consumer-support:test` together, plus whichever delivery-layer module(s) DOCTOR-01's wave touches
- **Before `/gsd:verify-work`:** full blanket gate (`./gradlew check`), both Scala 3 matrix legs — zero golden-byte movement on pre-existing DEFARG-01/02/03, sealed, nested-class, and consumer-support fixtures
- **Max feedback latency:** ~60 seconds (targeted test filter); real per-tool DOCTOR-01 fixture-project invocations (sbt/Mill) are slower, matching Phase 26/57's own waived-latency precedent for real subprocess spikes

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 58-01-01 | 58-01 | 1 | DEFARG-04 (ground-truth spike) | ground-truth spike | `javap -p -c` against `AbstractMemberDefaultGroundTruthTest`'s fixture, jvmTarget 1.8 + 21 (+ 21-disable) | ✅ exists | ✅ green |
| 58-02-02 | 58-02 | 2 | DEFARG-04 (mapper gate relaxation) | unit | `./gradlew :kettle-mapper:test --tests '*DefaultArgumentMappingTest*' --tests '*KotlinToScala3MapperTest*'` | ✅ exists | ✅ green |
| 58-02-03 | 58-02 | 2 | DEFARG-04 (real JVM execution, interface member callable with default) | integration | `./gradlew :kettle-compiler-plugin:test --tests '*AbstractMemberDefaultArgumentAcceptanceTest*'` | ✅ exists | ✅ green |
| 58-03-01 | 58-03 | 1 | EXTRACT-07 (PermittedSubclasses threaded into KClassDecl) | unit | `./gradlew :kettle-metadata-frontend:test --tests '*PermittedSubclassesExtractionTest*'` | ✅ exists | ✅ green |
| 58-03-02 | 58-03 | 1 | EXTRACT-07 (precedence rule) | unit | `./gradlew :kettle-mapper:test --tests '*PermittedSubclassesPrecedenceTest*'` | ✅ exists | ✅ green |
| 58-03-03 | 58-03 | 1 | EXTRACT-07 (real JVM-17+ consumer-path library) | integration | `./gradlew :kettle-consumer:test --tests '*PermittedSubclassesDisagreementTest*' :kettle-testkit:test --tests '*PermittedSubclassesRealLibraryTest*'` | ✅ exists | ✅ green |
| 58-04-02 | 58-04 | 1 | FIDELITY-15 (nestedSpecsFor plain-class accessor) | unit (real-bytecode-backed) | `./gradlew :kettle-tasty-emitter:test --tests '*RuntimeBackingSpecTest*'` | ✅ exists | ✅ green |
| 58-04-03 | 58-04 | 1 | FIDELITY-15 (real JVM getX() execution) | integration | `./gradlew :kettle-compiler-plugin:test --tests '*NestedPlainClassPropertyAcceptanceTest*' :kettle-testkit:test --tests '*NestedPlainAccessorConsumerProofTest*'` | ✅ exists | ✅ green |
| 58-05-01 | 58-05 | 1 | DOCTOR-01 (KettleDoctorReport unit) | unit | `./gradlew :kettle-consumer-support:test --tests '*KettleDoctorReportTest*'` | ✅ exists | ✅ green |
| 58-06-03 | 58-06 | 2 | DOCTOR-01 (identical-shaped report, Gradle/sbt/Mill) | integration (per-tool) | `./gradlew :kettle-gradle-plugin:test --tests '*KettleDoctorCrossToolTest*'` (real sbt/Mill subprocess invocations inside) | ✅ exists | ✅ green |
| 58-07-01 | 58-07 | 3 | All four (no regression) | unit + integration | `./scripts/blanket-gate.sh` — both-legs real `check --rerun-tasks` | ✅ exists | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] DEFARG-04: a purpose-built Kotlin fixture (`interface Svc { fun bar(x: Int = 5): String }` + a
      concrete non-overriding implementor), compiled at ≥2 Kotlin/JVM target combinations, `javap -p -c`'d,
      both outputs committed as evidence (mirrors `39-02-defaultbridge-rung3-scala-3.9.0.txt`-style
      convention) BEFORE any mapper/emitter code changes land. — DONE: `AbstractMemberDefaultGroundTruthTest.kt`
      + `evidence/58-01-abstract-default-javap.txt` (58-01).
- [x] EXTRACT-07: confirmation of whether `examples/feature-showcase/kotlin-lib`'s `scala-consumer` genuinely
      routes through the metadata-frontend consumer path (vs. compiler-plugin path) — if not, a new minimal
      purpose-built JVM-17+-targeted sealed fixture (planner's discretion, either satisfies SC2). — DONE:
      real published-library measurement (http4k-core, JVM 17+) used instead (58-03).
- [x] EXTRACT-07: the new `KClassDecl.permittedSubclasses` (or similarly-named) field, its
      `MetadataClassExtractor` population call site, and its `SealedHierarchySynthesis`-adjacent
      precedence-rule consumption function — none exist yet. — DONE (58-03): `KClassDecl.permittedSubclasses`,
      `MetadataClassExtractor`, `SealedHierarchySynthesis.permittedSubclassesDisagreement`.
- [x] FIDELITY-15: a real, committed Kotlin fixture with a NESTED plain (non-data, non-case) class carrying
      at least one constructor `val` property, exercised through the derive → compile → JVM pipeline. — DONE:
      `Outer.Inner` fixture (58-04), plus the real, already-committed `kettle.nested.*` fixture jar.
- [x] DOCTOR-01: `KettleDoctorReport` (new file, `kettle-consumer-support`) and its unit tests; three new
      per-tool task/target definitions and their own fixture-project-backed acceptance tests. — DONE (58-05/
      58-06): `KettleDoctorReport.kt`, `gradle kettleDoctor`, `sbt kettleDoctor`, `mill kettleDoctor`,
      `KettleDoctorCrossToolTest`.
- [x] Framework install: none needed — JUnit 5 already wired in all four touched modules.

*Every item in this phase has at least one Wave 0 gap — this is genuinely new (if contained) engineering
work, not a pure verification phase.*

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (DOCTOR-01's sbt/Mill legs are real subprocess
integration tests, not manual steps, matching Phase 57's own BSP-probe precedent).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s (waived for real sbt/Mill subprocess legs per Phase 26/57 precedent)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-28
