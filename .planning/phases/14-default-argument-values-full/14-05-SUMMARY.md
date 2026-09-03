---
phase: 14-default-argument-values-full
plan: 05
subsystem: testing
tags: [defarg, closing, regression-guard, requirements-bookkeeping, fast-leg-only, feature-parity]

# Dependency graph
requires:
  - phase: 14-default-argument-values-full
    provides: "14-01 ground truth + verdict, 14-02 (DEFARG-02 non-trailing function defaults + erasure
      collision guard), 14-03 (DEFARG-01 copy() partial application), 14-04 (DEFARG-03 constructor default
      omission) — all implementation evidence this closing plan gathers and ticks"
provides:
  - "DEFARG-01/02/03 ticked [x] + 'Validated (fast leg)' in REQUIREMENTS.md, per STATE.md's Phases 14-17
    fast-leg-only policy — provisional until Phase 18's both-legs gate"
  - "FEATURE-PARITY.md row 8 and the Extended Fidelity default/named-parameters row updated Partial ->
    Complete (no duplicate row), 'Reading this table' prose corrected, dated 2026-09-03 footer recording
    the full fast-leg gate evidence, all four showcase rebuilds, the regression guard, and every deviation"
  - "Confirmed: DefaultArgumentGroundTruthTest (Phase 11 FIDELITY-01a ABI freeze) has zero Phase-14 commits
    and is byte-identical on disk; DefaultArgumentAcceptanceTest's whole-phase diff reviewed line by line
    with non-decreasing invokeObjectMethod/-Werror/runtimeBacking.skipped counts; Scala3TreePickler.kt
    confirmed untouched across the entire phase"
affects: [15-complex-type-parameter-bounds, 18-milestone-validation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "'Validated (fast leg)' as a distinct traceability-table status value, provisional pending Phase 18's
      both-legs confirmation — first use of the STATE.md Phases-14-17 fast-leg-only policy's own convention"

key-files:
  created:
    - .planning/phases/14-default-argument-values-full/14-05-SUMMARY.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/FEATURE-PARITY.md

key-decisions:
  - "Followed the prompt's explicit fast-leg-only override, not 14-05-PLAN.md's own both-legs text: ran the
    mandatory regression guard, the full gate, and both showcase rebuilds on 3.8.4 ONLY; did not run
    -PscalaTestVersion=3.3.8 anywhere in this plan. Both-legs closure for DEFARG-01/02/03 (plus BOUNDS-01/02,
    GENINFER-02, VALCLASS-01/02) is batched into Phase 18 per the locked 2026-09-03 STATE.md decision."
  - "Ticked DEFARG-01/02/03 traceability rows as 'Validated (fast leg)' (not bare 'Validated'), per the
    prompt's explicit instruction — this means the plan's own literal <verify>/acceptance_criteria grep
    checks for the bare string '| Validated |' do not match these three new rows by design; the checkbox
    flips ([ ] -> [x]) are unconditional and match the plan's literal checks."
  - "Added the plan's own AUTHORIZED secondary-constructor deferred-note sentence (Step 1's conditional
    instruction) to REQUIREMENTS.md's Deferred (v2+) note, since 14-04's SUMMARY does report the
    secondary-constructor half shipped as a located refusal — numstat is 7/7, not 6/6, exactly as the plan's
    own contingency predicted."

