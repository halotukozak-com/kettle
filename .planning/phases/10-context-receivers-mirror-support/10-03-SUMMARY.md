---
phase: 10-context-receivers-mirror-support
plan: 03
subsystem: model, tasty-emitter
tags: [kotlin-ir, tasty, scala3, context-parameters, using-clause, pickler]

# Dependency graph
requires:
  - phase: 10-02
    provides: Frozen GIVEN_FLAG_TAG/USING_ONLY_CLAUSE_TAGS/USING_PLUS_REGULAR_CLAUSE_TAGS/USING_PLUS_EMPTY_CLAUSE_TAGS/EXTENSION_WITH_USING_IS_REPRODUCIBLE ground truth
provides:
  - KFunctionDecl.contextParameters and Scala3DefDef.contextParams additive model fields with collision invariants
  - Scala3TreePickler.defDef() leading GIVEN-flagged using clause, matching 10-02's frozen tag sequences exactly
  - Real-scalac, hand-built-fixture proof that a given/using satisfies the emitted context clause, on both matrix legs
affects: [10-04, 10-05, 10-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "contextClause/contextSplitClause declared BEFORE receiverClause in defDef() so name-table intern order matches real scalac's own clause order (context, then receiver, then own params)"
    - "GIVEN written inside each context PARAM's own length-framed body (after its type tree), not in the trailing EXTENSION-style flags slot"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ContextClauseShapeAcceptanceTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt

key-decisions:
  - "The context-parameter + extension-receiver combination IS implemented here, not deferred to 10-04's mapper -- 10-02 measured EXTENSION_WITH_USING_IS_REPRODUCIBLE == true, and the existing receiverClause/splitClause/clause machinery already produces the exact ordering scalac needs once a leading context clause is prepended the same way"
  - "Logger fixture in the acceptance test is an EMPTY marker trait (traitParents = listOf(Scala3TypeRef.OBJECT), per 03-08's measured requirement that a trait needs java.lang.Object explicit in its own parents) -- the context/given mechanism is what's under test, not any of Logger's own members"
  - "No version-conditional test was needed -- all five acceptance tests, including the explicit greet(using l)() application, pass unmodified on both 3.3.8 and 3.8.4"

patterns-established:
  - "Contextual-parameter collision invariants mirror extensionReceiver's 1:1 on both KFunctionDecl and Scala3DefDef: duplicate-name rejection, cross-field collision rejection, and (for Scala3DefDef) the always-fully-parenthesized hasParamClause rule"

requirements-completed: []

# Metrics
duration: ~45min
completed: 2026-08-28
---

# Phase 10 Plan 03: Context-Clause Model Fields, Pickler Support, and Real-Scalac Acceptance Summary

**Taught `kettle-model` and `kettle-tasty-emitter` the full `using`-clause encoding CTXREC-01 targets -- two additive model fields, a pickler change that writes the measured leading GIVEN-flagged clause (including the context+extension-receiver combination), and a real-scalac acceptance test where a Scala 3 consumer supplies the context via both implicit `given` and explicit `using`.**

## Performance

- **Duration:** ~45 min
- **Tasks:** 3 completed
- **Files modified:** 6 (2 model, 2 model test, 1 pickler, 1 pickler test); 1 file created (acceptance test)

## Accomplishments

- `KFunctionDecl.contextParameters: List<KValueParam>` and `Scala3DefDef.contextParams: List<Scala3Param>`
  added as pure additive, defaulted fields, each carrying the same name-collision invariants
  `extensionReceiver`/`receiverParam` already enforce (duplicate names within the list, collision with the
  function's own value/regular parameters, collision with the extension receiver). `Scala3DefDef` also
  rejects `contextParams` paired with `hasParamClause = false` -- a Kotlin-derived contextual function is
  always fully parenthesized. Both types gained an `isContextual` derived property. `checkModelPurity`
  stayed green with zero new imports.
- `Scala3TreePickler.defDef()` now writes `contextClause`/`contextSplitClause` **before** `receiverClause`
  -- load-bearing positioning, since these `val`s are evaluated top to bottom and that order fixes
  name-table intern order to match real scalac's own clause order (context names, then receiver name, then
  own parameter names). `GIVEN` is written inside each context `PARAM`'s own length-framed body, right
  after its type tree -- not in the trailing-flags slot `EXTENSION` uses. Every emitted tag sequence was
  asserted for EQUALITY against `ContextParameterGroundTruthTest`'s frozen constants
  (`USING_PLUS_EMPTY_CLAUSE_TAGS`, `USING_PLUS_REGULAR_CLAUSE_TAGS`, `GIVEN_FLAG_TAG`), plus a new test for
  two consecutive context parameters and one for the full context+receiver+own-params combination. Both
  `GOLDEN_BOX_ASTS` and `SOLO_PRE_ENUM_ASTS` are still byte-identical, and `ClassPickler.kt` has a
  zero-line diff.
- `ContextClauseShapeAcceptanceTest` (5 tests) proves, against a real, pinned Scala 3 compiler on **both**
  matrix legs (3.3.8 and 3.8.4), that a Kettle-emitted contextual method resolves via an implicit `given`,
  via an explicit `greet(using l)()` application, and in a mixed clause where the own parameter is supplied
  positionally and the context is implicit; that two context parameters both resolve when both `given`s
  are in scope; and -- the negative control -- that the SAME call with no `given` in scope genuinely fails
  to compile, with a diagnostic naming `Logger` and `given`/`implicit`. No version-conditional test was
  needed: every one of the five tests, including the explicit-application form, passed unmodified on both
  legs on the first run.

## Task Commits

1. **Task 1: Additive model fields -- KFunctionDecl.contextParameters and Scala3DefDef.contextParams** - `179f350` (feat)
2. **Task 2: Scala3TreePickler.defDef() writes the leading GIVEN-flagged using clause** - `45f6bf0` (feat)
3. **Task 3: ContextClauseShapeAcceptanceTest -- real scalac accepts the emitted shape and a `given` satisfies it** - `29cab78` (test)

**Plan metadata:** (this commit, pending)

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - `KFunctionDecl.contextParameters` + 3 invariants + `isContextual`
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - `Scala3DefDef.contextParams` + 4 invariants + `isContextual`
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt` - 4 new tests for `contextParameters`
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt` - 6 new tests for `contextParams`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - `contextClause`/`contextSplitClause` in `defDef()`, extended KDoc
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` - 5 new tag-level tests + 2 extended golden-byte guards
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ContextClauseShapeAcceptanceTest.kt` - 5 real-scalac acceptance tests (new file)

## Final Grammar (for 10-04/10-05)

`Scala3TreePickler.defDef()` now writes:

```
DEFDEF <name> <typeParams> [<contextParams> [SPLITCLAUSE]] [<receiverParam>] [SPLITCLAUSE]
  (<params> | EMPTYCLAUSE | nothing) <returnType> [EXTENSION]
```

Where each context `PARAM` carries `GIVEN` inside its own length-framed body (after its type tree, not in
the trailing-flags slot). A `Scala3DefDef` with an empty `contextParams` emits zero new bytes -- a pure
additive change, confirmed by the unchanged `GOLDEN_BOX_ASTS`/`SOLO_PRE_ENUM_ASTS` byte arrays.

## Context + Extension-Receiver Combination

**Implemented, not deferred.** 10-02's `ContextParameterGroundTruthTest.EXTENSION_WITH_USING_IS_REPRODUCIBLE`
measured `true` -- real scalac's own shape for `extension (using l: Logger)(b: Box) def described: Int` is
exactly `[PARAM(GIVEN), SPLITCLAUSE, PARAM]`, the same ordering Kettle's existing
`receiverClause, splitClause, clause` machinery already produces once `contextClause`/`contextSplitClause`
are prepended the same way. Task 2's `` `a context parameter plus an extension receiver plus own params
pickles the measured combined shape` `` test pickles `contextParams + receiverParam + params` together and
asserts the full five-tag sequence, GIVEN only on the first PARAM, and EXTENSION last. **10-04's mapper does
NOT need a refusal path for this combination.**

## Version-Conditional Tests

None. Every acceptance test, including the explicit `greet(using l)()` application the plan flagged as a
possible 3.3.8 risk, compiled and passed unmodified on both `-PscalaTestVersion=3.3.8` and
`-PscalaTestVersion=3.8.4`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking issue] `Logger` marker trait needed an explicit `traitParents = listOf(Scala3TypeRef.OBJECT)`**
- **Found during:** Task 3, first run of `ContextClauseShapeAcceptanceTest` on 3.3.8
- **Issue:** The initial fixture built `Logger` as `Scala3ClassDef(isTrait = true, classParent = null)` with
  no `traitParents`. Real scalac rejected every consumer's `new kettle.emitted.Logger {}` with
  `illegal trait inheritance: superclass Object does not derive from trait Logger's super<none>` -- 03-08
  had already measured that a trait needs `java.lang.Object` explicit in its own `traitParents`
  (`NestedClassShapeAcceptanceTest`/`NestedSealedExhaustivenessAcceptanceTest` already carry this exact
  pattern), and this plan's own fixture simply omitted it.
- **Fix:** Added `traitParents = listOf(Scala3TypeRef.OBJECT)` to `LOGGER_CLASS`, matching the established
  pattern.
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ContextClauseShapeAcceptanceTest.kt`
- **Commit:** `29cab78` (folded into Task 3's single commit; the fix was applied before the commit was made)

## Issues Encountered

None beyond the auto-fixed issue above.

## User Setup Required

None -- no external service configuration required.

## Requirements Bookkeeping

`CTXREC-01` deliberately remains `[ ]`/unmarked in `.planning/REQUIREMENTS.md` after this plan -- it was
NOT touched by any Task in this plan (verified: `git diff --stat -- .planning/REQUIREMENTS.md` was empty
before this SUMMARY/state-update commit touched it for progress bookkeeping only, not for a completion
mark). Only 10-06, the phase's closing plan, may tick it, per this project's established multi-plan-
requirements bookkeeping discipline.

## Next Phase Readiness

- 10-04 (mapper/extractor) can now populate `KFunctionDecl.contextParameters` from real Kotlin IR and map
  it straight onto `Scala3DefDef.contextParams` -- no refusal path is needed for the context+extension-
  receiver combination, confirmed GO by both 10-02 and this plan's own pickler test.
- 10-05 (runtime backing) can rely on the pickler's grammar being frozen and additive: a body-less DEFDEF
  with a `using` clause pickles exactly as measured, with no further pickler changes anticipated.
- `CTXREC-01` remains `[ ]` Pending in REQUIREMENTS.md -- only 10-06 may close it.
- Zero blockers carried forward.

---
*Phase: 10-context-receivers-mirror-support*
*Completed: 2026-08-28*

## Self-Check: PASSED
