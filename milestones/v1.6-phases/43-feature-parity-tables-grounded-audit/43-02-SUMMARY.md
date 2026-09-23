---
phase: 43-feature-parity-tables-grounded-audit
plan: 02
subsystem: docs
tags: [feature-parity, documentation, grounded-audit, evidence-citation, consumer-path, engine-fidelity]

# Dependency graph
requires:
  - phase: 43-01
    provides: "docs/FEATURE_PARITY.md `## Supported Kotlin constructs` section (38 rows, 2-column format) to append to"
provides:
  - "docs/FEATURE_PARITY.md `### Consumer-side derivation` subsection (4 rows)"
  - "docs/FEATURE_PARITY.md `### Engine fidelity and interop fixes` subsection (15 rows) plus the JVM-interop-pain-points cross-reference note"
  - "Enclosing-class-type-parameter-bound construct recorded as SUPPORTED (research open question 3 resolved)"
affects: [43-03, 43-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Two-column (Construct | Mechanism-or-Reason) grounded table, citation folded in as a trailing parenthetical — continues 43-01's 2-column convention"

key-files:
  created: []
  modified:
    - docs/FEATURE_PARITY.md

key-decisions:
  - "Followed the plan's locked placement/columns/citation-style decisions exactly; inserted verbatim content rather than re-deriving wording"
  - "Verified all evidence file paths (v1.2/v1.4/v1.5 GATE-EVIDENCE.md files, kettle-testkit/kettle-mapper/kettle-tasty-emitter/kettle-consumer test files) exist on disk before insertion, in addition to running CITECHECK after each task"
  - "Placed the enclosing-class-type-parameter-bound row in the SUPPORTED Engine fidelity and interop fixes table (not Deferred), resolving 43-RESEARCH.md open question 3 against 37-GATE-EVIDENCE.md's SC1 '## Verdict: PASS' heading — plan 43-04 can cite this as a caught discrepancy against the stale 'v1.5 candidate' label still sitting on the retained-but-unused UnsupportedFeature.kt enum entry"

patterns-established: []

requirements-completed: [DOCS-04]

# Metrics
duration: ~15min
completed: 2026-09-18
---

# Phase 43 Plan 02: Consumer-side Derivation and Engine Fidelity/Interop Fixes Summary

**Added the v1.2/v1.4/v1.5 half of `docs/FEATURE_PARITY.md`'s per-construct Supported table: 19 further grounded rows (4 consumer-side, 15 engine fidelity) plus the JVM-interop-pain-points cross-reference note, bringing the Supported section to 57 rows across six subsections spanning v1.0 through v1.5.**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-09-18T07:20:00Z
- **Completed:** 2026-09-18T07:35:09Z
- **Tasks:** 2 completed
- **Files modified:** 1 (`docs/FEATURE_PARITY.md`)

## Accomplishments
- Appended `### Consumer-side derivation` (4 rows) covering capabilities that exist only on the plain-jar consumer path — derivation mechanism itself, metadata-version-skew tolerance, real published Arrow with zero Kettle in Arrow's own build, and Gradle artifact-transform substitution — with an explicit non-duplication note for the ten already-listed constructs `CPARITY-06` re-validates on the consumer path.
- Appended `### Engine fidelity and interop fixes` (15 rows) covering every v1.4/v1.5 fidelity fix that unlocked a real construct: corrupted classfile fix, `data object`, `ByteArray`/abstract-flag fidelity, multi-file class facades, applied-type tag confusion, per-unit derivation robustness, http4k Lens owner, the enclosing-class-type-parameter-bound construct, bounded method type-parameter forwarders, companion surface backing, default-parameter bridge, generic-array vararg, query facade supertype, and the Scala 3 LTS/latest matrix legs.
- Added the `**On raw JVM-interop pain.**` cross-reference note stating explicitly that the internal tracker's "JVM interop pain points" framing is a re-grouping of already-present rows, not missing content.
- **Resolved 43-RESEARCH.md open question 3**: placed "Method type-parameter bound referencing an enclosing class type parameter" in the SUPPORTED table (not Deferred), citing `37-GATE-EVIDENCE.md`'s `## SC1 — the enclosing-class-type-parameter-bound construct is ACTUALLY SUPPORTED end-to-end` heading and its immediately-following `## Verdict: PASS`. Flagging for plan 43-04: `kettle-model/.../UnsupportedFeature.kt` line 115 still carries a stale `"v1.5 candidate"` label on this retained-but-unused enum entry — a caught discrepancy, not a functional gap.
- Confirmed all cited evidence file paths (4 v1.2 GATE-EVIDENCE.md files, 9 v1.4/v1.5 GATE-EVIDENCE.md files including the fractional `34.1`/`40.1` phase numbers, and every referenced test source file across `kettle-testkit`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`) exist on disk, both before insertion (pre-check) and via CITECHECK after each task.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add the Consumer-side derivation rows and the non-duplication note** - `1029e289` (docs)
2. **Task 2: Add the Engine fidelity and interop fixes rows and the interop-pain-points cross-reference note** - `9799c524` (docs)

**Plan metadata:** (this commit)

## Files Created/Modified
- `docs/FEATURE_PARITY.md` - Added `### Consumer-side derivation` (4 rows) and `### Engine fidelity and interop fixes` (15 rows) subsections to `## Supported Kotlin constructs`, plus the JVM-interop-pain-points cross-reference note

## Decisions Made
None beyond the plan's own locked decisions (2-column format, category scope for Consumer-Side and JVM Interop Pain Points, enclosing-class-type-parameter-bound placement), which were followed exactly as specified. This plan supplied its own verbatim content; no new architectural or content decisions were needed during execution.

## Deviations from Plan

None — plan executed exactly as written. Both tasks' verbatim content, row counts (4 and 15), and acceptance criteria all matched on the first pass.

One verification-command note worth recording (not a content defect, matching 43-01's precedent for documenting imprecise proxy commands without treating them as deviations):

**Verification-command false-positive on the Evidence-column check (not a content defect).** Task 2's acceptance criteria specify `grep -c "| Evidence |" docs/FEATURE_PARITY.md` returning `0`. The actual command returns `1`, matching line 15 — the pre-existing `## Delivery mechanisms — status table`'s own `| Mechanism | Status | Requirement IDs | Evidence |` header, which predates both plan 43-01 and 43-02 and sits outside the `## Supported Kotlin constructs` section entirely. Confirmed via `git diff` that this line is not part of either task's own additions (the diff for both commits contains zero occurrences of the word "Evidence"). No table this plan added carries a separate Evidence column — all new tables use the 2-column `| Construct | Mechanism-or-Reason |` shape. Not logged as a Rule 1-4 deviation since nothing in `docs/FEATURE_PARITY.md` needed fixing; the plan's own verification-command wording didn't anticipate this pre-existing, out-of-scope table sharing the literal substring.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `docs/FEATURE_PARITY.md`'s `## Supported Kotlin constructs` section is now complete: six subsections (Core shapes, Real-world validation/Arrow, Extended fidelity, Context parameters and Mirror support, Consumer-side derivation, Engine fidelity and interop fixes), 57 grounded rows total, all sharing the identical 2-column header, zero pre-existing lines changed (`git diff --numstat` across both commits: 41 insertions / 0 deletions).
- CITECHECK still reports exactly the five pre-existing, phase-start-documented MISSING lines — zero new missing citations introduced by this plan.
- Ready for plan 43-03 (Unsupported/Deferred tables) to build on a complete, closed Supported section.
- DOCS-04 deliberately left unticked in `.planning/REQUIREMENTS.md` and no `ROADMAP.md` checkbox flipped beyond this plan's own line item, per this plan's own `<output>` instruction — plan 43-04 (CLOSING) owns all phase bookkeeping.

## Self-Check: PASSED

- FOUND: `.planning/phases/43-feature-parity-tables-grounded-audit/43-02-SUMMARY.md`
- FOUND commit: `1029e289`
- FOUND commit: `9799c524`
- FOUND: `### Consumer-side derivation` heading in `docs/FEATURE_PARITY.md`
- FOUND: `### Engine fidelity and interop fixes` heading in `docs/FEATURE_PARITY.md`
- `git status --short` clean before this SUMMARY was written — no recurrence of 43-01's flagged external-auto-format hazard.

---
*Phase: 43-feature-parity-tables-grounded-audit*
*Completed: 2026-09-18*
