---
phase: 137-fixture-01-scalaoracle-compile-call-site-triage
plan: 02
subsystem: test-suite-archaeology
tags: [measurement, triage, hand-read]
requires:
  - "137-01: frozen 127-file/292-site universe, ordered-rule draft classifier, 37-file hand-read queue, RED completeness checker"
provides:
  - "137-HANDREAD.tsv: hand-read, file:line-evidenced cluster/verdict/target decision for every one of the 37 queued files"
  - "137-TRIAGE.md: the exhaustive per-file triage document (127 files / 292 sites, 6 clusters, zero unclassified), passing 137-check.sh (TRIAGE COMPLETE)"
affects:
  - "Phase 138 (FIXTURE-02a): sizes its new compiler-plugin-derive fixture family from this plan's real Cluster-1 count, shape-tag variety, and named pilot set"
tech-stack:
  added: []
  patterns: ["per-site classpath-producer tracing, not per-file name/signal assumption", "mixed-shape files get a site_split, not a single misleading file-level verdict"]
key-files:
  created:
    - .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-HANDREAD.tsv
    - .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-TRIAGE.md
  modified: []
decisions:
  - "Redefined Cluster 2 as the hand-resolved residue (12 files/27 file-primary sites), each with its own named (a)/(b)/(c) verdict -- not 'already resolvable with care' as ROADMAP's SC1 originally framed it."
  - "4 C1-primary files (JvmStaticObjectMemberAcceptanceTest, KReflectTypeAcceptanceTest, NothingErasureAcceptanceTest, InterfaceDelegationMetadataPathAcceptanceTest) pair an IR-plugin-path site against a metadata-path site proving the same feature two ways -- Phase 138's new family needs a new-plugin-derive(derived-jar-mode) mode from the first pilot, not added later."
  - "ValueClassMemberBridgeAcceptanceTest.kt's majority shape (2 of 3 sites) is a metadata-path real-stdlib-jar-slice Duration derivation, not IR-plugin-derive -- reclassified from a pure-C1 draft to primary C2/b. This is the sole source of the 2-file/8-10-site delta against ROADMAP's assumed ~164/81 Cluster-1 scope."
  - "3 mechanical-classifier false positives found and corrected on direct read: ArrowShapeGroundTruthTest/AuxConstructorGroundTruthTest (S3 signal was a KDoc comparison-reference comment, never a call -- both are genuine Cluster 4 ground truth) and MinimalClassRoundTripTest (a typed-model shape the S3b regex's symbol-name list didn't cover -- moved into Cluster 3)."
  - "2 files drafted Cluster 4 moved to Cluster 2 per the plan's explicit negative/multi-variant override: GenericTypeAliasGroundTruthTest (3-stage compile-then-execute, neither existing family supports) and IntersectionBoundGroundTruthTest (negative multi-module accept/reject). ExtensionGroundTruthTest similarly moved C3(false-positive) -> C2 for the same reason (SIP-54 version-conditional outcome plus a negative-diagnostic assertion)."
metrics:
  duration: "~2.5 hours"
  completed: 2026-11-07
---

# Phase 137 Plan 02: Hand-Read the Queue and Write the Exhaustive Triage Summary

