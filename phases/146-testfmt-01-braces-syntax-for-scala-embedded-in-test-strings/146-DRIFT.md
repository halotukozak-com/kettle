# Phase 146 drift report (plan 146-01, Task 1)

Measured at master HEAD d0ea4bddd7a74fabc78ad00ee5c8c1429eb00b97 (after Phases 138-144, 150 and the Phase 151 commits up to
151-19) in a detached worktree. `census.py --summary/--tsv/--detail`, `check-lists.py`, `check-braces.py --selftest` and
`check-braces.py --all` were run unmodified from `146-tools/`. The main tree had no foreign-dirty file at measurement time
(`git status --short`: only an untracked `.gitkeep` under Phase 151).

## 1. Live census versus planning time (HEAD 2ba9848f)

| module | files | strings | heur | collapsed | colon_open | eq_block | ctl_block | end | lambda | esc_open | esc_eq | interp | compiled | pos |
|--------|-------|---------|------|-----------|------------|----------|-----------|-----|--------|----------|--------|--------|----------|-----|
| kettle-compiler-plugin | 11 (11) | 13 (13) | 5 (5) | 0 (0) | 7 (7) | 7 (7) | 0 (0) | 0 | 0 | 0 | 0 | 4 (4) | 8 (8) | 4 (4) |
| kettle-gradle-plugin | 13 (14) | 33 (33) | 32 (32) | 0 (0) | 24 (24) | 11 (11) | 15 (15) | 0 | 0 | 0 | 1 (1) | 9 (9) | 11 (12) | 9 (10) |
| kettle-tasty-emitter | 34 (34) | 98 (98) | 0 (0) | 0 (0) | 38 (38) | 6 (6) | 1 (1) | 0 | 0 | 1 (1) | 0 | 3 (3) | 34 (34) | 5 (5) |
| kettle-testkit | 51 (51) | 134 (134) | 107 (107) | 0 (0) | 87 (87) | 77 (77) | 8 (8) | 0 | 0 | 1 (1) | 0 | 8 (8) | 51 (51) | 14 (14) |
| TOTAL | 109 (110) | 278 (278) | 144 (144) | 0 (0) | 156 (156) | 101 (101) | 24 (24) | 0 | 0 | 2 (2) | 1 (1) | 24 (24) | 104 (105) | 32 (33) |

Planning-time values in parentheses (from `census-planning.tsv`, 110 file rows). Classes: 134 SCALA-MARKED, 144 SCALA-HEUR, 14
ESCAPED. Trim split: SCALA-MARKED trimIndent 133, none 1; SCALA-HEUR trimIndent 135, none 9. Openers (colon + eq +
ctl) = 281; plus 2 `esc_open` and 1 `esc_eq`. 48 files carry at least one opener.

Explanation of the only difference: `kettle-gradle-plugin/.../KettleKmpGroundTruthTest.kt` had one ESCAPED row at planning time
(a `withClue("compiler args: $args\n" + ...)` message with a `\n`); Phases 144/150 rewrote that assertion, the row is gone.
It never held Scala. Everything else is identical row for row (`diff` of the two TSVs, columns 1-30, shows only that row).
Phase 151 (19 plans) touched `src/test` and fixtures but added no Scala-bearing triple-quoted string and removed none; Phases
138-140 had already moved the fixtures to `.scala` resources before planning time, so no further movement shows up here.

## 2. Comparison with the roadmap figures (2026-11-09)

| roadmap figure | live | verdict |
|----------------|------|---------|
| at least 176 collapsed lines in about 67 files | 0 collapsed lines | STALE (no string holds a block header and its first body statement on one line; the 176 matches only by coincidence the count of RESIDUAL findings below) |
| about 498 openers in about 111 files | 281 openers in 48 files (109 files hold strings) | STALE (Phases 138-140 moved most fixtures into `.scala` resources) |
| compiler-plugin 51 files | 5 files with openers (11 with strings) | STALE |
| testkit 7, gradle-plugin 6, tasty-emitter 3 | 23, 9, 11 files with openers | the roadmap per-module split does not describe the live tree |

## 3. Frozen batch lists versus live census (`check-lists.py`)

```
PLAN 02 files=7 work=111
PLAN 03 files=16 work=62
PLAN 04 files=14 work=65
PLAN 05 files=11 work=46
```

No MISSING, CHANGED or UNLISTED line was printed: all 48 files with openers are in the frozen lists with unchanged opener
counts. DEFER: none of the foreign-dirty test files (PluginDeriveFixture.kt, PluginDeriveFixtureFactoryTest.kt,
QualifiedNameTest.kt) appears in the census; the main tree currently holds no foreign dirt. Sizing: no plan exceeds 25 files
or 120 openers (largest: plan 02, 7 files and 111 openers; plan 03, 16 files). The live opener total (281) equals the planning
total, drift is 0 percent: no regeneration with `batch-lists.py`/`gen-plans.py` is recommended. Plans 02-05 batch lists are
valid as frozen.

