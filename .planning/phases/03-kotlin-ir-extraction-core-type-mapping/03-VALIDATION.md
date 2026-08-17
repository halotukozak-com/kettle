---
phase: 3
slug: kotlin-ir-extraction-core-type-mapping
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-08-02
---

# Phase 3 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property               | Value                                                                                                                                      |
|------------------------|--------------------------------------------------------------------------------------------------------------------------------------------|
| **Framework**          | JUnit 5 (`junit-jupiter:5.14.4`, already the project-wide standard)                                                                        |
| **Config file**        | Per-module `tasks.test { useJUnitPlatform() }` (already present in every module's `build.gradle.kts`)                                      |
| **Quick run command**  | `./gradlew :kettle-compiler-plugin:test --tests "*<Feature>*"` (kctfork in-process, no Gradle-in-Gradle)                                   |
| **Full suite command** | `export JAVA_HOME=$(/usr/libexec/java_home -v 25) && ./gradlew build --continue` (both `-PscalaTestVersion` legs per Phase 1/2 convention) |

---

## Sampling Rate

- **After every task commit:** targeted `--tests "*<Feature>*"` run (kctfork tier, fast, no real `scalac` invocation
  where avoidable)
- **After every plan wave:** full `ScalaOracle`/`TastyInspector` acceptance tier for every feature touched in that wave,
  on the default Scala 3 leg
- **Before `/gsd:verify-work`:** full suite green on **both** `-PscalaTestVersion` legs (3.3.8 LTS + 3.8.4 latest),
  matching Phase 1/2's established discipline
- **Max feedback latency:** 120 seconds (matches Phase 1/2's relaxed budget for real-compiler-invoking tests)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type                                                      | Automated Command                                                              | File Exists | Status     |
|---------|------|------|-------------|----------------------------------------------------------------|--------------------------------------------------------------------------------|-------------|------------|
| 03-*-*  | TBD  | TBD  | TYPE-01     | integration (GradleRunner functional test)                     | `./gradlew :kettle-gradle-plugin:test --tests "*FunctionalTest*"`              | ❌ W0       | ⬜ pending |
| 03-*-*  | TBD  | TBD  | TYPE-01     | unit (kctfork, in-process)                                     | `./gradlew :kettle-compiler-plugin:test --tests "*PluginRegistrarTest*"`       | ❌ W0       | ⬜ pending |
| 03-*-*  | TBD  | TBD  | TYPE-02     | acceptance (ScalaOracle + TastyInspector)                      | `./gradlew :kettle-compiler-plugin:test --tests "*InheritanceAcceptanceTest*"` | ❌ W0       | ⬜ pending |
| 03-*-*  | TBD  | TBD  | TYPE-03     | acceptance (TastyInspector variance assertion)                 | `./gradlew :kettle-compiler-plugin:test --tests "*VarianceAcceptanceTest*"`    | ❌ W0       | ⬜ pending |
| 03-*-*  | TBD  | TBD  | TYPE-04     | acceptance (ScalaOracle consumer compile)                      | `./gradlew :kettle-compiler-plugin:test --tests "*TopLevelAcceptanceTest*"`    | ❌ W0       | ⬜ pending |
| 03-*-*  | TBD  | TBD  | TYPE-05     | acceptance, gated on object/companion ground-truth measurement | `./gradlew :kettle-compiler-plugin:test --tests "*ObjectAcceptanceTest*"`      | ❌ W0       | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*(Exact plan/wave/task breakdown TBD — filled in once gsd-planner creates PLAN.md files; this table sketches
requirement→test-type mapping from research, not final task IDs.)*

---

## Wave 0 Requirements

- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/PluginRegistrarTest.kt` — kctfork-based smoke test that
  the registrar loads and `generate()` runs without throwing; covers TYPE-01's in-process half
- [ ] `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleGradlePluginFunctionalTest.kt` — `GradleRunner`
  -based test against a small sample project; covers TYPE-01's real-build half
- [ ] `kettle-model` — no test infra exists yet at all (module is currently empty besides `.gitkeep`); needs its own
  `src/test` scaffold for the new intermediate/scala3tree data types
- [ ] Ground-truth measurement tests for generics-with-variance and object/companion TASTY shapes — new
  `TastyGroundTruthTest`-style fixtures in `kettle-tasty-emitter`, extending (not replacing) Phase 2's existing one
- [ ] Framework install: none needed — JUnit 5, kctfork, `tasty-query`, and `scala3-compiler` (via `ScalaOracle`) are
  all already resolvable from every relevant module's existing `build.gradle.kts`

*This phase builds on Phase 1's `kettle-testkit` harness and Phase 2's `kettle-tasty-emitter` primitives — no from-zero
Wave 0 needed for build infrastructure, only for the new extraction/mapper/general-pickler source files.*

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
