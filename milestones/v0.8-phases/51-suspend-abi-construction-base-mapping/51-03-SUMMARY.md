---
phase: 51-suspend-abi-construction-base-mapping
plan: 03
subsystem: kettle-tasty-emitter
tags: [tasty-emitter, runtime-backing, suspend, coroutines, asm, bytecode]

# Dependency graph
requires:
  - phase: 51-01
    provides: "Scala3DefDef.isSuspend/trailingUsingParam, Scala3TreePickler's orTypePicked/trailing-using-clause DEFDEF assembly, VarargOverloadDisambiguation.descriptorsOf's suspend-aware Object-return+trailing-Continuation descriptor computation"
  - phase: 51-02
    provides: "KotlinToScala3Mapper.KFunctionDecl.map gates isSuspend/trailingUsingParam Scala3DefDef construction, UnsupportedConstruct.SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING refusal"
provides:
  - "RuntimeBackingKind.SUSPEND_FORWARD -- a named classification, sidecar-round-trippable, for a suspend function's own real forwarder"
  - "RuntimeBackingSpec.suspendForwarders -- a List<Forwarder> field, threaded through every facadeForwarders() call site, reusing the unmodified Forwarder shape (51-03's own Task 1 measurement found it already sufficient)"
  - "SuspendRuntimeBacking.verify -- real-host descriptor verification for a suspend forwarder, modeled on DefaultForwarderRuntimeBacking.verify, every skip reason 'suspend forwarder'-prefixed"
  - "ModuleFacadeRuntimeBacking.apply now processes spec.suspendForwarders with a dedicated loop, reusing the existing loadArgs/INVOKESTATIC|INVOKEVIRTUAL/emitReturn body-emission shape unchanged"
affects: [51-04-phase-close]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A suspend forwarder is body-emitted through the IDENTICAL loadArgs/INVOKESTATIC|INVOKEVIRTUAL/emitReturn mechanism every other ordinary Forwarder already uses -- the only real difference is a DISTINCT, separately-verified/prefixed classification (RuntimeBackingKind.SUSPEND_FORWARD + SuspendRuntimeBacking.verify), not new emission logic"
    - "Sidecar 'forwarder'/'suspendforwarder' directives share one Forwarder-line format, refactored into shared forwarderLine (render) / parseForwarder (parse) helpers rather than duplicated"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/SuspendRuntimeBacking.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendRuntimeBackingTest.kt

key-decisions:
  - "Task 1's own measurement (real, run BEFORE any wiring change) found the pre-existing, unmodified Forwarder/ModuleFacadeRuntimeBacking mechanism ALREADY emits a correct suspend forwarder body with zero new emission code -- a suspend ABI is just one extra trailing reference parameter and an Object return, both already carried in the forwarder's own descriptor by 51-01's suspend-aware VarargOverloadDisambiguation.descriptorsOf. This measured conclusion drove Task 2's entire scope down to a thin, distinctly-NAMED classification (SUSPEND_FORWARD kind + suspendForwarders list + a separately-prefixed verify step) rather than new bytecode-emission logic."
  - "suspendForwarders is threaded through ALL FOUR RuntimeBackingSpec construction call sites that invoke facadeForwarders() (top-level/object facade, data-class companion facade, plain-class companion facade, standalone nested singleton), not only the two the plan text named -- omitting the other two would have silently dropped suspend forwarders for a companion of a plain class or a standalone nested singleton, both squarely within this phase's own 'object/companion members' scope."
  - "RuntimeBackingPass.kt's own exhaustive `when (spec.kind)` needed a new SUSPEND_FORWARD branch purely to keep the Kotlin compiler happy (a non-exhaustive enum `when` statement is a hard compile ERROR in this project's Kotlin version, not merely a warning) -- implemented as a safe, located no-op skip, since no spec this phase constructs ever carries kind=SUSPEND_FORWARD as its own `spec.kind` (a suspend forwarder lands on `spec.suspendForwarders` on a MODULE_FACADE spec instead). Reserved for a future Phase 53 direct-root-patch kind."

requirements-completed: []  # SUSPEND-02 bookkeeping deferred to 51-04 per this plan's own <output> instruction -- NOT ticked here

# Metrics
duration: 35min
completed: 2026-09-24
---

# Phase 51 Plan 03: Suspend ABI Construction — Base Mapping (runtime backing) Summary

