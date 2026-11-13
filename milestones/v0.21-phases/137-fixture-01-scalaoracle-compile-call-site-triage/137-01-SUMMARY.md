---
phase: 137-fixture-01-scalaoracle-compile-call-site-triage
plan: 01
subsystem: test-suite-archaeology
tags: [measurement, triage, classifier]
requires: []
provides:
  - "137-SNAPSHOT.txt / 137-SNAPSHOT-counts.txt / 137-SNAPSHOT-dirty.txt: frozen call-site universe (127 files / 292 sites)"
  - "137-classify.py: ordered-rule draft classifier + render subcommand"
  - "137-classify-draft.tsv: mechanical first-pass classification of every snapshot file"
  - "137-HANDREAD-QUEUE.txt: named queue of 37 ambiguous files for Plan 02's hand-read"
  - "137-check.sh: independent arithmetic completeness checker (RED until 137-TRIAGE.md exists)"
affects: []
tech-stack:
  added: []
  patterns: ["ordered first-match-wins classification rules", "path rules beat content rules"]
key-files:
  created:
    - .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-SNAPSHOT.txt
    - .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-SNAPSHOT-counts.txt
    - .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-SNAPSHOT-dirty.txt
    - .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-classify.py
    - .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-check.sh
    - .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-classify-draft.tsv
    - .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-HANDREAD-QUEUE.txt
  modified: []
decisions:
  - "Re-measured universe exactly matches 137-RESEARCH.md's reported 127/292: no drift to record."
  - "classify.py's render subcommand (Plan 02's consumer) was smoke-tested end-to-end in an isolated scratch copy outside the repo, never writing 137-TRIAGE.md in the real phase directory, to catch bugs before Plan 02 depends on it."
metrics:
  duration: "~35 minutes"
  completed: 2026-11-07
---

# Phase 137 Plan 01: Freeze Universe + Ordered-Rule Draft Classifier Summary

Froze the real 127-file/292-site `ScalaOracle.compile(` call-site universe into a committed snapshot, then
built and ran a deterministic 6-cluster ordered-rule classifier over it, producing a 37-file named hand-read
queue and a RED completeness checker — the inputs Plan 02 needs to resolve the queue and write `137-TRIAGE.md`.

## What Was Built

**Task 1 — Frozen universe snapshot.** Re-ran the authoritative `grep -rcF 'ScalaOracle.compile(' --include='*.kt' .`
measurement fresh, cross-checked the occurrence-count form against the line-count form (both 292), and wrote:
- `137-SNAPSHOT-counts.txt`: 127 `path:count` lines, normalised (no `./` prefix, no `:0` lines), sorted.
- `137-SNAPSHOT.txt`: `PHASE_BASE=025f811ea47da900fb9b08034cf1ea7ecfc6655a`, `N_FILES=127`, `N_SITES=292`,
  `DRIFT=none`, plus the per-module file-count breakdown
  (`.planning:1 kettle-compiler-plugin:81 kettle-gradle-plugin:1 kettle-tasty-emitter:36 kettle-testkit:8`).