patterns-established:
  - "Showcase 3.8.4-only rebuild recipe when Main.scala's own //> using scala directive pins 3.3.8: run
    run.sh's publish steps (Kettle modules + kotlin-lib, version-independent) directly via their own gradle
    tasks, then invoke `scala-cli run Main.scala --scala 3.8.4` directly (bypassing run.sh's own hardcoded
    scala-cli invocation, which would use the file's pinned 3.3.8) — the explicit CLI flag overrides the
    in-file directive."

requirements-completed: [DEFARG-01, DEFARG-02, DEFARG-03]

# Metrics
duration: ~30min
completed: 2026-09-03
---

# Phase 14 Plan 05: Default Argument Values — Closing Summary

**Closed Phase 14 on fast-leg (3.8.4) evidence per the locked Phases-14-17 speedup policy: the mandatory regression guard, the full gate, and all four showcase rebuilds all green on 3.8.4, DEFARG-01/02/03 ticked "Validated (fast leg)" in REQUIREMENTS.md, and FEATURE-PARITY.md's row 8 moved from Partial to Complete with a dated evidence footer — zero production code changed.**

## Performance

- **Duration:** ~30 min
- **Started:** 2026-09-03 (approx 13:00Z)
- **Completed:** 2026-09-03T13:26:30Z
- **Tasks:** 3
- **Files modified:** 2 (`.planning/REQUIREMENTS.md`, `.planning/FEATURE-PARITY.md`)

## Accomplishments

- **Task 1 (mandatory regression guard + criterion-4 evidence, fast leg only):** the ten-test/six-test/six-test
  regression-guard invocation (`DefaultArgumentGroundTruthTest`, `DefaultArgumentAcceptanceTest`,
  `MirrorAcceptanceTest`, `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`, `ArrowOptionAcceptanceTest`;
  `Scala3TreePicklerTest`, `CaseClassGroundTruthTest`, `NestedClassShapeAcceptanceTest`,
  `ArrowShapeGroundTruthTest`; `TastyQueryReadBackTest`) ran green with `--rerun` on `-PscalaTestVersion=3.8.4`.
  All ten guard files (everything except `DefaultArgumentAcceptanceTest`) confirmed byte-identical on disk
  (`git status --porcelain` over all ten paths printed nothing); `DefaultArgumentGroundTruthTest` confirmed to
  have zero Phase-14 commits. `DefaultArgumentAcceptanceTest`'s whole-phase diff (against pre-Phase-14 commit
  `eed70ac`) reviewed line by line: exactly 14-02's planned extension (new `tag` fixture, four new positive
  tests, the non-trailing test renamed from a negative "must NOT compile" assertion to a positive one, KDoc
  updated, unused `assertFalse` import removed) — `invokeObjectMethod`/`-Werror`/`runtimeBacking.skipped`
  counts unchanged at 2/2/3, `must NOT compile` count `0`, `@Test` count `10`. The named criterion-4 evidence
  test (`ConstructorDefaultAcceptanceTest > the emitted TASTY contains no DefaultConstructorMarker and no int
  mask`) identified: a real `TastyInspector`/tasty-query signature read-back over `kettle.sample.Sized`/`Middle`
  asserting neither `DefaultConstructorMarker` nor an over-arity parameter list. All four Phase-14 acceptance
  tests confirmed `runtimeBacking.skipped` counts of 3/5/2/7 (all ≥ 1). `./gradlew build --continue
  -PscalaTestVersion=3.8.4` green (BUILD SUCCESSFUL, 1118 tests across all 6 modules); every Phase-14 test class
  independently re-run with `--rerun` and confirmed green with per-class counts recorded below. This task
  modified zero files (`git status --porcelain | wc -l` = 0 at its end).
