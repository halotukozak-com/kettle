# Phase 179: PINS-CTOR-01 - Reduced-Arity Companion Apply - Context

**Gathered:** 2026-11-14 (planning only)
**Status:** Drafted, not executed

## Phase Boundary

`ctordefault-new-companion-apply-gap` pins that `Point(1)` on a Kotlin class with a defaulted constructor parameter fails in scalac with "missing argument": the companion `apply` stays full-arity. `new Point(1)` already works (ctor-default forwarders: `CtorDefaultForwarderRuntimeBacking.kt`). Goal: derive reduced-arity companion `apply` overloads for non-case classes with ctor defaults, so the Scala call `Point(1)` compiles and runs.

## Where the code is

- Ctor-default forwarders (the mechanism for `new`): `kettle-tasty-emitter/.../classfile/CtorDefaultForwarderRuntimeBacking.kt`.
- Companion synthesis: `kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/CompanionSynthesis.kt`, `CaseClassSynthesis.kt` (data classes and case classes: check whether they already get defaulted `apply`; the fixture is the non-case/new-plugin path, recorded in its Ctors.kt).
- Fixture: `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/ctordefault-new-companion-apply-gap/` (Ctors.kt, CtorPointApply.scala).

## Open design point (decide in plan 01 task 1)

Either synthesize `apply` overloads that call the `$default$N` ctor-default forwarder, or declare Scala default arguments on the single `apply`. Scala 3 constructor proxies already give `Point(1)` for a class with defaulted ctor params if the TASTy ctor carries the default getters, so first check why the existing ctor-default forwarder does not enable the creator application; the answer decides the mechanism. Record the finding before writing code.

## Overlaps and blockers

- Phase 151 default-omission plans (DefaultArgumentMappingTest 404, FidelityReachProofTest 504/597, copypartial-b, unsup151-12-*) touch the same default machinery; run this phase after those plans land to avoid designing against moving code.
- Lowers the pin budget by 1.

## Running one fixture

Fixtures are JUnit dynamic tests (`PluginDeriveFixtureFactoryTest`, `@TestFactory`); there is no per-fixture Gradle filter. The plans run the factory class and read the named fixture's result in the Gradle output or the XML report.
