---
phase: 140
slug: fixture-02b-closing-final-re-grep
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-11-10
---

# Phase 140 - Validation Strategy

> Per-phase validation contract. Every row is derived from a plan's `<verify><automated>` command; no row is green until an executor ran it. All commands assume `WT` (the plan's own detached worktree) and `SCRATCH` (session scratchpad) are exported, per each plan's protocol.

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 5 (`@TestFactory` dynamic fixtures) on Gradle; Scala 3.9.0 single leg |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.<TouchedClass>'` (detached worktree only) |
| **Full suite evidence** | GitHub CI, not local: `gh run download <id> -n test-reports-scala-3.9.0 -D "$CI_DIR"` (artifact = `**/build/reports/tests/**` Gradle HTML only) rendered with `scripts/html_cases.py`; run id and sha recorded in `140-GATE-EVIDENCE.md` and in the emitter baseline commit body |
| **Parity tooling** | Phase 139 `scripts/manifest_check.py` + `scripts/parity_diff.py`; Phase 140 `scripts/fixture03_check.py`; `scripts/html_cases.py` (CI HTML -> cases); `cases.py` from the archived Phase 118 directory |
| **Baselines** | plugin: `139-AFTER-plugin.cases` (from the 139-08 gate; must exist before any 140 plan starts); emitter: `140-BEFORE-emitter.cases` (140-09 Task 1, rendered from a named CI run) |
| **Estimated runtime** | quick 2-6 min (Suspend/Arrow classes longer); full suites: CI |

## Sampling Rate

- After every task commit: the task's own automated command (below).
- After every plan: the class-restricted parity diff (last task of each migration plan).
- Phase gate: full-suite parity for both modules from CI (plan 10), unexplained=0, then the FIXTURE-03 checker; no local full suites.
- All Gradle runs happen in a plan's own detached worktree; never in the main tree; at most 3 plans in parallel.

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 140-01-01 | 01 | 1 | FIXTURE-02b | automated | see Command Index 140-01-01 | plan creates | ⬜ pending |
| 140-01-02 | 01 | 1 | FIXTURE-02b | automated | see Command Index 140-01-02 | plan creates | ⬜ pending |
| 140-01-03 | 01 | 1 | FIXTURE-02b | automated | see Command Index 140-01-03 | plan creates | ⬜ pending |
| 140-02-01 | 02 | 1 | FIXTURE-02b | automated | see Command Index 140-02-01 | plan creates | ⬜ pending |
| 140-02-02 | 02 | 1 | FIXTURE-02b | automated | see Command Index 140-02-02 | plan creates | ⬜ pending |
| 140-02-03 | 02 | 1 | FIXTURE-02b | automated | see Command Index 140-02-03 | plan creates | ⬜ pending |
| 140-03-01 | 03 | 1 | FIXTURE-02b | automated | see Command Index 140-03-01 | plan creates | ⬜ pending |
| 140-03-02 | 03 | 1 | FIXTURE-02b | automated | see Command Index 140-03-02 | plan creates | ⬜ pending |
| 140-03-03 | 03 | 1 | FIXTURE-02b | automated | see Command Index 140-03-03 | plan creates | ⬜ pending |
| 140-04-01 | 04 | 2 | FIXTURE-02b | automated | see Command Index 140-04-01 | plan creates | ⬜ pending |
| 140-04-02 | 04 | 2 | FIXTURE-02b | automated | see Command Index 140-04-02 | plan creates | ⬜ pending |
| 140-04-03 | 04 | 2 | FIXTURE-02b | automated | see Command Index 140-04-03 | plan creates | ⬜ pending |
| 140-05-01 | 05 | 2 | FIXTURE-02b | automated | see Command Index 140-05-01 | plan creates | ⬜ pending |
| 140-05-02 | 05 | 2 | FIXTURE-02b | automated | see Command Index 140-05-02 | plan creates | ⬜ pending |
| 140-05-03 | 05 | 2 | FIXTURE-02b | automated | see Command Index 140-05-03 | plan creates | ⬜ pending |
| 140-06-01 | 06 | 2 | FIXTURE-02b | automated | see Command Index 140-06-01 | plan creates | ⬜ pending |
| 140-06-02 | 06 | 2 | FIXTURE-02b | automated | see Command Index 140-06-02 | plan creates | ⬜ pending |
| 140-06-03 | 06 | 2 | FIXTURE-02b | automated | see Command Index 140-06-03 | plan creates | ⬜ pending |
| 140-07-01 | 07 | 3 | FIXTURE-02b | automated | see Command Index 140-07-01 | plan creates | ⬜ pending |
| 140-07-02 | 07 | 3 | FIXTURE-02b | automated | see Command Index 140-07-02 | plan creates | ⬜ pending |
| 140-07-03 | 07 | 3 | FIXTURE-02b | automated | see Command Index 140-07-03 | plan creates | ⬜ pending |
| 140-08-01 | 08 | 3 | FIXTURE-02b | automated | see Command Index 140-08-01 | plan creates | ⬜ pending |
| 140-08-02 | 08 | 3 | FIXTURE-02b | automated | see Command Index 140-08-02 | plan creates | ⬜ pending |
| 140-08-03 | 08 | 3 | FIXTURE-02b | automated | see Command Index 140-08-03 | plan creates | ⬜ pending |
| 140-09-01 | 09 | 3 | FIXTURE-02b | automated | see Command Index 140-09-01 | plan creates | ⬜ pending |
| 140-09-02 | 09 | 3 | FIXTURE-02b | automated | see Command Index 140-09-02 | plan creates | ⬜ pending |
| 140-09-03 | 09 | 3 | FIXTURE-02b | automated | see Command Index 140-09-03 | plan creates | ⬜ pending |
| 140-10-01 | 10 | 4 | FIXTURE-02b | automated | see Command Index 140-10-01 | plan creates | ⬜ pending |
| 140-10-02 | 10 | 4 | FIXTURE-03 | automated | see Command Index 140-10-02 | plan creates | ⬜ pending |
| 140-10-03 | 10 | 4 | FIXTURE-03 | automated | see Command Index 140-10-03 | plan creates | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

