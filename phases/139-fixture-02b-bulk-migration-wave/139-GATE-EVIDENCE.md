CI run: 42809423453 sha: 4bd8fafb13d2de8543930a5cabd5df44de507416

# Phase 139 gate evidence: before/after case parity (kettle-compiler-plugin)

**Verdict: PASS, unexplained = 0** (`parity_diff.py --full`, exit 0), with two disclosures that the script cannot see (mechanism change and a non-139 baseline-moving commit, both below).

## How the AFTER set was produced (deviation from the plan)

The plan called for a local `:kettle-compiler-plugin:test --continue --rerun-tasks`. A standing user rule forbids running Gradle/tests locally, so the AFTER set comes from GitHub CI instead:

- Run 42809423453, head `4bd8fafb`, job `build (Scala 3 3.9.0)`; step `Build and test`: success. (The run's overall conclusion is `failure` only because the later step `Build and run arrow-showcase (this leg)` failed on a removed example directory; `f4725a92` dropped that step. It does not touch the plugin test task.)
- `4bd8fafb` contains every 139 commit (checked with `git merge-base --is-ancestor` for the plan 02-07 commits). `git diff aa6f7f7a HEAD -- kettle-compiler-plugin/src/main` is empty.
- No wall clock of a local run exists. CI job duration: run created 2026-11-10T11:40:44Z, updated 11:58:24Z (about 17.7 min for the whole workflow).

Exact commands:

```
S=/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad
mkdir -p $S/ci-139   # fresh, empty
gh run download 42809423453 -n test-reports-scala-3.9.0 -D $S/ci-139
python3 -I .planning/phases/140-fixture-02b-closing-final-re-grep/scripts/html_cases.py $S/ci-139/kettle-compiler-plugin \
  | LC_ALL=C sort > .planning/phases/139-fixture-02b-bulk-migration-wave/139-AFTER-plugin.cases
P=.planning/phases/139-fixture-02b-bulk-migration-wave
python3 -B $P/scripts/parity_diff.py --before $P/139-BEFORE-plugin.cases --after $P/139-AFTER-plugin.cases \
  --manifest $P/139-02-MANIFEST.tsv --manifest $P/139-03-MANIFEST.tsv --manifest $P/139-04-MANIFEST.tsv \
  --manifest $P/139-05-MANIFEST.tsv --manifest $P/139-06-MANIFEST.tsv --manifest $P/139-07-MANIFEST.tsv \
  --full --allow-added-class dev.kettle.plugin.fixture.PluginDeriveEmitChecksTest
```

The downloaded artifact held HTML reports only (no JUnit XML); only the `test` report task directory is read (the `testKt19`..`testKt24` directories are the other Kotlin legs and are not part of the BEFORE comparison). The artifact was treated as untrusted data (separate directory, `python3 -I`, scripts kept outside it).

## Mechanism difference, stated explicitly

- BEFORE (`139-BEFORE-plugin.cases`, base `aa6f7f7a`): local run, rendered from `build/test-results` JUnit XML with `cases.py`.
- AFTER: CI run, rendered from Gradle HTML reports with `html_cases.py`.
- Name-mapping difference, measured: of the 683 BEFORE keys, 502 are present verbatim in AFTER (410 with identical status plus 92 with changed status); the other 181 are removed, and every one of the 181 is a manifest row in a migrated class (181 of 181 in the 45 migrated classes, 0 in any other class). The 230 added keys are all `PluginDeriveFixtureFactoryTest` (212) or `PluginDeriveEmitChecksTest` (18). So the two renderers disagree on zero names outside the migrated classes: parameter-list suffixes (`(Path)`, `(Path, Path)`), `[1] 1.8` style parameterised names and dynamic-test rows all matched, and no non-migrated key was lost or invented. This cannot prove that a lossless-to-lossy mapping error is impossible inside the migrated classes, but there the script's per-name manifest match would have flagged any stray key as unexplained.

## Parity table

| | total | PASS | FAIL | SKIP |
|---|---|---|---|---|
| BEFORE (local, XML) | 683 | 537 | 146 | 0 |
| AFTER (CI, HTML) | 732 | 732 | 0 | 0 |

Arithmetic (all exact): removed 181 (127 PASS + 54 FAIL) + retained 502 (410 unchanged + 92 FAIL->PASS) = 683 BEFORE. 502 retained + 230 added = 732 AFTER. PASS: 537 - 127 + 92 + 230 = 732. FAIL: 146 - 54 - 92 = 0. `removed=181 added=230 fail_to_pass=92 unexplained=0`.

Cross-check against the six SUMMARYs: removed per plan 30 + 25 + 31 + 29 + 32 + 34 = 181 and added factory cases 34 + 34 + 35 + 36 + 37 + 36 = 212, both equal to the phase-wide parity numbers; the 18 further added lines are plan 01's `PluginDeriveEmitChecksTest` cases (230 = 212 + 18).

## Classification of every diff line

1. Removed, 181 lines: each is a manifest row (migrate/split) of plans 02-07, 181 of 181 in the 45 migrated classes. 127 were PASS, 54 were FAIL (the E018 family; per class listed by the parity run).
2. Added, 230 lines, all PASS: 212 `PluginDeriveFixtureFactoryTest` cases (each folder named in a manifest row; every migrate/split folder appears as a PASS factory line) and 18 `PluginDeriveEmitChecksTest` cases (plan 01, allowed by `--allow-added-class`).
3. FAIL->PASS, 92 lines (full list below): none is a regression.
   - 5 are in migrated classes and are the in-place recoveries recorded in the SUMMARYs: AbstractMemberDefaultArgumentAcceptanceTest 3 (plan 03: `fail_to_pass=3`), DataClassRuntimeRoundTripTest 2 (plan 04: `2 FAIL->PASS in place`).
   - 87 are in 26 classes that Phase 139 never touched (Arrow*, ContextParameter, Suspend*, OperatorOverload, ValueClass*, Unsigned*, KReflect*, DelegatedProperty, MutableProperty, ...). They are NOT migration effects. Cause (verified against git): commit `1ffadfa5` ("test: restore line breaks in embedded Scala/manifest strings", landed after BEFORE's base `aa6f7f7a`) edits 56 test files; 86 of these 87 cases belong to classes whose test file it edited and the 87th (`RuntimeContractGroundTruthTest`) consumes `support/RuntimeContract.kt`, which it also edited. It reverses the E018 collapse for the non-migrated classes. `git log aa6f7f7a..4bd8fafb` also holds `395d2754` and `6035d354` (kt19-22 leg exclusions: they affect only the `testKt19`..`testKt22` tasks, not `test`) and `9fe860b6` (deletes 161 lines from DataClassAcceptanceTest, a migrated class). No `src/main` change.
4. FAIL->PASS count per the plan's own measure ("the [E018] recoveries of target classes"): the migrated target classes' 54 + 5 = 59 FAIL lines no longer fail (54 removed with their tests, whose consumers now run as passing fixtures, plus 5 healed in place). The "~143 E018 failures in target classes" figure from the research shrinks by exactly that recovered amount; the remaining E018 lines of non-target classes disappeared through `1ffadfa5`, independent of Phase 139.

Unexplained: 0. No UNEXPLAINED line was emitted.

## Other test-source changes since the BEFORE base

`git diff --name-only aa6f7f7a..4bd8fafb -- kettle-compiler-plugin/src/test` includes, besides the 139 migration output, `1ffadfa5` (above), `395d2754` (`skipKotlinLines` fixture key, kt19-22 only), `6035d354` (kt19/kt20 exclusion), `9fe860b6` (DataClassAcceptanceTest trim, covered by plan 04 rows). Their effect on the `test` task is the 87 FAIL->PASS above and nothing else.

## FAIL->PASS list (92)

The full list is the `IMPROVED` block of the parity run, grouped by class (count):

AbstractMemberDefaultArgumentAcceptanceTest 3 (migrated), DataClassRuntimeRoundTripTest 2 (migrated); non-migrated, healed by `1ffadfa5`: ArrowExtensionFunctionAcceptanceTest 1, ArrowIorAcceptanceTest 4, ArrowOptionAcceptanceTest 1, ContextParameterAcceptanceTest 6, DelegatedPropertyAcceptanceTest 3, InterfaceDelegationAcceptanceTest 1, InterfaceDelegationMetadataPathAcceptanceTest 2, KReflectRichSurfaceAcceptanceTest 2, KReflectTypeAcceptanceTest 4, MutablePropertyAcceptanceTest 3, NestedPlainClassPropertyAcceptanceTest 1, NothingErasureAcceptanceTest 2, OperatorOverloadAcceptanceTest 7, PropertyAndAccessorRuntimeBackingAcceptanceTest 2, ResultValueClassRuntimeRoundTripTest 1, RuntimeContractGroundTruthTest 1, SuspendAbiConstructionAcceptanceTest 1, SuspendClassMemberRuntimeRoundTripTest 17, SuspendExtensionRuntimeRoundTripTest 5, SuspendMilestoneAcceptanceTest 3, SuspendOverloadRuntimeRoundTripTest 8, SuspendResultRuntimeRoundTripTest 6, UnsignedArithmeticAcceptanceTest 2, ValueClassMemberBridgeAcceptanceTest 3, ValueClassMemberPositionAcceptanceTest 1.

The case-level lines (`class#name: FAIL -> PASS`) are reproducible with the parity command above.

## Per-plan fixture counts (from the six SUMMARYs)

| plan | manifest rows | folders / factory PASS cases | removed (BEFORE lines) | waivers |
|---|---|---|---|---|
| 02 | 39 | 34 | 30 | 0 |
| 03 | 31 | 34 | 25 | 1 |
| 04 | 43 | 36 folders, 35 parity cases | 31 | 0 |
| 05 | 33 | 36 | 29 migrated (+1 split, 3 stays) | 5 |
| 06 | 37 | 37 | 32 | 0 |
| 07 | 38 | 36 | 34 | 1 |

All six manifests re-verified at HEAD with `manifest_check.py --final --floor-rev 7248aca7`: OK (rows 39/31/43/33/37/38, waivers 0/1/0/5/0/1).
