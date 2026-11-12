---
phase: 151
slug: unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-11-12
---

# Phase 151 - Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Derived from the Validation Architecture section of 151-RESEARCH.md.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 plus Kotest matchers (Phase 150 convention); fixture-driven `pluginDeriveFixtures` (kctfork compile, real scalac, JVM run) |
| **Config file** | per-module `build.gradle.kts`; fixtures `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/*/setup.properties`; real-library `kettle-testkit/src/test/resources/consumerFixtures/*/setup.properties` |
| **Quick run command** | `./gradlew --offline :kettle-mapper:test --tests '*<Name>*' --rerun` in the plan's own worktree |
| **Full suite command** | CI only (`gh run` after the day's single push); local full suites are forbidden |
| **Estimated runtime** | quick run about 1-3 minutes; full suite 50-60 minutes in CI |

---

## Sampling Rate

- **After every task commit:** targeted `--tests` filter for the lifted shape plus `compileKotlin compileTestKotlin` of touched heavy modules (offline).
- **After every plan wave:** the wave's fixtures and affected real-library proofs on CI (one push per day, by the orchestrator).
- **Before `/gsd:verify-work`:** full CI green on the single Scala leg, parity suite unchanged, per-library re-sweep versus the 151-CENSUS.md baseline, registry audit table (plan 39), `gsd-verifier`.
- **Max feedback latency:** about 180 seconds locally; CI results next day.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Test Type | Automated Command (first task) | File Exists | Status |
|---------|------|------|-------------|------------|-----------|--------------------------------|-------------|--------|
| 151-01-* | 01 | 1 | UNSUP-ZERO-01 | T-151-01-01 | fixture + unit (RED then GREEN) | `grep -c '^## ' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-CENSUS.md` | W0 in plan | pending |
| 151-02-* | 02 | 1 | UNSUP-ZERO-01 | T-151-02-01 | evidence | `grep -c 'verdict:' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-SPIKE-A.md` | W0 in plan | pending |
| 151-03-* | 03 | 1 | UNSUP-ZERO-01 | T-151-03-01 | evidence | `grep -c 'verdict:' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-SPIKE-B.md` | W0 in plan | pending |
| 151-04-* | 04 | 2 | UNSUP-ZERO-01 | T-151-04-01 | evidence | `grep -c 'verdict:' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-SPIKE-C.md` | W0 in plan | pending |
| 151-05-* | 05 | 2 | UNSUP-ZERO-01 | T-151-05-01 | evidence | `ls .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-reified-census/ \| wc -l` | W0 in plan | pending |
| 151-06-* | 06 | 2 | UNSUP-ZERO-01 | T-151-06-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*TypeAliasMappingTest*' --rerun --console=plain 2>&1 \| grep -c 'FAILED'` | W0 in plan | pending |
| 151-07-* | 07 | 3 | UNSUP-ZERO-01 | T-151-07-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*SuspendMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-08-* | 08 | 3 | UNSUP-ZERO-01 | T-151-08-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*Scala3TypeMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-09-* | 09 | 3 | UNSUP-ZERO-01 | T-151-09-01 | evidence | `grep -c 'route-a: PENDING' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-REIFIED-DECISION.md` | W0 in plan | pending |
| 151-10-* | 10 | 4 | UNSUP-ZERO-01 | T-151-10-01 | evidence | `grep -c 'TYPE_ALIAS\\|APPLIED_GENERIC_TYPE' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-10-GREP-TABLE.md` | W0 in plan | pending |
| 151-11-* | 11 | 4 | UNSUP-ZERO-01 | T-151-11-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*SuspendMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-12-* | 12 | 4 | UNSUP-ZERO-01 | T-151-12-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*ConstructorDefaultMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-13-* | 13 | 5 | UNSUP-ZERO-01 | T-151-13-01 | evidence | `grep -c 'SUSPEND' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-13-GREP-TABLE.md` | W0 in plan | pending |
| 151-14-* | 14 | 5 | UNSUP-ZERO-01 | T-151-14-01 | evidence | `grep -c 'encoding: PENDING' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-VARARG-DECISION.md` | W0 in plan | pending |
| 151-15-* | 15 | 5 | UNSUP-ZERO-01 | T-151-15-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*ContextParameterMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-16-* | 16 | 6 | UNSUP-ZERO-01 | T-151-16-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*VarargMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-17-* | 17 | 6 | UNSUP-ZERO-01 | T-151-17-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*EnumMappingTest*' :kettle-tasty-emitter:compileTestKotlin :kettle-compiler-plugin:compileTestKotl...` | W0 in plan | pending |
| 151-18-* | 18 | 7 | UNSUP-ZERO-01 | T-151-18-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*VarargMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-19-* | 19 | 7 | UNSUP-ZERO-01 | T-151-19-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*Nested*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-20-* | 20 | 8 | UNSUP-ZERO-01 | T-151-20-01 | evidence | `grep -c 'OTHER\\|NON_IDENTIFIER_NAME' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-20-GREP-TABLE.md` | W0 in plan | pending |
| 151-21-* | 21 | 8 | UNSUP-ZERO-01 | T-151-21-01 | fixture + unit (RED then GREEN) | `./gradlew --offline --continue :kettle-mapper:test --tests '*InnerClass*' :kettle-model:test --tests '*InnerClassDeclTest*' --rerun --console=plain...` | W0 in plan | pending |
| 151-22-* | 22 | 8 | UNSUP-ZERO-01 | T-151-22-01 | fixture + unit (RED then GREEN) | `./gradlew --offline --continue :kettle-mapper:test --tests '*Sealed*' :kettle-consumer:test --tests '*SealedRefusalTest*' --rerun --console=plain 2...` | W0 in plan | pending |
| 151-23-* | 23 | 9 | UNSUP-ZERO-01 | T-151-23-01 | evidence | `grep -c 'NESTED_CLASS\\|INNER_CLASS\\|SEALED_HIERARCHY' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-23-GR...` | W0 in plan | pending |
| 151-24-* | 24 | 9 | UNSUP-ZERO-01 | T-151-24-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*OperatorAlias*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-25-* | 25 | 10 | UNSUP-ZERO-01 | T-151-25-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*CrossFileToplevelMergeTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-26-* | 26 | 10 | UNSUP-ZERO-01 | T-151-26-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*ValueClassMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-27-* | 27 | 11 | UNSUP-ZERO-01 | T-151-27-01 | evidence | `grep -c 'MEMBER_NAME_COLLISION\\|UNNAMED_PACKAGE' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-27-GREP-TAB...` | W0 in plan | pending |
| 151-28-* | 28 | 11 | UNSUP-ZERO-01 | T-151-28-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*ValueClassMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-29-* | 29 | 12 | UNSUP-ZERO-01 | T-151-29-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*ValueClassMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-30-* | 30 | 13 | UNSUP-ZERO-01 | T-151-30-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*ValueClassMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-31-* | 31 | 14 | UNSUP-ZERO-01 | T-151-31-01 | evidence | `grep -c 'VALUE_CLASS' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-31-GREP-TABLE.md` | W0 in plan | pending |
| 151-32-* | 32 | 14 | UNSUP-ZERO-01 | T-151-32-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*FBound*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-33-* | 33 | 15 | UNSUP-ZERO-01 | T-151-33-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*FBounded*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-34-* | 34 | 16 | UNSUP-ZERO-01 | T-151-34-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*DefaultArgument*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-35-* | 35 | 17 | UNSUP-ZERO-01 | T-151-35-01 | evidence | `grep -c 'FBOUND\\|DEFAULT_ARGUMENT' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-35-GREP-TABLE.md` | W0 in plan | pending |
| 151-36-* | 36 | 17 | UNSUP-ZERO-01 | T-151-36-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*ReifiedTypeParameter*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-37-* | 37 | 18 | UNSUP-ZERO-01 | T-151-37-01 | evidence | `grep -c 'REIFIED' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-37-GREP-TABLE.md` | W0 in plan | pending |
| 151-38-* | 38 | 18 | UNSUP-ZERO-01 | T-151-38-01 | fixture + unit (RED then GREEN) | `./gradlew --offline :kettle-mapper:test --tests '*ReceiverLambdaMappingTest*' --rerun --console=plain 2>&1 \| grep -c FAILED` | W0 in plan | pending |
| 151-39-* | 39 | 19 | UNSUP-ZERO-01 | T-151-39-01 | evidence | `grep -c '^\|' .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-REGISTRY-AUDIT.md` | W0 in plan | pending |

*Status: pending, green, red, flaky. Each plan has 2-3 tasks; every task carries its own `<automated>` command in the plan.*

---

## Behaviour-to-Test Map

| Behaviour | Test Type | Automated Command |
|-----------|-----------|-------------------|
| Each lifted shape derives with no refusal, scalac `-Werror` compiles a consumer, JVM result equals Kotlin-direct | fixture (plugin and derived-jar mode) | CI: `:kettle-compiler-plugin:test --tests '*PluginDeriveFixture*'` (runner name confirmed by plan 01) |
| Mapper no longer refuses the lifted shape, sibling shape still refused (negative control) | unit | `:kettle-mapper:test --tests '*<Name>*'` |
| Affected library `mapperUnsupported` drops by exactly N, no other category moves | consumer proof | CI: `:kettle-testkit:test --tests '*<Library>*ProofTest*'` with cleared consumer cache |
| Every emitted warning keeps `[at ` and a registered label | smoke | CI: `:kettle-compiler-plugin:test --tests '*ArrowModuleCompileSmokeTest*'` |
| Retired enum constants leave no dangling references | compile plus grep gate | per-constant grep loop in each closing plan, `compileKotlin compileTestKotlin` |
| (c) entries have a committed proof and a resolved CI-confirm line | evidence review | measurement files in the phase directory, grep-table rows 'CI-confirm resolved' and 'CI-PENDING resolved' |

---

## Wave 0 Requirements

- [ ] `151-CENSUS.md` baseline counts (plan 01, no production code)
- [ ] `151-SPIKE-A.md`, `151-SPIKE-B.md`, `151-SPIKE-C.md`, `151-REIFIED-CENSUS.md` evidence files (plans 02-05)
- [ ] Exact fixture runner test class name confirmed (plan 01)
- [ ] Real-library proofs that assert `d.skipped.isEmpty()` or marker constants a lift must delete identified (plan 01)
- [ ] RED fixtures per lift are created inside each lift plan and committed before its implementation

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Decision checkpoints (plans 09, 14) | UNSUP-ZERO-01 | user decision on reified route and vararg call shape | read the decision file, answer in the checkpoint |
| Lane retirement approval (closing plans) and final tick or PARTIAL (plan 39) | UNSUP-ZERO-01 | irreversible enum and docs change gated on green CI | confirm CI run ids in the grep table, approve |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (after plans 01-05)
- [x] No watch-mode flags
- [x] Feedback latency under 180 seconds locally
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
