---
phase: 51-suspend-abi-construction-base-mapping
plan: 01
subsystem: kettle-tasty-emitter
tags: [tasty, pickler, scala3, suspend, coroutines, union-type, jvm-descriptor]

# Dependency graph
requires:
  - phase: 49-ground-truth-spike-suspend-detection
    provides: "the real suspend descriptor shape (...Lkotlin/coroutines/Continuation;)Ljava/lang/Object;, isSuspend detection wired into both front-ends"
  - phase: 50-kettle-runtime-real-type-bindings-future-adapter
    provides: "kettle-runtime's real dev.kettle.runtime.CoroutineSuspended/Continuation type names and shapes"
provides:
  - "Scala3DefDef.isSuspend/trailingUsingParam fields (cross-validated by an init invariant)"
  - "Scala3TypeRef.COROUTINE_SUSPENDED constant and continuation(T) factory"
  - "Scala3TreePickler.orTypePicked() writer (TastyFormat.ORtype, modeled 1:1 on andTypePicked)"
  - "a trailing using-clause DEFDEF assembly, SPLITCLAUSE placement measured against real scalac"
  - "VarargOverloadDisambiguation.descriptorsOf hardcoding Object return + trailing Continuation append for isSuspend defs"
affects: [51-02-mapper-wiring, 51-03-runtime-backing, 51-04-phase-close]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Union-type TASTY encoding (ORtype, tag 167) modeled 1:1 on the existing intersection-type (ANDtype) writer"
    - "A new trailing parameter clause (GIVEN-flagged PARAM after the ordinary own clause) mirroring the existing leading using-clause shape, SPLITCLAUSE placement settled by real-scalac ground truth before implementation"
    - "Suspend-derived descriptor computation hardcodes Object return + appends a trailing component, independent of vararg's own Seq/Array facade-vs-host divergence"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TrailingUsingClauseGroundTruthTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/UnionReturnTypeShapeAcceptanceTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationSuspendTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt

key-decisions:
  - "Trailing using-clause SPLITCLAUSE placement measured (not assumed): a non-empty own params clause needs SPLITCLAUSE before the trailing using clause, an empty (EMPTYCLAUSE) own clause needs none -- the SAME rule the leading using clause already follows, now confirmed for the trailing position too"
  - "The suspend return-type write must stay evaluated INLINE at its position in defDef()'s content list, not hoisted into an earlier val -- hoisting silently reorders name-table interning (the DEFDEF's own name must intern before its return type) and shifts every later name-table index for every DEFDEF, suspend or not"
  - "UnionReturnTypeShapeAcceptanceTest hand-emits its own stand-in dev.kettle.runtime.CoroutineSuspended trait (same dotted name the pickler hardcodes) rather than depending on the real kettle-runtime module -- keeps this plan's own dependency footprint at kettle-model/kettle-tasty-emitter only, per its zero-kettle-mapper-change scope"

patterns-established:
  - "orTypePicked: ORtype(left, right), exactly two operands (never a fold, unlike andTypePicked's multi-bound intersection), both routed through selfAwareTypeRef with semantic=true"
  - "trailingUsingClause/trailingSplitClause: same PARAM(name, type, GIVEN) inner writer contextClause already uses, positioned after `clause` instead of before it"

requirements-completed: []  # SUSPEND-02 bookkeeping deferred to 51-04 per this plan's own <output> instruction -- NOT ticked here

# Metrics
duration: 25min
completed: 2026-09-24
---

# Phase 51 Plan 01: Suspend ABI Construction — Base Mapping (TASTY-emitter primitives) Summary

**New `ORtype` union-return-type pickler writer plus a trailing `using Continuation[T]` clause in `Scala3TreePickler.defDef()`, and `VarargOverloadDisambiguation.descriptorsOf` hardcoding the real `Object`-return suspend descriptor — all proven against real scalac 3.8.4, zero `kettle-mapper` changes.**

## Performance

- **Duration:** ~25 min
- **Started:** 2026-09-24T13:14:00+02:00
- **Completed:** 2026-09-24T13:39:00+02:00
- **Tasks:** 3
- **Files modified:** 3 (main) + 3 (test, new)

