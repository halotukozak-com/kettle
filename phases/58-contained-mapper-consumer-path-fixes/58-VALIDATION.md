---
phase: 58
slug: contained-mapper-consumer-path-fixes
status: complete
nyquist_compliant: true
wave_0_complete: false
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
| 58-0X-0Y | TBD | 0 | DEFARG-04 (ground-truth spike) | ground-truth spike | `javap -p -c` against a purpose-built interface+default-param fixture, ≥2 Kotlin/JVM targets | ❌ W0 | ⬜ pending |
| 58-0X-0Y | TBD | TBD | DEFARG-04 (mapper gate relaxation) | unit | `./gradlew :kettle-mapper:test --tests '*Default*'` | ⚠️ partial (extend existing) | ⬜ pending |
| 58-0X-0Y | TBD | TBD | DEFARG-04 (real JVM execution, interface member callable with default) | integration | new/extended acceptance test in `kettle-compiler-plugin`/`kettle-testkit` | ❌ W0 | ⬜ pending |
| 58-0X-0Y | TBD | TBD | EXTRACT-07 (PermittedSubclasses threaded into KClassDecl) | unit | `./gradlew :kettle-metadata-frontend:test --tests '*Sealed*'` | ⚠️ partial (extend existing) | ⬜ pending |
| 58-0X-0Y | TBD | TBD | EXTRACT-07 (precedence rule) | unit | `./gradlew :kettle-mapper:test --tests '*Sealed*'` | ⚠️ partial (extend existing) | ⬜ pending |
| 58-0X-0Y | TBD | TBD | EXTRACT-07 (real JVM-17+ consumer-path library) | integration | reuse `feature-showcase/kotlin-lib`'s `Shape` hierarchy if routing confirmed, else new fixture | ❌ W0 | ⬜ pending |
| 58-0X-0Y | TBD | TBD | FIDELITY-15 (nestedSpecsFor plain-class accessor) | unit (real-bytecode-backed) | `./gradlew :kettle-tasty-emitter:test --tests '*Nested*'` | ⚠️ partial (extend existing) | ⬜ pending |
| 58-0X-0Y | TBD | TBD | FIDELITY-15 (real JVM getX() execution) | integration | new acceptance-test method in `kettle-testkit` | ❌ W0 | ⬜ pending |
| 58-0X-0Y | TBD | TBD | DOCTOR-01 (KettleDoctorReport unit) | unit | `./gradlew :kettle-consumer-support:test --tests '*Doctor*'` | ❌ W0 | ⬜ pending |
| 58-0X-0Y | TBD | TBD | DOCTOR-01 (identical-shaped report, Gradle/sbt/Mill) | integration (per-tool) | Gradle: `./gradlew :kettle-gradle-plugin:test --tests '*Doctor*'`; sbt/Mill: real fixture-project invocations, evidence transcripts committed | ❌ W0 | ⬜ pending |
| 58-0X-0Y | TBD | TBD | All four (no regression) | unit + integration | `./gradlew check` — existing DEFARG-01/02/03/sealed/nested-class/consumer-support suites stay green, zero assertion changes | ✅ exists | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] DEFARG-04: a purpose-built Kotlin fixture (`interface Svc { fun bar(x: Int = 5): String }` + a
      concrete non-overriding implementor), compiled at ≥2 Kotlin/JVM target combinations, `javap -p -c`'d,
      both outputs committed as evidence (mirrors `39-02-defaultbridge-rung3-scala-3.9.0.txt`-style
      convention) BEFORE any mapper/emitter code changes land.
- [ ] EXTRACT-07: confirmation of whether `examples/feature-showcase/kotlin-lib`'s `scala-consumer` genuinely
      routes through the metadata-frontend consumer path (vs. compiler-plugin path) — if not, a new minimal
      purpose-built JVM-17+-targeted sealed fixture (planner's discretion, either satisfies SC2).
- [ ] EXTRACT-07: the new `KClassDecl.permittedSubclasses` (or similarly-named) field, its
      `MetadataClassExtractor` population call site, and its `SealedHierarchySynthesis`-adjacent
      precedence-rule consumption function — none exist yet.
- [ ] FIDELITY-15: a real, committed Kotlin fixture with a NESTED plain (non-data, non-case) class carrying
      at least one constructor `val` property, exercised through the derive → compile → JVM pipeline.
- [ ] DOCTOR-01: `KettleDoctorReport` (new file, `kettle-consumer-support`) and its unit tests; three new
      per-tool task/target definitions and their own fixture-project-backed acceptance tests.
- [ ] Framework install: none needed — JUnit 5 already wired in all four touched modules.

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
