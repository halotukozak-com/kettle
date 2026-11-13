---
phase: 21-data-enum-sealed-derived-jar-assembly
plan: 06
subsystem: release-gate
tags: [both-legs-gate, requirements-bookkeeping, derived-jar, sealed-hierarchy, kettle-consumer, phase-close]

# Dependency graph
requires:
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "21-01 through 21-05's full evidence trail -- the dataEnumSealedFixture jar, the
      synthesized-member filter + hasBodyOverride ASM fallback, the real kettle-consumer
      DerivedJarAssembler, the CPARITY-02/03 rung-3 proof, and the sealed-refusal + substitution
      negative controls -- this plan aggregates and re-confirms all of it fresh on both legs"
provides:
  - "21-GATE-EVIDENCE.md -- one section per ROADMAP Phase-21 success criterion (1-4) with quoted,
    per-leg measured evidence, plus a boundary/carried-forward section"
  - "DJAR-01, DJAR-02, DJAR-03, CPARITY-02, CPARITY-03 all Validated in REQUIREMENTS.md -- the ONLY
    requirement tick of this phase, hand-verified"
  - "Phase 21 marked CLOSED in ROADMAP.md/STATE.md (6/6 plans, both-legs gate green)"
affects: [22]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Capture --rerun regression-guard XML evidence IMMEDIATELY after each leg's own invocation,
      before starting the next leg -- running both legs back-to-back and only then inspecting XML
      loses the ability to prove non-overlapping per-leg timestamps for classes whose test task
      doesn't print console PASSED lines (kettle-metadata-frontend/kettle-consumer's test tasks, in
      this repo's build, only print per-test console lines for some modules, not others -- the XML
      report is the ONLY reliable per-leg evidence source for the rest)."

key-files:
  created:
    - .planning/phases/21-data-enum-sealed-derived-jar-assembly/21-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "EXTRACT-02's PermittedSubclasses partial and MetadataTypeMapper.classifierRef's nested-class-name
    gap are BOTH still open after Phase 21 (confirmed by git log showing zero commits touched either
    site this phase) -- named explicitly in the gate evidence and carried forward to Phase 22 rather
    than silently folded into a clean phase close."
  - "CPARITY-05 (Mirror) is explicitly NOT ticked by this plan despite DataEnumSealedProofTest (21-04)
    proving Mirror.ProductOf/Mirror.SumOf derivation opportunistically -- CPARITY-05 belongs to Phase
    22 per REQUIREMENTS.md's own traceability table."
  - "The missing-sealed-subclass double-diagnostic redundancy (21-05's own measured finding) is
    recorded in the gate evidence as a named, non-blocking, pre-existing verbosity issue -- not
    re-litigated or fixed here (fixing it would touch kettle-metadata-frontend/src/main, outside this
    plan's own bookkeeping-only file scope)."

patterns-established:
  - "A closing plan's own git-log/grep pre-tick proof (no earlier plan touched REQUIREMENTS.md; all
    prior plans carried requirements: []) is run and recorded BEFORE any edit is made, not assumed
    from memory of the prior plans' own SUMMARY.md claims."

requirements-completed: [DJAR-01, DJAR-02, DJAR-03, CPARITY-02, CPARITY-03]

# Metrics
duration: ~45min
completed: 2026-09-05
---

# Phase 21 Plan 06: Both-Legs Phase Gate + Requirement Ticks Summary

**The full downstream gate green on Scala 3.3.8 (8m 55s) then 3.8.4 (1m 4s) strictly sequentially, 1345
tests / 0 failures across 8 modules both legs; `21-GATE-EVIDENCE.md` assembling one section per ROADMAP
Phase-21 success criterion with quoted per-leg evidence; and DJAR-01, DJAR-02, DJAR-03, CPARITY-02,
CPARITY-03 all Validated in `REQUIREMENTS.md` — the ONLY requirement tick of this phase, hand-verified line
by line against the tracked `gsd-tools` corruption history.**

## Performance