## Accomplishments
- Settled the single highest-uncertainty design point in this phase (trailing-clause `SPLITCLAUSE` placement) against real scalac 3.8.4 BEFORE writing any pickler code that depends on it — confirmed it follows the same self-delimiting-unless-both-non-empty rule the existing leading `using` clause already uses.
- `Scala3DefDef` gained `isSuspend`/`trailingUsingParam` (narrow, additive, cross-validated fields, matching the project's own `valueClassMangledHost`/`defaultForward` precedent); `Scala3TreePickler.defDef()` now emits a trailing `using Continuation[T]` clause and wraps a suspend return as `ORtype(<returnType>, CoroutineSuspended)` — proven accepted by real scalac for arity-0, arity-N, and primitive-`T` suspend-shaped defs, including a real consumer pattern-matching the union result.
- `VarargOverloadDisambiguation.descriptorsOf` hardcodes `Ljava/lang/Object;` for a suspend return (matching Phase 49's own measured real ABI) and appends the trailing `Continuation` descriptor to both the facade and host descriptor, with zero divergence between them.

## Task Commits

Each task was committed atomically:

1. **Task 1: Settle the trailing-using-clause SPLITCLAUSE placement against real scalac** - `5c203362` (test)
2. **Task 2: Scala3DefDef fields + orType() pickler writer + trailing-using-clause DEFDEF assembly (SC1)** - `4cc29652` (feat, TDD RED→GREEN, includes an in-task regression fix)
3. **Task 3: VarargOverloadDisambiguation.descriptorsOf hardcodes Object return + appends trailing continuation** - `f933ea27` (feat, TDD RED→GREEN)

**Plan metadata:** (this commit)

## Files Created/Modified
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TrailingUsingClauseGroundTruthTest.kt` - real-scalac ground truth pinning the trailing using-clause SPLITCLAUSE placement, both empty and non-empty own-clause cases
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - `Scala3DefDef.isSuspend`/`trailingUsingParam`, `Scala3TypeRef.COROUTINE_SUSPENDED`/`continuation()`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - `orTypePicked()` writer, trailing-using-clause assembly, conditional `ORtype`-wrapped return
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/UnionReturnTypeShapeAcceptanceTest.kt` - golden-byte + real-scalac-readback acceptance proof (arity-0/arity-N/primitive-T/pattern-match)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` - `descriptorsOf` hardcodes `Object` return + trailing continuation append for `isSuspend` defs
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationSuspendTest.kt` - pins the suspend descriptor shape for primitive/reference return, zero/one params, and leading-context+receiver ordering

## Decisions Made
- Trailing using-clause SPLITCLAUSE placement measured (Task 1), not assumed: the same rule the leading clause already follows applies unchanged to the trailing position.
- The suspend return-type write in `defDef()`'s content list must be evaluated INLINE, not hoisted into an earlier `val` — hoisting reorders name-table interning (see Deviations below).
- `UnionReturnTypeShapeAcceptanceTest` hand-emits its own stand-in `dev.kettle.runtime.CoroutineSuspended` trait (same dotted name the pickler hardcodes) rather than depending on the real `kettle-runtime` module, to keep this plan's dependency footprint scoped to `kettle-model`/`kettle-tasty-emitter` only.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Trailing-clause placement inserted in the wrong order on first attempt, caught by the new acceptance test itself**
- **Found during:** Task 2 (`UnionReturnTypeShapeAcceptanceTest`'s arity-N case)
- **Issue:** First implementation placed `trailingSplitClause` AFTER `trailingUsingClause` in the `content` list instead of between `clause` and `trailingUsingClause`, merging the ordinary params and the trailing using-param into what real scalac read as a single clause (a real consumer calling `arityN(1, "y")` got "missing argument for parameter c").
- **Fix:** Reordered the two `Picked`s so `trailingSplitClause` precedes `trailingUsingClause`, matching Task 1's own measured `[..own PARAMs.., SPLITCLAUSE, PARAM]` shape.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- **Verification:** `UnionReturnTypeShapeAcceptanceTest` (all 4 cases) + `IntersectionBoundShapeAcceptanceTest` green
- **Committed in:** `4cc29652` (part of Task 2's own commit, fixed before commit)

**2. [Rule 1 - Bug] Name-table intern-order regression for every non-suspend DEFDEF, caught by the full-suite verify command**
- **Found during:** Task 2, running `./gradlew :kettle-model:test :kettle-tasty-emitter:test` per the plan's own overall `<verification>` command
- **Issue:** The conditional `ORtype`-wrapped return was first hoisted into an early `val returnTypePicked = if (def.isSuspend) ... else selfAwareTpt(...)` declared before `content`. Since Kotlin `val`s execute top-to-bottom, this interned the return type's name BEFORE the DEFDEF's own name (previously interned inline, later in the list), shifting the name-table index of every later name by one slot for EVERY DEFDEF — not just suspend ones. Broke 3 pre-existing golden-byte tests in `Scala3TreePicklerTest` (`SOLO_PRE_ENUM_ASTS` byte-identity, x2, plus one more).
- **Fix:** Moved the `if (def.isSuspend) ... else ...` expression back inline at its original position within the `content` list literal, preserving the original evaluation order (name interns first, then return type, exactly as before this task).
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- **Verification:** Full `Scala3TreePicklerTest` suite green again (previously-passing golden-byte tests confirmed byte-identical); `./gradlew :kettle-model:test :kettle-tasty-emitter:test` green (512+ tests)
- **Committed in:** `4cc29652` (part of Task 2's own commit, fixed before commit — never landed as a separate broken commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 - bugs caught by this plan's own TDD/verification discipline before any commit)
**Impact on plan:** Both fixes were necessary correctness fixes to Task 2's own implementation, found and fixed within the same task before its commit. No scope creep; zero impact on Task 1/Task 3 or on the plan's own file-scope boundary.

## Issues Encountered
None beyond the two auto-fixed issues above (documented there in full since they were genuine implementation bugs, not pre-existing problems).

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `kettle-model`/`kettle-tasty-emitter` now carry every genuinely-new TASTY-emitter primitive Phase 51 needs (`isSuspend`/`trailingUsingParam` fields, `orTypePicked` writer, trailing-clause assembly, suspend-aware descriptor computation) — all proven against real scalac/real descriptor math, zero `kettle-mapper` wiring.
- 51-02 can now wire `KFunctionDecl.map`'s suspend branch to synthesize the trailing `Continuation[T]` param and `T | CoroutineSuspended` return using these primitives directly, with no further pickler-level design uncertainty (the SPLITCLAUSE placement question this phase's own research flagged as MEDIUM-confidence is now HIGH-confidence, measured).
- No blockers. REQUIREMENTS.md/ROADMAP.md/STATE.md bookkeeping for SUSPEND-02 remains deferred to 51-04 per this plan's own `<output>` instruction — not touched here.

---
*Phase: 51-suspend-abi-construction-base-mapping*
*Completed: 2026-09-24*

## Self-Check: PASSED

All 7 referenced files and all 3 referenced commit hashes (`5c203362`, `4cc29652`, `f933ea27`) verified present.
