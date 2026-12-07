# Unsupported Features

What Kettle refuses to translate, why, and what is not supported at all. For what works, see [Features](features.md); for how the pipeline works, see [How it works](overview.md).

## How a refusal looks

A refusal is a located skip, never a crash and never silent. The declaration is left out of the derived Scala 3 surface, the rest of the module still derives, and the build reports one line per refusal:

```
Kettle: function Box.of: <reason>
  [at Box.kt:3] [<category label>]
```

The author-side compiler plugin reports it as a compiler warning; the consumer-side path lists it in the derivation result. Both front ends feed the same mapper, so the categories below apply to both. The bracketed label names the kind of construct, and the section below with the same heading explains it. Most refusals are one corner of a feature that otherwise ships; each section says which corner.

*Not supported* means the construct exists and Kettle cannot handle it. *Not applicable* means it cannot occur in real input, for example because kotlinc rejects it or it does not exist on a Kotlin line or Scala version. A not-applicable row is not a hole in support; [Compatibility](../COMPATIBILITY.md) uses the same words.

## Categories

<!-- kettle-docs:constructs:start -->
| Category | Label | Reason |
|---|---|---|
| `NESTED_TYPE_REFERENCE` | nested-class type reference | A reference to a nested class that was itself refused, or whose name is not a plain identifier, cannot be written on the Scala side. |
| `INNER_CLASS` | inner class | An inner data class, or an inner class inside an object or companion, is rejected by kotlinc, so this is not applicable to real input; only hand-built input reaches this refusal. |
| `REIFIED_TYPE_PARAMETER` | reified type parameter | Reification is kotlinc inlining the source at each call site; the compiled method carries no type information and would fail at run time. |
| `VALUE_CLASS` | @JvmInline value class | A generic value class is refused where no bridge exists (constructor, supertype, var, abstract property, nullable or receiver, suspend, default, context); a non-public constructor is deliberate. |
| `DEFAULT_ARGUMENT` | default argument | Two overloads with one JVM-erased signature cannot coexist, and secondary constructors with defaults are not modelled; a trailing or non-trailing default elsewhere ships. |
| `SEALED_HIERARCHY_NOT_EMITTABLE` | sealed hierarchy with an unemittable child | A sealed Scala type whose child was never emitted would claim exhaustiveness and fail at run time, so the hierarchy ships as an open type instead. |
| `MEMBER_NAME_COLLISION` | member name collision with a synthesized member | One Scala object or package cannot hold two members with the same name or erased signature, so the colliding member is skipped and its neighbors ship. |
| `CLASS_LEVEL_APPLIED_FBOUND` | class-level applied type-parameter bound | With several interface bounds kotlinc and Scala erase a type parameter to different bounds, so the host class would lack the expected descriptors; this shape is not handled yet. |
| `FBOUNDED_METHOD_TYPE_PARAMETER` | f-bounded method type parameter | Several bounds, one naming itself, erase differently in kotlinc and Scala; an abstract, suspend, vararg, defaulted or reified class member has no overload to reconcile them. |
<!-- kettle-docs:constructs:end -->

## Reified type parameter

Kotlin compiles a `reified` type parameter by inlining the function body at each call site. The method kotlinc keeps for Java interop carries no type information, and a Scala caller cannot trigger inlining, so calling that method as compiled throws at run time. Kettle therefore derives a different method where it can:

