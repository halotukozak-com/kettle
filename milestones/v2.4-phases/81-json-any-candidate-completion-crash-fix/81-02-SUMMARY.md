---
phase: 81-json-any-candidate-completion-crash-fix
plan: 02
subsystem: testing
tags: [asm, bytecode, kotlin, scala3, tasty, companion, module-facade]

# Dependency graph
requires: []
provides:
  - "Confirmed (not assumed) that a Kotlin companion referenced by its own Companion name is correctly represented by declaring, inside the owner's Scala companion object, a member-less nested class named Companion plus a val of that nested type -- with ZERO change to Scala3TypeMapping, Scala3TreePickler, or any emitter production code"
  - "Confirmed, by real measurement, that research candidate B (redirect .Companion to the owner's own module type) would trade the compile crash for a NoSuchMethodError: a module-typed parameter erases to the module class (W$), not the companion class (W$Companion)"
  - "A permanent emitter-level acceptance test (CompanionHandleShapeAcceptanceTest) proving the shape at real-dotc level, both Scala matrix legs"
affects: [81-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A companion type-handle is a member-less Scala3ClassDef named 'Companion' with owner = the Witness-shaped Scala3TypeRef, placed in the owning Scala3ObjectDef's nestedClasses, PLUS a Scala3ValDef named 'Companion' of that same owner-qualified type placed in the object's values -- the pickler only emits a paired companion VALDEF/TYPEDEF$ when nestedObjects has a same-named entry, so this lone nested class adds no term member and the val cannot collide."

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionHandleShapeAcceptanceTest.kt
  modified: []

key-decisions:
  - "Candidate A (nested-class-plus-val companion handle) CONFIRMED viable at real-dotc level on both Scala matrix legs -- all 4 tests pass, zero model-shape adjustments needed from the plan's own as-specified shape."
  - "Candidate B (redirect .Companion to the owner's module type) CONFIRMED rejected by measurement, not merely argued: a plain `class B { def take(c: W.type): String = \"b\" }` erases `take` to descriptor `(Lkettle/consumer/W$;)Ljava/lang/String;` -- the module class, never the companion class -- so it cannot match the real http4k descriptor `json(Lorg/http4k/websocket/WsMessage$Companion;)`."
  - "Open Question 3 (whether CompanionFieldRuntimeBacking's FieldForwarder generalizes as-is) resolved by reading (not running) RuntimeBackingSpec.kt: fieldForwarders' fieldOwnerInternalName = companionOuterInternalName ?: host already computes the correct owner (the companion's outer class, e.g. Witness) for a companion-object value with jvmGetterName == null && jvmFieldName != null -- no FieldForwarder change needed. Plan 03's synthesized Scala3ValDef for the handle must set jvmGetterName = null, jvmFieldName = the real static field name (\"Companion\"), and a non-empty jvmOwnerInternalName for this path to fire."

patterns-established:
  - "Shape-spike-before-code discipline: all three Open Questions from 81-RESEARCH.md resolved by real dotc measurement and real source reading BEFORE Plan 03 touches any production mapper/pickler code."

requirements-completed: []

# Metrics
duration: ~25min (resumed/verified by orchestrator after a session-limit interruption; original agent dispatch had already produced the committed test file before being cut off)
completed: 2026-10-12
---

# Phase 81 Plan 02: Companion Type-Handle Shape Spike Summary

**Proved, at real-dotc level on both Scala matrix legs, that a Kotlin companion's own `Companion` name is correctly represented by a member-less nested class plus a `val` of that type inside the owner's Scala companion object -- and proved, by real measurement, why the research's alternative candidate (redirect to the module type) would only trade one crash for another.**

## Performance

- **Duration:** ~25 min
- **Completed:** 2026-10-12

## Accomplishments

- `CompanionHandleShapeAcceptanceTest.kt` hand-builds a two-unit TASTY model (`Witness` in one output dir,
  `WitnessUser` in another) where `Witness`'s companion object declares `nestedClasses = listOf(HANDLE_CLASS)`
  (a member-less `Companion` class owned by `Witness`) and `values = listOf(Scala3ValDef("Companion", HANDLE))`.
- **Test 1** (`a companion handle declared as a nested class plus a val compiles a cross-unit consumer`):
  a real Scala 3 consumer referencing `Witness.Companion` both as a type and as a value, calling an
  overloaded `WitnessUser.take`, compiles clean under `-Werror` on both legs.
- **Test 2** (`the consumer erases the companion handle to the real kotlinc companion class`): the compiled
  `P$.class` bytecode (read via ASM `ClassNode`) calls
  `kettle/emitted/companionref/WitnessUser.take(Lkettle/emitted/companionref/Witness$Companion;)Ljava/lang/String;`
  and reads the handle through `kettle/emitted/companionref/Witness$.Companion()Lkettle/emitted/companionref/Witness$Companion;`
  -- the exact JVM shapes kotlinc itself emits for a real companion.
- **Test 3** (`without the handle the same consumer fails on the Companion reference`): the SAME consumer
  against today's mapper output shape (no handle) fails with dotc's own real error text, synthetically
  reproducing the http4k crash:
  ```
  -- [E008] Not Found Error: .../P.scala:4:97
  type Companion is not a member of object kettle.emitted.companionref.Witness
  -- Error: .../P.scala:4:120
  Cannot resolve reference to type (kettle.emitted.companionref.Witness : kettle.emitted.companionref.Witness.type).Companion.
  The classfile defining the type might be missing from the classpath
  or the self type of (kettle.emitted.companionref.Witness : kettle.emitted.companionref.Witness.type) might not contain all transitive dependencies.
  -- Error: .../P.scala:5:71
  Cannot resolve reference to type (kettle.emitted.companionref.Witness : kettle.emitted.companionref.Witness.type).Companion.
  -- [E008] Not Found Error: .../P.scala:5:112
  value Companion is not a member of object kettle.emitted.companionref.Witness
  -- Error: .../P.scala:6:73
  Cannot resolve reference to type (kettle.emitted.companionref.Witness : kettle.emitted.companionref.Witness.type).Companion.
  5 errors found
  ```
- **Test 4** (`a module-typed parameter erases to the module class, not the kotlinc companion class`):
  a plain Scala probe with NO Kettle model at all (`object W; class B { def take(c: W.type): String = "b" }`)
  erases `take` to `(Lkettle/consumer/W$;)Ljava/lang/String;` -- confirming candidate B's module-typed
  redirect would produce a descriptor mismatch against the real `json(Lorg/http4k/websocket/WsMessage$Companion;)`,
  i.e. it would compile but then throw `NoSuchMethodError` at real JVM execution.

## Task Commits

1. **Task 1: Hand-built two-unit companion-handle shape spike (candidate A) with negative control** - `db454035` (test, all 4 tests GREEN)

## Files Created/Modified
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionHandleShapeAcceptanceTest.kt` - new permanent emitter-level acceptance test, 4 tests, zero production code touched (`git diff --stat HEAD~1 -- 'kettle-*/src/main'` is empty for this commit)

## Decisions Made

See `key-decisions` above. All three of 81-RESEARCH.md's Open Questions are now resolved by measurement:
- **Q1** (does the fix need to cover both type AND value position?): yes, and one mechanism (nested class + val) serves both — confirmed by Test 1's `viaType`/`viaValue` call sites both compiling.
- **Q2** (what's the correct cross-unit TASTY shape for an external reference to a companion's module type?): the existing owner-qualified `TYPEREF` chain `ownerQualified` already produces for shapes like `Either.Left` — no new TASTY shape needed, confirmed by Test 2's exact erased descriptors.
- **Q3** (does `CompanionFieldRuntimeBacking`/`FieldForwarder` need extending?): no — `fieldOwnerInternalName = companionOuterInternalName ?: host` in `RuntimeBackingSpec.kt`'s `fieldForwarders` already computes the correct owner for this shape, confirmed by reading (not running) the production source.

## Deviations from Plan

None — the plan's own spike gate resolved to `SPIKE VERDICT: candidate A confirmed` on the first attempt, with zero model-shape adjustments. Candidate B was measured and rejected exactly as the planner's own analysis predicted (not contradicted), so no `SPIKE NOTE` branch fired either.

**SPIKE VERDICT: candidate A confirmed**

## Issues Encountered

None technical. Execution/orchestration note: this plan's single task had already been completed and committed (`db454035`) by an earlier agent dispatch before a session-limit interruption cut that dispatch off before it could write this SUMMARY.md or do the STATE.md/ROADMAP.md bookkeeping. The orchestrator re-verified the existing commit against the plan's own acceptance criteria by re-running both Gradle invocations fresh (`--rerun`, both Scala matrix legs) rather than trusting the prior cached result, confirmed all 4 tests GREEN on both legs with the exact expected verbatim output, and completed this SUMMARY.md plus the STATE.md/ROADMAP.md bookkeeping directly — no rework of the already-correct test file was needed.

## User Setup Required

None.

## Next Phase Readiness

- Plan 03 can proceed directly to implementing the fix in `KotlinToScala3Mapper.mapTopLevelClass`: declare the member-less nested `Companion` class on the derived Scala companion object, plus a `val` of that type backed by the existing `FieldForwarder` mechanism (reused unchanged).
- `JSONCOMPLETION-01` deliberately left Pending in `REQUIREMENTS.md` — only the closing plan (81-04) ticks it.
- `Scala3TypeMapping.kt`/`Scala3TreePickler.kt` production code: confirmed untouched by this plan.

---
*Phase: 81-json-any-candidate-completion-crash-fix*
*Completed: 2026-10-12*

## Self-Check: PASSED
- FOUND: .planning/phases/81-json-any-candidate-completion-crash-fix/81-02-SUMMARY.md
- FOUND commit: db454035 (test(81-02): prove the companion type-handle TASTY shape against real dotc)
