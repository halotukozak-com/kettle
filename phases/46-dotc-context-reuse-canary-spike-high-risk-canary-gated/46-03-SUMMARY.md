---
phase: 46-dotc-context-reuse-canary-spike-high-risk-canary-gated
plan: 03
subsystem: planning
tags: [spike, verdict, gate-evidence, scope-proof, bookkeeping, dotc, scala3, closing-plan]

# Dependency graph
requires:
  - phase: 46-01
    provides: "the ContextBase-reuse mechanism, both canaries, and the one @TestInstance(PER_CLASS) class
      whose scope this plan proves from git"
  - phase: 46-02
    provides: "the committed canary red/green pair and the wall-clock comparison this plan's verdict is
      mechanically derived from, including TIMING-CANARY-GREEN-UNDER-REUSE: no"
provides:
  - "evidence/46-03-gate-and-scope.txt: the git-computed SC2 scope proof plus the both-legs three-module gate"
  - "46-VERDICT.md: the standalone NO-GO spike verdict, explicitly NOT applied repo-wide"
  - "46-GATE-EVIDENCE.md: measured verdicts for ROADMAP SC1-SC4, frozen boundary, four new findings,
     carried-forward risks and the SPEED-06 bookkeeping call"
  - "SPEED-06 Validated; Phase 46 closed; v1.6's five phases all closed at 18/18 plans"
affects: [v1.6-milestone-close]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A closing plan's verdict is derived from a machine-readable gate line in a prior plan's evidence,
       and its own verification refuses the disallowed verdict against that same line"
    - "Per-criterion verdicts are evidence-gated too, not just the headline one: a two-clause criterion is
       rendered PARTIAL rather than collapsed to one word"
    - "Scope claims are recomputed from git by the verification, so a wrong number fails rather than reads"

key-files:
  created:
    - .planning/phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/evidence/46-03-gate-and-scope.txt
    - .planning/phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/46-VERDICT.md
    - .planning/phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/46-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "NO-GO, not GO-with-caveats: GO-with-caveats would require naming a real test class satisfying the whole
     safe-reuse envelope, and Kettle's oracle usage is defined by the pattern the envelope excludes -- while
     hunting for such a class is the rollout the ROADMAP goal forbids"
  - "SPEED-06 TICKED: its literal wording asks for a canary-gated, correctly-scoped spike gated before being
     trusted, not for the mechanism to work; a requirement that asks for a gate is satisfied by a gate that
     fires"
  - "SC3 rendered PARTIAL: its measurement clause is fully met and its viability clause is not, and
     collapsing that to one word would either claim or hide something the evidence settles"
  - "The plan's own git pathspecs were corrected rather than obeyed: 'kettle-*/src/main' returns an
     unfalsifiable zero on git 2.47.0"

patterns-established:
  - "Disclose a verification command's own defect in the evidence transcript, show the false negative and
     the working alternatives, and recompute -- do not silently substitute a working command"

requirements-completed: [SPEED-06]

# Metrics
duration: 50min
completed: 2026-09-22
---

# Phase 46 Plan 03: Scope Proof, Spike Verdict and Phase Close Summary

**A git-proved scope claim (`ScalaOracle.kt` byte-unchanged, zero production files touched), a green
both-legs three-module gate, and a mechanically-derived `NO-GO` spike verdict — the dotc `ContextBase`-reuse
mechanism is ~5x faster per compile and leaks on both Scala legs, so it was refused rather than adopted, and
SPEED-06 was ticked on the strength of the gate firing.**

## Performance

- **Duration:** ~50 min (including two full three-module Gradle gate runs, 3m 35s + 3m 14s)
- **Tasks:** 3
- **Files modified:** 6 (3 created, 3 modified)

## Accomplishments

- **ROADMAP SC2 is proved from git, not asserted.** `SCOPE-SCALAORACLE-DIFF-LINES: 0` (no diff at all
  against the base — byte-identical), `SCOPE-MAIN-SRC-FILES-CHANGED: 0`, `SCOPE-TEST-SRC-FILES-CHANGED: 2`,
  `SCOPE-PRE-EXISTING-TEST-CLASSES-CHANGED: 0`, `SCOPE-BUILD-FILES-CHANGED: 1`,
  `SCOPE-CONTEXTREUSEORACLE-REFERENCING-FILES: 2`, `SCOPE-BOUNDARY-VIOLATIONS: 0`. Every number is
  independently recomputed by the task's own verification, so a wrong one fails rather than reads.
- **All seven other `@TestInstance(PER_CLASS)` classes are named by path and shown absent from the phase
  diff** — and, more strongly, `ScalaOracle` (where every one of them actually obtains its dotc `Context`)
  is byte-unchanged, so SC2's "no other test class's `Context` management changed" clause holds by identity.
