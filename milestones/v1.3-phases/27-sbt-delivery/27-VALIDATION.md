---
phase: 27
slug: sbt-delivery
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-07
---

# Phase 27 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Derived directly from
> `27-RESEARCH.md` § "Validation Architecture". This is a PRODUCTION delivery phase (not a spike) — every
> requirement gets a real subprocess-`sbt` integration test, no mocking, mirroring Phase 26's own harness
> and discipline.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter) — same as every Phase 26 spike test; real subprocess `sbt`/`Fork.java` invocations, no mocking |
| **Config file** | `kettle-gradle-plugin/build.gradle.kts`'s existing `tasks.test` block (already wires `kettle.sbtLauncher`, `kettle.spikeEvidence.dir`, `kettle.consumerTool.classpath` system properties) — extend, don't replace |
| **Quick run command** | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.SbtPlugin*"` |
| **Full suite command** | `./gradlew :kettle-gradle-plugin:test --rerun` (forced fresh, matching Phase 26's own phase-gate discipline) |
| **Estimated runtime** | ~10-20 min per targeted class (real sbt subprocess + first-run toolchain/publish costs); full suite 20-30 min |

---

## Sampling Rate

- **After every task commit:** targeted `--tests` run for the class(es) touched by that task.
- **After every plan wave:** `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` (the
  full spike + production sbt-delivery test set).
- **Before `/gsd:verify-work` / phase gate:** `./gradlew :kettle-gradle-plugin:test --rerun` (full module
  suite, forced fresh) — STRICTLY SEQUENTIALLY, never concurrent with another Gradle/sbt build (coursier/Ivy
  cache and sbt boot-directory contention, per this project's own repeatedly-hit hazard).
- **Max feedback latency:** ~10-20 min (one real sbt-subprocess-driven integration test, including a real
  `sbt publish` of the plugin itself where needed).

---

## Per-Task Verification Map

| Req | Behaviour | Test type | Automated command | File | Status |
|---|---|---|---|---|---|
| SBT-01 | Bare `addSbtPlugin(...)` line substitutes BOTH `Compile`/`Runtime` classpaths, inspecting actual resolved contents | integration (real sbt subprocess) | `--tests "*SbtPluginSubstitutionTest*"` | ❌ W0 | ⬜ |
| SBT-02 | Second consecutive real `sbt` invocation is a cache no-op (log/timestamp-based proof, not wall-clock alone) | integration (two real subprocess sbt invocations) | `--tests "*SbtPluginCacheNoOpTest*"` | ❌ W0 | ⬜ |
| SBT-03 | Hostile-neighbor classpath purity + genuine-fork proof, against a PUBLISHED plugin | integration (real subprocess, real hostile global plugin) | `--tests "*SbtPluginHostileNeighborTest*"` | ❌ W0 | ⬜ |
| SBT-04 | Real published Arrow, real JVM execution, via ONLY the new plugin | integration (real subprocess, real Central resolution) | `--tests "*SbtPluginArrowValidationTest*"` | ❌ W0 | ⬜ |
| support | The plugin's own resolved classpath (at `addSbtPlugin` time) never carries `kettle-consumer`/ASM/`kotlin-metadata-jvm`/`tasty-core` (27-RESEARCH's "plugin's own classpath" open question, measured not assumed) | integration (`sbt show Compile / dependencyClasspath` on the plugin's own build, or the consumer's meta-build) | new dedicated check, exact command a planning-time call | ❌ W0 | ⬜ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-sbt-plugin/build.sbt` + `project/build.properties` (pinned `sbt.version=1.10.7`, the
  measured-working version, NOT sbt's own `SbtPlugin` convention-plugin default of `1.5.8`) +
  `project/plugins.sbt` + `src/main/scala/dev/kettle/sbt/KettlePlugin.scala` — the real module; nothing
  exists yet.
- [ ] A new `ExternalLauncher`/`SbtScratchProject` call-site capability: running `sbt publish` against the
  REAL `kettle-sbt-plugin/` directory (not a `@TempDir`) — no code change needed to `ExternalLauncher` itself
  (its `runSbt(projectDir: Path, ...)` signature already accepts any path), just a new test fixture using it
  against a real path.
- [ ] New JUnit test classes (`SbtPluginSubstitutionTest`, `SbtPluginCacheNoOpTest`,
  `SbtPluginHostileNeighborTest`, `SbtPluginArrowValidationTest` — exact naming a planning-time call) — none
  exist yet.
- [ ] A `kettle-sbt-plugin`-local classpath-purity assertion for the plugin's own resolved dependencies — no
  Gradle-side purity gate (`checkConsumerPurity`-style) can cover a non-Gradle module; needs a dedicated
  `sbt show Compile / dependencyClasspath`-based check inside the new test suite.
- [ ] Framework install: **none** — JUnit 5 already present, harness classes (`ExternalLauncher`,
  `SbtScratchProject`, `LocalMavenRepoFixture`) already exist from Phase 26.

---

## Manual-Only Verifications

*All phase behaviors have automated verification via real subprocess sbt integration tests — no manual-only
verification needed. The one genuinely open research question (whether the plugin's-own-classpath-safety
reasoning holds under a real published+`addSbtPlugin`'d artifact) is itself covered by an automated test
above, not left as a manual check.*

---

## Validation Sign-Off

- [x] All tasks have an `<automated>` verify command or a Wave 0 dependency — Wave 0 enumerates every net-new
  module/fixture/test-class change.
- [x] Sampling continuity: no 3 consecutive tasks without automated verify.
- [x] Wave 0 covers all MISSING references — confirmed, no `MISSING` sentinel used.
- [x] No watch-mode flags.
- [x] Feedback latency bounded (~10-20 min per real-sbt-subprocess integration test) — acceptable for this
  phase's external-build-tool nature, same latency class Phase 26 accepted.
- [x] `nyquist_compliant: true` set in frontmatter.

**Approval:** approved 2026-09-07 (derived directly from `27-RESEARCH.md` § "Validation Architecture";
research confidence MEDIUM-HIGH; every SBT-0x requirement gets a real, never-mocked subprocess-sbt
integration test, mirroring Phase 26's own "measured, not assumed" discipline now applied to production
code).
