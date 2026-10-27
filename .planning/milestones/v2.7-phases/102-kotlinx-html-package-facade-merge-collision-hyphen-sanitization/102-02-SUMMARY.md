---
phase: 102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization
plan: 02
subsystem: compiler
tags: [kotlin, scala3, tasty, mapper, kotlinx-html, arrow, toplevel-merge]

requires:
  - phase: 102-01
    provides: hyphen-sanitized facade base names (KFileDecl.facadeBaseName), independent/disjoint from this plan
provides:
  - "mergeCrossFileToplevelCollisions: a mapper-level pass that co-locates every overload of a toplevel name declared by several files of one package into one $package facade, before relocateCompanionNamedFactories runs"
  - "RED-first CrossFileToplevelMergeTest (10 tests) pinning the merge contract at the KModule -> MappedModule level"
  - "measured evidence that the fix also resolves Arrow's real arrow-core atomic-wrapper cross-file toplevel collision (same bug class as HTMLDSL-01), not just a kotlinx-html-specific patch"
affects: [102-03, 102-04]

tech-stack:
  added: []
  patterns:
    - "Cross-file facade consolidation: group $package facade units by packageName, pick the contributing facade whose simpleName sorts first as host, move every colliding name's defs there with jvmOwnerInternalName backfilled from their true origin facade before the move, drop a facade left fully empty"

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "Host selection is the contributing facade whose Scala3ObjectDef.simpleName sorts first under String.compareTo, matching the plan's own deterministic rule (reuses an existing facade/backing class rather than inventing a new one)"
  - "jvmOwnerInternalName is backfilled (ifEmpty) for EVERY contributing def of a colliding name, including the host's own pre-existing members, not only the ones physically moved -- confirmed necessary because RuntimeBackingSpec's empty-owner fallback reads the OWNING object's jvmFacadeInternalName, and literal field equality (not fallback) is what the contract test and future refactors should be able to rely on"
  - "A name colliding between a top-level property and a top-level function across files moves nothing (Scala cannot hold both a val and a def of one name in one object); only the non-first ordered contributor is reported, one diagnostic per such name"
  - "Duplicate guard on the host runs per non-host contributor in file order, only ever dropping a MOVED def whose erased signature already matches something in 'seen' -- the host's own pre-existing members are never themselves dropped by this guard"
  - "ArrowModuleCompileSmokeTest's 'arrow coverage does not regress' failure (committed baseline 34, ratchet-checked with >=, actual pre-fix count measured at 35, post-fix 33) is a stale-baseline pin on the OLD, buggy per-file facade count, not a behaviour loss -- confirmed by base-commit reproduction in a detached worktree and by naming the exact two Arrow TASTY units (arrow/atomic/AtomicBoolean\\$package.tasty, arrow/atomic/AtomicInt\\$package.tasty) that this fix correctly consolidated into arrow/atomic/Atomic\\$package.tasty; left unfixed per Task 3's own instruction (ARROW-COVERAGE-BASELINE.md is owned by another plan, not in this plan's files_modified)"

requirements-completed: []

duration: 55min
completed: 2026-10-23
---

# Phase 102 Plan 02: Cross-File Toplevel Name Co-location Summary

**New `mergeCrossFileToplevelCollisions` mapper pass consolidates every overload of a toplevel name declared by multiple files of one Kotlin package into a single `$package` facade before TASTY emission, fixing the Scala 3 "Toplevel definition ... defined in ... and also in ..." collision for HTMLDSL-01 and, as measured, for a real pre-existing Arrow collision too.**

## Performance

- **Duration:** ~55 min
- **Started:** 2026-10-23T21:55:00Z (approx.)
- **Completed:** 2026-10-23T22:52:40Z
- **Tasks:** 3 (2 committed, 1 evidence-only)
- **Files modified:** 2 (1 new test file, 1 production file)

## Accomplishments

- Added a 10-test RED-first contract file (`CrossFileToplevelMergeTest.kt`) pinning the cross-file merge
  contract at the `KModule -> MappedModule` level, confirmed measured-RED (7 failures, the 3 predicted
  controls green) against the unmodified mapper.
- Implemented `mergeCrossFileToplevelCollisions`, wired as `relocateCompanionNamedFactories(mergeCrossFileToplevelCollisions(perFile))`
  in `mapModule`. All 10 contract tests pass with zero test edits; the whole `kettle-mapper` module is
  415/415 green.
- Ran a downstream regression sweep across `kettle-tasty-emitter` (748/748 green), `kettle-compiler-plugin`
  (661 tests, 1 pre-existing-baseline failure, attributed below, not a regression), and `kettle-consumer`
  (44/44 green), using detached worktrees to avoid the main tree's unrelated dirty-file noise.
- Measured that this fix also resolves a real, previously-undiagnosed cross-file toplevel collision inside
  Arrow's vendored `arrow.atomic` module (two now-redundant `$package` facades dropped, their members
  co-located into `Atomic$package`), independent evidence that the mechanism generalizes beyond kotlinx-html.