- **Duration:** ~45 min
- **Tasks:** 3/3 complete
- **Files modified:** 4 (1 new gate-evidence document, 3 bookkeeping files)

## Accomplishments

### Task 1 — the both-legs phase gate, strictly sequential

- Confirmed no `BUSY` Gradle daemon before starting. Full `./gradlew build --continue` GREEN on 3.3.8
  (`BUILD SUCCESSFUL in 8m 55s`, window `12:07:17Z`–`12:16:12Z`) then, only after full completion, on 3.8.4
  (`BUILD SUCCESSFUL in 1m 4s`, window `12:16:51Z`–`12:17:57Z`) — **1345 tests / 0 failures / 0 errors
  across 8 modules, byte-identical both legs** (`kettle-model` 122, `kettle-mapper` 177,
  `kettle-tasty-emitter` 416, `kettle-testkit` 85, `kettle-metadata-frontend` 69, `kettle-compiler-plugin`
  440, `kettle-gradle-plugin` 15, `kettle-consumer` 21).
- `checkFrontendPurity`/`checkModelPurity` both green (`BUILD SUCCESSFUL in 3s`).
- The `--rerun` regression guard across all 18 named test classes (this phase's own 10 plus Phase 19/20's
  8 permanent ground-truth classes), run TWICE per leg to capture clean, non-overlapping on-disk XML
  evidence for every class (the first combined-run attempt inadvertently ran both legs back-to-back before
  any XML was inspected, losing per-leg timestamp separation for the two modules whose test tasks print no
  console PASSED lines — corrected by re-running each leg individually and capturing XML immediately after
  each): 3.3.8 window `12:22:35Z`–`12:23:04Z` (XML timestamps `[1788610962, 1788610984]`), 3.8.4 window
  `12:23:20Z`–`12:23:52Z` (XML timestamps `[1788611005, 1788611032]`) — strictly and entirely later, no
  overlap. All 18 classes green both legs.
- Both showcases REBUILT (not typechecked) and EXECUTED on both consumer legs: `feature-showcase`/
  `run.sh` and `arrow-showcase`/`run.sh` unmodified for 3.3.8 (`12:24:17Z`–`12:25:05Z`); Kettle's modules +
  each `kotlin-lib` republished (cached, no Scala-version-dependent change) then `scala-cli run
  scala-consumer/Main.scala --scala 3.8.4` for the fast leg (`12:25:19Z`–`12:25:49Z`). Both exit 0, zero
  `AssertionError`. Program output compared (build/publish preamble stripped): `arrow-showcase` fully
  byte-identical between legs; `feature-showcase` identical except one JVM `Object.toString()` identity
  hashcode literal (expected non-determinism across ANY two JVM runs, not a Scala-version-dependent
  divergence — every asserted VALUE matches exactly).
- **Production-code boundary proof for the WHOLE phase**: `git diff --stat 806e16d..HEAD -- 'kettle-model/src/main/*'
  'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'` is EMPTY. `806e16d` is the commit
  immediately preceding 21-01's first commit (`8e3a155`).

### Task 2 — `21-GATE-EVIDENCE.md`

Wrote a 498-line evidence document mirroring `20-GATE-EVIDENCE.md`'s structure: one section per ROADMAP
Phase-21 success criterion (1-4), each with quoted measured values and the test class that produced them,
plus a boundary/carried-forward section. Verified against the plan's own acceptance greps:
`Criterion` count 10, `runtimeBacking.skipped` count 6, `3.3.8` count 24, `3.8.4` count 19, `SHA-256`/`sha256`
count 6, `CPARITY-05` count 4, `EXTRACT-02` count 4 — all thresholds cleared.

### Task 3 — the ONLY requirement tick of this phase, hand-verified

1. **Pre-tick proof**: `git log --oneline 806e16d..HEAD -- .planning/REQUIREMENTS.md` empty; `grep -c
   'requirements: \[\]'` matched all five prior `21-0{1..5}-PLAN.md` files. No earlier Phase-21 plan touched
   `REQUIREMENTS.md`.
