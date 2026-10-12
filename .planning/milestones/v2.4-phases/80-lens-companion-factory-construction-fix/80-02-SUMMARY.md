---
phase: 80-lens-companion-factory-construction-fix
plan: 02
subsystem: testing
tags: [asm, bytecode, kotlin, scala3, http4k, reflection, module-facade]

# Dependency graph
requires:
  - phase: 80-01
    provides: "ClassFileEditor.SuperCtorArg.HostPrivateField, proven at real-ASM + real-JVM level; the RED real-http4k Path.of acceptance test"
provides:
  - "getterSourcedSuperInit's fourth, last-resort per-parameter candidate tier: a real private instance field on the host's own superclass chain, consulted only when a reference-typed parameter has zero accessible getter/access$ bridge candidates"
  - "Real http4k Path.of(...) acceptance test flipped GREEN on both Scala matrix legs (3.9.0, 3.3.8): Path$ now extends BiDiPathLensSpec, Path.of executes on a real JVM returning path|id|sameSet=true"
  - "Confirmed, on both legs, zero regression of the Query getter-sourced tier (QUERYFACADE-01) and the Arrow Option marker-ctor path"
affects: [80-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Per-parameter super-ctor-arg resolution precedence, explicit in code: real accessible getter/bridge (pool, exactly one match) > private field (zero accessible matches AND reference-typed) > decline; ambiguous or primitive always declines, never falls through to the private-field tier"
    - "visitField override added alongside the existing visitMethod override in the SAME chain-walk ClassVisitor, collecting non-static/non-synthetic private fields into a separate list never mixed into the main accessible pool -- keeps the two tiers' candidate sets structurally distinct"

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt

key-decisions:
  - "Implemented exactly as planned: SuperCtorArgCandidate.PrivateField, a separate privateFields list from a new visitField override, and explicit per-parameter precedence logic (accessible.size==1 -> accessible; accessible.isEmpty() && reference-typed -> single matching private field or decline; anything else -> decline). No Rule 4 architectural escalation was needed -- the real-http4k test flipped GREEN on the first implementation attempt with zero further diagnosis required."
  - "Reused the existing specBaseBytes/specFixtureBytes fixtures via a new withAccessor: Boolean = true parameter rather than duplicating them, per the plan's explicit instruction and this project's own anti-duplication discipline."

patterns-established:
  - "The fourth SuperCtorArg tier (HostPrivateField) is now fully wired end-to-end: Plan 01 built and proved the ASM/JVM mechanism in isolation; Plan 02 wired it into the real resolution path with correct per-parameter precedence below both the getter and the bridge tiers."

requirements-completed: []

# Metrics
duration: 16min
completed: 2026-10-11
---

# Phase 80 Plan 02: Private-Field Super-Ctor Fallback Summary

**Added a fourth, last-resort per-parameter candidate tier to `getterSourcedSuperInit` -- a real private instance field read reflectively when a parent ctor parameter has no accessible getter or `access$get` bridge -- flipping the real http4k `Path.of(...)` acceptance test GREEN on both Scala 3 matrix legs (`Path$` now extends `BiDiPathLensSpec`), with zero regression of the Query/Arrow paths.**

## Performance

- **Duration:** ~16 min
- **Started:** 2026-10-11T15:43:00Z (approx.)
- **Completed:** 2026-10-11T15:52:14Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments
- Added `SuperCtorArgCandidate.PrivateField` and a `visitField` override alongside the existing chain-walk `visitMethod` override, collecting real non-static/non-synthetic private instance fields into a separate `privateFields` list, structurally kept apart from the main getter/bridge `pool`.
- Replaced the single `pool.singleOrNull { ... } ?: return null` per-parameter match with explicit three-way precedence: exactly one accessible getter/bridge candidate wins outright; zero accessible candidates for a reference-typed parameter falls back to a single matching private field (or declines on ambiguity); anything else (zero accessible candidates for a primitive, or more than one accessible candidate) still declines to plain `java.lang.Object`, unchanged.
- Flipped Plan 01's permanent RED acceptance test (`Http4kConsumerProofTest`'s `the derived http4k Path facade really extends BiDiPathLensSpec and Path of executes on a real JVM`) to GREEN on both Scala matrix legs (3.9.0, 3.3.8), with zero assertion edits -- `org/http4k/lens/Path$.class`'s real `super_class` is now `org/http4k/lens/BiDiPathLensSpec`, and a real Scala 3 consumer's `Path.of("id", "", emptyMap())` executes on a real JVM returning `path|id|sameSet=true` (genuinely copied `LensSet` state, proven by reference identity, never fabricated).
- Confirmed, on both legs, zero regression: the Query getter-sourced facade test (`the derived http4k Query facade really extends BiDiLensSpec and executes on a real JVM`) and the Arrow `Option lookupGreeting matches Some and the real Arrow None` marker-ctor test both stayed green.

## Task Commits

Each task was committed atomically (RED-then-GREEN TDD):

