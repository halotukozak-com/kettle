---
phase: 87-default-argument-arbitrary-subset-omission
plan: 01
subsystem: mapper
tags: [default-arguments, overload-enumeration, kotlin-to-scala3-mapping, kettle-mapper]

# Dependency graph
requires: []
provides:
  - "KotlinToScala3Mapper enumerates one Scala3DefDef sibling per non-empty subset of the non-trailing
    defaulted parameters, for both the function/method path and the primary-constructor path, each subset
    optionally combined with a trailing-suffix drop"
  - "MAX_DEFAULT_SUBSET_CANDIDATES = 64 shared budget constant with a silent fallback to today's
    trailing-suffix-plus-single-drop set when (2^D - 1) * (K + 1) exceeds it"
  - "directBridgeParamIndices reindex generalized to an arbitrary dropped-index set"
  - "Corrected the two now-false 'needs real Scala default-getters ... deferred v2+' KDoc/comment blocks
    at both enumeration sites"
affects: [87-02-default-argument-arbitrary-subset-omission, 87-03-default-argument-arbitrary-subset-omission]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Shared power-set-with-suffix-union enumeration helper (defaultOverloadDroppedIndexSets) used by both
      the function/method and primary-constructor sites, parameterized on index sets so each site still
      reads from its own param source and builds its own Scala3DefDef shape"
    - "Budget check as a named constant with a silent same-shape fallback, never a diagnostic, so a
      pathological signature never gains new overloads or new warnings"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ConstructorDefaultMappingTest.kt

key-decisions:
  - "Followed the plan's planner decisions 1-5 as written: combine non-trailing subsets with trailing
    suffixes, MAX_DEFAULT_SUBSET_CANDIDATES = 64 shared cap, shipped-siblings-first ordering (singles
    ascending index, then followers by dropped-count then mask ascending), directBridgeParamIndices
    generalized to a dropped-index set (never cleared), and the constructor/function loops stay two
    mirrored blocks sharing only the budget constant and the pure index-set enumeration helper."
  - "Two pre-existing same-typed collision tripwire tests (DefaultArgumentMappingTest's `clash` and
    ConstructorDefaultMappingTest's `Clash`) were measured to require an update, not left unchanged as
    Task 1's own behavior text predicted. Both have D=1 non-trailing defaults combined with K=1 trailing
    default; the new subset enumeration's single-non-trailing-plus-suffix combo (dropping both b and d
    together) erases distinctly from every already-shipped sibling, so it is a real, correct new survivor,
    not a regression. Disclosed below as a measured stale-pin fix, matching Task 3's own explicit guidance
    for exactly this D>=1-plus-K>=1 shape."

patterns-established:
  - "A single shared enumeration helper (pure int-set in, int-set out) used by two structurally parallel
    but intentionally unmerged call sites, so the budget/ordering policy lives in exactly one place without
    forcing the two Scala3DefDef-building sites together."

requirements-completed: []

# Metrics
duration: 13min
completed: 2026-10-17
---

# Phase 87 Plan 01: Function and Constructor Default-Subset Enumeration Summary

**Generalized KotlinToScala3Mapper's two default-argument overload-enumeration loops (function/method and
primary-constructor) from "trailing suffixes + one non-trailing index" to "trailing suffixes + every
non-empty subset of the non-trailing defaults, optionally combined with a trailing-suffix drop," under a
shared 64-candidate budget with a silent same-shape fallback — mapper-level only, zero runtime-backing
changes.**

## Performance

- **Duration:** 13 min
- **Started:** 2026-10-17T00:33:24Z
- **Completed:** 2026-10-17T00:46:47Z
- **Tasks:** 3
- **Files modified:** 3 (1 production, 2 test)

## Phase-base commit

