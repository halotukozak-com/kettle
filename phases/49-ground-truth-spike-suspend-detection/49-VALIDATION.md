---
phase: 49
slug: ground-truth-spike-suspend-detection
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-23
---

# Phase 49 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (JUnit Platform), already the project-wide framework |
| **Config file** | none new — reuses `kettle-compiler-plugin/build.gradle.kts`'s existing `tasks.test { useJUnitPlatform() }` |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.Suspend*'` |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:test :kettle-metadata-frontend:test :kettle-model:test` |
| **Estimated runtime** | ~30-60 seconds (quick), ~3-5 minutes (full suite) |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.Suspend*'`
- **After every plan wave:** Run `./gradlew :kettle-compiler-plugin:test :kettle-metadata-frontend:test :kettle-model:test`
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** 60 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 49-01-01 | 01 | 1 | SUSPEND-01 (SC1) | integration | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendAbiGroundTruthTest'` | ❌ W0 | ⬜ pending |
| 49-01-02 | 01 | 1 | SUSPEND-01 (SC2) | integration | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendAbiGroundTruthTest'` | ❌ W0 | ⬜ pending |
| 49-01-03 | 01 | 1 | SUSPEND-01 (SC1/SC2 verdict) | doc/consistency | shell assertion over `evidence/49-01-suspend-abi-ground-truth.txt` + `49-VERDICT.md` | ❌ W0 | ⬜ pending |
| 49-02-01 | 02 | 1 | SUSPEND-01 (SC3) | differential/integration | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendDetectionDifferentialTest' --tests '*KModuleNormalizerTest*' --tests '*DifferentialEquivalenceTest*' --tests '*IrModuleExtractorTest*'` | ❌ W0 | ⬜ pending |
| 49-02-02 | 02 | 1 | SUSPEND-01 (SC4) | differential/integration | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendDetectionDifferentialTest'` | ❌ W0 | ⬜ pending |
| 49-02-03 | 02 | 1 | SUSPEND-01 (SC3/SC4 evidence) | doc/consistency | shell assertion over `evidence/49-02-suspend-detection.txt` | ❌ W0 | ⬜ pending |
| 49-03-01 | 03 | 2 | SUSPEND-01 (gate + scope) | gate | `./scripts/blanket-gate.sh` (both Scala legs) | ✅ exists | ⬜ pending |
| 49-03-02 | 03 | 2 | SUSPEND-01 (SC1-SC4 verdicts) | doc/consistency | shell assertion over `49-GATE-EVIDENCE.md` | ❌ W0 | ⬜ pending |
| 49-03-03 | 03 | 2 | SUSPEND-01 (bookkeeping) | doc/consistency | shell assertion over `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` | ✅ exists | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Finalized 2026-09-23 against the real plan split: 3 plans, 2 waves. 49-01 and 49-02 are both wave 1 (no
file overlap); 49-03 is wave 2 and depends on both. Every task carries an `<automated>` verify — the two
test-producing plans run real Gradle invocations, and the three document-producing tasks run shell
assertions over their own committed output, so no three consecutive tasks go without automated feedback.*

---

## Wave 0 Requirements

- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt` — new file,
  covers SUSPEND-01's SC1 (ABI shape invariance across sync-fast-path vs. genuinely-suspending fixtures) and
  SC2 (real `COROUTINE_SUSPENDED` accessor confirmation) verdict clauses
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendDetectionDifferentialTest.kt` — new
  file, covers SUSPEND-01's SC3 (both front-ends agree `isSuspend = true` on a real fixture) and SC4
  (suspend-function-TYPE scope-boundary pinning, both front-ends' distinct real classifier shapes) verdict
  clauses
- [ ] No new fixture directories, no new Gradle test-source-set wiring, no new shared `conftest`-equivalent —
  both new tests are ordinary standalone JUnit 5 classes reusing `KettleCompilation`/`MetadataModuleExtractor`,
  already-shared test support already present in `kettle-compiler-plugin/src/test`

---

## Manual-Only Verifications

*None — all four phase success criteria have automated, committed-test verification per
`49-RESEARCH.md`'s Validation Architecture section.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (both new test files above — 49-01 Task 1 creates
      `SuspendAbiGroundTruthTest.kt`, 49-02 Task 1 creates `SuspendDetectionDifferentialTest.kt`)
- [x] No watch-mode flags
- [x] Feedback latency < 60s for the per-task commands (49-03's blanket gate is a deliberate ~50-60 min
      phase gate, not a per-task sampling command)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved at planning time 2026-09-23 (plan split: 49-01/49-02 wave 1, 49-03 wave 2)
