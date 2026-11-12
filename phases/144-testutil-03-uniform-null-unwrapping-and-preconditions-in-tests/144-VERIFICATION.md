---
phase: 144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests
verified: 2026-11-12
status: passed
re_verification: true
supersedes: the 2026-11 plan-144-19 report (status passed, heavy modules Unverified pending CI); this report re-greps master 75e29fad and adds the CI evidence
score: 4/4 roadmap criteria, CI evidence present
unexplained_matches: 0 for the constructs the phase tracks; 5 `?: throw AssertionError` + 2 `?: throw ClassNotFoundException` not individually recorded (non-blocking, see below)
---

# Phase 144 verification (TESTUTIL-03)

Tree: master 75e29fad (head of CI run 43284635595). Scope of every grep: `*/src/test/*`, `*/src/testFixtures/*`, `kettle-testkit/src/main/*`, resources excluded, `git grep -nF`.

## CI evidence

`gh run view 43284635595 --json jobs`: 14 of 14 jobs `success`, including test-rest, test-kt19, test-kt20, test-kt21, test-kt22, test-kt23, test-kt24, test-plugin, test-gradle-plugin, build, lint, showcase, resolve, collect-reports. This closes the plan-144-19 "Unverified until CI" items. Caveat: later backlog items (999.2, 999.3, 999.4) disabled or excluded some tests, so green does not prove those tests; they are outside this phase's acceptance.

## Acceptance vs evidence

| Criterion | Evidence | Status |
|-----------|----------|--------|
| Closing re-grep per construct, zero unexplained | table below | PASS |
| Each kept site has a recorded reason | `144-keep-ledger.tsv` (19 EXCEPTION-TYPE rows), `144-prod-ledger.tsv` (testkit-main, out of scope per CONTEXT), `144-RULES.md` line 99 (member helpers) | PASS |
| Module pass/fail/skip counts unchanged | phase SUMMARYs plus 144-VERIFICATION section 4 (before/after compares exit 0); CI green on all test jobs | PASS |
| No production code changed | plan 144-19 report: `git log --grep='(144-[0-9]' -- '*/src/main/*'` lists nothing | PASS (carried, not re-run) |

## Current-tree re-grep (total matches / non-comment matches)

| Construct | Total | Non-comment | Where the non-comment matches are |
|-----------|-------|-------------|-----------------------------------|
| `!!` | 2 | 0 | both in comments |
| `requireNotNull(` | 4 | 0 | comments only |
| `checkNotNull(` | 5 | 5 | all in `PluginDeriveFixture.kt` (4 ledger rows reqnn plus 1 comment-adjacent line; EXCEPTION-TYPE keeps) |
| `check(` | 22 | 20 | 12 in `PluginDeriveFixture.kt` (keep ledger), 7 in `kettle-testkit/src/main/.../ConsumerJarOracle.kt` (lines 34, 102, 104, 106, 128, 131, 133; `144-prod-ledger.tsv`), 1 more fixture-file line in the ledger set |
| `require(` | 12 | 11 | 1 `ScalaVersions.kt:25` (prod-ledger); the rest are `setup.require("...")` / `fun require(key)` member calls on `SetupProperties` (not stdlib, RULES line 99): `ScalaExecFixture.kt:42`, `TastyDumpFixture.kt:80,85,89`, `ConsumerFixture.kt:94,101,120`, `FixtureDirectories.kt:24` |
| `error(` | 14 | 14 | `PluginDeriveFixture.kt:447` and `BspProbeSupport.kt:177` (keep ledger); `ConsumerJarOracle.kt:33,75`, `FixtureDescription.kt:14`, `FixtureDirectories.kt:25`, `ScalaOracle.kt:35,48,57,133` (prod-ledger, testkit main); `SbtScratchProject.kt:101,108` is Scala `sys.error` inside a string; `EmitterMatchersTest.kt:22` and `ScalaCompileResultMatchers.kt:13` are string content "error(s)" |
| `?: error` | 8 | 8 | all in `kettle-testkit/src/main` (`ConsumerJarOracle`, `FixtureDescription`, `FixtureDirectories`, `ScalaOracle`), all prod-ledger rows |
| `?: throw` | 9 | 9 | see "Matches not individually recorded" |

Residual count of the phase's own tool at closing (from the earlier report): `UNEXPLAINED 0`, `ASSUME 8`.

## Matches not individually recorded (non-blocking)

`?: throw` was in the requirement's measurement text but the phase census tracked only `?: error` and `?: fail(`, so these are not in any ledger. None is a null-unwrap-by-`!!` or a stdlib precondition, and none changes failure type to something the phase forbids:

- `?: throw AssertionError(...)` (5, already the target failure type, equivalent to `fail`):
  `kettle-gradle-plugin/.../MillClasspathOverrideProbeTest.kt:133,137`, `kettle-testkit/.../CompanionFixtureTest.kt:96,299`, `kettle-testkit/.../DataObjectFixtureTest.kt:91`.
- `?: throw ClassNotFoundException(name)` (2, required by the ClassLoader contract, not an assertion):
  `PropertyNameBridgeClassHostTest.kt:117`, `InMemoryClassLoader.kt:17`.
- `ConsumerFixture.kt:329` (`thrown.cause ?: thrown`) is not a throw construct.

Unexplained matches for tracked constructs: 0. Unrecorded `?: throw` sites: 7 (5 AssertionError, 2 ClassNotFoundException), cosmetic.

## Open decision (carried from the phase, not a gap)

17 to 22 rows in `144-prod-ledger.tsv`: assertion-style `check`/`error`/`require` inside `kettle-testkit/src/main` (`ConsumerJarOracle`, `ScalaOracle`, `FixtureDescription`, `FixtureDirectories`, `ScalaVersions`) were declared out of scope by CONTEXT. Convert in a later phase or keep.

## Recommendation

Mark TESTUTIL-03 (phase 144 row) Complete: all acceptance criteria hold on the current tree and CI run 43284635595 is green on every test job.
