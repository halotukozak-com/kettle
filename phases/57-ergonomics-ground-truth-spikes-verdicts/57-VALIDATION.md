---
phase: 57
slug: ergonomics-ground-truth-spikes-verdicts
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-09-28
---

# Phase 57 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Kotlin — `kettle-gradle-plugin`'s existing `spike` test package (Phases 26-29's own scratch-project harness, reused not rebuilt) |
| **Config file** | `kettle-gradle-plugin/build.gradle.kts` `tasks.test` block (existing systemProperty wiring; extend with one new evidence-dir property for this phase) |
| **Quick run command** | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*Bsp*" --tests "dev.kettle.gradle.spike.*Zinc*"` |
| **Full suite command** | `./gradlew check --rerun-tasks --continue` (both Scala matrix legs, per this project's `scripts/blanket-gate.sh` convention) |
| **Estimated runtime** | Quick filter: a few minutes (real sbt/Mill subprocess spikes are not instant); full gate: matches Phase 46/55/56 precedent (~10+ min/leg) |

---

## Sampling Rate

- **After every task commit:** the specific new `*ProbeTest`/evidence-producing command for that task only
- **After every plan wave:** `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` (whole spike package, confirms no regression to shared Phase 26-29 harness files this phase extends)
- **Before `/gsd:verify-work`:** `./gradlew check --rerun-tasks --continue`, both Scala legs — even though this phase's production-code footprint should be zero/near-zero, confirms shared harness extensions didn't regress any pre-existing probe
- **Max feedback latency:** real subprocess spikes (sbt/Mill/kotlinc) are inherently slower than a unit test; budget a few minutes per targeted probe, not the strict 60s bar

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 57-0X-0Y | TBD | TBD | METALS-01 (sbt leg) | integration | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.SbtBspExportProbeTest"` | ❌ W0 | ⬜ pending |
| 57-0X-0Y | TBD | TBD | METALS-01 (Mill leg) | integration | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.MillBspExportProbeTest"` | ❌ W0 | ⬜ pending |
| 57-0X-0Y | TBD | TBD | DELIVER-02 | integration | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.SbtZincRecompileSetProbeTest"` | ❌ W0 | ⬜ pending |
| 57-0X-0Y | TBD | TBD | SCALACLI-02 | manual-only (justified below) | n/a | n/a | ⬜ pending |
| 57-0X-0Y | TBD | TBD | Shared BOUNDS erasure spike (feeds Phases 59-60) | manual-only or thin wrapper (planner discretion) | real `kotlinc`+`javap` transcript, or `:kettle-tasty-emitter:test --tests "*BoundsErasureGroundTruthTest*"` if wrapped | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `SbtBspExportProbeTest.kt` / `MillBspExportProbeTest.kt` — METALS-01, both legs
- [ ] `SbtZincRecompileSetProbeTest.kt` — DELIVER-02
- [ ] Shared-fixture extensions: `SbtScratchProject`/`MillScratchProject` gain a BSP-export-probe writer; a
      new multi-file (3+) sbt scratch-project writer for DELIVER-02's recompile-set measurement
- [ ] A new evidence-dir system property (e.g. `kettle.ergonomicsEvidence.dir`) wired into
      `kettle-gradle-plugin/build.gradle.kts`'s `tasks.test`, mirroring the existing per-phase pattern
      (Phases 26/27/28/29)
- [ ] Two-to-four small `.kt` fixture files for the BOUNDS erasure spike (method-level and class-level
      two-interface-bound shapes) — not yet in the repo
- [ ] Framework install: none — JUnit 5 + the existing spike harness are already wired

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Fresh, dated check of scala-cli's current release for a post-resolution extension point | SCALACLI-02 | A network documentation/changelog check has no meaningful automated repro inside this repo's test suite — the date and finding are what get recorded, matching TSPIKE-02's own precedent | Fetch scala-cli's current release notes/changelog (WebFetch or manual), record the version checked, the date, and whether any new extension point exists, in the phase's closing verdict document |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s (waived for real-subprocess spikes per note above; targeted filters still fast)
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
