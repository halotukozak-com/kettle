# Spike B: value-class and vararg ground truth

Evidence only, no production change. Probe sources: `151-spike-b/kt/*.kt`, `151-spike-b/scala/*.scala`;
raw outputs: `151-spike-b/javap-*.txt`, `151-spike-b/run-*.txt`.

## Method and tool provenance

- Local `kotlinc` is 2.0.21 (not the pin). The pinned `kotlin-compiler-embeddable-2.4.0.jar` was found in the
  Gradle cache and run directly (`org.jetbrains.kotlin.cli.jvm.K2JVMCompiler`, stdlib 2.4.0, context parameters
  enabled). Every javap file in this directory is from that 2.4.0 output. An earlier 2.0.21 pass (K1 language 1.9 plus
  context receivers) gave the same descriptors, flags and mangling hashes for every shape below, so the numbers are not
  compiler-sensitive across these two versions.
- `scalac` is 3.9.0 (the single Scala leg), JVM is JDK 21 with scala-library 3.9.0.
- Rules section 5 still applies: each fact below is tagged `CI-confirm` until a committed `pluginDeriveFixtures`
  folder asserts it in a green CI run. Local measurement never resolves a CI-confirm line.
- Scala source cannot spell a hyphenated JVM name (backticked `` `f-hash` `` is encoded as `f$minusHash`, giving
  `NoSuchMethodError`, measured). JVM-level proofs of mangled hosts therefore use reflection; the real emitter writes
  the exact name into bytecode. Scala also hides `ACC_SYNTHETIC` `box-impl`/`unbox-impl` (2.4.0 marks them synthetic)
  from source: `value unbox-impl is not a member of spike.Meters`.

## 1. Value-class shapes (probe `kt/Shapes.kt`)

### 1.1 Generic `@JvmInline value class Box<T>(val v: T)` (candidate 8a)

`javap-Box.txt`: field `private final T v`; `private Box(Object)` (ACC_PRIVATE|ACC_SYNTHETIC);
`public static <T> Object constructor-impl(T)` descriptor `(Ljava/lang/Object;)Ljava/lang/Object;`;
`public static final Box box-impl(Object)` `(Ljava/lang/Object;)Lspike/Box;`; `public final Object unbox-impl()` `()Ljava/lang/Object;`.
JVM run (`run-Ctor.txt`): `Box<String>` -> `s`, `Box<Int>` -> `5` as `java.lang.Integer`; `box-impl(Object)` returns `spike.Box`.
The generic form erases uniformly to `Object`, per-type-argument boxing is not involved (the underlying is already a
reference), so no call-site dependence. `CI-confirm`.
verdict: (b)

### 1.2 Mangled `$default` (candidate 8b)

`fun scaled(m: Meters, by: Double = 2.0): Meters` (`javap-ShapesKt.txt`):
`scaled-0yDHmgk (DD)D` ACC_PUBLIC|ACC_STATIC|ACC_FINAL and
`scaled-0yDHmgk$default (DDILjava/lang/Object;)D` ACC_PUBLIC|ACC_STATIC|ACC_SYNTHETIC. The default stub is the mangled
base name with `$default` appended, same hash. The default body calls `scaled-0yDHmgk` (invokestatic). The kotlinc
`InlineClassAbi.mangleSignature` source is not available offline (only the compiled jar), so the plan must not
recompute the hash: take the name from the host classfile (candidate scan by prefix plus descriptor, the existing
`ClassMemberTable.mangledCandidates` mechanism), then append `$default`. `CI-confirm`.
verdict: (b)

### 1.3 Vararg of a value class (candidate 8d)

`fun ids(vararg xs: UserId)` and `fun ids(vararg xs: UId)`: kotlinc 2.4.0 (and 2.0.21) reject the source:
`error: prohibited vararg parameter type 'UId'.` (`kt/VarargVC.kt`). No descriptor exists. Consequently the mapper's
`erased != null && vp.isVararg` refusal is unreachable from Kotlin source on these compilers; there is nothing to
lift. `CI-confirm` on 2.4.0 (a fixture asserting the compile error would need a negative kotlinc test, so the
measurement is also the CI row: compile failure of the probe).
verdict: (a)

### 1.4 Non-public constructor (candidate 8e)

All four value classes keep the real constructor `private X(int)` (ACC_PRIVATE|ACC_SYNTHETIC); there is NO
`DefaultConstructorMarker` twin for value classes (the ordinary-class twin does not apply here). Construction goes
through the static `constructor-impl`:

| Class | `constructor-impl` | flags | JVM call from outside (`run-Ctor.txt`) |
|---|---|---|---|
| `Pub(val v: Int)` | `(I)I` | public static | returned 1 |
| `Internal internal constructor` | `(I)I` | public static | returned 2 (Kotlin forbids this outside the module) |
| `Priv private constructor` | `(I)I` | private static | `IllegalAccessException` |
| `Priv` synthetic bridge | `access$constructor-impl (I)I` | public static final | returned 4 (name is a compiler-internal accessor) |

