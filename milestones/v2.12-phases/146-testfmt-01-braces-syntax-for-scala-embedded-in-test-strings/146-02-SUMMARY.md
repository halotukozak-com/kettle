# Phase 146 Plan 02: Braces syntax for embedded Scala, batch 02 Summary

All 17 Scala strings in 7 kettle-testkit consumer test files now use braces instead of significant indentation. The class-scoped before/after run is identical per testcase (18 tests, the same 5 pre-existing failures).

## What changed

Seven files under `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/`: `Community2AllEightCollisionTest.kt`, `AllLibrariesCollisionTest.kt`, `SqldelightRuntimeRealLibraryConsumerProofTest.kt`, `Wave1CollisionTest.kt`, `CollectionsLoggingHtmlKoinCollisionTest.kt`, `KotestOkioSqldelightKotlinxIoCollisionTest.kt`, `OkioRealLibraryConsumerProofTest.kt`. Only Scala text inside raw strings changed (231 insertions, 116 deletions, all in string bodies); no test method, annotation or Kotlin code outside a string was touched.

Openers converted (census total 111 = colon 57 + `=` blocks 49 + control blocks 5; per-string split in the ledger):

- template colon openers (`object`, `class ... extends ...:`, `enum`) became `... {` with a closing `}` at the header indentation;
- multi-line `def`/`val` `=` bodies became `= {` ... `}` (single-expression `=` bodies, e.g. `val nameArg =` plus one line, left unchanged per rules section 3);
- `try`/`finally` (CollectionsLoggingHtmlKoin, AllLibraries Koin probe) became `try {` ... `} finally {` ... `}`;
- `try` + `catch case _: AssertionError => true` (Community2, Wave1 `verifyFails`) became `try {` ... `} catch {` newline `case _: AssertionError => true` newline `}`;
- two lambda-colon sites the census detector does not see (`val fut = Future.fromSuspend[Unit]:` in Community2 and Wave1, because the header contains `[`) became `Future.fromSuspend[Unit] {` ... `}`. This is a detector blind spot (`LAMBDA_COLON`/`colon_open` regex does not allow `[` in the receiver); the residual check does not flag them, so they are recorded here.

Scripted-rewrite disclosure: the colon/`with`/`=` openers were rewritten by a throwaway script (`p146-02-conv.py` in the session scratchpad, a reuse of the census opener logic that appends ` {` to the header and inserts `}` after the last deeper-indented line, innermost first). Its full diff was read line by line. The `try`/`catch`/`finally` blocks and the two `fromSuspend` blocks were edited by exact-match replacement script (also read). Evidence: `check-braces.py --balance --tokens` prints nothing, and the compiled strings pass the real Scala compiler (parity run below).

## Evidence

- Base commit both worktrees were cut from: `2cb0a8c5` (`git rev-parse HEAD` at start).
- Run: `:kettle-testkit:cleanTest :kettle-testkit:test` filtered to the 7 classes (`scope-tests.py`), `--offline`, force36 init script, `--rerun-tasks --no-daemon`, before tree first, then after tree, sequentially.

| side | tests | failures | errors | skipped |
|------|-------|----------|--------|---------|
| before | 18 | 5 | 0 | 0 |
| after | 18 | 5 | 0 | 0 |

`test-counts.py compare` exit code: 0 (per-testcase names and statuses identical).

The 5 failures are the known pre-existing Phase 151 behaviour changes, all in `SqldelightRuntimeRealLibraryConsumerProofTest`, identical before and after (same 5 testcases FAIL): "the real jar derives and none of the smoke call sites is skipped or refused", "SqlDriver addListener is not callable through the derived interface -- non-last vararg refused", "a Scala SqlDriver stub's currentTransaction and inherited close dispatch...", "a Scala Query of String subclass runs executeAsOne...", "the real vararg notifyListeners compiles but neither its override nor its call reaches the Java varargs method". They were not fixed. Because three of them fail on a Scala compile diagnostic, their failure text was compared as well: the diffs between before and after are limited to the header line now ending in `{` and shifted line numbers inside the diagnostic message (E231 at `InterfaceStubs.scala` 22:12 -> 25:12, E038 40:15 -> 43:15, E007 `NotifyProbe.scala` 15:27 -> 17:27) plus JVM object hashes; the same error codes and messages appear on both sides. The compiler therefore parsed the rewritten strings of those tests, but their later type-checking results are not a proof of semantic equality (see Not proven locally).

Compile hygiene (`:kettle-testkit:compileTestKotlin`): before `e:` 0, `w:` 6; after `e:` 0, `w:` 6; normalised `w:` multiset identical.

