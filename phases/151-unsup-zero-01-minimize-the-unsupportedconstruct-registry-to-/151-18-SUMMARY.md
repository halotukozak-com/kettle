---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 18
subsystem: mapper
tags: [vararg, primitive, forwarder, OTHER, unsupported-construct]
requires: [151-16]
provides:
  - a trailing primitive-element vararg derives and is callable with bare arguments from Scala on top-level functions, objects and companions
  - a primitive-element vararg of a class body member derives as a plain primitive Array parameter with the host descriptor
affects: [kettle-mapper, kettle-tasty-emitter, kettle-compiler-plugin fixtures, kettle-testkit okio proof]
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/CompanionSynthesis.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/AsmBytecodeHelpers.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/VarargMappingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkioRealLibraryConsumerProofTest.kt
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-18-top-level-primitive-vararg/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-18-top-level-primitive-vararg-jar/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-18-member-primitive-vararg/
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-18-member-primitive-vararg-jar/
requirements-completed: []
---

# Phase 151 Plan 18: Primitive-element vararg Summary

A Kotlin `vararg` of a JVM primitive element (`vararg data: Byte`, `Int`, `Long`, ...) is no longer refused. Where the owner gets facade forwarders it stays a Scala repeated parameter (`Byte*`) and the forwarder rebuilds the primitive host array; in a class body it keeps the host `Array[Byte]` type.

## Decision status

The encoding follows the autonomous default in `151-VARARG-DECISION.md` (D-3b: `T*` plus primitive forwarder on facades, `Array[T]` where no Seq forwarder path exists). That default is not user-confirmed and stays revisable; if the user objects, `seqForwarded` in `FunctionMapping.toScala3` collapses to the Array encoding for every owner.

## What changed

- `FunctionMapping.kt`: the "JVM-primitive element type" refusal is removed. A new `seqForwarded` parameter (default true) of `toScala3` decides the encoding of a trailing primitive vararg: repeated parameter when true, plain primitive `Array` when false. `ClassDefMapping` (class body) and the enum root and enum companion in `CompanionSynthesis` pass false, because those members get no facade forwarder. Reference-element varargs are untouched. `SCALA_PRIMITIVE_NAMES` is kept (now used by `isPrimitiveArray`), its stale KDoc is replaced.
- `VarargOverloadDisambiguation.descriptorsOf`: accepts a one-dimensional primitive array as a repeated parameter. `varargElementInternalName` carries the whole array descriptor (`[B`) for a primitive element, the element internal name for a reference element. `simpleElementName` maps a primitive descriptor to `Byte`, `Int`, ... so a same-name collision gets a legal name (`sum$vararg$Byte`) and never `[B`.
- `ModuleFacadeRuntimeBacking.loadArgsBridgingTrailingSeq`: emits `NEWARRAY` (type from the descriptor letter) instead of `ANEWARRAY` for a primitive descriptor; `copyToArray` unboxes the `Seq` elements into it. The same forwarder serves top-level facades, objects and companions (instance branch through the companion field).
- `CaseClassRuntimeBacking` still skips any Seq-shaped forwarder (reference or primitive); not changed here.

## Tests added or changed

- `VarargMappingTest` (mapper, 9 tests, was 7): non-last primitive vararg maps to a primitive `Array` at its position (flipped from refusal); trailing primitive vararg of a top-level function maps with `isVararg` true for all eight primitives; trailing primitive vararg of a class member maps to a plain `Array`; negative control: a value-class vararg is still refused (`VALUE_CLASS`). The two old refusal tests are replaced.
- `ModuleFacadeRuntimeBackingTest`: new test, for each of the eight primitive array descriptors the forwarder uses exactly one `NEWARRAY` and passes ASM `CheckClassAdapter.verify` (the T-151-18-01 mitigation).
- `RuntimeBackingSpecTest` and `VarargOverloadDisambiguationTest`: the two tests pinning "primitive vararg yields no forwarder / null descriptors" are flipped to the new shape; one new test pins distinct legal names for two same-named primitive varargs.
- Fixtures (plugin and derived-jar twins): `unsup151-18-top-level-primitive-vararg` (git-moved from `unsup151-16-control-primitive-vararg`, `expected.warnings` removed; Byte, Short, Char, Int, Long, Float, Double, Boolean varargs, the empty call, and an extension with a primitive vararg) and `unsup151-18-member-primitive-vararg` (object member, `@JvmStatic` companion member in the okio `ByteString.of` shape, class member trailing vararg as `Array`, class member non-last vararg as `Array`). `expected.check` was taken from the real run and equals the Kotlin-direct values (checked by hand: 6, 0, 9, 195, 6, 30, 4.0, 0.75, 2, n3 and 3, 30, h6, 7).
- `OkioRealLibraryConsumerProofTest` (outside the plan file list, see deviations): the pinned known gap is replaced: `okio.Companion.of` must not appear in `mapperUnsupported`, and the `ByteString.of(72, 73)` probe now compiles and must print `HI|2`.

