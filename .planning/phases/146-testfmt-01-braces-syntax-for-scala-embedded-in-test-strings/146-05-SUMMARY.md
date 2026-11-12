---
phase: 146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings
plan: 05
subsystem: testing
tags: [braces, scala-in-strings, kettle-tasty-emitter]
requires: [146-01]
provides: [braces syntax in 11 test files of kettle-tasty-emitter]
key-files:
  modified: [11 test sources, see What changed]
  created: [146-05-keep.tsv, 146-baselines/kettle-tasty-emitter-146-05.*]
metrics:
  completed: 2026-11-12
---

# Phase 146 Plan 05: Braces for embedded Scala, kettle-tasty-emitter

All indentation-significant constructs in the Scala strings of 11 files were converted to braces by hand; check-braces
prints nothing, the class-scoped per-testcase compare is identical (35 tests, all passing, before and after).

## What changed

11 files, 90 insertions, 45 deletions, all inside Scala string text; no test method, annotation or Kotlin code touched.
Edits were made through one exact-match replacement script (each old block asserted to occur exactly once, indentation
margin re-applied); the full diff was reviewed. Evidence for the scripted rewrite: check-braces (balance, tokens,
residual) plus the real-compiler parity run.

Openers converted (census count 46 including the NOT-SCALA hit), namely `object X:` -> `object X {` (all files), `class X ...:` /
`sealed abstract class Outer[+A, +B]:` -> `{` (IntersectionBound, ArrowShape), `def run: String =` multi-line body ->
`def run: String = {` (MutableObject 4, IntersectionBound 1, GenericTypeAliasGround 1), `v match` + cases ->
`v match {` (UnionReturnType 1). One-line `def f = expr` bodies and `given X = ...` lines are unchanged per the mapping.
`end` markers: none existed. Lambda colons: none (hand grep for trailing `:`, `then`, `do`, `with`, `=>` found none in
Scala text).

Files: MutableObjectRuntimeBackingTest, ExtensionGroundTruthTest, IntersectionBoundGroundTruthTest,
ContextClauseShapeAcceptanceTest, UnionReturnTypeShapeAcceptanceTest, GenericTypeAliasShapeAcceptanceTest,
InnerClassShapeAcceptanceTest, TypeAliasShapeAcceptanceTest, ArrowShapeGroundTruthTest, GenericTypeAliasGroundTruthTest,
SuspendOverloadShapeAcceptanceTest (all under kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/).

## Evidence

Both worktrees cut from 69356064 (master HEAD). Class-scoped runs with `--offline`, the force-3.6 init script,
`--rerun-tasks`, 11 classes selected by scope-tests.py (filters had their literal single quotes stripped).

| module | tests | failures | errors | skipped | compare |
|--------|-------|----------|--------|---------|---------|
| kettle-tasty-emitter before | 35 | 0 | 0 | 0 | |
| kettle-tasty-emitter after | 35 | 0 | 0 | 0 | exit 0 |

Compile hygiene (from the test-run logs): `e:` 0 before and after; `w:` 49 lines before and after, identical after
normalising path and line:column (same hash).

## String ledger

Every Scala string of the 11 files is a COMPILED string: `ScalaOracle.compile` (real scalac) in all files except
MutableObjectRuntimeBackingTest, where it goes through `ConsumerJarOracle.compileAgainst` / `assertRoundTripsAgainst`
(real scalac, and execution for the write probes). ArrowShapeGroundTruthTest:25 is compiled and its emitted file layout is
asserted; the layout is unchanged. Proof for all: parity run green.

| string | census class | sink | openers converted |
|--------|--------------|------|-------------------|
| MutableObjectRuntimeBackingTest:64, 101, 130, 159 | SCALA-MARKED | COMPILED | 4 objects, 4 defs |
| ExtensionGroundTruthTest:75, 94 | SCALA-MARKED | COMPILED | 6 objects |
| IntersectionBoundGroundTruthTest:30, 51, 59 | SCALA-MARKED | COMPILED | 5 objects, 1 class, 1 def |
| ContextClauseShapeAcceptanceTest:41, 63, 85, 107, 130 | SCALA-MARKED | COMPILED | 5 objects |
| UnionReturnTypeShapeAcceptanceTest:41, 67, 94, 120 | SCALA-MARKED | COMPILED | 4 objects, 1 match |
| GenericTypeAliasShapeAcceptanceTest:38 (no opener), 58, 79, 100 | SCALA-MARKED | COMPILED | 3 objects |
| InnerClassShapeAcceptanceTest:40, 62, 85 | SCALA-MARKED | COMPILED | 3 objects |
| TypeAliasShapeAcceptanceTest:39, 64, 91 | SCALA-MARKED | COMPILED | 3 objects |
| ArrowShapeGroundTruthTest:25 | SCALA-MARKED | COMPILED | 2 classes |
| GenericTypeAliasGroundTruthTest:69, 77 (no opener), 100 | SCALA-MARKED | COMPILED | object, def |
| SuspendOverloadShapeAcceptanceTest:119 | SCALA-MARKED | COMPILED | 1 object |
| ExtensionGroundTruthTest:197 (now 203) | ESCAPED (esc_open) | NOT-SCALA | none: Kotlin string concatenation in a `withClue` message, false positive; keep row written |

## Position ledger

No position-dependent assertion in these files: grep for `.scala:N`, `startLine`, `LineNumber`, `Position`, `at line`
over the 11 files: 0 hits. No expected number was changed.

## Residual check output

`check-braces.py --balance --tokens <before> --ledger 146-05-keep.tsv <11 files>`: `11 files checked, 0 findings`,
exit 0 (the one keep row, ExtensionGroundTruthTest NOT-SCALA at its post-edit line 203, is matched by the ledger).
`--selftest`: `selftest: 19 forms, 0 missed, 0 false positives`.

## Not proven locally

Nothing: all 35 testcases ran and passed in both runs; no test was skipped.

## Kept sites

ExtensionGroundTruthTest.kt string start 203 (formerly 197): NOT-SCALA (see keep file).

## Deferred: foreign-dirty

None; all 11 paths were clean in the main tree before commit (main tree held only an untracked 151 `.gitkeep`).

## Deviations

None.

## Unverified

IDE reformat; full-module kettle-tasty-emitter run; CI.
