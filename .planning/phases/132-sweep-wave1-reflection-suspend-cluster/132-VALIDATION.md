---
phase: 132
slug: sweep-wave1-reflection-suspend-cluster
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-11-09
---

# Phase 132 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

Phase 132 sweeps four real, published Kotlin/JVM libraries (Ktor's server routing DSL, MockK, clikt,
arrow-fx-coroutines) through the real production `DerivedJarAssembler` pipeline, each landing a real,
value-asserted JVM smoke test on the single Scala leg this project builds today, per the locked
`131-ACCEPTANCE-TEMPLATE.md` floor and the v2.12 Rule-1/Rule-3 scope override (any real engine gap found is
disclosed in `docs/FEATURE_PARITY.md`, never fixed inline). This file is a DRAFT written by the planner —
every status below is `⬜ pending` until the real plan-checker and the real test runs confirm it; only Plan
132-05's own closing task may flip `status`/`nyquist_compliant`/`wave_0_complete`/`Approval` to their final
values, and only after Plans 132-01 through 132-04 (and its own Task 1-2) have actually run green (or their
honest PARTIAL/BLOCKED outcome is recorded).

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (JUnit Platform), via `kettle-testkit`'s existing `tasks.test { useJUnitPlatform() }` |
| **Config file** | `kettle-testkit/build.gradle.kts` (the 9 probes already exist from Phase 131, commit `79b96e15`; this phase adds a NEW `ktorGlueFixture` source set in Plan 132-01 and, conditionally, a JEP 451 `jvmArgs` line in Plan 132-02 — no other build-script change) |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.<ClassName>' --rerun --info --console=plain` |
| **Full suite command** | `./gradlew :kettle-testkit:test` (this module's full suite; the project-wide blanket gate is reserved for Phase 134) |
| **Estimated runtime** | ~2-5 min per filtered single-class run; ~15-25 min for the full `kettle-testkit:test` suite (unchanged scope from prior waves, 4 new classes added) |

Single Scala leg only (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`). Never add
`-PscalaTestVersion`.

Plans run strictly SEQUENTIALLY in one working tree (132-01 → 132-02 → 132-03 → 132-04 → 132-05), never in
parallel worktrees, because every plan's own verify command runs `./gradlew :kettle-testkit:test`, sharing
`build/`/`.gradle` state, and Plan 132-01 is the only one that edits `kettle-testkit/build.gradle.kts`.

---

## Sampling Rate

- **After every task commit:** the task's own filtered single-class `--tests` run (per each plan's own
  `<verify><automated>` command).
- **After every plan wave:** wave 1 = 132-01 (Ktor); wave 2 = 132-02 (MockK); wave 3 = 132-03 (clikt); wave 4
  = 132-04 (arrow-fx-coroutines); wave 5 = 132-05 (collision check, gate evidence, disclosure, close).
- **Before `/gsd:verify-work`:** `./gradlew :kettle-testkit:test` (full module suite) green, plus
  `132-GATE-EVIDENCE.md` and the `docs/FEATURE_PARITY.md` disclosure (or its honest absence) both present.
- **Max feedback latency:** ~5 minutes (one filtered class run).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 132-01-01 | 01 | 1 | COMMUNITY2-02 | build (fixture compile) | `./gradlew :kettle-testkit:compileKtorGlueFixtureKotlin --console=plain`; `grep -cF 'sourceSets.create("ktorGlueFixture")' kettle-testkit/build.gradle.kts` = 1 | ❌ Wave 0 (new source set + fixture file) | ⬜ pending |
| 132-01-02 | 01 | 1 | COMMUNITY2-02 | integration (real derive + real -Werror compile + real JVM execution) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.KtorServerCoreRealLibraryConsumerProofTest' --rerun --console=plain` | ❌ Wave 0 (new test file) | ⬜ pending |
| 132-02-01 | 02 | 2 | COMMUNITY2-04 | integration | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.MockkRealLibraryConsumerProofTest' --rerun --info --console=plain` | ❌ Wave 0 (new test file) | ⬜ pending |
| 132-02-02 | 02 | 2 | COMMUNITY2-04 | environment spike (JEP 451) + integration | same filtered command, re-run after the spike's own decision; `java -version` recorded | ❌ Wave 0 (depends on 132-02-01's own test file) | ⬜ pending |
| 132-03-01 | 03 | 3 | COMMUNITY2-06 | integration (front-end health) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.CliktRealLibraryConsumerProofTest' --rerun --console=plain` | ❌ Wave 0 (new test file) | ⬜ pending |
| 132-03-02 | 03 | 3 | COMMUNITY2-06 | integration (delegated-property DSL round trip) | same filtered command (2 tests total) | ❌ Wave 0 (same file, Task 2 extends it) | ⬜ pending |
| 132-04-01 | 04 | 4 | COMMUNITY2-08 | integration (front-end health + ExitCase) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.ArrowFxCoroutinesRealLibraryConsumerProofTest' --rerun --console=plain` | ❌ Wave 0 (new test file) | ⬜ pending |
| 132-04-02 | 04 | 4 | COMMUNITY2-08 | integration (parZip + CountDownLatch, suspend bridge) | same filtered command (4 tests total) | ❌ Wave 0 (same file, Task 2 extends it) | ⬜ pending |
| 132-05-01 | 05 | 5 | COMMUNITY2-02/04/06/08 (SC5) | integration (4-library collision check) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Wave1CollisionTest' --rerun --console=plain` | ❌ Wave 0 (new test file) | ⬜ pending |
| 132-05-02 | 05 | 5 | COMMUNITY2-02/04/06/08 | documentation / inspection | `grep -cF '| Library | Verdict |' 132-GATE-EVIDENCE.md`; disclosure cross-check against `docs/FEATURE_PARITY.md` (or its honest absence) | ❌ Wave 0 (new evidence file) | ⬜ pending |
| 132-05-03 | 05 | 5 | COMMUNITY2-02/04/06/08 | bookkeeping | tick-rule greps against REQUIREMENTS.md/ROADMAP.md; `nyquist_compliant: true`/`wave_0_complete: true` in this file; STATE.md Current Position names Phase 132's close state | ❌ Wave 0 (this plan's own closing task) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-testkit/src/ktorGlueFixture/kotlin/kettle/ktorglue/KtorGlue.kt` — new plain-kotlinc glue fixture (plan 132-01 Task 1).
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KtorServerCoreRealLibraryConsumerProofTest.kt` (plan 132-01 Task 2) — covers COMMUNITY2-02.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MockkRealLibraryConsumerProofTest.kt` (plan 132-02) — covers COMMUNITY2-04.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CliktRealLibraryConsumerProofTest.kt` (plan 132-03) — covers COMMUNITY2-06.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowFxCoroutinesRealLibraryConsumerProofTest.kt` (plan 132-04) — covers COMMUNITY2-08.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Wave1CollisionTest.kt` (plan 132-05 Task 1) — covers SC5.
- [ ] `.planning/phases/132-sweep-wave1-reflection-suspend-cluster/132-GATE-EVIDENCE.md` (plan 132-05 Task 2) — per-wave evidence shape.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Any `docs/FEATURE_PARITY.md` disclosure reads correctly and matches the owning plan's own measured finding | COMMUNITY2-02/04/06/08 | Prose fidelity against a real measured gap, beyond what a phrase grep proves | Read the new bullet/row against the cited plan's own SUMMARY and `132-GATE-EVIDENCE.md` row |
| The MockK `internalMockk` reification finding and the JEP 451 spike outcome are recorded honestly, neither forced to a predetermined answer | COMMUNITY2-04 | A genuine empirical measurement this plan deliberately does not assume ahead of time | Read 132-02's own SUMMARY and `132-GATE-EVIDENCE.md`'s dedicated subsections |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 6 min
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
