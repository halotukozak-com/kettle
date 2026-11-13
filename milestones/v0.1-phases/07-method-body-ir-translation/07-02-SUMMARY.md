---
phase: 07-method-body-ir-translation
plan: 02
subsystem: docs
tags: [kdoc, requirements-bookkeeping, tasty, method-body, sealed-hierarchy]

# Dependency graph
requires:
  - phase: 07-method-body-ir-translation
    provides: "07-01's MethodBodyAcceptanceTest (BODY-01) and WhenOverSealedAcceptanceTest (BODY-02), the real-pipeline evidence this plan's KDoc correction and requirement closure rest on"
provides:
  - "Corrected Scala3DefDef KDoc stating the measured body-less-DEFDEF finding, replacing the stale 'Bodies arrive in Phase 7' promise"
  - "BODY-01/BODY-02 marked [x] Complete in REQUIREMENTS.md, closing Phase 7's requirement set"
  - "07-VALIDATION.md's Per-Task Verification Map and Wave 0 checkboxes flipped green"
  - "Carried-forward Phase 8 risk: Ext$package$/module-facade MODULE$ NoSuchFieldError, explicitly not fixed here"
affects: [phase-08-arrow-validation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Multi-plan requirement closure discipline: run the full five-module gate on both matrix legs plus checkModelPurity FIRST, only then flip requirement checkboxes — mirrors Phase 4/5/6's closing plans (04-13, 05-06, 06-06)"

key-files:
  created: []
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - .planning/REQUIREMENTS.md
    - .planning/phases/07-method-body-ir-translation/07-VALIDATION.md

key-decisions:
  - "No body field was added to Scala3DefDef and no expression/statement IR translator was built anywhere -- the measured finding (a body-less DEFDEF already satisfies BODY-01/BODY-02) closes both requirements purely via documentation correction and requirements bookkeeping."
  - "Also corrected a third, unplanned stale line in 07-VALIDATION.md (the 'Status:' legend line above the Per-Task Verification Map, which still read 'all rows pending, no tasks executed yet') for internal consistency with the now-green rows directly below it -- same spirit as the plan's other two 07-VALIDATION.md edits, not a scope expansion."

requirements-completed: [BODY-01, BODY-02]

# Metrics
duration: 15min
completed: 2026-08-27
---

# Phase 7 Plan 2: Method-Body Documentation Correction and Requirements Closure Summary

**Corrected `Scala3DefDef`'s stale "Bodies arrive in Phase 7" KDoc promise to the measured finding that a body-less `DEFDEF` already satisfies BODY-01/BODY-02, then closed both requirements after a green two-leg five-module gate plus `checkModelPurity` -- zero production behavior changed, zero body translator built.**

## Performance

- **Duration:** 15 min
- **Started:** 2026-08-27T10:34:00Z (approx)
- **Completed:** 2026-08-27T10:49:31Z
- **Tasks:** 2 completed
- **Files modified:** 3

## Accomplishments

- `Scala3DefDef`'s KDoc no longer promises a body field or a body translator arriving in Phase 7. It now
  states the MEASURED finding: a body-less `DEFDEF` already satisfies BODY-01/BODY-02 in full for ordinary
  instance/companion methods, naming `MethodBodyAcceptanceTest` and `WhenOverSealedAcceptanceTest` as the
  permanent pins and explaining WHY it holds (TASTY drives caller typechecking; the JVM resolves calls
  against kotlinc's own real bytecode at runtime; match exhaustiveness is a property of the SEALED/`@Child`
  type declaration, not the producing method's body).
- The KDoc also records the two measured boundary conditions: `inline` members (FUTURE-01, re-typechecked
  at the call site) and Kettle's own synthesized module/facade stubs (`Ext$package$` `MODULE$` runtime gap).
- The diff to `Scala3Tree.kt` is comment lines only -- verified by `git diff -U0 | grep -vE "^[+-] \*"`
  returning 0 changed non-comment lines. No `body` field was added; `grep -c "val body"` returns 0.
- The full five-module downstream gate (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-compiler-plugin`, `kettle-gradle-plugin`) ran green on BOTH matrix legs (`-PscalaTestVersion=3.3.8`
  and `=3.8.4`), plus `kettle-model:checkModelPurity`, BEFORE any requirement checkbox moved.
- `BODY-01`/`BODY-02` are now `[x]` Complete in `.planning/REQUIREMENTS.md`'s requirement list and
  traceability table; no other requirement (including Phase 8's ARROW-01/02/03) was touched.
- `.planning/phases/07-method-body-ir-translation/07-VALIDATION.md` had its Per-Task Verification Map rows
  flipped from `❌ W0` to `✅`, both Wave 0 checkboxes ticked, `wave_0_complete` set `true`, and the stale
  closing `**Note:**` paragraph replaced.

## Task Commits

Each task was committed atomically:

1. **Task 1: Correct Scala3DefDef's stale "bodies arrive in Phase 7" KDoc to the measured finding** -
   `5d0c1bf` (docs)
2. **Task 2: Full two-leg downstream gate, then mark BODY-01/BODY-02 Complete and update
   07-VALIDATION.md** - `750afe5` (docs)

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - `Scala3DefDef`'s KDoc replaced:
  the stale two-line "Bodies arrive in Phase 7 (BODY-01)" promise is now a multi-paragraph block stating the
  measured finding, its rationale, and both boundary conditions (`inline`, `Ext$package$` `MODULE$` gap).
  Comment-only diff; no data-class parameter changed.
- `.planning/REQUIREMENTS.md` - `BODY-01`/`BODY-02` checkboxes flipped `[ ]` -> `[x]`; traceability table
  rows flipped `Pending` -> `Complete`; footer line updated to record 07-02 as the closing plan.
- `.planning/phases/07-method-body-ir-translation/07-VALIDATION.md` - Per-Task Verification Map `File
  Exists` cells for BODY-01/BODY-02 now name the landed 07-01 acceptance test files; both Wave 0 checkboxes
  and the "Framework install: none" line ticked; `wave_0_complete: false` -> `true`; closing `**Note:**`
  and the `**Status:**` legend line above the map both updated to state both rows are green.

## Exact Gate Commands Run (both matrix legs, in order)

```
./gradlew :kettle-model:test :kettle-model:checkModelPurity -PscalaTestVersion=3.3.8   # Task 1 verify, BUILD SUCCESSFUL
./gradlew :kettle-mapper:test :kettle-tasty-emitter:test -PscalaTestVersion=3.3.8       # Task 1 verify, BUILD SUCCESSFUL

./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test \
  :kettle-compiler-plugin:test :kettle-gradle-plugin:test -PscalaTestVersion=3.3.8      # Task 2, leg 1, BUILD SUCCESSFUL (3m 20s)
./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test \
  :kettle-compiler-plugin:test :kettle-gradle-plugin:test -PscalaTestVersion=3.8.4      # Task 2, leg 2, BUILD SUCCESSFUL (3m 6s)
./gradlew :kettle-model:checkModelPurity                                                # Task 2, BUILD SUCCESSFUL
```

All commands exited 0 on the first attempt; no fix-and-rerun cycle was needed. `MethodBodyAcceptanceTest`
(5 tests) and `WhenOverSealedAcceptanceTest` (6 tests) both appeared PASSED in the `:kettle-compiler-plugin:test`
output on both legs, alongside the whole existing suite (every prior acceptance test class, unaffected).

## Requirements Bookkeeping Order

Confirmed gate-first, checkboxes-second, per this plan's own explicit instruction and the STATE.md-recorded
recurring bug (an executor ticking a multi-plan requirement before every plan in the group has landed):

1. All three gate commands (both legs + `checkModelPurity`) ran and exited 0.
2. Only then were `.planning/REQUIREMENTS.md`'s BODY-01/BODY-02 checkbox and traceability edits made.
3. Post-edit greps confirmed: `BODY-01`/`BODY-02` both `[x]` (0 remaining `[ ]`), both traceability rows
   `Complete` (0 remaining `Pending`), and Phase 8's three `ARROW-0[123]` requirements still `[ ]` Pending
   (untouched) -- all exactly as the plan's acceptance criteria specify.

## Carried-Forward Phase 8 Risk

Kettle's synthesized `Ext$package$`/`$package$` and object module classes are empty stubs
(`KettleClassFileWriter.emptyClass()`). A top-level or extension function called from Scala 3 through one of
these facades typechecks correctly (TASTY is sound) but throws `NoSuchFieldError: ... MODULE$` at runtime --
a pre-existing module-facade runtime-backing gap (07-RESEARCH.md Pitfall 1), distinct from method-body
translation. This phase deliberately did NOT fix it: Arrow's surface (Phase 8) is extension-function-heavy,
so Phase 8 planning must budget time to either fix this gap or scope around it before claiming ARROW-01/02
coverage of extension-function-heavy Arrow APIs.

## Decisions Made

- No body field was added to `Scala3DefDef` and no expression/statement IR translator was built anywhere.
  BODY-01/BODY-02 close purely via documentation correction plus requirements bookkeeping, resting entirely
  on 07-01's already-landed real-pipeline acceptance evidence.
- One unplanned-but-in-spirit correction: the "Status:" legend line directly above 07-VALIDATION.md's
  Per-Task Verification Map still read "all rows ⬜ pending, no tasks executed yet" after the plan's three
  specified edits landed, which would have directly contradicted the now-green rows two lines below it.
  Updated for internal consistency (Rule 1 - Bug: a directly self-contradictory statement in a just-edited
  section). No requirement or acceptance-criteria text was touched by this correction.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Stale "Status:" legend line in 07-VALIDATION.md contradicted the just-corrected table rows**
- **Found during:** Task 2 (07-VALIDATION.md edits)
- **Issue:** The plan's three specified 07-VALIDATION.md edits (map rows, Wave 0 checkboxes, frontmatter +
  closing Note) left one line untouched: `*Status: ... — all rows ⬜ pending, no tasks executed yet*`,
  positioned directly above the Per-Task Verification Map this task just flipped to `✅`. Left as-is, the
  file would self-contradict two lines apart.
- **Fix:** Updated the line to `*Status: ... — both rows ✅ green on both matrix legs as of 07-02*`.
- **Files modified:** `.planning/phases/07-method-body-ir-translation/07-VALIDATION.md`
- **Verification:** Manual re-read of the file section; no acceptance-criteria grep target this line, so no
  automated check was affected either way.
- **Committed in:** `750afe5` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 bug). **Impact on plan:** Purely a documentation-consistency fix
adjacent to Task 2's own specified edits in the same file; no requirement, checkbox, or production code was
affected beyond what the plan already specified.

## Issues Encountered

None. All acceptance criteria for both tasks were verified via `grep`/`git diff` before moving on; all
gate commands passed on the first attempt.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 7 (Method-Body IR Translation) is now fully complete: 07-01 and 07-02, 2/2 plans. Both `BODY-01` and
  `BODY-02` are `[x]` Complete in `.planning/REQUIREMENTS.md`, matching traceability rows, with all other
  requirements (including Phase 8's three ARROW requirements) untouched.
- `git diff --stat` across both this plan's commits shows exactly three files changed:
  `Scala3Tree.kt` (comment-only), `REQUIREMENTS.md`, `07-VALIDATION.md` -- matching the plan's own
  `files_modified` frontmatter list exactly.
- Phase 8 (Arrow Real-World Validation) planning must explicitly budget for the carried-forward
  `Ext$package$`/module-facade `MODULE$` `NoSuchFieldError` runtime gap (07-RESEARCH.md Pitfall 1), since
  Arrow's surface is extension-function-heavy and this gap was deliberately left unfixed by Phase 7.
- No blockers or concerns beyond the above carried-forward risk, which is explicitly Phase 8's to plan
  around, not Phase 7's to fix.

---
*Phase: 07-method-body-ir-translation*
*Completed: 2026-08-27*
