---
phase: 74-ground-truth-spike-kotlin-version-compatibility
plan: 05
subsystem: testing
tags: [kotlin, kotlin-compiler, ir, kctfork, gradle, kspike, kotlin-version-matrix, verdict, bookkeeping]

# Dependency graph
requires:
  - phase: 74-ground-truth-spike-kotlin-version-compatibility (plan 74-01)
    provides: "API-isolated compile measurements (55/73 e: errors, javap-verified compat patches,
      KSPIKE01-SINGLE-SOURCE-VIABLE: no)"
  - phase: 74-ground-truth-spike-kotlin-version-compatibility (plan 74-02)
    provides: "Literal SC1 command outcomes + full 12-module lockstep compile census under KGP 1.9.25/2.0.21"
  - phase: 74-ground-truth-spike-kotlin-version-compatibility (plan 74-03)
    provides: "kctfork differential results per line + the newly-surfaced classpath/metadata-ceiling finding"
  - phase: 74-ground-truth-spike-kotlin-version-compatibility (plan 74-04)
    provides: "Full-suite census confirming the ceiling recurs at scale + the genuine K1-vs-K2 divergence"
provides:
  - "74-VERDICT.md: a rule-derived GO/NO-GO/ADJUST-SCOPE verdict (KSPIKE-VERDICT: NO-GO) synthesizing all
    four prior plans' measured findings into one per-success-criterion document"
  - "Phase 76's actual required scope, named concretely: kctfork-pinning+per-major-source-variants+
    k1-behavioural-handling, PLUS a new, unmeasured classpath/stdlib-ceiling fix neither of ROADMAP's own
    two anticipated branches was scoped to cover"
  - "Cross-phase findings routed forward into ROADMAP.md itself: Phase 75's module-graph exclusion/variant
    need, Phase 77's Gradle-9.6.1-vs-older-KGP hard ceiling"
  - "KSPIKE-01..05 closed in REQUIREMENTS.md/ROADMAP.md/STATE.md by hand, closing Phase 74"
affects: [75-version-matrix-core-and-consumer-path-skew-extension, 76-compiler-plugin-multi-version-support, 77-ci-gate-matrix-finalization-and-compatibility-docs]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Rule-derived verdict synthesis: compute line status / scope / overall verdict from prior plans' own
      machine-readable keys via an explicit, pre-written decision rule (quoted alongside each derived value),
      rather than asserting a conclusion and citing evidence after the fact"
    - "git-computed scope proof (SCOPE-SRC-FILES/SCOPE-BUILD-FILES/SCOPE-OUTSIDE-PHASE/SCOPE-LEFTOVER-WORKTREES,
      all 0) filtered by the phase's own commit-subject regex, not asserted by narrative alone"

key-files:
  created:
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/74-VERDICT.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Applied the plan's own written decision rule literally and let it force KSPIKE-VERDICT: NO-GO, even
    though every individual API-shape question this phase measured came back answerable/fixable -- the rule's
    'dropped iff ... the differential is FAIL' branch short-circuits on 74-03's own measured
    KSPIKE02-{1.9,2.0}-LINE-DIFFERENTIAL: FAIL regardless of how small the underlying compat patches are,
    and the verdict explains this honestly rather than softening the enum value to match the smaller-feeling
    reality of the individual fixes"
  - "Named Phase 76's scope as a THIRD thing beyond ROADMAP's own two anticipated SC2 branches (kctfork-pinning-
    only vs. +per-major-source-variants): a new, unmeasured fix for the inheritClassPath/stdlib-metadata-ceiling
    finding, since 74-03/74-04 confirmed it blocks every forced-older-compiler leg regardless of which of the
    two anticipated branches Phase 76 takes"
  - "Routed 74-02's module-graph findings (kettle-util/kettle-model/kettle-testkit/kettle-gradle-plugin) to
    Phase 75/77 rather than folding them into Phase 76's own scope, since they are not kettle-compiler-plugin
    issues and are explicitly out of Phase 76's compiler-plugin-scoped mandate per REQUIREMENTS.md's own KPLUG
    wording"
  - "Hand-edited REQUIREMENTS.md/ROADMAP.md/STATE.md directly, re-reading each file immediately before editing
    (confirmed via git status --porcelain showing a clean tree first) -- zero gsd-tools state/roadmap/
    requirements-mutating subcommand invoked, per this project's own standing discipline (three prior plans in
    this same phase already confirmed these subcommands destructively truncate STATE.md)"

patterns-established:
  - "Phase-closing verdict documents (74-VERDICT.md, mirroring 70-VERDICT.md's own shape) as this project's
    standard mechanism for scoping a conditional downstream phase from a spike's measured findings"

requirements-completed: [KSPIKE-05, KSPIKE-01, KSPIKE-02, KSPIKE-03, KSPIKE-04]

# Metrics
duration: ~35min
completed: 2026-10-08
---

# Phase 74 Plan 05: Phase 74 Verdict Synthesis + Bookkeeping Close Summary

