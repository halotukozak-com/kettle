# Phase 180: PINS-COMPANION-01 - Companion-Nested Types and Real-Class Names - Context

**Gathered:** 2026-11-14 (planning only)
**Status:** Drafted, not executed

## Phase Boundary

Two groups of proven-open (2026-11-14) gaps in the pluginDeriveFixtures, both about where a nested Kotlin type lands in the Scala namespace:

1. `unsup151-54-class-in-companion`, `-enum-in-companion`, `-enum-in-interface-companion` (and their `-jar` twins): a class or enum declared inside a Kotlin companion is the real class `Widget$Companion$Row`, but Scala sees no member `Row` on the companion object ("not a member of object"). Flip condition in the pins: re-home companion-nested types onto the Scala companion object.
2. `unsup151-52-real-class-unreachable` (and `-jar`): a real nested class with a non-identifier name (`` `Weird name` ``) compiles from Scala but fails with `NoClassDefFoundError Outer$Weird$u0020name` because scalac flat-encodes the name differently from the JVM name Kotlin emits. Decided by the user 2026-11-14: refuse earlier with a diagnostic (the fixture stops being a pin and becomes an intended negative with a refusal assertion); the name is not emitted under another name.

## Where the code is (verified by grep, 2026-11-14)

- Nested-class routing and refusal reasons: `kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/NestedClassRouting.kt`; companion handling `CompanionSynthesis.kt`, `ModuleMapping.kt`, enums `EnumSynthesis.kt`, class mapping `ClassDefMapping.kt`.
- Emitted names: `kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/JvmNames.kt`, `ClassMemberTable.kt`.
- Fixtures: `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/unsup151-54-*` and `unsup151-52-*` (Host.kt / Use.scala, Outer.kt / WeirdUse.scala).

## Overlaps and blockers

- Strongest overlap with Phase 151 (UNSUP-ZERO-01): the unsup151-54/52 fixtures were created by 151 plans, and 151 may still change `NestedClassRouting.kt`. This phase starts after 151's naming plans close; if 151 resolves any of these rows, they leave this phase (the plan's first task re-runs them and rewrites its scope).
- Related but not in scope (naming pins `unsup151-15`, `unsup151-25`, `unsup151-52-nested-class-name-refused(-jar)`): they are refusals; Phase 181 classifies them.
- Companion re-homing changes emitted names; run the full CI (name-table and sealed-hierarchy tests) before closing.
