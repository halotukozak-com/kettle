# Phase 146 closing report (plan 146-06)

Measured 2026-11-12 at master HEAD f77eea6041a2beec7e66add6deb29afea617ebe4 in detached worktrees. BASE (commit before Phase 146's
first source change) is 2cb0a8c5 (the 146-01 measurement commit).

## Closing census (`census.py --summary`)

| module | files | work_files | strings | collapsed | colon_open | with_open | eq_block | ctl_block | end_marker | lambda_open | esc_open | esc_eq |
|--------|-------|-----------|---------|-----------|-----------|-----------|----------|-----------|-----------|------------|---------|--------|
| kettle-compiler-plugin | 11 | 0 | 13 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-gradle-plugin | 13 | 0 | 33 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| kettle-tasty-emitter | 34 | 1 | 98 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 | 0 |
| kettle-testkit | 51 | 1 | 134 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 | 0 |
| TOTAL | 109 | 2 | 278 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 2 | 0 |

Planning/measurement figures (146-01): 281 openers (colon 156, eq 101, ctl 24) plus esc_open 2 and esc_eq 1; now all 0 except the
two esc_open rows, which are the NOT-SCALA assertion messages (ExtensionGroundTruthTest.kt:203, MirrorFormalValidationTest.kt:208)
ledgered in 146-05-keep.tsv and 146-03-keep.tsv. Ledger rows by reason: NOT-SCALA 2, GOLDEN-STAYS 0, other 0 (146-02, 146-04,
146-06 keep files hold a header only).

## Selftest

`check-braces.py --selftest`: 19 forms, all FLAGGED, `selftest: 19 forms, 0 missed, 0 false positives`.

## Residual and token check

`check-braces.py --all --balance` with the five ledgers: `109 files checked, 0 findings`, exit 0.

`check-braces.py --all --balance --tokens <BASE checkout>` : 109 files, 2 TOKENS rows, both justified and recorded by plan 146-03:

```
TOKENS .../ArrowFxCoroutinesRealLibraryConsumerProofTest.kt:166 -:=1            (lambda-colon "foo[T]: c ?=>" -> "foo[T] { c ?=>")
TOKENS .../KotestAssertionsCoreRealLibraryConsumerProofTest.kt:187 +(=1 +)=1    ("while it.hasNext do" -> "while (it.hasNext) {")
```

Stragglers: none. 146-DRIFT.md listed zero UNLISTED, DEFER or CHANGED files, and the census/check at HEAD found no file with
openers outside the ledgers. A by-hand grep over all 1060 test/testFixture/testkit-main `.kt` files for lines ending in `:`, `=>`,
`then`, `do`, `with`, `try`, `catch`, `finally`, `else` (the lambda-colon forms whose receiver contains `[` are invisible to the
detector regex) found no remaining Scala hit; the only `=>`-ending hits are braced forms (`{ pr =>`, `{ (a: KoinApplication) =>`,
`{ c ?=>`). The detector blind spot (receiver with `[...]`) was already hand-converted in plans 02 and 03 (Community2, Wave1,
ArrowFx x2).

## Production and test-method proof (BASE 2cb0a8c5 .. HEAD)

- `git diff --name-only 2cb0a8c5..master -- '*/src/main/*' | wc -l` = 0.
- Phase 146 commits (`git log --grep='(146-'`): f77eea60, 69356064, acede371, b3d1d0a3, 2cb0a8c5. Changed non-planning files since
  BASE: 47, all `.kt` tests (591 insertions, 296 deletions: closing-brace lines added, `end`/collapsed lines none).
- Annotation counts (`git show <rev>:<path> | grep -c '@Test\|@ParameterizedTest\|@TestFactory'`) for each of the 47 files:
  BASE total 137, HEAD total 137, 0 files differ.
- `git diff 2cb0a8c5..master` over the 47 files, added/removed lines matching `assume|Assumptions|@Test|@Disabled|@ParameterizedTest|@TestFactory|fun \``:
  0 hits. Assume/skip counts unchanged (testkit skipped 1 before and after).

## Full kettle-testkit parity

BEFORE = master HEAD with the four Phase 146 `.kt` commits reverted with `git revert --no-commit` in a detached worktree (no conflict);
AFTER = master HEAD. Each: `./gradlew --offline -I force36.init.gradle :kettle-testkit:cleanTest :kettle-testkit:test --console=plain
--continue --no-daemon --rerun-tasks`, run sequentially, `~/.kettle/consumer-cache` cleared before each.

| side | tests | failures | errors | skipped |
|------|-------|----------|--------|---------|
| 146-01 baseline (d0ea4bdd) | 468 | 13 | 0 | 1 |
| before (146 reverted) | 468 | 13 | 0 | 1 |
| after (HEAD) | 468 | 13 | 0 | 1 |

`test-counts.py compare` exit 0 (before/after per-testcase statuses identical; the FAIL set is identical: SqldelightRuntimeRealLibraryConsumerProofTest 5,
VarargFixtureTest 1, VersionSkewConsumerProofTest 7). These 13 are the known Phase 151 behaviour-change failures; a Phase 151
plan updates them. Baselines: `146-baselines/kettle-testkit-146-06-full.{before,after}.{totals,cases}`.

