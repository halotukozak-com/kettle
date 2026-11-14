# Kettle feature showcase

A real, independently-buildable example project that consumes a Kettle-built Kotlin
library from Scala 3 -- not string-embedded test fixtures. Genuinely built and run end-to-end (real `kotlinc`, the real
Kettle compiler plugin, a real `scalac`, real JVM execution) as part of maintaining it. Where
[`consumer-showcase`](../consumer-showcase/README.md) proves Kettle against real third-party libraries (Arrow among
them) via the consumer-side path, this example is Kettle's own complete feature map on the author-side compiler-plugin
path: one row per Kotlin construct, demonstrated (or, where genuinely unsupported, explicitly not) in one place.

## Feature map

| #  | Kotlin feature                                                    | Scala 3 mapping                                     | Status                                                                    | Shown here                                 |
|----|-------------------------------------------------------------------|-----------------------------------------------------|---------------------------------------------------------------------------|--------------------------------------------|
| 1  | `class`/`interface` + inheritance                                 | `class`/`trait` + inheritance                       | ✅ Complete                                                               | `Basics.kt` (`Greeter`)                    |
| 2  | Generics with `in`/`out` variance                                 | `-`/`+` declaration-site variance                   | ✅ Complete                                                               | `Variance.kt` (`Box`/`Sink`)               |
| 3  | Top-level functions/properties                                    | Top-level defs, no wrapper class                    | ✅ Complete                                                               | `Basics.kt`                                |
| 4  | `object` / companion `object`                                     | `object` with companion linkage                     | ✅ Complete                                                               | `Basics.kt` (`Registry`)                   |
| 5  | `data class`                                                      | case class (`copy`/`equals`/`unapply`)              | ✅ Complete                                                               | `Shapes.kt` (`Point`)                      |
| 6  | `enum class`                                                      | real `enum` (`values`/`valueOf`/ordinal)            | ✅ Complete                                                               | `Shapes.kt` (`Direction`)                  |
| 7  | `sealed class`/`sealed interface`                                 | `sealed trait` + case-class hierarchy               | ✅ Complete                                                               | `Shapes.kt` (`Shape`)                      |
| 8  | Extension functions (`fun T.foo()`)                               | extension methods, dot-syntax                       | ✅ Complete                                                               | `Basics.kt` (`manhattanDistanceTo`)        |
| 9  | Method bodies (control flow)                                      | correct runtime result                              | ✅ Complete                                                               | every function in this module              |
| 10 | `when`-over-sealed-hierarchy                                      | `match` with real exhaustiveness                    | ✅ Complete                                                               | `Shapes.kt` (`area`)                       |
| 11 | Named/default parameters                                          | named args + trailing-default overloads             | 🚧 Partial — named ✅; only a *trailing run* of defaults gets an overload | `Defaults.kt`                              |
| 12 | Operator overloading (`operator fun`)                             | symbolic Scala methods (`+`, `apply`, ...)          | ✅ Complete                                                               | `Operators.kt` (`Vec`/`Grid`/`Adder`)      |
| 13 | Nullable types (`T?`)                                             | plain `T`; nullable primitives box to `java.lang.*` | ✅ Complete                                                               | `Nullables.kt`                             |
| 14 | Delegated properties (`by delegate`)                              | plain get/set-backed member                         | ✅ Complete — `val` and `var` (row 30 below is what unblocked `var`)      | `Delegated.kt`                             |
| 15 | Companion factory (`companion object { operator fun invoke }`)    | `Foo(args)` factory call                            | ✅ Complete                                                               | `Factory.kt` (`Coord`)                     |
| 16 | `internal` visibility                                             | excluded from TASTY entirely                        | ✅ Complete                                                               | `Internal.kt` (`Widget`)                   |
| 17 | Context parameters (`context(name: Type)`)                        | `using`-clause method                               | ✅ Complete                                                               | `ContextParams.kt`                         |
| 18 | Function literals with receiver (`T.() -> R`)                     | ordinary lambda, receiver as leading param          | ✅ Complete (functional; no implicit-receiver DSL sugar, see #26)         | `Functional.kt` (`build`)                  |
| 19 | Callable references as a function type (`::foo`)                  | ordinary `FunctionN`-typed value                    | ✅ Complete (function-type half; reflective half, see #29)                | `Functional.kt` (`squareRef`)              |
| 20 | `fun interface` (SAM conversion)                                  | one-abstract-method trait, auto lambda conversion   | ✅ Complete                                                               | `Functional.kt` (`IntTransformer`)         |
| 21 | Inline functions with `reified` type parameters                   | (no direct TASTY analog)                            | ⛔ Out of scope — no representable Scala 3 shape                         | not shown                                  |
| 22 | Coroutines / `suspend` functions                                  | real CPS-shaped bridge (`kettle-runtime`)           | ✅ Complete                                                               | not shown here — see `examples/coroutines-showcase/` |
| 23 | Scala 2 → TASTY generation                                        | separate generation path                            | 🔭 Deferred — a sequencing choice (Kotlin paths ship first), not a rejection | not shown (n/a to a Kotlin-source example) |
| 24 | `@JvmInline value class` (primitive or `String` underlying)       | erase-everywhere, value-class name never reaches TASTY | ✅ Complete                                                            | `ValueClasses.kt` (`Meters`, `Name`)        |
| 25 | Unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`)             | ride the value-class erase mechanism (raw round-trip value only) | ✅ Complete (arithmetic/overflow/comparison semantics permanently out of scope, raw value only) | `ValueClasses.kt` (`addU`, `wideU`, `byteU`, `shortU`) |
| 26 | Function-literal-with-receiver DSL ergonomics                     | implicit-receiver lambda body                       | 🔭 Deferred — Scala 3 has no direct syntax for this at all                | not shown                                  |
| 27 | Compiler contracts (`contracts { ... }`)                          | no Scala 3 equivalent                               | ⛔ Out of scope                                                           | not shown                                  |
| 28 | `@DslMarker` scope isolation                                      | no Scala 3 equivalent                               | ⛔ Out of scope                                                           | not shown                                  |
| 29 | Reflective callable/property references (`KFunction`/`KProperty`) | `kotlin-reflect` runtime API                        | ✅ Complete (core surface works with no extra jar; richer `.call`/`.callBy`/`.parameters` needs the consumer's own `kotlin-reflect` jar) | not shown                                  |
| 30 | Mutable class-body properties (`var` outside a constructor)       | genuinely writable, not just readable               | ✅ Complete                                                               | `Basics.kt` (`Counter`)                    |
| 31 | Type-argument INFERENCE against a GENERIC class's constructor (`new Box(x)`, or bare `Box(x)`) | broader than construction sugar — inference itself is broken, `new` or not | 🔭 Deferred — works for a non-generic Kettle class either way, mis-infers the type argument for a generic one (`Required: Nothing & Box#T`) whether or not `new` is written (see below) | `new Box[Circle](...)` (explicit type argument) used instead, see below |

Rows 1-20, 24, 25, and 30 are exercised for real by `scala-consumer/Main.scala` (row 11 to the extent it's
Partial). Row 22 is complete but not demonstrated in THIS example — see `examples/coroutines-showcase/`
instead. Row 29 is complete but not demonstrated here either, since its richer surface needs the consumer's
own extra `kotlin-reflect` jar dependency, which this showcase doesn't add. The rest (21, 23, 26, 27, 28, 31)
are genuine gaps, deliberately left undemonstrated rather than faked (row 31's own workaround, `new`, IS
used throughout `Main.scala`, since that's the correct fix, not a fake). This table is a snapshot --
[`docs/guide/feature-parity.md`](../../docs/guide/feature-parity.md) is the continuously-updated source; re-check there
before trusting a status here on an old checkout.

### Run it

```bash
cd examples/feature-showcase
./run.sh
```

`run.sh` does exactly three things, each a real build/compile/execute step:

1. `./gradlew ... publishAllPublicationsToKettleTestRepoRepository` at the repo root -- publishes Kettle's own modules
   to a build-local Maven repo (`build/kettle-test-repo`).
2. `kotlin-lib/gradlew publishIvyPublicationToIvyLocalRepository` -- builds the jar with the real Kettle plugin AND
   publishes it to `~/.ivy2/local` (`sbt publishLocal`'s own layout). `kotlin-lib` carries its own copy of the Gradle
   wrapper, so this step needs nothing beyond a JDK (21 recommended).
3. `scala-cli run scala-consumer/Main.scala` -- compiles and runs the consumer with a real `scalac`. Its
   `//> using` directives declare the Scala version, the `kotlin-stdlib` dependency, and the `kotlin-lib`
   dependency itself; Coursier already searches `~/.ivy2/local` by default. Needs
   [scala-cli](https://scala-cli.virtuslab.org/install) on `PATH`.

Expected output:

```
=== Core Shapes ===
p1 = Point(3, 4), as case class toString: Point(x=3, y=4)
p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)
  Hello, Ada!
  Good day, Dr. Ada.
  Good day, Mx. Ada.
describePoint(p1) = Point(3, 4)
defaultOrigin = Point(x=0, y=0)
p1.manhattanDistanceTo(defaultOrigin) = 7
Registry.describe(a circle) = registry: circle, Registry.count() = 1
counter.value = 10 [written from Scala], counter.increment() = 11, counter.value = 11
  circle -> circle, area = 12.566370614359172
  rectangle -> rectangle, area = 12.0
  triangle -> triangle, area = 15.0
Direction.values.length = 4
  NORTH -> opposite = SOUTH
  SOUTH -> opposite = NORTH
  EAST -> opposite = WEST
  WEST -> opposite = EAST
boxedShape.value = Circle(radius=1.0)
sink.count() = 1

=== Extended Fidelity ===
greet("Bob", "hi") = hi, Bob
greet("Bob") [defaulted greeting] = hello, Bob
describePoint(p = p1) [named] = Point(3, 4)
r.area() = 12, r.resize(newWidth = 10).area() = 50
(v1 + v2).show() = 11,22
(-v1).show() = -1,-2
grid(3) = 35
adder(7) = 107
greetNullable(null) = hello nobody
greetNullable("Cleo") = hello Cleo
findEven(4) = 4, findEven(5) = null
lazyHolder.value [by lazy] = computed-once
tracked.current [custom delegate] = 42
mutableTracked.current [custom read-write delegate, written from Scala] = 7
Coord(7, 8).show() = (7, 8)
widget.publicMethod() = widget:gadget:internal-detail
applyTransformer(5, x => x * x) = 25
applyTwice(3, x => x + 1) = 5
build(b => { b.append("hello "); b.append("world") }) = hello world
applyRef(6) [built from ::square] = 36

=== JVM Interop Pain Points row 7: context parameters ===
greetWithLog("Grace") = hello Grace, logger.seen = greeting Grace

Done.
```

### What this found

Building this example surfaced two real gaps no existing acceptance test had caught, because each needs
several unrelated constructs sharing ONE module facade at once — a shape no single-construct test happened
to combine:

- **Fixed**: `RuntimeBackingSpec.facadeForwarders`'s ordinary passthrough-forwarder loop walked
  a default-forward/operator-alias `def`'s own SYNTHETIC entry too (e.g. a top-level defaulted function's
  reduced-arity overload, or a companion's `invoke`→`apply` alias), always failing its own verify() check
  with a confusing "expected `Foo.apply`, but that host declares under 'apply': []" runtime-backing skip —
  harmless (the correct forwarder still got built right after, from the dedicated `defaultForwarders`/
  `operatorAliases` lists), but real, wrong signal noise in a build log. Every existing acceptance test
  asserted on `out.kettleWarnings` (the compiler-plugin's own diagnostics), never on
  `out.attribution.runtimeBacking.skipped` (this pass's own report), so it went unnoticed. `run.sh`'s real
  Gradle build now reports `skipped=0`, matching zero skips before this fix too, silently, once. See the
  RuntimeBackingSpec.kt/DefaultArgumentAcceptanceTest/CompanionFactoryAcceptanceTest changes committed
  alongside this example.
- **Still open, and root-caused since**: what looked at first like pure "Creator
  Applications" ergonomics (bare `Foo(args)`, without `new`) turned out to be broader — type-argument
  INFERENCE against a Kettle-emitted GENERIC class's constructor is broken outright, `new` or not (`new
  Box(Circle(1.0))`, only the type argument omitted, fails identically to the bare form). Works fine for a
  NON-generic Kettle class either way (confirmed: `Widget("gadget")` compiles and runs with no `new`).
  Root cause, measured via a real ground-truth AST dump: real scalac shares ONE symbol between a class's own
  type parameter and its primary constructor's matching one (a `SHAREDtype` address back-reference);
  `Scala3TreePickler` writes the constructor's own type parameter as a fresh, disconnected symbol instead —
  consistent with this pickler's own documented "never do address bookkeeping" invariant, proven fine for
  ordinary typechecking/execution, but not for inference. A real fix needs genuine cross-scope address-based
  symbol sharing, a real architectural departure — not attempted here.
  `GenericConstructorInferenceAcceptanceTest` pins the current behavior. `Main.scala` uses
  `new Box[Circle](...)` throughout for this reason (and for every OTHER plain class here, for consistency,
  even where bare construction would already work).

### Rebuilding after a Kettle change

```bash
rm -rf kotlin-lib/build kotlin-lib/.gradle kotlin-lib/.kotlin
./run.sh
```