- A reified parameter the body never uses becomes an ordinary generic function.
- When the body only needs the class (`is`, `!is`, `as`, `as?`, `T::class.java`, calls forwarding to such code, including nullable forms such as `x is T?` and `as T?`), the function takes a `using ClassTag[T]` and the markers read it. Bounded parameters, multi-file facades, `try`/`catch`, default-valued parameters and string concatenation work. A `suspend` function takes the variant when every suspend call in its body is a tail call outside `try`.
- When the body asks for `typeOf<T>()` (also `typeOf<T?>()`, `typeOf<List<T>>()`), the function takes `using KTypeOf[T]` from `kettle-runtime-reflect`, which erases to `kotlin.reflect.KType`. The consumer needs that artifact on the classpath, and `-Yexplicit-nulls` to ask for a nullable `T`; see [Runtime](runtime.md).
- A function with a Kotlin context parameter takes either variant: the context parameters stay a leading `using` clause and the evidence follows the own parameters.
- From Kotlin source (plugin mode), lambdas (suspend lambdas included) and object expressions that kotlinc inlines or compiles into a class of the function's own derive under narrow rules: interface supertypes only, `is`/`as`/class literals of `T` only, public or internal targets. Derived-jar mode reads the compiled bytes and refuses a function whose bytes it cannot replay, so it never declares a variant without a body.

