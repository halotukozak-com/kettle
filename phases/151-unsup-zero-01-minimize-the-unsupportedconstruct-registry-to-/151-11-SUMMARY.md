---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 11
subsystem: mapper, runtime-backing
tags: [suspend, value-class, name-mangling, runtime-backing, unsupported-construct]
requires: [151-01, 151-07]
provides:
  - suspend functions, extensions, class members and object members taking a `@JvmInline` value class parameter or receiver derive and run, resolving kotlinc's mangled host name from the real class file
affects: [151-13]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/SuspendRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-11-*/
completed: 2026-11-12
---

# Phase 151 Plan 11: Suspend plus value-class lift Summary

The suspend + `@JvmInline` value class refusal is lifted for value-class PARAMETERS and RECEIVERS. A suspend
function over a value class resolves its kotlinc host method the same way an ordinary forwarder does: the real
class file is searched for the single `<name>-<hash>` method with the erased descriptor (hash never computed),
then the same suspend ABI tail applies (`Continuation` after the real parameters, `Object` return).

## What changed

- `FunctionMapping.kt`: the suspend + value-class arm of the compounding refusal now fires only when the
  function RETURNS a table-stakes value class. Measured: a suspend function's result travels boxed through
  `Continuation<T>` (`suspend fun ret(): Meters` compiles to `ret(Continuation<? super Meters>)Object`, not mangled,
  boxed result), so the erased underlying type the mapper would declare does not match the real result.
  Parameters and receivers erase exactly as for ordinary functions (`retp-uHc-G4U(double, Continuation)Object`).
- `SuspendRuntimeBacking`: `verify` became `resolve`, returning the real JVM host name. It reuses
  `ClassMemberTable.mangledCandidates` (the existing shared erased-descriptor scan; no new hashing or scan
  routine). A mangled forwarder first tries the declared name (the metadata front end already carries the real
  mangled name as `jvmMethodName`) and otherwise scans `<name>-*` against the erased host descriptor, exactly the
  rule the ordinary facade forwarder uses.
- `ModuleFacadeRuntimeBacking` (top-level, extension, object and companion suspend forwarders) emits the call
  against the resolved name; `RuntimeBackingPass.applySuspendForward` records the resolved name.
- `RuntimeBackingSpecBuilders`: class members are now eligible for the existing value-class erasure bridge when
  suspend; its descriptor comes from `VarargOverloadDisambiguation.descriptorsOf(...).host` (trailing
  `Continuation`, `Object` return). The bridge `INVOKEVIRTUAL`s the mangled member under the plain name TASTY
  calls.

## Tests

Mapper (`SuspendMappingTest`): added suspend value-class parameter (erased `Double`, mangled-host flag), suspend
extension on a value-class receiver, and the return control (still refused with `SUSPEND_VALUE_CLASS_COMPOUNDING`);
the pinned class-member refusal test was flipped in place to assert the member maps next to its siblings. The
suspend value-class + default test (refused with the value-class/default reason) is unchanged and is the compound
control.

Compiler-plugin: `SuspendExtensionRuntimeRoundTripTest` (receiver) and `SuspendClassMemberRuntimeRoundTripTest`
(class member) flipped from "refused" to "ships / resolves the mangled host method".

Fixtures (`pluginDeriveFixtures`, each success shape in IR plugin mode and `derived-jar-mode`):
- `unsup151-11-suspend-value-class-param` and `-jar`: top-level (value-class + Int), top-level single, class
  member and object member; consumer results `u#3|3|d/u|R:x` equal the Kotlin-direct values
- `unsup151-11-suspend-value-class-receiver` and `-jar`: suspend extensions on `Meters` (no params, one param)
  beside the non-suspend twin; `6.0|6.0|9.0`
- `unsup151-11-control-suspend-value-class-return` (still refuses, SUSPEND-02)
- `unsup151-11-control-suspend-value-class-default` (still refuses, FUTURE-05: value class plus default)

The three old fixture folders `suspendext-value-class-receiver-the-non-suspend-twin-now-a/-b` and
`suspendmember-value-class-class-member-a-suspend-member` were removed: their pinned refusal no longer holds and
the new folders cover the same shapes in both modes. `suspendabi-sc4-scenario-3-suspend-plus-value-class` stays
untouched (it declares a value-class RETURN, still refused).

## RED evidence

