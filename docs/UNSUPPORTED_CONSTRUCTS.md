# Unsupported Constructs

What Kettle refuses to translate, why, and what it would take to lift each refusal. One row per diagnostic
category (`UnsupportedConstruct` in `kettle-model`). For the wider picture of what ships, see
[`FEATURE_PARITY.md`](FEATURE_PARITY.md); for how the pipeline works, see [`ARCHITECTURE.md`](ARCHITECTURE.md).

## How a refusal looks

A refusal is a located skip, never a crash and never silent. The declaration is left out of the derived
Scala 3 surface, the rest of the module still derives, and the build reports one line per refusal:

```
Kettle: function Suspend.greetDefault: is a suspend function AND has a default-valued parameter; ...
  [at Suspend.kt:3] [suspend function with a default-valued parameter; tracked as SUSPEND-02]
```

On the author-side compiler plugin this is a compiler `WARNING`; on the consumer-side path it lands in the
`mapperUnsupported` list of the derivation result. Both front ends feed the same mapper, so the categories
below apply to both.

Two things to know when reading the bracketed tail:

- The first bracket holds the category's label; each section below shows the exact bracket for its construct.
- `tracked as` is a historical label. Several of them name an early requirement that has since shipped
  (for example `SUSPEND-02`, `INNER-01`, `FIDELITY-01`), so it does **not** mean the gap is open under that
  name. Read the "Status today" column here instead.

Some refusals are narrower than their category name suggests (the unsupported shape is one corner of a
mostly supported feature) and a few categories are never raised any more. The tables say which.

## Reading the tables

- **Status today**: *Refused* (the category fires for the whole construct), *Partly refused* (most of the
  feature ships, the listed corner does not), or *Not raised* (the category still exists but nothing
  produces it).
- **Could we?** *Yes* means the pieces exist or the fix is contained; *Maybe* means it needs a measured
  TASTY or bytecode shape that nobody has produced yet; *No* means a language or platform rule stands in the
  way. One honest sentence only; the argument is in the notes below each table.
- Statements marked **(inferred)** come from reading the code or from how the pieces fit, not from a
  measurement or a test that asserts them.

## Summary

The enum has 21 categories.

| Status today   | Count | Categories                                                                                                                                                                                  |
|----------------|-------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Refused        | 6     | `REIFIED_TYPE_PARAMETER`, `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING`, `SUSPEND_VALUE_CLASS_COMPOUNDING`, `VALUE_CLASS_MEMBER_BRIDGE`, `UNNAMED_PACKAGE`, `NON_IDENTIFIER_NAME`                |
| Partly refused | 12    | `APPLIED_GENERIC_TYPE`, `NESTED_CLASS`, `NESTED_TYPE_REFERENCE`, `INNER_CLASS`, `VALUE_CLASS`, `DEFAULT_ARGUMENT`, `TYPE_ALIAS`, `SEALED_HIERARCHY_NOT_EMITTABLE`, `MEMBER_NAME_COLLISION`, `CLASS_LEVEL_APPLIED_FBOUND`, `FBOUNDED_METHOD_TYPE_PARAMETER`, `OTHER` |
| Not raised     | 3     | `HIGHER_KINDED_TYPE`, `CONTEXT_RECEIVER_OR_RAISE`, `ENCLOSING_CLASS_TYPE_PARAM_BOUND`                                                                                                      |

## 1. Signature and type-system limits