- `137-SNAPSHOT-dirty.txt`: the 39-line pre-existing foreign `git status --short` snapshot (the concurrent
  session's own in-progress work), captured before this plan's own files existed, so Plan 03's scope guard
  can diff against it later.

**Task 2 — Checker (RED) + ordered-rule classifier + draft run.**
- `137-check.sh`: an independent arithmetic completeness checker, written and run first. Confirmed RED:
  `FAIL no triage doc`, exit 1, since `137-TRIAGE.md` does not exist yet. Used verbatim from the plan with
  no command adjustments needed on this machine.
- `137-classify.py`: a Python-stdlib-only ordered-rule classifier with `draft` and `render` subcommands.
  `draft` reads only `137-SNAPSHOT-counts.txt` for the file universe (never re-greps), computes signals
  S1 (`KettleEmittedClasspath.from`/`.fromFiles`/`ArrowEmittedClasspath`), S2 (`compilePlainFixtureJar`/
  `DerivedJarAssembler.assemble`), S3 (`writeUnits(`/`Scala3TreePickler`/`TastyFileWriter`), S3b (direct
  `Scala3*(` construction), S4 (`AstDecoder`/`TastyDump`), applies the ordered rules R6→R5→R1→R2→R3→R4 (path
  rules beat content rules), and queues any file not decided by R6/R5 that is `multi`-signal, `zero`-signal,
  draft `C2` (residue), draft `C4` (confirm), or a `*GroundTruthTest.kt` not drafted `C4`.
- `137-classify-draft.tsv`: 127 data rows, one per snapshot file, columns
  `path module count signals draft_cluster draft_verdict draft_target tags methods queue_reasons`.
- `137-HANDREAD-QUEUE.txt`: 37 named files, each with its reason(s), sorted by path.

## Draft Cluster Subtotals

| Cluster | Files | Sites |
|---|---|---|
| C1 (compiler-plugin-derived) | 80 | 159 |
| C2 (residue, no default verdict) | 9 | 22 |
| C3 (hand-built `Scala3*` model) | 27 | 92 |
| C4 (pure ground truth) | 7 | 12 |
| C5 (fixture-runner plumbing) | 3 | 4 |
| C6 (`.planning` dead evidence) | 1 | 3 |
| **Total** | **127** | **292** |

C1's draft count (80 files / 159 sites) matches the research's own orientation figure (`b0312ec5`: "S1=81
files (80 compiler-plugin + the `.planning` spike), ... draft C1 = 80 files / 159 sites") exactly, once the
`.planning` spike is correctly pulled into C6 by the path rule (R6 beats R1).

## Hand-Read Queue Breakdown (37 files)

| Reason | Files |
|---|---|
| multi (2+ of S1/S2/S3\|S3b/S4 matched) | 18 |
| zero (no signal matched) | 8 |
| residue (draft C2) | 9 |
| c4-confirm (draft C4) | 7 |
| groundtruth-name (`*GroundTruthTest.kt` not drafted C4) | 5 |

(A file can carry more than one reason, e.g. `ArrowShapeGroundTruthTest.kt` is both `multi` and
`groundtruth-name`, so the reason-count column sums to more than 37.)

## Fresh Measurement vs. Research: No Drift

Per the `kettle-measurement-first-planning` skill (loaded and followed), the 292/127 figure from
`137-RESEARCH.md` was treated as a prediction, not a fact, and re-measured fresh rather than trusted:

```
grep -rcF 'ScalaOracle.compile(' --include='*.kt' . | grep -v '/build/' | grep -v ':0$' → 127 files, 292 sites
grep -rnF 'ScalaOracle.compile(' --include='*.kt' . | grep -v '/build/' | wc -l         → 292 (line-based cross-check)
```

Both forms agree, and both match the research's stated 127/292 exactly. **`DRIFT=none`** — no discrepancy to
record or reconcile. `PHASE_BASE=025f811ea47da900fb9b08034cf1ea7ecfc6655a` is the commit the snapshot was
taken against.

## Signal Cross-Checks (comm -3, all three empty)

Independently re-derived each signal's file set with a standalone `grep -lE` over the 127 snapshot paths and
diffed it against the classifier's own per-file signal column. All three are empty (exact agreement):

- **S1** (`KettleEmittedClasspath\.(from|fromFiles)|ArrowEmittedClasspath`): `comm -3` empty.
- **S2** (`compilePlainFixtureJar|DerivedJarAssembler\.assemble`): `comm -3` empty.
- **S3** (`writeUnits\(|Scala3TreePickler|TastyFileWriter`): `comm -3` empty, **32 files** — matching the
  research's "likely generalizes" prediction for `kettle-tasty-emitter`'s hand-built-model shape, including
  several files (`ClassShapeAcceptanceTest.kt`, `EnumShapeAcceptanceTest.kt`, `ObjectShapeAcceptanceTest.kt`,
  etc.) that only match S3 through a KDoc/comment reference to `Scala3TreePickler`/`TastyFileWriter` rather
  than a call — their real hand-built-model shape is still correctly caught (and distinguished, via the
  `also-S3` tag) because they also match S3b's direct `Scala3*(` construction pattern.

(The classifier's own output is authoritative here; the research's own grep scope — `kettle-tasty-emitter/src/test`
in general, not the 127-file call-site universe specifically — is explicitly named in the plan as not
directly comparable, and this plan's cross-check is against the real universe, not the research's broader
directory grep.)

## Path Rules Beat Content Rules — Confirmed on the Named Examples

- `.planning/milestones/v0.9-phases/63-unsigned-arithmetic-semantics/evidence/63-00-Spike.kt` matches S1
  (contains three `KettleEmittedClasspath.from(...)` calls) but drafts **C6** (R6, the `.planning/` path
  rule, fires before R1 is ever checked).
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` matches S2 (a KDoc reference to
  `DerivedJarAssembler.assemble`) but drafts **C5** (R5, the `/src/main/` rule).
- `kettle-tasty-emitter/.../fixture/TastyDumpFixture.kt` matches both S2 and S4 but drafts **C5** (R5, the
  `/fixture/` rule).
- `kettle-tasty-emitter/.../fixture/ScalaExecFixture.kt` matches S4 (via a KDoc back-reference to
  `TastyDumpFixture`) but drafts **C5** (R5).

## Deviations from Plan

### Auto-fixed Issues

None required during execution of the plan's own written steps — both tasks ran exactly as specified.

### Scope note (out of scope, documented only)

A concurrent foreign session landed commit `2bac46b2` ("test(135-01): pin KTypeRef flat-shape behavior",
adding `kettle-tasty-emitter/src/test/.../model/intermediate/KTypeRefTest.kt`) between this plan's
`PHASE_BASE` and its own final commit. This is **not this plan's work** — confirmed by `git show --name-only`
on both of this plan's own commits (`87fcec5b`, `50ecfdbe`), each touching only the 7 files listed above under
`.planning/phases/137-.../`. The plan's own `<verification>` step explicitly anticipates this ("If a foreign
concurrent commit appears, list it by SHA in the SUMMARY as not this plan's") given the shared, concurrently-
mutating worktree.

### `render` subcommand: implemented, smoke-tested, not exercised on the real phase directory

Per the plan ("`render`: implemented in this task but first exercised by Plan 02"), `render` was written in
full per spec in this plan, but Plan 02 is the one that actually runs it against `137-HANDREAD.tsv` to produce
the real `137-TRIAGE.md`. To de-risk that dependency, this plan additionally smoke-tested `render` end-to-end
in an isolated scratch copy outside the repo (`/private/tmp/.../scratchpad/137-render-smoketest/`, never
written to the real `$PD`): copied the 4 committed artifacts, generated a complete synthetic
`137-HANDREAD.tsv` covering every one of the 37 queued paths (including one deliberate `site_split` override
on `ValueClassAcceptanceTest.kt`), ran `render`, and ran a `PD=.`-adapted copy of `137-check.sh` against the
result — it printed `TRIAGE COMPLETE` with exit 0 (T-rows/S-rows/V-rows/M-rows/H-rows all arithmetically
consistent). Also confirmed the validator correctly fails closed: removing one queued path's `137-HANDREAD.tsv`
row reproduces `RENDER FAIL: queued path has no HANDREAD row: ...` with exit 1. No files from this smoke test
exist in the repo; they lived only under the session scratchpad and are not part of this plan's commits.

### Authentication gates

None encountered.

## Self-Check

- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-SNAPSHOT.txt` — FOUND
- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-SNAPSHOT-counts.txt` — FOUND (127 lines)
- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-SNAPSHOT-dirty.txt` — FOUND
- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-classify.py` — FOUND
- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-check.sh` — FOUND, executable, RED confirmed (`FAIL no triage doc`, exit 1)
- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-classify-draft.tsv` — FOUND (127 data rows + header)
- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-HANDREAD-QUEUE.txt` — FOUND (37 lines)
- Commit `87fcec5b` — FOUND in `git log --oneline --all`
- Commit `50ecfdbe` — FOUND in `git log --oneline --all`
- `git show --name-only --format= HEAD` on both commits lists exactly the files each task's `<files>` named — confirmed
- `find $PD -name __pycache__` — empty, confirmed
- Foreign dirty set (`git status --short` minus `$PD/` entries) diffed against `137-SNAPSHOT-dirty.txt` — empty diff, confirmed unchanged

## Self-Check: PASSED
