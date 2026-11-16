---
phase: 163-test-enable-01-launcher-tests
verified: 2026-11-16
status: partial
score: 4/5 goal parts verified; Kotlin/Native probe intentionally left off
---

# Phase 163 Verification: TEST-ENABLE-01

Goal (roadmap): install the launchers on the runners, re-enable the 16 test classes and the `kotlin-native` probe, run them as a nightly or labelled-runner job. Checked against origin/main 27f487d3d. No Gradle run.

| Part | Status | Evidence |
|------|--------|----------|
| Launchers installed on long runners, documented | VERIFIED (by record) | 163-RESULT.md table (sbt 1.10.7, Mill 0.12.5, scala-cli 1.19.0, installed by the user). docs/contributing/ci.md "Build-tool launchers" section on main (path moved from the planned `docs/CI.md`). I cannot inspect the runners; the green run below is the indirect proof. |
| Guard test and `external-launcher` tag gate | VERIFIED | `kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/spike/ExternalLauncherTagGuardTest.kt` and `ExternalLauncher.kt` on main; the guard fails if a `@Disabled` remains. No `@Disabled` in kettle-gradle-plugin tests except the guard's own text. 18 files reference `external-launcher` (roadmap said 16 classes; count differs, the guard and the 91-test report make this acceptable but I did not reconcile the number). PR #58 (merge c6c8450ec) on main. |
| Nightly/dispatch workflow | VERIFIED | `.github/workflows/external-tools.yml` on main: cron `41 2 * * *`, `runs-on: vars.CI_LONG_RUNNER`, runs `-PexternalLaunchers=true`. PR #80 (merge 4e5ee8a85) on main; launcher-suite fixes PR #96 (a6ab98d28). |
| Recorded green run | VERIFIED | Dispatch run 43729808420 (branch fix/external-launcher-suites, head 6e27dcb6): success, 39 classes / 91 tests / 0 skipped / 0 failures per 163-RESULT.md. After the fixes merged, the scheduled run 43846384497 (2026-11-16, head 4bef8155d, which is an ancestor of main) concluded success, job `launcher suites`. This closes the "confirmation on main" item that 163-RESULT.md left open. An earlier dispatch on main (43725857075) failed on two test bugs, fixed in PR #96. I did not open the report artifact of the scheduled run to recount tests or skips. |
| Kotlin/Native probe re-enabled | NOT DONE (by decision) | Decision `p163-native-probe: off` in 163-RESULT.md. `kettle-gradle-plugin/build.gradle.kts` still excludes tag `kotlin-native` unless `-PkmpNativeProbe=true`; external-tools.yml has an opt-in `NATIVE_PROBE_ARG` path, but I saw no run using it. Roadmap Phase 164 plan 164-05 lists the hosted-runner native probe, so this remainder is tracked there. |

## Gaps
- Native probe is not enabled in any scheduled run; the goal text asked for it, the user decision deferred it. Treat as deferred to Phase 164-05, not as a defect of the delivered work.
- Class count (16 in roadmap vs 18 files referencing the tag) not reconciled.
- Scheduled-run test counts and skip count not independently confirmed.
- Roadmap, summaries and RESULT cite `docs/CI.md`; the file is `docs/contributing/ci.md`.
