# Unsupported Features

What Kettle does not translate. For what works, see [Features](features.md).

## How a refusal looks

Kettle leaves out a declaration it cannot translate, derives the rest of the module and reports one line:

```
Kettle: function Box.of: <reason>
  [at Box.kt:3] [<category label>]
```

The author-side plugin reports it as a compiler warning. The label names the kind of construct.

## Reified type parameter

Kotlin inlines a `reified` function at each call site, which Scala cannot trigger. Kettle derives another method where it can:

- A type parameter the body never uses gives an ordinary generic function.
- A body that needs only the class (`is`, `as`, `T::class.java`) takes `using ClassTag[T]`. It works with default-valued parameters, context parameters, multi-file facades and `try`/`catch`.
- A body that asks for `typeOf` takes `using KTypeOf[T]` from `kettle-runtime-reflect`; see [Runtime](runtime.md).

Refused:

- A member of a class. Members of an `object` or companion derive.
- A `vararg` parameter.
- An object expression whose superclass is generic in the type parameter, such as Jackson's `TypeReference<T>`.
- A `suspend` function that uses the result of a suspend call, or calls one inside `try`.
- With the author-side plugin, delegation to a reified function of another module, and a lambda passed to a `crossinline` parameter of another function.

## Nested-class type reference

A nested class with a backticked name that is not a Scala identifier cannot be referred to from Scala. A signature that mentions a refused class is refused too.

## @JvmInline value class

A value class keeps its own Scala type in parameters, receivers and return types, also with default arguments and in `suspend` functions.

Refused:

- A generic value class as a constructor parameter, a supertype, a `var`, an abstract or overriding property, a context parameter, a non-null `suspend` parameter, or the receiver of an abstract function.
- A `vararg` of an unsigned type (`vararg xs: UInt`).

No `apply` is generated for a value class with a `private` constructor or one declared inside a companion. An `internal` constructor gives a `private[<package>]` `apply`. Kotlin `internal` is scoped to a module and `private[<package>]` to a package, so the factory is visible to all code in that package, whichever module it is in. Unsigned values cannot be written as literals in Scala; use `toUInt`.

## Default argument

Defaults work for functions, methods and constructors. Two cases give no shorter overload:

- Omitting two different parameter sets would produce the same JVM signature. The caller passes the parameter.
- An extension function declared as a class member.

Secondary constructors without defaults are not derived.

## Member name collision with a synthesized member

Scala cannot hold two members with one name and erased signature, so one is skipped:

- Two operators that map to one name, such as `get(Int)` and `invoke(Int)`, both `apply(Int)`.
- A factory function named like its class, when the companion already has that `apply`. An extension function named like its class stays a package-level function.
- A `suspend` function taking a value class beside an overload taking its underlying type.

## Class-level applied type-parameter bound

A class type parameter with several interface bounds, one of them generic (`class Ranked<T> where T : Comparable<T>, T : Serializable`). kotlinc compiles the class against the first bound and scalac may pick the other, so the call would fail at run time.

## F-bounded method type parameter

A class member whose type parameter has several bounds, one naming itself (`fun <T> pick(a: T): T where T : Comparable<T>, T : Serializable`). Top-level functions and `object` members derive.

Separately, kotlin-stdlib's `sorted` and `maxOf` work only from Scala 3.10.1 ([scala/scala3#27176](https://github.com/scala/scala3/issues/27176)).

## Annotation class

A Kotlin annotation class is not derived. Scala reads it from the classfile as it reads a Java annotation, so a marker, defaulted parameters and `KClass` parameters work, including real ones such as Arrow's `RaiseDSL`. The front end reports each one as skipped; that is expected.

- Arguments must be named: `@Defaults(count = 5)`, not `@Defaults(5)`.
- `@RequiresOptIn` is enforced by kotlinc only. scalac applies the marker as an ordinary annotation and reports nothing.
- An explicit array of derived enum constants (`@Levels(levels = Array(Level.HIGH))`) fails with `not a constant`. A derived enum is a Scala `enum`, and scalac accepts only Java enums as annotation arguments. The default empty array works.

## Extension property

An extension property derives as an `extension` getter, and a `var` also as a setter. Two limits:

- A receiver written through a type alias is derived with the expanded type: `Atomic<T>`, an alias of `AtomicReference<T>`, gives an extension on `AtomicReference[T]`.
- A `@PublishedApi internal` extension property is not public API, so it is left out without a diagnostic. Arrow's `ExitCase.errorOrNull` is one.

## Limits that follow from a JVM or Scala rule

| Limit | What happens |
|---|---|
| Data class `copy` | Not every combination of omitted fields is offered |
| Default package | Only Scala code in the empty package can name the classes |
| A Kotlin `Array<T>` | Takes a reference array: pass `Array[Integer](1, 2)`, not `Array(1, 2)` |

## Not supported, by design

| Construct | Why |
|---|---|
| Compiler contracts (`contract { ... }`) | Source-only hint with no runtime trace |
| `@DslMarker` scope isolation | Scala has no implicit-receiver-scoped lambda |
| `expect` declarations, JS and Native facades | Only the compiled JVM `actual` is read |
| A `dotc` plugin reading `@Metadata` | The classpath is already fixed when a compiler plugin runs |
| A scala-cli plugin | No extension point; use `scala-cli export` |

## Not supported yet, could change

| Construct | State |
|---|---|
| Passing a Kotlin `object` from Scala into Kotlin | Compiles, but Kotlin does not see its own instance: `===` is false and a `when` can throw `NoWhenBranchMatchedException` ([#381](https://github.com/halotukozak-com/kettle/issues/381)) |
| A Scala override of a member that takes a Kotlin `object` | Compiles, but a call from Kotlin throws `AbstractMethodError` ([#380](https://github.com/halotukozak-com/kettle/issues/380)) |
| Extension property with context parameters | Skipped with a diagnostic |
| Builder DSLs with a receiver lambda | `kotlinx.html`'s `body(null) { ... }` needs a curried method that Kettle does not derive |
| `.klib` input, KMP Android (`.aar`) target | Need a new front end or another packaging model |