## Command Index (byte-identical to each plan's `<verify><automated>`)

### 140-01-01

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.ExtensionAcceptanceTest' --tests 'dev.kettle.plugin.ExtensionAmbiguityAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-01-MANIFEST.tsv --root "$WT" --classes ExtensionAcceptanceTest,ExtensionAmbiguityAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-01-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAcceptanceTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAmbiguityAcceptanceTest.kt)" -le 0
```

### 140-01-02

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.ExtensionRuntimeRoundTripTest' --tests 'dev.kettle.plugin.ContextParameterAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-01-MANIFEST.tsv --root "$WT" --classes ExtensionRuntimeRoundTripTest,ContextParameterAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-01-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionRuntimeRoundTripTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterAcceptanceTest.kt)" -le 0
```

### 140-01-03

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --continue --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.ExtensionAcceptanceTest' --tests 'dev.kettle.plugin.ExtensionAmbiguityAcceptanceTest' --tests 'dev.kettle.plugin.ExtensionRuntimeRoundTripTest' --tests 'dev.kettle.plugin.ContextParameterAcceptanceTest' ; python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-01-MANIFEST.tsv --root "$WT" --prefix ext,extamb,extrt,ctxparam --final && python3 -I .planning/milestones/v2.10-phases/118-classdefmapping-kt-file-split/scripts/cases.py kettle-compiler-plugin | LC_ALL=C sort > "$SCRATCH/140-01-AFTER.cases" && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/parity_diff.py --before .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases --after "$SCRATCH/140-01-AFTER.cases" --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-01-MANIFEST.tsv --classes ExtensionAcceptanceTest,ExtensionAmbiguityAcceptanceTest,ExtensionRuntimeRoundTripTest,ContextParameterAcceptanceTest
```

### 140-02-01

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.OperatorOverloadAcceptanceTest' --tests 'dev.kettle.plugin.DelegatedPropertyAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-02-MANIFEST.tsv --root "$WT" --classes OperatorOverloadAcceptanceTest,DelegatedPropertyAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-02-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/OperatorOverloadAcceptanceTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DelegatedPropertyAcceptanceTest.kt)" -le 0
```

