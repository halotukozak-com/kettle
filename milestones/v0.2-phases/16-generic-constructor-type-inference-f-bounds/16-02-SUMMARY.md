---
phase: 16-generic-constructor-type-inference-f-bounds
plan: 02
subsystem: tasty-pickler
tags: [tasty, pickler, kotlin-scala3-bridge, generic-constructors, type-inference, f-bounds]

# Dependency graph
requires:
  - phase: 16-01
    provides: "re-confirmed 11-02 GO verdict + FBoundGroundTruthTest (throw-pin, native f-bound shape)"
  - phase: 15-02
    provides: "upperBoundTreePicked / andTypePicked / selfAwareConstructorLevelTypeParam (Phase 15 intersection-bound machinery), reused unmodified"
  - phase: 08-06
    provides: "the Picked/Patch/resolvePatches DEFDEF-local address-patching mechanism, extended here to a second call site"
provides:
  - "Scala3TreePickler.primaryConstructor pickles a generic class's primary constructor exactly like defDef pickles a generic method (own patchScopeCounter scope, fresh labelled TYPEPARAM, TYPEREFdirect self-references via selfAwareCtorParamTpt)"
  - "GenericConstructorInferenceAcceptanceTest: new Box(Circle(1.0)), bare Box(Circle(1.0)), and Pair(x, y) all infer their type argument(s), -Werror, executed to 1.0/1.0/\"k:2.0\""
  - "class Sorter<T : Comparable<T>> no longer throws IllegalArgumentException at emit (BOUNDS-02's throw-fix half; consumer-usability of the class-level case is refused by 16-03, per user decision)"
  - "GOLDEN_GENERIC_CTOR_ASTS: a new frozen golden for the generic-class-with-T-typed-ctor-param shape"
