---
phase: 16-generic-constructor-type-inference-f-bounds
plan: 04
subsystem: pickler-bookkeeping
tags: [geninfer-02, bounds-02, requirements-tick, feature-parity, fast-leg-gate, phase-close]

# Dependency graph
requires:
  - phase: 16-02
    provides: "GENINFER-02 implementation (Scala3TreePickler.primaryConstructor pickled like a generic method)"
  - phase: 16-03
    provides: "BOUNDS-02 final outcome: both class-level and method-level f-bounds refused, deferred to v2"
provides:
  - "Full fast-leg gate (1141 tests) + the complete mandatory regression guard (240 tests, --rerun,
    byte-unmoved) + both showcases rebuilt on the 3.8.4 consumer leg -- 16-04-GATE-EVIDENCE.md"
  - "GENINFER-02 ticked [x] Validated (fast leg) in REQUIREMENTS.md (checkbox + traceability table)"
  - "BOUNDS-02 ticked [~] deferred to v2 (2026-09-03) in REQUIREMENTS.md, mirroring BOUNDS-01 -- both
    class-level and method-level forms refused, not shipped"
  - "FEATURE-PARITY.md row 27 -> Complete (GENINFER-02 only); new deferred f-bounded-type-parameter row;
    roughly 70% -> 73% recomputed; dated 2026-09-03 footer"
  - "STATE.md Phase 16 CLOSED note + #1 Phase-18 both-legs handoff for GENINFER-02"
  - "ROADMAP.md Phase 16 marked complete with its 4-plan list; progress-table row fixed by hand"
affects: [18-milestone-validation]

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created:
    - .planning/phases/16-generic-constructor-type-inference-f-bounds/16-04-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/FEATURE-PARITY.md
    - .planning/STATE.md
    - .planning/ROADMAP.md

key-decisions:
  - "GENINFER-02 ticked [x] Validated (fast leg) -- the primary-constructor pickler change (16-02) ships in
    full: Box(Circle(1.0)), new Box(Circle(1.0)), and Pair(...) all infer and execute on the fast leg."
  - "BOUNDS-02 ticked [~] deferred to v2 (2026-09-03), NOT [x] -- confirmed against 16-03-SUMMARY.md that
    BOTH the class-level and method-level f-bound forms are refused with a located diagnostic, not shipped,
    mirroring BOUNDS-01's exact Phase-15 precedent. The Coverage block's tickable count drops to 22/24 (both
    BOUNDS-01 and BOUNDS-02 now deferred)."
  - "The both-legs (3.3.8) confirmation of GENINFER-02 is explicitly flagged the #1 Phase-18 item, because it
    is the milestone's one Invariant-1-adjacent / pickler-symbol change and unambiguous regression attribution
    was the whole reason Phase 16 was a dedicated, single-feature phase."
  - "The known gsd-tools roadmap update-plan-progress column-garbling bug was pre-empted: the Phase 16
    progress-table row was written/verified by hand against Phase 15's row (same field count, v1.1 milestone
    cell present) rather than via the tool."

requirements-completed: [GENINFER-02, BOUNDS-02]

# Metrics
duration: ~50min
completed: 2026-09-03
---

# Phase 16 Plan 04: Close Phase 16 — GENINFER-02 Validated (fast leg), BOUNDS-02 Deferred to v2 Summary

**Full fast-leg gate (1141 tests) + complete mandatory regression guard (240 tests, byte-unmoved) + both
showcases rebuilt on 3.8.4; GENINFER-02 ticked `[x]` Validated (fast leg); BOUNDS-02 ticked `[~]` deferred to
v2 in full (both class-level and method-level f-bounds refused); FEATURE-PARITY row 27 flipped to Complete;
Phase 16 CLOSED with the both-legs (3.3.8) confirmation of GENINFER-02 flagged the #1 Phase-18 item.**

## Performance

- **Duration:** ~50 min (3 tasks, all `type="auto"`)
- **Tasks:** 3
- **Files modified:** 5 (1 created: `16-04-GATE-EVIDENCE.md`; 4 bookkeeping: `REQUIREMENTS.md`,
  `FEATURE-PARITY.md`, `STATE.md`, `ROADMAP.md`)

## Accomplishments

