# Reified type arguments captured by an anonymous superclass

Status: mechanism B is implemented for plain object expressions in top-level reified functions. Tracks [#442](https://github.com/halotukozak-com/kettle/issues/442).

Related: [`../guide/unsupported-constructs.md`](../guide/unsupported-constructs.md) (the `REIFIED_TYPE_PARAMETER` refusal), [`architecture.md`](architecture.md).

## Problem

Kodein's `bindSingleton`, `bindEagerSingleton`, `bindSingletonOf` and `instance` are `inline` functions with a
`reified` type parameter. Each one builds an anonymous `TypeReference<T>` and reads the type back from the class's
generic superclass:

```java
// org.kodein.type.TypeReference (kaverit-jvm 2.14.0), decompiled with javap -c
public TypeReference() {
    Type t = this.getClass().getGenericSuperclass();          // reads the Signature attribute
    this.superType = ((ParameterizedType) t).getActualTypeArguments()[0];
}
```

Kotlin writes one such class per call site, with the reified `T` already substituted. The class kotlinc keeps for
Java interop is `BindSingletonKt$singleton$$inlined$generic$1 extends TypeReference<T>`, and its `Signature`
attribute still holds the type variable `T`. A Scala caller cannot make kotlinc inline the body, and a replayed
copy of the method cannot carry the type the Scala caller chose.

The existing `using ClassTag[T]` variant (see `ReifiedClassVariantRewriter`) does not help here: a `ClassTag` is the
erasure, so `List[String]` becomes `List`, and a `TypeReference` needs the full parameterized type. The same shape
applies to Jackson's `TypeReference<T>` and to any library that subclasses a generic class to capture a type.

## Measurements

Everything below ran with Scala CLI 1.16.0 on Scala 3.9.0, JDK 21, against the real jars in the Gradle cache
(`kodein-di-jvm` 7.33.0, `kaverit-jvm` 2.14.0, `kotlin-stdlib` 2.3.21). The script is in the appendix.

```bash
D=~/.gradle/caches/modules-2/files-2.1
scala-cli run proto.sc \
  --jar $D/org.kodein.di/kodein-di-jvm/7.33.0/91c8f5d4f04c3dc6090275351063db8f81a0e451/kodein-di-jvm-7.33.0.jar \
  --jar $D/org.kodein.type/kaverit-jvm/2.14.0/cff873ffc3367ab09e1bc6eb231ddfa09fb1b673/kaverit-jvm-2.14.0.jar \
  --jar $D/org.jetbrains.kotlin/kotlin-stdlib/2.3.21/a2ee2c4e220fee522f0451b723bab2a43f3481a7/kotlin-stdlib-2.3.21.jar
```

Output, verbatim (the bound type is read back from `DI.container.tree.bindings`):

```text
E1 as-compiled call (method is ACC_SYNTHETIC, so scalac cannot even name it; reflection used):
  threw java.lang.UnsupportedOperationException: This function has a reified type parameter and thus can only be inlined at compilation time, not called directly.
E2 inline forwarder, concrete types:
  bound types: scala.collection.immutable.Map<kotlin.String, scala.collection.immutable.List<kotlin.Any>>, scala.collection.immutable.List<kotlin.String>, kotlin.String
E3 using-given forwarder, concrete types:
  bound types: kotlin.Array<kotlin.String>, scala.Option<kotlin.Any>
E4 inline inside a generic def (T abstract):
  bound types: kotlin.Any
E5 ClassTag[List[String]] = scala.collection.immutable.List
E6 runtime subclass with Signature attribute: java.util.List<java.lang.String>
E7 tokenOf[List[Int]]  = JVMParameterizedTypeToken scala.collection.immutable.List<java.lang.Object>
E7 tokenOf[List[Long]] = scala.collection.immutable.List<java.lang.Object>
E7 List[Int] == List[Long] token: true
E7 List[String] == List[String] token: true
E8 original anon class generic superclass: org.kodein.type.TypeReference<T>
E8 replay[Map[String, List[String]]] -> scala.collection.immutable.Map<java.lang.String, scala.collection.immutable.List<java.lang.String>>
E8 replay[Option[java.util.List[String]]] -> scala.Option<java.util.List<java.lang.String>>
E9 E2 inline new TypeReference          3372 ns/call
E9 E8 cloned hidden class             150587 ns/call
```

What this shows:

- E1: the compiled method is `ACC_SYNTHETIC` (javap flags `0x1019`), so scalac does not list it as a member, and
  invoking it by reflection throws. Calling the compiled bytes is not an option.
- E2, E3: a Scala `inline` forwarder, or an `inline given` behind a `using` clause, makes scalac write the anonymous
  `TypeReference[T]` at the call site with the concrete type in its `Signature`, and the real Kodein
  `Singleton` binding is keyed by that type.
- E4: inside a generic method with an abstract `T`, the same inline code silently produces `kotlin.Any`. There is no
  error; the caller gets a binding under the wrong key.
- E5: `ClassTag` carries only the erasure.
- E6, E8: a class generated or cloned at run time with a rewritten `Signature` attribute makes
  `getGenericSuperclass` answer the new type. E8 does this to the real Kodein anonymous class, so no Kodein code is
  involved: only the anonymous class's own bytes and a captured `java.lang.reflect.Type`.
- E7: Scala erases a primitive type argument to `Object` in the `Signature` attribute, so `List[Int]` and `List[Long]`
  produce equal tokens. Kotlin's `List<Int>` and `List<Long>` differ. Every mechanism that reads a Scala-written
  `Signature` inherits this.
- E9: the inline capture costs about 3 microseconds per call, the hidden-class clone about 150 microseconds
  (uncached, 20000 calls after 2000 warm-up calls, one run on one machine). The clone result can be cached per
  `(class, type)`.

## Candidate mechanisms

### A. Emit an `inline` forwarder (call-site capture, compile time)

Kettle would emit `inline def bindSingleton[T](...)` whose body contains `new TypeReference[T] {}`, the shape of E2.

- Measured: works in Scala source (E2).
- Assumed, not measured: that Kettle's TASTy emitter can write an `inline` definition with an inlinable body. The
  emitter writes signatures and delegates bodies to the class files, so it has no tree for the body; the anonymous
  class would also have to be re-expressed as Scala source. This needs library-specific knowledge of which
  superclass to instantiate.
- Verdict: works, but it is library-specific code per superclass, which #442 rules out.

### B. Capture the type with a `using` given, replay the original anonymous class with a rewritten `Signature` (implemented)

1. `kettle-runtime` ships a small class `Capture[T]` with an `inline given`, which makes scalac write
   `new Capture[T] {}` at the call site. Its generic superclass is the full type (E8 reads it).
2. Kettle derives a variant of the Kotlin method that takes `using Capture[T]`, the way the `ClassTag` variant
   already works.
3. In the variant's bytecode, `new X$inlined$generic$N()` is replaced by a call that clones `X` with its `Signature`
   rewritten to `<superclass><captured type>` and instantiates the clone. `AnonymousClassCloner` already clones
   anonymous classes for the `ClassTag` variant.

- Measured: steps 1 and 3 on the real Kodein anonymous class (E8): `TypeReference` returns
  `Map<String, List<String>>` for a Scala `Map[String, List[String]]`.
- Measured cost: 150 microseconds per uncached clone (E9). The implementation caches the copy for each
  `(class, captured type)`.
- Measured in the implementation, with consumer fixtures against the real kodein-di 7.33.0 jar: the bytecode
  rewrite inside `ReifiedClassVariantRewriter` (`new X; dup; invokespecial X.<init>()V` becomes a call to
  `CapturedClasses.instantiate(capture, X.class)` cast to the superclass); the `using Capture[T]` clause in emitted
  TASTy, in the place of the `ClassTag` clause and in the sidecar; the `$default` bridge. `bindSingleton`,
  `bindEagerSingleton`, the creator-only `bindSingletonOf` and `instance` (on `DirectDIAware`) bind and retrieve
  under the full Scala type: `Map<kotlin.String, scala.collection.immutable.List<kotlin.String>>`.
- Measured: a call from a generic method with no `ClassTag[T]` does not compile, and with `[T: ClassTag]` it fails at
  run time with `cannot capture the abstract type T` instead of binding under `kotlin.Any`.
- Not measured: the module system (the copy is defined through `privateLookupIn` on the original class, which works
  on the class path and would need the package opened under JPMS), the instance members of `DIAware` (the
  `LazyDelegate` overloads of `instance`), and the author-side plugin, which still refuses such a function.
- Not supported: an anonymous class with constructor arguments, state or interfaces; a function with more than one
  reified parameter (the arity-1 and higher `bindSingletonOf`, which also instantiate such classes inside lambda
  classes that are cloned); a member or `suspend` host. These keep their refusal.
- Measured: the emitter does not need to write an `inline` definition with a body, the assumption mechanism A
  rests on. The variant is an ordinary method; only the `Capture` given is inline, and it lives in `kettle-runtime`.
- Library-agnostic: nothing names Kodein or `TypeReference`; the trigger is an anonymous class whose superclass
  type argument is a reified parameter, which the rewriter can see.

### C. Runtime-generated subclass of the superclass (no clone of the original)

Generate a fresh subclass of `TypeReference` with a `Signature` attribute from a runtime `Type` (E6).

- Measured: works when the superclass is open (E6).
- Fails when the anonymous class is `final` or has captured state, and it ignores whatever the original body did.
  It also needs the same captured `Type` as B, so it is B with less fidelity.
- Verdict: dominated by B.

### Not viable alone: `ClassTag`

E5. Kept as a baseline only.

## Open limits that no mechanism removes

- E7: a primitive type argument is `Object` in a Scala-written `Signature`, so `List[Int]` and `List[Long]` map to one
  key. Kotlin keeps them apart.
- E4: a call from a generic method with an abstract `T` captures `Any` without an error in the inline forwarder of E2.
  With mechanism B the given needs a `ClassTag[T]`, so the call does not compile without one, and with one the type
  variable reaches the runtime, which refuses it (measured, see the implementation fixtures).
- The runtime writes classes, arrays, parameterized types and wildcards into the `Signature`; a type variable is
  refused.

## Decision

Mechanism B, as implemented. Mechanism A is rejected as library-specific, C as dominated by B.

- `kettle-runtime` holds `Capture[T]` and `CapturedClasses`. The runtime rewrites the `Signature` attribute by
  appending a constant pool entry, so it needs no ASM.
- The metadata front end marks a reified parameter as captured when the host instantiates a class of its own that
  `CapturedSuperclass` accepts, and the function has exactly one reified parameter. The mapper then signs the
  variant with `using Capture[T]` for a top-level, non-`suspend` function without value classes.
- The rewriter keeps the evidence in a local of its own, as it does for a `KType`, and derives the raw class from
  `Capture.runtimeClass`.
- Nothing in the mechanism names Kodein or `TypeReference`.

## Appendix: prototype

`proto.sc`, run with the command above (Scala CLI 1.16.0, Scala 3.9.0).

```scala
//> using scala 3.9.0
//> using dep org.ow2.asm:asm:9.11.1

import org.kodein.di.*
import org.kodein.di.bindings.*
import org.kodein.`type`.*
import kotlin.jvm.functions.Function1
import java.lang.reflect.Type

def keys(di: DI): String =
  import scala.jdk.CollectionConverters.*
  di.getContainer.getTree.getBindings.keySet.asScala.map(_.getType.toString).mkString(", ")

def build(init: DI.Builder => Unit): DI =
  DI.Companion.invoke(false, new Function1[DI.MainBuilder, kotlin.Unit]:
    def invoke(b: DI.MainBuilder): kotlin.Unit = { init(b); kotlin.Unit.INSTANCE })

def fn[T](v: => T): Function1[NoArgBindingDI[?], T] = new Function1[NoArgBindingDI[?], T]:
  def invoke(x: NoArgBindingDI[?]): T = v

// --- Experiment 1: call the compiled Kotlin function as is
println("E1 as-compiled call (method is ACC_SYNTHETIC, so scalac cannot even name it; reflection used):")
try
  val di = build(b => classOf[BindSingletonKt].getMethods.find(m => m.getName == "bindSingleton" && m.getParameterCount == 5).get.invoke(null, b, null, null, java.lang.Boolean.FALSE, fn("hi")))
  println("  bound types: " + keys(di))
catch case t: Throwable => { val c = Option(t.getCause).getOrElse(t); println("  threw " + c.getClass.getName + ": " + c.getMessage) }

// --- Experiment 2: inline forwarder, the anonymous TypeReference is made at the call site
inline def tokenOf[T]: TypeToken[T] =
  TypeTokensJVMKt.typeToken(new TypeReference[T] {}.getSuperType).asInstanceOf[TypeToken[T]]

inline def bindSingletonInline[T](b: DI.Builder)(inline v: T): Unit =
  val ws: DI.BindBuilder.WithScope[Object] = b
  b.Bind(null, null, new Singleton[Object, T](ws.getScope, ws.getContextType, ws.getExplicitContext, tokenOf[T], null, false, fn(v)))

println("E2 inline forwarder, concrete types:")
val d2 = build { b =>
  bindSingletonInline[String](b)("hi")
  bindSingletonInline[List[String]](b)(List("a"))
  bindSingletonInline[Map[String, List[Int]]](b)(Map.empty)
}
println("  bound types: " + keys(d2))

// --- Experiment 3: inline given, forwarders keep the Kotlin signature plus a using clause
trait TT[T](val token: TypeToken[T])
object TT:
  inline given derived[T]: TT[T] = new TT[T](tokenOf[T]) {}

def bindWith[T](b: DI.Builder)(v: T)(using tt: TT[T]): Unit =
  val ws: DI.BindBuilder.WithScope[Object] = b
  b.Bind(null, null, new Singleton[Object, T](ws.getScope, ws.getContextType, ws.getExplicitContext, tt.token, null, false, fn(v)))

println("E3 using-given forwarder, concrete types:")
val d3 = build { b =>
  bindWith[Option[Int]](b)(Some(1))
  bindWith[Array[String]](b)(Array("x"))
}
println("  bound types: " + keys(d3))

// --- Experiment 4: a generic caller without a given for T (type variable)
def generic[T](b: DI.Builder, v: T) = bindSingletonInline[T](b)(v)
println("E4 inline inside a generic def (T abstract):")
val d4 = build(b => generic[String](b, "s"))
println("  bound types: " + keys(d4))

// --- Experiment 5: ClassTag keeps only the erasure
import scala.reflect.ClassTag
println("E5 ClassTag[List[String]] = " + summon[ClassTag[List[String]]])

// --- Experiment 6: runtime-generated subclass from a Type that is known at run time
import java.lang.invoke.MethodHandles
def sub(sig: String): Type =
  val cw = new org.objectweb.asm.ClassWriter(0)
  cw.visit(org.objectweb.asm.Opcodes.V17, org.objectweb.asm.Opcodes.ACC_PUBLIC, "Sub", sig, "org/kodein/type/TypeReference", null)
  val mv = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)
  mv.visitCode(); mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 0)
  mv.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL, "org/kodein/type/TypeReference", "<init>", "()V", false)
  mv.visitInsn(org.objectweb.asm.Opcodes.RETURN); mv.visitMaxs(1, 1); mv.visitEnd(); cw.visitEnd()
  val cls = MethodHandles.lookup().defineHiddenClass(cw.toByteArray, true).lookupClass()
  cls.getDeclaredConstructor().newInstance().asInstanceOf[TypeReference[?]].getSuperType
println("E6 runtime subclass with Signature attribute: " + sub("Lorg/kodein/type/TypeReference<Ljava/util/List<Ljava/lang/String;>;>;"))

// --- Experiment 7: do primitive type arguments stay distinguishable?
println("E7 tokenOf[List[Int]]  = " + tokenOf[List[Int]].getClass.getSimpleName + " " + tokenOf[List[Int]].asInstanceOf[JVMTypeToken[?]].getJvmType)
println("E7 tokenOf[List[Long]] = " + tokenOf[List[Long]].asInstanceOf[JVMTypeToken[?]].getJvmType)
println("E7 List[Int] == List[Long] token: " + (tokenOf[List[Int]] == tokenOf[List[Long]]))
println("E7 List[String] == List[String] token: " + (tokenOf[List[String]] == tokenOf[List[String]]))

// --- Experiment 8: library-agnostic. The capture is a plain Scala class; the replay clones a REAL Kodein anonymous class
// (generic$1 of bindSingleton) with its Signature attribute rewritten to the captured type.
import java.lang.reflect.{ParameterizedType, WildcardType}
import org.objectweb.asm.{ClassReader, ClassVisitor, ClassWriter, Opcodes}

abstract class Capture[T]:
  def tpe: Type = getClass.getGenericSuperclass.asInstanceOf[ParameterizedType].getActualTypeArguments()(0)
object Capture:
  inline given derived[T]: Capture[T] = new Capture[T] {}

def sigOf(t: Type): String = t match
  case c: Class[?] => "L" + c.getName.replace('.', '/') + ";"
  case p: ParameterizedType => "L" + p.getRawType.asInstanceOf[Class[?]].getName.replace('.', '/') + "<" + p.getActualTypeArguments.map(sigOf).mkString + ">;"
  case other => throw new IllegalArgumentException("unsupported " + other)

def cloneWith(anon: Class[?], t: Type): AnyRef =
  val bytes = anon.getClassLoader.getResourceAsStream(anon.getName.replace('.', '/') + ".class").readAllBytes()
  val cw = new ClassWriter(0)
  new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9, cw):
    override def visit(v: Int, a: Int, n: String, sig: String, sup: String, itf: Array[String]): Unit =
      super.visit(v, a & ~Opcodes.ACC_FINAL, n, "L" + sup + "<" + sigOf(t) + ">;", sup, itf)
  , 0)
  val lk = MethodHandles.privateLookupIn(anon, MethodHandles.lookup())
  lk.defineHiddenClass(cw.toByteArray, true).lookupClass().getDeclaredConstructor().newInstance().asInstanceOf[AnyRef]

val anon = Class.forName("org.kodein.di.BindSingletonKt$singleton$$inlined$generic$1")
def replay[T](using c: Capture[T]): String = cloneWith(anon, c.tpe).asInstanceOf[TypeReference[?]].getSuperType.toString
println("E8 original anon class generic superclass: " + anon.getGenericSuperclass)
println("E8 replay[Map[String, List[String]]] -> " + replay[Map[String, List[String]]])
println("E8 replay[Option[java.util.List[String]]] -> " + replay[Option[java.util.List[String]]])

def time(label: String)(f: => Unit): Unit =
  (1 to 2000).foreach(_ => f)
  val t0 = System.nanoTime; (1 to 20000).foreach(_ => f); println(f"E9 $label%-28s ${(System.nanoTime - t0) / 20000.0}%.0f ns/call")
time("E2 inline new TypeReference")(tokenOf[Map[String, List[String]]])
time("E8 cloned hidden class")(replay[Map[String, List[String]]])
```