**`RuntimeBackingKind.SUSPEND_FORWARD` + `RuntimeBackingSpec.suspendForwarders`, backed by a real ASM-verified `SuspendRuntimeBacking.verify` step, reusing the pre-existing `Forwarder`/`ModuleFacadeRuntimeBacking` body-emission mechanism completely unchanged — a measured, not assumed, thin classification.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-09-24T13:52:00+02:00
- **Completed:** 2026-09-24T14:27:00+02:00
- **Tasks:** 2
- **Files modified:** 3 (main) + 1 (test) + 1 (main, new)

## Accomplishments
- **Task 1 (measurement, not assumption):** A real, hand-built `isSuspend`/`trailingUsingParam` `Scala3DefDef` was routed through the CURRENT, genuinely-unmodified `RuntimeBackingSpec.allFor` -> `ModuleFacadeRuntimeBacking.apply` pipeline. Measured: `VarargOverloadDisambiguation.descriptorsOf` (51-01) already computes the exact real suspend descriptor for both the facade and host side with zero divergence, and the existing verify-then-emit loop accepts it and emits a correct forwarder body with ZERO new code — proven by a real reflective invocation through a freshly loaded facade class plus a clean `CheckClassAdapter.verify` pass. This measured conclusion (not an assumption) determined Task 2's entire scope.
- **Task 2 (SC2):** `RuntimeBackingKind.SUSPEND_FORWARD` now exists as a named, sidecar-round-trippable enum value; `RuntimeBackingSpec.suspendForwarders: List<Forwarder>` is threaded through every `facadeForwarders()` call site; a new `SuspendRuntimeBacking.verify`, modeled directly on `DefaultForwarderRuntimeBacking.verify`, checks a suspend forwarder's real host name+descriptor+staticness before any bytecode is emitted, with every skip reason `"kettle: suspend forwarder ..."`-prefixed so a suspend-specific mismatch is diagnosable as such in a build log. `ModuleFacadeRuntimeBacking.apply` gained a dedicated `spec.suspendForwarders` loop reusing the pre-existing `loadArgs`/`INVOKESTATIC`/`INVOKEVIRTUAL`/`emitReturn` shape verbatim.

## Task Commits

Each task was committed atomically:

1. **Task 1: Measure whether the ordinary Forwarder/ModuleFacadeRuntimeBacking mechanism already suffices for a suspend forwarder** - `b1022884` (test)
2. **Task 2: Wire RuntimeBackingKind.SUSPEND_FORWARD + suspendForwarders, informed by Task 1's measurement (SC2)** - `353eb575` (feat, TDD RED->GREEN)

**Plan metadata:** (this commit)

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/SuspendRuntimeBacking.kt` - suspend-specific ASM real-host descriptor verification, modeled on `DefaultForwarderRuntimeBacking.verify`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - `RuntimeBackingKind.SUSPEND_FORWARD` + `KIND_SUSPEND_FORWARD` sidecar token (both `render`/`parse` `kind` mappings); `suspendForwarders: List<Forwarder>` field, threaded through all four `facadeForwarders()` call sites; `facadeForwarders()`'s `methodForwarders` block excludes `isSuspend` defs into a new, parallel `suspendForwarders` block; new `"suspendforwarder"` sidecar directive (shared `forwarderLine`/`parseForwarder` helpers, refactored out of the pre-existing `"forwarder"` directive's own logic)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` - new `spec.suspendForwarders` processing loop, verified via `SuspendRuntimeBacking.verify` first, then emitted through the SAME `loadArgs`/`INVOKESTATIC`/`INVOKEVIRTUAL`/`emitReturn` shape `spec.forwarders`' own loop already uses
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` - a new, safe no-op `RuntimeBackingKind.SUSPEND_FORWARD` branch in the exhaustive `when (spec.kind)` dispatch (see Deviations)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendRuntimeBackingTest.kt` - Task 1's measurement test (updated in Task 2 to look up its forwarder across the newly-split `forwarders`/`suspendForwarders` lists) plus 5 Task 2 tests: correct emission via the new classification, a deliberately-broken-descriptor negative control (suspend-specific skip reason, never a crash, never emitted), an ordinary forwarder's non-interference, and two sidecar round-trip proofs (bare `SUSPEND_FORWARD` kind; `suspendForwarders` alongside ordinary `forwarders`)