- **Full fast-leg gate green.** `./gradlew build --continue -PscalaTestVersion=3.8.4` — BUILD SUCCESSFUL, 1141
  tests across all 6 modules, 0 failures, 0 errors. Confirmed no stale Gradle daemon/background agent was
  running beforehand (`./gradlew --status`, both daemons IDLE; `jobs -l` empty).
- **Complete mandatory regression guard green and byte-unmoved, `--rerun`.** 33 test classes, 240 tests, 0
  failures, batched sequentially by module: `kettle-tasty-emitter` (20 classes incl. `Scala3TreePicklerTest`,
  every `*GroundTruthTest`, `Row27GroundTruthTest`, `IntersectionBoundGroundTruthTest`,
  `IntersectionBoundShapeAcceptanceTest`, `FBoundGroundTruthTest` — 165 tests), `kettle-testkit`
  (`TastyQueryReadBackTest` — 6 tests), `kettle-compiler-plugin` (`MirrorAcceptanceTest`,
  `NestedSealedHierarchyAcceptanceTest`, `NestedSubtypeAcceptanceTest`,
  `MultiFileSealedHierarchyAcceptanceTest`, `GenericSignatureAcceptanceTest`, the 5 Arrow acceptance tests,
  `GenericConstructorInferenceAcceptanceTest`, `FBoundAcceptanceTest` — 69 tests). Three classes the plan's
  own module grouping placed under `kettle-compiler-plugin` (`NestedSealedExhaustivenessAcceptanceTest`,
  `NestedClassShapeAcceptanceTest`, `AppliedGenericShapeAcceptanceTest`) actually live in
  `kettle-tasty-emitter` — run in their real module (confirmed by `find`), noted in `16-04-GATE-EVIDENCE.md`.
- **0 golden-byte / ground-truth movement confirmed on disk.** `git status --porcelain
  kettle-tasty-emitter/src/test` empty; `git diff --stat` on `Row27GroundTruthTest.kt` /
  `IntersectionBoundGroundTruthTest.kt` empty; `ARROW-COVERAGE-BASELINE.md` unmoved; `git stash list` empty
  throughout. Only 16-02's already-committed `GOLDEN_GENERIC_CTOR_ASTS` addition exists in the tree.
- **Both showcases rebuilt (not typechecked) clean on the 3.8.4 consumer leg.** `feature-showcase`:
  `kotlin-lib` publish reported `backed=34 skipped=0 patched=27 created=0 unchanged=6` (zero runtime-backing
  gaps); `scala-cli run Main.scala --scala 3.8.4` printed its full expected program output, real verbatim.
  `arrow-showcase`: same publish/run pattern; the `Raise`/coroutine-shaped `runtimeBacking.skipped` warnings
  printed are the same pre-existing, out-of-scope (FUTURE-02) set this showcase has always printed, unrelated
  to Phase 16. Neither `Main.scala` was edited.
- **GENINFER-02 ticked `[x]` "Validated (fast leg)"** — checkbox, traceability table row
  (`Pending` → `Validated (fast leg)`), Coverage block, VALID-01's note (`GENINFER-02 if shipped` →
  `GENINFER-02 (shipped)`), all reconciled.
- **BOUNDS-02 ticked `[~]` "deferred to v2 (2026-09-03)"** — NOT `[x]`, confirmed against
  `16-03-SUMMARY.md` first (both class-level AND method-level forms are refused, not shipped, for the
  reasons named there). Checkbox text, traceability table row, Coverage block ("22 tickable" — both BOUNDS-01
  AND BOUNDS-02 now deferred), VALID-01's note, and the Mapping-notes bullet (which previously read
  "class-level f-bounds ship regardless" — now FALSE and rewritten) all reconciled. `git diff
  .planning/REQUIREMENTS.md | grep -E '^\+' | grep -Ec 'Phase 1[78]'` = `0` — no other requirement row moved.
- **`FEATURE-PARITY.md` row 27 flipped 🔭 Deferred → ✅ Complete** — GENINFER-02 only (Box/Pair type-argument
  inference), with the mechanism, executed values, and fast-leg-provisional caveat spelled out. The
  multiple-upper-bounds row (BOUNDS-01) gained a sentence noting class-level applied f-bounds no longer THROW
  at emit (a GENINFER-02 side effect) but remain REFUSED (deferred v2). A new "F-bounded type parameters" row
  was added to the Extended Fidelity table, marked 🔭 Deferred to v2 (BOUNDS-02) — NOT Complete. The "roughly
  N% Complete" figure recomputed 70% → 73% (21/30 → 22/30 Complete pain-points rows) and disclosed. A dated
  `2026-09-03 — Phase 16` footer records the full evidence.
