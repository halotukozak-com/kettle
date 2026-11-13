# 147-01 gate evidence: report-artifact parity of the split layout

CI run: 42853684303 sha: 9b21624976b29384a897e01b1e15cdf8f6647591
OLD run: 42812021957 sha: f4725a92709f244d6933830a3e13b853de70b886
OLD (warm-cache rerun, same layout) run: 42817056674 sha: 76700364abc09fc47873d33b398c9742e20b1ee5
MID run (first split, before showcase): 42825817317 sha: dc40ec9f2133f26be3527f5ad48fd9d47db2b1e6

VERDICT: PASS

## What was checked

1. Jobs. Run 42853684303 (conclusion success) has resolve, lint, build, test-kt19..24, test-default, showcase, collect-reports. All started within 1 s of each other (16:21:37 to 16:21:38) and overlapped; collect-reports (16:32:06) waited for test-default and test-kt. Artifacts: `test-reports-scala-3.9.0` (merged), `reports-test-default-scala-3.9.0`, `reports-test-kt19..24-scala-3.9.0`.
2. Layout. The merged artifact root is `<module>/build/reports/tests/<task>/...`, identical to the old artifact: the same 12 modules (kettle-compiler-plugin, -consumer, -consumer-support, -coroutines-runtime, -gradle-plugin, -mapper, -metadata-frontend, -model, -runtime, -tasty-emitter, -testkit, -util) and the same task dirs (`test` everywhere, plus `testKt19..24` under kettle-compiler-plugin). Nothing present in the old artifact is missing in the new one, and no new directory appeared.
3. Case lists. `html_cases.py` was run (all 12 modules, every task dir, sorted) on the artifacts of runs 42853684303, 42812021957, 42817056674 and 42825817317. Old runs 42812021957 and 42817056674 produce identical case lists (same tests, only timing differs). Result new vs old, per module/task:
   - Identical (0 differing lines): kettle-consumer-support (29), kettle-consumer (45), kettle-coroutines-runtime (15), kettle-gradle-plugin (112), kettle-metadata-frontend (152), kettle-runtime (35), kettle-testkit (409), kettle-util (19).
   - Different, kettle-mapper (445 -> 439), kettle-model (180 -> 177), kettle-tasty-emitter (746 -> 748), kettle-compiler-plugin `test` (732 -> 746) and testKt19..24 (e.g. 678 -> 762 for 19).
4. FAIL count is 0 in both the old and the new artifact; SKIP counts per task are unchanged except for the testKt19..22 lines (see below).

## The differences, and why they are not a parity break

The old and new runs are 53 commits apart (63 for the cold OLD run) (`git diff --name-status 76700364 9b216249 -- '*src/test*'` and `git diff --name-only` of the full range); the Phase 140 fixture migration deleted or rewrote test classes between the two shas. Every differing case (removed or added, across every module and task dir) was mapped to its class: each class is either a test file changed in that range, or a `*FixtureFactoryTest` (a factory whose cases are generated from resource directories). Unexplained cases: 0.

Quantified:
- `PluginDeriveFixtureFactoryTest` cases: 261 in the old artifact, 417 in the new one (+156). `pluginDeriveFixtures/*/setup.properties` count at the two shas: 261 and 417. Exact match.
- kettle-compiler-plugin `test`: 146 cases removed (deleted or rewritten classes such as `SuspendClassMemberRuntimeRoundTripTest`, `OperatorOverloadAcceptanceTest`, `ContextParameterAcceptanceTest`, all in the changed-file list), 160 added (156 fixture cases plus 4 in changed classes). Net +14, matching 732 -> 746.
- kettle-mapper -6 and kettle-model -5/+2 are the removed `higher-kinded` / out-of-scope-parameter-kind cases, and kettle-tasty-emitter -2/+4 the `scala-arrow-*` / `scala-auxctor-*` fixture cases that replaced them; the matching test files are in the changed list.
- testKt19..22 SKIP counts rose (40 -> 112, 10 -> 82, 10 -> 82, 10 -> 46) because the 156 added fixture cases are gated by Kotlin line (assumption-skipped on lines below the one that supports them); testKt23/24 skip none. This is a property of the fixtures, not of the split.
- Within the new artifact `test` and `testKt24` are identical in size (746); the only case present in `test` and absent from testKt23 is the Kotlin-line-specific `ContextParameterIrProbeTest#context parameters compile with no extra compiler flag under the pinned kotlin-compiler()`, and the same single case differs in the old artifact.

## Limit of this evidence

No pre-split run exists for the same sha as a split run, so equality could not be checked as byte-identical lists. The check used is: structure identical, 8 of 12 modules identical, remaining differences fully attributable to the test-source diff between the shas, fixture count reconciles exactly. A case that disappeared without a source change would have shown up as an unexplained case; none did.

## Timing and cache (also see 147-03-TIMINGS.md)

- Old single `build` job, cold cache: 2040 s (run 42812021957, wall 2053 s). Old warm rerun (Gradle build cache restored test results): 518 s (run 42817056674).
- New split run: 657 s from first job start to last job end (660 s from run creation); critical path is `test-default` (627 s).
- setup-gradle cache: every job restored a cache entry (`Cache hit for restore-key` in all 10 jobs, the job-id-scoped `gradle-home-v1|Linux-X64|<job>[...]` key plus the shared dependency/transform entries). Read-only jobs (lint, showcase, test-kt) did not save; writers (build, test-default) saved. This confirms the 147-01 summary's earlier, previously unverified assumption in practice: readers restore from the writer's keys.