## Decisions Made
- Task 1's real measurement (not an assumption) drove Task 2's scope down to a thin classification layer — see key-decisions above.
- `suspendForwarders` wired through all four `facadeForwarders()` call sites, not only the two the plan text explicitly named — see key-decisions above.
- `RuntimeBackingPass.kt`'s exhaustive `when` needed a defensive `SUSPEND_FORWARD` branch to compile at all — see Deviations below.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `RuntimeBackingPass.kt`'s exhaustive `when (spec.kind)` failed to compile after adding the new enum value**
- **Found during:** Task 2, first `compileKotlin` run after adding `RuntimeBackingKind.SUSPEND_FORWARD`
- **Issue:** `RuntimeBackingPass.kt:48`'s `when (spec.kind) { ... }` (a plain statement, not an expression) is exhaustiveness-checked as a hard compile ERROR in this project's Kotlin version, not merely a warning — `'when' expression must be exhaustive. Add the 'SUSPEND_FORWARD' branch or an 'else' branch.` This file was not in the plan's own Task 2 file list.
- **Fix:** Added a `RuntimeBackingKind.SUSPEND_FORWARD ->` branch that appends a located, human-readable skip reason and does nothing else — safe, since no spec this phase (51) ever constructs carries this as its own `spec.kind` (a suspend forwarder lands on `spec.suspendForwarders` on a `MODULE_FACADE` spec instead). Reserved as an explicit hook for a future Phase 53 direct-root-patch kind.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt`
- **Verification:** `./gradlew :kettle-tasty-emitter:compileKotlin` green; full `:kettle-tasty-emitter:test` suite green (518/518 including the new tests)
- **Committed in:** `353eb575` (Task 2)

**2. [Rule 1 - Bug] Task 1's own measurement test needed updating once Task 2's classification change landed**
- **Found during:** Task 2, running the full `:kettle-tasty-emitter:test` suite per this plan's own overall `<verification>` command
- **Issue:** Task 1's committed measurement test asserted `spec.forwarders.single { it.name == "answer" }` — valid against the PRE-Task-2 code it measured, but Task 2's own `facadeForwarders()` change now routes an `isSuspend` def into `spec.suspendForwarders` instead, so the assertion started throwing `NoSuchElementException`.
- **Fix:** Updated the lookup to `(spec.forwarders + spec.suspendForwarders).single { ... }`, which stays a valid regression proof of the same descriptor fact regardless of which list the (unchanged) `Forwarder` value now lives in.
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendRuntimeBackingTest.kt`
- **Verification:** `SuspendRuntimeBackingTest` full suite green (6/6); full `:kettle-tasty-emitter:test` suite green
- **Committed in:** `353eb575` (Task 2, since the fix landed in the same file the task's own new tests were added to)

---

**Total deviations:** 2 auto-fixed (1 blocking compile error, 1 bug in this plan's own prior-task test caused by this task's later change)
**Impact on plan:** Both fixes were necessary correctness fixes discovered and fixed within Task 2, before its own commit. No scope creep; Task 1's own measurement conclusion is unaffected (the same descriptor fact, same forwarder value, just reclassified into a new list as Task 2 itself intended).

## Issues Encountered
None beyond the two auto-fixed issues above (documented there in full since they were genuine implementation/compile issues, not pre-existing problems).

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `kettle-tasty-emitter` now carries a fully-wired, real-ASM-verified suspend forwarder mechanism for top-level/object/companion-member suspend functions: `RuntimeBackingKind.SUSPEND_FORWARD` named and sidecar-round-trippable, `RuntimeBackingSpec.suspendForwarders` populated by `facadeForwarders()` for every relevant spec-construction call site, `SuspendRuntimeBacking.verify` gating real emission against the real compiled host class, `ModuleFacadeRuntimeBacking.apply` emitting a correct forwarder body via the pre-existing, unchanged `loadArgs`/`INVOKESTATIC`/`INVOKEVIRTUAL` mechanism.
- Still NO real end-to-end JVM execution proof through the FULL pipeline (`kettle-compiler-plugin`/`kettle-mapper`/real kotlinc/real scalac all together) — this plan's own scope was deliberately `kettle-tasty-emitter`-unit-level only (hand-built fixtures, hand-built ASM host stubs), per the plan's own `<objective>`. That full-pipeline proof is 51-04's job.
- The direct-dispatch (genuine class-body instance member) verification-only case remains explicitly NOT built here — left named and open for Phase 53, consistent with `51-RESEARCH.md`'s own scope clarification, and with `RuntimeBackingPass.kt`'s own new `SUSPEND_FORWARD` branch reserved as its future hook.
- Per this plan's own `<output>` instruction, `.planning/REQUIREMENTS.md` and `.planning/ROADMAP.md`'s Progress table were NOT touched, and no `gsd-tools requirements/roadmap/state`-mutating subcommand was invoked anywhere in this plan's execution — SUSPEND-02 bookkeeping remains deferred to 51-04.
- No blockers.

---
*Phase: 51-suspend-abi-construction-base-mapping*
*Completed: 2026-09-24*

## Self-Check: PASSED

All 6 referenced files and both referenced commit hashes (`b1022884`, `353eb575`) verified present.