- **Phase 16 CLOSED in STATE.md and ROADMAP.md.** STATE.md gained a `### Phase 16 close (16-04, 2026-09-03)`
  subsection (plus a small `### Phase 16 — 16-03` subsection that had been missing) mirroring the Phase
  14/15 close style, frontmatter `completed_phases: 6` / `completed_plans: 22`, and a bolded sentence naming
  the both-legs (3.3.8) confirmation of GENINFER-02 as the **#1 Phase-18 item**. ROADMAP.md's Phase 16 entry
  lists its final 4 plans and is marked complete; the progress-table row was fixed BY HAND (not via
  `gsd-tools`) to carry the correct `v1.1` milestone cell and the same 7-field column count as Phase 15's row
  — pre-empting the known `gsd-tools roadmap update-plan-progress` garbling bug rather than triggering and
  then fixing it.

## Task Commits

Each task was committed atomically:

1. **Task 1: Full fast-leg gate + both showcases + the complete mandatory regression guard** — `ea954db` (docs)
2. **Task 2: Tick GENINFER-02 + BOUNDS-02; update FEATURE-PARITY.md** — `e6c574f` (docs)
3. **Task 3: STATE.md close note + #1 Phase-18 handoff; ROADMAP.md Phase 16 complete** — `eddf5da` (docs)

_No TDD tasks; this plan makes zero production code changes (bookkeeping + one Gradle gate run only)._

## Files Created/Modified

- `.planning/phases/16-generic-constructor-type-inference-f-bounds/16-04-GATE-EVIDENCE.md` (new) — the full
  fast-leg gate result, per-class regression-guard table, 0-golden-movement evidence, and both showcases'
  verbatim output.
- `.planning/REQUIREMENTS.md` — GENINFER-02 `[x]` Validated (fast leg); BOUNDS-02 `[~]` deferred to v2; both
  checkbox text, traceability table, Coverage block, VALID-01's note, and the Mapping-notes bullet updated.
- `.planning/FEATURE-PARITY.md` — row 27 → Complete; multiple-upper-bounds row note; new f-bounded-type-
  parameter row; recomputed "roughly 73%" figure; dated 2026-09-03 footer.
- `.planning/STATE.md` — Phase 16 close subsection, frontmatter progress, Current Position, Performance
  Metrics, Session Continuity, and the 12-03 open-item note updated.
- `.planning/ROADMAP.md` — Phase 16 marked complete with its plan list; progress-table row fixed.

## Decisions Made

See `key-decisions` in the frontmatter for the full list. Summary:

- GENINFER-02: **Validated (fast leg)** — ships in full, fast-leg-provisional pending Phase 18's 3.3.8
  confirmation.
- BOUNDS-02: **deferred to v2 in full (2026-09-03)** — both class-level and method-level forms refused, not
  shipped, mirroring BOUNDS-01's exact Phase-15 precedent (`[~]`, not `[x]`).
- The both-legs (3.3.8) confirmation of GENINFER-02 is the **#1 Phase-18 item** — the milestone's one
  Invariant-1-adjacent / pickler-symbol change, and the whole reason Phase 16 was a dedicated phase.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking, environmental] Regression-guard module grouping corrected against actual file locations**

- **Found during:** Task 1, preparing the `--rerun` commands.
- **Issue:** The plan's own `<action>` step 2 listed `NestedSealedExhaustivenessAcceptanceTest`,
  `NestedClassShapeAcceptanceTest`, and `AppliedGenericShapeAcceptanceTest` under `kettle-compiler-plugin`.
  All three actually live in `kettle-tasty-emitter` (confirmed by `find`).
- **Fix:** Ran the three classes as part of the `kettle-tasty-emitter` `--rerun` batch instead, alongside the
  "every `*GroundTruthTest`" set. All 33 named test classes still ran, still green, still `--rerun`, no
  coverage lost.
- **Files modified:** None (test-run grouping only; documented in `16-04-GATE-EVIDENCE.md`).
- **Verification:** All 20 `kettle-tasty-emitter` classes (165 tests) and all 12 `kettle-compiler-plugin`
  classes (69 tests) green.
- **Committed in:** `ea954db` (Task 1 commit — evidence doc only, no production code).

