# Unsupported Constructs

What Kettle refuses to translate, why, and what it would take to lift each refusal. One row per diagnostic
category (`UnsupportedConstruct` in `kettle-model`). For the wider picture of what ships, see
[`features.md`](features.md); for how the pipeline works, see [`overview.md`](overview.md).

## How a refusal looks

A refusal is a located skip, never a crash and never silent. The declaration is left out of the derived
Scala 3 surface, the rest of the module still derives, and the build reports one line per refusal:

```
Kettle: function Box.of: <reason>
  [at Box.kt:3] [<category label>]
```

On the author-side compiler plugin this is a compiler `WARNING`; on the consumer-side path it lands in the
`mapperUnsupported` list of the derivation result. Both front ends feed the same mapper, so the categories
below apply to both.

The bracketed tail is the category's label; each section below shows the exact bracket for its construct.
The label names the kind of construct, not an open or closed item, so read the "Status today" column here
for where it stands.

Some refusals are narrower than their category name suggests (the unsupported shape is one corner of a
mostly supported feature). The tables say which.

## Reading the tables

- **Not supported versus not applicable.** A row is *not supported* when the construct exists and Kettle cannot
  handle it (a limitation, a gap we could close). It is *not applicable* when the construct cannot occur in
  real input at all, for example because kotlinc itself rejects it or the construct does not exist on a Kotlin
  line or Scala version. A not-applicable row is not a hole in support. The same vocabulary is used in
  [`COMPATIBILITY.md`](../COMPATIBILITY.md).

- **Status today**: *Refused* (the category fires for the whole construct) or *Partly refused* (most of the
  feature ships, the listed corner does not).
- **Could we?** *Yes* means the pieces exist or the fix is contained; *Maybe* means it needs a measured
  TASTy or bytecode shape that nobody has produced yet; *No* means a language or platform rule stands in the
  way. One honest sentence only; the argument is in the notes below each table.
- Statements marked **(inferred)** come from reading the code or from how the pieces fit, not from a
  measurement or a test that asserts them.

## Summary

The enum has 9 categories, all of them partly refused: a shape inside each one ships, and only the listed shapes are refused.

| Status today   | Count | Categories                                                                                                                                                                                  |
|----------------|-------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Partly refused | 9     | `REIFIED_TYPE_PARAMETER`, `NESTED_TYPE_REFERENCE`, `INNER_CLASS`, `VALUE_CLASS`, `DEFAULT_ARGUMENT`, `SEALED_HIERARCHY_NOT_EMITTABLE`, `MEMBER_NAME_COLLISION`, `CLASS_LEVEL_APPLIED_FBOUND`, `FBOUNDED_METHOD_TYPE_PARAMETER` |

Categories Kettle never reports are not kept in the registry: a construct that cannot occur in Kotlin
source, or that now ships, has no entry here.

## Why each construct is refused

One sentence per category. An entry that says *pending* is not done yet and is a candidate to lift; the others
are refused by design or because of a platform limit.

| Category | Label | Reason |
|----------|-------|--------|
| `NESTED_TYPE_REFERENCE` | nested-class type reference | A reference to a nested class that was itself refused, or whose name is not a plain identifier, cannot be written on the Scala side. |
| `INNER_CLASS` | inner class | An inner data class, or an inner class inside an object or companion, is rejected by kotlinc, so this is not applicable to real input; only hand-built input reaches this refusal. |
| `REIFIED_TYPE_PARAMETER` | reified type parameter | Reification is kotlinc inlining the source at each call site; the compiled method carries no type information and would fail at run time. |
| `VALUE_CLASS` | @JvmInline value class | A generic value class is refused where no bridge exists (constructor, supertype, var, abstract property, nullable or receiver, suspend, default in an abstract or value-class member, context); a non-public constructor is deliberate. |
| `DEFAULT_ARGUMENT` | default argument | Two synthesized overloads with one JVM-erased signature cannot coexist; a secondary constructor's omission that erases like the primary is dropped silently; a trailing or non-trailing default elsewhere ships. |
| `SEALED_HIERARCHY_NOT_EMITTABLE` | sealed hierarchy with an unemittable child | A sealed Scala type whose child was never emitted would claim exhaustiveness and fail at run time, so the hierarchy ships as an open type instead. |
| `MEMBER_NAME_COLLISION` | member name collision with a synthesized member | One Scala object or package cannot hold two members with the same name or erased signature, so the colliding member is skipped and its neighbors ship. |
| `CLASS_LEVEL_APPLIED_FBOUND` | class-level applied type-parameter bound | With several interface bounds kotlinc and Scala erase a type parameter to different bounds, so the host class would lack the expected descriptors; a fix is pending. |
| `FBOUNDED_METHOD_TYPE_PARAMETER` | f-bounded method type parameter | A class member with several bounds, one naming itself, erases differently in kotlinc and Scala and has no forwarder to reconcile them; a fix is pending. |

## 1. Signature and type-system limits

| Construct (`ENUM_NAME`)                                          | Kotlin that is refused                         | Status today                                       | Why                                                                                          | Could we? | Condition                                                                  |
|------------------------------------------------------------------|------------------------------------------------|----------------------------------------------------|----------------------------------------------------------------------------------------------|-----------|----------------------------------------------------------------------------|
| Reified type parameter (`REIFIED_TYPE_PARAMETER`)                | `inline fun <reified T> isA(x: Any?) = x is T` | Partly refused: a reified function whose body cannot be re-expressed over a `ClassTag`; the many shapes listed below derive | Reification is kotlinc inlining the source at each call site; the compiled fallback has no type info | Partly     | Call-site inlining cannot be reached from Scala; marker-free functions and the `using ClassTag` variants derive (see below) |

