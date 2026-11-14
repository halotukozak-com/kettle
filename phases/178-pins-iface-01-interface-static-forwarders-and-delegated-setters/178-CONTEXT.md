# Phase 178: PINS-IFACE-01 - Interface Static Forwarders and Delegated Generic Setters - Context

**Gathered:** 2026-11-14 (planning only)
**Status:** Drafted, not executed

## Phase Boundary

Fix two run-time `NoSuchMethodError` gaps proven open on 2026-11-14 by flipping the pinned assertion:

1. `abstractdefault-a-scala-class-implementing-the-interface-calls-a` and `-b` (fixtures in `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/`): a Scala class implementing a Kotlin interface calls `Greeting.hello$` / `Svc.bar$` and the derived interface lacks the static forwarder. Related non-pin fixtures to keep green: `abstractdefault-scala-calls-interface-and-abstract-class-a/-b`, `abstractdefault-xjvm-default-disable-still-resolves-via-the-svc`.
2. `ifacedelegmeta-a-delegated-primitive-bound-generic-var-getter`: `IntCell.value_$eq(Integer)` is missing; the box flag is not applied to delegated generic var setters.

## Where the code is (verified by grep, 2026-11-14)

- Interface member forwarders and default forwarders: `kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt`, `PlainAccessorRuntimeBacking.kt`, spec building in `RuntimeBackingSpecBuilders.kt`.
- Delegation and the box flag: `kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt`, `ClassDefMapping.kt`, `Scala3TypeMapping.kt`; delegate accessors in `PlainAccessorRuntimeBacking.kt`.
- The exact class that decides the `$`-static name is not yet pinned down; plan 01 task 1 finds it with a javap of the derived jar of the failing fixture.

## Overlaps and blockers

- Phase 151 added many `RuntimeBackingSpec` kinds; if a 151 plan is still open in `RuntimeBackingSpecBuilders.kt`, take the file after it lands (merge-conflict risk, not a logical dependency).
- v0.24: none. Doc rows in the unsupported-constructs page change only if these fixtures are listed there.
- Each fix lowers `.github/known-gaps-budget.txt` (Phase 177) by the number of pins removed (3 fixtures here; jar twins, if any, counted from CENSUS.md).

## Running one fixture

Fixtures are JUnit dynamic tests (`PluginDeriveFixtureFactoryTest`, `@TestFactory`); there is no per-fixture Gradle filter. The plans run the factory class and read the named fixture's result in the Gradle output or the XML report; the CI selector runs the full suite.