| Construct (`ENUM_NAME`)                                          | Kotlin that is refused                         | Status today                                       | Why                                                                                          | Could we? | Condition                                                                  |
|------------------------------------------------------------------|------------------------------------------------|----------------------------------------------------|----------------------------------------------------------------------------------------------|-----------|----------------------------------------------------------------------------|
| Applied generic type (`APPLIED_GENERIC_TYPE`)                    | `fun size(a: Array<*>): Int`                   | Partly refused: only a `kotlin.Array` without one type argument; `Box<String>` ships | A star-projected array arrives with no element type, and `scala.Array` needs one             | Maybe     | A sound Scala spelling for `Array<*>` plus its measured TASTY shape        |
| Higher-kinded type (`HIGHER_KINDED_TYPE`)                        | not expressible in Kotlin source               | Not raised from real Kotlin (guard only)           | Kotlin forbids type arguments on a type parameter, so there is no `F<A>` to translate        | No        | Kotlin would have to gain higher-kinded types                              |
| Reified type parameter (`REIFIED_TYPE_PARAMETER`)                | `inline fun <reified T> isA(x: Any?) = x is T` | Refused                                            | Reification is kotlinc inlining the source at each call site; the compiled fallback has no type info | No        | Not for the general case; a hand-written Scala replacement per function (inferred) |
| Type alias (`TYPE_ALIAS`)                                        | `typealias Handler<T> = (T) -> Unit`           | Partly refused: generic aliases (except to a platform class) and aliases to an unrepresentable type; plain aliases ship | The mapper gate predates the generic-alias writer and was never widened                      | Yes       | Lift the gate for Kotlin-compiled targets and prove it with a consumer compile (inferred) |
| Context/Raise construct (`CONTEXT_RECEIVER_OR_RAISE`)            | none; `context(log: Logger) fun f()` ships     | Not raised                                         | Context parameters became a `using` clause; no front end skips a parameter kind any more     | Yes       | Already supported                                                          |

### Applied generic type

Ordinary applied types such as `Box<String>` map to a Scala applied type and are not refused. The one place
the category still fires is `Scala3TypeMapping.unrepresentableInfo`, for a `kotlin.Array` whose type-argument
count is not exactly one. Both front ends substitute a star projection only for non-`kotlin.*` targets, so
`Array<*>` loses its star and reaches the mapper argument-less (inferred as the path to this refusal; a real
sweep of `kotest-assertions-core` reports one entry as "`kotlin.Array` with no type argument"). No mapper test
asserts this specific refusal; `UnsupportedFeatureTest` in `kettle-model` only builds the diagnostic by hand.
Diagnostic: `[applied generic type; tracked as v1 representability limit]`.

### Higher-kinded type

The guard fires for a reference to a type parameter that carries type arguments (`F<A>` with `F` a type
parameter). Kotlin does not allow that, so compiled Kotlin cannot produce it (inferred from the language
rules); only a hand-built declaration reaches the guard, which is how
`UnsupportedFeatureRegistryTest` ("a higher-kinded parameter type is refused as HIGHER_KINDED_TYPE")
exercises it. Scala 3 has higher-kinded types, so the target side is not the obstacle; there is simply no
Kotlin construct to translate. Arrow's old `Kind<F, A>` emulation is an ordinary generic interface and is
unaffected. Diagnostic: `[higher-kinded type; tracked as v1 representability limit]`.

### Reified type parameter

The whole function is refused, on both front ends, before any other mapping. The compiled method kotlinc
keeps for Java interop carries no type information, and a Scala caller cannot trigger kotlinc's inlining, so
exposing it would hand callers a method that throws at run time (measured as an `InvocationTargetException`).
It is the single most frequent refusal on reified-heavy libraries (Ktor, Kotest, MockK, Koin). Where a library also
publishes a `KClass`-taking overload (Kotest does), that form stays usable. Pinned by
`ReifiedTypeParameterAcceptanceTest` and `UnsupportedFeatureSkipAcceptanceTest` in
`kettle-compiler-plugin`. Diagnostic: `[reified type parameter; tracked as FUTURE-01]`.

### Type alias