Reading: for `internal` the JVM exposes a public `constructor-impl` identical to a public class, so lifting is
technically possible (a Scala `apply` forwarding to it) but would let Scala callers build a value Kotlin forbids
(measured: the public static call succeeds). Scala has no module-level visibility to mirror `internal`. For `private`
the only public path is the compiler-internal `access$constructor-impl`, which is the companion-factory route and not
an API. Verdict for the (c) claim: this is an access-policy decision, not a representability gap, supported by the
two rows above (`internal` is public at the JVM, `private` is not callable). Because `internal` is technically
liftable, the orchestrator should confirm the by-design decision (RESEARCH item 5) rather than treat this as
impossibility. `CI-confirm`.
verdict: (c) for `private` (constructor-impl is private static, IllegalAccessException measured)
verdict: (c) by design for `internal` (technically liftable at JVM level; widens access Kotlin forbids; needs orchestrator confirmation)

### 1.5 Bare type-parameter return (candidate 8c): DECIDED (b)

Probes `bareT<String>`, `bareTInt<Int>` and `bareTMeters<Meters>`, each `fun <T> f(m: Meters): T`
(`javap-ShapesKt.txt`):

```
bareT-JAkde8s       descriptor (D)Ljava/lang/Object;   body: String.valueOf(D); checkcast Object; areturn
bareTInt-JAkde8s    descriptor (D)Ljava/lang/Object;   body: d2i; Integer.valueOf; areturn
bareTMeters-JAkde8s descriptor (D)Ljava/lang/Object;   body: Meters.box-impl(D); areturn
caller T=String:    constructor-impl; invokestatic bareT-JAkde8s:(D)Object; checkcast String
caller T=Int:       constructor-impl; invokestatic bareTInt-JAkde8s:(D)Object; checkcast Number; intValue
caller T=Meters:    constructor-impl; invokestatic bareTMeters-JAkde8s:(D)Object; checkcast Meters; unbox-impl
```

The callee descriptor is always `...)Ljava/lang/Object;` and the callee always returns a boxed Object (a value-class
result is `box-impl`ed inside the callee); the call site only adds a `checkcast` plus unbox. Boxing is therefore NOT
call-site dependent on the host side. JVM run (`run-BareT.txt`): the Scala generic forwarder shape
`def f[T](m: Double): T = host.invoke(m).asInstanceOf[T]` yields `T=String -> 1.5`, `T=Int -> 2`,
`T=Meters -> spike.Meters v=3.0`, and the Kotlin-side callers agree (`1.0 2 3.0`). The refusal's stated reason
("whether the returned value class is boxed depends on the call site's type argument") is contradicted by the
measurement.

Sub-case `fun <T : Meters> boundT(m: T): T`: descriptor `boundT-JAkde8s (D)D` (T is erased to the unboxed
underlying, both parameter and return), caller `invokestatic boundT-JAkde8s:(D)D`. This needs an unbox/box forwarder
(Scala `T <: Meters` erases to the box class), still call-site independent. `CI-confirm`.
verdict: (b) for unbounded `<T>` (always-box Object, forwarder is a plain cast)
verdict: (b) for value-class-bounded `<T : V>` (forwarder unboxes the argument and boxes the result)

## 2. Six value-class member shapes (probe `M` in `kt/Shapes.kt`, `javap-M.txt`)

None of these members has an instance JVM form: kotlinc emits only the static `-impl` form (first argument is the
unboxed underlying `this`). The Scala bridge target is therefore always the static host.

| Shape | Host member | Descriptor | Flags |
|---|---|---|---|
| extension receiver `fun Int.ext(x)` | `ext-impl` | `(III)I` (self, receiver, x) | public static final |
| default `fun withDef(a = 1)` | `withDef-impl` and `withDef-impl$default` | `(II)I`; `(IIILjava/lang/Object;)I` | final; default is ACC_SYNTHETIC |
| vararg `fun withVar(vararg xs: Int)` | `withVar-impl` | `(I[I)I` | public static final ACC_VARARGS |
| suspend `fun susp(a)` | `susp-impl` | `(IILkotlin/coroutines/Continuation;)Ljava/lang/Object;` | public static final |
| direct `kotlin.Result` `fun res(r: Result<Int>): Result<Int>` | `res-bjn95JY` | `(ILjava/lang/Object;)Ljava/lang/Object;` | public static final (name is hash-mangled, not `-impl`) |
| `fun resLeft(a): Result<Int>` | `resLeft-IoAF18A` | `(II)Ljava/lang/Object;` | public static final |
| context parameter `context(c: String) fun ctx(a)` | `ctx-impl` | `(ILjava/lang/String;I)I` (self, context, a) | public static final |