### Reified type parameter

Kotlin compiles a `reified` type parameter by inlining the function body at each call site. The method kotlinc
keeps for Java interop carries no type information, and a Scala caller cannot trigger call-site inlining, so
calling that method as compiled throws at run time (measured as an `InvocationTargetException`). That limit is
fixed; what Kettle can still do is derive a different method.

- A reified parameter the body never uses is derived as an ordinary generic function.
- When the body only needs the class (`is`, `as`, `as?`, `T::class.java` and calls forwarding to such code),
  Kettle derives a variant that takes `using ClassTag[T]` and rewrites the markers to read it. The rewrite covers
  bounded parameters, multi-file facades, `try`/`catch` bodies, marker-bearing anonymous classes and lambdas,
  default-valued parameters, and string concatenation; targets must be public on the classpath. A `suspend`
  function takes the variant too when every suspend call in its body is a tail call outside `try`, one or several
  in `if`/`when` branches (arrow-resilience's `retry`); the tag clause follows the `Continuation` clause. A tail call
  whose result kotlinc does not hand back unchanged (a `Unit`, `Nothing` or value-class result, an omitted default
  argument, an inline suspend callee) is not one. When Kettle
  derives from Kotlin source (plugin mode), a type check inside a lambda passed to a plain parameter of an inline
  function (`flatMap { it is B }`) counts as part of the body, because kotlinc inlines that lambda. So does a call
  that delegates to another inline reified function of the same module (arrow-core's `Either.catchOrThrow`, which
  calls `catch<T, _, _>(f, ::Right, ::Left)`): the callee body is checked by the same rules, with its reified
  parameters bound to the caller's. An object expression derives in plugin mode too (arrow-optics-reflect's
  `Reflection.instance`, a `Prism` whose `getOrModify` uses `as?`) when its supertypes are interfaces, its body
  uses only `is`, `!is`, `as`, `as?` and class literals of `T`, reaches only public or internal members outside
  itself, and the function returns the object, passes it on or calls its members without keeping it in a local. A
  non-suspend lambda that kotlinc compiles into a class of the function's own, because it is passed to a non-inline
  function or a `noinline` parameter or kept as a value (arrow-core's `EagerEffect.catch`), derives in plugin mode
  under the same rules, and may also delegate to an inline reified function as above. A lambda passed to a
  `crossinline` parameter or converted to a SAM interface, a suspend lambda (arrow-core's `Effect.catch`), a lambda
  nested in an inlined lambda, an object expression outside those rules (a superclass, `typeOf`,
  a nested lambda or object, a suspend member, a default value, a call to its own member), delegation to a reified
  function from another module, and delegation that passes `List<T>` or `T?` to a callee using it in anything but
  `typeOf` stay refused in plugin mode. A `when` in an inlined lambda or an object over three or more Int, String
  or enum constants derives in both modes; the rewrite replays the switch kotlinc compiles it to, including the
  ordinal switch through `$WhenMappings` for enum entries. Derived-jar mode reads the compiled bytes and refuses a function whose bytes the rewrite cannot replay,
  so it never declares a variant without a body. When plugin mode accepts a function whose bytes the rewrite
  then refuses, the post-compile pass swaps in a version of that file or class with no evidence-taking variant for
  any of its reified functions and prints which function was refused. Which of these follow from what the IR cannot show is described in this section. A cast to `T?` (`as T?`, `as? T?`) and an
  is-check against `T?` (`x is T?`, `x !is T?`, a `when` branch) derive; the nullable is-check answers true for null
  and `isInstance` otherwise, as kotlinc's own inlining does. A cast or class reference to a type that mentions `T` only
  as a type argument (`as? List<T>`, `as? Array<T>`, `Array<T>::class`) leaves no marker, because kotlinc uses the
  erased class; both modes treat such a function as an ordinary generic function.
- When the body of a static function asks for `typeOf<T>()` (directly, or `typeOf<T?>()`,
  `typeOf<List<T>>()`), Kettle derives a variant that takes `using KTypeOf[T]` from `kettle-runtime-reflect` in the
  place of the `ClassTag`; it erases to `kotlin.reflect.KType`. A consumer needs `kettle-runtime-reflect` on the
  classpath, and `-Yexplicit-nulls` to ask for a nullable `T`. A `typeOf` reached through another reified function
  of the same module derives too, also when the call passes `List<T>` or `T?`. A `typeOf` held by a suspend lambda
  or another class that the function instantiates (the routing helpers of arrow-raise-ktor-server) is also derived
  from a jar only: the class is cloned with the `KType` as an extra constructor argument. A suspend function takes the
  same variant, in both modes, when every suspend call passes its own continuation, returns its result directly and
  lies outside every `try` block.
- A function with a Kotlin context parameter takes the same variants: the context parameters stay a leading `using`
  clause and the `ClassTag` or `KTypeOf` evidence follows the own parameters in a trailing `using` clause
  (arrow-raise-ktor-server's `raise`).
- The whole function is still refused, on both front ends and before any other mapping, when it keeps a marker
  that a `ClassTag` cannot answer: `typeOf` in a member, member functions, a `vararg` parameter, a superclass generic in a
  type variable (Jackson's `TypeReference<T>`), a coroutine state machine that is not a plain suspend lambda, a
  `suspend` function that uses the result of a suspend call, a nullable is-check, and a singleton lambda
  reached by instantiation. These are deferred to a later `KType`-based design; they are not shown to be
  impossible.

Where a library also publishes a `KClass`-taking overload (Kotest does), that form stays usable. Pinned by
`ReifiedTypeParameterAcceptanceTest` and `UnsupportedFeatureSkipAcceptanceTest` in
`kettle-compiler-plugin`. Diagnostic: `[reified type parameter]`.

## 2. Type-parameter bounds

| Construct (`ENUM_NAME`)                                                | Kotlin that is refused                                              | Status today                                                     | Why                                                                                                   | Could we? | Condition                                                                 |
|------------------------------------------------------------------------|---------------------------------------------------------------------|------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------|-----------|---------------------------------------------------------------------------|
| Class-level applied bound (`CLASS_LEVEL_APPLIED_FBOUND`)               | `class Ranked<T> where T : Comparable<T>, T : java.io.Serializable`; `class Paired<A, B : Comparable<A>>` | Partly refused: several bounds, or a bound naming another type parameter; `class Sorter<T : Comparable<T>>` ships | No TASTy form has been measured for those two shapes; the self-referencing writer does not cover them | Maybe     | Measure real scalac output for each shape and extend the writer           |
| Method-level f-bounded parameter (`FBOUNDED_METHOD_TYPE_PARAMETER`)   | `fun <T> pick(a: T): T where T : Comparable<T>, T : java.io.Serializable` | Partly refused: only several bounds with one naming itself; a single self-referencing bound ships | kotlinc erases to the first bound, Scala's `erasedGlb` picks by lexicographic order, so the forwarder cannot match | Maybe     | A bridge that reconciles both erasure choices; changing dotc's erasure is not an option (inferred) |

### Class-level applied bound

The refusal fires when a class-level type parameter has an applied bound and either there are several bounds
or the bound names a different type parameter than its own (`remainingBounds.size > 1` or
`referencesOtherTypeParam`). A single bound that references only its own parameter (`Sorter`,
`Builder<T : Builder<T>>`) or no parameter ships and executes end to end. Why the rest stays refused: the self-referencing writer
addresses the class's own type parameter by symbol and prefix; several bounds hit the same erasure ambiguity
as the method-level case, and a sibling reference has no measured TASTy shape, by deliberate omission
rather than a known impossibility. Real hits in `http4k-core`: `RoutingHandler.Self` and
`TemplatedRoute.F`. A self-referencing bound on a *nested* class is also unmeasured (inferred to be
untested rather than refused). Pinned by `ClassLevelFBoundNarrowingTest` (`kettle-mapper`) and
`FBoundAcceptanceTest` (`kettle-compiler-plugin`). Diagnostic:
`[class-level applied type-parameter bound]`.

### Method-level f-bounded parameter

Only a method type parameter with several upper bounds, one of which references the parameter itself, is
refused. kotlinc erases a multi-bound method type parameter to its first bound; Scala's `erasedGlb` breaks the
tie lexicographically (`Comparable & Serializable` erases to `Serializable` in Scala and to `Comparable` in
Kotlin), so the forwarder descriptor Kettle would emit does not match kotlinc's real method. The code
deliberately does not try to bend `erasedGlb`. A single self-referencing bound (`fun <T : Comparable<T>> maxOf`)
and a sibling bound (`<V, U : V>`) ship. Separate from this refusal: reaching kotlin-stdlib's own
`sorted`/`maxOf` through its `@JvmMultifileClass` facades is blocked by an upstream scalac limitation on
inherited static members, tracked at scala/scala3#27176; Kettle does not work around it. Pinned by
`FBoundedMethodTypeParamNarrowingTest`. Diagnostic:
`[f-bounded method type parameter]`.

## 3. Class-shape limits

| Construct (`ENUM_NAME`)                         | Kotlin that is refused                                                              | Status today                                                                    | Why                                                                                      | Could we? | Condition                                                                     |
|-------------------------------------------------|-------------------------------------------------------------------------------------|---------------------------------------------------------------------------------|------------------------------------------------------------------------------------------|-----------|-------------------------------------------------------------------------------|
| Nested-class type reference (`NESTED_TYPE_REFERENCE`) | `fun mode(): Outer.Mode` where `Mode` was refused; a nested class with a backticked name | Partly refused: a reference to a refused nested type, a path segment that is not a plain identifier, or a nested class whose own name is not a plain identifier (refused with a diagnostic naming the class, never emitted under another name); `Outer.Inner` ships | A reference cannot be emitted when its target was never emitted, or when a path segment needs name encoding | No (non-identifier segment); the cascade shrinks with each refused nested type | Non-identifier segment: none found (measured); cascade: only for nested types that are still refused |
| Inner class (`INNER_CLASS`)                     | `inner data class Row(val v: Int)`; `object Registry { inner class Entry }` | Refused only for source kotlinc itself rejects (`inner` is not allowed in an `object`, a companion or on a `data class`); single-level (also of a generic outer) and multi-level chains ship | Not reachable from Kotlin source: kotlinc 2.0.21 reports `modifier 'inner' is not applicable inside 'standalone object'` / `'companion object'` and makes `inner` and `data` mutually incompatible. The refusal stays as a backstop for a hand-built declaration | No: nothing to lift | None needed; re-measure on newer kotlinc lines before retiring the entry |
| Sealed hierarchy with an unemittable child (`SEALED_HIERARCHY_NOT_EMITTABLE`) | `sealed interface Shape`, with a child whose supertype Kettle cannot represent | Partly refused: the hierarchy still ships, as an ordinary open type with no exhaustiveness | A `sealed` Scala type whose `@Child` points at a type Kettle did not emit would compile `match` as exhaustive and fail at run time | Maybe     | Shrinks as the causes close; the metadata versus `PermittedSubclasses` disagreement stays refused |

### Nested-class type reference

Two causes. (1) A dotted reference with a segment that is not a plain identifier (`Outer.` plus a backticked
name). The class itself is refused with a diagnostic and never emitted under another name: scalac flat-encodes
`Outer$Weird name` to `Outer$Weird$u0020name`, so no Scala-side reference reaches the real Kotlin class (measured
as `NoClassDefFoundError`; this half is a platform limit). (2) A cascade: when a nested type is refused for another
reason, any signature that mentions it is refused too, because the reference would point at nothing. Nested objects,
enums and classes at any depth, including inside an `object`, are hosted and ship. Ordinary dotted references
(`Either.Left`) resolve through an owner-qualified name and ship. Pinned by `NestedTypeReferenceRefusalAcceptanceTest`,
`TypeAliasMappingTest`, and `UnsupportedFeatureRegistryTest`. Diagnostic:
`[nested-class type reference]`.

### Inner class

Supported: a single-level `inner class`, including one inside a generic outer (the outer's type parameters
are promoted onto the inner class). The outer instance becomes a leading constructor parameter; this is
deliberately not Scala's path-dependent `outer.Inner` model, which would need a `SELECTtpt` node the pickler
has never written. Refused as a backstop: (1) an inner `data class`; (2) an inner class declared inside a companion or an
`object`. Neither occurs in real input, so both are not applicable rather than unsupported: kotlinc 2.0.21 rejects both (`inner` is not applicable inside a
standalone object or companion object, and `inner` and `data` are incompatible modifiers), so they are
unreachable source. They are refused only for a hand-built declaration. Measured on kotlinc 2.0.21 only; other
compiler lines were not tried. Multi-level chains (`A.B.C`) are hosted level by level in nested companions. Pinned by
`InnerClassMappingTest`. Diagnostic: `[inner class]`.

### Sealed hierarchy with an unemittable child

The refusal drops only the sealing: the class or interface is emitted as an ordinary open type and the
diagnostic says Scala exhaustiveness will not apply. Non-public children ship and keep the hierarchy sealed: a
non-public class, interface, `object`, `data object`, `enum class` or nested `sealed` type is emitted as a private
member of the sealed type's companion and listed as a child, and a client that matches only the visible children
gets scalac's own exhaustivity warning. Remaining triggers: the hierarchy declares no subclass in this module; a
child that cannot itself be mapped, including a hidden child with an unrepresentable supertype; or a disagreement
between the `@Metadata` sealed-subclass list and the class file's `PermittedSubclasses` attribute, in which case
Kettle refuses to pick a side. A sealed type with a missing child is strictly worse than an open type, which is why
this is a refusal and not a best effort. The refusal does not cascade to a sealed parent of the hierarchy. A
`sealed` class or interface declared inside another class is sealed when every child was emitted, whether the
children are nested in it (`CircuitBreaker.State.Closed`) or are its siblings in the same outer class
(`RaiseAccumulate.Value` with `Error` and `Ok`), including a sealed node that is itself a child of a sealed parent;
the order of the declarations in the source does not matter. It stays open when a child is non-public, does not
map, or lives in an unrelated class. Pinned by
`SealedRefusalTest` and `PermittedSubclassesDisagreementTest` in `kettle-consumer`, and
`PermittedSubclassesPrecedenceTest` and `HostedSealedMappingTest` in `kettle-mapper`.
Diagnostic: `[sealed hierarchy with an unemittable child]`.

## 4. Value classes and suspend compounding

Each feature below ships on its own; the refusals are for combinations or corners that nobody has measured
end to end. See the value-class rows of [`features.md`](features.md) for the large supported
surface and for shapes that are *unmeasured* but not refused.

| Construct (`ENUM_NAME`)                                          | Kotlin that is refused                                                                    | Status today                                                                   | Why                                                                                               | Could we? | Condition                                                                 |
|------------------------------------------------------------------|-------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------|-----------|---------------------------------------------------------------------------|
| `@JvmInline value class` (`VALUE_CLASS`)                         | `class Holder(val b: Box<String>)` for `value class Box<T>(val v: T)`; `value class Hidden private constructor(val v: Int)` | Partly refused: specific shapes (see note); non-generic value classes, generic ones in direct parameter, return, receiver and read-only property positions of plain functions, and `internal` constructors ship | A generic value class in a position with no bridge is not yet mapped; a `private` constructor is a deliberate access decision | Maybe     | Bridge the remaining positions; the private constructor stays by design |

### `@JvmInline value class`

The category covers the refusals below; everything else about value classes (non-generic classes at direct,
generic, nullable and nested positions, unsigned types, `kotlin.Result`, functions mixing a value class with a
defaulted parameter or a bare type-parameter return, generic value classes constructed and used as type
arguments) ships. Every non-generic, non-null value class
keeps its own Scala type at a direct parameter, receiver or return position of a plain function, including one
with defaulted parameters, whose default-argument overloads take the value class too. A `suspend` function
with defaulted parameters keeps it at its parameter and receiver positions as well, unless it returns a value
class. A defaulted non-suspend member of a value class keeps a value-class parameter or return too. A `vararg`
of one stays the array wrapper, and other `suspend`, abstract non-generic and `kotlin.Result` shapes stay erased, as does a
defaulted `suspend` member of a value class. The
unsigned types are not constructible from Scala (`UInt(5)` is rejected); a consumer obtains one from
`kotlin.text.toUInt("5")()`, and a property such as `UInt.MAX_VALUE` stays an erased `Int`. A generic value class (`Box<T>`, also `Box<Box<String>>` and a bounded `Box<T : CharSequence>`)
in a direct parameter, return or receiver position of a non-suspend, non-abstract function
(defaulted and `vararg` parameters are allowed outside a value class, as in `nonEmptyListOf(head, vararg tail)`), and as
a read-only property type, keeps its `Box[...]` view in Scala; kotlinc compiles the
position to the erased underlying type under a mangled name, and the runtime backing unboxes and boxes around
the real call, resolving the real method by its mangled name and erased shape. The same holds for a member
declared inside a generic value class (`NonEmptyList.map`, `plus`, `zip`, or a member returning a different
generic value class), including same-named overloads, which are told apart by the erased shape of the real method.
A nullable generic value class (`Box<String>?`) over a primitive or nullable underlying type stays boxed in
kotlinc, so it needs no bridge and ships as the plain `Box[...]` type. Over a non-null reference underlying
(`Nel<T>?` over `List<T>`) kotlinc erases a return position to the nullable underlying type, and the bridge passes
`null` through and boxes only a non-null result.

1. A value class that declares its own type parameter (`Box<T>`) in a position that has no bridge, except
   `kotlin.Result`: a constructor parameter, a supertype, a `var` or abstract or overriding property, a
   `suspend` function, an abstract function with a receiver, context parameter, `vararg` or defaulted parameter, a
   member of a value class with a defaulted or `vararg` parameter (a nullable generic value class in
   those shapes included), a nullable generic value class in an abstract function or in a member of a value class,
   a nullable generic value class over a reference underlying type in a parameter or receiver position, and a
   function with a context parameter. An abstract method that takes or returns a non-null generic value class
   (`fun accumulateAll(items: Nel<Item>)` in an interface, as arrow-core's `Accumulate.accumulateAll`) ships with
   its boxed signature, although kotlinc declares it under a mangled name over the erased type. The derived
   interface gets a typed default method that calls the mangled one, so a Scala caller reaches a Kotlin implementor,
   and the mangled method becomes a default that boxes its arguments and calls the typed one, so a Kotlin caller
   reaches a Scala implementor. Both are measured by `abstract-generic-vc-interface-member`. Construction, member
   access and use as a type argument ship. SQLDelight's `QueryResult.Value<T>` and `QueryResult.Unit` are no longer
   refused; `Value` is still not constructible from Scala, because a value class nested in a companion gets no `apply`.
2. A `vararg` parameter whose element type erases to a value class. kotlinc itself rejects such source
   (`Prohibited vararg parameter type`, pinned by `ValueClassVarargKotlincRejectionTest`), so this case is not
   applicable to real input and the refusal is only a guard for input that did not come from kotlinc.
3. A value class whose primary constructor is `private`: the class derives but gets no `apply`.
   This is by design, since the real `constructor-impl` is private and not callable (`IllegalAccessException`).
   An `internal` constructor ships as a companion `private[<package>] def apply`: Scala has no module-level
   visibility, so the package is the nearest boundary. A Scala caller in the declaring package or a sub-package
   can construct the value class, one in an unrelated package is rejected by scalac; a caller in another package
   of the same Kotlin module is also rejected, where Kotlin would allow it. A value class in the root package has
   no package to qualify with and stays refused.

Pinned by `Scala3TypeMappingTest` ("a value class declaring its own type parameter stays refused") and
`ValueClassMappingTest` ("a generic value class constructor parameter stays refused", the bridged parameter,
return, receiver and nullable parameter, return, receiver and property cases, and "an internal-constructor value class gets a package-qualified
companion apply and no refusal", "a private-constructor value class gets no companion apply and a located
construction-refuse diagnostic"); the bridged positions, the bridged members of a generic value class (`generic-vc-member-return`,
`generic-vc-member-param`, `generic-vc-member-cross-class`), a vararg function returning a generic value class
(`generic-vc-vararg-return`), a defaulted parameter beside a generic value class (`generic-vc-default-parameter`), a nullable return over a reference underlying (`generic-vc-nullable-reference-return`),
an override returning one (`generic-vc-override-return`), the combined `distinct`, `flatMap`, set conversion and
nullable conversion of a non-empty list and set pair (`generic-vc-collection-smoke`) and the `internal` constructor run end to end in plugin fixtures and their
derived-jar twins. Diagnostic: `[@JvmInline value class]`.

### Value class member

A member of a value class compiles to a static method (or a name-mangled one), and Kettle patches an
instance-dispatchable bridge onto the class for it. Members with an extension receiver, a context parameter, a
`suspend` modifier, a defaulted parameter, a `vararg` or a direct `kotlin.Result` ship, including the
compounds of `suspend` with a defaulted parameter and of `suspend` with a direct `kotlin.Result`.
`kotlin.time.Duration`'s arithmetic and `compareTo` bridge and
execute, taking and returning a real `Duration` (`ValueClassMemberBridgeAcceptanceTest`). No member of a value class is refused, and the registry has
no entry for them.

## 5. Default arguments

| Construct (`ENUM_NAME`)           | Kotlin that is refused                                                                  | Status today                                                                    | Why                                                                                          | Could we? | Condition                                                                  |
|-----------------------------------|-----------------------------------------------------------------------------------------|---------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------|-----------|----------------------------------------------------------------------------|
| Default argument (`DEFAULT_ARGUMENT`) | `fun clash(a: Int, b: Int = 1, c: Int, d: Int = 2)` | Partly refused: an overload whose JVM erasure collides with another synthesized or Scala-distinct overload; trailing and non-trailing defaults ship, and a declared overload with the same Scala call shape wins silently | Two methods with one JVM signature cannot coexist                                           | No        | The synthesized-versus-synthesized case is a JVM limit                     |

### Default argument

Defaults ship for functions, methods and primary constructors, including any omittable subset of non-trailing
defaults. One refusal is raised: the synthesized overload for an omitted subset would have the same JVM
erasure as another overload of that name (in `clash`, dropping `d` and dropping `b` both give `(III)`); that
one overload is skipped and the caller must pass the parameter. A declared overload always wins over a
synthesized one, and when that declared overload has the same Scala parameter types (type parameters
compared by position) it is the very call Kotlin resolves the omitted-parameter call to, so the synthesized
overload is dropped without a diagnostic (`race(fa, fb)` next to `race(ctx = default, fa, fb)`). The refusal
remains for two synthesized overloads with one erasure and for a declared overload with different Scala
parameter types. A `Duration` overload beside a `Long` overload keeps both when the `Duration` parameter is itself
the defaulted one and the `Long` overload has no default (`runIt(timeout: Duration = 10.seconds, block)` beside
`runIt(timeoutMillis: Long, block)`). When both overloads default the same parameter, Kotlin rejects the call that
omits it as ambiguous, so only one of the two identical reduced overloads is derived (the first declared) and the
other is refused as above; both stay callable with the parameter supplied. A Kotlin secondary constructor with a
defaulted parameter is not a refusal when its omission erases like the primary constructor
(`class Folded(val a: Int) { constructor(a: Int, b: Int = 0) : this(a + b) }`): Kotlin resolves `Folded(1)` to the
primary constructor, so the synthesized omission is dropped silently, as for functions
(`ctordefault-secondary-omission-primary-wins`). A declared overload with different Scala parameter types still
refuses. Secondary constructors without defaults are ignored silently.

Not refusals but also not supported, and not reported: a class-member extension function with defaults gets
no reduced-arity overload; a signature with more candidate overloads than the mapper's budget falls back to
the trailing-plus-single-drop set. The mapper gives interface and abstract members, and top-level extension functions,
their overloads (`DefaultArgumentMappingTest`). Real hits: koin-core, MockK `internalVerify`, Ktor, Kotest.
Pinned by `DefaultArgumentMappingTest` and `ConstructorDefaultMappingTest` in `kettle-mapper`.
Diagnostic: `[default argument]`.

## 6. Names and packages

| Construct (`ENUM_NAME`)                           | Kotlin that is refused                                                              | Status today                                                                     | Why                                                                                                | Could we? | Condition                                                                   |
|---------------------------------------------------|-------------------------------------------------------------------------------------|----------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------|-----------|-----------------------------------------------------------------------------|
| Member name collision (`MEMBER_NAME_COLLISION`)   | see note                                                                            | Partly refused: the colliding member is skipped, its neighbors ship              | One Scala object or package cannot hold two members with one erased signature                      | Maybe     | Case by case; a better placement scheme per collision kind                  |

### Default package

A `.kt` file with no `package` line is derived, not refused. The pickler writes the empty package as scalac does
(`<empty>`) and type references to its classes use the empty-package case of the type model. Reach is limited by a
Scala language rule: only Scala code that is itself in the empty package can name these classes. A consumer in a named
package fails with scalac's own error (pinned by the named-package-consumer plugin fixtures); a consumer in
the empty package constructs the classes, calls members and top-level functions through the facade, and extends
hierarchies (pinned by the empty-package plugin fixtures).

### Member name collision

Several unrelated situations share this category; in each, the colliding member is skipped and reported while
the rest of the declaration ships.

- Top-level declarations merged from several files of one package (Kettle merges the file facades into one
  Scala package object): a property declared in two files; a zero-argument function sharing a property's name
  (`val size` in one file, `fun size()` in another); two functions with the same erased signature
  (`CrossFileToplevelMergeTest`).
- A top-level function named like a class that has a companion is re-homed as the companion's `apply`;
  this is refused when the function is an extension, `suspend`, or has context parameters, or when the
  re-homed `apply` would duplicate an existing one (`CompanionFactoryRelocationTest`).
- Two operator functions that alias to the same Scala name on one owner, such as `get(Int)` and `invoke(Int)`
  both aliasing to `apply(Int)` (`OperatorAliasMappingTest`).
- A synthesized companion member (`apply`, `copy` and similar for data and value classes) colliding with one
  the companion already declares (`DataClassMappingTest`, `ValueClassMappingTest`).
- An extension function whose receiver name equals one of its own parameter names, or context parameter
  names that collide with the receiver or each other.
- A function taking a `@JvmInline` value class (`kotlin.time.Duration`) beside an overload of the same name taking
  its underlying type (`Long`), such as `metered(Long)` and `metered(Duration)`. Kotlin tells them apart by
  mangling the value-class host, but both reach Scala with one signature. The `Long` overload is kept, the
  value-class overload is skipped together with its default-argument overloads, and one warning names the
  function (`ValueClassOverloadCollisionTest`). This holds where the value-class parameter cannot keep its own
  type: a `suspend` function without defaulted parameters (kotlinx-coroutines' `delay(Long)` beside
  `delay(Duration)`), a defaulted `suspend` function returning a value class, or an abstract member. A plain
  function takes the real value class (any non-generic, non-null `@JvmInline` value class, `kotlin.time.Duration`
  and the unsigned types included) at its direct parameter, receiver and return positions, also when it has
  defaulted parameters (Arrow's `fixedRate(Long, ...)` beside `fixedRate(Duration, ...)`), and so does a
  defaulted `suspend` function at its parameter and receiver positions. The two overloads then stay distinct and
  both are kept together with their default-argument overloads.
- A top-level, extension or member function renamed with `@JvmName` whose function-typed parameters differ from
  another overload of the same name only in their result type, such as kotlinx-coroutines'
  `debounce((T) -> Long)` beside `@JvmName("debounceDuration") debounce((T) -> Duration)`. Kotlin keeps them
  apart by their real JVM names, but Scala would see two overloads that an untyped lambda
  (`flow.debounce(_ => 5L)`) cannot choose between. The unrenamed overload keeps its name, the renamed one is
  skipped under it with one warning and stays reachable under its real JVM name (`debounceDuration`)
  (`JvmNameAlternateMemberTest`).

A `@JvmName`-renamed top-level, extension, class, object or companion member function that erases like another
overload but differs from it in the receiver or in a parameter type (Arrow's `curried` beside `curriedEffect`,
`flattenOrAccumulate` beside `flattenNelOrAccumulate`, the `bindAll` members of its `Raise` classes and
`Companion.zipOrAccumulate`) is not refused. Both overloads keep the Kotlin name, and the renamed one carries
`@targetName` with its real JVM name, so Scala sees two ordinary overloads and each call reaches its own body
(fixtures `jvmname-renamed-overload-target-name`, `jvmname-renamed-suspend-function-overload`,
`jvmname-renamed-class-member-target-name` and `jvmname-renamed-companion-member-target-name`, each also with a
`-jar` twin). The real
JVM name is then no longer a Scala member of its own, so Scala code calls the renamed overload by its Kotlin name,
and the renamed overload's operator alias is not emitted. Kotlin rejects `@JvmName` on an open, abstract or
overriding member, so a renamed member is never one that must repeat an inherited `@targetName`; such a member
cannot reach this route. Its default-argument overloads are kept unless one erases like another declared
overload, which is refused as an omitted default parameter.

Diagnostic: `[member name collision with a synthesized member]`.

## 7. Pinned limits

Behaviours that are covered by an ordinary test or fixture so that a change of behaviour is noticed, and that are
not part of the supported surface. Each row says what a user sees. Where a limit follows from a JVM or Scala rule it
cannot be lifted; the others describe what the derived surface does not do today.

### Limits that follow from a JVM or Scala rule

| Limit | What happens | Why |
|-------|--------------|-----|
| Same-JVM-type data class `copy` | The leading-field `copy` overload is not offered when two fields share a JVM type | Two overloads with one erasure cannot coexist without a rename |
| Secondary constructor whose reduced erasure equals the primary constructor | The reduced-arity constructor is not derived, and no diagnostic is reported | Kotlin resolves the call to the primary constructor, and one JVM constructor signature cannot be declared twice |
| Secondary constructor without defaults | Not derived and not reported; call the primary constructor or add a factory | Kettle exposes one constructor per class |
| Extension function named like its class | Stays a package-level function instead of becoming the companion's `apply` | An extension factory cannot be re-homed without changing its receiver shape |
| Nested class whose own name is not a Scala identifier | Refused with a diagnostic naming the class, in a signature and as a declaration | scalac flat-encodes the name, so no Scala reference reaches the Kotlin class |
| A Scala class overriding a member whose signature names a Kotlin `object` | Callable from Scala. Kotlin code that calls the member on that Scala subclass through the original descriptor throws `AbstractMethodError`, and an object the member returns is the Scala singleton, not the Kotlin instance, so identity against the Kotlin instance is not preserved | The Scala override is compiled against the object's Scala-side type, which has a different JVM descriptor than the Kotlin member |
| Overloads that differ only by `vararg` element types sharing a simple name | Both overloads keep their array descriptors and a diagnostic is reported | The disambiguated names would collide, so the pass declines instead of emitting an ambiguous pair |
| A primitive Scala array passed as a Kotlin `Array<T>` | `firstOf(Array(1, 2))` does not compile (`Required: Int & AnyRef`); pass `Array[Integer](1, 2)` instead | A Kotlin `Array<T>` always holds references and takes `Object[]`, while a Scala `Array[Int]` is an `int[]` |
| Direct comparison of two unsigned values in Scala | The Scala comparison is signed; use the Kotlin-side operators | A Scala `<` on `UInt` cannot be made unsigned-aware |
| Multi-bound type parameters that name themselves | Refused (see the f-bound sections above) | Tracked at scala/scala3#27176; no workaround is built |

### Constructs that are not derived today

| Limit | What happens |
|-------|--------------|
| Reified markers that a `ClassTag` cannot answer (`typeOf`, delegation to a marker-bearing callee, a `vararg` parameter, members of an enum body entry or of a nested object) | The function is refused with a located, categorised warning; koin-core's five remaining reified registrations behave this way |
| A value class declaring its own type parameter | Refused at the reference level and in the positions listed under `@JvmInline value class` above (abstract receiver or nullable position, constructor parameter, `var`, suspend, defaulted parameter of an abstract or value-class member, context parameter); bridged in plain and abstract direct parameter and return positions, plain receiver and read-only property positions, and representable as a type argument |
| Default omission beyond the supported subsets | Omitting a leading and a trailing default at once through a companion `apply`, a defaulted argument of a nested-class constructor, and class-member extension functions get no reduced-arity overload |
| kotlinx-html reduced forms | The block form works; `div(null)` is ambiguous, and `body(null) { ... }` needs a genuinely curried method |
| Interface order of an intersection bound | A Scala-side construction whose interface order differs from the compiler's choice fails to link |
| Class nested in a companion | `QueryResult.Value[T]` is a nameable type but has no companion `apply` to construct it from Scala |
| Multi-file facades on the IR path | The IR path emits one `$package` object per source file where the metadata path emits one per package |

## Not supported, by design

"Not supported" here means the construct exists and Kettle does not handle it. Cases that do not exist on a given
Kotlin line or Scala version are "not applicable" instead; see [`COMPATIBILITY.md`](../COMPATIBILITY.md).

| Construct | Why |
|---|---|
| Compiler contracts (`contract { ... }`) | source-only hint, zero runtime trace |
| `@DslMarker` scope isolation | no implicit-receiver-scoped lambda in Scala |
| `expect` declarations, JS/Native-aware facades | only the compiled JVM `actual` is ever read |
| `@JvmStatic`/`@JvmName`-aware javac interop semantics | the real-bytecode *effect* (renamed JVM name, static dispatch) already derives via ordinary mechanisms; only the javac-facing *reason* for the annotation (JavaBean naming, Java overload rules) is out of scope |
| Byte-for-bit `lazy val` reconstruction | a forwarding getter is functionally equivalent |
| Unnamed context receivers | removed upstream, replaced by named context parameters (not applicable on the pinned line) |
| Unsigned-arithmetic semantics (overflow/compare/div) | raw round-trip value only |
| A consumer-side `dotc` plugin reading `@Metadata` | architecturally impossible — classpath is already fixed |
| scala-cli-native in-process integration | no extension point; use `scala-cli export` instead |
| Scala 2 → TASTy generation | not started — Kotlin paths ship first |

## Not supported yet, could change

| Construct | Why not (yet) |
|---|---|
| F-bounds: all-interface round trip, method level | real JVM erasure divergence between Kotlin and Scala |
| Value class as a top-level/object property, nested-class member, or interface member | an interface's own abstract property getter is confirmed broken (real accessor is name-mangled, no forwarder reaches it); the other positions are unmeasured |
| Default args on abstract/interface members | only concrete-member defaults ship |
| Default-argument omission limits | `copy()` supports only trailing + one non-final drop; non-suffix subsets of the trailing run (except a defaulted function-typed last parameter, kept after each positional prefix) and over-budget signatures fall back to trailing + single-drop; erasure-colliding subsets are skipped with a diagnostic |
| `PermittedSubclasses` attribute | captured but not consumed |
| Nested plain-class `val` accessor naming | emits a frozen but non-matching accessor name |
| Inner class of a generic outer, consumer path | falls back to Java interop |
| `class X : Interface<Concrete>` as a mixin parent | latent pickler gap |
| Function-literal-with-receiver DSL *ergonomics* | functional use ships; no matching Scala syntax |
| `kotlin-reflect` rich surface (`.call`, `.members`) | ⚠️ needs the consumer's own `kotlin-reflect` jar |
| Metals/BSP-visible symbols (sbt/Mill) | unverified risk, needs its own spike |
| A true scala-cli-native wrapper | the shadow-repo approach measured as a no-go |
| sbt 2.x | incompatible plugin cross-suffix |
| `kettle-sbt-plugin` on Maven Central | published to a local test repo only today |
| `.klib` as an input | needs a new front-end |
| KMP Android (`.aar`) target | different packaging/desugaring model |

## Known rough edges

- **Arrow's `Result`-returning `Raise`-DSL members now work, with one named residual.** `result`/`toResult`
  (both overloads) and `bind` (context-parameter and class-member forms) all execute on a real JVM through
  the direct box bridge. `flatMap` is runtime-backed and co-located into one package object
  (`EitherKt$package$`) now that Arrow's `Either.kt` and `Result.kt` toplevel `flatMap` extensions in
  Kotlin package `arrow.core` no longer collide — no fixture yet exercises a real Scala call through the
  merged facade for `ResultKt.flatMap` specifically. `MemoizedDeepRecursiveFunction`, `Comparison.sort`
  (including its bounded-vararg overload), `Either`/`Option`/`Ior`, everyday usage, and the `Raise`-DSL's
  own `Nothing`-typed package-facade members (`getValue`, the context-parameter `raise`) all work. A
  `Nothing`-typed CLASS or INTERFACE member (including Arrow's `Raise.raise` interface member itself) still
  has no forwarder.
- **A Scala-constructed `Option`/`Either` value passed INTO real Kotlin code that does `is None`/`is Left`
  (a hard JVM `instanceof`, not `equals`) does not match.** The real class is both `final` and
  privately-constructed, so there is no forwarder-based fix available on this direction; only the reverse
  direction (a real Kotlin function returning a singleton case, matched from Scala) is proven to work.
- **For-comprehension over a Kettle-emitted `Either`/`Option` via a bare unqualified extension-name import**
  (`import arrow.core.flatMap`) hits a cross-file same-name-extension ambiguity (real Arrow declares
  `flatMap`/`map` as top-level extensions across multiple files) on the `3.3.9` floor leg — not because the
  underlying `.map`/`.flatMap` members are unrepresentable (calling them as genuine instance members, e.g.
  `Either.mapLeft`, works fine), only the bare-extension-import form is affected.
- **`http4k-format-jackson`'s non-inline JSON path.** Fixed — a Kotlin companion referenced by its own name
  (`Body.Companion`, `WsMessage.Companion`) now resolves in both type and value position.
- **A stale local derived-jar cache can hide an already-landed fix.** Clear `~/.kettle/consumer-cache` if a
  fix doesn't seem to show up.

## Related, not refused

Some limits never produce one of these diagnostics. They are in the
[Not supported, by design](#not-supported-by-design) and [Not supported yet](#not-supported-yet-could-change) tables
and the [known rough edges](#known-rough-edges) above (for example a `Nothing`-typed class member and an extension property with context parameters, which the
metadata front end skips with its own diagnostic).