A monomorphic top-level alias ships as a Scala 3 `type`. Refused: (1) a generic alias, unless its target
expands to a Java or metadata-less platform class declared in the same jar (the multiplatform
`actual typealias` case, which ships); (2) an alias whose target is itself unrepresentable, in which case the
target's own reason is reported. The diagnostic text says the type-lambda TASTY shape is "unmeasured", which
is out of date: the emitter does write `LAMBDAtpt` generic aliases and a real Scala 3 compile accepts them
(`GenericTypeAliasShapeAcceptanceTest`). What remains is only the mapper gate, so lifting it looks
contained (inferred). Real hits: three aliases in Ktor, `RaiseHandler` in `arrow-fx-coroutines`. A refused
alias disappears from the Scala surface, but declarations that use it still map through its expansion.
Pinned by `TypeAliasMappingTest` and `PlatformTypeAliasMappingTest` in `kettle-mapper`.
Diagnostic: `[type alias; tracked as v1 representability limit]`.

### Context/Raise construct

Not raised. Kotlin context parameters (`context(name: Type)`) become a leading Scala `using` clause, and
Arrow's `Raise` DSL is callable from Scala. The category survives only because the mapper still refuses a
function whose `skippedParameterKinds` is non-empty, and neither the IR extractor nor the metadata extractor
fills that list; only a hand-built declaration reaches it (`UnsupportedFeatureRegistryTest`). A context
parameter whose name is not a plain identifier is refused under `NON_IDENTIFIER_NAME`, not here.
Diagnostic: `[unrepresentable context/Raise construct; tracked as FUTURE-02]`.

## 2. Type-parameter bounds

| Construct (`ENUM_NAME`)                                                | Kotlin that is refused                                              | Status today                                                     | Why                                                                                                   | Could we? | Condition                                                                 |
|------------------------------------------------------------------------|---------------------------------------------------------------------|------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------|-----------|---------------------------------------------------------------------------|
| Class-level applied bound (`CLASS_LEVEL_APPLIED_FBOUND`)               | `class Ranked<T> where T : Comparable<T>, T : java.io.Serializable`; `class Paired<A, B : Comparable<A>>` | Partly refused: several bounds, or a bound naming another type parameter; `class Sorter<T : Comparable<T>>` ships | No TASTY form has been measured for those two shapes; the self-referencing writer does not cover them | Maybe     | Measure real scalac output for each shape and extend the writer           |
| Method-level f-bounded parameter (`FBOUNDED_METHOD_TYPE_PARAMETER`)   | `fun <T> pick(a: T): T where T : Comparable<T>, T : java.io.Serializable` | Partly refused: only several bounds with one naming itself; a single self-referencing bound ships | kotlinc erases to the first bound, Scala's `erasedGlb` picks by lexicographic order, so the forwarder cannot match | Maybe     | A bridge that reconciles both erasure choices; changing dotc's erasure is not an option (inferred) |
| Method bound on an enclosing type parameter (`ENCLOSING_CLASS_TYPE_PARAM_BOUND`) | `class LensInjector<IN, OUT> { fun <R : OUT> invoke(v: R, t: IN): IN }` | Not raised; ships                                  | An old pickler gap, since fixed                                                                       | Yes       | Already supported                                                         |

### Class-level applied bound

The refusal fires when a class-level type parameter has an applied bound and either there are several bounds
or the bound names a different type parameter than its own (`remainingBounds.size > 1` or
`referencesOtherTypeParam`). A single bound that references only its own parameter (`Sorter`,
`Builder<T : Builder<T>>`) or no parameter ships and executes end to end. The enum KDoc describes the older
state in which every applied bound was refused. Why the rest stays refused: the self-referencing writer
addresses the class's own type parameter by symbol and prefix; several bounds hit the same erasure ambiguity
as the method-level case, and a sibling reference has no measured TASTY shape, by deliberate omission
rather than a known impossibility. Real hits in `http4k-core`: `RoutingHandler.Self` and
`TemplatedRoute.F`. A self-referencing bound on a *nested* class is also unmeasured (inferred to be
untested rather than refused). Pinned by `ClassLevelFBoundNarrowingTest` (`kettle-mapper`) and
`FBoundAcceptanceTest` (`kettle-compiler-plugin`). Diagnostic:
`[class-level applied type-parameter bound; tracked as BOUNDS-02 residual (v2)]`.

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
`[f-bounded method type parameter; tracked as BOUNDS-02 residual (v2)]`.