### 140-02-02

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.MutablePropertyAcceptanceTest' --tests 'dev.kettle.plugin.InterfaceDelegationAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-02-MANIFEST.tsv --root "$WT" --classes MutablePropertyAcceptanceTest,InterfaceDelegationAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-02-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MutablePropertyAcceptanceTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationAcceptanceTest.kt)" -le 0
```

### 140-02-03

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --continue --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.OperatorOverloadAcceptanceTest' --tests 'dev.kettle.plugin.DelegatedPropertyAcceptanceTest' --tests 'dev.kettle.plugin.MutablePropertyAcceptanceTest' --tests 'dev.kettle.plugin.InterfaceDelegationAcceptanceTest' ; python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-02-MANIFEST.tsv --root "$WT" --prefix operator,delegprop,mutprop,ifacedeleg --final && python3 -I .planning/milestones/v2.10-phases/118-classdefmapping-kt-file-split/scripts/cases.py kettle-compiler-plugin | LC_ALL=C sort > "$SCRATCH/140-02-AFTER.cases" && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/parity_diff.py --before .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases --after "$SCRATCH/140-02-AFTER.cases" --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-02-MANIFEST.tsv --classes OperatorOverloadAcceptanceTest,DelegatedPropertyAcceptanceTest,MutablePropertyAcceptanceTest,InterfaceDelegationAcceptanceTest
```

### 140-03-01

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.PropertyAndAccessorRuntimeBackingAcceptanceTest' --tests 'dev.kettle.plugin.NestedPlainClassPropertyAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-03-MANIFEST.tsv --root "$WT" --classes PropertyAndAccessorRuntimeBackingAcceptanceTest,NestedPlainClassPropertyAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-03-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/PropertyAndAccessorRuntimeBackingAcceptanceTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedPlainClassPropertyAcceptanceTest.kt)" -le 0
```

### 140-03-02

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.UnsignedArithmeticAcceptanceTest' --tests 'dev.kettle.plugin.UnsignedPrimitiveAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-03-MANIFEST.tsv --root "$WT" --classes UnsignedArithmeticAcceptanceTest,UnsignedPrimitiveAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-03-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedArithmeticAcceptanceTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsignedPrimitiveAcceptanceTest.kt)" -le 0
```

### 140-03-03

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --continue --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.PropertyAndAccessorRuntimeBackingAcceptanceTest' --tests 'dev.kettle.plugin.NestedPlainClassPropertyAcceptanceTest' --tests 'dev.kettle.plugin.UnsignedArithmeticAcceptanceTest' --tests 'dev.kettle.plugin.UnsignedPrimitiveAcceptanceTest' ; python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-03-MANIFEST.tsv --root "$WT" --prefix propbacking,nestedprop,unsignedarith,unsignedprim --final && python3 -I .planning/milestones/v2.10-phases/118-classdefmapping-kt-file-split/scripts/cases.py kettle-compiler-plugin | LC_ALL=C sort > "$SCRATCH/140-03-AFTER.cases" && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/parity_diff.py --before .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases --after "$SCRATCH/140-03-AFTER.cases" --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-03-MANIFEST.tsv --classes PropertyAndAccessorRuntimeBackingAcceptanceTest,NestedPlainClassPropertyAcceptanceTest,UnsignedArithmeticAcceptanceTest,UnsignedPrimitiveAcceptanceTest
```

### 140-04-01

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.ResultValueClassRuntimeRoundTripTest' --tests 'dev.kettle.plugin.ValueClassMangledMemberAcceptanceTest' --tests 'dev.kettle.plugin.ValueClassMemberPositionAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-04-MANIFEST.tsv --root "$WT" --classes ResultValueClassRuntimeRoundTripTest,ValueClassMangledMemberAcceptanceTest,ValueClassMemberPositionAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-04-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ResultValueClassRuntimeRoundTripTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMangledMemberAcceptanceTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberPositionAcceptanceTest.kt)" -le 0
```