Hand-read all 37 of Plan 01's queued ambiguous files by tracing each `ScalaOracle.compile(` call site's
classpath producer back to its real source (not the mechanical signal regex's guess), then rendered and
wrote the full `137-TRIAGE.md` triage document covering all 127 files / 292 sites across the 6 taxonomy
clusters, proving completeness by arithmetic via `137-check.sh` (`TRIAGE COMPLETE`, exit 0).

## What Was Built

**Task 1 — hand-read the 16 `kettle-compiler-plugin/` queue entries.** Traced every `ScalaOracle.compile(`
site's `extraClasspath` argument back to its producer (`KettleEmittedClasspath.from` → C1, or
`compilePlainFixtureJar`+`DerivedJarAssembler.assemble` → C2). Found 4 genuinely mixed files
(`JvmStaticObjectMemberAcceptanceTest`, `KReflectTypeAcceptanceTest`, `NothingErasureAcceptanceTest`,
`ValueClassMemberBridgeAcceptanceTest`) where an "IR plugin path" test and a "metadata path" test (the
file's own naming) prove the same feature through two derivation routes — each got a `site_split` instead of
one misleading file-level verdict. Every other "multi"-queued file's S2/S3 signal turned out to be a
KDoc/comment reference to `Scala3TreePickler`, never a real call, confirmed by direct read.
`InterfaceDelegationMetadataPathAcceptanceTest.kt` is the one confirmed pure
`DerivedJarAssembler`-from-inline-Kotlin C2 member, targeted at `new-plugin-derive(derived-jar-mode)`.
Committed `98bc750b`.

**Task 2 — hand-read the remaining 21 entries** (`kettle-gradle-plugin`, `kettle-tasty-emitter`,
`kettle-testkit`). Several mechanical drafts were corrected on direct read, per the plan's explicit override
rules:
- `ArrowShapeGroundTruthTest`/`AuxConstructorGroundTruthTest` (draft C3 → real C4: the S3 signal was a
  comparison-reference comment, never a call; both compile plain-`.scala` ground truth).
- `ExtensionGroundTruthTest` (draft C3 → C2/b: a per-Scala-version-conditional expected outcome plus a
  negative diagnostic-message assertion neither existing family supports).
- `GenericTypeAliasGroundTruthTest`/`IntersectionBoundGroundTruthTest` (draft C4 → C2/b: a 3-stage
  compile-then-execute shape and a negative multi-module accept/reject shape, respectively — neither fits
  `TastyDumpFixture`'s AST-dump contract or `ScalaExecFixture`'s single-file-execute contract).
- `MinimalClassRoundTripTest` (draft C2/zero-signal → C3/b: a hand-built `MinimalClassDef` typed model
  pickled directly — the same shape as Cluster 3 under a symbol name the mechanical S3b regex doesn't
  match).
- `ClassFileFactsTest`/`NativeScalaRuntimeShapeTest`/`TastyQueryReadBackTest` confirmed C2/b under the
  skill's own named "queries compiler-internal facts without a whole-dump golden, stays Kotlin" exception.
- `ScalaConsumerDependencyTest`/`ScalaOracleSmokeTest`/`RealCompilerRoundTripTest`/`ConsumerJarProofTest`
  confirmed C2/b, each matching a worked example from the plan's own `<hand_read_rules>`.
- The remaining 8 files confirmed their draft C3/C4 cluster as-drafted, by direct read of each compile
  site's classpath producer.

Every one of the 37 queued paths now has a `137-HANDREAD.tsv` row; `python3 -B 137-classify.py render` ran
clean (0 errors) against the full table before committing, confirming no missing row, no leftover `?`, no
`site_split` mismatch, and no `" | "` in any cell. Committed `33b45617`.

**Task 3 — rendered and wrote `137-TRIAGE.md`.** Ran `137-classify.py render` to produce the generated
block (Cluster Summary, Verdict Summary, Per-File Triage, Mixed-Shape Site Splits, Hand-Read Log, Cluster 1
Shape Variety), then wrote the prose: Taxonomy and Verdict Rules (the 6 cluster definitions, the ordered
rule list, and the Cluster 2 redefinition), Method, Row Legend, Implications for Phase 138, Premise
Corrections (5 dated correction sentences for Plan 03 to paste into ROADMAP/REQUIREMENTS), and Completeness
Check (the real captured `137-check.sh` output). Committed `e788e3a4`.

## Final Per-Cluster Counts

| Cluster | Files | File-primary sites | Site-level sites | Default verdict |
|---|---|---|---|---|
| C1 (compiler-plugin-derived) | 79 | 156 | 154 | a |
| C2 (hand-resolved residue) | 12 | 27 | 29 | — (individual) |
| C3 (hand-built `Scala3*`/typed model) | 24 | 91 | 91 | b |
| C4 (pure ground truth) | 8 | 11 | 11 | a |
| C5 (fixture-runner plumbing) | 3 | 4 | 4 | c |
| C6 (`.planning` dead evidence) | 1 | 3 | 3 | c |
| **Total** | **127** | **292** | **292** | |

**Sum check:** 79+12+24+8+3+1 = 127 files ✓. 156+27+91+11+4+3 = 292 file-primary sites ✓.
154+29+91+11+4+3 = 292 site-level sites ✓.

## Verdict Totals

| Verdict | Files | Sites |
|---|---|---|
| a | 88 | 168 |
| b | 35 | 117 |
| c | 4 | 7 |

88+35+4 = 127 files ✓. 168+117+7 = 292 sites ✓.

## Hand-Read and Mixed-File Counts

- **Hand-read log:** 37 files (`H-001`..`H-037`), matching Plan 01's queue exactly.
- **Mixed-shape files:** 4 (`M-001`..`M-004`): `JvmStaticObjectMemberAcceptanceTest.kt` (C1=1,C2=1),
  `KReflectTypeAcceptanceTest.kt` (C1=1,C2=1), `NothingErasureAcceptanceTest.kt` (C1=1,C2=1),
  `ValueClassMemberBridgeAcceptanceTest.kt` (C1=1,C2=2). Each split sums to the file's own snapshot count.

## Phase 138 Verdict

**Phase 138's investment decision still holds, but its exact scope needs correction.** Real measured
Cluster 1: 79 files / 156 file-primary sites / 154 site-level sites, against ROADMAP's assumed "~164
sites/81 files" — a 2-file/8-10-site delta, fully explained by one file
(`ValueClassMemberBridgeAcceptanceTest.kt`) whose majority shape is a metadata-path Duration-slice
derivation rather than IR-plugin-derive, not by any drift or miscount. The more load-bearing finding: the
new fixture family needs **two modes from the first pilot**, not one added later — `new-plugin-derive` (the
real compiler-plugin pipeline) and `new-plugin-derive(derived-jar-mode)` (a plain fixture jar run through
the production `DerivedJarAssembler`). 4 real C1-adjacent files depend on the second mode. A 6-file pilot
set spanning every C1 shape tag (`fromFiles`, `arrow`, `run`, `neg`, `also-S3`, `also-S2`) is named in
`137-TRIAGE.md`'s "Implications for Phase 138" section: `ActualDeclarationKindAcceptanceTest.kt`,
`ArrowEitherAcceptanceTest.kt`, `DataClassUnapplyAcceptanceTest.kt`, `ConstructorDefaultAcceptanceTest.kt`,
`JvmStaticObjectMemberAcceptanceTest.kt`, `ValueClassAcceptanceTest.kt`.

## Checker's Final Output

```
$ bash .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-check.sh
T-rows=127 sites=292 bad=0 (expect 127 292 0)
path:count set == snapshot
duplicate paths=0
S-rows files=127 sites=292 site-level=292 mismatches=0 (expect 127 292 292 0)
V-rows files=127 sites=292 (expect 127 292)
M-rows=4 split-mismatches=0 (expect any 0)
H-rows == hand-read queue
live_drift_vs_snapshot=no
TRIAGE COMPLETE
```

Exit code 0.

## Deviations from Plan

### Auto-fixed Issues

None required beyond the plan's own explicit hand-read judgment calls (documented above as decisions, not
bugs) — both tasks ran exactly as specified, with the `render` smoke-test from Plan 01 already having
de-risked the generator before this plan depended on it.