## Other modules

- Class-scoped compares from the batch plans: kettle-compiler-plugin 31/0 before=after (04), kettle-gradle-plugin 54 tests, 42 failures, 3 skipped before=after (04),
  kettle-tasty-emitter 35/0 before=after (05), kettle-testkit batches 18 (5 pre-existing failures) and 62/0 (02, 03). All compare exit 0.
- kettle-gradle-plugin full-module offline baseline at HEAD (this plan; no before run, the batch-04 class-scoped compare is the
  parity evidence): 79 tests, 53 failures, 0 errors, 3 skipped, 0 `E018` hits (log and result XML). Failures are environmental
  (Maven Central HTTP 429 seen 146 times, sbt launcher and kotlin-stdlib artifacts not retrievable offline). Recorded as CI-PENDING.
  Baseline: `146-baselines/kettle-gradle-plugin-146-06-full.after.{totals,cases}`.

## Criteria

1. Collapsed fixtures: census `collapsed` = 0 now and at planning time and in 146-01 (the roadmap "176 lines in about 67 files" was
   measured on 2026-11-09 before Phases 138-140 moved fixtures to `.scala` resources; it is stale; the 176 equals by coincidence the
   RESIDUAL line count before the rewrite). PASS (nothing to collapse; zero openers remain).
2. Remaining openers converted or ledgered: 281 openers in 48 files at start (146-01) -> 0 outside the ledger; ledger = 2 NOT-SCALA
   prose rows. The rewrite was script-assisted (indent-to-brace converters whose diffs were read in full, plus hand edits for
   try/catch and lambda-colons), not purely manual; disclosed in the batch SUMMARYs. PASS.
3. Roadmap says 9 failing `:kettle-testkit:test` classes with `[E018]`. Measured: 0 E018 hits (146-01 full run, and again in both 146-06 full
   runs: `grep -rl E018` over test results 0, log 0). `:kettle-testkit:test` at HEAD has 468 tests, 13 failures in 3 classes, none E018
   (see above); the E018 mechanism exists only when an `=` header's block body is joined onto its line (146-MEASUREMENTS section 3),
   which no string does. The roadmap statement is false at HEAD; this phase fixed no failing class and none was attributable to
   indentation. PASS as a recorded finding.
4. Per-module counts unchanged: testkit full compare exit 0 (468/13/0/1 both sides), other modules class-scoped compares exit 0. PASS.

IntelliJ survival: evidence is `check-braces.py` (no construct whose meaning depends on line breaks remains outside the ledger; balance
and token checks clean). Simulated-collapse argument: a formatter that joins a header ending in `{` with its first body line still
yields valid Scala (`object A { def run = 1 ... }`), which is why braces survive and indentation does not (the contrary
experiment is the E103/E018/E040 table in 146-MEASUREMENTS section 3). No IDE reformat was run.

## Not proven locally (merged; CI verifies)

| class / area | reason |
|--------------|--------|
| kettle-gradle-plugin sbt/mill/scala-cli/TestKit consumer strings (SbtZincRecompileSetProbeTest, SbtPluginFixture, SbtPluginSubstitutionTest, ScalaCliExportMillTest, ScalaCliExportSbtTest, KettleConsumerSampleProject, MillPluginFixture, SbtScratchProject, ScalaConsumerDependencyTest) | offline: HTTP 429, launcher and artifacts unavailable; failing in both before and after |
| MillPluginArrowValidationTest, 2 MillPluginPurityTest cases | skipped (3) |
| SqldelightRuntimeRealLibraryConsumerProofTest strings at :237, :295, :327, :372, :402 | tests fail at a pre-existing Phase 151 diagnostic before reaching a typecheck of the rewritten text |
| VarargFixtureTest, VersionSkewConsumerProofTest | pre-existing Phase 151 failures, not in a batch list |

## CI hand-off commands

```
git push   # orchestrator
./gradlew :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test :kettle-testkit:test --continue --console=plain
```

Expected totals: tasty-emitter whole module green; compiler-plugin whole module green; testkit 468 tests with the 13 known
Phase 151 failures until the Phase 151 test-update plan lands (then 0); gradle-plugin green on CI (offline local: 79/53/0/3).

## Orchestrator actions

BEFORE marking Phase 146 done, rewrite to the measured reality in ROADMAP success criteria and the TESTFMT-01 text of REQUIREMENTS.md:

- Criterion 1: "176 collapsed lines in about 67 files" -> "0 collapsed lines remain; 281 indentation-significant openers in 48 files converted to braces".
- Criterion 2: "converted file by file (manual edits)" -> "converted with script-assisted rewrites (diffs read in full, disclosed in the batch SUMMARYs), verified by check-braces.py (0 residual outside 2 NOT-SCALA ledger rows)".
- Criterion 3: "9 failing kettle-testkit classes with [E018]" -> "No kettle-testkit class fails with [E018] at HEAD (measured: 0 E018 hits in 468 tests, 2026-11-12); the 13 failures in 3 classes are Phase 151 behaviour changes; per-testcase outcomes are identical before and after the rewrite."

Then push, watch CI, and mark TESTFMT-01 and Phase 146 done only on green CI.