`100ab3c133faf04db64060db56aeae0ddea46e8f` (HEAD immediately before Task 1's commit — `docs(86): add phase
verification`).

## Accomplishments

- Both mapper-level overload-enumeration sites (the function/method `forwarders` loop and the
  primary-constructor `ctorOverloads` loop) now generate one `Scala3DefDef` sibling per non-empty subset of
  the non-trailing defaulted parameters, each optionally unioned with a trailing-suffix drop, instead of
  just a single non-trailing index at a time.
- Added a shared, pure `defaultOverloadDroppedIndexSets(nonTrailingDefaulted, suffixes)` helper (returns
  dropped-index sets, not `Scala3DefDef`s) reused by both sites, so the budget/ordering policy lives in one
  place while each site keeps building its own concrete def shape.
- Added `MAX_DEFAULT_SUBSET_CANDIDATES = 64` as a private companion-object constant; over budget, both
  sites fall back to exactly today's singles-only set, silently (confirmed: no new diagnostic, no new
  overload for the "wide" over-budget fixture).
- Generalized the `directBridgeParamIndices` reindex from a single dropped index to an arbitrary dropped
  SET (`filter { it !in dropped }.map { i -> i - dropped.count { it < i } }`), measured against a
  `kotlin.Result`-direct-position parameter whose bridge index correctly shifts under a multi-drop sibling.
- Corrected the two now-measured-false "needs real Scala default-getters (HASDEFAULT + DEFAULTGETTER) ...
  deferred v2+" KDoc/inline-comment blocks at both enumeration sites (`KFunctionDecl.map`'s KDoc and its
  forwarders-block inline comment; the constructor block's own comment).
- Did NOT touch `CaseClassSynthesis.copyOverloads`, `CaseClassRuntimeBacking.kt`, `kettle-tasty-emitter/src/main/`,
  `kettle-model/`, or `resolveDefaultOverloadCollisions`'s body — confirmed by diff-stat scope checks below.

## Task Commits

1. **Task 1: RED — pin the subset enumeration contract (function and constructor paths)** - `2a85e82a` (test)
2. **Task 2: GREEN — subset enumeration in the function/method path; corrected KDoc/comments** - `ecee5f7f` (feat)
3. **Task 3: GREEN — identical subset enumeration for primary constructors; full mapper module zero-regression** - `cde81a0d` (feat)

_No separate refactor commit was needed; Task 2 and Task 3 each include one necessary test-file edit beyond
production code (see Deviations)._

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `MAX_DEFAULT_SUBSET_CANDIDATES`
  constant; `defaultOverloadDroppedIndexSets` shared helper; both enumeration loops replaced; two corrected
  KDoc/comment blocks.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt` — updated the pre-existing
  `two non-trailing defaults...` case (renamed), added `three non-trailing defaults...`, `a non-trailing
  default combines with every trailing-suffix drop`, `a multi-drop sibling keeps its kotlin Result bridge
  index...`, `a new subset overload colliding with a declared overload is refused...`, `a signature over
  the subset budget...`, and `a signature exactly at the subset budget...`; updated the pre-existing `clash`
  collision test's expected survivor list (stale pin — see Deviations); renamed the first test to drop the
  `pre-DEFARG-02` ID (body unchanged); updated the class KDoc.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ConstructorDefaultMappingTest.kt` — added `two
  non-trailing defaulted constructor parameters produce every non-empty subset` and `a non-trailing
  constructor default combines with a trailing-suffix drop`; updated the pre-existing `Clash` collision
  test's expected survivor list (stale pin — see Deviations).

## Decisions Made

Implemented the plan's planner decisions 1-5 exactly as specified:

1. **Combine with trailing suffixes:** the candidate set is `{S ∪ T : S non-empty subset of non-trailing
   defaulted indices, T empty or a trailing suffix}`. Measured via the `mixed` test (K=2, D=1) and the
   `Tail` constructor test (K=1, D=1): both combo shapes (single-non-trailing-plus-suffix,
   multi-non-trailing-plus-suffix) produce the exact predicted mask/param lists.
2. **Candidate budget:** `MAX_DEFAULT_SUBSET_CANDIDATES = 64`, checked as `(2^D - 1) * suffixes.size`. The
   `wide` fixture (D=6, K=1, product 126) measured exactly 8 defs (full + 1 suffix + 6 singles, no new
   diagnostic); the `atBudget` fixture (D=6, K=0, product 63) measured exactly 64 defs with 63 distinct
   masks.
3. **Ordering:** full-arity def, then trailing suffixes (unchanged), then singles (T empty, ascending
   index — unchanged), then followers sorted by dropped-count ascending then mask ascending. Measured
   exactly matching the plan's hand-computed mask sequences for every new test (`three`: `[null, 2, 8, 32,
   10, 34, 40, 42]`; `mixed`: `[null, 16, 24, 2, 18, 26]`; constructor `Multi`: `[2, 8, 10]`; constructor
   `Tail`: `[8, 2, 10]`).
4. **`directBridgeParamIndices` reindex:** generalized to a dropped-index SET, never cleared. Measured via
   the `bridged` fixture: the full-arity def's bridge index (3) and the drop-both-b-and-c sibling's shifted
   bridge index (1, pointing at the same `r` parameter) both verified.
5. **Mirror, don't unify:** the constructor and function loops remain two separate blocks, each building
   its own `Scala3DefDef`/`Scala3Param` shape from its own param source; only
   `MAX_DEFAULT_SUBSET_CANDIDATES` and the pure `defaultOverloadDroppedIndexSets(indices-in, indices-out)`
   helper are shared.

## Deviations from Plan

### Auto-fixed Issues

**1. [Measured correction, not predicted by the plan] Two pre-existing same-typed collision tests needed an
updated expected overload set, not an unchanged one**

- **Found during:** Task 2 (function path) and Task 3 (constructor path)
- **Issue:** Task 1's own `<behavior>` section predicted the pre-existing `clash`/`Clash` collision
  tripwire tests (both D=1 non-trailing default, K=1 trailing default, all-`Int` parameters) would "stay
  green... no new candidate." Measurement showed otherwise: the new subset enumeration's single-S-plus-
  nonempty-T follower (drop the one non-trailing default AND the trailing one together) erases to a
  genuinely distinct signature from every already-shipped sibling (`(II)` vs `(III)`/`(IIII)`), so it
  survives as a real third `clash`/third-`Clash`-`<init>` overload. This is exactly the same
  "single-non-trailing-default-plus-trailing-suffix" shape the plan's own mixed-JVM-type regression test
  (`mixed`/`Tail`) pins elsewhere without a collision — it is correct, intended new behavior from planner
  decision 1, not a bug. Task 3's own action text explicitly names this exact situation ("D >= 1 plus K >=
  1 ... a stale pin: update it to the new measured set") for the constructor case; the identical reasoning
  applies to the function-path test hit one task earlier.
- **Fix:** Updated both tests' expected overload lists from 2 survivors to 3 (full-arity/full-ctor, the
  unchanged trailing-suffix sibling, and the new non-colliding combo), added a mask assertion for the new
  sibling, and rewrote the inline comment explaining why. Never weakened an assertion — the original
  collision diagnostic and the original single-drop refusal are both still asserted unchanged.
- **Files modified:** `DefaultArgumentMappingTest.kt` (`clash` test), `ConstructorDefaultMappingTest.kt`
  (`Clash` test).
- **Verification:** Both tests pass; `./gradlew :kettle-mapper:test --rerun` is `BUILD SUCCESSFUL` with
  zero failures across the whole module.
- **Committed in:** `ecee5f7f` (function-path fix, Task 2 commit), `cde81a0d` (constructor-path fix, Task 3
  commit) — each bundled with its corresponding production change rather than as a separate commit, since
  the test update is a direct, necessary consequence of that same production change.

---

**Total deviations:** 1 measured correction (2 files), both already disclosed in Task 2/3 commit messages.
**Impact on plan:** No scope creep — both updates are the exact "stale pin" case the plan itself names and
instructs how to handle, just surfacing one task earlier (function path) than the plan's own text
anticipated (constructor path only).

## Issues Encountered

None beyond the deviation above. Line-length cleanup was needed twice while rewriting the `KFunctionDecl.map`
KDoc paragraph to stay under the project's 120-column `.editorconfig` guideline — purely cosmetic, folded
into Task 2's commit.

## RED Evidence (Task 1)

`./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.DefaultArgumentMappingTest" --tests
"dev.kettle.mapper.ConstructorDefaultMappingTest" --rerun` on the unmodified tree: **24 tests completed, 8
failed** — exactly the planned set (the updated/new `two`, `three`, `mixed`, Result-bridge, collision, and
`atBudget` cases in `DefaultArgumentMappingTest`, plus the two new constructor subset cases). The
over-budget `wide` case and every pre-existing case passed. Representative failures (old, shorter list as
actual):

```
expected: <[[a, b, c, d], [a, c, d], [a, b, d], [a, d]]> but was: <[[a, b, c, d], [a, c, d], [a, b, d]]>
expected: <[[a, b, c, d, e, f, g], ... [a, c, e, g]]> but was: <[... only 4 of 8 entries]>
expected: <[[a, c, d, e], [a, b, c, e], [a, c, e]]> but was: <[[a, c, d, e], [a, b, c, e]]>
java.util.NoSuchElementException (Result-bridge and collision tests — the new sibling didn't exist yet)
```

## Final production diff

`git diff --stat 100ab3c133faf04db64060db56aeae0ddea46e8f..HEAD -- '*/src/main/*'`:

```
.../dev/kettle/mapper/KotlinToScala3Mapper.kt | 142 +++++++++++++++++++------
1 file changed, 99 insertions(+), 43 deletions(-)
```

Exactly the one file the plan names. `git diff 100ab3c1..HEAD -- kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt kettle-tasty-emitter/src/main/`
is empty.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- Mapper-level enumeration is proven at the unit level only. **What still does NOT hold after this plan:**
  nothing is proven end to end — no real `kotlinc -> scalac -> JVM` call of a multi-drop sibling has run.
  That proof, the SC2 regression sweep (including `copy()`), and the Arrow `MemoizedDeepRecursiveFunction`
  regression check are owned by **87-02**. Docs (`FEATURE_PARITY.md`/`SUPPORT.md`) still describe the old
  restriction and the `DEFARG-06` tick are owned by **87-03**.
- `DEFARG-06` is left **Pending** in `REQUIREMENTS.md`, per this plan's own standing instruction (interim
  plan, not the closing plan) — confirmed unchanged below.
- `kettle-tasty-emitter`'s own `*DefaultForwarder*`/`RuntimeBackingSpecTest` early-signal tests were run as
  a cheap sanity check (per the plan's own instruction) and are unaffected: `BUILD SUCCESSFUL`, zero
  changes to that module.

## Self-Check

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`: FOUND
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt`: FOUND
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ConstructorDefaultMappingTest.kt`: FOUND
- Commit `2a85e82a`: FOUND
- Commit `ecee5f7f`: FOUND
- Commit `cde81a0d`: FOUND
- `./gradlew :kettle-mapper:test --rerun`: BUILD SUCCESSFUL, 0 failures (re-run after Task 3's commit)
- `git diff --stat 100ab3c1..HEAD -- '*/src/main/*'`: exactly `KotlinToScala3Mapper.kt`
- `grep -n "| DEFARG-06 | Phase 87 | Pending |" .planning/REQUIREMENTS.md`: 1 line (unchanged)

## Self-Check: PASSED

---
*Phase: 87-default-argument-arbitrary-subset-omission*
*Completed: 2026-10-17*
