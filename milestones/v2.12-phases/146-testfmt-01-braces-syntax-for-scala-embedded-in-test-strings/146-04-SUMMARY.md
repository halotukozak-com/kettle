---
phase: 146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings
plan: 04
subsystem: testing
tags: [braces, scala-in-strings, kettle-compiler-plugin, kettle-gradle-plugin]
requires: [146-01]
provides: [braces syntax in 14 test files of kettle-compiler-plugin and kettle-gradle-plugin]
key-files:
  modified: [14 test sources, see What changed]
  created: [146-04-keep.tsv, 146-baselines/*-146-04.*]
metrics:
  completed: 2026-11-12
---

# Phase 146 Plan 04: Braces for embedded Scala, kettle-compiler-plugin and kettle-gradle-plugin

All indentation-significant constructs in the Scala strings of 14 files were converted to braces by hand; check-braces
prints nothing, per-testcase parity is identical in both modules, but most kettle-gradle-plugin strings are external-tool
fixtures that cannot run offline here (identical failures before and after, left to CI).

## What changed

14 files, 134 insertions, 67 deletions, all inside Scala string text; no test method, annotation or Kotlin code touched.
Hand edits through exact-match replacement scripts (the scripts asserted each old block occurs exactly once; I read every
diff). Two `sed` range edits on ScalaCliExportMillTest.kt / ScalaCliExportSbtTest.kt (with a backup suffix, removed); the
diff of both was read in full.

Openers converted (the 65 census openers plus the one esc_eq builder hit):
- `object X:` -> `object X {` (all files); one-line collapsed bodies such as `object DirectUser:` + `def describe ... = expr`
  became a braced object (SbtZincRecompileSetProbeTest, SbtScratchProject, TransformMain objects).
- `def f: T =` + multi-line body -> `def f: T = {` ... `}` (consumers in all files; ArrowMillMain / ArrowSbtMain `main`).
- `x match` + case lines -> `x match {` ... `}` (Money bumped match, DepConsumer `shape`, ARROW consumer describe* and
  variance/swap matches, Greeting/Ledger matches).
- MillPluginFixture.kt: the esc_eq hit (`appendLine("    def probeClass(fqn: String): String =")` and its two-line try/catch
  body) became `= {` with an added `appendLine("    }")`.
- `end` markers: none existed. Lambda colons: none.

Files: SuspendOverloadRuntimeRoundTripTest, ValueClassMemberBridgeAcceptanceTest, NothingErasureAcceptanceTest,
SuspendClassMemberRuntimeRoundTripTest, support/RuntimeContract (compiler-plugin); MillPluginFixture,
SbtZincRecompileSetProbeTest, KettleConsumerSampleProject, SbtPluginFixture, SbtPluginSubstitutionTest,
ScalaCliExportMillTest, ScalaCliExportSbtTest, ScalaConsumerDependencyTest, SbtScratchProject (gradle-plugin).

## Evidence

Both worktrees cut from 2cb0a8c55d93f954ff2d6dc68f6e5385809b70ac. Class-scoped runs with `--offline` and the force-3.9.0
init script, 11 classes (compiler-plugin) and 37 classes (gradle-plugin) selected by scope-tests.py.

| module | tests | failures | errors | skipped | compare |
|--------|-------|----------|--------|---------|---------|
| kettle-compiler-plugin before | 31 | 0 | 0 | 0 | |
| kettle-compiler-plugin after | 31 | 0 | 0 | 0 | exit 0 |
| kettle-gradle-plugin before | 54 | 42 | 0 | 3 | |
| kettle-gradle-plugin after | 54 | 42 | 0 | 3 | exit 0 |

Compile hygiene (from the test-run logs, run with --rerun-tasks, plus a separate compileTestKotlin for compiler-plugin):
`e:` 0 before and after in both modules; `w:` 13 / 47 lines in compiler-plugin / gradle-plugin before and after, identical
after normalising path and line:column (same hash).

Extra evidence outside the plan: all 27 object-bearing Scala strings of the 14 files were extracted (dedented, `${'$'}`
unescaped) and parsed with the machine's Scala 3.9.0 (`scalac -Ystop-after:parser`): all parse, the only rejection is
the Kotlin text inside NothingErasureAcceptanceTest (string 1, not Scala). This is parse-only, not a type check.

## String ledger

| string | census class | sink | openers converted | proof |
|--------|--------------|------|-------------------|-------|
| SuspendOverloadRuntimeRoundTripTest:413, 434 | SCALA-MARKED | COMPILED (compileConsumer, ScalaOracle) | 2 objects, 2 defs | compiler-plugin parity green |
| ValueClassMemberBridgeAcceptanceTest:137 | SCALA-MARKED | COMPILED (ScalaOracle) | 2 objects, 2 defs | parity green |
| NothingErasureAcceptanceTest:56 | SCALA-MARKED | COMPILED | object, def | parity green |
| SuspendClassMemberRuntimeRoundTripTest:362 | SCALA-MARKED | COMPILED | object, def | parity green |
| support/RuntimeContract:38 | SCALA-MARKED | COMPILED (RuntimeContractGroundTruthTest) | object, def | parity green |
| MillPluginFixture:299, 361 (transform), 469 (ArrowMillMain), 410 (builder) | SCALA-HEUR / ESCAPED | EXTERNAL-TOOL (mill) | see above | NOT proven locally |
| SbtZincRecompileSetProbeTest:193-236 (6 strings) | SCALA-HEUR | EXTERNAL-TOOL (sbt) | 6 objects, 2 defs, 2 matches | NOT proven locally |
| KettleConsumerSampleProject:25 (transform), 166 (Arrow) | SCALA-HEUR | EXTERNAL-TOOL (Gradle TestKit scalac) | objects, defs, 5 matches | NOT proven locally |
| SbtPluginFixture:160, 240 | SCALA-HEUR | EXTERNAL-TOOL (sbt) | objects, defs, match | NOT proven locally |
| SbtPluginSubstitutionTest:50 | SCALA-HEUR | EXTERNAL-TOOL (sbt) | objects, defs, match | NOT proven locally |
| ScalaCliExportMillTest:141, ScalaCliExportSbtTest:118 | SCALA-HEUR | EXTERNAL-TOOL | objects, defs, match | NOT proven locally |
| ScalaConsumerDependencyTest:60 | SCALA-MARKED | COMPILED (ScalaOracle) but test fails offline | object, def, match | NOT proven locally |
| SbtScratchProject:114 (Probe) | SCALA-HEUR | EXTERNAL-TOOL (sbt) | object | NOT proven locally |

Strings without openers (build.sbt / build.mill text, `braces_tail` strings at SbtScratchProject:168 and
ScalaCliExportMillTest:117, MillPluginFixture appendLine lines already in braces) were read and left unchanged.

## Position ledger

No position-dependent assertion in these files: 146-positions.tsv lists 13 hits for these files, all UNRELATED (comment
prose, build-file line builders, log filtering). No expected number was changed.

## Residual check output

`check-braces.py --balance --tokens <before> --ledger 146-04-keep.tsv <14 files>`: `14 files checked, 0 findings`, exit 0.
`--selftest`: `selftest: 19 forms, 0 missed, 0 false positives`.

## Not proven locally

kettle-gradle-plugin: 42 of 54 selected testcases fail at baseline, identically before and after, and 3 are skipped
(MillPluginArrowValidationTest, 2 MillPluginPurityTest cases). Causes in the logs: Maven Central HTTP 429 (97 hits), sbt
1.10.7 launcher not retrievable offline, unresolvable kotlin-stdlib 2.4.10 / 2.5.0-Beta2 artifacts. Every class that
consumes the edited external-tool strings (sbt, mill, scala-cli export, Gradle TestKit consumer, ScalaConsumerDependencyTest)
is in the failing or skipped set, so those rewrites are proven only by check-braces and the parse-only run above. Needs CI
for full confirmation. ~/.kettle/consumer-cache is shared with sibling executors and was not cleared (timing only).

## Kept sites

None: 146-04-keep.tsv holds a header comment only.

## Deferred: foreign-dirty

None; all 14 paths were clean in the main tree before commit.

## Deviations

None. The after run was started only after check-braces and compileTestKotlin were clean.

## Unverified

IDE reformat; kettle-gradle-plugin external-tool and TestKit behaviour (CI-PENDING, see Not proven locally); full-module
runs; CI.
