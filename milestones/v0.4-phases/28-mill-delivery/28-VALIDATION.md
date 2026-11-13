---
phase: 28
slug: mill-delivery
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-08
---

# Phase 28 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Derived directly from
> `28-RESEARCH.md` § "Validation Architecture". This is a PRODUCTION delivery phase (not a spike) — every
> requirement gets a real subprocess-`mill` integration test, no mocking, mirroring Phase 26's own harness
> and Phase 27's shipped discipline.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter) — same as every Phase 26/27 spike/delivery test; real subprocess `mill`/`os.proc` invocations, no mocking |
| **Config file** | `kettle-gradle-plugin/build.gradle.kts`'s existing `tasks.test` block (already wires `kettle.millLauncher`, `kettle.spikeEvidence.dir`, `kettle.deliveryEvidence.dir`, `kettle.consumerTool.classpath` system properties) — extend, don't replace |
| **Quick run command** | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.MillPlugin*"` |
| **Full suite command** | `./gradlew :kettle-gradle-plugin:test --rerun` (forced fresh, matching Phase 26/27's own phase-gate discipline) |
| **Estimated runtime** | ~10-20 min per targeted class (real Mill subprocess + first-run bootstrap costs); full suite 20-30 min — Phase 27's close showed this can run longer if the environment is under memory pressure from accumulated orphaned subprocesses; check for that before assuming a code defect |

---

## Sampling Rate

- **After every task commit:** targeted `--tests` run for the class(es) touched by that task.
- **After every plan wave:** `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` (the
  full spike + production sbt/Mill-delivery test set).
- **Before `/gsd:verify-work` / phase gate:** `./gradlew :kettle-gradle-plugin:test --rerun` (full module
  suite, forced fresh) — STRICTLY SEQUENTIALLY, never concurrent with another Gradle/sbt/Mill build (coursier
  cache, Ivy, sbt boot-directory, and Mill daemon contention, per this project's own repeatedly-hit hazard —
  now measured to also manifest as host memory exhaustion from leaked subprocesses over a long session,
  per `27-GATE-EVIDENCE.md` §5).
- **Max feedback latency:** ~10-20 min (one real Mill-subprocess-driven integration test, including a real
  Mill build of the plugin module itself where needed).

---

## Per-Task Verification Map

| Req | Behaviour | Test type | Automated command | File | Status |
|---|---|---|---|---|---|
| MILL-01 | One header-import + trait mixin substitutes BOTH `compileClasspath`/`runClasspath` on real Mill 1.0.6, inspecting actual target output | integration (real Mill subprocess) | `--tests "*MillPluginSubstitutionTest*"` | ❌ W0 | ⬜ |
| MILL-01 | Hostile-neighbor isolation holds against a real conflicting `mvnDeps` version despite Mill's persistent daemon (the phase's one genuinely open question — measured, not assumed to transfer from sbt) | integration (real Mill subprocess, real hostile-neighbor module) | `--tests "*MillPluginHostileNeighborTest*"` | ❌ W0 | ⬜ |
| MILL-02 | Second consecutive real Mill build is a genuine no-op, proven via Mill's own task-caching output/log (not wall-clock alone); derivation target returns a `Task.dest`-rooted `PathRef` | integration (real Mill subprocess, log/timestamp-based no-op proof) | `--tests "*MillPluginCacheNoOpTest*"` | ❌ W0 | ⬜ |
| MILL-03 | Real published `io.arrow-kt:arrow-core`, consumed via ONLY `with KettleModule`, compiles and executes on a real forked JVM producing the shared `ARROW_EXPECTED_RUN_OUTPUT` string | integration (real Mill subprocess, real Central resolution, real forked-JVM run) | `--tests "*MillPluginArrowValidationTest*"` | ❌ W0 | ⬜ |
| support | `kettle-mill-plugin`'s own resolved classpath never carries `kettle-consumer`/ASM/`kotlin-metadata-jvm`/`tasty-core` — mirrors 27-RESEARCH's "plugin's own classpath" open question, now for Mill | integration (real Mill classpath inspection on the plugin's own build) | new dedicated check, exact command a planning-time call | ❌ W0 | ⬜ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-mill-plugin/build.mill` + `.mill-version` (pinned `1.0.6-jvm`, the measured-working version —
  the `-jvm` suffix required on this Apple-Silicon dev machine, per Phase 26's own bootstrap correction) +
  `src/dev/kettle/mill/KettleModule.scala` — the real module; nothing exists yet.
- [ ] A new `ExternalLauncher`/`MillScratchProject` call-site capability: running a real Mill build against
  the REAL `kettle-mill-plugin/` directory (not a `@TempDir`), mirroring 27-01's `SbtPluginFixture` pattern —
  no code change needed to `ExternalLauncher.runMill` itself (already accepts any project dir per Phase 26),
  just a new test fixture using it against a real path.
- [ ] New JUnit test classes (`MillPluginSubstitutionTest`, `MillPluginHostileNeighborTest`,
  `MillPluginCacheNoOpTest`, `MillPluginArrowValidationTest` — exact naming a planning-time call) — none
  exist yet.
- [ ] A `kettle-mill-plugin`-local classpath-purity assertion for the plugin's own resolved dependencies —
  no Gradle-side purity gate can cover a non-Gradle, non-sbt module; needs a dedicated Mill-classpath-based
  check inside the new test suite, analogous to `SbtPluginPurityTest`.
- [ ] A concrete answer (not yet in hand — flagged by 28-RESEARCH as an open question) for the per-artifact
  `Task` decomposition shape MILL-02's fine-grained cache-invalidation bar needs — resolve during Wave 0/1,
  not assumed from a ready-made Mill idiom (none was found documented).
- [ ] Framework install: **none** — JUnit 5 already present, harness classes (`ExternalLauncher`,
  `MillScratchProject`, `LocalMavenRepoFixture`) already exist from Phase 26.

---

## Manual-Only Verifications

*All phase behaviors have automated verification via real subprocess Mill integration tests — no manual-only
verification needed. The one genuinely open research question (whether Mill's persistent daemon defeats
`Jvm.callProcess`'s documented isolation guarantee for a hostile-neighbor scenario) is itself covered by an
automated test above, not left as a manual check — if the measurement finds a real isolation gap, that is a
genuine architectural finding to surface plainly (mirroring 27-02's real `managedClasspath`-vs-
`dependencyClasspath` gap), not a reason to weaken the test into a manual one.*

---

## Validation Sign-Off

- [x] All tasks have an `<automated>` verify command or a Wave 0 dependency — Wave 0 enumerates every net-new
  module/fixture/test-class change, including the two genuinely open questions (isolation shape, cache
  decomposition shape) that must be resolved WITH measurement during execution, not assumed in planning.
- [x] Sampling continuity: no 3 consecutive tasks without automated verify.
- [x] Wave 0 covers all MISSING references — confirmed, no `MISSING` sentinel used.
- [x] No watch-mode flags.
- [x] Feedback latency bounded (~10-20 min per real-Mill-subprocess integration test) — acceptable for this
  phase's external-build-tool nature, same latency class Phase 26/27 accepted.
- [x] `nyquist_compliant: true` set in frontmatter.

**Approval:** approved 2026-09-08 (derived directly from `28-RESEARCH.md` § "Validation Architecture";
research confidence MEDIUM-HIGH; every MILL-0x requirement gets a real, never-mocked subprocess-Mill
integration test, mirroring Phase 26/27's "measured, not assumed" discipline — including the phase's one
genuinely open isolation question, which gets a real measurement rather than an assumed pass-through from
sbt's result).
