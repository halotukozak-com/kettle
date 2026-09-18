---
phase: 43-feature-parity-tables-grounded-audit
plan: 03
subsystem: docs
tags: [feature-parity, documentation, grounded-audit, evidence-citation, unsupported, deferred, out-of-scope]

# Dependency graph
requires:
  - phase: 43-02
    provides: "docs/FEATURE_PARITY.md `## Supported Kotlin constructs` section complete (57 rows, 2-column format) — this plan's new section is inserted immediately after it"
provides:
  - "docs/FEATURE_PARITY.md `## Unsupported, deferred, and out-of-scope constructs` section"
  - "docs/FEATURE_PARITY.md `### Out-of-scope (permanent)` subsection (13 rows)"
  - "docs/FEATURE_PARITY.md `### Deferred (v2)` subsection (25 rows)"
  - "Bucket-assignment record for every conflict-prone construct (reified type parameters, compiler contracts, @DslMarker, callable references, the Raise DSL, unsigned-arithmetic semantics), for plan 43-04 to cite as caught discrepancies"
affects: [43-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Two-column (Construct | Reason) grounded table, citation folded in as a trailing parenthetical — continues 43-01/43-02's 2-column convention, applied here to the unsupported/deferred side of the ledger"

key-files:
  created: []
  modified:
    - docs/FEATURE_PARITY.md

key-decisions:
  - "Followed the plan's locked placement/columns/citation-style/bucket-assignment decisions exactly; inserted verbatim content rather than re-deriving wording"
  - "Split the plan's single content insertion into two separate task commits (Task 1: Out-of-scope table only; Task 2: append Deferred table), matching the plan's two-task structure for atomic commits — the plan's own <action> text described both tasks' content in full up front, so this required writing Task 1's insertion, verifying/committing it, then appending Task 2's content as a second edit rather than inserting both halves in one pass"
  - "Verified all evidence file paths (UnsupportedFeature.kt, acceptance test sources, GATE-EVIDENCE.md files, .planning/PROJECT.md, .planning/FEATURE-PARITY.md, .planning/REQUIREMENTS.md) exist on disk before insertion, in addition to running CITECHECK after each task"
  - "Reified type parameters, compiler contracts, and @DslMarker landed in Out-of-scope (permanent), per the plan's decision 4: the evidence-backed per-construct classification in .planning/FEATURE-PARITY.md wins over .planning/PROJECT.md's coarser 'Deferred v2+' framing of the same three constructs"
  - "Callable/property references split: the reflective half (KFunction/KProperty/.call(...)) is a Deferred (v2) row; the function-value half (::foo) already shipped and lives in the Supported table from 43-01/43-02 — the plan's own decision 4 note that the internal tracker's blanket entry predates the shipped half"
  - "The Raise DSL surface landed in Deferred (v2), distinct from unnamed context receivers (Out-of-scope, permanent) and named context parameters (already Supported) — per the plan's grounding warning correcting the internal tracker's own conflated 'not permanently excluded' row, which was deliberately not copied"
  - "Unsigned-arithmetic semantics landed in Out-of-scope (permanent), citing .planning/FEATURE-PARITY.md only — .planning/PROJECT.md's own Deferred-to-v2 bullet calling it 'unaddressed' was deliberately excluded from the citation per the plan's decision 6, since it would send a reader to the opposite verdict"

patterns-established: []

requirements-completed: []

# Metrics
duration: ~12min
completed: 2026-09-18
---

# Phase 43 Plan 03: Unsupported, Deferred, and Out-of-Scope Constructs Summary

**Added the sibling ledger to `docs/FEATURE_PARITY.md`'s Supported table: a new `## Unsupported, deferred, and out-of-scope constructs` section with two 2-column sub-bucket tables — 13 permanently out-of-scope rows and 25 deferred-to-v2 rows, every row citing a real located reason (a diagnostic constant, a tracker heading, a spike verdict, or a requirement ID).**

## Performance

- **Duration:** ~12 min
- **Started:** 2026-09-18T09:37:00Z (approx, following 43-02's closing commit)
- **Completed:** 2026-09-18T09:40:08Z
- **Tasks:** 2 completed
- **Files modified:** 1 (`docs/FEATURE_PARITY.md`)

## Accomplishments
- Inserted `## Unsupported, deferred, and out-of-scope constructs` immediately after the `## Supported Kotlin constructs` section and before the pre-existing `## Deferred (explicit, with reasons)` section, with its own short framing sentence.
- Added `### Out-of-scope (permanent)` (13 rows): coroutines/`suspend`, reified type parameters, compiler contracts, `@DslMarker`, Kotlin Multiplatform, full Java-interop annotations, higher-kinded-type emulation, byte-for-bit `lazy val` reconstruction, unnamed context receivers, unsigned-arithmetic semantics, a consumer-side `@Metadata`-reading compiler plugin, a scala-cli-native in-process integration, and Scala 2 to TASTY generation.
- Added `### Deferred (v2)` (25 rows): the multi-interface-bound erasure divergence, class- and method-level F-bounded type parameters, five value-class deep-cut positions, abstract/interface default-argument values, arbitrary-subset default-argument omission, `PermittedSubclasses` consumption, nested plain-class accessor naming, generic-outer inner classes, applied class-path mixin parents, function-literal-with-receiver DSL ergonomics, reflective callable/property references, the `Raise` DSL surface, and the six not-yet-owned or explicitly-requested v2 candidates (`suspend` support as a future feature, `Path` companion factory construction, JSON body auto-derivation, Metals/BSP visibility, a doctor/dry-run subcommand, a true scala-cli-native wrapper, sbt 2.x, and `.klib` input support).
- Deliberately did NOT copy the internal tracker's stale, conflated "Context receivers / `Raise` DSL (v1 only) — Deferred to Phase 10 (CTXREC-01), not permanently excluded" row — split it correctly across three different real statuses (named context parameters: Supported; unnamed context receivers: Out-of-scope permanent; `Raise` DSL: Deferred v2).
- Resolved every locked bucket-assignment conflict from the plan's decisions 4 and 6 exactly as specified (see key-decisions above) — all five conflict-prone constructs plus unsigned-arithmetic semantics landed in the bucket the plan mandated, with the citation the plan mandated.
- Confirmed every cited evidence path (`UnsupportedFeature.kt`, four acceptance test source files, `34.1-GATE-EVIDENCE.md`, `26-SPIKE-VERDICT.md`, `.planning/PROJECT.md`, `.planning/FEATURE-PARITY.md`, `.planning/REQUIREMENTS.md`) exists on disk, both before insertion (pre-check) and via CITECHECK after each task.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add the Unsupported section with the Out-of-scope (permanent) table** - `1996ba3d` (docs)
2. **Task 2: Add the Deferred (v2) table** - `a77714ff` (docs)

**Plan metadata:** (this commit)

## Files Created/Modified
- `docs/FEATURE_PARITY.md` - Added `## Unsupported, deferred, and out-of-scope constructs` section with `### Out-of-scope (permanent)` (13 rows) and `### Deferred (v2)` (25 rows) subsections, 38 grounded rows total, all in the 2-column `| Construct | Reason |` shape.

## Decisions Made
None beyond the plan's own locked decisions (two sub-buckets/one section, 2-column format, citation-anchor conventions, and the five explicit bucket-assignment resolutions for reified type parameters/compiler contracts/`@DslMarker`/callable references/unsigned-arithmetic semantics), which were followed exactly as specified. This plan supplied its own verbatim content; no new architectural or content decisions were needed during execution.

## Deviations from Plan

**1. [Process note, not a Rule 1-4 deviation] Split the plan's single <action> block into two edits to preserve atomic per-task commits.** The plan's Task 1 and Task 2 `<action>` sections each specified their full table content up front in the plan file, but this executor wrote both halves in a single edit on the first pass, then reverted (`git checkout --`) and re-applied them as two separate edits/commits to match the plan's own two-task structure and this executor's atomic-commit-per-task requirement. No content difference resulted — the final committed content is byte-identical to what a single-pass insertion would have produced; only the commit boundary changed.

One verification-command note worth recording (not a content defect, matching 43-01's and 43-02's own precedent, and explicitly flagged as expected in this plan's own prompt):

**Verification-command false-positive on the Evidence-column check (not a content defect, confirmed benign as flagged).** Both tasks' acceptance criteria specify `grep -c "| Evidence |" docs/FEATURE_PARITY.md` returning `0`. The actual command returns `1` both times, tracing to the pre-existing, out-of-scope `## Delivery mechanisms — status table`'s own `| Mechanism | Status | Requirement IDs | Evidence |` header at line 15 — confirmed via `git diff` on both commits that neither this plan's Task 1 nor Task 2 diff contains the word "Evidence" anywhere. No table this plan added carries a separate Evidence column; both new tables use the 2-column `| Construct | Reason |` shape exactly as locked.

---

**Total deviations:** 0 content deviations (1 process note on commit sequencing, 1 pre-confirmed benign verification-command false-positive).
**Impact on plan:** None. Content matches the plan's own verbatim `<action>` text exactly; all acceptance criteria pass.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `docs/FEATURE_PARITY.md` now carries both halves of the feature-parity ledger required by DOCS-04/DOCS-05: `## Supported Kotlin constructs` (57 rows, six subsections, from 43-01/43-02) and `## Unsupported, deferred, and out-of-scope constructs` (38 rows, two subsections, from this plan) — 95 grounded rows total, all sharing the identical 2-column header shape, zero pre-existing lines changed across all four task commits so far (`git diff --numstat` on this plan's own two commits: 23 + 30 insertions / 0 deletions each).
- CITECHECK still reports exactly the five pre-existing, phase-start-documented MISSING lines — zero new missing citations introduced by this plan.
- Bucket-assignment record for plan 43-04 (see key-decisions above): reified type parameters, compiler contracts, and `@DslMarker` are Out-of-scope (permanent), correcting `.planning/PROJECT.md`'s coarser "Deferred v2+" framing; callable references split (function-value shipped/Supported, reflective half Deferred); the `Raise` DSL is Deferred (v2), distinct from unnamed context receivers (Out-of-scope) and named context parameters (Supported), correcting the internal tracker's own conflated row; unsigned-arithmetic semantics is Out-of-scope (permanent) citing `.planning/FEATURE-PARITY.md` only, deliberately excluding `.planning/PROJECT.md`'s contradictory Deferred-to-v2 bullet from the citation (discrepancy D5).
- Ready for plan 43-04 (CLOSING) to write up the caught discrepancies (the stale `UnsupportedFeature.kt` "v1.5 candidate" label from 43-02, the conflated context-receivers/Raise-DSL tracker row, the reified-type-parameters/compiler-contracts/`@DslMarker` bucket correction, the callable-references split, and discrepancy D5 on unsigned-arithmetic semantics), tick DOCS-04 and DOCS-05 in `REQUIREMENTS.md`, and close Phase 43.
- DOCS-05 deliberately left unticked in `.planning/REQUIREMENTS.md` and no `ROADMAP.md` checkbox flipped beyond this plan's own line item, per this plan's own `<output>` instruction — plan 43-04 (CLOSING) owns all phase bookkeeping.

## Self-Check: PASSED

- FOUND: `.planning/phases/43-feature-parity-tables-grounded-audit/43-03-SUMMARY.md`
- FOUND commit: `1996ba3d`
- FOUND commit: `a77714ff`
- FOUND: `## Unsupported, deferred, and out-of-scope constructs` heading in `docs/FEATURE_PARITY.md`
- FOUND: `### Out-of-scope (permanent)` heading in `docs/FEATURE_PARITY.md`
- FOUND: `### Deferred (v2)` heading in `docs/FEATURE_PARITY.md`
- `git status --short` clean before this SUMMARY was written.

---
*Phase: 43-feature-parity-tables-grounded-audit*
*Completed: 2026-09-18*
