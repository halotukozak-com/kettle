# 151-54 measurements: declarations nested in an object, data object or companion

Spike tools (local kotlinc 2.0.21, javap on JDK 21). The facts that decide a cell are re-asserted by the
`unsup151-54-*` fixtures on the pinned compiler (CI-confirm line below).

## Kotlin JVM names (kotlinc, javap)

Source: `object Holder { enum class Kind(val tag: String) { A("a"), B("b") }; class Row(val n: Int); interface Tag }`,
the same members in a `data object DHolder`, in `class WithC { companion object { ... } }` and in
`interface IWithC { companion object { ... } }`.

| Host kind | Classes emitted |
|---|---|
| object | `Holder`, `Holder$Kind`, `Holder$Row`, `Holder$Tag` |
| data object | `DHolder`, `DHolder$Kind`, `DHolder$Row` |
| class companion | `WithC`, `WithC$Companion`, `WithC$Companion$Kind`, `WithC$Companion$Row`, `WithC$Companion$Tag` |
| interface companion | `IWithC`, `IWithC$Companion`, `IWithC$Companion$Kind`, `IWithC$Companion$Row` |

`Holder$Kind` is a plain public final enum (`extends java.lang.Enum`, `public static final Holder$Kind A`), the same
shape as a class-nested enum (`Outer$Level`). An object has no separate module class for a nested type: the nested
class name is `<Host>$<Name>`, which is exactly the flat name scalac gives a member of `object Holder`.

## What the unchanged derivation drops

A fixture per cell on the unchanged tree (RED): `value Kind is not a member of object kettle.sample.Holder`,
`type Tag is not a member of object kettle.sample.Holder`, `type Row is not a member of object kettle.sample.Holder`.
`mapObjectDef` never visits nested declarations; no refusal or warning is raised.

## Reuse of the existing hosting

The hosting of plans 19, 46 and 53 is reusable for an object owner without change to the pickler or the spec builders:
`Scala3ObjectDef.nestedClasses` / `nestedObjects` filled through `mapHostedClass`, `hostNestedObjects` and
`hostNestedEnums` with the object's own `Scala3TypeRef` as owner. Scalac then names the hosted class `Holder$Kind`,
which exists in the Kotlin jar; the plan 41 enum accessors (`tag`, `weight`) are read in the fixture.

## Companion cells

Hosting the companion's members with owner chain `Widget.Companion` (so the backing names are
`Widget$Companion$Row`) was tried on the real pipeline: the members are pickled in `object Widget`, so scalac looks
for `Widget$Row` (`NoClassDefFoundError: kettle/sample/Widget$Row` for a class, a scalac `MatchError ... ThisType.cls`
crash for an enum). The Kotlin class lives below the companion class, which Kettle models as a nested class plus a
field-backed `val Companion`, not as a Scala module, so there is no Scala owner whose flat name is
`Widget$Companion` and that is also the real handle. The experiment was reverted.

## Adopted lines

adopted-object-enum: lift
adopted-object-class: lift
adopted-object-interface: lift
adopted-data-object-enum: lift
adopted-data-object-class: lift (same code path as object; no separate fixture beyond the enum)
adopted-object-object: lift (nested objects of a top-level object share the hosting)
adopted-companion-enum: (c) value Kind is not a member of object kettle.sample.Widget
adopted-companion-class: (c) type Row is not a member of object kettle.sample.Widget
adopted-interface-companion-enum: (c) value Kind is not a member of object kettle.sample.Source
adopted-interface-companion-class: (c) same mechanism as the class companion (JVM name `IWithC$Companion$Row`)

The companion cells are (c) only for this plan: they are not impossible, they need a new mechanism (the companion
handle as a generated module class, or a distinct Scala owner path `Widget.Companion.Kind`), which this plan does not
invent. They are reported as a follow-up decision and the requirement stays PARTIAL until it is taken.

CI-confirm: `unsup151-54-enum-in-object`, `unsup151-54-enum-in-data-object`, `unsup151-54-class-in-object`
(plus `-jar` twins) run the lifted cells; `unsup151-54-enum-in-companion`, `unsup151-54-class-in-companion`,
`unsup151-54-enum-in-interface-companion` (plus `-jar` twins) pin the scalac diagnostics of the companion cells on the
pinned compiler. CI-PENDING (no push).