Note: kettle-testkit shares `~/.kettle/consumer-cache` machine-wide with the sibling executors that ran in parallel; this can affect timing only, not results.

## String ledger

All 17 strings are COMPILED (the text reaches `ConsumerJarOracle.compileAgainst` / `compile(...)` / `ScalaOracle` through `DerivedJarAssembler`); proof is the class run. Census class SCALA-MARKED = `//language=Scala`, SCALA-HEUR = recognised by Scala syntax.

| string | census class | sink | openers converted (census) |
|--------|--------------|------|----------------------------|
| Community2AllEightCollisionTest.kt:126 | SCALA-MARKED | COMPILED | colon 12, eq 11, ctl 1 (+1 fromSuspend) |
| AllLibrariesCollisionTest.kt:224 | SCALA-MARKED | COMPILED | colon 10, eq 10, ctl 1 |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:182 | SCALA-HEUR | COMPILED | colon 2, eq 1 |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:211 | SCALA-HEUR | COMPILED | colon 1, eq 1 |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:237 | SCALA-HEUR | COMPILED | colon 4, eq 1 |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:295 | SCALA-HEUR | COMPILED | colon 1, eq 1 |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:327 | SCALA-HEUR | COMPILED | colon 2, eq 2 |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:372 | SCALA-HEUR | COMPILED | colon 1 |
| SqldelightRuntimeRealLibraryConsumerProofTest.kt:402 | SCALA-HEUR | COMPILED | colon 1 |
| Wave1CollisionTest.kt:146 | SCALA-MARKED | COMPILED | colon 7, eq 7, ctl 1 (+1 fromSuspend) |
| CollectionsLoggingHtmlKoinCollisionTest.kt:126 | SCALA-MARKED | COMPILED | colon 5, eq 5, ctl 2 |
| KotestOkioSqldelightKotlinxIoCollisionTest.kt:109 | SCALA-MARKED | COMPILED | colon 6, eq 5 |
| OkioRealLibraryConsumerProofTest.kt:143 | SCALA-MARKED | COMPILED | colon 1, eq 1 |
| OkioRealLibraryConsumerProofTest.kt:184 | SCALA-MARKED | COMPILED | colon 1, eq 1 |
| OkioRealLibraryConsumerProofTest.kt:222 | SCALA-MARKED | COMPILED | colon 1, eq 1 |
| OkioRealLibraryConsumerProofTest.kt:257 | SCALA-MARKED | COMPILED | colon 1, eq 1 |
| OkioRealLibraryConsumerProofTest.kt:295 | SCALA-MARKED | COMPILED | colon 1, eq 1 |

No ESCAPED row, no TEXT-INPUT or GOLDEN-STAYS string, no `compiled=0` file in this batch. Templates: no string carries a Kotlin `$` template; trimIndent margins unchanged (closing braces sit at the header indentation).

## Position ledger

No position-dependent assertion in these files: `grep -nEi 'line|LineNumber|Position|\.scala:[0-9]+|:[0-9]+:[0-9]+|startLine|sourcePos|\.pos|\.line|column'` over the 7 files printed 0 hits. No expected number was edited. The only line-dependent text is compiler diagnostic output in the failure messages of the 3 pre-existing failures (above); it is produced, not asserted.

## Residual check output

`check-braces.py --balance --tokens <before-tree> --ledger 146-02-keep.tsv <7 files>`: `7 files checked, 0 findings`, exit 0. `check-braces.py --selftest`: `selftest: 19 forms, 0 missed, 0 false positives`.

## Not proven locally

- Semantic compile result of the Scala strings used by the 5 pre-existing failing Sqldelight testcases (strings at SqldelightRuntimeRealLibraryConsumerProofTest.kt:237, 295, 327, 372, 402): the compiler parses them and reports the same type errors as before, but those tests stop at the pre-existing diagnostic, so a successful typecheck/run of the rewritten text is only proven for the other two strings (:182, :211) and the other six files. The closing plan / CI should re-run this class once Phase 151 settles.
- No class of this batch was skipped in either run.

## Kept sites

None (`146-02-keep.tsv` holds only a header comment).

## Deferred: foreign-dirty

None. All 7 files were clean in the main tree.

## Deviations

- [Rule 3 - tooling] The class-scoped `--tests` filters had to be passed to Gradle without the single quotes that `scope-tests.py` prints (the first before run matched no tests; it was rerun, no result of it is used).
- Two lambda-colon sites missed by the census detector were converted anyway (see What changed). The detector regex should accept `[...]` in the receiver; `check-braces.py` was not changed here.

## Unverified

IDE reformat was not run; full-module `:kettle-testkit:test` was not run (CI / closing plan); sbt/mill/scala-cli tools are not involved in this batch.
