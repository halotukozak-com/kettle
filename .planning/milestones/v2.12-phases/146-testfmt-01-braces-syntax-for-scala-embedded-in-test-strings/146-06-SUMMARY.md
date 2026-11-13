---
phase: 146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings
plan: 06
subsystem: testing
tags: [closing, residual-check, parity, scala-in-strings]
requires: [146-01, 146-02, 146-03, 146-04, 146-05]
provides: [146-CLOSING.md, full kettle-testkit before/after parity, gradle-plugin offline baseline]
key-files:
  created: [146-CLOSING.md, 146-06-keep.tsv, 146-baselines/kettle-testkit-146-06-full.*, 146-baselines/kettle-gradle-plugin-146-06-full.after.*]
metrics:
  completed: 2026-11-12
---

# Phase 146 Plan 06: Closing Summary

Repo-wide check shows zero indentation-significant openers outside two NOT-SCALA ledger rows; full kettle-testkit per-testcase
results are identical with Phase 146 reverted and applied (468 tests, the same 13 pre-existing Phase 151 failures, 0 E018).

## What changed

No source file was edited: the closing census, the repo-wide check and a by-hand grep found no straggler. Added only planning
files: 146-CLOSING.md, 146-06-keep.tsv (header only), the baselines, this SUMMARY. The by-hand grep covered lambda-colon forms
whose receiver contains `[` (invisible to the detector): none left; the four earlier ones (plans 02, 03) are already braced.

## Evidence

Commit base: f77eea6041a2beec7e66add6deb29afea617ebe4 (after worktree); BASE for token comparison 2cb0a8c5.

| kettle-testkit full | tests | failures | errors | skipped |
|---|---|---|---|---|
| 146-01 baseline | 468 | 13 | 0 | 1 |
| before (Phase 146 `.kt` commits reverted in a worktree) | 468 | 13 | 0 | 1 |
| after (HEAD) | 468 | 13 | 0 | 1 |

`test-counts.py compare` exit 0; identical FAIL set (SqldelightRuntimeRealLibraryConsumerProofTest 5, VarargFixtureTest 1,
VersionSkewConsumerProofTest 7). kettle-gradle-plugin full offline at HEAD: 79 tests, 53 failures, 3 skipped (HTTP 429 and
unretrievable artifacts), 0 E018; baseline recorded, CI-PENDING.

## String ledger

No string edited in this plan; the batch SUMMARYs hold the ledgers. Keep rows overall: 2 NOT-SCALA (MirrorFormalValidationTest.kt:208,
ExtensionGroundTruthTest.kt:203).

## Position ledger

No edit, no change.

## Residual check output

`check-braces.py --all --balance` (five ledgers): 109 files, 0 findings, exit 0. `--tokens BASE`: two justified TOKENS rows
(ArrowFx:166 lambda-colon, Kotest:187 `while ... do`). `--selftest`: 19 forms, 0 missed, 0 false positives.
Production proof: `src/main` diff since BASE 0 files; `@Test`-family counts 137 = 137 over the 47 changed files; no assume/annotation line touched.

## Not proven locally

See 146-CLOSING.md table (gradle-plugin external-tool strings, 3 skipped classes, 5 Sqldelight strings, other Phase 151 failures).

## Kept sites

2 NOT-SCALA rows from batches 03 and 05.

## Deferred: foreign-dirty

None.

## Criteria

1 PASS (0 collapsed; roadmap 176/67 stale). 2 PASS (281 -> 0 outside ledger; script-assisted, disclosed). 3 recorded finding: no E018
in testkit at HEAD, roadmap statement false; 13 failures are Phase 151. 4 PASS (compare exit 0). Orchestrator must rewrite ROADMAP
criteria and TESTFMT-01 text per 146-CLOSING.md before marking done; TESTFMT-01 stays Pending until green CI.

## Deviations

- Task 1 stragglers: none existed, so no class-scoped straggler parity and no third worktree.
- gradle-plugin: a full-module after-only baseline (no before run); the batch-04 class-scoped compare is the parity evidence.

## Unverified

IDE reformat, CI, full runs of compiler-plugin and tasty-emitter.
