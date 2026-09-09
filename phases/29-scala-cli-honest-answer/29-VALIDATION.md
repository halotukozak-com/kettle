---
phase: 29
slug: scala-cli-honest-answer
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-09
---

# Phase 29 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Derived directly from
> `29-RESEARCH.md` § "Validation Architecture". This phase's own falsifiable bar (ROADMAP SC3) is a real
> subprocess `scala-cli export` step feeding the existing real subprocess sbt/Mill integration-test harness
> — no mocking anywhere, mirroring Phase 27/28's own shipped discipline.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter) — the SAME harness Phase 26/27/28 already use; real subprocess `scala-cli`/`sbt`/`mill` invocations, no mocking |
| **Config file** | `kettle-gradle-plugin/build.gradle.kts`'s existing `tasks.test` block — extend with one new `kettle.scalaCliLauncher` system property (default `/opt/homebrew/bin/scala-cli`) + one new evidence-dir property pointing at `.planning/phases/29-scala-cli-honest-answer/evidence/` |
| **Quick run command** | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.ScalaCli*"` |
| **Full suite command** | `./gradlew :kettle-gradle-plugin:test --rerun` (forced fresh, matching Phase 27/28's own phase-gate discipline) |
| **Estimated runtime** | ~10-20 min per targeted class (real scala-cli export + real sbt/Mill subprocess bootstrap costs); full suite 30-40 min per Phase 28's own measured close-gate timings |

---

## Sampling Rate

- **After every task commit:** targeted `--tests` run for the class(es) touched by that task.
- **After every plan wave:** `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` (the
  full spike + production sbt/Mill/scala-cli delivery test set).
- **Before `/gsd:verify-work` / phase gate:** `./gradlew :kettle-gradle-plugin:test --rerun` (full module
  suite, forced fresh) — STRICTLY SEQUENTIALLY, never concurrent with another Gradle/sbt/Mill/scala-cli
  build (this project's own repeatedly-hit hazard).
- **Max feedback latency:** ~10-20 min (one real scala-cli-export-then-sbt/Mill-subprocess-driven
  integration test).

---

## Per-Task Verification Map

| Req | Behaviour | Test type | Automated command | File | Status |
|---|---|---|---|---|---|
| SCALACLI-01 | A real scala-cli project with a plain Kotlin dependency, exported via `scala-cli export --sbt`, with `kettle-sbt-plugin` applied to the exported project, compiles a TASTY-only construct and executes it on a real forked JVM (`KETTLE-SCALACLI-RUN=8`) | integration (real scala-cli + real sbt subprocess) | `--tests "*ScalaCliExportSbtTest*"` | ❌ W0 | ⬜ |
| SCALACLI-01 | The same, exported via `scala-cli export --mill`, with `kettle-mill-plugin` applied (`KETTLE-SCALACLI-MILL-RUN=8`) — both redirect paths proven, not just one, since 29-RESEARCH already measured both working | integration (real scala-cli + real Mill subprocess) | `--tests "*ScalaCliExportMillTest*"` | ❌ W0 | ⬜ |
| SCALACLI-01 | `docs/USAGE.md`'s existing scala-cli section states the architectural reason + gives the concrete `scala-cli export --sbt\|--mill` redirect, with the "not yet proven" caveat removed and the two real measured pitfalls (sbt.version pin, .mill-version pin) documented | doc check | `grep` assertions on `docs/USAGE.md` content | ❌ W0 | ⬜ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `ExternalLauncher.runScalaCli(...)` + a `kettle.scalaCliLauncher` system property + a
  `recordScalaCliEvidence` helper — new functions in the existing `ExternalLauncher.kt`, mirroring
  `runSbt`/`runMill` and `recordDeliveryEvidence`/`recordMillEvidence`. Nothing exists yet.
- [ ] `kettle-gradle-plugin/build.gradle.kts`'s `tasks.test` block wired with the new system property +
  evidence-dir property.
- [ ] `ScalaCliExportSbtTest.kt` (and `ScalaCliExportMillTest.kt`) — new JUnit test classes; none exist yet.
  Each: write a minimal scala-cli project depending on the published `kettle-dataenum-fixture` local-repo
  coordinate → real `scala-cli export --sbt`/`--mill` → hand-patch the exported project's version pin
  (`sbt.version` 2.0.1→1.10.7 for sbt; `.mill-version` 1.1.7→1.0.6 for Mill, per 29-RESEARCH's own measured
  pitfalls) + add the Kettle plugin declaration → real `sbt`/`mill` compile+run → assert the
  `KETTLE-SCALACLI-*-RUN=8` marker.
- [ ] Framework install: **none** — JUnit 5 already present, harness classes (`ExternalLauncher`,
  `SbtPluginFixture`, `MillPluginFixture`, `LocalMavenRepoFixture`) already exist from Phase 26/27/28.

---

## Manual-Only Verifications

*All phase behaviors have automated verification via real subprocess scala-cli/sbt/Mill integration tests —
no manual-only verification needed. The documentation-content check (does `docs/USAGE.md` state the honest
answer plainly) is covered by grep assertions above, not left as a manual read.*

---

## Validation Sign-Off

- [x] All tasks have an `<automated>` verify command or a Wave 0 dependency — Wave 0 enumerates every net-new
  harness/test-class/docs change.
- [x] Sampling continuity: no 3 consecutive tasks without automated verify.
- [x] Wave 0 covers all MISSING references — confirmed, no `MISSING` sentinel used.
- [x] No watch-mode flags.
- [x] Feedback latency bounded (~10-20 min per real-scala-cli-export-then-subprocess integration test) —
  acceptable, same latency class Phase 26/27/28 accepted.
- [x] `nyquist_compliant: true` set in frontmatter.

**Approval:** approved 2026-09-09 (derived directly from `29-RESEARCH.md` § "Validation Architecture";
research confidence HIGH — both the sbt and Mill export-then-retrofit paths were already measured working
end to end in this exact research session, real `KETTLE-SCALACLI-RUN=8`/`KETTLE-SCALACLI-MILL-RUN=8` forked-
JVM output produced for both. SCALACLI-01 gets real, never-mocked subprocess integration tests for both
documented redirect paths, mirroring Phase 26/27/28's "measured, not assumed" discipline).
