# Phase 243 Plan 03b: Constructible classes with a companion Summary

A class with a public primary constructor and a companion now has its bare name stand for Kotlin's own companion instance, as abstract classes and interfaces already did. `Counter(4)` and `new Counter(4)` keep working.

## Shape

- Model: `Scala3ConstructorApply`, a `Scala3DefDef` synthesis marker for the `apply` members of a companion class.
- Mapper (`constructorApplies`, `mapCompanionInstance`): the companion class gets one `apply` per constructor Scala sees (the primary one plus the overloads already modelled as `<init>` defs: default-argument reductions and secondary constructors with defaults), with the class's type parameters and the class type as result. The constructible exclusion is lifted. Kept as exclusions: data, value and sealed classes, nested declarations, top-level name clash, `@JvmStatic`/field-backed members, a non-public primary constructor, and a companion that already declares `apply`.
- Emitter: new spec `CompanionCreators` (sidecar kind `companion_creators`, lines `owner` and `creator`). `CompanionCreatorsRuntimeBacking` adds `apply(args)` to `Owner$Companion`, each doing `NEW Owner; DUP; load args; INVOKESPECIAL <init>`. It runs after all other specs, so a reduced-arity constructor that Kettle adds to the owner is already present; an `apply` whose constructor is missing is skipped with a reason.

## Tests

Test-first: the new fixtures failed in both modes (`false,true,false,false,false,true` for the identity part) before the change; the constructor and creator results were already right.

- Fixtures, both modes: `object-companion-apply` and `-jar` (primary constructor, secondary constructor with a defaulted parameter, defaulted primary parameter, `Counter(4)`, `new Counter(4)`, bare name vs `Counter.Companion` identity from Kotlin, generic class, companion implementing an interface handed from Scala to Kotlin).
- `object-as-val-matrix` and `-jar`: row `10 bare companion` is now `true true`.
- `object-companion-constructor` (and `-jar`) is unchanged; it still passes and now exercises the instance shape.
- Unit: mapper test for the instance shape and one for the non-public-primary fallback; eight older mapper tests that assumed a module for a plain class with a default constructor now give the class a private primary plus a public secondary constructor to keep the module shape; sidecar round-trip test; a skip test for a missing owner class file.
- Results (Scala 3.9.0): plugin-derive 1000 (1 skipped, 0 failed), consumer fixtures 126, model 280, mapper 737, emitter 1067, all passing; ktlintCheck and detektMain/detektTest for model, mapper and emitter green.

## Not done / not tested

- Enum companions: untouched (`Color.Companion` still not exposed, enum module still a separate instance).
- A plain secondary constructor without defaults is not modelled for Scala at all (existing behaviour), so it gets no `apply`.
- Constructors with value-class parameters were not given a dedicated fixture; the creator is skipped with a message if the exact `<init>` descriptor is absent at emit time.
- A class whose companion extends the class itself (`Default : Json(...)` shape) was not run through a real fixture in the instance shape.
- No class with a non-public primary and a public secondary constructor was run end to end; only the mapper fallback is unit tested.
- Other Scala legs, build-tool plugins, Kotlin lines, Arrow and community builds not run.
