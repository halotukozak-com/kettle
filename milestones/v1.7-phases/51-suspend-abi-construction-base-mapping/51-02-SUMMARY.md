---
phase: 51-suspend-abi-construction-base-mapping
plan: 02
subsystem: kettle-mapper
tags: [mapper, suspend, coroutines, continuation, default-argument]

# Dependency graph
requires:
  - phase: 51-01
    provides: "Scala3DefDef.isSuspend/trailingUsingParam fields, Scala3TypeRef.COROUTINE_SUSPENDED/continuation(), Scala3TreePickler's orTypePicked writer and trailing-using-clause DEFDEF assembly, VarargOverloadDisambiguation.descriptorsOf's suspend-aware Object-return+trailing-Continuation logic"
provides:
  - "KFunctionDecl.map wires isSuspend into a real trailingUsingParam/isSuspend Scala3DefDef construction (the first point in the whole pipeline where isSuspend changes emitted output)"
  - "UnsupportedConstruct.SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING -- a named, located refusal for suspend + default-argument composition (SC4)"
affects: [51-03-runtime-backing, 51-04-phase-close]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "trailingUsingParam computed once, after every early refusal (existing valueClassMangledHost+default AND the new isSuspend+default check), immediately before Scala3DefDef construction -- both refusals abort via nullable{}'s early return so trailingUsingParam is never computed on a function that will be refused"
    - "isSuspend+default refusal mirrors the pre-existing valueClassMangledHost+default refusal 1:1: same refuse-before-construct shape, same UnsupportedConstruct-registry convention"

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "trailingUsingParam is computed AFTER both refusal checks (existing valueClassMangledHost+default, and the new isSuspend+default), positioned immediately before Scala3DefDef construction -- not immediately after the params loop as Task 1's own action text literally suggested. This resolves a latent ordering conflict between Task 1's and Task 2's action text (Task 2 explicitly required its new refusal to sit 'after the existing valueClassMangledHost block, before trailingUsingParam is computed') without changing any observable behavior, since refuseAndAbort short-circuits via nullable{}'s early return regardless of where trailingUsingParam sits relative to it."
  - "SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING inserted into the UnsupportedConstruct enum immediately after SUSPEND_FUNCTION (not disturbing any other entry's position), per the plan's own placement instruction"

requirements-completed: []  # SUSPEND-02 bookkeeping deferred to 51-04 per this plan's own <output> instruction -- NOT ticked here

# Metrics
duration: 8min
completed: 2026-09-24
---

# Phase 51 Plan 02: Suspend ABI Construction — Base Mapping (mapper wiring) Summary

**`KFunctionDecl.map` now gates a real `trailingUsingParam`/`isSuspend` `Scala3DefDef` construction on Kotlin's `suspend` modifier -- the first point in the whole pipeline where `isSuspend` changes emitted output -- plus a named, located refusal for the one unmeasured compounding case (suspend + default argument, SC4).**

## Performance

- **Duration:** ~8 min
- **Started:** 2026-09-24T13:41:00+02:00
- **Completed:** 2026-09-24T13:49:26+02:00
- **Tasks:** 2
- **Files modified:** 2 (main) + 1 (test, new)

