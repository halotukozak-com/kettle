---
phase: 49
slug: ground-truth-spike-suspend-detection
status: draft
nyquist_compliant: false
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
| 49-01-01 | 01 | 1 | SUSPEND-01 (SC1/SC2) | integration | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendAbiGroundTruthTest'` | ❌ W0 | ⬜ pending |
| 49-02-01 | 02 | 1/2 | SUSPEND-01 (SC3/SC4) | differential/integration | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.SuspendDetectionDifferentialTest'` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Exact plan/wave numbering to be finalized by the planner; this table's Req/Test-Type/Command columns are
authoritative, Plan/Wave columns are provisional pending the actual plan split.*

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

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (both new test files above)
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
