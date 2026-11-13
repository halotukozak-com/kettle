---
phase: 10-context-receivers-mirror-support
plan: 02
subsystem: testing
tags: [kotlin-ir, tasty, scala3, context-parameters, using-clause, ground-truth]

# Dependency graph
requires:
  - phase: 10-01
    provides: Mirror.Product/Mirror.Sum acceptance-proof template and phase context (10-CONTEXT.md/10-RESEARCH.md)
provides:
  - Frozen IrParameterKind.Context ground truth (name, ordering, flag-free compilation) in ContextParameterIrProbeTest
  - Frozen real-scalac using-clause TASTY shape (GIVEN flag PARAM, SPLITCLAUSE rules) in ContextParameterGroundTruthTest
  - A measured GO verdict for the context-parameter + extension-receiver combination
affects: [10-03, 10-04, 10-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "MEASURED_* named-constant idiom applied to context parameters, mirroring EXT-01's ExtensionReceiverIrProbeTest/ExtensionGroundTruthTest template"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterIrProbeTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ContextParameterGroundTruthTest.kt
  modified: []

key-decisions:
  - "Locked encoding: CTXREC-01 targets the using-clause encoding (GIVEN flag on an ordinary PARAM, reusing EXT-01's PARAM/SPLITCLAUSE machinery), not the Foo ?=> R context-function-VALUE encoding -- confirmed by measurement, not merely argued"
  - "extension (using logger: Logger)(b: Box) def described: Int is GO: measures as [PARAM(GIVEN), SPLITCLAUSE, PARAM] -- exactly the ordering Kettle's existing defDef() clause machinery already produces"

patterns-established:
  - "Context-parameter ground truth mirrors extension-receiver ground truth 1:1: same harness, same MEASURED_* constant idiom, same negative-control discipline"

requirements-completed: []

# Metrics
duration: 25min
completed: 2026-08-28
---

# Phase 10 Plan 02: Context-Parameter Ground Truth (IR + TASTY) Summary

**Froze both CTXREC-01 ground truths as permanent CI tests -- real Kotlin `context(name: Type)` IR shape and real scalac `using`-clause TASTY shape, including a measured GO verdict for the extension+using combination 10-RESEARCH.md never checked.**

## Performance

- **Duration:** ~25 min
- **Tasks:** 2 completed
- **Files modified:** 2 (both new test files, zero production code)

## Accomplishments

- `ContextParameterIrProbeTest` (6 tests, kettle-compiler-plugin) freezes: context parameters compile
  under the pinned `kotlin-compiler:2.4.0` with NO extra flag; the real IR name (`"logger"`, a plain
  Scala-legal identifier -- unlike EXT-01's `<this>`); parameter ordering (Context before
  ExtensionReceiver before Regular, index 0); multi-context source-order preservation; the
  context+extension-receiver combination (`context(logger: Logger) fun Box.described()`); and a
  negative control (a plain function with the same first-parameter type carries zero `Context`
  parameters).
- `ContextParameterGroundTruthTest` (5 tests, kettle-tasty-emitter) freezes real scalac's `using`-clause
  DEFDEF shape on both matrix legs: `def f(using x: T): R` -> single GIVEN-flagged `PARAM`, no
  separator; `def f(using x: T)(y: U): R` -> `PARAM SPLITCLAUSE PARAM`, GIVEN only on the first;
  `def f(using x: T)(): R` (Kettle's own always-fully-parenthesized shape) -> `PARAM EMPTYCLAUSE`, no
  `SPLITCLAUSE`; the literal `Logger ?=> String` context-function-VALUE form measured as structurally
  DIFFERENT (zero direct `PARAM` children on its DEFDEF) as evidence for the locked encoding decision.
- **The GO/NO-GO verdict (the plan's headline deliverable):** `extension (using logger: Logger)(b: Box)
  def described: Int` measures as `[PARAM(GIVEN), SPLITCLAUSE, PARAM]` on BOTH 3.3.8 and 3.8.4 -- the
  GIVEN-flagged `using` clause first, then a `SPLITCLAUSE`, then the extension receiver's own `PARAM` --
  exactly the ordering Kettle's existing `defDef()` clause machinery (`receiverClause, splitClause,
  clause`) already produces by treating a leading context clause the same way it already treats a
  receiver clause. `EXTENSION_WITH_USING_CLAUSE_TAGS = [PARAM, SPLITCLAUSE, PARAM]` and
  `EXTENSION_WITH_USING_IS_REPRODUCIBLE = true` are both frozen as measured, not assumed.
  **Consequence for 10-03/10-04: GO -- the context-parameter + extension-receiver combination MAY be
  implemented; 10-04's mapper does NOT need to refuse it.**

## Task Commits

1. **Task 1: ContextParameterIrProbeTest -- freeze the real IrParameterKind.Context shape** - `ee72cb9` (test)
2. **Task 2: ContextParameterGroundTruthTest -- freeze real scalac's using-clause TASTY shape, and settle the extension+using GO/NO-GO** - `bf88ea7` (test)

**Plan metadata:** (this commit, pending)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterIrProbeTest.kt` - 6 tests, freezes `MEASURED_CONTEXT_PARAMETER_IR_NAME`/`MEASURED_CONTEXT_NAME_IS_PLAIN_IDENTIFIER`/`MEASURED_CONTEXT_PARAMETER_INDEX`/`MEASURED_REQUIRES_NO_COMPILER_FLAG`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ContextParameterGroundTruthTest.kt` - 5 tests, freezes `GIVEN_FLAG_TAG`/`USING_ONLY_CLAUSE_TAGS`/`USING_PLUS_REGULAR_CLAUSE_TAGS`/`USING_PLUS_EMPTY_CLAUSE_TAGS`/`EXTENSION_WITH_USING_CLAUSE_TAGS`/`EXTENSION_WITH_USING_IS_REPRODUCIBLE`

## Decisions Made

- Locked encoding decision (already made by the orchestrator in the plan frontmatter, confirmed here by
  measurement): `using`-clause encoding, not `?=>` context-function-value encoding. Test 4 measured the
  `?=>` alternative's structurally different, PARAM-less DEFDEF shape as evidence.
- GO for the context-parameter + extension-receiver combination, based on the measured
  `[PARAM(GIVEN), SPLITCLAUSE, PARAM]` shape matching exactly what Kettle's existing pickler clause
  machinery already produces.

## Deviations from Plan

None - plan executed exactly as written. Every measured value matched 10-RESEARCH.md's prior expectation
on the FIRST test run on both matrix legs; no constant needed correction, and the extension+using
GO/NO-GO landed as GO (the more favorable of the two possible outcomes the plan anticipated).

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- 10-03 (pickler change) and 10-04 (mapper/extractor change) can now read
  `MEASURED_CONTEXT_PARAMETER_IR_NAME`, `MEASURED_CONTEXT_PARAMETER_INDEX`, `GIVEN_FLAG_TAG`,
  `USING_ONLY_CLAUSE_TAGS`, `USING_PLUS_REGULAR_CLAUSE_TAGS`, `USING_PLUS_EMPTY_CLAUSE_TAGS`, and
  `EXTENSION_WITH_USING_IS_REPRODUCIBLE` directly as named constants rather than re-deriving them from
  prose.
- 10-04's mapper does NOT need a refusal path for the context-parameter + extension-receiver
  combination -- it is a confirmed GO.
- `CTXREC-01` deliberately remains `[ ]` Pending in REQUIREMENTS.md -- only 10-06 may close it, per this
  project's established multi-plan-requirements bookkeeping discipline (see MEMORY.md note on this exact
  hazard).
- Zero blockers carried forward.

---
*Phase: 10-context-receivers-mirror-support*
*Completed: 2026-08-28*

## Self-Check: PASSED