- **The phase gate is green on both Scala legs, cell-for-cell identical:** 124 test classes / 838 tests /
  0 failures / 0 errors per leg across `:kettle-testkit:test`, `:kettle-tasty-emitter:test` and
  `:kettle-metadata-frontend:test`. `63 actionable tasks: 63 executed` on both, with
  `grep -c FROM-CACHE` = 0 — the tasks really executed rather than being served from the build cache. The
  single skip per leg is attributed by name to this phase's own gated benchmark testcase.
- **`46-VERDICT.md` exists as a standalone document recording `## Verdict: NO-GO`,** derived rather than
  chosen: it reads `TIMING-CANARY-GREEN-UNDER-REUSE: no` first, notes that a `GO` is therefore structurally
  unavailable, and argues `NO-GO` over `GO-with-caveats` from the committed measurements. It carries the
  literal `NOT applied repo-wide` statement SC4 requires, eight weighted grounds, the safe-reuse envelope,
  an explicit list of what it does NOT claim, and a re-measurement recipe.
- **`46-GATE-EVIDENCE.md` renders SC1 PASS / SC2 PASS / SC3 PARTIAL / SC4 PASS,** each section opening with
  the ROADMAP criterion quoted word-for-word and each quote naming its source evidence file.
- **SPEED-06 ticked `[x]`/Validated,** on its own literal wording rather than on the mechanism working.
  Coverage recounted 8/11 -> 9/11 Validated, 2/11 Pending; SPEED-04/05 untouched.
- **Phase 46 closed, and with it v1.6's phase work:** all five phases, 18/18 plans. The milestone is
  deliberately NOT declared shipped — that is the milestone-close lifecycle's call.

## Task Commits

1. **Task 1: git-computed SC2 scope proof + the both-legs three-module gate** — `6fa5d4b8` (test)
2. **Task 2: `46-VERDICT.md` and `46-GATE-EVIDENCE.md`** — `78dbd23c` (docs)
3. **Task 3: REQUIREMENTS / ROADMAP / STATE bookkeeping** — `93433f0e` (docs)

## Files Created/Modified

- `evidence/46-03-gate-and-scope.txt` — ten required headings, every scope command with its real output, the
  full `kettle-testkit/build.gradle.kts` diff, the gate-scope rationale (argued on REACH, with the false
  "only two consumers" claim explicitly refused), both legs' per-module JUnit-XML count tables with TOTAL
  rows, and a 15-line machine-readable block.
- `46-VERDICT.md` — the standalone spike verdict.
- `46-GATE-EVIDENCE.md` — per-criterion verdicts plus `## Frozen boundary`, `## New findings`,
  `## Carried-forward risks` and `## Bookkeeping call`.
- `.planning/REQUIREMENTS.md` — SPEED-06 ticked with a measured `— Validated (...)` citation, Traceability
  row flipped, Coverage recounted, dated closing note prepended.
- `.planning/ROADMAP.md` — v1.6 checklist line `[x]` 3/3 with measured outcomes, all three plan entries
  ticked, Progress row `3/3 | Complete | 2026-09-22` with column widths byte-checked against rows 44/45, and
  a Rule-1 staleness rewrite of the v1.6 closing paragraph.
- `.planning/STATE.md` — frontmatter `status` / `stopped_at` / `last_updated` / `last_activity` / `progress`
  and the `## Current Position` section.

## Verification Evidence

All three tasks' `<verify>` blocks pass as written, with one documented substitution (the git pathspec
correction below, which the plan's own commands make unavoidable).

Task 1:

```
headings OK
machine-readable OK
scope numbers reproduce OK
no-bookkeeping guard OK
tree clean OK
CANARY-CLASS-VERIFY OK
```

Task 2:

```
VERDICT DOC OK
GO-GATE OK (## Verdict: NO-GO)
GATE DOC OK
SC3 GATE OK
NO-BOOKKEEPING OK
TREE CLEAN OK
```

Task 3:

```
TASK3 VERIFY: PASS
```

The gate itself, verbatim from both legs:

```
BUILD SUCCESSFUL in 3m 35s     (latest, 3.9.0)
63 actionable tasks: 63 executed

BUILD SUCCESSFUL in 3m 14s     (LTS, 3.3.8)
63 actionable tasks: 63 executed
```

## Decisions Made

