---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 07
subsystem: mapper, runtime-backing
tags: [suspend, default-arguments, runtime-backing, unsupported-construct]
requires: [151-01, 151-02]
provides:
  - suspend functions with default-valued parameters derive reduced-arity overloads backed by a suspend-aware `$default` forwarder
affects: [151-11, 151-13]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecCodec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-07-*/
completed: 2026-11-12
---

# Phase 151 Plan 07: Suspend plus default-argument lift Summary

A `suspend fun` with defaulted parameters (trailing and non-trailing, top-level and class member) no longer
hits the SUSPEND-02 refusal: the mapper synthesizes the same reduced-arity overloads it already builds for
ordinary functions (each keeping the trailing `using Continuation` clause), and a new suspend flag on the
default forwarder makes the backing call `name$default(receiver?, real args, Continuation, mask, null)`.

## What changed

- `FunctionMapping.kt`: removed the `isSuspend && valueParameters.any { hasDefault }` refusal. The
  suspend + value-class refusal and the value-class + default refusal are untouched.
- `RuntimeBackingSpec.DefaultForwarder` gains `isSuspend` (default `false`); the sidecar codec carries it as
  a bare `suspend` suffix tag (arity 0), so old sidecars parse unchanged.
- `RuntimeBackingSpecBuilders.buildDefaultForwarder`: for a suspend def, both the new method's descriptor and
  the `$default` descriptor carry `Lkotlin/coroutines/Continuation;` after the real parameters (the `$default`
  one ahead of `I, Object`), and the return is `Object`. Descriptors come from `JvmDescriptors`, no string
  concatenation of types.
- `DefaultForwarderRuntimeBacking.emitBody`: after the supplied/dummy arguments it loads the Continuation
  local (the next free slot), then the mask and `null` marker, then `INVOKESTATIC`; the real-parameter count
  excludes the Continuation. `verify` is unchanged and still resolves `$default` by exact name and descriptor,
  skipping with a located reason when it is absent (fixtures assert zero runtime-backing skips).
- Synthesized suspend default overloads are excluded from the ordinary suspend forwarder lists (facade and
  class-member), which would otherwise look up a same-named reduced-arity host method that does not exist and
  print a skip.

## Tests

Mapper (`SuspendMappingTest`, the pinned refusal test replaced by four):
- trailing default: two `greet` overloads, both with a suspend clause, reduced one carries mask `0b10`
- non-trailing defaults: masks `{0b100, 0b001, 0b101}`, all suspend
- class member with default: 2 methods, one default forward
- control: suspend + value class + default is still refused, no method mapped

Emitter (`RuntimeBackingSpecTest`, 3 new): suspend default forwarder descriptors and flag; the synthesized
overload is not also an ordinary suspend forwarder; sidecar render/parse round trip with the `suspend` suffix.

Fixtures (`pluginDeriveFixtures`, 7 new folders, each run in IR plugin mode and `derived-jar-mode`):
- `unsup151-07-suspend-default-top-level` and `-jar` (the former `suspendabi-sc4-scenario-1-*` shape, now
  success; its `expected.warnings` and the `Missing*` consumer removed; result `hello, bob|yo, bob`)
- `unsup151-07-suspend-default-member-non-trailing` and `-jar` (top-level non-trailing, member trailing and
  non-trailing; masks 4, 1, 5 compared with Kotlin-direct results)
- `unsup151-07-suspend-default-multi-primitive-generic` and `-jar` (two defaults incl. `Long`, generic `A`
  with `Boolean` and `String` defaults, every omitted subset)
- `unsup151-07-control-suspend-value-class` (keeps `expected.warnings` with SUSPEND-02)

## RED evidence