## RED and GREEN evidence

- RED (against unmodified main code): `VarargMappingTest` 3 of 9 failed, each on the refusal text `its vararg parameter 'xs' has a JVM-primitive element type` (`p151-18-red-mapper.log`); the negative control passed. Fixtures: all four failed on the same refusal (`expected no Kettle warnings; got: ... JVM-primitive element type`, `Not Found Error` for the Scala calls; `p151-18-fixtures-red.log`). The plan owner required a single commit, so RED is evidence here, not a separate commit.
- GREEN: `VarargMappingTest` 9/9; the four `unsup151-18-*` fixtures pass offline (`PluginDeriveFixtureFactoryTest` filtered to this prefix, 4 tests 0 failures; `p151-18-fixtures-green2.log`); `kettle-testkit` test sources compile.
- Per-module parity (full `:module:test`, base worktree at the same master HEAD vs this tree):

| module | base | after | failures |
|--------|------|-------|----------|
| kettle-mapper | 476 tests | 478 tests (+2: 7 old/9 new in VarargMappingTest net) | 0 / 0 |
| kettle-tasty-emitter | 835 tests | 837 tests (+2: ASM per-primitive test, collision-name test) | 0 / 0 |

The first after-run of the emitter module had 2 failures (`RuntimeBackingSpecTest`, `VarargOverloadDisambiguationTest`) pinning the old "no forwarder for a primitive vararg" behaviour; they were updated to the new behaviour (above) and the full module is green. `kettle-compiler-plugin` changed only fixture resources, `kettle-testkit` only a test source: their full suites run in CI.

## CI-PENDING

- Real-library proofs (kotest-assertions-core primitive vararg count 48 to 0, okio `ByteString.of` callable): not run locally (cleared consumer cache, heavy modules). The okio proof test was updated to assert the new behaviour and will fail if the lift does not hold. kotest-assertions-core's expected `mapperUnsupported` drop of exactly its primitive-vararg entries needs the CI consumer proof.
- The SPIKE-B primitive-vararg measurement (kotlinc 2.4.0 / scalac 3.9.0) is now exercised by the committed fixtures on the pinned compilers; the (b) verdict row resolves when the next CI run is green.

## What still fails after this lands

- Value-class vararg: refused (`VALUE_CLASS`), but kotlinc rejects the source, so the refusal is unreachable from real code (plan 28).
- A concrete class member with a last REFERENCE-element vararg (`class Bus { fun post(vararg tags: String) }`) still derives as a repeated parameter with no forwarder and a Scala call throws `NoSuchMethodError` (pre-existing gap, plan 40). A case-class companion member with any vararg gets no forwarder (`CaseClassRuntimeBacking` skips Seq-shaped forwarders), so a primitive vararg there has the same runtime gap as a reference one.
- Scala callers cannot pass bare varargs to a class-member primitive vararg: they write `h.total(Array(1, 2, 3))`.

## Deviations from Plan

**1. [Rule 1 - Bug] Emitter tests pinning the old behaviour**
- **Found during:** per-module parity run of kettle-tasty-emitter.
- **Issue:** `RuntimeBackingSpecTest` and `VarargOverloadDisambiguationTest` asserted that a primitive vararg yields no forwarder / null descriptors.
- **Fix:** flipped to the new behaviour; added a collision-name test. Files modified: those two test files.

**2. [Rule 3 - Blocking] `OkioRealLibraryConsumerProofTest` outside the file list**
- **Issue:** the okio proof pinned the primitive-vararg refusal and a failing compile of `ByteString.of(72, 73)` as a tripwire; this lift makes both false, so CI would fail. No other plan's file list names this test.
- **Fix:** flipped both assertions (see tests above).

**3. [Rule 2] Element-name encoding for primitive collisions**
- `targetNames` would have generated the illegal JVM name `of$vararg$[B` for two same-named primitive varargs; `simpleElementName` now maps the descriptor to a type name.

**4. One commit instead of RED-then-GREEN commits** per the plan owner's instruction; RED evidence is recorded above.

Nothing was done about `docs/` or `UnsupportedFeature.kt` (lane closing plan). `VarargMappingTest` still names no GSD identifiers in comments.

## Threat model

T-151-18-01 (verifier-rejected forwarder): mitigated by the per-primitive `CheckClassAdapter` test and by the four JVM-running fixtures.

## Self-Check: PASSED

Created fixture folders, the four modified source files and the SUMMARY exist in the commit tree; mapper and emitter full-module runs show 0 failures.