Before any production change, `:kettle-mapper:test --tests '*SuspendMappingTest*'`: 3 of 24 failed, each at
`result.unsupported.shouldBeEmpty()` (SuspendMappingTest lines 296, 318, 341), i.e. the
`SUSPEND_VALUE_CLASS_COMPOUNDING` refusal itself (log `scratchpad/p151-11-red.log`). RED and GREEN ship in one
commit per the run instruction.

## Verification

- `:kettle-mapper:test --tests '*SuspendMappingTest*'`: 24 tests, 0 failures after the change.
- Parity, measured: `:kettle-mapper:test` in a base worktree at d5eaf7ff = 461 tests, 0 failures; after the change
  = 464 tests, 0 failures (+3: parameter, receiver, return control; the class-member test was flipped in place).
- `:kettle-tasty-emitter:test` (`SuspendRuntimeBackingTest` 12, `ClassMemberSuspendRuntimeBackingTest` 8,
  `ModuleFacadeRuntimeBackingTest` 30, `RuntimeBackingSpecTest`, `*ValueClassErasure*`): green.
- `:kettle-compiler-plugin:test --tests '*SuspendExtensionRuntimeRoundTripTest*' '*SuspendClassMemberRuntimeRoundTripTest*'`:
  2 and 3 tests, green.
- `PluginDeriveFixtureFactoryTest` with every other fixture folder parked outside the worktree (restored before
  commit): 14 of 14 passed, including real JVM output equal to the Kotlin-direct expectation in both modes with no
  runtime-backing skips, the unsup151-07 suspend-default fixtures, and both controls. The full fixture run is left
  to CI.

## Deviations from Plan

**1. [Rule 3 - Blocking] Edits outside `files_modified`.** The class-member shape needs the existing value-class
erasure bridge to cover suspend members (`RuntimeBackingSpecBuilders.kt`), and the facade emission and the class
member verifier need the resolved name (`ModuleFacadeRuntimeBacking.kt`, `RuntimeBackingPass.kt`). The two
compiler-plugin round-trip tests pinned the old refusal and had to flip. None of these is in the lock list of the
parallel plan.

**2. Value-class RETURN stays refused.** The plan said parameter, receiver or return; the measurement above shows
the return is boxed, so it stays a negative control (the registry constant keeps firing for it).

**3. Compound suspend + value class + default stays refused**, by the existing ordinary value-class + default
refusal (the mangled reduced-arity default overload is a separate, ordinary-function shape). SPIKE-A measured the
suspend `h-twm--No$default` host as working, so this is a (b) shape owned by whichever plan lifts value-class +
default; it is reported, not retained.

**4. Single commit instead of RED-then-GREEN commits**, per the run instruction.

## Still fails after this lands

- `suspend fun f(): <value class>` (direct, non-nullable, table-stakes value class return), with or without value
  class parameters: refused (`SUSPEND_VALUE_CLASS_COMPOUNDING`, boxed result).
- Suspend + value class + default-valued parameter: refused (value-class + default lane).
- Abstract and interface suspend members over a value class: no root-class method body to carry the bridge; not
  covered by a fixture, unverified.

## CI-PENDING

- Pinned-compiler confirmation (ABI and mangled-hash facts were measured on local kotlinc 2.0.21, mangled hashes
  differ per pinned release but are found by scan, never computed): the four success fixtures are the CI
  confirmation; run the full `PluginDeriveFixtureFactoryTest`.
- Real-library re-runs not run locally (empty `~/.kettle/consumer-cache`, offline): kotest-assertions-core
  `SUSPEND_VALUE_CLASS_COMPOUNDING` 6 should drop by the number whose value class appears only as a parameter or
  receiver (functions with a value-class return stay); arrow-fx-coroutines NonEmptyList users likewise. No other
  category should move. Command:
  `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests '*KotestAssertionsCoreRealLibraryConsumerProofTest' --tests '*ArrowFxCoroutinesRealLibraryConsumerProofTest' --info`
- `ArrowFxCoroutinesRealLibraryConsumerProofTest` (`the real jar derives and the entry points this test drives are
  not refused`) asserts `refused shouldContain "ParZip.parZip"` with a comment naming the default-valued-parameter
  refusal. That refusal was lifted by the suspend-default plan; plan 11 does not touch it (parZip has no value
  class). Whether `ParZip.parZip` is still refused for another reason (its suspend function-type parameters, inline)
  cannot be known without the real jar. Not edited; the CI result decides whether the assertion and its comment
  flip.

## Self-Check: PASSED