### 140-04-02

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.ValueClassIrProbeTest' --tests 'dev.kettle.plugin.ValueClassMemberBridgeAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-04-MANIFEST.tsv --root "$WT" --classes ValueClassIrProbeTest,ValueClassMemberBridgeAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-04-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberBridgeAcceptanceTest.kt)" -le 2
```

### 140-04-03

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --continue --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.ResultValueClassRuntimeRoundTripTest' --tests 'dev.kettle.plugin.ValueClassMangledMemberAcceptanceTest' --tests 'dev.kettle.plugin.ValueClassMemberPositionAcceptanceTest' --tests 'dev.kettle.plugin.ValueClassIrProbeTest' --tests 'dev.kettle.plugin.ValueClassMemberBridgeAcceptanceTest' ; python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-04-MANIFEST.tsv --root "$WT" --prefix resultvc,vcmangled,vcposition,vcprobe,vcbridge --final && python3 -I .planning/milestones/v2.10-phases/118-classdefmapping-kt-file-split/scripts/cases.py kettle-compiler-plugin | LC_ALL=C sort > "$SCRATCH/140-04-AFTER.cases" && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/parity_diff.py --before .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases --after "$SCRATCH/140-04-AFTER.cases" --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-04-MANIFEST.tsv --classes ResultValueClassRuntimeRoundTripTest,ValueClassMangledMemberAcceptanceTest,ValueClassMemberPositionAcceptanceTest,ValueClassIrProbeTest,ValueClassMemberBridgeAcceptanceTest
```

### 140-05-01

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.ArrowEitherAcceptanceTest' --tests 'dev.kettle.plugin.ArrowExtensionFunctionAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-05-MANIFEST.tsv --root "$WT" --classes ArrowEitherAcceptanceTest,ArrowExtensionFunctionAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-05-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowEitherAcceptanceTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowExtensionFunctionAcceptanceTest.kt)" -le 0
```

### 140-05-02

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.ArrowIorAcceptanceTest' --tests 'dev.kettle.plugin.ArrowOptionAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-05-MANIFEST.tsv --root "$WT" --classes ArrowIorAcceptanceTest,ArrowOptionAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-05-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowIorAcceptanceTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowOptionAcceptanceTest.kt)" -le 0
```

### 140-05-03

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --continue --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.ArrowEitherAcceptanceTest' --tests 'dev.kettle.plugin.ArrowExtensionFunctionAcceptanceTest' --tests 'dev.kettle.plugin.ArrowIorAcceptanceTest' --tests 'dev.kettle.plugin.ArrowOptionAcceptanceTest' ; python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-05-MANIFEST.tsv --root "$WT" --prefix arroweither,arrowext,arrowior,arrowoption --final && python3 -I .planning/milestones/v2.10-phases/118-classdefmapping-kt-file-split/scripts/cases.py kettle-compiler-plugin | LC_ALL=C sort > "$SCRATCH/140-05-AFTER.cases" && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/parity_diff.py --before .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases --after "$SCRATCH/140-05-AFTER.cases" --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-05-MANIFEST.tsv --classes ArrowEitherAcceptanceTest,ArrowExtensionFunctionAcceptanceTest,ArrowIorAcceptanceTest,ArrowOptionAcceptanceTest
```

### 140-06-01

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.KReflectRichSurfaceAcceptanceTest' --tests 'dev.kettle.plugin.KReflectTypeAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-06-MANIFEST.tsv --root "$WT" --classes KReflectRichSurfaceAcceptanceTest,KReflectTypeAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-06-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectRichSurfaceAcceptanceTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectTypeAcceptanceTest.kt)" -le 0
```

### 140-06-02

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.NothingErasureAcceptanceTest' --tests 'dev.kettle.plugin.InterfaceDelegationMetadataPathAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-06-MANIFEST.tsv --root "$WT" --classes NothingErasureAcceptanceTest,InterfaceDelegationMetadataPathAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-06-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt)" -le 1 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt)" -le 0
```

### 140-06-03

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --continue --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.KReflectRichSurfaceAcceptanceTest' --tests 'dev.kettle.plugin.KReflectTypeAcceptanceTest' --tests 'dev.kettle.plugin.NothingErasureAcceptanceTest' --tests 'dev.kettle.plugin.InterfaceDelegationMetadataPathAcceptanceTest' ; python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-06-MANIFEST.tsv --root "$WT" --prefix kreflectrich,kreflecttype,nothingerasure,ifacedelegmeta --final && python3 -I .planning/milestones/v2.10-phases/118-classdefmapping-kt-file-split/scripts/cases.py kettle-compiler-plugin | LC_ALL=C sort > "$SCRATCH/140-06-AFTER.cases" && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/parity_diff.py --before .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases --after "$SCRATCH/140-06-AFTER.cases" --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-06-MANIFEST.tsv --classes KReflectRichSurfaceAcceptanceTest,KReflectTypeAcceptanceTest,NothingErasureAcceptanceTest,InterfaceDelegationMetadataPathAcceptanceTest
```