**Synthesized all four prior plans' measured findings into `74-VERDICT.md` via an explicit, pre-written
decision rule: `KSPIKE-VERDICT: NO-GO` (both Kotlin lines `dropped` because the kctfork differential FAILs on
both, per 74-03's own classpath/stdlib-metadata-ceiling finding), naming Phase 76's actual required scope as
`kctfork-pinning+per-major-source-variants+k1-behavioural-handling` PLUS a new, unmeasured fix for that
ceiling itself -- then closed Phase 74 in REQUIREMENTS.md/ROADMAP.md/STATE.md by hand.**

## Performance

- **Duration:** ~35 min
- **Completed:** 2026-10-08
- **Tasks:** 2/2 completed
- **Files modified:** 1 created (`74-VERDICT.md`), 3 hand-edited (`REQUIREMENTS.md`, `ROADMAP.md`, `STATE.md`)

## Accomplishments

- Computed the phase's own zero-production-change claim from git rather than asserting it: filtered every
  commit matching `^docs\(74(-0[1-5])?\)` (10 commits) and confirmed `SCOPE-SRC-FILES: 0`,
  `SCOPE-BUILD-FILES: 0`, `SCOPE-OUTSIDE-PHASE: 0`, `SCOPE-LEFTOVER-WORKTREES: 0`.
- Wrote `74-VERDICT.md` with one measured section per ROADMAP Phase 74 success criterion (SC1-SC5), each
  quoting the criterion word-for-word and the committed evidence's own machine-readable lines verbatim (spot-
  checked byte-identical against their named evidence files), including an explicit reconciliation of SC1's
  two different measurements (the literal lockstep command, which never reaches `kettle-compiler-plugin`'s own
  compile step because `kettle-util` breaks first, vs. the API-isolated companion measurement, which
  independently confirms `kettle-compiler-plugin`'s own IR-API break is also real).
- Applied the plan's own explicit decision rule step by step, writing each input key's value next to the rule
  step it fed: line status (both `dropped`, since `KSPIKE02-{1.9,2.0}-LINE-DIFFERENTIAL: FAIL`), `PHASE76-SCOPE`
  (`kctfork-pinning+per-major-source-variants+k1-behavioural-handling`, since `KSPIKE01-SINGLE-SOURCE-VIABLE:
  no` and `KSPIKE04-K1-K2-DIVERGENCE: observed`), and the overall `KSPIKE-VERDICT: NO-GO` (both lines dropped
  satisfies the rule's own first clause directly).
- Named Phase 76's actual required scope as three things, not the two ROADMAP's own SC2 anticipated: kctfork
  matrix-indexing using the pairings proven clean in isolation, per-major source variants scoped to 74-01's
  measured diffstats, AND a new, previously-unscoped fix for the `inheritClassPath`/stdlib-metadata-ceiling
  finding -- without which the first two are measured-insufficient to pass KPLUG-03's differential suite.
- Routed two cross-phase findings forward explicitly, both as prose in `74-VERDICT.md` and as one-line notes
  directly in `ROADMAP.md`'s own Phase 75/77 sections: Phase 75's 6-leg CI matrix needs per-leg source
  variants/exclusion for `kettle-util`/`kettle-model`-test/`kettle-testkit` at `1.9.25`/`2.0.21`; Phase 77 must
  route `kettle-gradle-plugin`'s Gradle-9.6.1-vs-older-KGP ceiling as a hard per-module exclusion.
- Hand-edited `REQUIREMENTS.md` (KSPIKE-01..05 ticked `[x]` with honest outcome notes, not bare checkmarks;
  Traceability rows `Validated`; Coverage block now `Validated: 5/18`), `ROADMAP.md` (Phase 74 ticked `[x]`
  CLOSED with its verdict; all five `74-0N-PLAN.md` lines ticked; Phase 76 gains a
  `**Scope (measured by Phase 74):**` line naming the same `PHASE76-SCOPE` value as `74-VERDICT.md`; Phase
  75/77 each gain a `**Phase 74 finding:**` line; the Progress narrative rewritten), and `STATE.md` (frontmatter
  `status:` gains a new leading sentence block, `## Current Position` gains a new leading paragraph, the old
  content demoted to `**Previously --**`, line count increased not decreased) -- zero `gsd-tools` state/
  roadmap/requirements-mutating subcommand invoked.

## Task Commits

Each task was committed atomically:

1. **Task 1: Compute the phase scope from git and write 74-VERDICT.md with the rule-derived overall verdict**
   - `6b08ff74` (docs) -- `git show --stat` confirms exactly one file, `74-VERDICT.md`
2. **Task 2: Hand-edit REQUIREMENTS, ROADMAP and STATE to close Phase 74** - `2863feb6` (docs) -- `git show
   --stat` confirms exactly `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`

_No TDD tasks in this plan (pure verdict-synthesis and bookkeeping plan, type="auto" both tasks)._

## Files Created/Modified

- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/74-VERDICT.md` - Per-SC measured
  verdicts (SC1-SC5, each `## Verdict: MEASURED`), the rule-derived `## Overall verdict`
  (`KSPIKE-VERDICT: NO-GO`, `PHASE76-SCOPE: kctfork-pinning+per-major-source-variants+k1-behavioural-handling`),
  `## Phase 76 scope`, `## New findings`, `## HTTP 429 signal`, and `## What this does NOT claim`.
- `.planning/REQUIREMENTS.md` - KSPIKE-01..05 ticked `[x]` with outcome notes; Traceability rows `Validated`;
  Coverage block `Validated: 5/18`, `Pending: 13/18`.
- `.planning/ROADMAP.md` - Phase 74 ticked `[x]` CLOSED with verdict; all five `74-0N-PLAN.md` lines ticked;
  Phase 76's `**Scope (measured by Phase 74):**` line; Phase 75/77's `**Phase 74 finding:**` lines; Progress
  narrative rewritten naming Phase 75 next (Phase 76 conditional).
- `.planning/STATE.md` - frontmatter `status:` gains a new leading sentence block (old value nested as
  `Previously: \"...\"`); `## Current Position` gains a new leading paragraph (old paragraph demoted to
  `**Previously --**`); `wc -l` increased (4066 -> 4107), confirming no truncation.

No files under any module's `src/`, any build file, or any out-of-phase planning file were touched -- the
git-computed scope proof in `74-VERDICT.md` confirms `SCOPE-SRC-FILES: 0`, `SCOPE-BUILD-FILES: 0`,
`SCOPE-OUTSIDE-PHASE: 0`, `SCOPE-LEFTOVER-WORKTREES: 0` across every one of this phase's own 10
`docs(74...)`-prefixed commits (74-01 through this plan's own two commits).

## Decisions Made

See `key-decisions` in frontmatter. In short: the rule was applied literally even where its NO-GO output feels
stricter than the "mostly small, fixable patches" texture of the individual findings underneath it -- that
tension is itself the verdict's own most important honest content, not something to paper over. Phase 76's
named scope gained a third element (the classpath-ceiling fix) beyond ROADMAP's own two anticipated branches,
since the rule and the evidence both independently point to it being required, not optional. Phase 75/77 each
received a routed, concrete, source-evidence-cited finding rather than a vague pointer back to this phase.

## Deviations from Plan

**None at the Rule 1-4 level** -- this is a pure verdict-synthesis and bookkeeping plan; every action taken
(computing scope via git, writing the verdict, hand-editing the three bookkeeping files) is an explicit,
in-plan-scope deliverable, not an unplanned deviation.

One judgment call worth flagging explicitly: the plan's own rule produces `KSPIKE-VERDICT: NO-GO`, which reads
more severely than the underlying findings might suggest in isolation (small compat patches, clean kctfork
pairings) -- `74-VERDICT.md`'s own "NO-GO, honestly explained" paragraph exists specifically to prevent a
future reader from either (a) over-reading NO-GO as "Kettle can never support older Kotlin lines" or (b)
under-reading it as "just a formality, proceed with Phase 76 as originally scoped." Both misreadings were
judged more harmful than the extra explanatory paragraph.

## Issues Encountered

None. All git scope-proof commands, evidence-file spot-checks (`grep -F`), and the three bookkeeping files'
pre-edit `git status --porcelain` checks completed cleanly; no concurrent Phase 75 edits were found in any of
the three shared bookkeeping files at the time of editing or committing.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 75 (Version Matrix Core & Consumer-Path Skew Extension) is next, not yet planned — it is NOT gated on
  Phase 74's verdict per ROADMAP's own design, but now carries one concrete, routed finding from this phase: its
  6-leg CI matrix needs per-leg source variants or module exclusion for `kettle-util`/`kettle-model`-test/
  `kettle-testkit` at `1.9.25`/`2.0.21`.
- Phase 76 (Compiler-Plugin Multi-Version Support) remains conditional, scope now named concretely in
  `ROADMAP.md`'s own Phase 76 section and in `74-VERDICT.md`: `kctfork-pinning+per-major-source-variants+
  k1-behavioural-handling`, PLUS a new, unmeasured classpath/stdlib-ceiling fix that must be solved before
  KPLUG-03 can pass -- not yet planned.
- Phase 77 carries one routed finding: `kettle-gradle-plugin` cannot compile against Gradle 9.6.1 with KGP
  `1.9.25`/`2.0.21` regardless of source fixes, a hard per-module ceiling to document/exclude.
- No blockers. Phase 74's own phase sequence (74-01..74-05) is complete, 5/5 requirements (KSPIKE-01..05)
  Validated.

---
*Phase: 74-ground-truth-spike-kotlin-version-compatibility*
*Completed: 2026-10-08*

## Self-Check: PASSED

- FOUND: `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/74-VERDICT.md`
- FOUND: `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/74-05-SUMMARY.md`
- FOUND: commit `6b08ff74` (Task 1, `74-VERDICT.md`) confirmed via `git log --oneline --all`
- FOUND: commit `2863feb6` (Task 2, bookkeeping close) confirmed via `git log --oneline --all`