### Scope note (out of scope, documented only)

The working tree carries ~38 unrelated dirty files from other concurrent sessions (idiomatic-cleanup work
across `kettle-testkit`/`kettle-consumer`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-compiler-plugin`/
`kettle-gradle-plugin`, plus a staged `kettle-util/.../IO.kt`), and a Phase 135 sibling session landed
commits to `kettle-model`/`kettle-tasty-emitter`/`kettle-mapper` production/test files concurrently on
`master`. Verified by `git show --name-only` on all 3 of this plan's own commits
(`98bc750b`/`33b45617`/`e788e3a4`): each touches only files under
`.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/`. None of this plan's git diff/log
checks were run over a wide commit range that could have conflated foreign work with this plan's own.

### Authentication gates

None encountered.

## Self-Check

- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-HANDREAD.tsv` — FOUND (37 data rows + header, verified via `wc -l` and the queue diff)
- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-TRIAGE.md` — FOUND, contains `## Implications for Phase 138` with literal `164`/`81`, `## Premise Corrections`, `## Taxonomy and Verdict Rules`, `## Completeness Check` (each exactly once), 2 GENERATED markers, 127 `T-NNN` rows, 6 `S-C` rows
- Commit `98bc750b` — FOUND in `git log --oneline`, touches only `137-HANDREAD.tsv`
- Commit `33b45617` — FOUND in `git log --oneline`, touches only `137-HANDREAD.tsv`
- Commit `e788e3a4` — FOUND in `git log --oneline`, touches only `137-TRIAGE.md`
- `bash 137-check.sh` — re-ran, prints `TRIAGE COMPLETE`, exit 0 (confirmed above)
- `find $PD -name __pycache__` — empty, confirmed
- No `*/src/*` file appears in `git show --name-only` for any of this plan's 3 commits — confirmed
- `git status --short` — only foreign/sibling files dirty outside this phase's directory; this plan's own directory is now clean (both commits landed)

## Self-Check: PASSED