1. **Task 1: RED-first unit pins for the private-field tier** - `4ff726b2` (test, RED)
2. **Task 2: Implement the private-field fallback; flip real-http4k Path.of GREEN on both legs** - `0e96d46c` (fix, GREEN)

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` - `SuperCtorArgCandidate.PrivateField`; a `visitField` override in the chain-walk visitor collecting real private instance fields into a separate `privateFields` list; per-parameter resolution rewritten with explicit precedence (accessible pool match > private-field fallback for reference types with zero accessible matches > decline); KDoc updated on both the sealed interface and `getterSourcedSuperInit` to describe the new third candidate kind and its precedence
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt` - `withAccessor: Boolean = true` parameter added to `specBaseBytes`/`specFixtureBytes` (reusing the existing SpecBase/SpecRoot/Q fixtures for both the bridge and private-field tiers); `initMethodInsnsOf` helper; four new tests (`PRIVATEFIELD --` happy path with an `assertSame` identity check on the real `fn` field; `PRECEDENCE --` bridge-wins-over-reflection guard; two `DECLINE --` guard pins for ambiguous private fields and primitive parameters) plus their `twinParentBytes`/`twinHostBytes`/`primParentBytes`/`primHostBytes` fixtures

## Decisions Made
- Implemented exactly per plan: no Rule 4 architectural escalation was needed. The real-http4k Path.of test flipped GREEN on the very first implementation attempt (step 5 of Task 2), so step 6's "if it still fails, diagnose and add a RED pin in-band" branch never fired.
- Reused the existing `specBaseBytes`/`specFixtureBytes`/`specQSpec` fixtures via a new `withAccessor` parameter instead of duplicating them, per the plan's explicit instruction and this project's own anti-duplication discipline (see `feedback_kettle_code_duplication.md`).

## Deviations from Plan

None - plan executed exactly as written. Both tasks' TDD phases (RED then GREEN) behaved exactly as predicted: Task 1's RED run failed exactly one test (`PRIVATEFIELD --`) with the expected `java/lang/Object` message, and every other test (including the three guard pins) passed on the very first run; Task 2's implementation flipped all four Task-1 pins GREEN, the full `kettle-tasty-emitter` module GREEN, and the real-http4k Path/Query + Arrow Option regression sweep GREEN on both Scala matrix legs, all on the first attempt.

## Issues Encountered

None.

**Unrelated observation (not a deviation of this plan's own work):** `git status` at both the start and end of this plan's execution showed pre-existing, uncommitted edits to `docs/USAGE.md`, `examples/coroutines-showcase/README.md`, and `examples/feature-showcase/README.md` -- none touched by this plan's own tasks. This plan's own two commits (`4ff726b2`, `0e96d46c`) each used explicit pathspecs and `git show --stat` confirms each touched exactly one file, its own. Flagging for the orchestrator's awareness only, consistent with Plan 01's own similar observation and this repo's `parallelization: true` config.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plan 03 (closing) can proceed: SC1 (real Scala 3 consumer constructs `Path.of(...)` on a real JVM, no `NoSuchMethodError`) and the GREEN half of SC3 are both measured-confirmed on both Scala matrix legs, with the Query (QUERYFACADE-01) and Arrow marker-ctor paths provably unregressed.
- `PATHOF-01` is deliberately left `[ ]` Pending in `REQUIREMENTS.md` -- this plan's own `requirements-completed` frontmatter field is empty, per this project's own multi-plan bookkeeping discipline (only the closing plan, 80-03, ticks it).
- Both Open Question 3 diagnostic measurements (from Plan 01, re-confirmed identically here on both legs) stand: `Header$`/`FormField$`/`Query$` already report `superName=org/http4k/lens/BiDiLensSpec` (QUERYFACADE-01's own prior fix); `Cookie$` has no module-facade entry in the derived jar at all (`<absent>`) -- out of this phase's own frozen scope, worth a one-line footnote in Plan 03's own gate evidence.
- Full `PATHOF-MEASUREMENT` blocks for both Scala legs are recorded below for Plan 03's own gate-evidence citation.

## Live Measurement Record (both Scala matrix legs, post-fix)

```
Scala matrix leg: 3.9.0
Path$ superName: org/http4k/lens/BiDiPathLensSpec
Path$ declared methods:
  <clinit>()V
  <init>()V
  apply(Lkotlin/jvm/functions/Function1;)Ljava/lang/String;
  equals(Ljava/lang/Object;)Z
  fixed(Ljava/lang/String;)Lorg/http4k/lens/PathLens;
  invoke(Lkotlin/jvm/functions/Function1;)Ljava/lang/String;
Open Question 3 side-measurement (diagnostic only, never asserted):
  Header=org/http4k/lens/BiDiLensSpec
  Cookie=<absent>
  FormField=org/http4k/lens/BiDiLensSpec
  Query=org/http4k/lens/BiDiLensSpec
d.skipped entries mentioning 'Path' (must be empty): []
compile.success=true errorCount=0
SUCCEEDED: path|id|sameSet=true

Scala matrix leg: 3.3.8
Path$ superName: org/http4k/lens/BiDiPathLensSpec
(identical declared-methods, Open-Question-3, compile, and execution outcome as the 3.9.0 leg above)
SUCCEEDED: path|id|sameSet=true
```

---
*Phase: 80-lens-companion-factory-construction-fix*
*Completed: 2026-10-11*

## Self-Check: PASSED
- FOUND: .planning/phases/80-lens-companion-factory-construction-fix/80-02-SUMMARY.md
- FOUND commit: 4ff726b2 (test(80-02): add failing private-field super-init tier pins)
- FOUND commit: 0e96d46c (fix(80-02): source super-ctor args from private fields when no getter or bridge exists)