## Accomplishments
- `KFunctionDecl.map` computes a fixed `"$completion"`-named `Scala3Param` of type `Continuation[T]` (T being the function's own real, possibly value-class-erased, return type) whenever `isSuspend`, and threads both `trailingUsingParam`/`isSuspend` into the constructed `Scala3DefDef` -- proven for arity-0/generic/`Unit`-return variation, the suspend+context-parameter combination (both map together, not refused), and object-member routing (`SuspendMappingTest`, 6 cases). `ContextParameterMappingTest` passes unchanged -- zero regression to non-suspend mapping.
- A suspend function carrying ANY default-valued parameter is now refused with a new, named `UnsupportedConstruct.SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` diagnostic (tracked as SUSPEND-02) before `primary` is ever constructed, mirroring the project's own pre-existing `valueClassMangledHost`+default-argument refusal precedent exactly. Every other suspend function is unaffected; a non-suspend default-argument function's existing trailing-default-suffix overload synthesis is unaffected (2 more `SuspendMappingTest` cases, 8 total).

## Task Commits

Each task was committed atomically:

1. **Task 1: isSuspend gates trailingUsingParam/isSuspend construction in KFunctionDecl.map (SC1 mapper half)** - `a24891ca` (feat, TDD RED->GREEN)
2. **Task 2: Suspend + default-argument compounding refusal (SC4, one of three named scenarios)** - `80683f11` (feat, TDD RED->GREEN)

## Files Created/Modified
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt` - mapper-level unit coverage: arity-0/generic/`Unit`-return suspend variation, non-suspend regression, suspend+context-param combination, object-member routing, the suspend+default refusal (positive), and non-suspend default-argument regression (negative) -- 8 tests total, no TASTY/scalac/JVM involved
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` - new `UnsupportedConstruct.SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` entry, inserted immediately after `SUSPEND_FUNCTION`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `KFunctionDecl.map`: `trailingUsingParam` computation + `isSuspend`/`trailingUsingParam` threaded into `Scala3DefDef`, plus the new suspend+default refusal check

## Decisions Made
- `trailingUsingParam` is computed after both refusal checks, immediately before `Scala3DefDef` construction, rather than immediately after the params loop (see key-decisions above for the full reasoning) -- a pure code-placement reconciliation between the two tasks' own action text, with zero effect on any observable mapper output since both prior branches abort via `nullable{}`'s early return regardless.
- No architectural changes; no library/framework choices made.

## Deviations from Plan

### Auto-fixed Issues

None -- no bugs found, no missing critical functionality, no blocking issues.

### Other

**1. [Placement reconciliation, not a Rule 1-3 fix] `trailingUsingParam` computation position**
- **Found during:** Task 1 implementation, re-reading Task 2's action text before starting Task 2
- **Issue:** Task 1's own action text said to place `trailingUsingParam` immediately after the params loop, BEFORE the existing `valueClassMangledHost`+default refusal. Task 2's own action text said to place its NEW refusal immediately AFTER that same existing refusal but BEFORE `trailingUsingParam` is computed -- literally impossible to satisfy both placements simultaneously (trailingUsingParam cannot be both before AND after the existing refusal while the new refusal sits strictly between the existing refusal and trailingUsingParam).
- **Resolution:** Implemented Task 1 with `trailingUsingParam` placed immediately before `Scala3DefDef` construction (after both refusal checks) rather than immediately after the params loop. This is the placement Task 2's own text unambiguously required, requires no later edit to relocate Task 1's code when implementing Task 2, and produces byte-identical behavior either way, since both refusal checks abort the whole function via `nullable{}`'s monadic early return -- `trailingUsingParam`'s position relative to them is a "which unreachable-once-aborted line reads more naturally" question, not a functional one.
- **Files affected:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- **Verification:** Full `SuspendMappingTest` (8/8) + `ContextParameterMappingTest` + full `:kettle-mapper:test` suite green
- **Committed in:** `a24891ca` (Task 1)

---

**Total deviations:** 1 (a plan-internal action-text reconciliation, not a code defect)
**Impact on plan:** None on scope or behavior; both tasks' `<behavior>`/`<acceptance_criteria>` sections are satisfied exactly as written.

## Issues Encountered
None.

## User Setup Required
None -- no external service configuration required.

## Next Phase Readiness
- `kettle-mapper` now consumes `isSuspend` for the first time anywhere in the pipeline, producing a `Scala3DefDef` carrying `isSuspend`/`trailingUsingParam` for every suspend `KFunctionDecl` (top-level, object-member, companion-member) except the one explicitly-refused suspend+default-argument compounding case.
- 51-03 (runtime backing) and 51-04 (phase close, TASTY/JVM proof) can now build on a working, mapper-unit-proven `isSuspend` branch with no further mapper-level design uncertainty.
- Per this plan's own `<output>` instruction, `.planning/REQUIREMENTS.md` and `.planning/ROADMAP.md`'s Progress table were NOT touched, and no `gsd-tools requirements/roadmap/state`-mutating subcommand was invoked anywhere in this plan's execution -- SUSPEND-02 bookkeeping remains deferred to 51-04.
- No blockers.

---
*Phase: 51-suspend-abi-construction-base-mapping*
*Completed: 2026-09-24*

## Self-Check: PASSED

All 3 referenced files and both referenced commit hashes (`a24891ca`, `80683f11`) verified present.
