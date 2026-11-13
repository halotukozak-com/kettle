---
phase: 61-inner-class-of-generic-outer-value-class-in-generic-position
plan: 02
subsystem: testing
tags: [kotlin-ir, kotlinc, generics, inner-class, type-parameter, ground-truth]

# Dependency graph
requires:
  - phase: 61 (INNER-01, prior work)
    provides: InnerClassIrProbeTest's existing fixture family and idiom (KettleCompilation.compile,
      allClasses(modules) flatten helper)
provides:
  - Real-kotlinc-measured verdict on outer/inner type-parameter name shadowing (Open Question 1, now
    resolved from evidence, not inference)
  - Real-kotlinc-measured shape of a member returning the outer's captured type parameter bare
    (ROADMAP SC1's literal wording, previously unexercised by any fixture)
  - Two DECISION lines in a committed evidence file for plan 61-04's promoted-type-parameter
    implementation to read literally
affects: [61-04]

# Tech tracking
tech-stack:
  added: []
  patterns: [Wave-0-before-writer ground-truth measurement (this project's established discipline,
    same idiom as Phase 60's own Wave 0)]

key-files:
  created:
    - .planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-02-inner-02-wave0-ground-truth.txt
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt

key-decisions:
  - "DECISION collision-handling: needs a rename/substitution pass"
  - "DECISION bare-return fixture: GENERIC_OUTER_BARE_RETURN_FIXTURE confirms a member returning the outer's captured type parameter is a pre-existing dangling KTypeRef.typeParameter reference, closed by declaring it in GInner2.typeParameters (the promotion)"

patterns-established: []

requirements-completed: []  # INNER-02 stays Pending — this is a ground-truth measurement plan only, not the implementation plan.

# Metrics
duration: 23min
completed: 2026-09-29
---

# Phase 61 Plan 02: INNER-02 Wave-0 Ground Truth Summary

**Real kotlinc measurement resolves Open Question 1 the opposite way research's default recommendation
assumed: kotlinc genuinely ACCEPTS an inner class's own type parameter shadowing its outer's name, so
61-04's promoted-type-parameter design needs a real rename/substitution pass, not just a defensive
refuse — plus a second fixture confirms the ROADMAP SC1 bare-outer-type-param-return shape is already a
dangling `KTypeRef.typeParameter` reference today, closed purely by the promotion itself.**

## Performance

- **Duration:** 23 min
- **Started:** 2026-09-29T08:30:00Z (approx.)
- **Completed:** 2026-09-29T08:52:34Z
- **Tasks:** 2/2 completed
- **Files modified:** 2 (1 test file, 1 new evidence file)

## Accomplishments
- Measured, against real kotlinc 2.4.0 (not assumed), that `class SOuter<P> { inner class SInner<P> { ... } }`
  compiles successfully — kotlinc's own frontend has no objection to an inner class's own type parameter
  reusing its outer's name.
- Measured `SInner`'s extracted shape today: `typeParameters = [P]` (only its own declared parameter —
  the outer's captured `P` is invisible), `primaryConstructorParams = [outer, extra]`.
- Added `GENERIC_OUTER_BARE_RETURN_FIXTURE` (`GOuter2<P> { inner class GInner2<Q> { fun outerValue(): P = tag } }`)
  — the literal ROADMAP SC1 shape the existing `GENERIC_OUTER_FIXTURE` never exercised (it only
  string-concatenates the outer's type parameter, never returns it bare) — and confirmed
  `outerValue().returnType.isTypeParameterRef == true`, `returnType.simpleName == "P"`, while
  `GInner2.typeParameters` does NOT yet contain `"P"`.
- Wrote `evidence/61-02-inner-02-wave0-ground-truth.txt` with both required `DECISION` lines, quoted
  verbatim below.

## New findings

Real kotlinc **accepts** the outer/inner type-parameter name shadowing source
(`SOuter<P> { inner class SInner<P> { ... } }`) — this is the opposite of what would trigger the
"refuse via require, no rename machinery needed" branch of research's own recommendation. Because
kotlinc genuinely accepts the shadowing source, plan 61-04 must design the promoted-type-parameter
mechanism to detect and resolve a real, reachable name collision (renaming/substituting the promoted
outer type parameter, or an equivalent mechanism), not merely assert it can never happen. This is a
concrete design input for 61-04, not just a boundary confirmation.

## DECISION lines (verbatim, from the evidence file)

```
DECISION collision-handling: needs a rename/substitution pass
```

```
DECISION bare-return fixture: GENERIC_OUTER_BARE_RETURN_FIXTURE confirms a member returning the outer's captured type parameter is a pre-existing dangling KTypeRef.typeParameter reference, closed by declaring it in GInner2.typeParameters (the promotion)
```

## Task Commits

Both tasks landed in a single commit, bundled with a concurrently-executing plan's own commit due to a
git-index race in this shared working tree (see "Deviations from Plan" below) — no task-level commit
boundary exists between Task 1 and Task 2, since Task 1 itself specified no separate commit step (only
Task 2's action block did, covering both this plan's files).

1. **Task 1 + Task 2 (bundled):** `ef921842` (test) — carries this plan's two files
   (`InnerClassIrProbeTest.kt`, `61-02-inner-02-wave0-ground-truth.txt`) byte-identical to what this plan
   authored, alongside plan 61-03's own two files in the same commit. Verified via `git show ef921842:<path> | diff -`
   against the working-tree content for both of this plan's files — exact match, zero drift.

**Plan metadata:** (this commit, `61-02-SUMMARY.md` + `STATE.md`, made after this summary)

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt` — added
  `SHADOWED_TYPE_PARAM_FIXTURE`/`GENERIC_OUTER_BARE_RETURN_FIXTURE` fixtures and two new tests measuring
  real kotlinc + extraction ground truth for both of INNER-02's genuinely unmeasured questions.
- `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-02-inner-02-wave0-ground-truth.txt` —
  new evidence file: date, HEAD sha, both fixtures' real kotlinc/extraction outcomes, two `DECISION` lines.

## Decisions Made
- **DECISION collision-handling: needs a rename/substitution pass** — real kotlinc accepts the shadowing
  source, so the "refuse, no rename machinery" branch of research's recommendation does not apply; 61-04
  must design real collision handling.
- **DECISION bare-return fixture:** the bare-outer-type-param-return gap is a pre-existing dangling
  `KTypeRef.typeParameter` reference, closed purely by the promotion (declaring the outer's captured type
  parameter in the inner class's own `typeParameters`) — no additional mechanism needed for this half.

## Deviations from Plan

### Auto-fixed Issues

None — no Rule 1-3 auto-fixes were needed; both tasks executed as specified.

### Disclosed, not auto-fixed: git-index race with a concurrently-executing plan (61-03)

- **Found during:** Task 2's commit step.
- **Issue:** This plan's own `git add`+`git commit` sequence for its two files raced against plan 61-03
  (executing in parallel in the same shared working tree, per this plan's own explicit constraint). By
  the time this plan's `git commit` ran, 61-03's own concurrent commit had already picked up this plan's
  staged files (both were staged in the shared index at that moment) and committed everything together as
  `ef921842` ("test(61-03): measure generic-interface-override boxing ground truth and detection-scope
  feasibility"). This plan's own subsequent `git commit` then correctly reported "nothing to commit,
  working tree clean".
- **Resolution:** Verified byte-for-byte, via `git show ef921842:<path> | diff - <working-tree-path>`,
  that both of this plan's files are present in `ef921842` completely unmodified from what this plan
  authored — zero content loss, zero cross-plan interference (61-03's own two files are also present,
  disjoint, no overlap). Per this project's own established precedent for this exact class of race
  (documented in multiple prior phases' `STATE.md` closing narratives, e.g. Phase 57/58/60's own
  "disclosed git-index-race finding, not reverted"), this is disclosed here rather than reverted or
  re-committed — reverting would destroy 61-03's own legitimately-landed work, and re-committing is
  impossible (there is nothing left to commit).
- **Verification:** `git show ef921842:kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt | diff - <working-tree-file>` — empty diff. Same for the evidence file. `git show --stat ef921842` confirms zero `src/main` files in the combined commit (only the two test/evidence files this plan owns plus 61-03's own two evidence/test files — no overlap, matching the plan-checker's pre-execution zero-overlap confirmation).
- **Committed in:** `ef921842` (shared with 61-03).

- **A second, identical-shaped race** happened at the SUMMARY-commit step: this plan staged only its own
  `61-02-SUMMARY.md`, but 61-03's own closing commit (`f1713775`, "docs(61-03): close A10 ground-truth
  spike plan with SUMMARY") landed in the shared index moments later and swept this file in alongside
  61-03's own `61-03-SUMMARY.md` — 61-03's own commit message explicitly discloses this from its side too.
  Verified byte-identical via `git show f1713775:.../61-02-SUMMARY.md | diff - <working-tree-file>` —
  empty diff. Disclosed here rather than reverted, same rationale as above.

### Disclosed, not auto-fixed: transient Gradle EOFException from concurrent parallel builds

- **Found during:** Verification re-runs of `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.InnerClassIrProbeTest"`.
- **Issue:** Two consecutive runs printed all 11 tests as `PASSED` (including both new ones) but then the
  Gradle `test` task itself failed with `java.io.EOFException` — a worker-process/configuration-cache
  communication race attributable to the two other wave-1 plans (61-01, 61-03) running their own
  concurrent Gradle builds against the same Gradle daemon pool in this shared working tree. One run also
  hit an unrelated transient `compileTestKotlin` failure in `RuntimeContract.kt` (`Unresolved reference
  'kind'`/`'RefKind'`/etc.) even though that file was unchanged from `HEAD` — consistent with a
  concurrently-running build transiently recompiling the shared `kettle-testkit` module mid-read.
- **Resolution:** Re-ran with `--no-configuration-cache --max-workers=1`, isolating this plan's own build
  from the daemon contention — `BUILD SUCCESSFUL`, all 11 tests green, no compile errors. Not a real code
  problem in any file this plan touched (`RuntimeContract.kt` is untouched, `git diff HEAD` on it is
  empty, and it resolved cleanly once daemon contention was removed).
- **Verification:** `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.InnerClassIrProbeTest" --no-configuration-cache --max-workers=1` → `BUILD SUCCESSFUL`.
- **Committed in:** N/A (no code change — a build-environment observation only).

---

**Total deviations:** 0 auto-fixed; 2 disclosed environmental/concurrency findings (git-index race,
transient Gradle daemon contention), neither requiring or receiving a code change.
**Impact on plan:** None on the plan's own deliverables — both required artifacts (the two new fixtures/
tests, the evidence file with both `DECISION` lines) exist, are committed, and are verified byte-identical
to what this plan authored.

## Issues Encountered
None beyond the two disclosed concurrency findings above, both resolved without code changes.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Both of INNER-02's genuinely unmeasured questions (Open Question 1's collision boundary, ROADMAP SC1's
  literal bare-return shape) now have real, committed ground truth for plan 61-04 to implement against.
- 61-04 has a concrete, non-trivial new design input: the promoted-type-parameter mechanism must handle a
  real, kotlinc-legal name collision between an inner class's own declared type parameter and its outer's
  captured one — not merely a defensive invariant.
- No `src/main` file was touched by this plan (verified via `git show --stat ef921842` — zero `src/main`
  paths in the combined commit).

## Self-Check: PASSED

- FOUND: `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt`
- FOUND: `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/evidence/61-02-inner-02-wave0-ground-truth.txt`
- FOUND: `.planning/phases/61-inner-class-of-generic-outer-value-class-in-generic-position/61-02-SUMMARY.md`
- FOUND: commit `ef921842`

---
*Phase: 61-inner-class-of-generic-outer-value-class-in-generic-position*
*Completed: 2026-09-29*