### Method bound on an enclosing type parameter

Not raised. The refusal existed because the pickler wrote the bound with no owner to qualify the enclosing
class's type parameter against, which threw and would have aborted the whole jar. The pickler now threads the
enclosing class through, so `LensInjector`-shaped members emit and a Scala 3 compile accepts them.
`EnclosingClassTypeParamBoundRefusalTest` now pins *support*, not refusal; the mapper code keeps a comment
that the enum constant is retained but unused. Diagnostic text if it ever fired again:
`[method type-parameter bound referencing an enclosing class type parameter; tracked as v1.5 candidate]`.

## 3. Class-shape limits

| Construct (`ENUM_NAME`)                         | Kotlin that is refused                                                              | Status today                                                                    | Why                                                                                      | Could we? | Condition                                                                     |
|-------------------------------------------------|-------------------------------------------------------------------------------------|---------------------------------------------------------------------------------|------------------------------------------------------------------------------------------|-----------|-------------------------------------------------------------------------------|
| Nested class (`NESTED_CLASS`)                   | `class Outer { object Registry; enum class Mode { A, B } }`                         | Partly refused: nested object and nested enum; nested classes, interfaces, data classes and sealed-child objects ship | Nested declarations are hosted in the outer's companion, and that mechanism only handles classes, interfaces and sealed-child objects | Maybe     | Extend companion hosting (and runtime backing) to plain objects and enums (inferred) |
| Nested-class type reference (`NESTED_TYPE_REFERENCE`) | `fun mode(): Outer.Mode` where `Mode` was refused; a nested class with a backticked name | Partly refused: a reference to a refused nested type, or a path segment that is not a plain identifier; `Outer.Inner` ships | A reference cannot be emitted when its target was never emitted, or when a path segment needs name encoding | Maybe     | Follows `NESTED_CLASS`; name encoding needs the `NON_IDENTIFIER_NAME` work    |
| Inner class (`INNER_CLASS`)                     | `inner data class Row(val v: Int)`; `object Registry { inner class Entry }`; `inner class` two levels deep | Partly refused: inner data class, inner class inside an `object`/companion, multi-level; single-level (also of a generic outer) ships | The outer instance is folded into the constructor, which breaks for data classes and has no measured shape for the other two | Maybe     | Measure those shapes, or switch to path-dependent types (needs `SELECTtpt`)  |
| Sealed hierarchy with an unemittable child (`SEALED_HIERARCHY_NOT_EMITTABLE`) | `sealed interface Sink`, with an `internal class RealSink : Sink` | Partly refused: the hierarchy still ships, as an ordinary open type with no exhaustiveness | A `sealed` Scala type whose `@Child` points at a type Kettle did not emit would compile `match` as exhaustive and fail at run time | Maybe     | Shrinks as the causes close; a non-public child stays a deliberate refusal    |

### Nested class

The category fires for a nested `object` that is not a sealed child of its owner, and for a nested `enum
class`; each is reported with its outer-qualified name, and the outer class and its other members still ship.
Nested `class`/`interface`/`data class` declarations are hosted in the outer's companion object, and a nested
`object` that is a declared sealed child of its owner is routed the same way (`BodyMode`-shaped hierarchies
keep exhaustiveness). That the sealed-child object path exists suggests plain nested objects are within
reach (inferred); nested enums also need the enum runtime backing, which is a larger step (inferred). Real
hits: the many `object`/`enum class` members of `exposed-core`'s `Table` and `Op`. Pinned by
`NestedObjectSealedChildTest` ("a nested object inside a NON-sealed class is still refused NESTED_CLASS",
"a nested enum class is still refused NESTED_CLASS") and `NestedClassMappingTest`.
Diagnostic: `[nested class; tracked as v1 representability limit]`.

