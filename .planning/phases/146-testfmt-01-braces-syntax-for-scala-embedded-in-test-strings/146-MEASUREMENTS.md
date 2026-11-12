# Phase 146 measurements (plan 146-01)

Measured at master HEAD d0ea4bddd7a74fabc78ad00ee5c8c1429eb00b97 on 2026-11-12. This file overrides 146-RULES.md where they
disagree; none of the sections below contradicts it.

## 1. Live census totals

109 files with Scala strings, 48 with indentation-significant openers, 278 strings (134 SCALA-MARKED, 144 SCALA-HEUR), plus 14
ESCAPED rows. Collapsed 0; colon_open 156; eq_block 101; ctl_block 24; with_open 0; end_marker 0; lambda_open 0; esc_open 2 (both
false positives: assertion messages); esc_eq 1 (MillPluginFixture.kt:410, real). 281 openers. Forms: 248 raw/trimIndent, 20
interpolated/trimIndent, 6 raw without trim, 4 interpolated without trim. Identical to planning time except one fewer file
(KettleKmpGroundTruthTest.kt lost its only ESCAPED row). `check-braces.py --all`: 176 RESIDUAL lines, same counters.
Rule impact: none; RULES stands.

## 2. Criterion 3 (E018 per class)

Full `:kettle-testkit:test` (offline, worktree, `--rerun-tasks`): 468 tests, 13 failures, 0 errors, 1 skipped (the planning-time
414 / 0 figure is stale because Phase 151 added tests). Failing classes (3):
- SqldelightRuntimeRealLibraryConsumerProofTest (5 cases): missing `SqlDriver.addListener`/`removeListener` in the derived
  surface; `[E231]`/`[E038]` and `[E007]` because `notifyListeners` is now `Array[String]` (non-last vararg encoding landed by
  Phase 151); one assertion on the refused list.
- VarargFixtureTest (1 case): "expected leadingVararg to stay refused; mapperUnsupported was: []" (the refusal was lifted).
- VersionSkewConsumerProofTest (7 cases, kt19/kt20/kt21/kt24 variants): a skipped `Meters.equals-impl` diagnostic is now emitted.
All 13 are Phase 151 behavior changes whose tests have not been updated yet. `grep -rl E018` over the test results and the log:
0 hits. So: no E018 failure, no failure caused by indentation versus braces; the roadmap's "9 failing classes with E018" is stale
and false at HEAD. The 13 failures are not in Phase 146's scope; they are a Phase 151 follow-up (CI-PENDING: the latest CI master
run seen was cancelled/success on commits before 151-19). Of the three classes only SqldelightRuntimeRealLibraryConsumerProofTest
is in a batch list (plan 02, 18 openers); plan 02's before/after parity comparison must tolerate its pre-existing failures
(per-testcase outcomes identical, FAIL stays FAIL) or the Phase 151 owner must fix the tests first.
Rule impact: RULES section 8 `compare` requires equal outcomes, which holds with failing cases unchanged; plan 02 must record
those 5 cases as pre-existing failures.

## 3. Collapse experiment (real Scala compiler through ScalaOracle, scratch test deleted afterwards)

| variant | result |
|---------|--------|
| a: `object A:` + indented `def run =` block | OK |
| b: `object A: def run: String = val x = "a"; x` | `[E103] Syntax Error` 1:41 "Illegal start of toplevel definition" preceded by "end of toplevel definition expected but ':' found" at 1:9 |
| b2: braced `object A {` with `def run: String = val x = 1` on one line | `[E018] Syntax Error` 2:20 "expression expected but val found" |
| c: braces form of a | OK |
| d1: `given Ord[Int] with` + indented def | OK |
| d2: `given Ord[Int] with def lt(...) = ...` collapsed | `[E040] Syntax Error` 2:20 "an identifier expected, but 'def' found" |
| d3: `given Ord[Int] with {` ... `}` | OK |

E018 is produced by an `=` header whose block body was joined onto its line; the object-colon collapse yields E103/E040 instead.
Rule impact: RULES section 3 stands (a braced `def f = {` closes the E018 case; the one-line `def f = expr` row stays unchanged
because only a definition-starting body is affected).

## 4. Sink totals and fixture entry points

278 strings: COMPILED 246 (+ escaped one-liners compiled), EXTERNAL-TOOL 32 (Mill, sbt, scala-cli, Gradle scala plugin consumer
projects), GOLDEN-STAYS 0, TEXT-INPUT 0, NOT-SCALA decided per string by the batches (the file-level 3 NOT-SCALA rows in
146-sinks.tsv are the prose-only ESCAPED files). Entry points: `ScalaOracle.compile`, `DerivedJarAssembler`, `ConsumerFixture`,
`PluginDeriveFixture` (ScalaOracle at PluginDeriveFixture.kt:556/567), `TastyInspector`, `ExternalLauncher` (sbt/mill/scala-cli,
`assumeLauncherPresent` skips when the launcher is missing; sbt, mill and scala-cli ARE installed under /opt/homebrew/bin on
this machine, but Mill 1.0.6 bootstrap tests skip offline), Gradle TestKit (`KettleConsumerSampleProject`).
Rule impact: none; plans 03/04/05 should expect few or no GOLDEN-STAYS rows.

## 5. Position-sensitive files

83 grep hits read in 26 census files: POSITION-SENSITIVE 0 (146-positions.tsv). Plans need no position ledger rows other than
"none, grep hit count".

## 6. DEPENDS-ON-FORM hits

0. No `-no-indent`, `-indent`, `-rewrite`, `-source`, `-new-syntax`, `-old-syntax`, `-language:` option and no assertion on the
textual form of Scala source in the test tree. `-Werror` option lists are form-independent.

## 7. Batch sizing verdict

Plans 02-05: 7/16/14/11 files, openers 111/62/65/46 (note: work column of batch-lists). None exceeds 25 files or 120 openers.
Live opener total equals the planning total (drift 0 percent). No regeneration. Zero MISSING, CHANGED, UNLISTED files; no
foreign-dirty test file in the census; the main tree currently has no foreign-dirty file besides an untracked `.gitkeep`.
Rule impact: none.
