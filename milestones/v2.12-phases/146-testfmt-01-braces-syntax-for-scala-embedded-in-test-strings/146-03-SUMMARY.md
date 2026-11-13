---
phase: 146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings
plan: 03
subsystem: testing
tags: [braces-syntax, scala-in-strings, kettle-testkit]
requires: [146-01]
provides: [braces form for 15 testkit files]
key-files:
  modified: [15 kettle-testkit test files, see What changed]
  created: [146-03-keep.tsv, 146-baselines/kettle-testkit-146-03.*]
metrics:
  completed: 2026-11-12
---

# Phase 146 Plan 03: Braces Batch 03 Summary

Fifteen kettle-testkit test files now hold braces-syntax Scala in every indentation-significant embedded string; one file
(MirrorFormalValidationTest.kt) is a recorded false positive. The class-scoped before/after run (62 tests, 16 classes) is
identical.

## What changed

Files (all under `kettle-testkit/src/test/kotlin/dev/kettle/testkit/`): consumer/KotestAssertionsCoreRealLibraryConsumerProofTest,
JsonReflectiveLibrariesCollisionTest, ArrowFxCoroutinesRealLibraryConsumerProofTest, CliktRealLibraryConsumerProofTest,
KotlinxIoCoreRealLibraryConsumerProofTest, MockkRealLibraryConsumerProofTest, CoroutinesDatetimeCollisionTest,
KotlinLoggingRealLibraryConsumerProofTest, ActualTypeAliasConsumerProofTest, ArrowConsumerProofTest,
KotlinxSerializationJsonRealLibraryConsumerProofTest, MonomorphicActualTypeAliasConsumerProofTest,
KtorServerCoreRealLibraryConsumerProofTest, RequestBodyFixtureTest; plus NativeScalaRuntimeShapeTest. Diff: 15 files, 136
insertions, 68 deletions.

Openers converted: object/class/enum colon openers to `{`; `def`/`val` `=` blocks to `= {`; `while ... do` to `while (...) {`;
`try`/`catch case` to `try {` ... `} catch { case ... }`; two lambda-colon openers (`fromSuspend[Integer]: c ?=>` to
`fromSuspend[Integer] { c ?=>`, `fromSuspend[Unit]:` to `fromSuspend[Unit] {`). No `end` markers and no collapsed lines existed.
One-line `if ... then ...` and one-line `def f = expr` stay (section 3).

Scripted-rewrite disclosure: a throwaway scratchpad converter (indent-to-brace on the string bodies) did all edits except the two
Mockk try/catch blocks (hand-fixed); its full diff was read in full. Evidence: check-braces (balance, tokens) plus the parity run.

## Evidence

Both worktrees cut from 2cb0a8c55d93f954ff2d6dc68f6e5385809b70ac.

| kettle-testkit, 16 classes | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 62 | 0 | 0 | 0 |
| after | 62 | 0 | 0 | 0 |

`test-counts.py compare` exit 0 (per-testcase names and status identical). Run with `--offline` and the force36 init script.
Compile (`compileTestKotlin`): `e:` 0 before, 0 after; `w:` multiset 6 before, 6 after, identical after path/line normalisation.
~/.kettle/consumer-cache is shared machine-wide with sibling executors; this can affect timing only.

## String ledger

All strings are COMPILED (ConsumerJarOracle.compileAgainst / assertRoundTripsAgainst or the consumer/TASTy fixture compile),
proof: the parity run is green. Strings per file (start line, openers converted): Kotest 140/185/227/271 (2 each, +while at 185);
JsonReflective 142 (8); ArrowFx 131/164/200 (2 each, +lambda-colon at 164 and 200); Clikt 107 (6); KotlinxIo 136/171/210 (2
each); Mockk 157/206 (def + try/catch each, plus object); CoroutinesDatetime 108 (6); NativeScalaRuntimeShape 27 (enum), 37 (2);
KotlinLogging 136 (3); ActualTypeAlias 92 (2); ArrowConsumer 377/433 (1 each); KotlinxSerializationJson 143 (2);
MonomorphicActualTypeAlias 97 (2); KtorServerCore 197 (1); RequestBodyFixture 210 (1). MirrorFormalValidationTest.kt:208:
NOT-SCALA (keep file; Kotlin source text scanned by the test).

## Position ledger

No position-dependent assertion in these files: `grep -nE '\.scala:[0-9]+|[Ll]ine[ =]+[0-9]|LineNumberTable|startLine|Position'`
over the 16 files, 0 hits. No expected number changed.

## Residual check output

Before edits: 49 findings. After: `check-braces.py --balance --tokens` prints only two TOKENS rows, both justified:
Kotest:187 `+( +)` (mapping mandates `while it.hasNext do` to `while (it.hasNext) {`), ArrowFx:166 `-:` (lambda-colon
`foo[T]: c ?=>` to `foo[T] { c ?=>`). `--selftest`: 19 forms, 0 missed, 0 false positives.

## Not proven locally

Nothing: no test was skipped in either run.

## Kept sites

MirrorFormalValidationTest.kt:208 NOT-SCALA (see 146-03-keep.tsv).

## Deferred: foreign-dirty

None; the main tree held no dirty path of this plan.

## Deviations

None. The 13 pre-existing testkit failures (Sqldelight, VarargFixtureTest, VersionSkewConsumerProofTest) are outside this
batch's classes.

## Unverified

IDE reformat, full kettle-testkit run, CI.