### Nested-class type reference

Two causes. (1) A dotted reference with a segment that is not a plain identifier (`Outer.` plus a backticked
name). (2) A cascade: once a nested `object` or `enum` is refused, any signature that mentions it is refused
too, because the reference would point at nothing. Ordinary dotted references (`Either.Left`) resolve through
an owner-qualified name and ship. Pinned by `NestedTypeReferenceRefusalAcceptanceTest`,
`TypeAliasMappingTest`, and `UnsupportedFeatureRegistryTest`. Diagnostic:
`[nested-class type reference; tracked as v1 representability limit]`.

### Inner class

Supported: a single-level `inner class`, including one inside a generic outer (the outer's type parameters
are promoted onto the inner class). The outer instance becomes a leading constructor parameter; this is
deliberately not Scala's path-dependent `outer.Inner` model, which would need a `SELECTtpt` node the pickler
has never written. Refused: (1) an inner `data class`, because the folded-in outer would show up in
`copy`, `componentN` and the `Mirror`; (2) an inner class declared inside a companion or an `object`;
(3) a multi-level chain (`A.B.C`), reported on the middle class. The enum KDoc still says outer type
parameters are refused; that is no longer true. Case (2) and (3) are reported as "not supported" with no
recorded measurement, so they are untested rather than proven impossible (inferred). Pinned by
`InnerClassMappingTest`. Diagnostic: `[inner class; tracked as INNER-01]`.

### Sealed hierarchy with an unemittable child

The refusal drops only the sealing: the class or interface is emitted as an ordinary open type and the
diagnostic says Scala exhaustiveness will not apply. Triggers: the hierarchy declares no subclass in this
module; a child that Kettle does not emit, which includes a non-public child (`kotlinx-io`'s `Sink`,
`Source` and `FileSystem` each have an `internal` implementation) and a nested object or enum that is not a
supported sealed child; a child that cannot itself be mapped; or a disagreement between the `@Metadata`
sealed-subclass list and the class file's `PermittedSubclasses` attribute, in which case Kettle refuses to
pick a side. A sealed type with a missing child is strictly worse than an open type, which is why this is a
refusal and not a best effort. The refusal does not cascade to a sealed parent of the hierarchy. Pinned by
`SealedRefusalTest` and `PermittedSubclassesDisagreementTest` in `kettle-consumer`, and
`PermittedSubclassesPrecedenceTest` in `kettle-mapper`.
Diagnostic: `[sealed hierarchy with an unemittable child; tracked as SEALED-01]`.

## 4. Value classes and suspend compounding

Each feature below ships on its own; the refusals are for combinations or corners that nobody has measured
end to end. See the value-class rows of [`FEATURE_PARITY.md`](FEATURE_PARITY.md) for the large supported
surface and for shapes that are *unmeasured* but not refused.

| Construct (`ENUM_NAME`)                                          | Kotlin that is refused                                                                    | Status today                                                                   | Why                                                                                               | Could we? | Condition                                                                 |
|------------------------------------------------------------------|-------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------|-----------|---------------------------------------------------------------------------|
| `@JvmInline value class` (`VALUE_CLASS`)                         | `value class Box<T>(val v: T)`; `fun scaled(m: Meters, by: Double = 2.0): Meters`         | Partly refused: five specific shapes (see note); non-generic value classes ship broadly | The box/unbox ABI for those shapes is unmeasured or depends on the call site                      | Maybe     | A measured ABI and bridge per shape                                       |
| Value class member (`VALUE_CLASS_MEMBER_BRIDGE`)                 | `value class Meters(val v: Double) { fun scaled(by: Double = 2.0): Meters }`              | Refused, per member; the class itself ships                                    | The instance bridge patched onto the class only covers plain member shapes                        | Maybe     | Extend the bridge per shape (receiver, context, suspend, default, vararg, `Result`) |
| Suspend with value class (`SUSPEND_VALUE_CLASS_COMPOUNDING`)     | `suspend fun load(id: UserId): String`                                                    | Refused                                                                        | The suspend forwarder looks up the host by exact name and never resolves kotlinc's mangled name   | Yes       | Teach the suspend forwarder the mangled-name lookup and measure (inferred) |
| Suspend with default argument (`SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING`) | `suspend fun fetch(url: String, retries: Int = 3): String`                          | Refused                                                                        | Continuation parameter plus kotlinc's `$default` synthesis has never been measured together       | Yes       | A suspend-aware default forwarder, measured against kotlinc's output (inferred) |

