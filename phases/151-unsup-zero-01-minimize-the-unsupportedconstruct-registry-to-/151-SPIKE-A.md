# Spike A: suspend ABI, secondary constructors, alias / Array[?] / @targetName, enum

Evidence only. No `*/src/main/*` change. Probe sources are under `151-spike-a/` (subfolders `suspend`, `ctor`, `alias-array-targetname`, `enum`).

## Toolchain (every ABI fact below is `CI-confirm`)

| Tool | Local version | Pinned |
|------|---------------|--------|
| kotlinc | 2.0.21 (JRE 21.0.11) | 2.4.0 |
| scalac | 3.9.0 | 3.9.0 (same) |
| javap / java | OpenJDK 21.0.11 | CI JDK |
| kotlin stdlib at runtime | 2.0.21 jar | pinned |

All Kotlin-derived descriptors, mangled hashes (`qwCAyIQ`, `twm--No`) and `$default` shapes were measured on kotlinc 2.0.21 and are `CI-confirm`: the lifting plan must commit a `pluginDeriveFixtures` folder that asserts the measured descriptor on the pinned compiler (151-RULES section 5). Scalac results are on the pinned version and need no extra confirmation of the scalac side.

## 1. Suspend ABI (plans 07 and 11)

Probe: `suspend/Probe.kt` (host), `suspend/Gen.java` (ASM generator for the bytecode forwarders Kettle's backing would emit), `suspend/Fwd.scala` (Scala 3 consumer, `-Werror`).

### javap of the host (`javap -p`, kotlinc 2.0.21) [CI-confirm]

```
ProbeKt (top-level)
  public static final Object f(String, int, Continuation<? super String>)
  public static Object f$default(String, int, Continuation, int, Object)
  public static final Object mid(int, String, int, Continuation<? super String>)
  public static Object mid$default(int, String, int, Continuation, int, Object)
  public static final Object g-qwCAyIQ(String, Continuation<? super String>)
  public static final Object h-twm--No(String, int, Continuation<? super String>)
  public static Object h-twm--No$default(String, int, Continuation, int, Object)
M (member)
  public final Object f(String, int, Continuation<? super String>)
  public static Object f$default(M, String, int, Continuation, int, Object)
  public final Object mid(int, String, int, Continuation<? super String>)
  public static Object mid$default(M, int, String, int, Continuation, int, Object)
  public final Object g-qwCAyIQ(String, Continuation<? super String>)
  public final Object h-twm--No(String, int, Continuation<? super String>)
  public static Object h-twm--No$default(M, String, int, Continuation, int, Object)
```

Facts:

- The `Continuation` parameter sits after ALL real parameters and BEFORE the mask and marker: `f$default(a, b, k, mask, marker)`. The return is `Object`.
- `$default` is always `public static` and flagged `ACC_PUBLIC, ACC_STATIC, ACC_SYNTHETIC` (`0x1009`), even for member functions; for members the receiver is the first parameter (`f$default(M, ...)`).
- A value-class parameter erases to its underlying type (`String`) and the function name is mangled with the hash (`g-qwCAyIQ`, `h-twm--No`); the `$default` companion keeps the mangled name plus the `$default` suffix (`h-twm--No$default`). The hash is stable for a given value class descriptor (same `UserId` gives the same suffix on both `g` and `h`).
- Mask semantics: bit i set means parameter i (declaration order, receiver and continuation excluded) takes its default. `f(a)` is mask `2` (b is bit 1). `mid(b = "B")` is mask `5` (a = bit 0, c = bit 2). `mid(5, "B")` is mask `4`. The marker argument is `null`. Non-trailing defaults hold with the same bit rule.
- scalac cannot call `$default` from SOURCE: `p.ProbeKt.f$default(...)` fails with `value f$default is not a member of object p.ProbeKt` (E008), because the member is `ACC_SYNTHETIC` and scalac's classfile reader hides it. This is irrelevant to Kettle's mechanism (the backing forwarder is emitted as bytecode, `INVOKESTATIC` ignores the synthetic flag) but it rules out any "scalac-compiled forwarder source" shape.

### JVM run (kotlin-direct vs Scala consumer through bytecode forwarders)

The forwarders in `suspend/Gen.java` push the real arguments, a zero for every defaulted slot, the continuation, the mask literal and `null`, then `INVOKESTATIC` (or `INVOKEVIRTUAL` for the non-default member forms). A Scala 3 consumer (`-Werror`) calls them with a latch-based runner that handles a genuine `COROUTINE_SUSPENDED` (the extra `slow` probe truly suspends on a background thread).

```
kotlin direct : f:x:3 slow:x:3 f:x:9 mid:1:B:2 mid:5:B:2 g:u h:u:1 h:u:7 mf:x:3 mmid:1:B:2 mmid:5:B:2 mg:u mh:u:1 mh:u:7
scala via fwd : f:x:3 slow:x:3 f:x:9 mid:1:B:2 mid:5:B:2 g:u h:u:1 h:u:7 mf:x:3 mmid:1:B:2 mmid:5:B:2 mg:u mh:u:1 mh:u:7
```

Identical, 14 of 14 results, including the genuinely suspending case.

### Verdicts

- verdict: f (top-level, suspend + default): passes. `f$default(String,int,Continuation,int,Object)Object`, mask 2; JVM output equals Kotlin-direct. CI-confirm.
- verdict: f$default (top-level, mask shapes, non-trailing `mid`): passes. Masks 5 and 4 reproduce Kotlin-direct. A source-level scalac call to `$default` is rejected (synthetic), bytecode `INVOKESTATIC` works. CI-confirm.
- verdict: g (top-level, suspend + value class): passes. Host name `g-qwCAyIQ(String,Continuation)Object`; JVM output equals Kotlin-direct. CI-confirm.
- verdict: h (top-level, suspend + value class + default): passes. Host `h-twm--No$default(String,int,Continuation,int,Object)Object` mask 2 and `h-twm--No(String,int,Continuation)Object` for the explicit form; JVM output equals Kotlin-direct. CI-confirm.
- verdict: f (member): passes. `INVOKESTATIC M.f$default(M,String,int,Continuation,int,Object)`, receiver first; equals Kotlin-direct. CI-confirm.
- verdict: f$default (member, non-trailing `mid`): passes. `M.mid$default(M,int,String,int,Continuation,int,Object)` masks 5 and 4; equals Kotlin-direct. CI-confirm.
- verdict: g (member): passes. `INVOKEVIRTUAL M.g-qwCAyIQ(String,Continuation)Object`; equals Kotlin-direct. CI-confirm.
- verdict: h (member): passes. `M.h-twm--No$default(M,String,int,Continuation,int,Object)` mask 2 and `INVOKEVIRTUAL M.h-twm--No(String,int,Continuation)Object`; equals Kotlin-direct. CI-confirm.

Mechanism for plan 07: the suspend backing must emit `loadArgs ... ; continuation ; mask ; null ; INVOKESTATIC <host>.<name>$default` with the continuation ahead of the mask/marker pair. Mechanism for plan 11: resolve the mangled host name by the erased-descriptor lookup (the hash is not computed; the real class file is searched), exactly as the ordinary forwarder does, then reuse the same suspend ABI tail (`Continuation` last real parameter, `Object` return).

## 2. Secondary-constructor ABI (plan 12)

Probe: `ctor/Lab.kt`, `ctor/C.scala`.

```
class Labeled(val a: Int) { constructor(a: Int, b: Int = 0) : this(a) }
  public Labeled(int)
  public Labeled(int, int)
  public Labeled(int, int, int, kotlin.jvm.internal.DefaultConstructorMarker)   // synthetic mask ctor

class Labeled2(val a: Int, val c: String = "c") { constructor(a: Int, b: Int, c: String = "z") : this(a, c) }
  public Labeled2(int, String)
  public Labeled2(int, String, int, DefaultConstructorMarker)
  public Labeled2(int, int, String)
  public Labeled2(int, int, String, int, DefaultConstructorMarker)
```

Facts:

- The mask constructor appends `(int mask, DefaultConstructorMarker)`; call sites pass `null` for the marker. Unlike `$default` methods, the mask constructor is VISIBLE to scalac source: `new p.Labeled(1, 2, 3, null)` compiles (no error), so a Scala consumer can reach every arity directly.
- Overload resolution follows Kotlin: `Labeled(1)` resolves to the primary (b stays `-1`), `Labeled(1, 2)` to the secondary.
- Scala reaches `Labeled2(a)` (default `c`) only via the mask constructor: `new p.Labeled2(a, null, 2, null)`; `Labeled2(a, b)` via `new p.Labeled2(a, b, null, 4, null)`. Plain `new p.Labeled2(a)` and `new p.Labeled2(a, b)` are E134/E007 errors because Scala does not know the Kotlin defaults.
- A Scala class with a defaulted auxiliary constructor (`def this(a: Int, b: Int = 0) = ...`, a single alternative carrying defaults) compiles under `-Werror` and behaves like Kotlin; a Scala class with explicit auxiliary constructors per arity also compiles.

JVM run, Scala consumer vs Kotlin-direct:

```
kotlin direct: Labeled(1,-1) Labeled(1,2) Labeled2(1,c,-1) Labeled2(1,q,-1) Labeled2(1,z,2) Labeled2(1,w,2)
scala consumer: Labeled(1,-1) Labeled(1,2) Labeled2(1,c,-1) Labeled2(1,q,-1) Labeled2(1,z,2) Labeled2(1,w,2)
                DefAux(1,-1) DefAux(1,2) LabeledS(1,-1) LabeledS(1,2) LabeledS(1,5)
```

- verdict: secondary constructor with defaults: passes. Auxiliary constructors (or companion `apply` overloads) reach each arity; the mask constructor `<init>(..., I, DefaultConstructorMarker)V` is callable from Scala with `null` marker. Mask bit rule as for functions. CI-confirm (kotlinc 2.0.21).
- plan 12: mechanism confirmed. Note the descriptor of the synthetic mask constructor must be located by the real class file, never computed (same rule as the suspend `$default` shapes).

## 3. Generic aliases, `Array[?]`, `@targetName` (plans 06, 08, 15)

Probe: `alias-array-targetname/Lib.scala` (scalac 3.9.0 library), `Cons.scala` (consumer), `N.kt`/`K.scala` (Kotlin names), `Gen2.java`/`B.scala` (bytecode backing for encoded names).

### Generic type aliases (plan 06)

- scalac accepts `type Pair[A] = (A, A)`, `type Box[A] = List[A]`, `type Fn[A, B] = A => B` and the use sites compile and run under `-Werror`; erasure goes through the expansion (`useAlias(scala.Tuple2)`, `useBox(List)`, `useFn(scala.Function1)`).
- TASTY (via `scalac -print-tasty`): a generic alias is `TYPEDEF` whose right-hand side is `LAMBDAtpt` (with `TYPEPARAM` carrying `TYPEBOUNDStpt(Nothing, Any)`) over the `APPLIEDtpt` body. This is the shape the existing Kettle LAMBDAtpt writer targets.
- Existing tests at base commit `1dee3278` (run in an own detached worktree, offline, force36 init script, `:kettle-tasty-emitter:test --tests ...`): `GenericTypeAliasGroundTruthTest` 1/1 PASSED and `GenericTypeAliasShapeAcceptanceTest` 6/6 PASSED. The research note that these were red at base from fixture collapse was NOT reproduced when the two classes run alone; the red state, if it exists, belongs to the full-suite fixture collapse and is a suite-level matter, not a defect of the alias mechanism.
- verdict: generic alias lift (plan 06): mechanism confirmed. The emitter-side writer is proven green; the work is the mapper gate only.

### `Array[?]` (plan 08)

Measured erasure of real scalac 3.9.0 (`javap -p`):

```
def size(a: Array[?]): Int                    -> size(java.lang.Object)         (NOT Object[])
def sizeStar(a: Array[? <: AnyRef]): Int      -> sizeStar(java.lang.Object[])
def sizeBoth(a: Array[? >: Null <: AnyRef])   -> sizeBoth(java.lang.Object[])
```

TASTY of the wildcard argument: `APPLIEDtpt(IDENTtpt Array, TYPEBOUNDStpt(Nothing, Any))` for `Array[?]` and `TYPEBOUNDStpt(Nothing, AnyRef)` for `Array[? <: AnyRef]`. So the wildcard IS a `TYPEBOUNDStpt` as a type argument (the shape plan 08 must pickle). The consumer compiles and runs with `Array("a","b")` (2), `Array(1,2,3)` (3), `Array("a")` through `sizeStar` (1).

- verdict: Array wildcard (plan 08): needs change. The prediction `([Ljava/lang/Object;)I` holds only for the upper-bounded form: Kotlin `Array<*>` erases to `Object[]`, and Scala `Array[?]` erases to plain `Object`, which does NOT match the Kotlin descriptor. The mapping target must be `Array[? <: AnyRef]` (TYPEBOUNDStpt(Nothing, AnyRef)), not the bare `Array[?]`. Kotlin `Array<Int>` is `Integer[]`, a subtype of `Object[]`, so `Array[? <: AnyRef]` still accepts it. CI-confirm for the Kotlin side descriptor.

### `@targetName` with non-identifier strings (plan 15)

scalac accepts `@targetName("parses empty input")`, `@targetName("plus-LRDsOJo")` and `@targetName("a.b")`; TASTY carries the string verbatim (`STRINGconst parses empty input`, `plus-LRDsOJo`, `a.b`). BUT scalac ENCODES the JVM name:

```
parsesEmptyInput  @targetName("parses empty input") -> JVM parses$u0020empty$u0020input
plus              @targetName("plus-LRDsOJo")       -> JVM plus$minusLRDsOJo
dotted            @targetName("a.b")                -> JVM a$u002Eb
```

The consumer call site references the ENCODED name (`invokevirtual lib/Lib$.plus$minusLRDsOJo:(I)I`), never the raw `plus-LRDsOJo`. Kotlin hosts keep the RAW JVM name (`public final int parses empty input()`, `plus-LRDsOJo(int)`), and scalac cannot call those from source (`value plus-LRDsOJo is not a member of object p.N`, E008; likewise the backticked names).

A hand-built bytecode backing (`Gen2.java`) with static methods named by the ENCODED names (`plus$minusLRDsOJo`, `parses$u0020empty$u0020input`) that `INVOKEVIRTUAL` the raw Kotlin names on `p.N.INSTANCE` is callable from a Scala consumer under `-Werror` and returns `2` and `42` on a JVM.

- verdict: non-identifier names (plan 15): needs change versus the prediction "emit `@targetName("<JVM name>")` and the descriptor matches". `@targetName` with the raw JVM string does NOT make the call site reference the raw name: the call site uses the scalac-encoded name. The working mechanism is: pickle the Scala-legal declaration (name or `@targetName` for documentation), and have Kettle's backing class declare the ENCODED JVM name as a forwarder to the raw Kotlin name (the JVM accepts raw `-`/space in method names; only `. ; [ / < >` are illegal). The encoding table (`space -> $u0020`, `- -> $minus`, `. -> $u002E`) must come from scalac's own name encoder, not be hand-rolled. CI-confirm for the Kotlin raw name and hash.

## 4. Enum probes (plan 17)

Probe: `enum/E.kt`, `enum/e*.scala`, `enum/cons*.scala`.

- Empty `enum class Empty` (kotlinc 2.0.21): compiles; `javap` shows `values()` returning `Empty[]`, `valueOf`, `getEntries`, private ctor, `$VALUES`, `$ENTRIES`, and no constants. A Scala consumer reads it fine and `p.Empty.values().length == 0`.
- Scala 3 `enum E` with zero cases: a syntax error, `E145 Enumerations must contain at least one case` (plus `'{' expected, but eof found`). With one case the enum compiles. `class E3 extends java.lang.Enum[E3]` is rejected (`E157 only enums defined with the enum syntax can`).
- Entry body (`A { override fun f() = "a"; fun onlyA() = "onlyA" }`): kotlinc emits `final class p.Mode$A extends p.Mode` with `f()` and `public final onlyA()`; `Mode` itself becomes non-final with a synthetic `Mode(String,int,DefaultConstructorMarker)`. A Scala consumer sees `p.Mode.A` typed as `p.Mode` and `p.Mode.A.f()` returns `a` (virtual dispatch intact), but `p.Mode.A.onlyA()` fails with `value onlyA is not a member of p.Mode` (E008). `getClass.getDeclaredMethods` shows `onlyA` only through reflection.

- verdict: empty enum (plan 17): liftable, but NOT by a plain Scala enum. A Scala 3 `enum` cannot have zero cases, so the empty Kotlin enum must be modelled as one of: a sealed abstract class shape (rejected for java.lang.Enum subclassing as shown), or a Scala-visible declaration that does not claim enum syntax. The class-level Kotlin members (`values()`, `valueOf`) are fully callable from Scala through the real class file, so a backing-only approach (no Scala enum declaration emitted, classfile left as the Kotlin one) is the candidate. This is a (b) shape that needs a design decision in plan 17; measured facts above are `CI-confirm` for the Kotlin descriptor.
- verdict: enum entry body (plan 17): (a) unobservable loss confirmed. The only member that exists solely in the entry body (`onlyA`) is unreachable from Scala without reflection; overrides of members declared on the enum (`f`) dispatch correctly. Stopping the diagnostic is justified; no backing is needed.

## 5. Per-plan mechanism verdicts

| Plan | Lane | Verdict |
|------|------|---------|
| plan 06 | generic TYPE_ALIAS | mechanism confirmed: emitter alias tests (7) are green at base; only the mapper gate remains |
| plan 07 | suspend + default | mechanism confirmed: bytecode `INVOKESTATIC <name>$default(..., Continuation, mask, null)`; continuation precedes mask/marker; receiver first for members; scalac source cannot call `$default` so the backing must be bytecode (it is) |
| plan 08 | `Array<*>` | needs change: use `Array[? <: AnyRef]` (TYPEBOUNDStpt(Nothing, AnyRef)), because bare `Array[?]` erases to `Object` not `Object[]` |
| plan 11 | suspend + value class | mechanism confirmed: mangled host (`g-<hash>`, `h-<hash>$default`) found by erased-descriptor lookup against the real class file; same suspend tail as plan 07 |
| plan 12 | secondary ctor defaults (cited here for completeness) | mechanism confirmed: mask constructor `(..., I, DefaultConstructorMarker)` callable with `null`; Scala auxiliary constructors or companion apply reach each arity |
| plan 15 | NON_IDENTIFIER_NAME | needs change: the call site uses the scalac-ENCODED name, so the backing forwarder must carry the encoded name and call the raw Kotlin name; `@targetName` alone does not match the Kotlin descriptor |
| plan 17 | empty enum / entry body | entry body: (c)-free, unobservable loss, stop reporting; empty enum: (c) candidate pending the plan-17 design decision (Scala enums cannot be empty); orchestrator decision needed |

Open CI-confirm items (each must become a fixture in the lifting plan and be resolved from a green CI run):

1. `f`/`f$default`/`mid$default`/`g`/`h` host descriptors and the hash suffixes `qwCAyIQ`, `twm--No` on kotlinc 2.4.0.
2. Mask constructor descriptors for `Labeled`/`Labeled2` on kotlinc 2.4.0.
3. Raw JVM names `parses empty input`, `plus-LRDsOJo` on kotlinc 2.4.0.
4. `Mode$A` entry-body shape and empty-enum `values()` on kotlinc 2.4.0.