**2. [Environmental, not a plan deviation] Concurrent multi-session checkout hazard observed, worked around**

- **Found during:** Task 1's post-gate `git status` check — `.planning/ROADMAP.md` showed as modified even
  though this plan had not yet touched it.
- **Issue:** `ps aux` confirmed 5 concurrent `claude` processes active against this same checkout. A stray,
  pure-reflow modification to `.planning/ROADMAP.md` (whitespace/line-wrap normalization, likely a side
  effect of a `gsd-tools` invocation from another concurrent session) landed mid-session, unrelated to any
  file this plan's Task 1 gate touches (production code, `git status --porcelain -- '*/src/main/*'` stayed
  empty throughout).
- **Fix:** Re-verified `./gradlew --status` (both daemons IDLE) before every subsequent Gradle invocation;
  re-read `.planning/ROADMAP.md` fresh immediately before Task 3's edits and made targeted `Edit`-tool changes
  (exact-string-match, not a full rewrite) so any further concurrent change would surface as a failed edit
  rather than a silent overwrite. No content was lost; the stray reflow is folded into Task 3's own commit
  along with this plan's intended Phase 16 edits.
- **Files modified:** `.planning/ROADMAP.md` (folded into Task 3's edits).
- **Verification:** `git diff .planning/ROADMAP.md` reviewed line by line before commit; the Phase 16
  progress-table row confirmed by hand to carry the correct `v1.1` milestone cell and match Phase 15's field
  count.
- **Committed in:** `eddf5da` (Task 3 commit).

---

**Total deviations:** 2 (1 Rule-3/environmental test-grouping correction, 1 environmental concurrent-checkout
observation/workaround — neither is a code or scope deviation; zero production code changed either way).
**Impact on plan:** None on scope or correctness. The concurrent-session observation is worth flagging to the
user as an operational note (see below), not a plan failure.

## Issues Encountered

- **Concurrent Claude sessions in the same checkout.** `ps aux` showed 5 active `claude` processes at once
  during this plan's execution. Only `.planning/ROADMAP.md` was observed to change from outside this plan
  (a pure whitespace reflow, no content loss). No Gradle build was ever found running concurrently
  (`./gradlew --status` checked before every invocation, always IDLE), so the documented concurrent-Gradle-
  build corruption hazard (08-05/08-10/13-03) was never actually triggered. Flagging this as an operational
  note for the user: if other sessions are actively editing `.planning/*.md` files at the same time as a
  `/gsd:execute-phase` run, there is a real (if so far benign) risk of a lost-update race on shared planning
  documents.

## Next Phase Readiness

- **Phase 16 is CLOSED.** GENINFER-02 shipped (fast-leg, provisional); BOUNDS-02 deferred to v2 in full.
- **Phase 17 (Value Classes & Unsigned Primitives) is next** in the roadmap's numeric execution order.
- **Carried into Phase 18 (Milestone Validation), explicitly flagged #1 priority**: the both-legs (3.3.8)
  confirmation of GENINFER-02 — full `./gradlew build --continue -PscalaTestVersion=3.3.8` gate, the full
  mandatory regression guard `--rerun` on 3.3.8, and both showcases rebuilt on the 3.3.8 consumer leg — because
  GENINFER-02 is the milestone's one Invariant-1-adjacent / pickler-symbol change.
- **Also carried forward, unaddressed by Phase 16**: the STATE.md 12-03 open item (an applied class-path
  mixin parent hitting `scala.MatchError: 162`) generalizes to the SAME `classLevelTypeParam` tag defect
  found by 16-01/16-03 — Phase 16's new mapper guard refuses the f-bound-shaped instance of it rather than
  emitting broken TASTY, but the tag itself (and the mixin-parent case specifically) remain unfixed, deferred
  to v2 alongside BOUNDS-02.
- No blockers for Phase 17. `git stash list` empty; working tree clean after every task commit; zero
  production code changed by this plan.

---
*Phase: 16-generic-constructor-type-inference-f-bounds*
*Completed: 2026-09-03*

## Self-Check: PASSED

All claimed files confirmed present on disk (`16-04-GATE-EVIDENCE.md` created; `REQUIREMENTS.md`,
`FEATURE-PARITY.md`, `STATE.md`, `ROADMAP.md` all modified as described); all three claimed commits
(`ea954db`, `e6c574f`, `eddf5da`) confirmed present in `git log --oneline`.
