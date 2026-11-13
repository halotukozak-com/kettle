---
phase: 146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings
verified: 2026-11-12
status: passed_with_caveats
score: 4/4 criteria met; 3 caveats
ci_run: 43284635595 (head 9e0b9cdc, 14/14 jobs success)
---

# Phase 146 (TESTFMT-01) Verification

Goal: Scala embedded in Kotlin test strings uses braces so IntelliJ reformatting cannot collapse it and cause `[E018]`.

## Criteria vs evidence (current tree, master incl. 9e0b9cdc)

| # | Criterion | Command | Result | Status |
|---|-----------|---------|--------|--------|
| 1 | No collapsed lines remain | `python3 -B -I 146-tools/census.py --summary` | collapsed 0, colon_open 0, with_open 0, eq_block 0, ctl_block 0, end_marker 0, lambda_open 0, esc_eq 0; esc_open 2 (110 files, 278 strings) | PASS |
| 1b | Residual/balance check over all test files with the five keep ledgers | `check-braces.py --all --balance --ledger 146-0N-keep.tsv ...` | `110 files checked, 2 findings`: ExtensionGroundTruthTest.kt:203 and MirrorFormalValidationTest.kt:208, both `esc_open=1`, exactly the 2 NOT-SCALA assertion-message rows in 146-05-keep.tsv / 146-03-keep.tsv. Unexplained remainder: 0 | PASS |
| 2 | 0 `[E018]` in CI jobs running compiler-plugin, testkit, gradle-plugin tests | `gh api repos/halotukozak/kettle/actions/jobs/<id>/logs \| grep -c E018` over test-plugin 131418150976, test-gradle-plugin 131418151133, test-kt19..24 (131418151235/151377/151598/151281/151341/151200), test-rest 131418152889 | 0 in all 9 logs; 0 `FAILED` test lines in any of them | PASS |
| 3 | Previously failing tests now pass | CI log grep (below) | VarargFixtureTest 3/3 PASSED, VersionSkewConsumerProofTest (kt20, kt21, kt24 shown) PASSED, in test-rest | PASS (see caveat 1) |
| 4 | Per-module test counts unchanged otherwise | Phase evidence: 146-CLOSING.md compare exit 0 (testkit 468/13/0/1 before = after; @Test/@ParameterizedTest/@TestFactory counts 137 = 137 over 47 changed files; 0 production files changed). Not re-run (no Gradle locally) | Counts were verified at phase time, before the later Disabled commits; not re-derivable from CI | PASS at phase time |

Census note: kettle-compiler-plugin has 12 files now vs 11 at closing (one test file added later by other phases); it has 0 openers.

CI per-job PASSED/SKIPPED counts (log grep, includes Gradle task lines for SKIPPED): test-plugin 985/11, test-gradle-plugin 63/36, test-kt19 881, test-kt20 899, test-kt21 906, test-rest 1300/35, 0 failures everywhere.

## Which acceptance tests are NOT proven by this CI run

The roadmap premise ("9 of 10 failing :kettle-testkit:test classes fail with E018") was already measured false in 146-01/146-06 (0 E018, 13 failures in 3 classes, all Phase 151 behaviour changes). Measured against the 13 failing testcases of that baseline:

- VarargFixtureTest (1): now PASSES in CI (test-rest log, 3 cases PASSED). Proven.
- VersionSkewConsumerProofTest (7): now PASSES in CI (kt20/kt21/kt24 variants seen PASSED; Phase 151 updated pins). Proven.
- SqldelightRuntimeRealLibraryConsumerProofTest (5 of the 13): now SKIPPED. 6 of its 7 tests carry `@Disabled` (backlog 999.3; lines 85, 209, 302, 337, 383, 415); only EnumColumnAdapter round-trip runs and PASSED. All five Scala strings Phase 146 rewrote in this class (:237, :295, :327, :372, :402) sit inside disabled tests (@Disabled at 209, 302, 337, 383, 415). NOT PROVEN by CI; they were also unproven locally (failed before reaching the scalac typecheck of the rewritten text).
- Other testkit tests disabled after the phase (999.3): ArrowConsumerProofTest x8 (SKIPPED in CI), Http4kConsumerProofTest x1, ConsumerFixtureFactoryTest x2 (excluded via KNOWN_BROKEN_FIXTURES). These classes were not in the 13-failure baseline, so Phase 146 acceptance does not depend on them, but any braces rewrites in them are not exercised by CI. Not individually checked whether Phase 146 touched them.
- kettle-gradle-plugin: 16 spike classes `@Disabled` + `kotlin-native` tag excluded (999.4): KettleDoctorCrossToolTest, MillClasspathOverrideProbeTest, SbtBspExportProbeTest, SbtHostileNeighborProbeTest, SbtMajorVersionSplitProbeTest, SbtPluginArrowValidationTest, SbtPluginCacheNoOpTest, SbtPluginHostileNeighborTest, SbtPluginPurityTest, SbtPluginSubstitutionTest, SbtToolClasspathIsolationProbeTest, SbtZincRecompileSetProbeTest, ScalaCliExportMillTest, ScalaCliExportSbtTest, ShadowMavenRepoProbeTest, SpikeHarnessSmokeTest. 146-CLOSING.md "Not proven locally" listed these sbt/mill/scala-cli strings as CI-PENDING; CI cannot close that for the disabled classes (SbtZincRecompileSetProbeTest, SbtPluginSubstitutionTest, ScalaCliExportMillTest, ScalaCliExportSbtTest are both on the Phase 146 CI-PENDING list and on the disabled list). Non-disabled items on that list (SbtPluginFixture, KettleConsumerSampleProject, MillPluginFixture, SbtScratchProject, ScalaConsumerDependencyTest) are fixtures used by other tests; whether any enabled test exercises them was not traced.
- Also disabled: DeepRuntimeBackingSpecTest, DeepTreePicklerTest 20000-deep case (999.2); not related to Phase 146 strings.

## Caveats

1. Sqldelight (5 rewritten strings) and the gradle-plugin sbt/mill/scala-cli strings are unproven by CI (disabled); they stay proven only by static evidence (census 0, check-braces balance/token checks 0 findings, 2 justified TOKENS rows).
2. The "IntelliJ survival" claim rests on the script/simulated-collapse argument; no IDE reformat was ever run (every SUMMARY lists this as Unverified). Still unverified.
3. Criterion 4 (counts unchanged) is phase-time evidence; subsequent commits disabled 17 + 16 classes' worth of tests and added Phase 151 tests, so current counts differ for reasons unrelated to Phase 146. ROADMAP/REQUIREMENTS wording ("176 collapsed lines", "9 of 10 failures with E018") is still the stale text; 146-CLOSING.md "Orchestrator actions" asked for it to be rewritten before closing, and REQUIREMENTS.md line 177 / traceability line 376 still read Pending with the old text.

## Recommendation

Mark TESTFMT-01 Complete after rewriting its text per 146-CLOSING.md "Orchestrator actions", recording caveats 1 and 2 (Sqldelight and spike-class strings unproven until backlog 999.3/999.4 re-enable them).
