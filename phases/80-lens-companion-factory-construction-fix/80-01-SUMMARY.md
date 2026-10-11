---
phase: 80-lens-companion-factory-construction-fix
plan: 01
subsystem: testing
tags: [asm, bytecode, kotlin, scala3, http4k, reflection, module-facade]

# Dependency graph
requires: []
provides:
  - "Live measurement confirming Path$'s real super_class is still java/lang/Object post-40.1, and that Path.of(...) throws NoSuchMethodError at real JVM execution -- converting 80-RESEARCH.md's prediction into fact"
  - "A permanent RED real-http4k acceptance test (Http4kConsumerProofTest) for Path.of(...), ready to flip GREEN once the fourth resolution tier is wired in"
  - "ClassFileEditor.SuperCtorArg.HostPrivateField, proven at real-ASM + real-JVM level against a BiDiPathLensSpec-shaped fixture -- the fix mechanism Plan 02 will wire into ModuleFacadeRuntimeBacking.getterSourcedSuperInit"
affects: [80-02, 80-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "SuperCtorArg.HostPrivateField: GETSTATIC host.INSTANCE, Class.getDeclaredField, setAccessible(true), Field.get, CHECKCAST -- no try/catch, since a missing field would surface loudly as ExceptionInInitializerError, never fabricate a value"
    - "Diagnostic-only println (PATHOF-MEASUREMENT prefix) captured by JUnit's own XML report, instead of a new *Evidence recorder, for a one-off live measurement"

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt

key-decisions:
  - "Live re-measurement confirmed 80-RESEARCH.md's prediction exactly: Path$ superName is java/lang/Object, Path.of(...) throws NoSuchMethodError, on both Scala matrix legs (3.9.0, 3.3.8) -- research premise validated, not assumed"
  - "Open Question 3 side-measurement: Header$/FormField$/Query$ already report superName org/http4k/lens/BiDiLensSpec (already fixed by QUERYFACADE-01); Cookie$ has no module-facade entry in the derived jar at all (<absent>) -- worth a closing-plan footnote, not a new gap, since Cookie's construction path was never exercised by this phase's own scope"
  - "Chose candidate (A) from research (reflection-based private-field read inside the module's own <init>) -- the spike found zero blockers (no VerifyError/IllegalAccessError/InaccessibleObjectException), so candidate (B) (augmenting BiDiPathLensSpec.class with a synthetic accessor) is not needed"

patterns-established:
  - "HostPrivateField is a fourth, last-resort SuperCtorArg tier: real getter > access$...$p bridge > [HostPrivateField]; Plan 02 must preserve this precedence per-parameter when wiring it into getterSourcedSuperInit's candidate pool"

requirements-completed: []

# Metrics
duration: 25min
completed: 2026-10-11
---

# Phase 80 Plan 01: Live Measurement + Isolated HostPrivateField Spike Summary

**Confirmed live (not predicted) that Path$ still extends java/lang/Object and throws NoSuchMethodError, locked in a permanent RED acceptance test; then proved, at real-ASM + real-JVM level, that a reflective private-field read inside a module's own `<init>` can source BiDiPathLensSpec's otherwise-inaccessible LensSet argument.**

## Performance

- **Duration:** ~25 min
- **Started:** 2026-10-11T15:10:00Z (approx.)
- **Completed:** 2026-10-11T15:36:00Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments
- Converted 80-RESEARCH.md's HIGH-confidence static prediction into a live, measured fact: the derived `org/http4k/lens/Path$.class`'s real `super_class` is `java/lang/Object` (not `BiDiPathLensSpec`), and a real Scala 3 consumer calling `Path.of("id", "", emptyMap())` throws `NoSuchMethodError` at real JVM execution -- on both Scala matrix legs.
- Locked that symptom in as a permanent, RED-first acceptance test (`Http4kConsumerProofTest`), modeled directly on the already-GREEN `QueryFacadeProofTest`-style test, with an anti-fabrication `sameSet` reference-identity check built in from the start.
- Proved, in total isolation from any production resolution-logic change, that a reflective private-field read emitted directly inside a synthesized module's own `<init>` -- before `INVOKESPECIAL super(...)` -- verifies, loads, and executes correctly on a real JVM against a hand-built fixture shaped exactly like `BiDiPathLensSpec` (private field, zero getter, zero `access$` bridge). Zero blockers found, so Plan 02 can proceed directly with the reflection-based mechanism (candidate A), skipping the more invasive cross-unit-write fallback (candidate B).
- Diagnostic side-measurement (Open Question 3): `Header$`/`FormField$`/`Query$` already report `superName=org/http4k/lens/BiDiLensSpec` (QUERYFACADE-01 already covers them); `Cookie$` has no module-facade entry in the derived jar at all.

## Task Commits

Each task was committed atomically (both are RED-then-GREEN TDD tasks):

1. **Task 1: Live re-measurement of Path$ + RED-first real-http4k Path.of acceptance test** - `03d079df` (test, RED, permanent)
2. **Task 2a: Failing reflective private-field super-ctor argument tests (fixtures + Test A/B)** - `c0280629` (test, RED)
3. **Task 2b: HostPrivateField super-ctor argument implementation** - `6a40e013` (feat, GREEN)

_Task 1 is a permanent acceptance test and is intentionally left RED at the end of this plan -- it will flip GREEN once Plan 02 wires `HostPrivateField` into `getterSourcedSuperInit`._

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` - new permanent acceptance test `` `the derived http4k Path facade really extends BiDiPathLensSpec and Path of executes on a real JVM` ``, asserting `Path$`'s real `super_class` and real-JVM execution of `Path.of(...)`, with a diagnostic-only `PATHOF-MEASUREMENT` println (no new evidence recorder)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` - new `SuperCtorArg.HostPrivateField` data class (refuses primitive descriptors eagerly) and its `<init>`-emission branch (reflective `Field.get`, `CHECKCAST`, no try/catch)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt` - `privBaseFixtureBytes`/`privHostFixtureBytes` (mirroring `BiDiPathLensSpec`/`Path`'s real shape) plus two new tests proving the reflective read loads/executes/copies by reference identity, and that a primitive descriptor is refused

## Decisions Made
- Live measurement confirmed the research's prediction exactly (`java/lang/Object` superName, `NoSuchMethodError` on execution) on both Scala matrix legs -- the plan's Task 1 gate ("if superName is already `BiDiPathLensSpec`, stop") did not fire; proceeded as planned.
- The isolated spike found zero blockers for the reflection-based mechanism (candidate A from research): no `VerifyError`/`IllegalAccessError`/`InaccessibleObjectException`. The plan's Task 2 spike gate ("if blocked, stop and flag the augmented-accessor fallback as an architectural decision") did not fire either -- candidate (A) is confirmed viable and is what Plan 02 should wire in.
- Used plain `derive(tmp)` (not `deriveRecording`) and a diagnostic `println` for the one-off Path measurement, per the plan's explicit instruction not to add a new evidence recorder or Gradle wiring.

## Deviations from Plan

None - plan executed exactly as written. Both tasks' gates (Task 1's "premise might be wrong" check, Task 2's "spike might be blocked" check) were evaluated and did not fire; no Rule 1-4 deviations were needed.

## Issues Encountered
None. Both RED phases failed for the expected reason (missing acceptance criterion / unresolved reference), and both GREEN phases passed on the first implementation attempt with zero test-assertion edits.

**Unrelated observation (not a deviation of this plan's own work):** during this session, a separate, concurrent process committed `42430c0e` (`style: reformat docs/FEATURE_PARITY.md tables`), resolving the pre-existing uncommitted `docs/FEATURE_PARITY.md` edit noted in this session's initial `git status`. This plan's own commits (`03d079df`, `c0280629`, `6a40e013`) each used explicit pathspecs and touched only this plan's own three files -- confirmed via `git show --stat` on each. Flagging for the orchestrator's awareness only, since `config.json` has `parallelization: true` and this suggests another concurrent plan/session touched the same working tree.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plan 02 can proceed directly to wiring `HostPrivateField` into `ModuleFacadeRuntimeBacking.getterSourcedSuperInit` as a fourth, last-resort candidate tier (real getter > `access$...$p` bridge > `HostPrivateField`), per-parameter, per Pitfall 3's precedence requirement.
- Plan 01's own `Http4kConsumerProofTest` acceptance test stays RED until Plan 02's wiring lands -- it is the exact test Plan 02/03 should re-run to confirm GREEN.
- `pre-phase base: fe73d7818f863aec4cb821dee42cc437de817815` (recorded for Plan 03's own pre-existing-failure reproduction, per this plan's Task 1 step 1).
- REQUIREMENTS.md's `PATHOF-01` is deliberately left untouched (still Pending) -- this plan's own `requirements-completed` frontmatter field is empty, per this project's own multi-plan bookkeeping discipline (only the closing plan ticks it).
- Cookie$'s `<absent>` module-facade finding (Open Question 3) is new information worth a one-line footnote in the closing plan's gate evidence, though it is out of this phase's own frozen scope (ROADMAP names only `Path.of(...)`).

## Live Measurement Record (both Scala matrix legs)

```
pre-phase base: fe73d7818f863aec4cb821dee42cc437de817815

Scala matrix leg: 3.9.0
Path$ superName: java/lang/Object
Path$ declared methods: <clinit>()V, <init>()V, apply(Lkotlin/jvm/functions/Function1;)Ljava/lang/String;,
  equals(Ljava/lang/Object;)Z, fixed(Ljava/lang/String;)Lorg/http4k/lens/PathLens;,
  invoke(Lkotlin/jvm/functions/Function1;)Ljava/lang/String;
Open Question 3 (diagnostic only): Header=org/http4k/lens/BiDiLensSpec, Cookie=<absent>,
  FormField=org/http4k/lens/BiDiLensSpec, Query=org/http4k/lens/BiDiLensSpec
d.skipped entries mentioning 'Path': []
compile.success=true errorCount=0
execution: THREW java.lang.NoSuchMethodError:
  'org.http4k.lens.BiDiPathLens org.http4k.lens.Path$.of(java.lang.String, java.lang.String, java.util.Map)'

Scala matrix leg: 3.3.8
Path$ superName: java/lang/Object
(identical compile/execution outcome and Open Question 3 measurements as the 3.9.0 leg above)

SC2 statement (from live measurement): same companion-backing mechanism as QUERYFACADE-01
(resolveSuperInit's getter-sourced tier declines), new case: BiDiPathLensSpec's LensSet parameter
has zero getter/bridge candidates -- confirmed exactly as 80-RESEARCH.md predicted, now measured
live rather than assumed.
```

---
*Phase: 80-lens-companion-factory-construction-fix*
*Completed: 2026-10-11*

## Self-Check: PASSED
- FOUND: .planning/phases/80-lens-companion-factory-construction-fix/80-01-SUMMARY.md
- FOUND commit: 03d079df (test(80-01): add failing real-http4k Path.of facade acceptance test)
- FOUND commit: c0280629 (test(80-01): add failing reflective private-field super-ctor argument tests)
- FOUND commit: 6a40e013 (feat(80-01): add HostPrivateField super-ctor argument to moduleClass)