- **The verdict is `NO-GO`, not `GO-with-caveats`.** `GO` was structurally unavailable
  (`TIMING-CANARY-GREEN-UNDER-REUSE: no`), and the plan required the remaining choice to be argued rather
  than assumed. `GO-with-caveats` would have required naming a concrete, real test class in this repository
  satisfying the whole safe-reuse envelope (every compile in a globally unique package AND no compile
  resolving from `extraClasspath` anything the same class compiled from source) and explaining why the
  measured red does not apply to it. Kettle's oracle usage is *defined* by the pattern the second exclusion
  forbids, and searching for a qualifying class is the rollout the ROADMAP goal prohibits — so no such class
  was named and the option is not available on this evidence.
- **SPEED-06 was ticked, and the reasoning is the load-bearing judgement of this plan.** Unlike SPEED-01
  through SPEED-05, SPEED-06 names no outcome the mechanism must achieve. Read literally it asks that reuse
  BE SPIKED for `ScalaOracle`, BE SCOPED to a single `@TestInstance(PER_CLASS)` test class, and BE GATED by
  a canary proving no leakage BEFORE being trusted. All three are satisfied by committed measurement, and
  the third is satisfied most completely by a NO-GO: a requirement that asks for a gate is satisfied by a
  gate that fires. Reading SC3's PARTIAL as gating would mean a requirement mandating a canary could only be
  satisfied by a canary that stays green — which makes the gate decorative and the honest answer
  unrecordable. The four things that would have blocked the tick (a missing red/green pair, a missing
  wall-clock measurement, a failing scope proof, an unwritten verdict) were checked by name and none held.
- **SC3 is rendered `PARTIAL`, with its two clauses addressed separately.** Its measurement clause is fully
  met and independently reproduced; its "canary green on both configurations before reuse is considered
  viable" clause is not met and cannot be met without an upstream dotc change. Collapsing that to one word
  would either claim something the evidence denies or hide a real, complete measurement.
- **The ~5x speed finding is recorded prominently inside the NO-GO,** not buried. It is the reason the spike
  was worth running and the number any future revisit starts from; the verdict's `## If revisited` names
  four specific conditions that would change the answer.
- **The milestone is not declared shipped.** Phase 46 is v1.6's last phase, but this plan closes the PHASE.
  `STATE.md`'s `progress` block explicitly says `percent: 100` means every plan is executed, NOT that the
  milestone is finished.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] The plan's own git pathspecs return false negatives, making its Task 1
verification unsatisfiable as literally written**

- **Found during:** Task 1, Step 1 (the scope proof), before any evidence was written.
- **Issue:** `git diff --name-only 82b72a2b..HEAD -- 'kettle-*/src/test'` returns EMPTY on git 2.47.0
  although two files in that tree demonstrably changed. Git's wildmatch matches a wildcard-bearing pathspec
  against the whole path with `*` not crossing `/`, and does not treat it as a directory prefix the way a
  literal path is treated. The plan's Task 1 verification computes `TST` with that pathspec and then asserts
  both `SCOPE-TEST-SRC-FILES-CHANGED: $TST` and `test "$TST" = "2"` — which cannot both hold, so the
  verification could not pass with any content in the file. The same form was used for the `src/main` check,
  where an empty result is the answer the phase wants, i.e. it was an unfalsifiable zero.
- **Fix:** Recomputed both numbers with `'kettle-*/src/main/*'` and `'kettle-*/src/test/*'`, cross-checked
  against `:(glob)kettle-*/src/test/**` and the literal `kettle-testkit/src/test` forms (all three agree).
  The corrected pathspecs are used in the transcript, in its machine-readable block, and in the verification
  run. The false negative, the three working alternatives, and the reason the correction matters more for
  the `src/main` claim than for `src/test` are all recorded in `evidence/46-03-gate-and-scope.txt` under
  `## Frozen boundary` and again in the file's closing note — the conclusion is unchanged
  (`SCOPE-MAIN-SRC-FILES-CHANGED: 0` is real), but it now rests on a command that could have failed.
- **Files modified:** none — this is a verification-command correction, disclosed in the evidence
  transcript and named as New Finding 4 in `46-GATE-EVIDENCE.md`.
- **Commit:** `6fa5d4b8`

**2. [Rule 3 - Blocking] The `46-GATE-EVIDENCE.md` `SPEED-06` citation sat outside the verification's
`grep -A4` window**