Before any production change, `./gradlew --offline :kettle-mapper:test --tests '*SuspendMappingTest*'`:
3 of 20 failed. The failure text is the refusal itself, for example
`List should be empty but has 1 elements, first being: "function kettle.sample.Mailer.send: is a suspend
function AND has a default-valued parameter; the interaction between the trailing Continuation parameter and
kotlinc's own $default overload synthesis has not been measured ..."` (log:
`scratchpad/p151-07-red.log`). Per the executor instruction for this run, RED and GREEN ship in one commit; the
RED run is recorded here instead of a separate RED commit.

## Verification

- `:kettle-mapper:test --tests '*SuspendMappingTest*'`: 20 tests, 0 failures after the change.
- Full `:kettle-mapper:test` after the change: 458 tests, 0 failures (the pre-change count is 455: one
  refusal test was replaced by four).
- `:kettle-tasty-emitter:test --tests '*RuntimeBackingSpecTest*' '*DefaultForwarder*'
  '*ClassMemberSuspendRuntimeBackingTest*' '*ModuleFacadeRuntimeBackingTest*'`: green.
- `:kettle-compiler-plugin:test --tests '*PluginDeriveFixtureFactoryTest*'` with every other fixture folder
  temporarily parked outside the worktree (parked folders restored before commit): 8 of 8 passed (the 7 new
  folders plus `suspendabi-sc4-scenario-3`), including real JVM output equal to the Kotlin-direct expectation
  in both modes and no runtime-backing skips. The full 428-folder run is left to CI.

## Deviations from Plan

**1. [Rule 3 - Blocking] Edits outside the plan's `files_modified` list.** The suspend default body and
descriptor logic live in `DefaultForwarderRuntimeBacking.kt`, `RuntimeBackingSpecBuilders.kt`,
`RuntimeBackingSpecCodec.kt` and `RuntimeBackingSidecarFormat.kt`, not in `SuspendRuntimeBacking.kt` (left
unchanged: its `verify` serves ordinary suspend forwarders). None of these files appear in another plan's lock
list of wave 3. Also added `RuntimeBackingSpecTest.kt` cases.

**2. Single commit instead of RED-then-GREEN commits**, per the executor instruction of this run; RED evidence
is above.

**3. Fixture fold-in.** The control fixture reuses the existing value-class suspend shape; the original
`suspendabi-sc4-scenario-3` folder is untouched.

## Still fails after this lands

- Suspend + `@JvmInline` value class (with or without a default) is still refused (plan 11).
- A suspend ABSTRACT interface member with defaults relies on the existing `$DefaultImpls` retry in
  `DefaultForwarderRuntimeBacking.apply`; not covered by a fixture here, unverified.
- Suspend extension functions with defaults on a non-static owner and any function with context parameters
  keep the existing "no synthesized default overloads" behavior.

## CI-PENDING

- Pinned-compiler confirmation (RULES section 5): every ABI fact (`$default` descriptor with the Continuation
  before the mask, hash-free names) was measured on the local kotlinc; the 6 success fixtures are the CI
  confirmation. Run the full `PluginDeriveFixtureFactoryTest` in CI.
- Real-library re-runs (cleared `~/.kettle/consumer-cache`), expected counts: ktor-server-core suspend+default
  24 to 0; sqldelight-runtime 2 to 0; arrow-fx-coroutines `parZip` no longer refused for the default (its
  remaining refusals, if any, to be read from `ARROWFX-REFUSED-NAMES`). Not run locally (no cached jars,
  offline policy). Command:
  `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests '*KtorServerCoreRealLibraryConsumerProofTest' --tests '*SqldelightRuntimeRealLibraryConsumerProofTest' --tests '*ArrowFxCoroutinesRealLibraryConsumerProofTest' --info`
- `ArrowFxCoroutinesRealLibraryConsumerProofTest` line 115 asserts `refused shouldContain "ParZip.parZip"` and
  its comment says parZip is refused for a default-valued parameter. That assertion is expected to flip in CI
  and its file is outside this plan's lock list; the testkit proof update belongs to whoever reads the CI
  result (or the lane closing plan). Not edited here.

## Self-Check: PASSED