### 140-07-01

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-07-MANIFEST.tsv --root "$WT" --classes SuspendClassMemberRuntimeRoundTripTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-07-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt)" -le 1
```

### 140-07-02

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.SuspendAbiConstructionAcceptanceTest' --tests 'dev.kettle.plugin.SuspendMilestoneAcceptanceTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-07-MANIFEST.tsv --root "$WT" --classes SuspendAbiConstructionAcceptanceTest,SuspendMilestoneAcceptanceTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-07-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiConstructionAcceptanceTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt)" -le 0
```

### 140-07-03

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --continue --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest' --tests 'dev.kettle.plugin.SuspendAbiConstructionAcceptanceTest' --tests 'dev.kettle.plugin.SuspendMilestoneAcceptanceTest' ; python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-07-MANIFEST.tsv --root "$WT" --prefix suspendmember,suspendabi,suspendmilestone --final && python3 -I .planning/milestones/v2.10-phases/118-classdefmapping-kt-file-split/scripts/cases.py kettle-compiler-plugin | LC_ALL=C sort > "$SCRATCH/140-07-AFTER.cases" && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/parity_diff.py --before .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases --after "$SCRATCH/140-07-AFTER.cases" --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-07-MANIFEST.tsv --classes SuspendClassMemberRuntimeRoundTripTest,SuspendAbiConstructionAcceptanceTest,SuspendMilestoneAcceptanceTest
```

### 140-08-01

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.SuspendExtensionRuntimeRoundTripTest' --tests 'dev.kettle.plugin.SuspendOverloadRuntimeRoundTripTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-08-MANIFEST.tsv --root "$WT" --classes SuspendExtensionRuntimeRoundTripTest,SuspendOverloadRuntimeRoundTripTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-08-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt)" -le 1 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendOverloadRuntimeRoundTripTest.kt)" -le 1
```

