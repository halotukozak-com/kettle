---
phase: 26
slug: foundation-spikes-sbt-mill-scope-lock
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-07
---

# Phase 26 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. This is a **measurement spike** —
> "validation" = each probe genuinely ran and produced measured evidence attached to `26-SPIKE-VERDICT.md`.
> The probe tests ARE the validation; there is near-zero production code to regression-test. Derived
> directly from `26-RESEARCH.md` §"Validation Architecture".

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter) — `org.junit.jupiter`, already used repo-wide; `useJUnitPlatform()` in `kettle-gradle-plugin/build.gradle.kts` |
| **Config file** | none — Gradle handles it |
| **Quick run command** | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` |
| **Full suite command** | `./gradlew :kettle-gradle-plugin:test` (also proves the 30 existing consumer-transform tests still green — probes ADD, never modify) |
| **Estimated runtime** | probe tests ~2-10 min each (external `sbt`/`mill` first-run toolchain download); full module suite ~8-12 min |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.<ProbeClass>"` (the probe class the task touched).
- **After every plan wave:** `./gradlew :kettle-gradle-plugin:test` (full module suite — the existing 30 consumer-transform tests must stay green; probes never modify production code).
- **Before `/gsd:verify-work` / phase gate:** full `:kettle-gradle-plugin:test` green AND `26-SPIKE-VERDICT.md` complete with §1-4 each carrying measured evidence (or an explicit "probe could not run because X" finding).
- **Max feedback latency:** ~10 min (one external-tool probe).

---

## Per-Task Verification Map

*Task IDs provisional — planner assigns final IDs. All test files are Wave 0 (❌ W0).*

