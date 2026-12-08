# Phase 243 Plan 03: Companion objects Summary

A bare owner name is now Kotlin's own companion instance for abstract classes and interfaces with a default or named companion. Constructible classes, data, value and sealed classes, hosting classes and enums keep the old companion module and a second instance.

## Shape

- Model: class kind `Scala3KotlinCompanion` (abstract, no constructor), alongside `Scala3KotlinObject`.
- Mapper (`companionInstance`, `mapCompanionInstance`): the owner's companion namespace module (no module value) hosts the class `Companion`, which carries the companion's parents, methods and values and a self term `Companion`. A synthetic holder object declares the `OBJECT_INSTANCE` value named after the owner, read from the owner's static `Companion` field, plus the namespace handle. The holder unit is added next to the class unit.
- Emitter: a companion class gets the object forwarders added onto Kotlin's own `Owner$Companion`, reading the owner's static field instead of an `INSTANCE`.
- Eligibility (otherwise the old shape is kept): not data, value, sealed or constructible (a public constructor means `Owner(...)` creator applications must keep working, which a value without `apply` breaks); no nested declarations hosted by class or companion; no top-level function or property of the same qualified name (re-homed `apply`); no `@JvmStatic` or field-backed (`@JvmField`, `const`) companion member.

## Tests

Test-first: the identity fixtures failed (`false,true,false,true` instead of all true) before the fix.

- New fixtures, both modes: object-companion-identity (default and named companion, bare and `.Companion`, identity and interface use from Kotlin), object-companion-members (`@JvmField var` in a companion, operator alias next to a default-argument overload on an object; both passed before any fix), object-companion-constructor (a constructible class keeps `new` and creator application).
- Unit: CompanionHandleMappingTest reshaped (interface companion is now an instance, constructible class keeps the module).
- Results (Scala 3.9.0): plugin-derive 998 passed, consumer fixtures 126, model 280, mapper 736, emitter 1065, ktlintCheck and detektMain/detektTest (mapper, model, emitter) green.

## Not done

- Enum companions: `Color.Companion` is not exposed at all and the enum's Scala module is a separate instance. No fixture committed.
- Constructible classes (the common case, and `Owner`/`Factory` in object-as-val-matrix): bare name is still a second instance (matrix row stays `false false`). Fixing it needs `apply` on the companion class backed at runtime by constructor forwarders, or an inline body.
- Companions with `@JvmStatic`, `const val`, `@JvmField` members, data and value classes, sealed classes, classes hosting nested declarations, classes sharing a name with a top-level function: old shape.
- In plugin mode, before the constructible restriction, the constructor fixture failed (`Counter(4)`: value does not take parameters) while the derived-jar variant passed; the difference is unexplained.
- Other Scala legs, build-tool plugins, Kotlin lines, Arrow and community builds not run.