### 140-08-02

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.SuspendResultRuntimeRoundTripTest' --tests 'dev.kettle.plugin.RuntimeContractGroundTruthTest' && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-08-MANIFEST.tsv --root "$WT" --classes SuspendResultRuntimeRoundTripTest,RuntimeContractGroundTruthTest --floor-rev $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-08-MANIFEST.tsv) --final && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendResultRuntimeRoundTripTest.kt)" -le 0 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt)" -le 1
```

### 140-08-03

```
cd "$WT" && ./gradlew :kettle-compiler-plugin:test --continue --rerun --console=plain --tests 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest' --tests 'dev.kettle.plugin.SuspendExtensionRuntimeRoundTripTest' --tests 'dev.kettle.plugin.SuspendOverloadRuntimeRoundTripTest' --tests 'dev.kettle.plugin.SuspendResultRuntimeRoundTripTest' --tests 'dev.kettle.plugin.RuntimeContractGroundTruthTest' ; python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-08-MANIFEST.tsv --root "$WT" --prefix suspendext,suspendoverload,suspendresult,rtcontract --final && python3 -I .planning/milestones/v2.10-phases/118-classdefmapping-kt-file-split/scripts/cases.py kettle-compiler-plugin | LC_ALL=C sort > "$SCRATCH/140-08-AFTER.cases" && python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/parity_diff.py --before .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases --after "$SCRATCH/140-08-AFTER.cases" --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-08-MANIFEST.tsv --classes SuspendExtensionRuntimeRoundTripTest,SuspendOverloadRuntimeRoundTripTest,SuspendResultRuntimeRoundTripTest,RuntimeContractGroundTruthTest
```

### 140-09-01

```
cd "$WT" && test -s .planning/phases/140-fixture-02b-closing-final-re-grep/140-BEFORE-emitter.cases && test "$(wc -l < .planning/phases/140-fixture-02b-closing-final-re-grep/140-BEFORE-emitter.cases)" -ge 500 && git log -1 --format=%B -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-BEFORE-emitter.cases | grep -E '^CI run: [0-9]+ sha: [0-9a-f]{40}$' && git log -1 --format=%s -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-BEFORE-emitter.cases | grep -F 'test(140-09)'
```

### 140-09-02

```
cd "$WT" && ./gradlew :kettle-tasty-emitter:test --rerun --console=plain --tests 'dev.kettle.emitter.fixture.TastyDumpFixtureFactoryTest' --tests 'dev.kettle.emitter.ArrowShapeGroundTruthTest' --tests 'dev.kettle.emitter.AuxConstructorGroundTruthTest' && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt)" -le 1 && test "$(grep -c -F 'ScalaOracle.compile(' "$WT"/kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AuxConstructorGroundTruthTest.kt)" -le 0 && test -s .planning/phases/140-fixture-02b-closing-final-re-grep/140-09-MANIFEST.tsv
```

### 140-09-03

```
cd "$WT" && ./gradlew :kettle-tasty-emitter:test --continue --rerun --console=plain --tests 'dev.kettle.emitter.fixture.TastyDumpFixtureFactoryTest' --tests 'dev.kettle.emitter.ArrowShapeGroundTruthTest' --tests 'dev.kettle.emitter.AuxConstructorGroundTruthTest' ; python3 -I .planning/milestones/v2.10-phases/118-classdefmapping-kt-file-split/scripts/cases.py kettle-tasty-emitter | LC_ALL=C sort > "$SCRATCH/140-09-AFTER-emitter.cases" && test -s "$SCRATCH/140-09-AFTER-emitter.cases" && test -z "$(LC_ALL=C comm -13 .planning/phases/140-fixture-02b-closing-final-re-grep/140-BEFORE-emitter.cases "$SCRATCH/140-09-AFTER-emitter.cases" | grep -v -E '^dev\.kettle\.emitter\.fixture\.TastyDumpFixtureFactoryTest#.* PASS$')" && test -s .planning/phases/140-fixture-02b-closing-final-re-grep/140-09-SUMMARY.md
```

### 140-10-01

```
cd "$WT" && test -s .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases && test -d "$CI_DIR/kettle-compiler-plugin/build/reports/tests/test" && test -d "$CI_DIR/kettle-tasty-emitter/build/reports/tests/test" && python3 -B .planning/phases/140-fixture-02b-closing-final-re-grep/scripts/html_cases.py "$CI_DIR/kettle-compiler-plugin" | LC_ALL=C sort > .planning/phases/140-fixture-02b-closing-final-re-grep/140-AFTER-plugin.cases && python3 -B .planning/phases/140-fixture-02b-closing-final-re-grep/scripts/html_cases.py "$CI_DIR/kettle-tasty-emitter" | LC_ALL=C sort > .planning/phases/140-fixture-02b-closing-final-re-grep/140-AFTER-emitter.cases && test -s .planning/phases/140-fixture-02b-closing-final-re-grep/140-AFTER-plugin.cases && test -s .planning/phases/140-fixture-02b-closing-final-re-grep/140-AFTER-emitter.cases && grep -E '^CI run: [0-9]+ sha: [0-9a-f]{40}$' .planning/phases/140-fixture-02b-closing-final-re-grep/140-GATE-EVIDENCE.md && if python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/parity_diff.py --before .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases --after .planning/phases/140-fixture-02b-closing-final-re-grep/140-AFTER-plugin.cases --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-01-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-02-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-03-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-04-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-05-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-06-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-07-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-08-MANIFEST.tsv --full && test -z "$(LC_ALL=C comm -13 .planning/phases/140-fixture-02b-closing-final-re-grep/140-BEFORE-emitter.cases .planning/phases/140-fixture-02b-closing-final-re-grep/140-AFTER-emitter.cases | grep -v -E '^dev\.kettle\.emitter\.fixture\.TastyDumpFixtureFactoryTest#.* PASS$')"; then grep -q '^VERDICT: PASS$' .planning/phases/140-fixture-02b-closing-final-re-grep/140-GATE-EVIDENCE.md; else grep -q '^VERDICT: FAIL$' .planning/phases/140-fixture-02b-closing-final-re-grep/140-GATE-EVIDENCE.md; fi
```

### 140-10-02

```
cd "$WT" && for n in 01 02 03 04 05 06 07 08; do python3 -B .planning/phases/139-fixture-02b-bulk-migration-wave/scripts/manifest_check.py --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-$n-MANIFEST.tsv --root "$WT" --final || exit 1; done && python3 -B .planning/phases/140-fixture-02b-closing-final-re-grep/scripts/fixture03_check.py --root "$WT" --triage .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-TRIAGE.md --extra .planning/phases/140-fixture-02b-closing-final-re-grep/140-EXCEPTIONS-EXTRA.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-02-MANIFEST.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-03-MANIFEST.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-04-MANIFEST.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-05-MANIFEST.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-06-MANIFEST.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-07-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-01-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-02-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-03-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-04-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-05-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-06-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-07-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-08-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-09-MANIFEST.tsv && git diff --quiet $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-01-PLAN.md) HEAD -- kettle-compiler-plugin/src/main kettle-tasty-emitter/src/main && test -s .planning/phases/140-fixture-02b-closing-final-re-grep/140-RECONCILIATION.md
```

### 140-10-03

```
cd "$WT" && test -s .planning/phases/140-fixture-02b-closing-final-re-grep/140-CLOSE-NOTES.md && if grep -q '^VERDICT: PASS$' .planning/phases/140-fixture-02b-closing-final-re-grep/140-GATE-EVIDENCE.md && python3 -B .planning/phases/140-fixture-02b-closing-final-re-grep/scripts/fixture03_check.py --root "$WT" --triage .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-TRIAGE.md --extra .planning/phases/140-fixture-02b-closing-final-re-grep/140-EXCEPTIONS-EXTRA.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-02-MANIFEST.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-03-MANIFEST.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-04-MANIFEST.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-05-MANIFEST.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-06-MANIFEST.tsv --manifest .planning/phases/139-fixture-02b-bulk-migration-wave/139-07-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-01-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-02-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-03-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-04-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-05-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-06-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-07-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-08-MANIFEST.tsv --manifest .planning/phases/140-fixture-02b-closing-final-re-grep/140-09-MANIFEST.tsv >/dev/null; then test "$(grep -c -E '^- \[x\] \*\*FIXTURE-0(2b|3)\*\*' .planning/REQUIREMENTS.md)" -eq 2 && test "$(grep -c -E '^\| FIXTURE-0(2b|3) \| 140 \| Complete \|' .planning/REQUIREMENTS.md)" -eq 2 && test "$(grep -c -E '^- \[x\] 140-(0[1-9]|10)-PLAN\.md' .planning/ROADMAP.md)" -eq 10; else test "$(grep -c -E '^- \[x\] \*\*FIXTURE-0(2b|3)\*\*' .planning/REQUIREMENTS.md)" -eq 0 && test "$(grep -c -E '^\| FIXTURE-0(2b|3) \| 1(39|40) \| Complete \|' .planning/REQUIREMENTS.md)" -eq 0; fi && test "$(git log $(git log --diff-filter=A --format=%H -1 -- .planning/phases/140-fixture-02b-closing-final-re-grep/140-10-PLAN.md)..HEAD --grep='(140-' --name-only --format= | grep -c -F '.planning/STATE.md')" -eq 0
```

## Wave 0 Requirements

- [ ] `139-AFTER-plugin.cases` committed by the 139-08 gate (prerequisite, not created by Phase 140)
- [ ] `140-BEFORE-emitter.cases` (plan 09 task 1, from a named CI run, before any emitter edit)
- [ ] `scripts/html_cases.py` (written at plan time; validated against a real CI artifact)
- [ ] `scripts/fixture03_check.py` and `140-EXCEPTIONS-EXTRA.tsv` seed (written at plan time)
- [ ] Eight seed manifests `140-01..08-MANIFEST.tsv` (written at plan time; they are the floor)

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Whether a scan-derived floor token was genuinely absent from an original (waiver notes) | FIXTURE-02b | requires reading the original test | review each `REREAD-NOT-IN-ORIGINAL:` / `KEPT-IN-KOTLIN:` note in the plan SUMMARYs |
| Dual-outcome fixtures pinned stricter; runner-key gaps left as residue | FIXTURE-02b | judgement on measured outcome | read the disclosure lists in the SUMMARYs and 140-RECONCILIATION.md |

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 25 min per task
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