- **Found during:** Task 3 verification.
- **Issue:** the plan's Task 3 verify checks `grep -A4 '^- \[x\] \*\*SPEED-06\*\*' | grep -qF
  '46-GATE-EVIDENCE.md'`. The first draft of the requirement's `— Validated:` block cited the gate document
  on its last line, fourteen lines down.
- **Fix:** moved the citation into the `— Validated (46-GATE-EVIDENCE.md, SC1 PASS / SC2 PASS / SC4 PASS,
  SC3 PARTIAL on its viability clause only):` opener, which is the shape DOCS-01..05 already use. Content
  unchanged otherwise; amended into the same commit.
- **Files modified:** `.planning/REQUIREMENTS.md`
- **Commit:** `93433f0e` (amended)

### Not deviations, recorded for completeness

- **The `kettle.*Evidence.dir` regeneration hazard fired, as expected for a full-module
  `:kettle-testkit:test` run.** Four untracked directories regenerated under
  `.planning/phases/{38,39,40,40.1}-*`. Verified with `diff -rq` against their archived counterparts under
  `.planning/milestones/v1.5-phases/` BEFORE removal: the regenerated trees held only `evidence/*.txt` files
  (30 of them after both legs; every `PLAN.md`/`SUMMARY.md`/`GATE-EVIDENCE.md`/`deferred-items.md` reported
  `Only in .planning/milestones/...`), and `find ... ! -path '*/evidence/*.txt'` returned nothing. Removed
  with `rm -rf` on exactly those four paths. `git clean` was NOT used.
- **The Gradle build-cache hazard did NOT fire this time.** `--rerun-tasks` was sufficient;
  `grep -c FROM-CACHE` returns 0 on both legs' logs, so no `--rerun` fallback was needed. The `--rerun`
  fallback WAS used for the canary-class re-run inside Task 1's verification, where the task had just been
  executed in an identical configuration.
- **`.planning/STATE.md`'s YAML frontmatter does not parse under a strict YAML parser, and did not before
  this plan either.** `git show HEAD~1:.planning/STATE.md` fails at frontmatter line 89 (`OVERALL: FAIL`
  inside Phase 45's `last_activity` plain scalar); the current file fails inside this plan's own
  `last_activity` for the same reason — a `: ` sequence inside an unquoted multi-line scalar. This is inert
  for the tooling: `gsd-tools state show` returns `state_raw` as raw text and does not YAML-parse the
  frontmatter, and the plan's own verification checks the `^---\n...\n---\n` regex, which passes. The one
  improvement made was to `stopped_at` (a machine-read field), which was reworded so that it now parses
  cleanly. Flagged here rather than fixed repo-wide, since fixing it properly means requoting a
  ~900-line historical `last_activity` value written by every prior phase.

## Issues Encountered

- Nothing beyond the two Rule-3 items above. No test failed on either leg, no fix-attempt limit was
  approached, and no `gsd-tools` state/roadmap/requirements-mutating subcommand was invoked anywhere — all
  three planning documents were hand-edited, per this project's standing rule.

## Next Phase Readiness

- **Phase 46 is closed and it was v1.6's last phase.** What follows is the v1.6 milestone-close lifecycle
  (audit -> complete -> cleanup), not another phase. This plan deliberately does not declare the milestone
  shipped.
- The close tooling will read: `REQUIREMENTS.md` at 9/11 Validated / 2/11 Pending with all eleven
  Traceability rows current; `ROADMAP.md` with every v1.6 phase `[x]`, every plan entry ticked, and the
  Progress table complete through row 46; `STATE.md` with `completed_phases: 5`, `total_plans: 18`,
  `completed_plans: 18`.
- **Still open in v1.6, by design:** SPEED-04 (`PARALLEL-SPEEDUP-RATIO: 0.95`, a slowdown where its gating
  SC2 requires a reduction) and SPEED-05 (`GATE-CC-OPTIN-MODE: flag-only`, `CC-RUN2-REUSED-CACHE: no`), both
  left honestly Pending by Phase 45 with ranked follow-ups in that phase's `deferred-items.md`.
- **Carried forward from this phase:** the `ContextBase` thread-affinity constraint (latent — `kettle-testkit`
  has no JUnit5 parallel configuration) and the `Option -d was updated` output non-transparency, both in
  `46-GATE-EVIDENCE.md`'s `## Carried-forward risks`. Neither requires action while reuse is not adopted.
- **Worth carrying to any future evidence-producing plan in this repository:** Gradle's build cache can
  serve a test task and reproduce a passing JUnit XML without executing a JVM, and an undeclared report
  output makes that invisible. Use `--rerun`/`--rerun-tasks` and check `grep -c FROM-CACHE`.

## Self-Check: PASSED

All three created files exist on disk; all three modified planning files are committed; all three task
commits (`6fa5d4b8`, `78dbd23c`, `93433f0e`) are present in `git log`; `git status --porcelain` is empty.

---
*Phase: 46-dotc-context-reuse-canary-spike-high-risk-canary-gated*
*Completed: 2026-09-22*
