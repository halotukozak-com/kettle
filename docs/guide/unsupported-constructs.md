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
- A body that needs only the class (`is`, `as`, `T::class.java`, `enumValues<T>()`, `enumValueOf<T>()`, `arrayOf`, `arrayOfNulls`, `toTypedArray`, and the class literal of an `Array<T>` that another reified function receives as its type argument, as mockito-kotlin's `aryEq` does with `createInstance`) takes `using ClassTag[T]`. It works with default-valued parameters, context parameters, a `vararg` parameter, multi-file facades and `try`/`catch`. A `vararg` of a top-level function is a repeated parameter, also in the middle of the list: it ends its Scala parameter clause, the parameters after it form the next clause, and the evidence clause stays last. mockk's `mockk<T>(name, relaxed, vararg moreInterfaces, relaxUnitFun, block)` is `mockk[T](name, relaxed, moreInterfaces*)(relaxUnitFun, block)(using ClassTag[T])`, so `mockk[T]()` compiles with no interfaces. When a defaulted parameter before the vararg has the vararg's element type, the overload that omits it would be ambiguous with the full one, so it takes the vararg in a list of its own, `f(x)(rest*)(block)`, and a third overload `f(x)(block)` leaves the vararg out. The same holds when the vararg is last: for `fun f(x: String, d: Int = 2, vararg rest: Int)`, `f("a", 3)` passes `d`, while omitting `d` is `f("a")` or `f("a")(1, 2)`, not `f("a", rest = xs*)`. Every positional call Kotlin accepts works, also with several such parameters. A named call is limited when two omissions leave the same Scala parameter types: of `fun f(x: String, a: Int = 1, b: Int = 2, vararg rest: Int)` only the overload keeping `a` exists, so `f("a", a = 3)` compiles and `f("a", b = 3)` does not. The vararg stays an array when a function has a value class in its signature.
- A body that asks for `typeOf` derives as an `inline` method that passes `KTypeOf[T]` from `kettle-runtime-reflect`; see [Runtime](runtime.md).
- A body that delegates to an inline reified function, of the same module or of another one, is followed into the callee: from its source for the same module, and with the author-side plugin from its compiled body on the compile classpath for another module (kotlin-stdlib's `filterIsInstance`, Ktor's `typeInfo`, Koin's `get`). The callee's compiled body must use the type only for `is`, `as`, `T::class`, `typeOf`, an array of it or its enum constants; one that calls a member that is not public stays refused. A call with a concrete type argument (`typeInfo<String>()`) leaves nothing to rewrite. A type argument `T?` reaches the callee's `is`, `as`, `T::class` and `typeOf` like `T` (Ktor's `SSESessionWithDeserialization.deserialize(event)`).
- A suspend lambda in the body that kotlinc compiles into a coroutine class of its own (a handler passed to a non-inline function, with `typeOf`, a suspend call that is not a tail call, or a `crossinline` parameter invoked inside) is cloned with the evidence, in plugin mode too. Ktor's typed `post`, `put`, `patch` and `query` route builders derive this way.
- A reified type that is only null-checked as a platform-typed Java result (`Mockito.mock(T::class.java)`, `Class<T>.cast`), a lambda converted to a Java functional interface, and a lambda a followed callee hands to a non-inline function (Koin's `lazy { get<T>() }`) derive like any other use.
- A body that instantiates a plain object expression whose superclass is generic in a reified parameter (`object : TypeReference<T>() {}`), one for each reified parameter of the function, derives as an `inline` method that creates that object at the call site, so the caller's concrete type reaches the generic superclass; see [Runtime](runtime.md#captured-superclass-types). It needs `kettle-runtime-reflect` on the compile classpath, and a caller whose type argument is abstract is a compile error. Kodein's `bindSingleton`, `bindEagerSingleton`, the creator-only `bindSingletonOf` and `instance` derive this way.

For a generic extension function whose receiver type mentions none of its type parameters, and whose overloads in the same file facade, class or object all are such extensions, the type parameters follow the receiver, as in Scala's `extension (i: Int) def f[R](p: Int)`. Type arguments go after the receiver:

| Call | Result |
| --- | --- |
| `7.f[String](1)` | Compiles. |
| `f(7)[String](1)` or `K.f(7)[String](1)` | Compiles. |
| `f[String](7)(1)` | Does not compile: the type arguments are not on the function name. |

The type parameters stay on the function name when the receiver type mentions one of them (`fun <T> List<T>.f()`), when a `using` clause precedes the receiver (a context parameter of an open or abstract function, of a member of an interface, value class or nested class, or of a name that shares overloads with one of those), and when an overload of the same name cannot move them: multiplatform-settings declares `Settings.set(key, value: Int)` next to a reified `set`, and Scala resolves an overload on the receiver clause before it sees type arguments. Explicit type arguments then go ahead of the receiver, `f[String](list)`, and `list.f[String]` does not compile. With a `reified` parameter that the other arguments do not determine, it fails with `No ClassTag available`.

A reified function that tests a primitive receiver itself (`(this as Any) is R` in `fun <reified R : Any> Int.f()`) is not derived. kotlinc folds the check to a constant and leaves the marker with nothing after it to rewrite, so even Kotlin's own call of the function fails at run time with `UnsupportedOperationException`.

Checked with Scala 3.9.0.

Refused:

- A member of a class that has a value class in its signature, or a member of a value class. Members of an `object` or companion, and other members of a top-level or nested class (Koin's `Module.single`, kotlinx-serialization `Json.encodeToString`), derive. A function or member that asks for `typeOf` derives as an `inline` method that passes the `KTypeOf` given to a flat method taking it, so its signature names no `KTypeOf` and only a call of that method needs `kettle-runtime-reflect`.
- An object expression whose superclass is generic in the type parameter when it has an initializer block or a member of its own (an override such as `override fun test(value: Any?) = value is T` that reads the type, or any other), state, an interface or constructor arguments. Only an empty `object : Super<T>() {}` derives, because the caller creates that object where the type is known, so an initializer would not run and a member would need a copy of the class for each type argument. It is also refused when a function with several reified type parameters captures only some of them or one object expression captures two. A member of a nested class or of an interface is not derived. With the author-side plugin it is refused whatever its shape. Ktorm's `typeRef` and `typeOf` (`object : TypeReference<T>() {}.referencedType`) are therefore refused in plugin mode and derive in derived-jar mode.
- A `suspend` function whose suspend call leaves an object under construction or a reference of unknown type on the operand stack. A reified `suspend` function is derived by kotlinc's own coroutine transformer, the same code that compiles a `suspend` function in Kotlin, in plugin mode and when deriving a jar alike, so its state machine, continuation class, `try` handling and `$default` bridge are the ones kotlinc would build. This needs the `kotlin-compiler-embeddable` jar of the Kotlin line that compiled the input on the class path of the tool that derives; without it, or with a line the adapters do not cover, the function is refused with a reason that names the artifact. A reified `suspend` function that is a member of a companion or an `object`, calls a non-public member of its facade, holds a monitor or an `invokedynamic` other than string concatenation stays refused. A `suspend` function whose body is nothing but a call of a compiled overload of its own name is covered by the exception below. The exception, when deriving a compiled jar, is a function that does nothing but call a compiled overload of its own name taking one more parameter, which it builds from the reified markers (`fun <reified R> f(a) = f(a, Info(R::class, typeOf<R>()))`), also when the overload returns `Unit` and the markers sit in a nested inline function such as ktor's `typeInfo<R>()`. Arrow's plain `respondOrRaise` derives this way. It derives as a variant that takes the `KTypeOf` evidence, builds that parameter from it and calls the overload with its own continuation, so the overload's coroutine does the work. A defaulted parameter is allowed when the `$default` bridge is the one kotlinc generates (constant defaults only); the variant of the bridge fills the omitted arguments and makes the same call. Those limits belong to this exception alone: a function that changes an argument, passes them in another order, computes a default by a call or does anything else besides the call is not a delegation, so it is derived by the coroutine transformer like any other `suspend` function when it takes one of its shapes.
- With the author-side plugin, a lambda passed to a `crossinline` parameter of another function.
- A reified function whose inline lambda is captured by an anonymous object with a `suspend` method, as in KStateMachine's `initialDataState` family. It is refused with the author-side plugin and when deriving a jar; tracked in [#677](https://github.com/halotukozak-com/kettle/issues/677). The `Flow.filterIsInstance` shape, an anonymous object whose `suspend` method wraps another anonymous object with a `suspend` method, derives: the continuation classes kotlinc generates for those methods are cloned with the type evidence. So do kotlinx-coroutines' `combine` and `combineTransform` over an `Iterable` of flows, whose reified array factory (`arrayOfNulls<T>`) and `toTypedArray` of a flow list sit in the same kind of classes.

## Nested-class type reference

A nested class with a backticked name that is not a Scala identifier cannot be referred to from Scala. A signature that mentions a refused class is refused too.

## @JvmInline value class

A value class keeps its own Scala type in parameters, receivers and return types, also with default arguments and in `suspend` functions. The exception is a `suspend` function with a `vararg` that either has no default argument or returns a value class: its value class parameters have the underlying type.

A `vararg` of an unsigned type (`vararg xs: UInt`, `ULong`) derives. A top-level function takes it as a repeated `Int*` (`Long*`) parameter, and the call reaches the name-mangled Kotlin host with the array rebuilt from the arguments. A member of an ordinary class takes the host array, so Scala passes an `Array[Int]`, beside the repeated twin described next. Scala sees the underlying primitive rather than `UInt`.

A `vararg` of a class member is the host array in Scala (`f(x, Array(1, 2))`). A final, concrete member of a top-level class additionally has a twin that takes it as a repeated parameter, so `f(x, 1, 2)`, `f(x)` and `f(x, xs*)` compile, with a context parameter, a value class or `suspend` too. The overloads that omit a defaulted parameter get the twin too, taking the repeated parameter in a list of its own: `f(x)(1, 2)`. An open or abstract member, a member of an interface, a nested class or a value class, and a `vararg` of a generic element keep only the array form.

A generic value class as a type argument of a supertype derives. Kotlin itself rejects a value class as a direct supertype.

A non-null generic value class works as a primary-constructor parameter of an ordinary or `data` top-level class, including one other classes extend and one whose constructor has defaulted parameters. Scala passes the boxed value class, and the class gets a constructor of that shape that unboxes it into the real one. For a `data` class, `apply`, `copy`, the accessors, `_N`, `unapply`, `fromProduct` and `productElement` all use the box class, boxing and unboxing around kotlinc's erased field and constructor.

A generic value class with an upper bound other than `Any` (`Box<T : CharSequence>`) can be constructed (`Box("a")`) and passed as a top-level parameter, also as a nullable one (`Box<String>?`): the bridge hands the host its underlying `CharSequence`, or null.

A non-null value class, generic or not, works as a context parameter (`context(b: Box<String>)`, `context(b: Box)`) of a top-level function or a class member, and as the receiver or a context parameter of an abstract function. Scala sees the value class itself in the `using` clause or the receiver position; Kotlin implementors and Scala implementors of an abstract member both work.

A non-null generic value class works as a parameter of a plain `suspend` function, top-level or a class member. A `suspend` function that also has a receiver, context parameters, default arguments or a `vararg`, or is abstract, still refuses it.

A non-null generic value class also works as the return type of a `suspend` function, top-level, a class member or an abstract interface member (`suspend fun receiveCatching(): ChannelResult<E>`). Scala sees the value class itself, and a Scala implementor of the abstract member and a Kotlin caller reach each other through the mangled method.

A non-null generic value class works as a read-only (`val`) property that is abstract, declared in an interface or overridden, in Kotlin and in Scala. The property keeps its boxed Scala type, and the typed getter and the mangled Kotlin one reach each other, so a Scala subclass can implement it and Kotlin code can read it. An abstract or overriding `var` of one still refuses it.

Refused:

- A generic value class as a constructor parameter of a nested class, an abstract or sealed class, or a class whose constructor is not public.
- A generic value class as a context parameter of a `suspend` function or of a member of a value class, and a nullable one anywhere as a context parameter or an abstract receiver.
- A nullable generic value class as a `var` (a non-null one works, as a class member and at the top level).
- A non-null `kotlin.Result` parameter of a primary constructor that is `private` or `protected` and not a sealed class's. kotlinc types the parameter as `Object` and Scala could not call the constructor anyway, so the class is not derived. A top-level, nested, inner, abstract, sealed, data or enum class with a public or `internal` constructor derives: it gets a public constructor over the boxed `Result` that unboxes into kotlinc's. A nullable `Result<T>?` parameter needs no bridge: kotlinc keeps the plain `Result` type for it.

The companion `apply` runs the class's `init` blocks, so an argument they reject throws as it does in Kotlin. For a value class over another value class, `apply` takes the innermost underlying value and only the outer class's blocks run.

No `apply` is generated for a value class with a `private` constructor or one declared inside a companion. An `internal` constructor gives a `private[<package>]` `apply`. Kotlin `internal` is scoped to a module and `private[<package>]` to a package, so the factory is visible to all code in that package, whichever module it is in. In the empty package the `apply` is private to the empty package, so only Scala code in the empty package can call it, in any module. Unsigned values cannot be written as literals in Scala. With `import halotukozak.kettle.runtime.*` in scope, a non-negative `Int` or `Long` literal converts to `UInt` or `ULong`, an `Int` literal from 0 to 255 to `UByte` and one from 0 to 65535 to `UShort`, where Kotlin expects one, so `addU(2, 3)` compiles. As in Kotlin only literals convert: an out-of-range literal, an `Int` variable or any other expression is a compile error (a `Long` literal converts only to `ULong`, as in Kotlin), and the value is converted explicitly with Kotlin's own extensions, which Scala sees after `import kotlin.*`: `value.toUInt()`, `value.toULong()`, `value.toUByte()` or `value.toUShort()` on an `Int` or `Long`. They follow Kotlin's bit-pattern rules, so `(-1).toUInt()` is 4294967295. `kotlin.UInt(5)` does not compile: the constructor of a Kotlin unsigned type is private. The conversions are macros in `kettle-runtime`, so the import is needed; they cannot live in the `UInt` companion, which comes from the derived stdlib that `kettle-runtime` itself depends on.

A Scala class can implement an abstract member of an interface or abstract class that takes or returns a value class and write the value class itself (`def handle(o: Ordinal)`). The Kotlin type keeps the typed member, adds a mangled `handle-<hash>` method that boxes its argument and calls it for Kotlin callers of a Scala implementor, and a typed default over the mangled one for Scala callers of a Kotlin implementor. This also holds for a member with a defaulted parameter, whose overloads that leave it out take the value class too, and for one with a `vararg` of another type next to the value class. An abstract `suspend` member is not bridged and keeps the erased underlying type, and so does a `vararg` of a non-generic value class itself. A Scala class can also override an `open` member with a body, or an interface default method, that takes or returns a value class, and Kotlin callers of the member reach the override. In the derived class file the Kotlin body moves to a private method and the mangled method calls the typed override when there is one; a `super` call from Scala or Kotlin still runs the inherited body. Finding the override uses reflection on each call from a subclass or implementor, which costs time on a hot path. The override stays a compile error (`cannot override final member`) for a `protected`, `internal`, `suspend` or `vararg` member and for a member the Kotlin type has no typed bridge for. A Scala override of the typed method is not reached by Kotlin callers when the class extends a Kotlin class, compiled without Kettle, that itself overrides the member. An `open` property of a value class type is typed as the underlying type in Scala and is emitted `final`, so a Scala override is a compile error (`cannot override final member`) instead of a silent miss by Kotlin callers; override it in Kotlin.

## Value classes as Scala `AnyVal`

With the `valueClassAnyVal` [feature](usage.md#features-gradle) on, a value class that is top-level, non-generic, has no supertype and wraps a primitive (`Int`, `Long`, `Short`, `Byte`, `Boolean`, `Char`, `Float`, `Double`) is a Scala `AnyVal` class. Any other value class keeps the representation described above.

```kotlin
@JvmInline
value class Meters(val value: Double)

class Box(val m: Meters) {
    var mutM: Meters = m
}

data class Pointy(val m: Meters)

fun makeBox(v: Double): Box = Box(Meters(v))
```

```scala
val b = Box(Meters(5.0))
b.mutM = Meters(9.0)
val p = Pointy(Meters(4.0))
p.copy(m = Meters(1.5)).m.value.toString
```

What derives:

- Top-level functions that take or return the class, also `suspend`, defaulted and `reified` ones.
- A nullable position (`Meters?` as a parameter, a return type, a receiver, a property or a primary-constructor parameter, also inside the members of the class itself and on an abstract, defaulted or delegated interface property). It is `Meters | Null` in Scala and erases to `Object`: pass `null` or a `Meters` and read it back with `.nn` or a null check. Scala 3 has no way to make `Meters | Null` unbox, since a value class cannot erase to its underlying type once it is a union member, so the nullable form is boxed and the caller must unwrap it (`.nn`, `match`, or `Option(x)`); a null-friendly overload would collide with the erased `Object` signature.
- Non-null constructor parameters, properties (`val` and `var`) and `data class` and `enum class` entries that hold it.
- A context parameter of it, on a function, a member and a member of the class itself.
- The class's own public methods, also defaulted, `suspend`, generic and extension ones, and its properties, also a `var` with custom accessors, and members that take or return another value class such as `Label` or `Box<String>` (`p.plus(q)`, `p.tag("x")`, `p.recorded = 4.0`). A `var` typed by it at the top level, in an `object` or in a companion is assigned and read from Scala too. A `suspend` member is called through `Future.fromSuspend`, and a member extension takes its receiver as a first argument (`m.scaled(4)()`).
- Members of classes, objects and interfaces that take or return it. An open member or an interface member with a body can be overridden from Scala, and a Kotlin override is reached from Scala callers.
- A top-level function over such a class that shares its erased signature with another overload gets the class name appended to its Scala name (`describe$Cents`) and loses its operator alias. A member overload that shares one is skipped with a diagnostic. With `curriedInline` on, a trailing-lambda function over such a class also gets its curried form.

What is refused with a diagnostic:

- A member of the class itself that holds a `kotlin.Result` derives in every position: a non-null parameter or return, a nullable `Result<T>?` (kotlinc keeps the plain type there), a `val` or `var` property and a `suspend` member, whose bridge passes the suspension marker through instead of boxing it. A nullable value class over a reference type (`Label?`) derives as its underlying type (`String`), like in a member of any other class, and a nullable one over a primitive that is not derived as `AnyVal` (`Duration?`) stays the boxed class. A non-null parameter, return, `val` or `var` of another value class (a generic `Box<String>`, a `String`-backed `Label`, `UInt`, a nested value class) derives: the forwarder unboxes the argument and boxes the result around kotlinc's own method, and Scala sees the class itself, so `m.named(Label("p-")).text` works, and the setter of such a `var` unboxes its argument.
- An interface member with a body that takes or returns the class and is `suspend`, `vararg` or has a defaulted parameter. This is a limit: kotlinc compiles such a member to a method named `bump-<hash>` (plus a static `$default` helper for defaults), and only that mangled name is overridden by a Kotlin implementor. From Kotlin 2.3 the method is a `default` interface method; up to 2.2 the body lives in `$DefaultImpls` and the interface method is abstract. A Scala implementor would inherit a forwarder that bypasses such an override, and the dispatch that serves a plain open member cannot cover the default-argument helper, the repeated parameter or the continuation. The member is skipped with a warning naming it; the interface and its other members still derive, a Scala class implementing the interface compiles without it, and Kotlin callers still reach the Kotlin body and any Kotlin override, except on Kotlin 1.9 to 2.2, where a Scala implementor that does not override the mangled `bump-<hash>` method fails with `AbstractMethodError` when Kotlin calls the body, because there is no default method for it to inherit.
- A class type parameter bounded by it (`class Holder<T : Meters>`). This is a limit: scalac erases the bound to the class itself, while kotlinc erases the type parameter to the underlying type (the field, the getter and the constructor of `Holder<T : Meters>` are typed `D`, not the value class), so no signature can link to both. The class is skipped with a warning naming the type parameter. A type parameter of a function or method bounded by it (`fun <T : Meters> keep(t: T): T`) derives, at the top level, in a class and in an interface member, when it occurs directly and non-null in the signature. A nullable (`T?`), nested (`List<T>`) or context-parameter occurrence keeps the bound and is refused like the class type parameter.
- `kotlin.time.Duration` and the unsigned types (`UInt`, `ULong`, `UByte`, `UShort`) keep their current representation: they live in the Kotlin standard library that Kettle derives once for every consumer, so their shape cannot depend on a consumer's feature setting.

Kotlin does not allow a `vararg` of a user value class, so there is nothing to derive for it.

## Annotation classes

A Kotlin annotation class is not derived: no Scala definition is generated for it, and the front end reports its skip. Scala reads it from the compiled class file instead, so applying it works as for a Java annotation, with named arguments, including a defaulted parameter and a `KClass` parameter. The runtime-visible attribute on the Kotlin class is unchanged.

An explicit array of enum constants as an annotation argument does not compile (`not a constant`). A derived Kotlin enum is a Scala enum, and scalac accepts only a Java enum as an annotation constant. An empty default array keeps working.

## Object and companion shapes

Limits of how a Kotlin `object`, a companion and a class constructor are derived:

- A member with the same name as a nested class or object of the same `object` (`fun Name(...)` next to `data class Name`): the member is the one `Registry.Name(...)` selects. The nested type stays usable as `new Registry.Name(...)` and in type positions, but its companion or object value, and so a `case Registry.Name(v)` pattern, is not reachable.
- A `typealias` nested in an `object` is not exposed; members that mention it are typed with the aliased type.
- A companion of a nested class or interface is reachable as `Outer.In.make()` and under its own name (`Outer.In.Companion.make()`, `Outer.In.Factory.make()` for `companion object Factory`), also two levels deep. A companion that implements an interface can be passed where that interface is expected.
- A class declared in a companion object is a member of the owner and of the companion handle: `Widget.Row` and `Widget.Companion.Row` name it, and `new Widget.Row(5)` creates it. A class declared in an `enum class` is a member of the enum's companion: `Mode.Tag`, `new Mode.Tag("y")`.
- A companion of an `enum class`: its declared members are callable as `Op.parse(...)`, but the bare enum name is not the companion instance.
- A companion that declares `@JvmStatic`, `const` or `@JvmField` members, or a class that hosts nested declarations, data, value and sealed classes: the bare owner name is a Scala companion module, not Kotlin's own companion instance.
- A class with a `private` primary constructor cannot be created or extended from Scala. A public secondary constructor of a class, including a nested or inner one, derives, with its defaulted parameters, as in the secondary-constructor rule below.

## Default argument

Defaults work for functions, methods and constructors. When omitting a parameter would produce the JVM signature of an overload the Kotlin source declares, the call goes to that declared overload, as in Kotlin, and nothing is reported. When two overloads with defaults both reach the same shorter call, the one that omits fewer defaulted parameters is used, as in Kotlin. An omitted-default form that erases like another overload but has different Scala parameter types, for example `Box<Int>` and `Box<String>`, is kept next to it under a distinct JVM name: a `@JvmName`-renamed overload keeps its real name and any other gets `<name>$omit$<mask>`, so a Scala call picks between the two by argument types. Three cases give no shorter overload:

- Omitting two different parameter sets of one function leaves the same Scala parameter types, as with two defaulted `Int` parameters that Kotlin tells apart only by argument name. The overload that keeps the earlier parameter is derived, so a positional call binds as in Kotlin: for `fun tag(first: Int = 1, second: Int = 2, block: () -> String)`, `tag(9, block)` sets `first`. The other set is reported, and the caller passes the parameter: Scala cannot declare both overloads without making the positional call ambiguous (tracked in [#441](https://github.com/halotukozak-com/kettle/issues/441)).
- Omitting a parameter of a constructor would produce the signature of another constructor whose Scala parameter types differ. A constructor cannot be renamed, so the caller passes the parameter.
- An extension function declared as a class member.

A function with context parameters and defaults declares its `using` clause last, after the value parameters, so a default is omitted as usual, `f(1)`, and an explicit context goes after the value arguments, `f(1)(using c)`. Scala 3 cannot choose between overloads that mix the two clause orders, so every contextual overload of that name declares the clause last, also one without defaults. This covers top-level functions, `object` and companion functions, and final class members.

Other contextual functions keep the `using` clause first, `f(using c)(x)`, and every parameter must be supplied; a defaulted one is reported:

- An `open`, `abstract` or overriding function.
- A member of an interface, a value class, a nested class, an `enum class` or its companion, and a member extension.
- A class member whose signature holds a value class.
- A function with a generic value class as a context parameter, or with more than 32 context and value parameters together.
- Every overload of a name of which one falls in the cases above, or of which two would declare one signature with the clause last. A member without defaults counts as a possible override when its class has a supertype.

Overloads inherited from a supertype are not checked: when a supertype declares a contextual `f` and the class adds another `f` with defaults, Scala may find no overload for a call.

A public secondary constructor of a class, including a nested or inner one, derives with or without defaults, also next to a primary constructor that takes a generic value class. A non-generic value-class parameter, such as `kotlin.time.Duration`, is taken as its underlying type, as in the primary constructor. One in a value class, with a nullable or generic value-class or unrepresentable parameter type, or in an inner class with a value-class parameter, is not derived, and its refusal names which.

A secondary constructor is called with `new` in Scala. A bare call such as `Invalid(a, b, c)` only works for the primary constructor, as for any Scala 3 class, whose universal `apply` is created for the primary constructor only; Kettle adds no companion `apply` for a secondary one. A `vararg` last parameter of a secondary constructor is a repeated parameter in Scala:

```kotlin
data class Invalid(val errors: List<ValidationError>) {
    constructor(head: ValidationError, vararg t: ValidationError) : this(listOf(head, *t))
}
```

```scala
new Invalid(a, b, Missing("c"))
new Invalid(a, more*)
```

## Trailing lambda

A function whose last parameter is a lambda, such as `fun Html.body(classes: String, block: Body.() -> Unit)`, can, with the [`curriedInline` feature](usage.md#features-gradle) switched on, be called with the lambda in a second parameter list: `h.body("c") { b => ... }` next to the flat `h.body("c", b => ...)`. The second form is an `inline` overload that expands to the flat call at the call site, so it adds no class or method to the derived jar. It is derived for top-level functions, extension functions on a top-level owner and `object` members, also for each overload that omits defaulted parameters (`div(classes = "x") { ... }`), and for a generic function or an extension on a generic receiver (`fun <T : Tag> T.div(...)`), where the type parameters and their bounds are kept, so a receiver outside the bound is still rejected. It needs at least one parameter before the lambda and nothing else special: no context parameter, `vararg`, `suspend` or reified parameter, and not abstract. A member of a generic class gets no curried form. The cost is one extra declaration per qualifying overload: for kotlinx-html about 560 of them, of which about 150 are on a generic receiver; those add about 32 KB (+8%) of TASTy to the derived jar, and a consumer compile of a kotlinx-html file takes about 4% longer. The overloads are off by default; set `curriedInline = true` in `kettle { features { } }` or in a `library(...)` block, see [Features](usage.md#features-gradle).

One flat call needs an import once the curried overload exists: an explicitly typed lambda passed by name after an omitted default, such as `f(7, block = (i: Int) => i)` for `fun f(x: Int, d: Int = 10, block: (Int) -> Int)`. Scala types a named argument before it picks among the overloads, so the lambda never sees the expected `Function1` and fails with `Found: Int => Int, Required: kotlin.jvm.functions.Function1`. With `import halotukozak.kettle.runtime.*` the call compiles: `kettle-runtime` converts a Scala function of up to 22 parameters to the matching `kotlin.jvm.functions.FunctionN`. Without the import, the lambda without a parameter type (`f(7, block = i => i)`), the block positionally (`f(7, (i: Int) => i)`) and the second parameter list (`f(7)((i: Int) => i)`) still compile, as does every call with `curriedInline` off.

## Suspend lambda parameters

A Kotlin parameter of type `suspend (A) -> R` compiles to `Function2[A, Continuation[R], Object]`, so a Scala caller has to wrap the lambda: `flow.onEach(suspend[Int, Unit](...))`, and `flow.map(_ * 2)` fails with "Wrong number of parameters, expected: 2". With the [`suspendLambdaOverloads` feature](usage.md#features-gradle) switched on, the function also gets an `inline` overload that takes `A => Suspend[R]` and wraps the lambda with kettle-runtime's `suspend0`, `suspend`, `suspend2` or `suspend3`:

With a Kotlin `fun applyTwice(x: Int, block: suspend (Int) -> Int)` and a derived `suspend fun plusOne(x: Int)`, both `applyTwice(3, _ * 2)` and `applyTwice(1, x => plusOne(x))` compile: the lambda body may call another suspend function.

The overload is derived for top-level functions, extension functions on a top-level owner, `object` members and members of non-generic classes (tested with a final-by-default Kotlin class), also for each overload that omits defaulted parameters. It leaves no JVM method, so it adds one declaration per qualifying overload and no bytecode. Scala picks between the literal form and the new one by the lambda's parameter count, so `suspend[Int, Int](_ * 3)` keeps working. The overload also covers a `suspend` lambda that returns `Unit` (the adapter hands Kotlin `kotlin.Unit` for a Scala `()`), one without parameters (`onceS(() => ...)`), and the curried form with `curriedInline` on (`run2(1)(i => i + 7)`). A lambda without a parameter and one whose parameter has a type annotation (`(i: Int) => i + 1`) is typed before Scala picks among the overloads, so it needs `import halotukozak.kettle.runtime.*`: `kettle-runtime` converts such a function to the one returning `Suspend`. These shapes get no overload:

- A function that is itself `suspend`, or has a context parameter, a `vararg` or a reified parameter, or is abstract.
- The members of a generic class.

The overload is also checked against the real kotlinx-coroutines-core jar: with the feature on, a consumer compiles and runs `flow.map(_ * 2)` and `flow.filter(_ % 4 == 0)` on a derived `Flow` and collects the result.

It is off by default; set `suspendLambdaOverloads = true` in `kettle { features { } }` or in a `library(...)` block.

## Abstract `var` of a generic interface

A Scala class cannot implement an abstract `var` that a generic Kotlin interface declares:

```kotlin
interface Cell<T> {
    var value: T
}
```

```scala
final class ScalaCell extends Cell[String]:
  var value: String = "a"   // error: variable value of type String misses a target name annotation @targetName(getValue)
```

No spelling of the member compiles. A `@targetName("getValue")` on the `var` is then rejected as one the overridden member does not have, with or without `override`, and a `def value` with a `def value_=` pair fails with "cannot override a mutable variable". The same holds for `Cell[Int]` and for `Cell[Id]` with a value class `Id`. A read-only `val` of such an interface is implemented with `@targetName("getValue") val value: String`. An interface `var` of a non-generic type (`var n: Int`) and an abstract `var` of an abstract class, generic or not, are implemented with a plain `var`.

What works for a generic interface is to extend a Kotlin class that already implements it, or to hold one and pass it where the interface is expected:

```scala
final class StringCell extends KotlinCell[String]("a")   // KotlinCell<T>(initial: T) : Cell<T>, declared open
```

This is checked for `String`, `Int` and a value class as the type argument. A `Cell<Nothing>` was not measured. A Kotlin class that overrides the interface `var` with a value class type (`override var value: Id` in a class that implements `Cell<Id>`) derives, and Scala reads and writes it through both the class and the interface.

## Member name collision with a synthesized member

Scala cannot hold two members with one name and erased signature, so one is skipped:

- Two operators that map to one name, such as `get(Int)` and `invoke(Int)`, both `apply(Int)`.
- A factory function named like its class, when the companion already has that `apply`. An extension function named like its class stays a package-level function.
- An operator alias whose name another member already has with the same erased parameters. Kotlin's `set` is aliased as `update`, so a class that also declares a plain `update` of the same erased shape keeps only the plain one:

  ```kotlin
  class UpdateBuilder {
      operator fun <T, S : T, E : Expression<S>> set(column: Column<T>, value: E) { ... }   // alias `update` is skipped
      fun <T, S : T> update(column: Column<T>, value: Expression<S>) { ... }                // kept as written
  }
  ```

  From Scala, `builder.update(column, expr)` reaches the plain method and `builder.set(column, expr)` the operator; only the assignment form `builder(column) = expr` resolves to the plain `update`.
  Giving the skipped alias its own JVM name does not help (measured with Scala 3.9): `@targetName` makes the two `update` overloads differ in the class file but not for overload resolution, and every `update(column, expr)` call and `builder(column) = expr` then fails with `Ambiguous overload`, including the plain method that works today. Skipping the alias is the only form that keeps the plain `update` callable.
- Operators that differ only in nullability, such as `set(column: Column<ID>, value: T)` beside `set(column: Column<ID>, value: T?)` with distinct `@JvmName`s (Exposed's `CompositeID`). Both have one Scala signature, so their `update` aliases collide, one of them is skipped, and a Scala call of `set` with either is an `Ambiguous overload` in plain Scala; the overload taking `ID` stays callable under both `set` and `update`, including `builder(column) = id`.
- A value-class overload that erases to the same Scala signature as another overload, such as kotlinx-io's `ByteString(vararg UByte)` beside `ByteString(vararg Byte)`. The plain overload is kept and the value-class one is skipped with its default-argument overloads; pass the underlying type (`ByteString(bytes: Array[Byte])`) from Scala.
- An extension function with the name of a companion object, such as ktor's `fun HttpClientConfig<*>.WebSockets(...)` beside `companion object WebSockets`. It cannot become the companion's `apply` because it has a receiver, so it stays a package-level function and a selection through `WebSockets` may resolve to the companion; call it through its package-level name.

These skips are tracked in [#680](https://github.com/halotukozak-com/kettle/issues/680).

## Overloads that differ only in a lambda's result type

Kotlin declares one function once per result type of its selector and tells the overloads apart with `@OverloadResolutionByLambdaReturnType` and `@JvmName`: kotlin-stdlib's `sumOf` takes `(T) -> Int`, `(T) -> Long`, `(T) -> Double`, `(T) -> BigDecimal` and the unsigned and `BigInteger` forms, and kotlinx-coroutines' `debounce` takes `(T) -> Long` or `(T) -> Duration`. Every overload is derived under the Kotlin name, the renamed ones carrying `@targetName` with their real JVM name. Scala picks one from the lambda's result type only when the lambda parameter is typed:

```scala
import kotlin.collections.*
val list = words()
val ints = list.sumOf((s: String) => s.length)
val longs = list.sumOf((s: String) => s.length.toLong * 10L)
```

An untyped lambda (`list.sumOf(s => ...)`) is an `Ambiguous overload` error, because Scala needs the parameter type before it can type the body. Give the parameter a type. The lambda must return the Scala `Int`, `Long` or `Double`; a boxed result such as `Integer.valueOf(...)` (issue #473's example) does not compile and has no workaround. The parameter is a `kotlin.jvm.functions.Function1[T, Int]` and so on, and Scala adapts the lambda to each overload's function type separately: a lambda returning `Integer` fits none of them. A `Conversion` or `implicit def` from `Function1[A, Integer]` to `Function1[A, Int]` is not consulted either (measured with Scala 3.9.0), and the error names the last overload (`Required: java.math.BigDecimal`). Return a primitive, as in `s.length`. The overloads are not reachable under their JVM names (`sumOfInt`, `debounceDuration`) any more.

## Class type parameter with several interface bounds on Scala 3.3

A class type parameter with several interface bounds, one of them generic (`class Ranked<T> where T : Comparable<T>, T : Serializable`). kotlinc compiles the class against the first bound declared; dotc on Scala 3.3 (older than 3.5.2) erases the intersection through its own rule (here `java/io/Serializable`, the lowest internal name). The derived class therefore carries an extra constructor, accessor and member overload with the Scala erasure, which delegates to the real one, and a Scala 3.3 call links. Scala 3.5.2 and newer (measured up to 3.10.1) honour the Scala 2 sourced mark Kettle writes into the `.tasty` file and erase to the first bound, so they call the real members.

One shape cannot work on Scala 3.3 (older than 3.5.2): a member taking the type parameter beside one taking another of its bounds (`fun pick(x: T)` beside `fun pick(x: Serializable)`). Both erase to `pick(Serializable)` there, no overload is added for the clash, and a Scala call of either reaches the member Kotlin declares for `Serializable`. Scala 3.5.2 and newer keep the two apart. The derivation cannot tell which Scala version the consumer uses, so it keeps both members and prints no warning. On a consumer built with Scala 3.3, give the two members different names.

## Method type parameter with several bounds on Scala 3.3

A method type parameter with several bounds (`fun <T> pick(a: T): T where T : Comparable<T>, T : Serializable`) is erased by kotlinc to its first bound and by dotc 3.3 through its own rule. Top-level functions, `object` members and concrete class members get an extra forwarder or overload with the Scala erasure, so a Scala 3.3 call links. Scala 3.5.2 and newer honour the Scala 2 sourced mark Kettle writes into the `.tasty` file (measured up to 3.10.1) and call the real members.

A vararg or defaulted class member of such a method links on Scala 3.5.2 and newer only: on Scala 3.3 the call fails with `NoSuchMethodError`. An `inline` member keeps Scala 3's own erasure and is unaffected. The derivation cannot tell which Scala version the consumer uses, so it prints no warning.

Separately, a Java static inherited from a superclass, which multi-file facades rely on (kotlin-stdlib's `sorted` and `maxOf`), is reachable only from Scala 3.10.1 ([scala/scala3#27176](https://github.com/scala/scala3/issues/27176)). The backport to the 3.9 LTS was declined and none is open for 3.3.

## Annotation class

A Kotlin annotation class is not derived. Scala reads it from the classfile as it reads a Java annotation, so a marker, defaulted parameters and `KClass` parameters work. The front end reports each one as skipped; that is expected.

- Arguments must be named: `@Defaults(count = 5)`, not `@Defaults(5)`.
- `@RequiresOptIn` is enforced by kotlinc only. scalac applies the marker as an ordinary annotation and reports nothing.
- An explicit array of derived enum constants (`@Levels(levels = Array(Level.HIGH))`) fails with `not a constant`. A derived enum is a Scala `enum`, and scalac accepts only Java enums as annotation arguments. The default empty array works.

## Extension property

An extension property derives as an `extension` getter, and a `var` also as a setter. Three limits:

- A receiver written through a type alias is derived with the expanded type: `Atomic<T>`, an alias of `AtomicReference<T>`, gives an extension on `AtomicReference[T]`.
- A `@PublishedApi internal` extension property is not public API, so it is left out without a diagnostic.
- An extension property with context parameters (`context(l: Logger) var Box.counter: Int`) derives with the `using` clause after the receiver, as in `extension (b: Box) def counter(using l: Logger2): Int`. The getter reads as a property, `box.counter`, with the given in scope. The setter does not support assignment syntax: `box.counter = 7` fails with a type mismatch, because scalac pairs a getter and a setter for assignment only when the getter has no `using` clause (reproduced in plain Scala 3.9.0 and 3.3.6, outside Kettle), and the getter needs it. Call it explicitly as `box.counter_=(7)`. A contextual property without an extension receiver is still skipped with a diagnostic.

## Limits that follow from a JVM or Scala rule

| Limit | What happens |
|---|---|
| Default package | Only Scala code in the empty package can name the classes |
| A `protected` member of a Kotlin class | Pickled as Scala `protected`: a subclass calls and overrides it. The JVM also lets code in the same package reach a `protected` member, but Scala does not, so a non-subclass in that package cannot call it. A `protected` member of a Kotlin object is not derived |
| A final member of a Kotlin class | Pickled `final`: a Scala override is a compile error (`cannot override final member`), as in Kotlin |
| A Kotlin `Array<T>` | Takes a reference array: pass `Array[Integer](1, 2)`, not `Array(1, 2)` |
| An extension declared for both `Collection<T>` (or `Set<T>`) and `Iterable<T>` with one name, beside an overload that takes a collection (`plus(element)` and `plus(elements)` on a list, `plus(element)` and `minus(element)` on a set) | scalac reports `Ambiguous overload` on `list.plus(x)`, `set.plus(x)` and `set.minus(x)`, although the `Collection` or `Set` receiver is the more specific one. When the more specific receiver has two or more overloads of the name, scalac passes every applicable alternative to the next step instead of the narrowed ones, so the `Collection`/`Set` and `Iterable` extensions tie (reproduced in plain Scala 3.9.0 and a nightly, outside Kettle). Call `words.plusElement("c")`, or type the receiver as `Iterable[T]`: `(words: java.lang.Iterable[String]).plus("c")` |
| A top-level function named like a sibling package (`resource` in `arrow-fx-coroutines`) | The dotted path names the package. Call it through the file facade: ``arrow.fx.coroutines.`Resource$package`.resource(...)`` |
| Two Arrow jars that add top-level functions with the same name to one package: `arrow-core-high-arity` (`zipOrAccumulate`, 11 overloads) and `arrow-core-result4k` (`toEither`, 1) add to `arrow.core.raise`, which `arrow-core` also fills | Scala 3 keeps one `$package.tasty` definition per name across jars, so a consumer with such a pair on its classpath gets `Toplevel definition ... defined in` on the name. Within one module the definitions are merged; across jars they are not. 12 functions in total; the Arrow surface ratchet pins that count |
| A function type with more than 22 parameters, the continuation included (`partially22Effect` in `arrow-core`) | Typed `kotlin.jvm.functions.FunctionN[R]`, without the parameter types, so a Scala lambda cannot be passed |

## Not supported, by design

| Construct | Why |
|---|---|
| Compiler contracts (`contract { ... }`) | Source-only hint with no runtime trace |
| `@DslMarker` scope isolation | Scala has no implicit-receiver-scoped lambda |
| `expect` declarations, JS and Native facades | Only the compiled JVM `actual` is read |
| A `dotc` plugin reading `@Metadata` | The classpath is already fixed when a compiler plugin runs |
| A scala-cli plugin | No extension point; use `scala-cli export` |

## kotlin.concurrent.atomics

The `kotlin.concurrent.atomics` types (`AtomicInt`, `AtomicLong`, `AtomicReference`, `AtomicIntArray`, `AtomicLongArray`, `AtomicArray`) are aliases of the `java.util.concurrent.atomic` classes on the JVM, and kotlin-stdlib declares them as `expect` classes in common code. The alias is not derived, so the Kotlin name does not resolve from Scala, and the top-level functions over them (`incrementAndFetch`, `updateAndFetch`, `fetchAndIncrementAt`, ...) are skipped with a diagnostic. Use the `java.util.concurrent.atomic` classes directly from Scala.

## Not supported yet, could change

| Construct | State |
|---|---|
| Assignment syntax for a context-parameter extension property setter | Call `box.counter_=(7)` explicitly |
| An abstract Kotlin `var` implemented from Scala | Declare a plain `var` without `override`: Scala rejects `override` on whatever implements an abstract `var`. This holds for a `var` of a top-level class, of a non-generic interface and of a class nested in an object, and for a `UInt` or value class typed `var`, which is written as its underlying type (`var size: Int`). An abstract `var` of a generic interface (`var value: T`, [#618](https://github.com/halotukozak-com/kettle/issues/618)) cannot be implemented by a Scala class directly, because its getter carries a `@targetName` that a Scala `var` cannot match; extend a Kotlin class that implements the interface instead, see [Abstract `var` of a generic interface](#abstract-var-of-a-generic-interface) |
| Builder DSLs with a receiver lambda | `kotlinx.html`'s `body(null) { ... }` and `div("c") { ... }` work on a concrete and on a generic receiver (`T : Tag`, `C : TagConsumer<T>`); a bare receiver (`body { div { ... } }`) does not, see Trailing lambda |
| `.klib` input, KMP Android (`.aar`) target | Need a new front end or another packaging model |
