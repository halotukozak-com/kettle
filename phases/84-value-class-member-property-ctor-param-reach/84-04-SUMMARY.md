---
phase: 84-value-class-member-property-ctor-param-reach
plan: 04
subsystem: docs
tags: [value-class, docs, feature-parity, gate-evidence, bookkeeping]

# Dependency graph
requires:
  - phase: 84-01
    provides: "opt-in value-class erasure for class/enum property and primary-ctor-param TASTY types"
  - phase: 84-02
    provides: "VALUE_CLASS_ERASURE_BRIDGE root-direct forwarder for an ordinary class member's kotlinc-mangled host, PlainAccessor mangled getter/setter fallback"
  - phase: 84-03
    provides: "widened kotlinc's private value-class-erased primary constructor; delegated-property proof"
provides:
  - "docs/FEATURE_PARITY.md and docs/SUPPORT.md corrected from the stale blanket 'unmeasured' claim to the measured, named boundary across all three closing plans"
  - "SuspendClassMemberRuntimeRoundTripTest's stale KDoc corrected (comment-only)"
  - "Single-leg closing gate run and evidenced (84-GATE-EVIDENCE.md, PHASE84-GATE: PASS)"
  - "VALCLASS-13 ticked Complete in REQUIREMENTS.md; Phase 84 and all 4 plans ticked complete in ROADMAP.md"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created:
    - .planning/phases/84-value-class-member-property-ctor-param-reach/84-GATE-EVIDENCE.md
  modified:
    - docs/FEATURE_PARITY.md
    - docs/SUPPORT.md
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt
    - .planning/phases/84-value-class-member-property-ctor-param-reach/84-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "The closing gate's 5 failures are byte-for-byte identical in error text (including the sbt/Mill kotlin-stdlib sha256 hash pair) to 83-GATE-EVIDENCE.md's own already-reproduced-on-base failures -- cited that reproduction rather than re-deriving it in a fresh worktree, per the plan's own allowance for identical (not merely similar) symptom text"
  - "The interface's own abstract value-class property getter residual (surfaced independently by 84-01 and 84-02, confirmed still uncovered by 84-03's production diff) is documented as measured BROKEN, not unmeasured -- the only residual in the Deferred table carrying that stronger label, since it has a real NoSuchMethodError and a located root cause (no mechanism patches a forwarder onto a trait's own abstract dispatch point)"
  - "Top-level/object value-class-typed properties are documented as a deliberate design exclusion (protecting already-working boxed consumption such as kotlin.time.Duration.ZERO), not a confirmed-working or confirmed-broken residual -- 84-01's own sweep only measured a synthetic probe-harness type mismatch, not a real end-to-end boxed access"

patterns-established: []

requirements-completed: [VALCLASS-13]

# Metrics
duration: ~90min (includes the 54-minute single-leg gate run)
completed: 2026-10-16
---

# Phase 84 Plan 04: Value-Class Member/Property/Ctor-Param Reach — Closing Summary

**Corrected `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` and a stale test KDoc to the measured value-class member/property/constructor boundary from plans 84-01..84-03, ran and evidenced the single-leg closing gate (identical pre-existing failures to Phase 83's own baseline, zero regressions), and ticked `VALCLASS-13` Complete.**

## Performance

- **Duration:** ~90 min (includes a 54m24s background `./gradlew build --continue` run)
- **Started:** 2026-10-16T~13:55Z (approx., first docs commit)
- **Completed:** 2026-10-16T~15:25Z
- **Tasks:** 2
- **Files modified:** 7 (1 created, 6 modified)

## Accomplishments
- `docs/FEATURE_PARITY.md`'s supported `@JvmInline value class` row now names every shipped member/
  property/constructor shape (class property read/write including data-class and delegated properties,
  primary-constructor parameter via `new`/data-class `apply`/`copy`, ordinary-class member function
  parameter), citing `ValueClassMemberPositionAcceptanceTest` and `ValueClassMangledMemberAcceptanceTest`.
- The single stale blanket Deferred row ("Unmeasured end-to-end for a real Scala 3 caller") was replaced
  with 7 specific, named residual rows, each carrying its own measured-or-unmeasured label and a real
  source-path citation: an interface's own abstract value-class property getter (measured BROKEN, the one
  residual confirmed by both 84-01's and 84-02's own sweeps and still uncovered after 84-03), interface
  default/abstract member functions (unmeasured), nested-class members (unmeasured, `nestedSpecsFor`),
  member extension functions (unmeasured), a ctor param carrying a default (unmeasured), a parameterised
  enum's execution (typechecks; hits a pre-existing, value-class-unrelated `EnumRuntimeBacking` gap), and
  top-level/object properties (deliberately untouched by design).
  Added one Known-gaps bullet disclosing that a Scala caller can bypass a value class's own `init`
  validation through the erased constructor/setter/member parameter — the same trade-off already accepted
  for erased function parameters elsewhere in the document.
