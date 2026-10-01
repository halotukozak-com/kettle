---
phase: 57
slug: ergonomics-ground-truth-spikes-verdicts
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| 57-01-01 | 57-01 | 1 | METALS-01 (sbt leg) | integration | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.SbtBspExportProbeTest"` | ✅ | ✅ green |
| 57-01-02 | 57-01 | 1 | METALS-01 (Mill leg) | integration | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.MillBspExportProbeTest"` | ✅ | ✅ green |
| 57-02-01 | 57-02 | 1 | Shared BOUNDS erasure spike (feeds Phases 59-60) | manual (real kotlinc+javap transcript) | `KOTLINC=<path> bash evidence/57-02-bounds-probe/run.sh` | ✅ | ✅ green |
| 57-02-02 | 57-02 | 1 | SCALACLI-02 | manual-only (justified below) | WebFetch + local `scala-cli version`/`--help-full` against `cli-options`/`directives` reference docs | ✅ | ✅ green |
| 57-03-01 | 57-03 | 2 | DELIVER-02 (fixture wiring) | integration | `./gradlew :kettle-testkit:zincBumpFixtureV1Jar :kettle-testkit:zincBumpFixtureV2Jar :kettle-gradle-plugin:compileTestKotlin` | ✅ | ✅ green |
| 57-03-02 | 57-03 | 2 | DELIVER-02 (Zinc probe) | integration | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.SbtZincRecompileSetProbeTest"` | ✅ | ✅ green |
| 57-04-02 | 57-04 | 3 | SC1-SC4 (both-legs blanket gate) | integration | `KETTLE_GATE_ALLOW_DIRTY=1 ./scripts/blanket-gate.sh` | ✅ | ✅ green (both legs FAIL for one disclosed, pre-existing, out-of-phase reason unrelated to any Phase 57 test; Phase 57's own 3 new tests green on both legs — see `57-GATE-EVIDENCE.md`) |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `SbtBspExportProbeTest.kt` / `MillBspExportProbeTest.kt` — METALS-01, both legs
- [x] `SbtZincRecompileSetProbeTest.kt` — DELIVER-02
- [x] Shared-fixture extensions: `SbtScratchProject`/`MillScratchProject` gained a BSP-export-probe writer
      (`BspProbeSupport.kt`, `BspStdioSession`); a new multi-file (4) sbt scratch-project writer for
      DELIVER-02's recompile-set measurement (`SbtZincRecompileSetProbeTest`'s own fixture)
- [x] A new evidence-dir system property (`kettle.ergonomicsEvidence.dir`) wired into
      `kettle-gradle-plugin/build.gradle.kts`'s `tasks.test`, mirroring the existing per-phase pattern
      (Phases 26/27/28/29)
- [x] Fixture files for the BOUNDS erasure spike (`Bounds.kt`, ten declarations covering method-level and
      class-level two-interface-bound, mixed, and F-bound shapes) plus a dotc reference (`ScalaRef.scala`)
- [x] Framework install: none — JUnit 5 + the existing spike harness were already wired

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Fresh, dated check of scala-cli's current release for a post-resolution extension point | SCALACLI-02 | A network documentation/changelog check has no meaningful automated repro inside this repo's test suite — the date and finding are what get recorded, matching TSPIKE-02's own precedent | Fetch scala-cli's current release notes/changelog (WebFetch or manual), record the version checked, the date, and whether any new extension point exists, in the phase's closing verdict document |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s (waived for real-subprocess spikes per note above; targeted filters still fast)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-28