## Task Commits

1. **Task 1: RED contract tests for the cross-file toplevel merge pass** - `798804ff` (test)
2. **Task 2: Implement mergeCrossFileToplevelCollisions and wire it into mapModule** - `893546d9` (fix)
3. **Task 3: Downstream module regression sweep** - no commit (evidence-only; no fix was needed in
   `KotlinToScala3Mapper.kt`)

**Plan metadata:** this commit (docs: complete plan)

## Files Created/Modified

- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` - 10 RED-first contract
  tests for the merge pass (extension-receiver overload co-location, JVM-owner backfill, non-colliding
  members staying put, empty-facade drop, package isolation, default-argument-overload co-migration, erased
  duplicate collision, property/function collision, single-file control, companion-apply-ordering control)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - new private
  `mergeCrossFileToplevelCollisions` function (143 lines) plus the one-line `mapModule` wiring change

## Decisions Made

- **Host selection, owner backfill, duplicate guard, property/function split**: implemented exactly as
  specified in the plan's own "Design decisions" section (host = facade with the lexicographically-smallest
  `Scala3ObjectDef.simpleName`; backfill `jvmOwnerInternalName` from each def's own origin facade before any
  move; drop a duplicate-erasure moved def with a located `MEMBER_NAME_COLLISION`; a property/function name
  clash moves nothing and is reported against the non-host side).
- **Owner backfill scope widened to the host's own pre-existing members, not only moved ones** — see
  key-decisions above. This was necessary to satisfy Test 2's literal field-equality assertion
  (`consumerOverload.jvmOwnerInternalName == "kettle/sample/GenericKt"`) for the member that never moves
  (host == origin for that overload); the plan's algorithm text described backfill only for non-host
  (moved) defs, but relying purely on `RuntimeBackingSpec`'s empty-owner fallback for the host's own members
  would have left the field itself empty, which the contract test (written by this same execution) checks
  directly rather than through the fallback. This is a strictly-safer no-op for any def that already had a
  real owner, and a correctness improvement (not merely a test-satisfying hack) for any def that didn't.
- **Arrow ratchet-test failure left unfixed, disclosed instead**: see key-decisions above and Deviations
  below.

## Deviations from Plan

### Disclosed, unfixed finding (not a Rule 1-3 auto-fix; explicitly out of this plan's files_modified scope)

**1. `ArrowModuleCompileSmokeTest > arrow coverage does not regress()` fails at HEAD on a stale baseline pin, not a behaviour loss**

- **Found during:** Task 3 (downstream regression sweep)
- **Symptom:** `org.opentest4j.AssertionFailedError: emitted-TASTY count REGRESSED: baseline was 34, now 33`
  in `kettle-compiler-plugin`'s `ArrowModuleCompileSmokeTest.kt:129` (the whole-vendored-Arrow-module ratchet
  test, `assertTrue(emittedTastyCount >= baseline.emittedTastyCount)`).
- **Base-commit reproduction** (detached worktree at `b21a3dde`, this plan's base): the same test method
  PASSES (`BUILD SUCCESSFUL`); a throwaway diagnostic test (never committed, deleted from the worktree
  before removal) measured the actual real pre-fix count at **35** `.tasty` files (not 34 — the committed
  baseline doc was already stale by one file for an unrelated, pre-existing reason; the ratchet's `>=` check
  tolerated it silently). The same diagnostic at this plan's HEAD (`893546d9`) measured **33**.
- **Root cause, confirmed by diffing the sorted `.tasty` file list between base and HEAD**: exactly two
  files disappear and nothing new appears — `arrow/atomic/AtomicBoolean$package.tasty` and
  `arrow/atomic/AtomicInt$package.tasty`. Both facades declared a toplevel name that also collides with a
  member of `arrow/atomic/Atomic$package.tasty` (the facade whose name sorts first, `Atomic$package` <
  `AtomicBoolean$package` < `AtomicInt$package`) — exactly the same bug class HTMLDSL-01 targets, previously
  disclosed as an unfixable "Scala 3 package-merge limit" (see the `kettle-toplevel-name-collisions` skill,
  which still names Arrow's `Either`/`Result` `flatMap` as the example instance; this phase's fix is now
  measured to ALSO resolve this independent instance in `arrow.atomic`, not only the kotlinx-html case
  the phase was scoped around). No declarations were lost — the same members that used to split across two
  facades (and silently collide at dotty's unpickling stage) are now co-located into one, which is exactly
  the intended, measured consequence of this plan's fix, generalized.
- **Why left unfixed here**: `ARROW-COVERAGE-BASELINE.md` is not in this plan's `files_modified` list, is
  owned by a different phase/plan, and Task 3's own instructions are explicit: "if the failing test pins the
  old per-file facade location of a cross-file name (a brittle pin, not a behaviour loss), STOP and report it
  with the measured new location rather than editing a test owned by another plan." This finding matches that
  condition exactly, so no file outside this plan's scope was touched.
- **Consequence for the `kettle-toplevel-name-collisions` skill**: its claim that this class of collision is
  an unfixable "Scala 3 package-merge limit" is now measurably stale for at least this case (the
  `arrow.atomic` module) and likely stale in general, since the fix is general-purpose, not kotlinx-html-
  specific. Per this plan's own instructions, the skill file itself was **not** edited by this execution —
  flagging it here for whoever next updates project skills (likely phase 102-04, the closing plan, or a
  later skill-maintenance pass).
- **Files not modified:** `ARROW-COVERAGE-BASELINE.md`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowModuleCompileSmokeTest.kt`, `.claude/skills/kettle-toplevel-name-collisions/SKILL.md`.

