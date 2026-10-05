---
phase: 70
slug: ground-truth-spike-real-gradle-kmp-build
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-06
---

# Phase 70 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), already the sole test framework in `kettle-gradle-plugin`/`kettle-metadata-frontend` |
| **Config file** | per-module `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no separate JUnit config file |
| **Quick run command** | `./gradlew :kettle-gradle-plugin:test --tests 'dev.kettle.gradle.KettleKmpGroundTruth*' --console=plain` |
| **Full suite command** | `./gradlew :kettle-gradle-plugin:test --console=plain` and `./gradlew :kettle-metadata-frontend:test --console=plain` (module-scoped); `scripts/blanket-gate.sh` (or equivalent) for the closing-plan full-project gate, per the Phase 49 precedent |
| **Estimated runtime** | ~30–90s single targeted test; real `./gradlew`/GradleRunner KMP builds are slower than kctfork in-process compiles, so avoid re-running the full module suite per task commit |

---

## Sampling Rate

- **After every task commit:** Run the single new/affected test class only, targeted via `--tests`.
- **After every plan wave:** Run `./gradlew :kettle-gradle-plugin:test --console=plain` (and `:kettle-metadata-frontend:test` if SC4 lands there).
- **Before `/gsd:verify-work`:** Full-project gate (`scripts/blanket-gate.sh` or equivalent) must be green, both Scala matrix legs — per Phase 49's own closing-plan precedent.
- **Max feedback latency:** ~90 seconds (single targeted test).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 70-01-* | 01 | 0 | KMP-01 (SC1) | integration (GradleRunner, real build) | `./gradlew :kettle-gradle-plugin:test --tests '*KettleKmpGroundTruthTest*'` | ❌ W0 — new `KettleKmpSampleProject` support object + new test class | ⬜ pending |
| 70-01-* | 01 | 0 | KMP-01 (SC2) | integration (GradleRunner, real build, dual-target) | same test class, additional `@Test` | ❌ W0 — same new file, additional case | ⬜ pending |
| 70-01-* | 01 | 0 | KMP-01 (SC3) | integration (same real `BuildResult`, task-graph assertions) | same test class, assertions against the SC2 build's `BuildResult` | ❌ W0 — same new file | ⬜ pending |
| 70-02-* | 02 | 0/1 | KMP-01 (SC4) | integration (detached Gradle configuration resolving real jars + `MetadataReader.readMetadataLenient`) | new test in `kettle-metadata-frontend` (or a probe in `kettle-gradle-plugin`, exact module per plan) | ❌ W0 — new detached configuration + new test | ⬜ pending |
| 70-03-* | 03 | 2 | KMP-01 (all SC) | verdict + full gate | full-project gate run; `70-GATE-EVIDENCE.md` written; `KMP-01` tick call | derived | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleKmpSampleProject.kt` — new sample-project writer (single-target `jvm()`-only and dual-target `jvm()`+non-JVM variants), analogous to the existing `KettleSampleProject.kt`.
- [ ] `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthTest.kt` (name per plan) — covers SC1/SC2/SC3.
- [ ] A metadata-version-skew probe (SC4) — new detached Gradle configuration resolving `kotlinx-atomicfu-jvm`/`kotlinx-serialization-core-jvm`/`ktor-client-core-jvm`, plus a test driving `MetadataReader.readMetadataLenient` against each (scope: EXTRACT-04's own lenient-read mechanism only — full end-to-end consumption is Phase 72/KMP-06's job, not this phase's).
- [ ] No new test framework/config needed — existing JUnit 5 + Gradle TestKit setup already covers this phase's test shape.
- [ ] A `kotlin.native`-toolchain-presence guard (`assumeTrue`, mirroring the existing `kettle.sbtLauncher`/`kettle.millLauncher` pattern) for SC2/SC3's non-JVM target, OR substituting a lighter target (`js()`) if the plan judges the Kotlin/Native toolchain unreliable in the executing sandbox — an explicit planner decision, not a silent default either way.

*No manual-only verifications — every success criterion maps to an automated, real-build/real-jar test.*

---

## Manual-Only Verifications

*None — all phase behaviors (SC1–SC4) have automated verification via real GradleRunner builds and real resolved jars.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (`KettleKmpSampleProject.kt`, `KettleKmpGroundTruthTest.kt`, SC4 probe)
- [ ] No watch-mode flags
- [ ] Feedback latency < 90s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