The whole function stays refused, on both front ends, when it keeps a marker a `ClassTag` cannot answer: `typeOf` in a member, member functions, a `vararg` parameter, a superclass generic in a type variable (Jackson's `TypeReference<T>`), a coroutine state machine that is not a plain suspend lambda, a `suspend` function that uses the result of a suspend call, and a singleton lambda reached by instantiation. In plugin mode a lambda passed to a `crossinline` parameter of another inline function or converted to a SAM interface, and delegation to a reified function of another module, stay refused as well. These are not shown to be impossible. A library that also publishes a `KClass`-taking overload (Kotest does) stays usable through it.

## Nested-class type reference

Two causes. A nested class whose name is not a plain identifier (a backticked name) is refused with a diagnostic naming the class: scalac flat-encodes `Outer$Weird name` to `Outer$Weird$u0020name`, so no Scala reference reaches the real class. And when a nested type is refused for any reason, every signature that mentions it is refused too, because the reference would point at nothing. Nested objects, enums and classes at any depth ship, and ordinary dotted references (`Either.Left`) resolve.

## Inner class

A single-level `inner class`, also inside a generic outer, ships: the outer instance becomes a leading constructor parameter, which is deliberately not Scala's path-dependent `outer.Inner`. Multi-level chains ship too. An inner `data class` and an inner class inside an `object` or companion are refused, but kotlinc rejects both, so they are not applicable to real input and only a hand-built declaration reaches the refusal.

## @JvmInline value class

Non-generic value classes keep their own Scala type at direct parameter, receiver and return positions, also with defaulted parameters and in `suspend` functions (unless the function returns one). A generic value class (`Box<T>`, `Nel<T>`) keeps its `Box[...]` view in direct parameters, returns, receivers and read-only properties of plain and abstract functions: the generated code unboxes and boxes around the real call, which kotlinc compiles under a mangled name over the erased type. Members of value classes ship, including `kotlin.time.Duration` arithmetic.

Refused:

- A generic value class in a position with no bridge: a constructor parameter, a supertype, a `var`, an abstract or overriding property, a `suspend` function, an abstract function with a receiver, context parameter, `vararg` or defaulted parameter, and a member of a value class with a defaulted or `vararg` parameter.
- A value class whose primary constructor is `private`: the class derives but gets no `apply`, because the real constructor is not callable. An `internal` constructor ships as a `private[<package>]` `apply`; Scala has no module-level visibility, so a caller in an unrelated package of the same Kotlin module is rejected where Kotlin would allow it.
- A `vararg` of a value class: kotlinc rejects the source, so this is not applicable to real input.

Unsigned types cannot be constructed from Scala (`UInt(5)` is rejected); obtain one with `kotlin.text.toUInt("5")()`. A value class nested in a companion (SQLDelight's `QueryResult.Value`) has a nameable type but no `apply`.

## Default argument

Defaults ship for functions, methods and primary constructors, including any omittable subset of non-trailing defaults, and through an operator's Scala name (`Request(Method.GET, "/x")` for a companion `operator fun invoke` with a defaulted `version`). One case is refused: when the overload synthesized for an omitted subset has the same JVM erasure as another overload of that name (in `fun clash(a: Int, b: Int = 1, c: Int, d: Int = 2)` dropping `b` and dropping `d` both give `(III)`), that overload is skipped and the caller passes the parameter. A declared overload always wins over a synthesized one, and when it has the same Scala parameter types the synthesized one is dropped silently, as Kotlin would resolve the call to the declared one. A secondary constructor whose omission erases like the primary constructor is dropped silently for the same reason; secondary constructors without defaults are not derived and not reported.

Also without a reduced-arity overload, and not reported: class-member extension functions with defaults, signatures with more candidate overloads than the mapper's budget (they fall back to the trailing set plus single drops), and omitting a leading and a trailing default at once through a companion `apply`.

## Sealed hierarchy with an unemittable child

The refusal drops only the sealing: the class or interface is emitted as an ordinary open type, and the diagnostic says Scala exhaustiveness will not apply. A sealed Scala type with a missing child would claim exhaustiveness and fail at run time, which is why open is the safe fallback. Non-public children ship as private members of the companion and keep the hierarchy sealed. The remaining triggers are a hierarchy that declares no subclass in this module, a child that cannot itself be mapped (including a hidden child with an unrepresentable supertype), and a disagreement between the `@Metadata` sealed-subclass list and the class file's `PermittedSubclasses` attribute, where Kettle refuses to pick a side. A sealed type declared inside another class is sealed when every child was emitted, whether nested in it or a sibling.

## Member name collision with a synthesized member

One Scala object or package cannot hold two members with the same name or erased signature, so the colliding member is skipped and its neighbours ship. Cases:

- Top-level declarations merged from several files of one package: a property declared in two files, a zero-argument function sharing a property's name, two functions with the same erased signature.
- A top-level function named like a class with a companion becomes the companion's `apply`; refused when it is an extension, `suspend`, has context parameters, or would duplicate an existing `apply`.
- Two operators aliasing to one Scala name (`get(Int)` and `invoke(Int)` both become `apply(Int)`).
- A synthesized companion member (`apply`, `copy`) colliding with one the companion declares.
- A function taking a value class (`Duration`) beside an overload taking its underlying type (`Long`) where the value-class parameter cannot keep its own type, such as `delay(Long)` beside `delay(Duration)` in a `suspend` function. The `Long` overload is kept, the other is skipped with one warning.
- Overloads renamed with `@JvmName` that differ only in the result type of a function-typed parameter (`debounce((T) -> Long)` beside `debounceDuration`): the unrenamed one keeps its name, the renamed one stays reachable under its real JVM name. A `@JvmName` overload that differs in receiver or parameter type is not a collision: both keep the Kotlin name and the renamed one carries `@targetName`.

## Class-level applied type-parameter bound

Fires when a class type parameter has several bounds, or a bound that names a different type parameter (`class Ranked<T> where T : Comparable<T>, T : Serializable`, `class Paired<A, B : Comparable<A>>`). A single self-referencing bound (`class Sorter<T : Comparable<T>>`, `Builder<T : Builder<T>>`) ships and runs. With several bounds kotlinc and Scala erase the parameter to different bounds, and no TASTy form has been measured for a sibling reference. http4k-core hits this in `RoutingHandler.Self` and `TemplatedRoute.F`.

## F-bounded method type parameter

Fires only for a method type parameter with several bounds, one naming itself (`fun <T> pick(a: T): T where T : Comparable<T>, T : Serializable`), when no overload can reconcile the two erasures: kotlinc erases to the first bound, while Scala picks by its own rule. Top-level functions and object members ship through a facade forwarder. A concrete class member ships too: the class gets an overload with Scala's descriptor that casts and calls the Kotlin method, so overrides still dispatch. An abstract, `suspend`, `vararg`, defaulted or reified member of this shape stays refused. A single self-referencing bound (`fun <T : Comparable<T>> maxOf`) and a sibling bound (`<V, U : V>`) ship. Calling kotlin-stdlib's own `sorted` and `maxOf` through their `@JvmMultifileClass` facades is a separate matter: scalac before 3.10.1 cannot reach static members inherited from a superclass ([scala/scala3#27176](https://github.com/scala/scala3/issues/27176)), so it works only from Scala 3.10.1, and Kettle does not work around it.

## Limits that follow from a JVM or Scala rule

| Limit | What happens |
|---|---|
| Data class whose fields share a JVM type | The leading-field `copy` overload is not offered; two overloads with one erasure cannot coexist |
| Extension function named like its class | Stays a package-level function instead of becoming the companion's `apply` |
| Default package | Derived, but only Scala code in the empty package can name the classes |
| A Scala class overriding a member whose signature names a Kotlin `object` | Callable from Scala; Kotlin code calling it through the original descriptor throws `AbstractMethodError`, and the object returned is the Scala singleton, not the Kotlin instance |
| Overloads differing only by `vararg` element types sharing a simple name | Both keep their array descriptors and a diagnostic is reported |
| A primitive Scala array passed as a Kotlin `Array<T>` | `firstOf(Array(1, 2))` does not compile; pass `Array[Integer](1, 2)`, because a Kotlin `Array<T>` takes `Object[]` |
| Unsigned values in Scala | Not constructible (`UInt(5)` is rejected; use `toUInt`); `compareTo`, division and remainder run through Kotlin's own functions and are unsigned-correct |
| Interface order of an intersection bound | A Scala-side construction whose order differs from the compiler's choice fails to link |

## Not supported, by design

| Construct | Why |
|---|---|
| Compiler contracts (`contract { ... }`) | Source-only hint with no runtime trace |
| `@DslMarker` scope isolation | Scala has no implicit-receiver-scoped lambda |
| `expect` declarations, JS and Native facades | Only the compiled JVM `actual` is ever read |
| The javac-facing reasons for `@JvmStatic` and `@JvmName` (JavaBean naming, Java overload rules) | The bytecode effect already derives; the Java-side motivation is out of scope |
| Byte-for-byte `lazy val` reconstruction | A forwarding getter is functionally equivalent |
| A consumer-side `dotc` plugin reading `@Metadata` | The classpath is already fixed when a compiler plugin runs |
| scala-cli-native in-process integration | No extension point; use `scala-cli export` |

## Not supported yet, could change

| Construct | State |
|---|---|
| Value class as a top-level or object property, nested-class member or interface member | An interface's abstract property getter is broken (the real accessor is name-mangled and no forwarder reaches it); the other positions are unmeasured |
| Default arguments on abstract and interface members | Only concrete-member defaults ship through the constructor path |
| `copy()` default omission | Supports trailing defaults plus one non-final drop |
| Nested plain-class `val` accessor naming | Emits an accessor name that does not match |
| Inner class of a generic outer, consumer path | Falls back to Java interop |
| `class X : Interface<Concrete>` as a mixin parent | Pickler gap |
| Function-literal-with-receiver DSL ergonomics | Functional use ships; there is no matching Scala syntax. `kotlinx.html` shows the limit: `div(null)` is ambiguous and `body(null) { ... }` needs a genuinely curried method |
| `kotlin-reflect` rich surface (`.call`, `.members`) | Needs the consumer's own `kotlin-reflect` jar |
| Metals and BSP-visible symbols (sbt, Mill) | Unverified |
| Extension property with context parameters | Skipped with a diagnostic; the Scala caller sees `value tagged is not a member of Int` |
| `.klib` input, KMP Android (`.aar`) target | Need a new front end or a different packaging model |

## Known rough edges

- A `Nothing`-typed class or interface member, including Arrow's `Raise.raise`, has no forwarder.
- A Kotlin `object` seen from Scala is Kettle's forwarding singleton, not Kotlin's own instance. Arrow's `None` is `arrow.core.None$` in Scala and `arrow.core.None` in Kotlin, so a `None` built in Scala and passed into Kotlin code that matches on it (`Option.fold`) throws `NoWhenBranchMatchedException`. `Some`, `Either.Left` and `Either.Right` are real classes and work.
- Multi-file facades on the IR path emit one `$package` object per source file where the metadata path emits one per package.
- A stale derived-jar cache can hide a fix; delete the [cache directory](usage.md#configuration) and build again.
