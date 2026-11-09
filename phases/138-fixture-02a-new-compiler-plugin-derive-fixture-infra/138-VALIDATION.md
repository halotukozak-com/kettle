---
phase: 138
slug: fixture-02a-new-compiler-plugin-derive-fixture-infra
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-11-08
---

# Phase 138 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

This phase adds real Kotlin/Gradle test infrastructure (a new JUnit 5 `@TestFactory` folder-fixture family
inside `kettle-compiler-plugin`) and migrates 6 named pilot files into it. Unlike Phase 137 (a markdown-only
triage), every task here has a real, running `./gradlew` command as its automated gate — no placeholder
arithmetic checker.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 Jupiter (`@TestFactory`/`DynamicTest`), the same framework every existing fixture family (`ConsumerFixture`, `TastyDumpFixture`, `ScalaExecFixture`) already uses |
| **Config file** | none dedicated — `kettle-compiler-plugin/build.gradle.kts`'s `configureKettlePluginTest()` already sets `useJUnitPlatform()` project-wide |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.fixture.*" --rerun` |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick: under 2 minutes once the new mechanism exists. Full: several minutes (the module's own existing acceptance-test suite is real-compiler-heavy); the Arrow-cached fixtures (Plan 03 Task 2) are the single largest individual cost and must NOT scale per-folder (see Plan 03's own timing check). |

---

## Sampling Rate

- **After every task commit:** Run that task's own `<verify><automated>` command (every task below has one
  — see the Per-Task Verification Map).
- **After every plan (wave):** Run the quick command (`--tests "dev.kettle.plugin.fixture.*"`) and confirm
  the running dynamic-test count matches that plan's own cumulative tally (6 after Plan 01, 14 after Plan
  02, 27 after Plan 03, 27+N after Plan 04 where N is Plan 04's own measured count).
- **Before `/gsd:verify-work`:** The full suite command must be green, and Plan 05's before/after diff gate
  (`138-GATE-EVIDENCE.md`) must show zero unexplained lines.
- **Max feedback latency:** under 2 minutes per task (the quick command), under 10 minutes for the full
  suite.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 138-01-01 | 01 | 1 | FIXTURE-02a | baseline capture | `test -s $PD/138-BEFORE-plugin.cases && test -s $PD/138-BEFORE-testkit.cases && git log -1 --format=%s -- $PD/138-BEFORE-plugin.cases \| grep -q '^test(138-01)'` | ❌ W1 creates | ⬜ pending |
| 138-01-02 | 01 | 1 | FIXTURE-02a | compile-only (infra, behavior proven by 138-01-03) | `./gradlew :kettle-compiler-plugin:compileTestKotlin` | ❌ W1 creates `PluginDeriveFixture.kt`/`PluginDeriveFixtureFactoryTest.kt`/README | ⬜ pending |
| 138-01-03 | 01 | 1 | FIXTURE-02a | integration (first mechanism proof) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest" --tests "dev.kettle.plugin.ActualDeclarationKindAcceptanceTest" --rerun --console=plain` | ❌ W1 creates 6 fixture folders | ⬜ pending |
| 138-02-01 | 02 | 2 | FIXTURE-02a | integration (compile-error proof) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest" --tests "dev.kettle.plugin.DataClassUnapplyAcceptanceTest" --rerun --console=plain` + `grep -c 'fun \`' .../DataClassUnapplyAcceptanceTest.kt` | ❌ W2 creates 2 fixture folders; edits (does not delete) 1 file, excluding 4 compile-success-only methods with no runtime backing | ⬜ pending |
| 138-02-02 | 02 | 2 | FIXTURE-02a | integration (derived-jar-mode proof) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest" --tests "dev.kettle.plugin.JvmStaticObjectMemberAcceptanceTest" --rerun --console=plain` + `grep -c 'fun \`' .../JvmStaticObjectMemberAcceptanceTest.kt` | ❌ W2 creates 2 fixture folders | ⬜ pending |
| 138-03-01 | 03 | 3 | FIXTURE-02a | integration (shared-helper generalization) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest" --tests "dev.kettle.plugin.ConstructorDefaultAcceptanceTest" --rerun --console=plain` | ❌ W3 creates 8 fixture folders | ⬜ pending |
| 138-03-02 | 03 | 3 | FIXTURE-02a | integration (arrowCore cache proof) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest" --tests "dev.kettle.plugin.ArrowEitherAcceptanceTest" --rerun --console=plain` | ❌ W3 creates 5 fixture folders | ⬜ pending |
| 138-04-01 | 04 | 4 | FIXTURE-02a | integration (scale, batch 1) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest" --tests "dev.kettle.plugin.ValueClassAcceptanceTest" --rerun --console=plain` | ❌ W4 creates ~10 fixture folders | ⬜ pending |
| 138-04-02 | 04 | 4 | FIXTURE-02a | integration (scale, batch 2) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest" --tests "dev.kettle.plugin.ValueClassAcceptanceTest" --rerun --console=plain` + `grep -c 'fun \`' .../ValueClassAcceptanceTest.kt` | ❌ W4 creates remaining fixture folders | ⬜ pending |
| 138-05-01 | 05 | 5 | FIXTURE-02a | smoke (phase-wide before/after gate) | `diff $PD/138-BEFORE-testkit.cases $PD/138-AFTER-testkit.cases; test -s $PD/138-GATE-EVIDENCE.md` | ✅ (after W1-W4) | ⬜ pending |
| 138-05-02 | 05 | 5 | FIXTURE-02a | bookkeeping greps | `grep -c '^- \[x\] \*\*FIXTURE-02a\*\*' .planning/REQUIREMENTS.md && grep -c '\| FIXTURE-02a \| 138 \| Complete \|' .planning/REQUIREMENTS.md && grep -c '\[x\] \*\*Phase 138: FIXTURE-02a' .planning/ROADMAP.md` | ✅ (after 138-05-01) | ⬜ pending |

