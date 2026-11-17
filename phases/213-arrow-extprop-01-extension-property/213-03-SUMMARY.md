---
phase: 213-arrow-extprop-01-extension-property
plan: 03
subsystem: mapper-emitter
tags: [extension-property, mapper, pickler, fixtures]
requires: [213-02]
provides:
  - extension property accessors emitted as Scala 3 extension members, plugin-derive and derived-jar mode
affects: [213-04]
key-files:
  modified:
    - kettle-model/src/main/kotlin/halotukozak/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/main/kotlin/halotukozak/kettle/model/scala3/Scala3Tree.kt
    - kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt
    - kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-compiler-plugin/build.gradle.kts
  created:
    - kettle-mapper/src/test/kotlin/halotukozak/kettle/mapper/ExtensionPropertyMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/halotukozak/kettle/plugin/fixture/FixtureFilterTest.kt
    - 22 fixture folders `extprop-*` under pluginDeriveFixtures
metrics:
  tasks: 3
  completed: 2026-11-17
---

# Phase 213 Plan 03: Extension property mapping and emission Summary

Extension property accessors (from plan 02) now map to Scala 3 extension members that link at runtime in both modes. Getter: `def value[T](self: Box[T]): T` (receiver clause only); setter: `def value_=[T](self: Box[T])(value: T): Unit`.

PR: https://github.com/halotukozak-com/kettle/pull/167 (draft, branch `feat/extension-property-extraction`).

## Commits (all on the PR branch, pushed)

- d9d28f19f test(plugin): fixture-name filter (Task 1)
- 1a9185539 test: failing fixtures and mapper tests (Task 2, RED)
- 4a790740b feat: map extension property accessors (Task 3, GREEN)

## Task 1

`kettle.fixtureFilter` (Gradle `-P`, forwarded as a system property in `configureKettlePluginTest`) selects fixture folders by case-sensitive substring; a filter matching nothing fails. Verified: `-Pkettle.fixtureFilter=arrow-either-left` ran exactly 1 dynamic test. Unit test `FixtureFilterTest` (pure function). No configuration-cache message in the run output.

## RED evidence

- Mapper: 3/3 `ExtensionPropertyMappingTest` failed: 4 members instead of 2 (a second member per accessor under the compiled name `getValue`/`setValue`), and the getter carried an extra empty clause.
- Fixtures: all 16 initial shape fixtures failed. Compile failures were the extra clause: `missing argument list for method value ... def value[T](self: Box[T])(): T`; also `value renamed is not a member of Int` for the jar rename fixture. The refusal controls initially failed on a fixture-design fault (a file with only the refused property emits nothing); an anchor function was added, then they passed for the right reason before RED was committed.

## GREEN changes (minimal)

1. `KFunctionDecl.isPropertyAccessor` (model, defaulted) set by `extensionPropertyAccessors`.
2. `FunctionMapping`: the def's `hasParamClause` follows `hasParameterClause` (was hard-wired true; every prior producer already passed true); no `@JvmName`-style alias member for an accessor; `targetName = jvmMethodName` for a class or interface member accessor.
3. `Scala3DefDef`: new `targetName`; removed the invariant "receiver requires hasParamClause" (the getter shape is the receiver-only def); `Scala3TreePickler` class path now passes `targetName` to `defDef` (object path unchanged).
4. Why `targetName` for class members: a facade accessor links through a generated forwarder (Scala name -> `getValue`), but a class/interface member has no forwarder, so the Scala member `plusBase` hit `NoSuchMethodError Holder.plusBase(int)` (measured). `@targetName("getPlusBase")` makes the call site link to the real method.
5. Test edit: `Scala3TreeTest` pinned the removed invariant; it now pins the getter shape.

## Verify (local, Scala 3.9.0 only, targeted)

- `:kettle-compiler-plugin:test --tests '*PluginDeriveFixtureFactoryTest*' -Pkettle.fixtureFilter=extprop`: 22 passed, BUILD SUCCESSFUL (consumer cache cleared first).
- same with filter `ext` (all pre-existing extension fixtures): 68 passed.
- `:kettle-mapper:test` `ExtensionPropertyMappingTest`, `ExtensionMappingTest`, `JvmNameAlternateMemberTest`, `JvmAbiFactMappingTest`: green.
- `:kettle-model:test`: green. `:kettle-tasty-emitter:test --tests '*Scala3TreePickler*' '*RuntimeBackingSpec*'`: green. `:kettle-metadata-frontend:test --tests '*ExtensionProperty*'`: green.
- Scala 3.3.9 and 3.10.1 legs, wider suites: read from CI.

## Shapes: included vs narrowed

Included, each with an IR and a jar fixture (all green): generic var (`Box<T>.value`, read and assignment), non-generic val, non-generic var with primitive value, nullable receiver, bounded type parameter, primitive receiver, member extension in a class, getter-only member extension in an interface, annotated property (annotation holder produces no member and no diagnostic), JVM-renamed getter (jar mode only).

Narrowed/refused (control fixture each): contextual extension property (refused in both modes: `value tagged is not a member of Int`, IR + jar); `@JvmName` getter in IR mode (skipped, IR control `extprop-refused-renamed-accessor`; jar mode links to the real name). No shape was narrowed for a Scala-version reason.

Not covered: typealias receiver (`Atomic<T>`) spelling (plan 04 uses the expanded type per the shapes record); the real arrow-fx-stm jar for the interface shape (plan 04).

## Deviations from Plan

1. [Rule 3] Model/emitter files outside `files_modified` were touched: `KotlinDecls.kt`, `Scala3Tree.kt`, `Scala3TreePickler.kt`, `Scala3TreeTest.kt`; required for the receiver-only getter and class-member linking.
2. [Rule 1] Refusal-control fixtures needed an anchor function so the derive emits a facade at all.
3. Task 2 file list: the annotated-property fixture pair was added in GREEN (it passed on first run; no RED for it).

## Known Stubs

None.

## Self-Check: PASSED
