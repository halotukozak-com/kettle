---
phase: 19
slug: consumer-side-feasibility-spike
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-09-04
---

# Phase 19 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.
> CSPIKE-01 is a **verdict**, not runtime behavior — its "tests" are the measurements that back the
> verdict. All leg-dimensioned rows run on **both** Scala 3 matrix legs (3.3.8 LTS + 3.8.4).

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`libs.junit.jupiter` = `org.junit.jupiter:junit-jupiter` `5.14.4`) + `junit-platform-launcher` `1.14.4` |
| **Config file** | none — per-module `tasks.test { useJUnitPlatform() }` (the new `kettle-metadata-frontend/build.gradle.kts` adds the same block, Wave 0) |
| **Quick run command** | `./gradlew :kettle-metadata-frontend:test :kettle-testkit:test -PscalaTestVersion=3.8.4` + the relevant `check*Purity` task |
| **Full suite command** | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `./gradlew build --continue -PscalaTestVersion=3.8.4` (strictly sequential — concurrent-Gradle-build hazard) |
| **Estimated runtime** | ~15 min per leg for the full gate; ~90 s for the quick run |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-metadata-frontend:test :kettle-testkit:test -PscalaTestVersion=3.8.4` + relevant `check*Purity`
- **After every plan wave:** full `./gradlew build --continue` on **both** legs (3.3.8 then 3.8.4, sequential); `git status --porcelain -- '*/src/main/*'` must be empty for `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`
- **Before `/gsd:verify-work` (closing plan / phase gate):** both-legs full gate green; `ConsumerJarProofTest` + `MetadataVersionGroundTruthTest` re-run `--rerun` green on both legs; `19-SPIKE-VERDICT.md` complete; `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` hand-verified before commit
- **Max feedback latency:** ~90 seconds (quick run)

---

## Per-Task Verification Map

*Task IDs are provisional — planner assigns final IDs. Rows map CSPIKE-01 sub-deliverables to measurements.*

| Sub-deliverable | Behaviour measured | Test Type | Automated Command | File Exists | Status |
|---|---|---|---|---|---|
| CSPIKE-01(a) | hand-built derived jar resolves + `-Werror` Scala 3 consumer **executes** a concrete value against it | rung-3 acceptance, both legs | `./gradlew :kettle-testkit:test --tests '*ConsumerJarProofTest' -PscalaTestVersion=3.3.8` (+`3.8.4`) | ❌ W0 | ⬜ pending |
| CSPIKE-01(a) | mismatched TASTY UUID → the loud dotty error | negative control | `*ConsumerJarProofTest` `@Test` asserting the error string | ❌ W0 | ⬜ pending |
| CSPIKE-01(a) | 3.8.4 has no standalone-`.tasty` classpath mode (bare `.tasty` ignored) | negative control, 3.8.4 only | `*ConsumerJarProofTest` `@Test`, 3.8.4 | ❌ W0 | ⬜ pending |
| CSPIKE-01(a) | `attribution.runtimeBacking.skipped` empty for the toy | acceptance assertion | `assertTrue(oracle.skipped.isEmpty())` in `*ConsumerJarProofTest` | ❌ W0 | ⬜ pending |
| CSPIKE-01(b) | `readLenient` on older / pinned / synthetic-too-new `mv` + `@Metadata`-stripped class → one diagnostic on too-new, located refusal on stripped, never abort | permanent ground-truth (ships, CI) | `./gradlew :kettle-metadata-frontend:test --tests '*MetadataVersionGroundTruthTest'` | ❌ W0 | ⬜ pending |
| CSPIKE-01(c/d/e) | the three audit tables (`KotlinDecls.kt` walk / source-of-truth matrix / `classfile/` audit) | paper deliverable | reviewed as `19-SPIKE-VERDICT.md` content | ❌ W0 | ⬜ pending |
| module topology | `kettle-metadata-frontend` resolves no compiler/Scala artifact | mechanical guard | `./gradlew :kettle-metadata-frontend:checkFrontendPurity` | ❌ W0 | ⬜ pending |
| module topology | `kettle-model` still resolves nothing on the extended denylist | mechanical guard | `./gradlew :kettle-model:checkModelPurity` | ✅ (denylist extended W0) | ⬜ pending |
| fixture hygiene | the toy fixture build has no `dev.kettle` | grep assertion | a `@Test` grepping the fixture `build.gradle.kts` / build output | ❌ W0 | ⬜ pending |
| regression | 0 `src/main` changes to `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` | full gate + `git status --porcelain -- '*/src/main/*'` | `./gradlew build --continue` both legs | ✅ existing suites | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-metadata-frontend/build.gradle.kts` — three deps (`kettle-model` + `kotlin-metadata-jvm` + `asm`), `useJUnitPlatform()`, `checkFrontendPurity` wired to `check`; `settings.gradle.kts` `include(":kettle-metadata-frontend")`
- [ ] `gradle/libs.versions.toml` — `kotlinMetadataJvm = "2.4.0"` + `kotlin-metadata-jvm` alias (+ `asm-tree` alias iff the `@Metadata`-read recipe needs it — settle in `MetadataVersionGroundTruthTest`)
- [ ] `kettle-model/build.gradle.kts` — `"kotlin-metadata"` + `"asm"` appended to `forbiddenModelArtifacts`
- [ ] `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` — the rung-3 harness (wraps `ScalaOracle`, exposes `attribution.runtimeBacking.skipped`)
- [ ] Toy fixture: `Point(val x: Int, val y: Int)` + `Box<T>(val value: T)` in a plain-kotlinc source set under `kettle-testkit` test fixtures, grep-asserted `dev.kettle`-free
- [ ] Spike test source set (`kettle-testkit` or `kettle-metadata-frontend`) — throwaway derived-jar assembler (composition of `CompanionClassWriter.addTastyAttributes` + `TastyAttributionPass` + hand-built `KModule` → unchanged mapper/emitter) + `ConsumerJarProofTest`
- [ ] `kettle-metadata-frontend/src/test/.../MetadataVersionGroundTruthTest.kt` + older/pinned/too-new/stripped metadata fixtures + the older-kotlinc mechanism (RESEARCH Open Q §1: try `-Xmetadata-version`, fall back to ASM-patching `mv` *down*, defer a real older-jar to Phase 22)
- [ ] `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md`
- [ ] Reader-ceiling constant (`const val` — `JvmMetadataVersion.LATEST_STABLE_SUPPORTED` for `kotlin-metadata-jvm 2.4.0`, pinned next to `kettleKotlinVersion` usage or in `kettle-metadata-frontend`)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| The go / adjust-scope / no-go verdict itself | CSPIKE-01 | A judgment call synthesizing all measurements — not machine-checkable | Read `19-SPIKE-VERDICT.md`: every CSPIKE-01 sub-deliverable (a–e) has a resolved answer with evidence; the GO/ADJUST/NO-GO call names exactly which requirements/phases move if not GO |
| The three audit tables' completeness | CSPIKE-01(c/d/e) | Coverage judgment (every `KotlinDecls.kt` field / every `classfile/` file present) | Cross-check the verdict's tables against `KotlinDecls.kt` and `ls kettle-tasty-emitter/.../classfile/` — no field or file unaccounted for |

---

## Validation Sign-Off

- [ ] All tasks have an `<automated>` verify command or a Wave 0 dependency
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify (the audit/verdict tasks pair with the purity-guard + regression checks)
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 90s (quick run)
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
