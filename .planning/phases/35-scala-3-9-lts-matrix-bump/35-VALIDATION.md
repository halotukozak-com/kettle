---
phase: 35
slug: scala-3-9-lts-matrix-bump
status: approved
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-12
---

# Phase 35 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 5.14.4 (`gradle/libs.versions.toml`), driven via Gradle's `test` task per module |
| **Config file** | No standalone JUnit config; per-module `build.gradle.kts` (`useJUnitPlatform()`), version knobs in `gradle.properties`/`gradle/libs.versions.toml` |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "TastyHeaderVersionTest" -PscalaTestVersion=3.9.0` |
| **Full suite command** | The full-blanket both-legs gate (all 8 modules, strictly sequential, `3.3.8` then `-PscalaTestVersion=3.9.0`) per `35-RESEARCH.md` "Code Examples" |
| **Estimated runtime** | ~ (both legs, all 8 modules) — matches Phase 34.1's own gate timing baseline |

---

## Sampling Rate

- **After every task commit:** Run the quick, single-class command on whichever leg the edit concerns.
- **After every plan wave:** Run the full both-legs blanket gate.
- **Before `/gsd:verify-work`:** Full suite must be green on both `3.3.8` and `3.9.0` legs.
- **Max feedback latency:** one full gate run per wave (no watch-mode; sequential-only builds per project constraint).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 35-01-01 | 01 | 1 | SCALA39-01 | smoke | `./gradlew -q printResolvedVersions -PscalaTestVersion=3.9.0` | ✅ mechanism exists | ⬜ pending |
| 35-01-02 | 01 | 1 | SCALA39-01 | smoke | `./gradlew :kettle-testkit:dependencies --configuration scalaOracle -PscalaTestVersion=3.9.0 \| grep -q 'scala3-compiler_3:3.9.0'` | ✅ mechanism exists | ⬜ pending |
| 35-02-01 | 02 | 1 | SCALA39-01 | unit | `./gradlew :kettle-tasty-emitter:test --tests "*TastyHeaderVersionTest*" -PscalaTestVersion=3.9.0` | ✅ file exists, edit only | ⬜ pending |
| 35-02-02 | 02 | 1 | SCALA39-01 | unit | `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test --tests "*ScalaOracleSmokeTest*" --tests "*ConsumerJarOracleSmokeTest*" --tests "*Scala3ShapeGroundTruthTest*" --tests "*StdlibSymbolsTest*" --tests "*ConsumerJarProofTest*" -PscalaTestVersion=3.9.0` | ✅ all files exist, edits only | ⬜ pending |
| 35-03-01 | 03 | 2 | SCALA39-02 | integration (full gate) | Full-blanket both-legs gate, reproduced verbatim in `35-RESEARCH.md` | ✅ existing gate | ⬜ pending |
| 35-03-02 | 03 | 2 | SCALA39-02 | acceptance (real-library, rung-3) | `examples/arrow-showcase/run.sh` then `scala-cli run examples/arrow-showcase/scala-consumer/Main.scala --scala 3.9.0` | ✅ existing fixture, CI wiring already parameterized | ⬜ pending |
| 35-03-03 | 03 | 2 | SCALA39-02 | manual-only (documentation/triage) | Update `.planning/research/post-v1.4-candidates.md` / `unsupported-construct-triage.md` by name if a 3.9-only residual is found | N/A | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Exact plan/task numbering above is the planner's expected shape per RESEARCH.md's own Phase Requirements → Test Map; the planner may adjust wave/task IDs to fit real dependency ordering — this table's REQUIREMENT ↔ TEST mapping is the binding contract, not the exact task-ID numbering.*

*Post-planning update (gsd-plan-checker, 2026-09-12): the planner produced 6 final plans (35-01..35-06,
2-3 tasks each) rather than this table's illustrative 3-plan sketch — SCALA39-01 lands in 35-01/02/03/04,
SCALA39-02 in 35-05, both ticked only by the closing plan 35-06. Every task across all 6 plans carries an
`<automated>` verify command (confirmed by manual inspection during plan-checking); no watch-mode or
full-E2E-only flags are used anywhere. See the individual 35-0N-PLAN.md files for the authoritative
per-task verification commands.*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements. Every test file this phase needs to touch already
exists (RESEARCH.md's Pitfall 2 hardcoded-literal catalog), and the real-library acceptance fixture
(`examples/arrow-showcase`) already exists with CI wiring already parameterized on `kettleScalaLatestVersion`.
No new test infrastructure, framework install, or fixture scaffolding is needed before implementation begins.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Any 3.9-only residual is documented and routed, not silently absorbed | SCALA39-02 | Documentation/triage judgment call, not a pass/fail test | If the full gate or the Arrow rung-3 run surfaces a NEW failure specific to 3.9.0 (not present on 3.3.8), name it in `.planning/research/post-v1.4-candidates.md` and/or `unsupported-construct-triage.md`, following this milestone's "route forward by name, never silently absorb" discipline |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies (confirmed by gsd-plan-checker across all 6 final plans)
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (none missing — all infra pre-exists)
- [x] No watch-mode flags
- [x] Feedback latency < one full gate run per wave
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-12 (gsd-plan-checker VERIFICATION PASSED)