- **Task 2 (showcase rebuilds + bookkeeping-discipline confirmation, 3.8.4 consumer leg only):** since
  `Main.scala` in both showcases pins `3.3.8` via its own `//> using scala` directive, the rebuild recipe was:
  run `run.sh`'s own publish steps directly (`./gradlew :kettle-model:...publishAllPublicationsTo...` +
  `kotlin-lib/./gradlew publishIvyPublicationToIvyLocalRepository --rerun`, a genuine kotlinc + real-Kettle-plugin
  rebuild, `backed=34 skipped=0 patched=27` for feature-showcase), then `scala-cli run Main.scala --scala 3.8.4`
  directly (bypassing `run.sh`'s own hardcoded 3.3.8-implicit invocation). All four rebuilds succeeded with
  real, verbatim-recorded program output (see below). `git log` confirmed no prior Phase-14 commit touched
  `.planning/REQUIREMENTS.md` or `.planning/FEATURE-PARITY.md`; pre-tick baseline counts confirmed exactly as
  expected (9 Pending / 15 Validated / 15 ticked). This task modified zero files.
- **Task 3 (tick DEFARG-01/02/03 + FEATURE-PARITY.md):** three checkboxes flipped `[x]`, three traceability
  rows flipped to `Validated (fast leg)` (the prompt's explicit fast-leg-provisional convention, distinct from
  the plan's own literal `Validated` text), plus the plan's own AUTHORIZED secondary-constructor deferred-note
  sentence (7/7 numstat, not the base 6/6, exactly matching the plan's contingency). `FEATURE-PARITY.md` row 8
  rewritten Partial → Complete with the full mechanism, evidence tests, and every scoping limitation named; the
  Extended Fidelity default/named-parameters row updated to match; the "Reading this table" prose corrected in
  both places it named row 8 as Partial, and the "roughly 55%" figure recomputed to "roughly 70%" (21/30
  Complete rows in the pain-points table, a real change since row 8 moved); a dense-prose dated 2026-09-03
  footer appended recording the fast-leg gate evidence, the measured ground truth, the three verdict lines, the
  executed acceptance values, all four showcase rebuilds, the regression guard, and every deviation/deferral.

## Task Commits

1. **Task 1: mandatory regression guard + criterion-4 evidence (fast leg)** — no commit (zero files modified,
   evidence-gathering only)
2. **Task 2: showcase rebuilds + bookkeeping-discipline confirmation (3.8.4 consumer leg)** — no commit (zero
   files modified, evidence-gathering only)
3. **Task 3: tick DEFARG-01/02/03; update FEATURE-PARITY.md** — `2486e65` (docs)

**Plan metadata:** this SUMMARY + STATE + ROADMAP update (separate commit, per the standard workflow).

## Per-leg test-class evidence (fast leg, `-PscalaTestVersion=3.8.4`, all `--rerun`)

| Test class | Module | Tests |
|---|---|---|
| `ConstructorDefaultGroundTruthTest` | kettle-compiler-plugin | 10 |
| `DefaultArgumentAcceptanceTest` | kettle-compiler-plugin | 10 |
| `DefaultArgumentCollisionAcceptanceTest` | kettle-compiler-plugin | 3 |
| `CopyPartialApplicationAcceptanceTest` | kettle-compiler-plugin | 7 |
| `ConstructorDefaultAcceptanceTest` | kettle-compiler-plugin | 7 |
| `DefaultArgumentMappingTest` | kettle-mapper | 6 |
| `DataClassMappingTest` | kettle-mapper | 14 |
| `ConstructorDefaultMappingTest` | kettle-mapper | 6 |
| `AuxConstructorGroundTruthTest` | kettle-tasty-emitter | 6 |
| `DefaultForwarderRuntimeBackingTest` | kettle-tasty-emitter | 4 |
| `CaseClassRuntimeBackingTest` | kettle-tasty-emitter | 15 |
| `RuntimeBackingSpecTest` | kettle-tasty-emitter | 42 |
| `CtorDefaultForwarderRuntimeBackingTest` | kettle-tasty-emitter | 4 |

Full fast-leg gate (`./gradlew build --continue -PscalaTestVersion=3.8.4`): **BUILD SUCCESSFUL**, 1118 tests
across all six modules (`kettle-model` 118, `kettle-mapper` 157, `kettle-tasty-emitter` 391, `kettle-testkit`
35, `kettle-compiler-plugin` 402, `kettle-gradle-plugin` 15), wall time 4s (largely cache-accelerated from the
per-module runs already performed earlier in this same task).

## Showcase rebuild output (3.8.4 consumer leg only)

Both showcases REBUILT (real kotlinc + real Kettle plugin + real scalac, not typechecked). `feature-showcase`
publish step: `Kettle: attributed .../classes/kotlin/main — backed=34 skipped=0 patched=27 created=0
unchanged=6`.

**`feature-showcase` (`scala-cli run Main.scala --scala 3.8.4`)** — Compiled project (Scala 3.8.4, JVM 21);
key output lines: `p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)`, `counter.value = 10 [written from Scala],
counter.increment() = 11, counter.value = 11`, `r.area() = 12, r.resize(newWidth = 10).area() = 50`,
`(v1 + v2).show() = 11,22`, `findEven(4) = 4, findEven(5) = null`, `greetWithLog("Grace") = hello Grace,
logger.seen = greeting Grace`, ending `Done.`.

**`arrow-showcase` (`scala-cli run Main.scala --scala 3.8.4`)** — Compiled project (Scala 3.8.4, JVM 21); key
output lines: `p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)`, `Shape is a Mirror.Sum, case labels =
(Triangle,Rectangle,Circle)`, `parsePositive(42) = Right(42)`, `parsePositive(-7) = Left(negative: -7)`,
`Either.Right(99).swap() = Either.Left(99)`, `lookupGreeting(nope) = None`, the three `Ior` branches
(`Left(no scores provided)`, `Right(5)`, `Both(both scores provided, summing, 7)`), ending `Done.`. The
publish step's pre-existing `Kettle: kettle: ... runtime backing skipped` warnings (Raise DSL / suspend
functions, `arrow/core/raise/*`) are the same pre-existing, documented, out-of-scope skips
`ARROW-COVERAGE-BASELINE.md` already tracks — `git status --porcelain` confirmed that file unmoved throughout.

Neither showcase source was edited (`git status --porcelain examples` printed nothing both before and after).

## REQUIREMENTS.md diff, verified line by line

```
git diff --numstat .planning/REQUIREMENTS.md   ->  7  7  .planning/REQUIREMENTS.md
```

Three checkbox flips (`- [ ]` → `- [x]` for DEFARG-01/02/03), three traceability-row flips (`Pending` →
`Validated (fast leg)`), plus the plan's own AUTHORIZED one-line addition to the "Deferred (v2+)" note
recording the secondary-constructor refusal outcome (14-04's SUMMARY confirmed this branch was taken, so the
numstat is 7/7 rather than the base 6/6, exactly as the plan's own Step 1 contingency predicted). Counts:
`Pending` 9 → 6; ticked (`^- \[x\] \*\*`) 15 → 18; the Coverage block (`v1.1 requirements: 24 total`) unmoved.
No other requirement ID's line was touched — the one substring match against `(BOUNDS|GENINFER|VALCLASS|...
|INNER|...)` in the diff is my own added sentence referencing "INNER-01's Phase 13 precedent" by name (an
authorized citation, not an edit to INNER-01's own row/requirement text).

**Deliberate deviation from the plan's own literal text (per the prompt's explicit override):** the
traceability rows read `Validated (fast leg)`, not bare `Validated` — so the plan's own literal
`grep -c '| Validated |'` check (expecting 15 → 18) does NOT move (stays 15, since these three rows use the
distinct `Validated (fast leg)` string). This is intentional: `.planning/STATE.md`'s "v1.1 Phases 14-17 —
fast-leg-only execution" policy explicitly calls for a provisional `"Validated (fast leg)"` status pending
Phase 18's both-legs confirmation, and the prompt instructed this convention explicitly, overriding the plan
document's own literal (pre-policy) text.

## FEATURE-PARITY.md changes

- **Row 8** (`| 8  | Default argument values | ...`): status cell `🚧 **Partial** (FIDELITY-01)` →
  `✅ **Complete** (FIDELITY-01 finished — DEFARG-01/02/03, new, fast-leg evidence)`; full body rewritten
  naming every mechanism (trailing-suffix unchanged, mask-driven non-trailing interleaving, `GETFIELD`-sourced
  `copy` overloads, `INVOKESPECIAL` constructor delegation), every executed value, every scoping limitation
  (top-level-only for DEFARG-01/03, silent copy-collision resolution, diagnosed DEFARG-02 collision guard,
  secondary-constructor refusal, companion-apply gap), and the named criterion-4 TASTY read-back test.
- **Extended Fidelity "Default/named parameters" row**: updated to Complete, cross-referencing row 8, naming
  the residual deferrals.
- **"Reading this table" prose**: both mentions of row 8 as Partial (the "plus two more" sentence and the
  explicit "Row 8 ... is Partial" sentence) corrected to Complete; the "roughly 55%" figure recomputed to
  "roughly 70%" (21 of 30 pain-points rows now ✅ Complete — a real, disclosed recount, not left stale).
- **No duplicate row added** — `grep -Eq '^\| 31 \|'` fails (exit 1), confirming the existing rows 8/69 were
  updated in place.
- **Dated 2026-09-03 footer** appended (after the Phase 13 footer) recording: the fast-leg-only policy and its
  provisional-tick rationale; the full regression-guard evidence; the exact per-class test counts; the named
  criterion-4 test; all four showcase rebuilds with real output; measured ground truth verbatim from 14-01
  (kotlinc's real `<init>` ABI, the marker FQN, the mask-bit convention, the aux-ctor/ordinary-method DEFDEF
  signature match); the three `14-DEFARG-VERDICT.md` lines; every executed acceptance value from 14-02/03/04;
  confirmation `Scala3TreePickler.kt` was never modified across the whole phase; and the complete
  deviation/deferral list (nested-class scoping for DEFARG-01/03, silent vs. diagnosed collision guards,
  secondary-constructor refusal, companion-apply gap, still-deferred v2+ items).

## Decisions Made

- Followed the prompt's fast-leg-only override throughout — no `-PscalaTestVersion=3.3.8` invocation anywhere
  in this plan's execution, consistent with `.planning/STATE.md`'s locked "v1.1 Phases 14-17" policy.
- Used `Validated (fast leg)` as the traceability-table status text for DEFARG-01/02/03, per the prompt's
  explicit instruction, superseding the plan document's own literal `Validated` text and its corresponding
  automated `<verify>`/`acceptance_criteria` grep checks (documented above as an intentional, directed
  deviation, not an oversight).
- Added the plan's own authorized secondary-constructor deferred-note sentence (numstat 7/7), since 14-04's
  SUMMARY confirms the located-refusal branch was taken.

## Deviations from Plan

### Directed deviations (prompt-authorized, not autonomous Rule 1-4 fixes)

**1. Fast-leg-only execution instead of the plan's own "both legs" text**
- **Found during:** plan read, before Task 1.
- **Issue:** `14-05-PLAN.md`'s own text (predating the 2026-09-03 STATE.md speedup decision) repeatedly
  instructs both-legs (`3.3.8` and `3.8.4`) execution for the regression guard, the full gate, and all four
  showcase rebuilds.
- **Resolution:** followed the prompt's explicit, dated override instead: ran every gate/guard/showcase step on
  `3.8.4` only. Both-legs closure for Phase 14 (plus 15-17) is batched into Phase 18 per the locked policy in
  `.planning/STATE.md`.
- **Verification:** no `-PscalaTestVersion=3.3.8` invocation appears anywhere in this plan's shell history.

**2. `"Validated (fast leg)"` instead of the plan's own literal `"Validated"`**
- **Found during:** Task 3, before editing REQUIREMENTS.md.
- **Issue:** the plan's own `<interfaces>`/`<verify>` blocks specify the traceability rows read exactly
  `Validated`.
- **Resolution:** used `Validated (fast leg)` per the prompt's explicit instruction, matching
  `.planning/STATE.md`'s own documented convention for this exact policy. As a direct consequence, the plan's
  own literal `grep -c '| Validated |'` check (expecting 15 → 18) does not move (stays 15); this is
  intentional and is called out explicitly above rather than silently diverging from the plan's stated
  acceptance criteria.
- **Verification:** `grep -c '| Validated (fast leg) |' .planning/REQUIREMENTS.md` = 3; checkbox flips
  (`^- \[x\] \*\*`) still moved 15 → 18 exactly as the plan specifies.

---

**Total deviations:** 2, both prompt-directed overrides of the plan document's own (pre-policy) literal text,
not autonomous Rule 1-4 fixes and not scope creep — both trace directly to `.planning/STATE.md`'s locked
2026-09-03 "v1.1 Phases 14-17 — fast-leg-only execution" decision.

## Issues Encountered

None beyond the two directed deviations above. All test runs, showcase rebuilds, and file edits succeeded on
the first attempt.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- Phase 14 is closed. `DefaultArgumentGroundTruthTest`, `Scala3TreePicklerTest`'s golden bytes,
  `CaseClassGroundTruthTest`, `NestedClassShapeAcceptanceTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`,
  the three Arrow acceptance tests, and `ARROW-COVERAGE-BASELINE.md` are all confirmed green and unmoved —
  Phase 15 (Complex Type-Parameter Bounds, already fully planned per STATE.md, commit `250c884`) can proceed
  with a clean regression baseline.
- **Carried into Phase 18 (Milestone Validation):** DEFARG-01/02/03's `Validated (fast leg)` status is
  provisional. Phase 18 must re-run the mandatory regression guard, the full gate, and all four showcase
  rebuilds on `-PscalaTestVersion=3.3.8` (in addition to re-confirming 3.8.4) before these can read bare
  `Validated`. Note: `CopyPartialApplicationAcceptanceTest` (DEFARG-01) and `ConstructorDefaultAcceptanceTest`
  + `ConstructorDefaultGroundTruthTest` (DEFARG-03) were already run on BOTH legs as a bonus by 14-03/14-04
  themselves (see their own SUMMARYs) — only `DefaultArgumentAcceptanceTest`/`DefaultArgumentCollisionAcceptanceTest`
  (DEFARG-02) and the full both-legs gate genuinely remain unconfirmed on 3.3.8 for this phase.
- Carried-forward, documented (not regressions) scoping limitations for Phase 18's `VALID-01` and any future
  work: DEFARG-01/03 top-level-classes-only scoping (nested-class partial `copy`/reduced-arity `<init>`
  permanently unavailable until a future phase touches `Scala3TreePickler`'s nested-owner qualification);
  DEFARG-03's companion-apply gap (`Point(1)` vs `new Point(1)`); DEFARG-03's secondary-constructor refusal.

---
*Phase: 14-default-argument-values-full*
*Completed: 2026-09-03*

## Self-Check: PASSED

- `.planning/phases/14-default-argument-values-full/14-05-SUMMARY.md` present on disk.
- Task 3 commit `2486e65` present in `git log`.
- `git diff --numstat .planning/REQUIREMENTS.md` (pre-this-summary-commit) was exactly `7 7`; three DEFARG
  checkboxes `[x]`, three traceability rows `Validated (fast leg)`, Coverage block unmoved, no other
  requirement row touched.
- `.planning/FEATURE-PARITY.md` row 8 and the Extended Fidelity row confirmed Complete, no duplicate row 31,
  dated 2026-09-03 footer present.
- `git status --porcelain -- '*/src/main/*'` and `git status --porcelain examples` both empty throughout —
  zero production code changed, no showcase source edited.
- Fast-leg full gate `./gradlew build --continue -PscalaTestVersion=3.8.4` BUILD SUCCESSFUL, 1118 tests, zero
  failures.