affects: [16-03, 16-04, 18-milestone-validation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A second, structurally-identical Invariant-1 exception (the class KDoc's 08-06 paragraph now has a Phase-16 sibling): a primary constructor is pickled like a generic method, not like a class member."
    - "selfAwareCtorParamTpt: a primaryConstructor-only sibling of selfAwareTpt whose non-self-referencing fallback is identTpt (unconditional wrap), not tpt (conditional wrap) — preserves a real-scalac idiosyncrasy specific to primary-constructor PARAM nodes that ordinary method PARAMs don't share."

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt

key-decisions:
  - "constructorLevelTypeParam is now unused (no remaining call site) — kept, @Suppress(\"unused\"), body unchanged, per the verdict's row 6 (do NOT add constructorLevelTypeParamLegacy)."
  - "Deviation (Rule 1 - bug): reusing defDef's own selfAwareTpt verbatim for primaryConstructor's value-parameter types would have silently dropped the pre-existing unconditional IDENTtpt wrap for a NON-type-param-typed constructor parameter (class Circle(val radius: Double), class Plain(val n: Int)) — a real byte-shape regression from before this plan, caught while deriving Task 3's new golden. Fixed by adding selfAwareCtorParamTpt, a primaryConstructor-only sibling that falls back to identTpt (always wraps) instead of tpt (conditional wrap)."
  - "patchScopeCounter ordering shift confirmed safe: pickleClass evaluates primaryConstructor before cls.methods.map { defDef }, so the constructor now consumes scopeId=0 and the first method gets scopeId=1 (was 0). scopeId is a label-map key only, never written to bytes — zero output change, confirmed by 0 golden movement."
  - "FBoundGroundTruthTest's throw-pin test is now (expectedly) inverted (asserts an IllegalArgumentException that no longer throws) — not a regression, not a 16-04 regression-guard member in its current form; 16-03 replaces it with a positive/refuse test per the user's class-level-f-bound-defer-to-v2 decision."

requirements-completed: []  # 16-02 carries NO requirement IDs; 16-04 owns GENINFER-02 / BOUNDS-02.

# Metrics
duration: ~70min
completed: 2026-09-03
---

# Phase 16 Plan 02: Generic-Constructor Type Inference (GENINFER-02) Summary

**`Scala3TreePickler.primaryConstructor` now pickles a generic class's primary constructor exactly like `defDef` pickles a generic method — a fresh, DEFDEF-local `TYPEPARAM` + `TYPEREFdirect` self-reference instead of an owner-qualified `Box#T` by-name chain — fixing real Scala 3 type-argument inference against Kettle-emitted generic constructors.**

## Performance

- **Duration:** ~70 min (across 3 tasks + one same-session deviation fix)
- **Tasks:** 3 (all `type="auto" tdd="true"` / `type="auto"`)
- **Files modified:** 3 (1 production, 2 test)

## Accomplishments

- `new Box(new Circle(1.0))`, bare `Box(new Circle(1.0))` (Scala 3 Creator Applications), and a new
  `Pair<A, B>` two-type-parameter case all infer their type argument(s), compile `-Werror` against
  Kettle-emitted TASTY, and execute to `1.0`, `1.0`, and `"k:2.0"` respectively — `GenericConstructorInferenceAcceptanceTest`'s
  4 tests (the explicit-type-argument control unchanged, the 2 previously-pinned-broken tests flipped, 1 new
  `Pair` case added).
- `Scala3TreePickler.primaryConstructor` returns `Picked` and mints its own `patchScopeCounter` scope: each
  class type parameter is re-emitted as a FRESH labelled `TYPEPARAM` via `selfAwareConstructorLevelTypeParam`
  (verbatim `defDef` idiom), and every constructor value-parameter type is written via a NEW
  `selfAwareCtorParamTpt` helper (see Deviations) instead of `identTpt`.
- `pickleClass` folds `primaryConstructor`'s `Picked` directly (`plain(constructor)` → `constructor`), so its
  patches/labels bubble to `pickle()`'s single `resolvePatches()` call — still entirely DEFDEF-local, no
  cross-`TEMPLATE`/`DEFDEF` address bookkeeping was added.
- Side effect: `class Sorter<T : Comparable<T>>` no longer throws `IllegalArgumentException` at emit
  (`typeRef`'s `requireNotNull(owner)` is no longer reached because `selfAwareConstructorLevelTypeParam` →
  `upperBoundTreePicked` → `selfAwareTypeRef` resolves the inner `T` to a `TYPEREFdirect` self-reference).
  This is a SIDE EFFECT only — see "BOUNDS-02 scope note" below.
- New `GOLDEN_GENERIC_CTOR_ASTS` golden byte array + `GBOX_UNIT` fixture (`class GBox<T>(val item: T)`) —
  the one shape no existing golden covered (`BOX_UNIT` is generic but has EMPTY `ctorParams`). Plus a
  `PLAIN_CTOR_UNIT` (`class Plain(val n: Int)`) control proving a non-generic class's primary constructor is
  byte-identical to before this plan.
- Every existing `GOLDEN_*` array, `Row27GroundTruthTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`,
  `IntersectionBoundShapeAcceptanceTest`, `IntersectionBoundGroundTruthTest`, and the full Arrow acceptance
  suite are green and byte-unmoved on disk — confirmed by `git status --porcelain kettle-tasty-emitter/src/test`
  (empty except the working-tree edit itself before commit) and by the full `./gradlew build --continue
  -PscalaTestVersion=3.8.4` run (408 `kettle-tasty-emitter` tests, only the expected `FBoundGroundTruthTest`
  inversion failed; every other module's `check`/`build` succeeded).

## Task Commits

Each task was committed atomically (plus one deviation-fix commit between Task 2 and Task 3):

1. **Task 1: Flip the 2 pinned inference tests to RED-for-success, add the Pair case, rewrite the KDoc** —
   `7e33c7b` (test)
2. **Task 2: Pickle primaryConstructor exactly like a generic method (GENINFER-02 + BOUNDS-02 class-level)**
   — `2ef0397` (feat)
3. **Deviation fix (Rule 1 - bug), found deriving Task 3's golden** — `bd67202` (fix): preserve the
   unconditional `IDENTtpt` wrap for non-type-param constructor parameters (see Deviations below)
4. **Task 3: Add a GOLDEN_GENERIC_CTOR_ASTS guard for the new generic-class-with-T-typed-ctor-param shape**
   — `66ef4c5` (test)

_TDD flow: Task 1 left the 3 new/flipped assertions RED (`Found: Circle, Required: Nothing & Box#T` /
`& Pair#A` / `& Pair#B`, captured verbatim in the RED-gate run); Task 2 turned them GREEN._

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `primaryConstructor`
  rewritten to return `Picked` (the verdict's 6-row table, applied verbatim); new `selfAwareCtorParamTpt`
  helper; `pickleClass`'s ctor fold (`plain(constructor)` → `constructor`); `constructorLevelTypeParam`
  `@Suppress("unused")`'d (no remaining call site, body unchanged); the drafted second Invariant-1-exception
  KDoc paragraph pasted into the class KDoc, right after the 08-06 paragraph.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt` —
  class KDoc rewritten to the corrected FRESH-`TYPEPARAM` + `TYPEREFdirect` root cause; test 2/3 flipped from
  `assertFalse`/no-`-Werror` pins to `assertTrue` + `-Werror` + `invokeObjectMethod`; test 4 (`Pair`) added;
  fixture extended with `Pair<A, B>` + `Tag`; test 1 (explicit type argument) unchanged.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` — new
  `GOLDEN_GENERIC_CTOR_ASTS` + `GBOX_UNIT`/`PLAIN_CTOR_UNIT` fixtures + 2 new `@Test`s. No existing golden
  array or assertion edited (`GOLDEN_BOX_ASTS` occurrence count: 11 before, 11 after — the 3 prose mentions
  I initially added to my own new KDoc were reworded to avoid the literal token, to keep the count-based
  acceptance criterion exact).

## Decisions Made

- **`constructorLevelTypeParam` reachability choice: `@Suppress("unused")`, not inlined, not deleted.**
  `primaryConstructor` is its only caller and no longer calls it (it now calls
  `selfAwareConstructorLevelTypeParam` instead). Its body is unchanged, matching the verdict's row 6
  ("do NOT add `constructorLevelTypeParamLegacy`; leave `constructorLevelTypeParam` reachable transitively;
  if the compiler flags it fully unused, inline it or `@Suppress` it").
- **`patchScopeCounter` ordering shift — confirmed safe, zero byte impact.** `pickleClass` evaluates
  `primaryConstructor(cls)` before `cls.methods.map { defDef(it, cls) }`, so after this change the
  constructor consumes `scopeId = 0` and the first method's own `scopeId` shifts from `0` to `1`. `scopeId`
  only ever appears inside label-map keys (`"ctor$scopeId:${name}"` / `"defdef$scopeId:${name}"`), never
  written to bytes — confirmed empirically by 0 golden-byte movement across the whole regression run.
- **BOUNDS-02 scope note (per the plan's objective, re-stated for the record).** This plan is UNCHANGED in
  mechanics from the original verdict — GENINFER-02 stands on its own merits regardless of the class-level
  f-bound tag bug 16-01 found. `class Sorter<T : Comparable<T>>` no longer THROWS at emit as an incidental
  side effect of this change, but it is NOT consumer-usable: `classLevelTypeParam` (untouched by this plan)
  still writes the class-level `TYPEPARAM`'s applied upper bound via the wrong tag (`APPLIEDtpt`/162 instead
  of the semantic `APPLIEDtype`/161), which real scalac rejects while unpickling (`scala.MatchError: 162`).
  16-03 adds a refuse-with-diagnostic guard so Kettle never emits this broken-for-consumers shape;
  the class-level tag fix itself is deferred to v2 per the user's 2026-09-03 decision. This SUMMARY makes NO
  claim of BOUNDS-02 progress beyond "the throw is incidentally fixed; consumer-usability is refused by 16-03,
  deferred v2."

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `selfAwareTpt` reuse silently dropped the unconditional `IDENTtpt` wrap for
non-type-param constructor parameters**

- **Found during:** deriving Task 3's `GOLDEN_GENERIC_CTOR_ASTS` and its `PLAIN_CTOR_UNIT` control (a
  non-generic `class Plain(val n: Int)`); the new "byte-identical to the pre-GENINFER-02 shape" test failed
  with the `n` PARAM's type tree as a bare `TYPEREF` instead of the expected `IDENTtpt -> TYPEREF`.
- **Issue:** the plan's own step 4 (verdict-table row 4 / `<interfaces>` `selfAwareTpt`) directs
  `primaryConstructor`'s value-parameter types through `defDef`'s own `selfAwareTpt`. `selfAwareTpt`'s
  non-self-referencing fallback is `tpt(ref, owner)`, which wraps `IDENTtpt` ONLY when `ref.isTypeParamRef`
  — correct for `defDef`'s own ordinary method params (which never wrapped concrete types in `IDENTtpt`), but
  WRONG for `primaryConstructor`'s own PARAM nodes, which real scalac writes with an UNCONDITIONAL `IDENTtpt`
  wrap even for a plain `Int` (`CaseClassGroundTruthTest`'s measured ground truth: "the primary constructor's
  own PARAM nodes type themselves via IDENTtpt"). The OLD (pre-this-plan) `primaryConstructor` matched this
  via unconditional `identTpt(param.type, cls)`; reusing `selfAwareTpt` verbatim silently regressed it for
  every constructor parameter that is NOT itself a type-param reference (e.g. `class Circle(val radius:
  Double)`, `class Plain(val n: Int)`) — a real byte-shape divergence from "byte-for-byte the same output as
  before" that no EXISTING golden/regression test happened to exercise (`BOX_UNIT`'s `ctorParams` is empty;
  no prior test asserted the exact `IDENTtpt`-vs-bare-`TYPEREF` shape of a non-generic constructor param), so
  the full 406/408-test regression run I'd already completed for Task 2 passed regardless — real scalac
  accepts either tree shape at the `PARAM.tpt` slot equally (same underlying `TYPEREF`/`TERMREFpkg`
  resolution), so this was never a correctness bug, only a specification/byte-identity violation.
- **Fix:** added `selfAwareCtorParamTpt`, a `primaryConstructor`-only sibling of `selfAwareTpt` with
  identical self-reference/applied-type routing, but whose non-self-referencing fallback is `identTpt(ref,
  owner)` (always wraps) instead of `tpt(ref, owner)` (conditional wrap) — restoring the exact pre-plan byte
  shape for every ordinary (non-type-param-typed) constructor value parameter. `primaryConstructor` now calls
  `selfAwareCtorParamTpt`, not `selfAwareTpt`.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- **Verification:** re-ran the FULL Task 2 regression set after the fix (`GenericConstructorInferenceAcceptanceTest`,
  `Scala3TreePicklerTest`, `Row27GroundTruthTest`, `IntersectionBoundShapeAcceptanceTest`,
  `IntersectionBoundGroundTruthTest`, `MirrorAcceptanceTest`, the full Arrow suite, `TastyQueryReadBackTest`)
  — all green (only the expected `FBoundGroundTruthTest` inversion), plus the full
  `./gradlew build --continue -PscalaTestVersion=3.8.4` gate — green module-wide except the same single
  expected inversion.
- **Committed in:** `bd67202` (a standalone fix commit, between Task 2's `2ef0397` and Task 3's `66ef4c5` —
  Task 2 had already been committed when this was found, so per the "always create NEW commits" rule this is
  a separate commit, not an amend).

---

**Total deviations:** 1 auto-fixed (1 bug)
**Impact on plan:** Necessary for correctness of the plan's own stated invariant ("A non-generic class emits
byte-for-byte the same output as before"). No scope creep — the fix is confined to `Scala3TreePickler.kt`,
adds one new private helper, and does not touch `constructorLevelTypeParam`, `classLevelTypeParam`,
`Scala3TypeMapping.kt`, or `kettle-model`.

## Issues Encountered

- Gradle's `--tests` class-name filters did not reliably scope `:kettle-tasty-emitter:test` when combined
  with `:kettle-compiler-plugin:test` filters in the same invocation (the plan's own literal Task 2 `<verify>`
  command) — `kettle-tasty-emitter:test` ran its FULL 406/408-test suite instead of just the 3 named classes,
  while `kettle-compiler-plugin:test` filtered correctly. Not a Kettle bug; treated as a bonus (a more
  thorough check than the literal command asked for) rather than a blocker — the single failure it surfaced
  (`FBoundGroundTruthTest`'s inversion) is expected and documented.
- The plan's acceptance-criteria grep `grep -q 'plain(constructor)' ... exits 1` has a false-positive: a
  DIFFERENT, pre-existing, unrelated local variable also named `constructor` inside `moduleClass()` (a
  module-class's own `moduleConstructor()` result) is still wrapped `plain(constructor)` at that call site —
  confirmed via `git diff` that this line was NOT touched by this plan; only `pickleClass`'s own
  `plain(constructor)` (the primary-constructor fold) was changed to `constructor`. Recorded here rather than
  silently worked around, since the plan's own grep is imprecise (matches by substring, not by call site).

## Next Phase Readiness

- 16-03 can proceed: it adds the class-level-f-bound refuse-with-diagnostic guard (per the user's
  refuse-and-defer-to-v2 decision) and the method-level f-bound ship-or-refuse fork. It does NOT need to
  touch anything this plan changed in `primaryConstructor`/`selfAwareCtorParamTpt`.
- 16-04 (closing) can tick GENINFER-02 (and BOUNDS-02's throw-fix-only half, worded per the objective's
  scope note above) on fast-leg evidence; the milestone's Phase-18 both-legs batch remains the outstanding
  confirmation for this plan's change, flagged as the #1 Phase-18 item per STATE.md's existing policy.
- No blockers. `FBoundGroundTruthTest`'s inverted throw-pin test is a KNOWN, EXPECTED, already-documented
  state (16-01's own KDoc predicted it) — 16-03 replaces that test with a positive/refuse acceptance test, not
  this plan's job to fix.

---
*Phase: 16-generic-constructor-type-inference-f-bounds*
*Completed: 2026-09-03*

## Self-Check: PASSED

All claimed files confirmed present; all claimed commits (`7e33c7b`, `2ef0397`, `bd67202`, `66ef4c5`)
confirmed present in `git log`.