2. **`REQUIREMENTS.md`**: flipped `- [ ]` to `- [x]` for DJAR-01, DJAR-02, DJAR-03, CPARITY-02, CPARITY-03;
   added a "Validated" prose block under each citing `21-GATE-EVIDENCE.md`'s specific criterion; flipped the
   five Traceability rows to `Validated`; recomputed the Coverage line to `Validated: 12 ... Pending: 10`
   (counted by hand: 1 CSPIKE + 5 EXTRACT + 1 CPARITY-01 + 3 DJAR + 2 CPARITY = 12; EXTRACT-04 + DJAR-04 + 3
   DELIVER + 3 CPARITY + 2 CVALID = 10). Touched no other requirement row (`git diff -U0` confirmed only
   DJAR-01/02/03 and CPARITY-01/02/03 appear anywhere in the diff — CPARITY-01/EXTRACT-01 appear only as
   pre-existing entries in the recomputed Coverage summary list, not as newly-touched checkboxes).
3. **`ROADMAP.md`**: flipped the Phase 21 bullet + all six `21-0N-PLAN.md` checkboxes to `[x]`; Progress
   table row → `6/6 | Complete | 2026-09-05`, column-count-matched against the Phase 20 row; trailing v0.3
   paragraph → `3/6 phases, 17 plans complete`, naming what Phase 21 shipped and what carries forward.
4. **`STATE.md`**: updated frontmatter (`status`, `stopped_at`, `last_updated`, `last_activity`,
   `progress.completed_phases: 3`, `progress.completed_plans: 17` — YAML-parse-verified after edit), the
   Current Position block, and added a `### Phase 21 close (21-06, 2026-09-05)` section mirroring Phase 20's
   shape: gate results per leg, the five ticks with their proof, and the carried-forward hazards for Phase
   22 (EXTRACT-02's `PermittedSubclasses` partial still open, `MetadataTypeMapper.classifierRef`'s
   nested-class-name gap still unexercised, the double-diagnostic redundancy, CPARITY-05 not ticked).
5. **No `gsd-tools` bookkeeping subcommand was used anywhere in this task** — all three files were
   hand-edited directly, then `git diff --numstat` (33 added / 11 removed on `REQUIREMENTS.md`; 21 added /
   7 removed on `ROADMAP.md`; 87 added / 19 removed on `STATE.md`) and `git diff -U0` were reviewed line by
   line on all three before committing. No corruption found; no repair needed.

## Task Commits

Each task was committed atomically:

1. **Task 1 + Task 2 (the gate + gate-evidence document)** - `dbf8ef8` (docs) — Task 1 itself produced no
   file changes (verification-only), so its evidence is captured entirely inside Task 2's own document and
   commit.
2. **Task 3: REQUIREMENTS.md/ROADMAP.md/STATE.md ticks + phase close** - `50eda77` (docs)

## Files Created/Modified

- `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-GATE-EVIDENCE.md` - new, 498 lines, one
  section per Phase-21 success criterion plus boundary/carried-forward section.
- `.planning/REQUIREMENTS.md` - DJAR-01/02/03 + CPARITY-02/03 ticked and Validated; Traceability + Coverage
  updated.
- `.planning/ROADMAP.md` - Phase 21 marked Complete; Progress table + trailing v0.3 paragraph updated.
- `.planning/STATE.md` - Current Position + new Phase 21 close section; frontmatter progress counters.

## Decisions Made