- `docs/SUPPORT.md`'s value-class row and its "only top-level functions ship" not-supported-yet row were
  corrected to match.
- `SuspendClassMemberRuntimeRoundTripTest`'s KDoc no longer claims the non-suspend `lengthPlusOne` twin is
  "not asserted working end-to-end" — it is now proven in `ValueClassMangledMemberAcceptanceTest`; stale
  phase/plan citations (`53-03 Task 1`, `51-02`) removed per the project's standing comment-slop rule.
  Zero assertion or code-line changes (confirmed via a comment-only diff check before committing); the
  test's own 18 methods all re-ran green.
- Ran the single-leg closing gate (`./gradlew build --continue`, 54m24s): `BUILD FAILED` with the SAME 5
  failure clusters `83-GATE-EVIDENCE.md` already disclosed and reproduced on its own base commit
  `b385ff5e` — byte-for-byte identical error text, including the sbt/Mill `kotlin-stdlib` sha256 hash pair
  (`2226de46...`/`ccb14ff8...`). None touch this phase's production diff (confirmed via
  `git diff --stat 9c18215e..HEAD -- '*/src/main/*'`). Since the symptom text is identical (not merely
  similar) to an already-reproduced baseline, cited that reproduction in `84-GATE-EVIDENCE.md` rather than
  re-deriving it in a fresh worktree.
- Zero regressions: 57 individual test methods across `ValueClassMemberBridgeAcceptanceTest`,
  `ValueClassAcceptanceTest`, `ValueClassMemberPositionAcceptanceTest`, `ValueClassMangledMemberAcceptanceTest`,
  and `SuspendClassMemberRuntimeRoundTripTest` all PASSED in the full gate run. An explicit, forced-fresh
  `--rerun` of the three modules this phase's production code touches
  (`:kettle-compiler-plugin:test :kettle-mapper:test :kettle-tasty-emitter:test`) was `BUILD SUCCESSFUL in
  1m 58s`.
- `VALCLASS-13` ticked `[x]` Complete in `REQUIREMENTS.md` (traceability row and coverage footer, now 3/8);
  Phase 84 and all 4 plans ticked complete in `ROADMAP.md` (Progress table row updated); `STATE.md`'s
  `status` field got a prepended Phase 84 close narrative, with the prior Phase 83 status preserved under
  a new `Previously:` label, NEXT STEP set to Phase 85.

## Task Commits

Each task was committed atomically:

1. **Task 1: Correct docs and the stale KDoc to the measured boundary** - `32b157df` (docs)
2. **Task 2: Single-leg closing gate, evidence, VALCLASS-13 tick, bookkeeping** - `e0fc796b` (docs)

_Note: no code (`src/main`) was touched by this plan — confirmed empty via
`git diff --stat 32b157df~1..e0fc796b -- '*/src/main/*'` at every step. The only test-file edit was the
KDoc comment block of `SuspendClassMemberRuntimeRoundTripTest`'s "value-class class member" test,
confirmed comment-only via a filtered diff before committing._

## Files Created/Modified
- `docs/FEATURE_PARITY.md` - Supported value-class row extended with every shipped member/property/
  constructor shape and its evidence citations; stale Deferred row replaced with 7 named residual rows;
  one new Known-gaps bullet (erased-constructor `init`-bypass)
- `docs/SUPPORT.md` - Value-class row and the member/property/ctor-param not-supported-yet row corrected
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt` -
  One KDoc comment block corrected (comment-only; no assertion or code-line change)
- `.planning/phases/84-value-class-member-property-ctor-param-reach/84-GATE-EVIDENCE.md` - New: single-leg
  gate command, result, re-confirmed success criteria, zero-regression guards, the 5 pre-existing failure
  clusters with their byte-for-byte-identical evidence to Phase 83's own baseline, `PHASE84-GATE: PASS`
- `.planning/phases/84-value-class-member-property-ctor-param-reach/84-VALIDATION.md` - Per-task
  verification map filled with the real 84-01..84-04 plan/task IDs and statuses (all ✅), `wave_0_complete:
  true`, `status: closed`, a new `## Scope Decision` section naming every out-of-scope residual