`PD=.planning/phases/138-fixture-02a-new-compiler-plugin-derive-fixture-infra`. Run everything from the
repo root. Folder counts above (6/2/8/5/~10/remaining) are this VALIDATION's own planning-time estimates
for Plans 01-03 (confirmed by direct file reads during planning) and Plan 04 (estimated, since
`ValueClassAcceptanceTest.kt` was not read in full at planning time — Plan 04's own tasks require the
executor to re-measure and state the real count, and 138-05 reconciles the final total).

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt` — spec
  parse + runner (both derive modes, `arrowCore` escape hatch, all 4 `Expect` outcomes). Does not exist;
  created in Plan 01 Task 2.
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixtureFactoryTest.kt`
  — `@TestFactory` entry point. Does not exist; created in Plan 01 Task 2.
- [ ] `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/README.md` — folder contract doc.
  Does not exist; created in Plan 01 Task 2.
- [ ] `.planning/phases/138-fixture-02a-new-compiler-plugin-derive-fixture-infra/138-BEFORE-plugin.cases` /
  `138-BEFORE-testkit.cases` — the pre-migration baseline ROADMAP SC4's before/after gate needs. Does not
  exist; created in Plan 01 Task 1, BEFORE any pilot file is touched (this is this phase's own Wave-0 gap,
  named identically in 138-RESEARCH.md's own "Wave 0 Gaps" section).

No framework install is needed — `kettle-compiler-plugin` already runs JUnit 5 via
`configureKettlePluginTest()`, and every support-module primitive the new family needs
(`KettleEmittedClasspath`, `ArrowEmittedClasspath`, `compilePlainFixtureJar`, `DerivedJarAssembler`,
`ScalaOracle`, `ConsumerJarOracle`, `FixtureDescription`) already exists and is already exercised by the 6
pilot files' own current (pre-migration) passing state.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| `arrowCore=true` genuinely reads the cached `ArrowEmittedClasspath.output` singleton rather than re-deriving per folder | FIXTURE-02a | A passing test proves correctness, not cost — only a wall-clock measurement proves the caching path was taken. Plan 03 Task 2 already includes an automated `time` measurement step, but judging "is this delta roughly constant, not linear in folder count" is a human-legible comparison, not a hard pass/fail assertion. | Read Plan 03 Task 2's own recorded wall-clock delta in its SUMMARY; confirm it is NOT roughly 5x a single-folder cost (if it is, the caching branch has a defect, not a style issue). |
| `CRASH`/`RUNTIME_ERROR` `Expect` branches are implemented correctly | FIXTURE-02a | No named pilot file in this phase exercises either branch (138-RESEARCH.md Pitfall 2) — there is no automated fixture folder to assert against them in this phase. Correctness here is a code-review judgment against `ConsumerFixtureRunner.run`'s own proven dispatch shape, not a runnable test. | Diff `PluginDeriveFixtureRunner.run`'s `CRASH`/`RUNTIME_ERROR` branches against `ConsumerFixtureRunner.run`'s own `Expect.CRASH`/`Expect.RUNTIME_ERROR` branches (`ConsumerFixture.kt:308-362`) line by line; confirm the cause-chain rendering and substring-match logic is structurally identical. |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 10s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