### `@JvmInline value class`

The category covers five refusals; everything else about value classes (non-generic classes at direct,
generic, nullable and nested positions, unsigned types, `kotlin.Result`) ships.

1. A value class that declares its own type parameter (`Box<T>`), except `kotlin.Result`; any signature that
   mentions one is refused too. Real hit: SQLDelight's `QueryResult.Value<T>`.
2. A function that takes or returns a value class and also has a defaulted parameter, because the reduced-arity
   overload would need kotlinc's name-mangled `$default` name.
3. A function that takes a value class and returns a bare type parameter (`fun <T> f(m: Meters): T`): whether
   kotlinc boxes the result depends on the call site's type argument, which the declaration cannot see.
4. A `vararg` parameter whose element type erases to a value class.
5. A value class whose primary constructor is not public: the class derives but gets no `apply`.

Pinned by `ValueClassMappingTest` ("a value-class function with a default parameter is a documented refused
gap", "a value-class param with a bare type-parameter return stays refused", "a value class declaring its own
type parameter is refused at the class level", "an internal-constructor value class gets no companion apply
..."). Diagnostic: `[@JvmInline value class; tracked as FUTURE-05]`. The label `FUTURE-05` is a historical
name from when value classes were wholly unsupported.

### Value class member

A member of a value class compiles to a static method (or a name-mangled one), and Kettle patches an
instance-dispatchable bridge onto the class for it. The bridge does not cover a member with an extension
receiver, a context parameter, a `suspend` modifier, a defaulted parameter, a `vararg`, or a direct
`kotlin.Result`; each such member is refused individually with a shape-specific reason. `kotlin.time.Duration`'s
arithmetic and `compareTo` do bridge and execute (`ValueClassMemberBridgeAcceptanceTest`). Pinned by the
"shape-1" and "shape-2 residual value-class member shapes stay refused" tests in `ValueClassMappingTest`.
Diagnostic: `[@JvmInline value class member with no instance-dispatchable form; tracked as VALCLASS-07]`.

### Suspend with value class

A suspend function whose signature (including its receiver) involves a value class compiles to a host method
named `<name>-<hash>`. `SuspendRuntimeBacking.verify` looks the host up by exact name only, so the forwarder
would be silently skipped and the Scala member would have no working body behind it. This was measured before
the refusal was added. The ordinary (non-suspend) forwarder path already resolves mangled names, so the fix
is to reuse that resolution (inferred). Pinned by `SuspendMappingTest` and
`SuspendExtensionRuntimeRoundTripTest`. If the function also has a defaulted parameter, the value-class and
default check wins and the diagnostic is reported under `VALUE_CLASS`. Diagnostic:
`[suspend function with a @JvmInline value class parameter or return; tracked as SUSPEND-02]`. The label
`SUSPEND-02` names the suspend-ABI work that did ship.

### Suspend with default argument

The single most common refusal in the real-library sweeps (24 entries in Ktor's server core, most of
`arrow-fx-coroutines` including every `parZip`, entries in SQLDelight and Kotest). Suspend functions and
default arguments each work alone. The refusal exists because the combination, a trailing `Continuation`
parameter next to kotlinc's mask-based `$default` method, was never measured, so Kettle refuses rather than
emit an unverified shape. Both halves of the machinery exist, so this looks like a contained job (inferred).
Pinned by `SuspendMappingTest` ("a suspend function with a default-valued parameter is refused, and the module
still maps every other declaration"). Diagnostic:
`[suspend function with a default-valued parameter; tracked as SUSPEND-02]`.

## 5. Default arguments

| Construct (`ENUM_NAME`)           | Kotlin that is refused                                                                  | Status today                                                                    | Why                                                                                          | Could we? | Condition                                                                  |
|-----------------------------------|-----------------------------------------------------------------------------------------|---------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------|-----------|----------------------------------------------------------------------------|
| Default argument (`DEFAULT_ARGUMENT`) | `fun clash(a: Int, b: Int = 1, c: Int, d: Int = 2)`; `class C(a: Int) { constructor(a: Int, b: Int = 0) : this(a) }` | Partly refused: an overload whose JVM erasure collides with another, and a secondary constructor with defaults; trailing and non-trailing defaults ship | Two methods with one JVM signature cannot coexist; secondary constructors are not modeled   | Maybe     | Model secondary constructors; the collision case is a JVM limit            |

### Default argument

Defaults ship for functions, methods and primary constructors, including any omittable subset of non-trailing
defaults. Two refusals are raised. (1) The synthesized overload for an omitted subset would have the same JVM
erasure as another overload of that name (in `clash`, dropping `d` and dropping `b` both give `(III)`); that
one overload is skipped and the caller must pass the parameter. A declared overload always wins over a
synthesized one. The collision is a JVM constraint, so this half cannot be lifted (inferred). (2) A Kotlin
secondary constructor with a defaulted parameter: Kettle exposes one constructor per class and does not model
secondary constructors at all, so the defaults cannot be omitted from Scala (call the primary constructor or
add a factory). Secondary constructors without defaults are ignored silently.

Not refusals but also not supported, and not reported: a class-member extension function with defaults gets
no reduced-arity overload; a signature with more candidate overloads than the mapper's budget falls back to
the trailing-plus-single-drop set. The enum KDoc says abstract-member and extension-function defaults
degrade silently; the mapper now gives interface and abstract members, and top-level extension functions,
their overloads (`DefaultArgumentMappingTest`). Real hits: koin-core, MockK `internalVerify`, Ktor, Kotest.
Pinned by `DefaultArgumentMappingTest` and `ConstructorDefaultMappingTest` in `kettle-mapper`.
Diagnostic: `[default argument; tracked as FIDELITY-01]`.

## 6. Names and packages

| Construct (`ENUM_NAME`)                           | Kotlin that is refused                                                              | Status today                                                                     | Why                                                                                                | Could we? | Condition                                                                   |
|---------------------------------------------------|-------------------------------------------------------------------------------------|----------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------|-----------|-----------------------------------------------------------------------------|
| Default package (`UNNAMED_PACKAGE`)               | a `.kt` file with no `package` line                                                 | Refused (the whole file)                                                         | The pickler names every declaration through a package; an empty name is rejected                   | No        | Only code in Scala's own empty package could see it (inferred)              |
| Non-identifier name (`NON_IDENTIFIER_NAME`)       | ``fun `parses empty input`()``; `fun größe()`; a context parameter named `9logger`  | Refused: a function (or context parameter) whose name is not `[A-Za-z_][A-Za-z0-9_]*` | scalac re-encodes non-identifier characters in JVM names, so calls miss the real Kotlin method     | Maybe     | A way to carry the real JVM name, such as `@targetName` (inferred, unmeasured) |
| Member name collision (`MEMBER_NAME_COLLISION`)   | see note                                                                            | Partly refused: the colliding member is skipped, its neighbors ship              | One Scala object or package cannot hold two members with one erased signature                      | Maybe     | Case by case; a better placement scheme per collision kind                  |

### Default package

Kettle has no measured TASTY shape for an unnamed package; every fixture pickles a named package and the name
table writer rejects a blank dotted name. The file is skipped with one diagnostic. Even with a shape, Scala
does not let code in a named package reference definitions in the empty package (a Scala language rule,
inferred to apply here), so the result would be unusable for almost any consumer. Pinned by
`UnsupportedFeatureRegistryTest` ("a declaration in the default package is refused as UNNAMED_PACKAGE"); no
end-to-end test. Diagnostic: `[declaration in the default (unnamed) package; tracked as v1 representability limit]`.

### Non-identifier name

The check is an ASCII regular expression, so besides backticked names (``fun `parses empty input`()``) a
Unicode identifier such as `größe` is also refused. Only function and context-parameter names go through this check. The
hazard behind it is measured elsewhere: calling a Kotlin method whose JVM name contains a hyphen (for example
`kotlin.time.Instant`'s `plus-LRDsOJo`) through a backticked Scala name compiles but throws
`NoSuchMethodError`, because scalac re-encodes the hyphen to `$minus` when generating bytecode. Pinned by
`ContextParameterMappingTest` ("a context parameter whose name is not a plain identifier is refused as
NON_IDENTIFIER_NAME"). Diagnostic: `[name that is not a plain identifier; tracked as v1 representability limit]`.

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

Diagnostic: `[member name collision with a synthesized member; tracked as v1 representability limit]`.

## 7. Catch-all

| Construct (`ENUM_NAME`)             | Kotlin that is refused                                                                  | Status today                                                  | Why                                                                              | Could we? | Condition                                                           |
|-------------------------------------|-----------------------------------------------------------------------------------------|---------------------------------------------------------------|----------------------------------------------------------------------------------|-----------|---------------------------------------------------------------------|
| Unsupported construct (`OTHER`)     | `fun f(vararg xs: String, flag: Boolean)`; `fun of(vararg data: Byte)`; `enum class Empty`; enum entry with a body | Partly refused: four unrelated shapes (see note)              | Each has its own reason: a Scala rule, a missing forwarder, or a missing feature | Maybe     | Per shape: a primitive-vararg forwarder is the likeliest (inferred) |

### Unsupported construct

Four unrelated shapes share the label, and the reason text distinguishes them.

1. A `vararg` that is not the last parameter: Scala 3 requires a repeated parameter to be last in its clause.
   The function is refused. An alternative encoding (a non-repeated `Seq` or array parameter) would change
   the call shape and has not been tried (inferred). Real hits: Ktor, MockK, SQLDelight, Kotest.
2. A `vararg` whose element is a JVM primitive (`vararg data: Byte`): it needs an unpacking forwarder from a
   Scala repeated parameter to the primitive array, which the mapper does not build. Real hits: Okio's
   `ByteString.of`, 48 Kotest entries.
3. An `enum class` with no entries: refused outright (a Scala 3 enum needs at least one case, inferred).
4. An enum entry that declares a body: the entry still ships as a plain value, but its per-entry members are
   dropped because Scala 3 enum cases carry none. This one is a located warning, not a refusal of the enum.

Pinned by `VarargMappingTest` ("a non-last vararg is refused, ...", "a primitive-element vararg is refused,
...") in `kettle-mapper`. Diagnostic: `[unsupported construct; tracked as v1 representability limit]`.

## Related, not refused

Some limits never produce one of these diagnostics. They live in
[`FEATURE_PARITY.md`](FEATURE_PARITY.md): the Deferred table (unmeasured value-class positions, remaining
default-argument limits), the permanent-boundary table (contracts, `@DslMarker`, `expect` declarations), and
the known-gaps list (for example a `Nothing`-typed class member and extension properties, which the metadata
front end skips with its own diagnostic).