- `.planning/REQUIREMENTS.md` - `VALCLASS-13` ticked Complete; traceability row updated; coverage footer
  3/8
- `.planning/ROADMAP.md` - Phase 84 summary bullet and all 4 plan lines ticked; Progress table row updated
- `.planning/STATE.md` - Phase 84 close narrative prepended to `status:`; prior Phase 83 status preserved
  under `Previously:`

## Decisions Made
See `key-decisions` in the frontmatter above.

## Deviations from Plan

### Auto-fixed Issues

None — no bugs or missing functionality were found in-band; this plan's own scope was docs, KDoc, gate
evidence, and bookkeeping only, with no production code touched (`git diff --stat -- '*/src/main/*'`
empty at every commit).

### Other deviations (not Rule 1-4, documentation/process only)

**1. Did not re-derive the gate's failure reproduction in a fresh disposable worktree**
- **Found during:** Task 2
- **Issue:** The plan's own action text called for reproducing each gate failure on the pre-phase base
  commit in a disposable worktree, "for any failure." All 5 failures observed in this phase's own gate run
  carry error text byte-for-byte identical to `83-GATE-EVIDENCE.md`'s own already-reproduced-on-base
  failures — including, for the sbt/Mill cases, the identical pair of sha256 hashes (not just the same
  symptom category, the same two literal byte-level artifacts).
- **Resolution:** Per the plan's own explicit allowance ("If your own Phase 84 closing gate shows the SAME
  failures (and nothing new) ... cite 83-GATE-EVIDENCE.md's own reproduction work rather than re-deriving
  it from scratch"), cited that prior reproduction in `84-GATE-EVIDENCE.md` instead of spinning up a new
  worktree against the Phase 84 base commit (`9c18215e`). Confirmed the production-code diff scope
  separately via `git diff --stat 9c18215e..HEAD -- '*/src/main/*'`, which shows only this phase's own
  known files.
- **Files modified:** None beyond the plan's own `84-GATE-EVIDENCE.md`.
- **Verification:** Error text and sha256 hashes compared line-by-line against `83-GATE-EVIDENCE.md`'s own
  recorded text; all 5 clusters matched exactly.
- **Committed in:** `e0fc796b` (Task 2 commit).

---

**Total deviations:** 0 code-level (Rule 1-4) auto-fixes; 1 process/documentation note (citing an existing
gate reproduction instead of re-deriving an identical one).
**Impact on plan:** None — the plan's own text explicitly anticipated and allowed this exact situation.

## Issues Encountered

None beyond the documented gate-evidence citation decision above. The 54-minute gate run and the
subsequent 2-minute core-module `--rerun` both completed cleanly on the first attempt.

## User Setup Required
None — no external service configuration required.

## Phase 84 Closing Verdict

**VALCLASS-13: Complete.** All three ROADMAP success criteria for Phase 84 are satisfied:
- **SC1** — a real Scala 3 consumer reads a property, calls a constructor, and calls a non-suspend
  class-member function taking a value class, each measured against a real JVM execution: closed across
  84-01 (property)/84-02 (member function)/84-03 (constructor), all pinned as permanent regression tests.
- **SC2** — each measured shape that fails is backed by a located diagnostic and a regression fixture; each
  working shape is confirmed with its own regression test and removed from the Deferred table rather than
  left stale: closed in this plan's Task 1 (`32b157df`).
- **SC3** — `docs/FEATURE_PARITY.md` reflects the measured, not assumed, boundary: closed in this plan's
  Task 1.

The single-leg closing gate is red, but every one of its 5 failures is disclosed, named, and shown to be
identical to Phase 83's own already-reproduced-on-base baseline — `PHASE84-GATE: PASS (disclosed)`.

## Next Phase Readiness
- Phase 84 is fully closed: all 4 plans (84-01..84-04) complete, `VALCLASS-13` ticked, ROADMAP/REQUIREMENTS/
  STATE hand-edited and verified via `wc -l`/`git diff --stat` before committing.
- NEXT STEP: Phase 85 (Bounded Vararg Element Erasure, `VARARG-02`) — research has not yet run for this
  phase.
- No blockers carried forward. Every residual this phase's three predecessor plans surfaced is now named
  and disclosed in `docs/FEATURE_PARITY.md`'s Deferred table and in `84-VALIDATION.md`'s Scope Decision
  section, so a future phase that wants to pick one up has a located starting point rather than a blanket
  claim to re-investigate from scratch.

---
*Phase: 84-value-class-member-property-ctor-param-reach*
*Completed: 2026-10-16*

## Self-Check: PASSED
