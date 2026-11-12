---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 55
subsystem: mapper
tags: [value-class, suspend, default-parameters, name-mangling, unsupported-construct]
requires: [151-26, 151-11, 151-51]
provides:
  - suspend functions and members taking a value class (parameter or receiver) and a defaulted parameter derive and run, the reduced-arity overload calling kotlinc's mangled `name-hash$default` (Continuation-carrying descriptor)
affects: [151-13, 151-31]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendValueClassReturnMappingTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-55-*/
completed: 2026-11-12
---

# Phase 151 Plan 55: suspend + value class + default lift Summary

The last refusal of the suspend/value-class lane, `VALUE_CLASS` "takes or returns a value class AND has a
default-valued parameter" for `isSuspend`, is removed from `FunctionMapping.refuseCompoundingShapes`. No emitter
change was needed: the resolver written for the non-suspend case already carries the Continuation descriptor, so
`DefaultForwarderRuntimeBacking.kt` is untouched. The now-unused `valueClassInSignature` parameter of
`refuseCompoundingShapes` was dropped.

## Shapes

| Shape | Class | Fixture (plugin + `-jar`) |
|-------|-------|---------------------------|
| suspend top-level fn, value-class param + default, with and without the default | lifted | `unsup151-55-suspend-value-class-default` |
| same, genuinely suspending body (resumed on another thread, `completedOnReturn=false`) | lifted | same folder |
| suspend class member, value-class param + default | lifted | same folder |
| suspend extension on a value-class receiver + default (receiver-only and receiver+other param) | lifted | `unsup151-55-suspend-value-class-receiver-default` |
| suspend fn returning a primitive-root value class + value-class param + default | lifted (measured, see deviation 2) | `unsup151-55-suspend-value-class-return-default` |
| suspend fn returning a reference-root value class | still refused (SUSPEND_VALUE_CLASS_COMPOUNDING, pinned by existing 49 tests/fixture) | unchanged |

Controls (suspend default without value class; non-suspend value-class default) are the existing
`unsup151-26-value-class-default*` and suspend-default fixtures; their output is unchanged.

## RED / GREEN evidence

RED: with the flipped `SuspendMappingTest` case, `:kettle-mapper:test --tests '*SuspendMappingTest*'` failed 1 of 21,
at the `diagnostics.shouldBeEmpty()` assertion, i.e. the refusal itself (log `scratchpad/red.log`). GREEN: refusal
removed, same filter plus `*ValueClassMappingTest*` and `*Default*` pass. RED and GREEN ship in one commit per the
run instruction.

## Tests run

- `:kettle-mapper:test` (full module, worktree and base worktree at `dbeddcde`): 539 tests, 0 failures in both; the
  two flipped cases replace the two former "stays refused" cases one for one (parity).
- `PluginDeriveFixtureFactoryTest` with all other fixture folders parked outside the worktree (restored): the six
  `unsup151-55-*` fixtures pass on the real pinned compilers (Scala 3.9.0, force36 leg, kotlinc of the build) in both
  plugin and derived-jar mode, with `no-runtime-backing-skips`. Expected output hand-derived from Kotlin semantics
  (trivial arithmetic, `6.0|12.0|12.0|30.0|false:6.0|false:15.0`, `6.0|12.0|a:6.0|b:10.0`, `5.0|10.0`).
- Emitter not changed, so no emitter test or compile run.

## Deviations from Plan

**1. [Rule 3] Edit outside `files_modified`:** `SuspendValueClassReturnMappingTest.kt` pinned
"a suspend function with a value class and a default-valued parameter stays refused" (plan 49, a finished earlier
wave). It fails once the refusal is gone, so it was flipped in place to the positive shape (two boxed-return methods).

**2. Extra fixture pair for the return combination:** the plan allowed a fixture for the return combination only if
49 already lifted it; 49 lifted the primitive-root return and this plan's fixture proves the combination with a
default runs, so the old pin was flipped rather than kept as a control.

**3. Single commit** (RED+GREEN) per the run instruction.

## Entry audit (for plan 31)

Remaining production references of `UnsupportedConstruct.VALUE_CLASS` (nothing deleted here):
`CompanionSynthesis.kt:293`, `FunctionMapping.kt:309`, `Scala3TypeMapping.kt:251`, plus the declaration in
`UnsupportedFeature.kt:67`.

## Still fails after this lands

- Suspend returning a reference-root value class (SUSPEND_VALUE_CLASS_COMPOUNDING, plan 49 control).
- Abstract or interface suspend over a value class (plan 39 follow-up), unchanged.
- Non-suspend value-class shapes owned by plans 28-31 (vararg, bridges, generic, bare-T return, non-public ctor).

## CI-PENDING

- Pinned-CI run of the six `unsup151-55-*` fixtures (they passed locally on the build's pinned compilers).
- Real-library re-runs (kotest, arrow-fx suspend users): prediction only, not run.

## Self-Check: PASSED