---

**Total deviations:** 1 disclosed finding (measured, left unfixed by deliberate scope boundary; not a
Rule 1-3 auto-fix and not an architectural Rule 4 question — a downstream test's own stale ratchet baseline).
**Impact on plan:** None on this plan's own scope. A real, positive side effect of the fix was measured and
disclosed for a future plan/skill-maintenance pass to act on; nothing in this plan's own files_modified was
widened.

## Downstream Regression Sweep (Task 3)

All three modules run from a clean detached worktree (`893546d9`, this plan's HEAD) to avoid unrelated,
pre-existing dirty-tree noise in the main working tree (see Issues Encountered).

| Module | Tests | Failures | Errors | Skipped | Timestamp (UTC) |
|---|---|---|---|---|---|
| kettle-tasty-emitter | 748 | 0 | 0 | 0 | 2026-10-23T22:32:54Z |
| kettle-compiler-plugin | 661 | 1 | 0 | 0 | 2026-10-23T22:46:40Z (log mtime; `BUILD FAILED in 13m 40s`) |
| kettle-consumer | 44 | 0 | 0 | 0 | 2026-10-23T22:48:23Z |

The single `kettle-compiler-plugin` failure (`ArrowModuleCompileSmokeTest > arrow coverage does not
regress()`) is attributed above: reproduces as PASS on this plan's base commit (`b21a3dde`), fails only at
HEAD, and the stack/assertion is exactly a `$package`-unit-count ratchet — matching the "regression from the
merge, but a brittle pin not a behaviour loss" category Task 3's own instructions name explicitly. No other
failure appeared in any of the three modules.

`git worktree list` confirms no leftover `p102-02-base`/`p102-02-head` worktree (both removed after the
sweep). `git diff --stat b21a3dde..HEAD -- '*/src/main/*'` lists only
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`.

## Issues Encountered

- The main working tree has pre-existing, unrelated, uncommitted edits to
  `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt` (named in this plan's own
  `<important_context>` as out-of-scope formatting noise) that strip `data class`'s synthesized
  `equals`/`hashCode`/`componentN` from `TastySection`/`TastyFileLayout`. Running `:kettle-tasty-emitter:test`
  directly in the main tree fails to even COMPILE (`Destructuring of type 'TastySection' requires operator
  function 'component1()'`) because of this dirty file, unrelated to this plan's change. Worked around by
  running the entire Task 3 sweep from a clean detached worktree at this plan's own HEAD commit instead of
  the dirty main tree, which uses the committed (non-dirty) `TastyDump.kt` and compiles/runs normally. The
  main tree's dirty file was never touched, staged, or committed by this plan.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- HTMLDSL-01's model-level fix is complete and proven at the mapper level (10/10 contract tests, zero
  regressions in the three downstream modules checked). `REQUIREMENTS.md` deliberately left untouched —
  HTMLDSL-01 stays Pending; 102-03 proves it against the real `kotlinx-html-jvm:0.12.0` jar end-to-end, and
  102-04 (closing) ticks it.
- 102-03 should additionally sweep `kettle-testkit`'s own Arrow/kotlinx-datetime consumer-proof suites (not
  run by this plan, since they live outside the three modules Task 3 names) and should be aware that the
  `arrow.atomic` consolidation measured here is now part of the baseline it will be comparing against.
- The `ArrowModuleCompileSmokeTest` baseline-pin finding above is flagged for 102-04 (closing plan) or a
  later skill-maintenance pass: `ARROW-COVERAGE-BASELINE.md` needs a deliberate update (34 -> the correct
  real post-fix count) once the full picture of this phase's changes is known, and the
  `kettle-toplevel-name-collisions` skill's "unfixable" framing needs revisiting.

## Self-Check: PASSED

- Commit `798804ff` resolves in `git log` (confirmed via `git cat-file -e`).
- Commit `893546d9` resolves in `git log` (confirmed via `git cat-file -e`).
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` exists.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` exists.
- `git diff --stat b21a3dde..HEAD -- '*/src/main/*'` lists only `KotlinToScala3Mapper.kt` (re-checked this session).
- Downstream sweep test counts in the table above are taken directly from this session's own JUnit XML sums
  and build log tails, not recalled from memory.

---
*Phase: 102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization*
*Completed: 2026-10-23*