## 4. Detector selftest (`check-braces.py --selftest`, full output)

```
form s1: FLAGGED colon_open=1
form s2: FLAGGED colon_open=1
form s3: FLAGGED with_open=1
form s4: FLAGGED colon_open=1
form s5: FLAGGED colon_open=1
form s6: FLAGGED eq_block=1
form s7: FLAGGED ctl_block=1
form s8: FLAGGED colon_open=1
form s9: FLAGGED lambda_open=1
form s10: FLAGGED lambda_open=1
form s11: FLAGGED colon_open=1
form s12: FLAGGED collapsed=1
form s13: FLAGGED ctl_block=1
form s14: FLAGGED ctl_block=2
form s15: FLAGGED end_marker=1
form s16: FLAGGED esc_open=1
form s17: FLAGGED esc_open=1
form s18: FLAGGED esc_eq=1
form s19: FLAGGED lambda_open=1
selftest: 19 forms, 0 missed, 0 false positives
```

## 5. Residual before any edit (`check-braces.py --all`)

109 files checked, 176 RESIDUAL lines. Sum of `counter=n` per kind: colon_open 156, eq_block 101, ctl_block 24, esc_open 2,
esc_eq 1, collapsed 0, with_open 0, lambda_open 0, end_marker 0. Lines per kind: colon_open 93, eq_block 61, ctl_block 19,
esc_open 2, esc_eq 1. These are exactly the census counters, so the detector and the census agree.

## 6. Census-class review (hand reading)

- compiled=0 files that hold strings: 2 (`MillPluginPurityTest.kt` 1 string, `MillScratchProject.kt` 2 strings). All three are
  Mill `build.mill` bodies (EXTERNAL-TOOL), already in braces form (`object probe extends ScalaModule {` / `}`), zero openers.
  Verdict SCALA (Mill DSL); no rewrite needed.
- SCALA-HEUR sample: every 4th row of the sorted list = 36 rows (more than the required 30), read in full for the first
  lines: 36 of 36 are Scala (consumer probes, Sbt/Mill/scala-cli build text, Scala 3 fixtures); rows 3-6, 10 (`object
  TransformConsumer:`, `object Probe:`, `object DirectUser:`) are the colon openers the batches convert; rows 9 and 4-5 are
  scala-cli/Mill build text and `appendLine` Mill lines already braced. Disagreements with the census class: 0.
- ESCAPED rows: 14, all read:
  - NOT-SCALA (prose or Kotlin source): DataClassIrOriginTest (assertion message), IrModuleExtractorTest and
    ValueClassIrProbeTest and the `kotlin:` parameters/`Other.kt` of PluginDeriveEmitChecksTest (Kotlin input),
    ExtensionGroundTruthTest:197 and MirrorFormalValidationTest:208 (assertion message ending in `:\n`; these two are the
    only `esc_open` hits and are false positives, keep rows NOT-SCALA for plans 03 and 05).
  - SCALA without any opener: ConsumerTransformCachingTest:87 (`object Unrelated`), ClassPicklerTest, CompanionClassWriterTest,
    Scala3ShapeGroundTruthTest, TastyFileWriterTest, TastyHeaderVersionTest (`class Foo`, `object Solo` one-liners without a
    body), TastyAttributionPassTest:164 (braced `object C {`).
  - MillPluginFixture (appendLine builder of Mill build files): one real `esc_eq` hit at line 410
    (`def probeClass(fqn: String): String =` followed by a two-line `try {...}` / `catch {...}` body). It is flagged by the
    detector; the rule mapping says to brace a multi-line `def` body, plan 04 (owner of the file) braces it.
  Verdicts that disagree with the census class: 2 (the two prose rows flagged `esc_open`).
- Census misses: searched `appendLine("object|class|...`, `"package ...\n` strings, `joinToString("\n")` over Scala lines,
  `listOf(`/`+` concatenations, and compared every tracked `.kt` file marked `//language=Scala` or `@Language("Scala")` with
  the census file list: no unlisted file, no missed Scala string. `joinToString("\n")` hits are messages, classpath listings
  and Kotlin sources. One out-of-scope observation: `kettle-coroutines-runtime/src/test/scala/.../FlowReifiedNegativeControlTest.scala:27`
  holds a Scala 3 string (`object Probe:` with a `stripMargin` body) inside a `.scala` test file; `.scala` files are out of
  scope by RULES section 1, so it is recorded and not migrated. No corrected census pattern is needed.