| Req | Behaviour | Test type | Automated command | File | Status |
|---|---|---|---|---|---|
| TSPIKE-01 | sbt scratch build resolves `kettle-consumer` in an isolated (hidden Ivy config) scope; `Compile`/`Runtime` fullClasspath contain the fixture jar but NOT `asm`/`kotlin-metadata`/`tasty` | integration (external sbt) | `--tests "*.SbtToolClasspathIsolationProbeTest"` | ❌ W0 | ⬜ |
| TSPIKE-01 | forked `ConsumerMain` from the isolated tool classpath produces a `.tasty`-carrying derived jar | integration | `*.SbtToolClasspathIsolationProbeTest` (2nd `@Test`) | ❌ W0 | ⬜ |
| TSPIKE-01 | hostile-neighbor: a conflicting global-plugin ASM present, isolated resolution + forked invoke unaffected | integration (negative control) | `*.SbtHostileNeighborProbeTest` | ❌ W0 | ⬜ |
| TSPIKE-01 | sbt 1.x plugin shell compiles on Scala 2.12; sbt 2.x shell compiles on Scala 3.8.4 OR captured failure OR recorded offline-blocked | integration (external sbt ×2 versions) | `*.SbtMajorVersionSplitProbeTest` | ❌ W0 | ⬜ |
| TSPIKE-01 | a 1.x-suffixed plugin coordinate fails `addSbtPlugin` resolution on a 2.x consumer build | integration (negative control) | `*.SbtMajorVersionSplitProbeTest` (2nd `@Test`) | ❌ W0 | ⬜ |
| TSPIKE-02 | byte-divergent `com.example:foo:1.0` in a prepended `file://` shadow repo — record which bytes resolve, clean cache | integration (external sbt, isolated `COURSIER_CACHE`) | `*.ShadowMavenRepoProbeTest` | ❌ W0 | ⬜ |
| TSPIKE-02 | checksum-mismatch variant — capture coursier hard-fail vs silent-wrong-jar | integration | `*.ShadowMavenRepoProbeTest` (2nd `@Test`) | ❌ W0 | ⬜ |
| TSPIKE-02 | warm-cache variant — original resolved first, shadow added second; record whether shadow ever wins | integration | `*.ShadowMavenRepoProbeTest` (3rd `@Test`) | ❌ W0 | ⬜ |
| support | Mill `runClasspath`/`resolvedMvnDeps` override compiles + runs on the chosen Mill line; returns `Seq[PathRef]` | integration (external mill) | `*.MillClasspathOverrideProbeTest` | ❌ W0 | ⬜ |
| TSPIKE-01/02 | `26-SPIKE-VERDICT.md` exists, mirrors `19-SPIKE-VERDICT.md` (numbered §1-4, `## Verdict:` + measured evidence + test-class index per section); §4 re-checks SBT-01..04 / MILL-01..03 wording | doc review (closing plan) | manual verdict-doc completeness check | ❌ W0 | ⬜ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Falsifiable Checks (the spike's real pass/fail — from `26-RESEARCH.md`)

**TSPIKE-01:**
- **FC-1.1** — sbt `export Compile/fullClasspath` + `export Runtime/fullClasspath` captured, exit 0;
  `grep -E 'asm-|kotlin-metadata|tasty'` over both = **0 hits**; the `dataEnumSealedFixture` jar IS present.
  Both dumps committed under the phase dir.
- **FC-1.2** — `sbt "show <toolClasspathKey>"` DOES list `asm` + `kotlin-metadata-jvm` (proves isolated-scope
  resolution actually happened — it just didn't leak into `Compile`/`Runtime`).
- **FC-1.3** — forked `ConsumerMain` (tool cp from FC-1.2) exits 0 and writes a jar containing a `*.tasty`
  entry + `kettle/dataenum/Money.class`. Zip entry listing committed.
- **FC-1.4** — hostile-neighbor: identical FC-1.1/FC-1.3 outcomes with a conflicting `asm` installed as a
  global sbt plugin dependency.
- **FC-1.5** — major-split: captured `scalaVersion` is `2.12.x` for `sbt.version=1.x` and `3.x` for `2.0.x`
  (or 2.x recorded environment-blocked with an authoritative cite); a 1.x-suffixed plugin artifact yields a
  captured "not found" on a 2.x consumer.
- **FC-1.6** — verdict §2 states `v1.3 Phase 27 targets sbt <major(s)>` + the measured reason.

**TSPIKE-02:**
- **FC-2.1** — clean-cache resolve: SHA-256 of the resolved `foo-1.0.jar` recorded and matched to either the
  shadow or the original source hash — verdict states which won.
- **FC-2.2** — mismatch variant: captured output is either a coursier checksum error (exit ≠ 0) OR a
  recorded silent-wrong-jar hash — both are valid measured outcomes.
- **FC-2.3** — warm-cache variant: resolved hash before vs after adding the shadow repo — recorded whether
  it ever changes.
- **FC-2.4** — verdict §3 states GO / NO-GO with the specific blocker; if NO-GO, explicitly confirms
  Phases 27/28 use separate classpath-task/target overrides.

**Phase gate:** `26-SPIKE-VERDICT.md` present with §1-4, each carrying measured evidence or an explicit
"probe could not run because X" finding; all `*ProbeTest` classes committed and green (an `assumeTrue`-skipped
launcher-absent case is acceptable — a swallowed download failure is NOT).

---

## Wave 0 Requirements

- [ ] `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtScratchProject.kt` — writes
  `build.sbt` / `project/build.properties` / `project/plugins.sbt` / `src/main/scala` to a `@TempDir`
  (mirror `KettleConsumerSampleProject`).
- [ ] `.../spike/MillScratchProject.kt` — writes `build.mill` (or `build.sc`) + `.mill-version`.
- [ ] `.../spike/LocalMavenRepoFixture.kt` — hand-builds a GAV jar + POM + `.sha1`/`.md5` to a `file://`
  dir, in both matching- and deliberately-mismatched-checksum modes.
- [ ] `.../spike/ExternalLauncher.kt` — `ProcessBuilder` wrapper: isolated `sbt.global.base` /
  `sbt.boot.directory` / `sbt.ivy.home` / `COURSIER_CACHE` per run, combined stdout+stderr capture,
  10-minute timeout, `{exitCode, output}` result object; `assumeTrue` guard when the launcher is absent.
- [ ] `.../spike/{SbtToolClasspathIsolationProbeTest, SbtHostileNeighborProbeTest,
  SbtMajorVersionSplitProbeTest, ShadowMavenRepoProbeTest, MillClasspathOverrideProbeTest}.kt`
  (+ optional `ShadowMavenRepoMillProbeTest.kt`).
- [ ] `kettle-gradle-plugin/build.gradle.kts` test task: add `-Dkettle.sbtLauncher` (default
  `/opt/homebrew/bin/sbt`, PATH fallback) and `-Dkettle.millLauncher`; `-Dkettle.dataEnumSealedFixture.jar`
  is already injected; keep the spike package non-parallel (`@Execution(SAME_THREAD)` or a dedicated tag)
  and raise the per-test timeout.
- [ ] Framework install: **none** — JUnit 5 already present.
- [ ] Scratch projects live in `@TempDir` (recommended — no `.gitignore` change) OR a repo-root `spikes/`
  (already effectively covered — `out/` is now gitignored; add `spikes/` if used).

---

## Manual-Only Verifications

| Behaviour | Requirement | Why manual | Instructions |
|---|---|---|---|
| `26-SPIKE-VERDICT.md` completeness (§1-4 each with measured evidence, §4 re-checks SBT/MILL requirement wording) | TSPIKE-01/02 | A verdict document's *judgement quality* (does §2 actually lock a major with a measured reason? does §4 flag reworded requirements?) is not grep-checkable | Closing plan + gsd-verifier read the verdict against `19-SPIKE-VERDICT.md`'s bar and the FC list above |

---

## Validation Sign-Off

- [x] All tasks have an `<automated>` verify command or a Wave 0 dependency — Wave 0 enumerates every
  net-new fixture/probe/test-task change.
- [x] Sampling continuity: no 3 consecutive tasks without automated verify (every probe plan ends in a
  `*ProbeTest` run).
- [x] Wave 0 covers all MISSING references — confirmed, no `MISSING` sentinel used.
- [x] No watch-mode flags.
- [x] Feedback latency bounded (~10 min per external-tool probe) — acceptable for this phase's
  external-build-tool nature, same latency class v1.2's nested-`GradleRunner` phases accepted.
- [x] `nyquist_compliant: true` set in frontmatter.

**Approval:** approved 2026-09-07 (derived directly from `26-RESEARCH.md` §"Validation Architecture";
research confidence MEDIUM-HIGH; the spike's whole purpose is that these probes are measured, not assumed —
a probe that cannot run in-environment is a recorded finding, never a silent skip).
