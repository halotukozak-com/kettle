---
phase: 136
slug: v2-11-residual-mechanical-cleanup
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-11-07
---

# Phase 136 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (junit-jupiter 5.14.4) on Gradle 9 multi-module; Kotlin 2.4 with `-Xreturn-value-checker=full` |
| **Config file** | per-module `build.gradle.kts` (no central JUnit config) |
| **Quick run command** | targeted `./gradlew :<module>:test --tests '*<Class>*' --rerun --no-build-cache --console=plain`, one module per invocation, ALWAYS inside a detached worktree (the main tree has a live concurrent writer) |
| **Full suite command** | per touched module `./gradlew :<module>:test --rerun --no-build-cache --continue --console=plain` in two detached worktrees (PHASE_BASE, PHASE_HEAD), then a per-testcase `cases.py` diff |
| **Estimated runtime** | targeted 2-30 min per plan (the kettle-testkit classes derive real jars); phase gate about 1-2 h per tree, trees run sequentially |

---

## Sampling Rate

- **After every task commit:** the targeted `--tests` run for the classes that task touched, plus a per-testcase diff against the plan's own pre-edit baseline
- **After 136-04 / 136-05 (reopened 2026-11-10):** both are zero-behavior refactors of test sources; verification is the grep gates plus a per-testcase CI comparison against the previous master run (no new tests, so the diff must be exactly empty)
- **After every plan wave:** 136-02's before/after per-testcase diff must be empty, and 136-03's may contain only its declared additions. 136-01 is WITHDRAWN and has no tasks.
- **Before `/gsd:verify-work`:** the phase-wide two-worktree gate in 136-03 Task 3 must pass for kettle-util, kettle-metadata-frontend, kettle-tasty-emitter, kettle-consumer and kettle-testkit
- **Max feedback latency:** about 30 min (kettle-testkit targeted classes)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 136-02-01 | 02 | 1 | DEDUP-10 | baseline | `:kettle-metadata-frontend:test`; `:kettle-consumer:test --tests '*PerUnitEmissionRobustnessTest*'`; `:kettle-testkit:test --tests '*ActualTypeAliasFixtureHygieneTest*'` (each `--rerun --no-build-cache`, in `$WT` at PHASE_BASE); `grep -cE '^PHASE_BASE: [0-9a-f]{40}' 136-02-SUMMARY.md` = 1 at plan end | ✅ | ⬜ pending |
| 136-02-02 | 02 | 1 | DEDUP-10 | compile + grep | `compileKotlin`/`compileTestKotlin` for kettle-metadata-frontend, kettle-consumer, kettle-testkit, kettle-tasty-emitter, kettle-compiler-plugin with `--rerun --no-build-cache`; 0 `ambiguity`/`Conflicting overloads`; `grep -cE '^private fun (ClassNode\.)?(classNodeOf|metadataAnnotation|reconstructMetadataAnnotation)\('` = 0 in PerUnitEmissionRobustnessTest.kt and ActualTypeAliasFixtureHygieneTest.kt | ✅ | ⬜ pending |
| 136-02-03 | 02 | 1 | DEDUP-10 | parity | the 3 baseline commands again; `mf.diff`, `consumer.diff`, `testkit.diff` all empty; residual census = 16 lines (12 from the 4 deferred files) | ✅ | ⬜ pending |
| 136-03-01 | 03 | 2 | TESTUTIL-01 | unit (TDD) | RED: `./gradlew :kettle-util:compileTestKotlin --rerun --no-build-cache` fails with `Unresolved reference ... assertThrows`; GREEN: `./gradlew :kettle-util:test --rerun --no-build-cache` gives AssertThrowsTest `tests="5"` 0 failures; checker probe `w:` present; POM/module.json diff empty | ❌ W0 (AssertThrowsTest.kt is written RED-first by this task) | ⬜ pending |
| 136-03-02 | 03 | 2 | TESTUTIL-01 | integration | `./gradlew :kettle-consumer:test --tests '*UtilTestFixturesConsumptionTest*' --rerun --no-build-cache` gives `tests="1"` 0 failures | ❌ (created by task) | ⬜ pending |
| 136-03-03 | 03 | 2 | DEDUP-09, DEDUP-10, TESTUTIL-01 | phase gate | per module m in {kettle-util, kettle-metadata-frontend, kettle-tasty-emitter, kettle-consumer, kettle-testkit}: `./gradlew :${m}:test --rerun --no-build-cache --continue` in `$WB` then `$WH`; `diff base-${m}.cases head-${m}.cases` contains only the 6 declared head-only PASS additions | ✅ | ⬜ pending |
| 136-04-01 | 04 | 3 | DEDUP-09 | grep + compile | `git grep -hE '^[[:space:]]*[^/* [:space:]].*URLClassLoader\(' -- ClassFileEditorTest.kt ModuleFacadeRuntimeBackingTest.kt` = 0 lines and `urlClassLoaderOf(` present; targeted `:kettle-tasty-emitter:test --tests '*ClassFileEditorTest*' --tests '*ModuleFacadeRuntimeBackingTest*'` (optional locally, authoritative in CI) | ✅ | ⬜ pending |
| 136-04-02 | 04 | 3 | DEDUP-09 | grep + parity | repo-wide `git grep -nE 'URLClassLoader\('` shows only `ClassLoading.kt` and the `DerivedStdlibSelfConsistencyTest.kt` KDoc mention; CI per-testcase PASS/FAIL/SKIP for ClassFileEditorTest, ModuleFacadeRuntimeBackingTest, RuntimeBackingPassTest identical to the previous master run | ✅ | ⬜ pending |
| 136-05-01 | 05 | 4 | DEDUP-10 | grep + compile | zero `fun (ClassNode.)?(classNodeOf\|metadataAnnotation\|reconstructMetadataAnnotation)(` in the 4 kettle-testkit consumer files; `classNodeWithCodeOf` still present; `:kettle-testkit:compileTestKotlin` zero `e:` and no `ambiguity`/`Conflicting overloads` | ✅ | ⬜ pending |
| 136-05-02 | 05 | 4 | DEDUP-10 | grep + compile | `MetadataFixtures.kt` has `MetadataReader.classNodeOf(bytes)` and no `ClassReader(bytes).accept`; `:kettle-metadata-frontend:compileTestKotlin` zero `e:` | ✅ | ⬜ pending |
| 136-05-03 | 05 | 4 | DEDUP-09, DEDUP-10 | closing | both closing greps clean (only `MetadataReader.kt` and the `MetadataFixtures.kt` delegates remain); CI per-testcase comparison empty for kettle-tasty-emitter (3 classes), kettle-testkit (4 classes), kettle-metadata-frontend; ticks applied only after this passes | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-util/src/test/kotlin/dev/kettle/util/AssertThrowsTest.kt`: 5 contract tests for TESTUTIL-01, written and observed failing (RED) inside 136-03 Task 1 before the helper exists

*DEDUP-09/DEDUP-10 (including 136-04/136-05) need no new tests. They are zero-behavior-change refactors pinned by existing tests plus before/after per-testcase diffs.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Deferred live-writer files are untouched | DEDUP-09, DEDUP-10, TESTUTIL-01 | Depends on the concurrent session's state, not on code | `git log --format=%s <PHASE_BASE>..HEAD -- ClassFileEditorTest.kt ModuleFacadeRuntimeBackingTest.kt RuntimeBackingPassTest.kt ContextReceiverTypesMeasurementTest.kt MultiFileClassGroundTruthTest.kt MultiFileFacadeFixtureTest.kt KotlinxDatetimeConsumerProofTest.kt ConsumerMainTest.kt` shows no `136-0N` commit; `deferred-items.md` has a `## Status at phase close` section |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 1800s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