See `key-decisions` in frontmatter. In short: both carried-forward Phase-20 partials (EXTRACT-02's
`PermittedSubclasses`, `MetadataTypeMapper.classifierRef`'s nested-class-name gap) remain open after Phase
21 and are named explicitly for Phase 22, not silently closed; CPARITY-05 is explicitly not ticked despite
opportunistic Mirror proof; the missing-subclass double-diagnostic redundancy is recorded as a named,
non-blocking finding, not fixed (out of this plan's bookkeeping-only file scope).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - blocking, self-corrected before commit] The first `--rerun` regression-guard invocation lost
per-leg XML separation for two modules**
- **Found during:** Task 1, immediately after running both legs' `--rerun` invocations back-to-back before
  inspecting any XML.
- **Issue:** `kettle-metadata-frontend:test` and `kettle-consumer:test` print no console `PASSED` lines in
  this repo's build configuration (unlike `kettle-testkit:test`/`kettle-compiler-plugin:test`, which do), so
  the ONLY evidence source for those two modules' 8 test classes is their on-disk XML. Running the 3.3.8 and
  3.8.4 `--rerun` invocations back-to-back and only then checking XML meant the 3.8.4 run's writes had
  already overwritten the 3.3.8 run's files by the time either was inspected — losing the ability to prove
  non-overlapping per-leg timestamps for those 8 classes (the other 10 classes' evidence, captured via
  distinct per-module `--tests` output during the FULL gate build in Task 1's first half, was unaffected).
- **Fix:** Re-ran the `--rerun` regression guard for BOTH legs a second time, this time capturing (copying
  aside and recording timestamps for) every one of the 18 classes' XML files IMMEDIATELY after each leg's
  own invocation completed, before starting the next leg. This produced clean, non-overlapping per-leg
  evidence for all 18 classes (recorded in `21-GATE-EVIDENCE.md`).
- **Files modified:** None (bookkeeping/verification only, no source or plan-file change).
- **Verification:** Both re-run legs green, all 18 classes, non-overlapping XML timestamps confirmed by
  direct `stat` comparison.
- **Committed in:** No separate commit — this was corrected before Task 1's own evidence was finalized in
  `21-GATE-EVIDENCE.md` (commit `dbf8ef8`).

---

**Total deviations:** 1 auto-fixed (Rule 3 — a self-caught evidence-capture ordering issue in this plan's
own verification process, corrected before any file was written or committed; no production code, plan, or
requirement text was ever incorrect).
**Impact on plan:** No scope creep. The correction only affected HOW evidence was captured for this plan's
own gate-evidence document, not what was tested or which requirements were ticked.

## Issues Encountered

None beyond the one deviation above, corrected within Task 1's own verification window before any
downstream task depended on the affected evidence.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- Phase 21 is CLOSED: DJAR-01, DJAR-02, DJAR-03, CPARITY-02, CPARITY-03 are all Validated with quoted,
  per-leg evidence in `21-GATE-EVIDENCE.md`. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main`
  are byte-unchanged across the whole phase (`806e16d..HEAD`).
- Two explicitly-named, still-open partials carry forward to Phase 22: EXTRACT-02's `PermittedSubclasses`
  (captured, still unconsumed by any mapping logic) and `MetadataTypeMapper.classifierRef`'s nested-class-name
  gap (still unexercised — Phase 21's fixture deliberately used top-level classes to sidestep it; Phase 22
  or later will need to address it if a nested-class sealed subclass or supertype reference is ever
  required).
- `Mirror` derivation (`Mirror.ProductOf`/`Mirror.SumOf`) is proven and available for CPARITY-05's own
  eventual tick in Phase 22, but is explicitly NOT ticked by this plan.
- The missing-sealed-subclass double-diagnostic redundancy in `MetadataClassExtractor`/`MetadataTypeMapperImpl`
  is a named, minor, non-blocking cleanup opportunity for a future plan — not urgent, not a correctness risk.
- No blockers identified. `git status --porcelain` confirmed clean throughout; `REQUIREMENTS.md`/
  `ROADMAP.md`/`STATE.md` are mutually consistent (progress counters cross-checked against each other and
  against a manual count).

---
*Phase: 21-data-enum-sealed-derived-jar-assembly*
*Completed: 2026-09-05*

## Self-Check: PASSED

`21-GATE-EVIDENCE.md` found on disk (498 lines); both task commits (`dbf8ef8`, `50eda77`) found in git
history; `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` diffs reviewed line by line, no corruption found, YAML
frontmatter re-parsed successfully after edit.
