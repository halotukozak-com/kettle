# Phase 164: ZERO-SKIP-01 - Zero Skipped Tests and the Full Scala/Kotlin Matrix - Context

**Gathered:** 2026-11-14 (planning only)
**Status:** Drafted, not executed. Plan 164-01 is done as PR #68 (open, the user merges). Plans 164-02..07 are waiting on PR #68, on Phase 163 (PR #58) and on Phase 182 as listed in each plan.

## Phase Boundary

The number the dashboard tracks is "SKIPPED tests in the latest `main` run" plus "job combinations `main` runs that pull requests do not", both with target 0. This phase makes the first number mean something (a counter with a reason per test, machine readable), removes every cause of a loud skip, and records the second number as a decision with its cost.

## Measurement (run 43578870038, main at 95a8f604, conclusion success, 24 jobs)

Source: the HTML reports of the run's artifacts (`gh run download 43578870038`, class pages with a nonzero "skipped" counter). The artifacts hold no JUnit XML, so the reason strings below come from the sources, not from a report. Plan 164-02 adds the XML to the uploads.

| Class of skip | Tests (distinct) | Where | Cause | Owner | Treatment |
|---|---|---|---|---|---|
| Missing launcher (`@Disabled`, "needs sbt/Mill/scala-cli launchers", 999.4) | 25 in 16 classes (SpikeHarnessSmoke 4, ShadowMavenRepoProbe 3, SbtMajorVersionSplitProbe 2, SbtPluginHostileNeighbor 2, SbtPluginPurity 2, SbtToolClasspathIsolationProbe 2, the other 10 classes 1 each) | `kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/spike/*` | the runners have no sbt, Mill, scala-cli | Phase 163 (tag `external-launcher`, nightly job): after it the tests are excluded from the push/PR task and run nightly, so they are no longer SKIPPED on `main` | 164-05 re-measures after 163 |
| 20000-deep stack (`@Disabled`, 999.2) | 3: DeepRuntimeBackingSpecTest 2 (class level), DeepTreePicklerTest 1 | `kettle-tasty-emitter/src/test/kotlin/.../classfile/DeepRuntimeBackingSpecTest.kt`, `.../pickle/DeepTreePicklerTest.kt` | output is Theta(depth^2) (about 2.4 GB at 20000) | Phase 182 (pickler fix plus reduced depth with a growth-rate assertion, locked decision) | 164-03 re-measures after 182, no own fix |
| Flaky timing (`@EnabledIfSystemProperty kettle.spike.contextReuse.bench`) | 1: ContextReuseCanaryTest "wall clock - per-compile ContextBase versus shared ContextBase" | `kettle-testkit/src/test/kotlin/.../spike/ContextReuseCanaryTest.kt`, switch in `kettle-testkit/build.gradle.kts` (`kettleContextReuseBench`) | a wall-clock benchmark; asserts nothing about the ratio | none | 164-04 |
| **Total skipped in that run** | **29** | | | | matches the dashboard |

Not in the 29, and not a skip today:

- `kotlin-native` tagged tests (KettleKmpGroundTruthDualTargetTest, 4 methods): excluded by `excludeTags` unless `-PkmpNativeProbe=true`; the runners are linux-aarch64, which Kotlin/Native does not support as a build host. Excluded tests are not reported at all, so the counter cannot see them. Environment gate: 164-05.
- Version-gated fixtures (69 fixtures, 164-01 / PR #68): today filtered out silently; after the merge they are reported as SKIPPED with a `skipReason`. They are deliberately not in the 29. Expect the main counter to rise by up to 69 per Scala/Kotlin leg that gates them until 164-02 separates the classes.
- `@Disabled` / `assumeTrue` / `Assumptions` elsewhere: a repository search (`@Disabled|assumeTrue|assumeFalse|Assumptions|@EnabledIf|@DisabledIf|assumeThat|TestAbortedException`, Kotlin, Scala, Gradle scripts) finds exactly the 18 files above (16 spike classes, 2 Deep) plus ContextReuseCanaryTest. No `assume*` call exists. There is no "genuinely unsupported" skip: nothing to delete or to turn into a documented negative in this phase.

## Decision: how the zero target treats version-gated fixtures (recommendation, applied in 164-02 and 164-07)

Options:
1. Run every gated fixture on every leg. Not possible: the gates are real behavioural differences (Kotlin 1.9's K1 front end merges KMP expect/actual differently; features absent below a Scala minor). The fixture would fail or assert something false.
2. Declare them out of scope with a recorded reason. The reason already exists per fixture (`skipReason`, required by the parser after PR #68).

Recommendation: option 2. The counter has two numbers: `unexplained` (SKIPPED with no `not applicable on` prefix; target 0, gated in 164-07) and `by design` (SKIPPED whose message starts with `not applicable on`; reported per leg with the reason, no target, and a committed per-leg expectation so growth is a reviewed change). The roadmap sentence "no test is skipped" is read as "no unexplained skip". This keeps the dashboard card "Nieuruchamiane z powodu wersji" meaningful instead of merging it into an alarm that can never be 0. The user confirms the wording in 164-06 (one question, with the matrix decision).

## Existing facts the plans rely on

- `.github/workflows/ci.yml`: per-job uploads `reports-<job>-scala-<ver>` with path `**/build/reports/tests/**` (HTML only); `collect-reports` merges them into `test-reports-scala-<ver>`. `.github/scripts/` holds `failing_tests.py`, `scala_legs.py`, `test_scala_legs.py` (Python, `python3 -I`).
- Matrix today (run 43578870038): test-plugin, test-rest, test-gradle-plugin, collect-reports on 3 Scala legs on `main` (3.3.9, 3.9.0, 3.10.1); test-kt (Kotlin 1.9-2.4) only on the primary Scala leg (3.9.0), so 18 Scala x Kotlin combinations are not 18 but 6. Pull requests: primary leg only for test-gradle-plugin (ci.yml line 349 on main, PR #57 branch). Durations in that run: test-gradle-plugin 4/4/11 min (3.3.9/3.9.0/3.10.1), test-kt 1-2 min each, test-plugin and test-rest 1-2 min (build cache warm).
- Phase 163 plan 02 adds `-PexternalLaunchers` and the tag gate; plan 03 adds `.github/workflows/external-tools.yml` (nightly plus dispatch).
- DECISIONS-2026-11-14.md: jobs with secrets run on GitHub-hosted runners; this phase adds none.

## Constraints

All repo-bound text in English; no phase or plan numbers in code comments, workflow files, PR text; pins use `KNOWN-GAP: <reason>; flips when <condition>`; `gradle/libs.versions.toml` untouched; verification by CI evidence on a DRAFT pull request (`gh pr checks <n> --watch`), no local full suites; the user merges PRs.
