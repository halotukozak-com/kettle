---
phase: 06-extension-functions-objects
plan: 02
subsystem: model
tags: [kotlin, scala3, tasty, extension-functions, kettle-model]

# Dependency graph
requires:
  - phase: 06-extension-functions-objects
    provides: 06-01 measured TASTY shape (ExtensionGroundTruthTest -- PARAM/SPLITCLAUSE/EMPTYCLAUSE/EXTENSION grammar)
provides:
  - "KFunctionDecl.extensionReceiver: KValueParam? plus KFunctionDecl.isExtension"
  - "Scala3DefDef.receiverParam: Scala3Param? plus Scala3DefDef.isExtension"
  - "Invariants: receiver/param name-collision guard on both types; hasParamClause=true required when a Scala3DefDef carries a receiverParam"
affects: [06-03-pickler, 06-04-extractor, 06-05-mapper, 06-06-acceptance]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Additive, defaulted model field per phase (KotlinDecls.kt / Scala3Tree.kt evolution since Phase 3)"
    - "Receiver reuses the existing value-parameter type verbatim (KValueParam / Scala3Param) rather than a new node type"

key-files:
  created: []
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt

key-decisions:
  - "extensionReceiver/receiverParam are flags on the EXISTING KFunctionDecl/Scala3DefDef types, not a new declaration type or a widened skippedParameterKinds shape -- matches 06-RESEARCH.md Open Questions item 1"
  - "isOutOfScope's definition stays byte-for-byte skippedParameterKinds.isNotEmpty(); skippedParameterKinds is now documented as reserved for Context parameters only (FUTURE-02), with the behavioural change (extractor no longer pushing ExtensionReceiver into it) deferred to 06-04"
  - "Scala3DefDef.receiverParam requires hasParamClause=true -- a Kotlin-derived extension function is always fully parenthesized; the parens-free shape is explicitly refused"

requirements-completed: []  # EXT-01/EXT-02 deliberately remain Pending -- this plan changes data shape only

# Metrics
duration: 42min
completed: 2026-08-26
---

# Phase 06 Plan 02: Extension-function model fields Summary

**Added `KFunctionDecl.extensionReceiver` and `Scala3DefDef.receiverParam` as pure additive, defaulted model fields — both reusing their sibling value-parameter types verbatim — with collision and parenthesization invariants, closing the data-shape gap 06-03/06-04/06-05 build against in wave 2.**

## Performance

- **Duration:** 42 min
- **Started:** 2026-08-26T09:59:00Z (approx.)
- **Completed:** 2026-08-26T10:41:00Z (approx.)
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments
- `KFunctionDecl.extensionReceiver: KValueParam? = null` plus `isExtension` computed property, with a name-collision invariant against `valueParameters`; `isOutOfScope`'s definition is byte-for-byte unchanged
- `Scala3DefDef.receiverParam: Scala3Param? = null` plus `isExtension` computed property, with a `hasParamClause` invariant (a receiver always needs its own EMPTYCLAUSE/SPLITCLAUSE-framed clause) and a name-collision invariant against `params`
- Both files' KDoc extended with the Phase 6 evolution narrative and (Scala3Tree.kt) the exact measured PARAM/SPLITCLAUSE/EMPTYCLAUSE/EXTENSION grammar from 06-01's `ExtensionGroundTruthTest`
- `KPropertyDecl` annotated to record that Kotlin extension properties remain unrepresented and out of scope, so a future reader does not conflate the two constructs
- Zero edits needed at any existing Phase 3/4/5 construction site across `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-gradle-plugin` — proven by a full green build of all five modules plus `checkModelPurity`

## Task Commits

Each task was committed atomically (TDD: tests written first per this project's discipline, verified failing to compile, then made to pass):

1. **Task 1: KFunctionDecl.extensionReceiver** - `0daec6c` (feat)
2. **Task 2: Scala3DefDef.receiverParam** - `e0aeb36` (feat)

**Plan metadata:** (this commit, docs: complete plan)

## Files Created/Modified
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `KFunctionDecl.extensionReceiver`/`isExtension`, collision invariant, KDoc updates
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt` — 5 new tests covering construction, default, collision rejection, and the `isOutOfScope` interaction with a represented receiver vs. a Context parameter
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — `Scala3DefDef.receiverParam`/`isExtension`, both invariants, measured-grammar KDoc
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt` — 4 new tests covering construction, default, the `hasParamClause=false` rejection, and the name-collision rejection

## Decisions Made
- Followed the plan's literal field placement and invariant wording exactly — no design decisions required beyond what 06-RESEARCH.md and the plan's own `<interfaces>`/`<action>` blocks already settled.

## Deviations from Plan

None — plan executed exactly as written. Both tasks' TDD RED step was confirmed by a real compile failure (`No parameter with name 'extensionReceiver' found` / equivalent for `receiverParam`) before the corresponding production code was added.

## Issues Encountered

One infrastructure flake, not caused by this plan's changes: an intermediate full-downstream-gate run (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test`) hit a `java.io.EOFException` inside `:kettle-tasty-emitter:test`'s Gradle test worker after 34 of its tests had already passed — consistent with resource contention against the parallel 06-01 plan's own concurrent Gradle daemon/test runs in the same working tree (confirmed by `ps aux` showing multiple live Gradle daemons and JVM test workers at the time). Re-running `:kettle-tasty-emitter:test` alone passed clean; a subsequent full five-module gate plus `checkModelPurity` then passed clean end-to-end.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- `KFunctionDecl.extensionReceiver` and `Scala3DefDef.receiverParam` are ready for 06-03 (pickler: SPLITCLAUSE/EMPTYCLAUSE/EXTENSION emission), 06-04 (extractor: read `IrParameterKind.ExtensionReceiver` off real Kotlin IR and stop routing it into `skippedParameterKinds`), and 06-05 (mapper: wire `KFunctionDecl.extensionReceiver` into `Scala3DefDef.receiverParam`)
- `EXT-01`/`EXT-02` deliberately remain `[ ]` Pending in REQUIREMENTS.md per this plan's own scope — only 06-06, after a full green two-leg real-pipeline downstream gate, may close them
- No blockers for wave 2

---
*Phase: 06-extension-functions-objects*
*Completed: 2026-08-26*

## Self-Check: PASSED

- FOUND: kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
- FOUND: kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
- FOUND: .planning/phases/06-extension-functions-objects/06-02-SUMMARY.md
- FOUND commit: 0daec6c
- FOUND commit: e0aeb36