Argument order is `self`, then context parameter(s) and/or extension receiver, then ordinary parameters. All forms
are deterministic and obtainable from the classfile; only the `Result` forms need the hash-name scan (prefix
`res-`/`resLeft-` plus descriptor). `CI-confirm` for every row (context parameters on 2.4.0 only; the 2.0.21 pass
used context receivers and gave the same `(ILjava/lang/String;I)I`).
verdict: (b) extension receiver
verdict: (b) default value (static plus `$default`)
verdict: (b) vararg (ACC_VARARGS static host, array last)
verdict: (b) suspend (Continuation-carrying static host)
verdict: (b) direct kotlin.Result (hash-mangled static host)
verdict: (b) context parameter

## 3. Vararg probes (`kt/Va.kt`, `scala/VarargArray.scala`; `javap-Va-*.txt`, `run-VarargArray.txt`)

### 3.1 Non-last vararg

Kotlin `fun f(vararg xs: String, flag: Boolean)`: host `f ([Ljava/lang/String;Z)V`, flags public static final, no
`ACC_VARARGS`; `lead(vararg xs: Int, z: Int)` host `([II)I`. Scala 3.9.0 `def f(xs: Array[String], flag: Boolean): Unit`
compiles under `-Werror`, is callable as `NonLast.f(Array("a"), true)`, and erases to `f([Ljava/lang/String;Z)V`:
identical to the host. `NonLast.joined(Array("a","b"), true)` and `VaKt.joined(Array("a","b"), true)` both print
`a|btrue`; `lead(Array(1,2), 3)` prints 5. Scala itself rejects the repeated form in a non-last position (previous
research note, unchanged). `CI-confirm`.
verdict: (b)

### 3.2 Primitive element vararg

Host `of(vararg b: Byte)`: `of ([B)I`, public static final ACC_VARARGS. Two encodings measured:

- Array: `def of(b: Array[Byte]): Int` erases to `of([B)I` (identical to host); `PrimArray.of(Array[Byte](1,2,3))` -> 3.
- Seq plus forwarder: `def of(b: Byte*)` erases to `of(Lscala/collection/immutable/Seq;)I` (differs from host);
  the forwarder `val arr = new Array[Byte](b.length); b.copyToArray(arr); VaKt.of(arr*)` runs and prints 2 for two
  bytes.

Both work; the Array encoding needs no forwarder. `CI-confirm`.
verdict: (b)

### 3.3 Interface vararg

Real interface `Listener { listen(vararg t: String); leadListen(vararg t: String, l: Int) }`:
`listen ([Ljava/lang/String;)V` ACC_PUBLIC|ACC_ABSTRACT|ACC_VARARGS; `leadListen ([Ljava/lang/String;I)V` no `ACC_VARARGS`.
Derived-trait analogues (`javap-Va-scala-3.9.0.txt`): `DerivedArray.listen(t: Array[String])` erases to
`([Ljava/lang/String;)V` (equal to the host, no forwarder needed); `DerivedSeq.listen(t: String*)` erases to
`(Lscala/collection/immutable/Seq;)V` (mismatch, the documented `NoSuchMethodError` source). Implementing the REAL jar
interface from Scala: scalac sees the `ACC_VARARGS` member as `Array[? <: String]` (`Array[String]` is rejected:
"needs to be abstract, since def listen(x0: Array[? <: String])"; `Seq[String]` is likewise rejected), accepts
`def listen(t: Array[? <: String])` (descriptor `([Ljava/lang/String;)V`) and also `String*`, for which scalac
generates its own synthetic `ACC_VARARGS` array bridge. Non-last `leadListen` is seen as plain `Array[String]`.
A Scala implementor driven from Kotlin (`VaKt.drive`) printed `a,b,x7,y7`. `CI-confirm`.
verdict: (b)

### 3.4 Splice form on 3.9.0

`VaKt.of(arr*)` compiles under `-Werror`; `arr: _*` is a warning that becomes an error under `-Werror`
(`run-splice-colon-underscore.txt`: "The syntax `x: _*` is no longer supported").

## 4. What this decides

- 8c is (b), not (c): lift it (plan must add the always-box bridge plus the bounded-T unbox/box variant). RULES
  section 6 applies: if no lift plan covers 8c, the orchestrator must insert one; the (c) claim has no proof.
- 8e: `private` is (c) with a measured private `constructor-impl`; `internal` is an access-policy (c) that needs the
  orchestrator's confirmation because the JVM form is public.
- 8d (vararg of value class) is (a): kotlinc rejects the source, the mapper refusal is unreachable.
- 8a generic, 8b `$default`, the six member bridges and the three vararg families are all (b) with measured
  descriptors.
