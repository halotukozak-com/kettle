# Stack Research

**Domain:** Kotlin-suspend-function-to-Scala-3-TASTY ABI mapping (Kettle v1.7, "Level 1" scope)
**Researched:** 2026-09-23
**Confidence:** HIGH — every ABI/bytecode claim below was verified against the REAL pinned toolchain
(`kettleKotlinVersion=2.4.0`, real `kotlin-stdlib-2.4.0.jar` decompiled with `javap`, a real Kotlin source
file compiled with the exact pinned `kotlin-compiler-2.4.0.jar`) and against the REAL Scala 3 compiler
source checked out locally at `/Users/bartlomiejkozak/IdeaProjects/scala3/scala3` (`dotty.tools.tasty.
TastyFormat`, `TreePickler.scala`, `TreeUnpickler.scala`) — not training-data recall. Design/integration
recommendations that go beyond directly-observed facts are marked MEDIUM and flagged as needing a
dedicated ground-truth spike in-phase.

## Zero new external dependencies needed

The entire Level-1 suspend-function ABI is expressible with types ALREADY on Kettle's classpath. No new
Maven coordinate is required for `kettle-mapper`/`kettle-tasty-emitter`/either front-end. Only
`kettle-runtime` (a new module) needs a dependency graph at all, and it needs exactly one: `kotlin-stdlib`.

### Core Technologies (already pinned, reused unchanged)

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| `org.jetbrains.kotlin:kotlin-stdlib` | **2.4.0** (`gradle.properties: kettleKotlinVersion`) | Source of `kotlin.coroutines.Continuation`, `kotlin.coroutines.intrinsics.IntrinsicsKt` (`COROUTINE_SUSPENDED`), `kotlin.coroutines.EmptyCoroutineContext`, `kotlin.Result` — the real classfiles Kettle must reference, not reimplement | Already a Kettle production/test dependency (drives `kettleKotlinVersion`'s 4 lockstep roles per `VERSCFG-02`); the suspend ABI is a stdlib/compiler-backend contract, not a separate library |
| `org.scala-lang:tasty-core_3` | **3.8.4** (pinned independently, `libs.versions.toml`) | Buffer/tag/hash TASTY primitives `kettle-tasty-emitter` picks bytes with | Already confirmed to carry `ORtype` (tag 167) — the union-type TASTY tag this milestone needs — with no version bump required (see TASTY section below) |
| `ch.epfl.scala:tasty-query_3` | **1.9.0** | Real-oracle stdlib-symbol resolution in `kettle-tasty-emitter` | Unaffected by this milestone — `Continuation`/`COROUTINE_SUSPENDED` are resolved as ordinary external Kotlin classfile references, the same mechanism already used for every other unmapped `kotlin.*` type (see Integration section) |
| Kotlin Gradle Plugin / `kotlin-compiler` | **2.4.0** | Compiles Kettle itself + drives the compiler-plugin front-end and `kctfork`-based acceptance tests | Real-compiled-and-decompiled in this research (see ABI section) — confirms the suspend ABI shape is unchanged on the exact pinned version, not merely "known to be stable since 1.3" |

**No `kotlinx-coroutines-core` dependency anywhere.** Confirmed nothing in the real, pinned-2.4.0
`kotlin.coroutines.*`/`kotlin.coroutines.intrinsics.*`/`kotlin.coroutines.jvm.internal.*` packages needs it
— `Continuation`, `CoroutineContext`, `EmptyCoroutineContext`, `IntrinsicsKt`/`COROUTINE_SUSPENDED`, and
`Result` are ALL plain `kotlin-stdlib` classes. `kotlinx-coroutines-core`'s own `CoroutineScope`/
`Dispatchers`/`launch`/`async`/`Flow` are a separate, unrelated library the milestone brief explicitly
excludes — do not add it to `kettle-runtime`, `kettle-mapper`, or any test fixture for this milestone.

### Supporting Libraries — new `kettle-runtime` module only

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `org.jetbrains.kotlin:kotlin-stdlib` | 2.4.0 (match `kettleKotlinVersion`) | `kettle-runtime`'s ONLY real dependency — needed to literally implement `kotlin.coroutines.Continuation` and call `IntrinsicsKt.getCOROUTINE_SUSPENDED()` | Always — `kettle-runtime` cannot exist without it |
| Scala 3 standard library (`scala3-library_3`) | whatever `kettleScalaLtsVersion`/`kettleScalaLatestVersion` resolves | `scala.concurrent.{Future, Promise, ExecutionContext}` for the ergonomic adapter | Always — already implicit for any Scala 3 module |

`kettle-runtime` must be a **hand-written Scala 3 module, compiled by real `scalac`** (like every other
Kettle-consumer-facing artifact users link against) — **not** something `kettle-tasty-emitter` derives or
picks TASTY for. This matters concretely for the union-type sentinel (see "Sentinel typing" below): an
`opaque type` is only representable by running it through a real Scala 3 typer/pickler; Kettle's own
hand-rolled `Scala3TreePickler` has no opaque-type-definition support and does not need one — it only ever
needs to *reference* `kettle.runtime.*` types from the outside, which is byte-for-byte the same external-
type-reference mechanism already used for `scala.deriving.Mirror`, `java.lang.Object`, etc.

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| Real pinned `kotlin-compiler-2.4.0.jar` (headless `K2JVMCompiler`, no Gradle) | Ground-truthing exact suspend-fn ABI per Kotlin version | Runnable directly: `java -cp kotlin-compiler-embeddable-2.4.0.jar:kotlin-stdlib-2.4.0.jar:kotlin-reflect-<any>.jar:kotlinx-coroutines-core-jvm-<any>.jar:annotations-<any>.jar org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -d out src.kt -classpath kotlin-stdlib-2.4.0.jar -no-reflect`. The `kotlinx-coroutines-core`/`annotations` jars on that command line are load-bootstrap-only requirements of the CLI's own IntelliJ-platform `CoreApplicationEnvironment` init (extension-point registration touches those classes even for a coroutine-free source file) — they are NOT linked into the produced `.class` output and are NOT a Kettle production dependency. Useful for a future `ContinuationGroundTruthTest`-style spike test mirroring `ContextParameterGroundTruthTest`/`EnumGroundTruthTest`. |
| `javap -p -s -v` against real `kotlin-stdlib-2.4.0.jar` classes | Verifying exact JVM descriptors/`Signature` attributes | Already used in this research to confirm `Continuation`, `IntrinsicsKt__IntrinsicsKt`, `CoroutineSingletons`, `Result`, `EmptyCoroutineContext` shapes below |
| Real `dotc` source at `/Users/bartlomiejkozak/IdeaProjects/scala3/scala3` | TASTY grammar/unpickler ground-truth | `tasty/src/dotty/tools/tasty/TastyFormat.scala` (grammar + `isTypeTreeTag`), `compiler/src/dotty/tools/dotc/core/tasty/{TreePickler,TreeUnpickler}.scala` — same discipline v1.4's A1FIX-01 used for the `APPLIEDtpt`/`APPLIEDtype` bug; reused directly here to de-risk `ORtype` emission before any code is written |

## Ground truth 1: the real compiled JVM ABI of a Kotlin `suspend fun` (pinned Kotlin 2.4.0)

Compiled for real, with the exact pinned `kotlin-compiler-2.4.0.jar`, then decompiled with `javap`:

```kotlin
suspend fun plainSuspend(x: Int): String { ... }
suspend fun <T> identitySuspend(x: T): T = x
suspend fun String.extSuspend(): Int = this.length
interface Fetcher { suspend fun fetch(id: Int): String }
class Foo { suspend fun memberSuspend(y: Int): Boolean { ... } }
```

produces:

```
public static final java.lang.Object plainSuspend(int, kotlin.coroutines.Continuation<? super java.lang.String>);
  descriptor: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;

public static final <T> java.lang.Object identitySuspend(T, kotlin.coroutines.Continuation<? super T>);
  descriptor: (Ljava/lang/Object;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;

public static final java.lang.Object extSuspend(java.lang.String, kotlin.coroutines.Continuation<? super java.lang.Integer>);
  descriptor: (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;

public abstract java.lang.Object fetch(int, kotlin.coroutines.Continuation<? super java.lang.String>);  // interface member
  descriptor: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;

public final java.lang.Object memberSuspend(int, kotlin.coroutines.Continuation<? super java.lang.Boolean>);  // class member
  descriptor: (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
```

**Confirmed rules (HIGH confidence, directly observed, generalize across arity/genericity/receiver/
member/interface/return-type-including-`Unit`):**

1. Every real parameter (and, for an extension function, the receiver as a leading ordinary parameter —
   consistent with how `IrModuleExtractor`/`MetadataMemberExtractor` already treat receivers) comes FIRST,
   in declared order, unchanged.
2. Exactly ONE synthetic trailing parameter is appended LAST: `kotlin.coroutines.Continuation<? super R>`,
   where `R` is the function's own DECLARED Kotlin return type (substituted through the function's own type
   parameters when generic — confirmed by `identitySuspend`'s `Continuation<? super T>`). A `Unit`-returning
   suspend fun still gets `Continuation<? super Unit>`.
3. The method's real JVM/erased return type is UNCONDITIONALLY `java.lang.Object` — never the declared
   return type — regardless of arity, genericity, or whether the function is a top-level function, an
   extension function, a class member, or an interface's abstract member.
4. This `Object` return value is EITHER the real return value `R` (boxed if a JVM primitive) OR the
   `COROUTINE_SUSPENDED` sentinel (see Ground truth 2) — the caller (in real Kotlin bytecode: the
   containing suspending caller's own generated state machine) is contractually required to compare the
   returned reference against the sentinel before treating it as a real `R`.

**Root cause, verified against real dotc-equivalent Kotlin compiler source** (`kotlin-compiler-2.4.0-
sources.jar`, `org/jetbrains/kotlin/backend/jvm/lower/AddContinuationLowering.kt`): this transform is an
internal `FileLoweringPass` in `org.jetbrains.kotlin.backend.jvm.lower`, i.e. a **JVM backend lowering
pass**, not part of Fir2Ir. The pass's own source comment states the transform literally:

```
// Transform `suspend fun foo(params): RetType` into `fun foo(params, $completion: Continuation<RetType>): Any?`
```

with `returnType = context.irBuiltIns.anyNType` (`Any?`, erasing to `Object`) and
`continuationType = context.symbols.continuationClass.typeWith(returnType)` (i.e. `Continuation<RetType>`,
substituted through any type-parameter map).

**This is the single most important architectural finding for this milestone**: `IrModuleExtractor`'s own
KDoc already states it runs `IrGenerationExtension.generate` — "after Fir2Ir and BEFORE any JVM lowering."
`AddContinuationLowering` is exactly one of those later JVM lowerings. **Neither front-end can "read" the
real ABI off the IR/metadata it already has — both must SYNTHESIZE it**:

- **`kettle-compiler-plugin` (`IrModuleExtractor`)**: at extraction time, `IrSimpleFunction.isSuspend` is
  `true`, but `.parameters` does NOT yet contain the synthetic `Continuation` parameter and `.returnType`
  is still the plain declared type (`String`, not `Object`). The extractor must read `isSuspend` (trivial —
  the accessor already exists, confirmed by grep: zero current reads anywhere in the repo) and hand the
  mapper the UNCHANGED declared signature plus the flag; the ABI transform (append `Continuation<R>`, box
  return as the union) belongs in `kettle-mapper`, computed mechanically from that flag — never attempted
  as an IR read.
- **`kettle-metadata-frontend` (`MetadataMemberExtractor`)**: `KmFunction.isSuspend` is real and readable
  (accessor confirmed to exist via `kotlin.metadata` import surface already in the file), but `KmFunction`
  models the Kotlin-LANGUAGE-level declaration (mirrors `@Metadata`, which is itself written from the SAME
  pre-lowering shape) — it does NOT carry a synthetic `Continuation` parameter either. Same synthesis
  requirement applies. **Optional cross-check available only on this path** (not required for Level 1, but
  worth flagging): unlike the compiler-plugin path, a real compiled `.class` already exists here, so ASM
  could independently read the REAL trailing-`Continuation`-parameter descriptor off the actual method and
  assert it agrees with the mechanically-synthesized one — useful as a differential-equivalence check
  (mirroring `EXTRACT-01`'s own IR-vs-metadata oracle pattern) but not a substitute for synthesis, since the
  compiler-plugin path has no classfile to read at all.

## Ground truth 2: `Continuation`, `COROUTINE_SUSPENDED`, and `Result` — real JVM signatures (pinned 2.4.0)

Decompiled directly from `kotlin-stdlib-2.4.0.jar` (`kotlin/coroutines/Continuation.class`,
`kotlin/coroutines/intrinsics/{IntrinsicsKt,IntrinsicsKt__IntrinsicsKt,CoroutineSingletons}.class`,
`kotlin/coroutines/EmptyCoroutineContext.class`, `kotlin/Result{,$Failure}.class`):

```
public interface kotlin.coroutines.Continuation<T extends java.lang.Object>
  Signature: <T:Ljava/lang/Object;>Ljava/lang/Object;      // major version 52 (Java 8) classfile
  public abstract kotlin.coroutines.CoroutineContext getContext();
    descriptor: ()Lkotlin/coroutines/CoroutineContext;
  public abstract void resumeWith(java.lang.Object);
    descriptor: (Ljava/lang/Object;)V
```

- `Continuation<T>` is INVARIANT at the raw JVM signature level (plain Java generics, no declaration-site
  variance exists in bytecode) — Kotlin's own source-level `in T` contravariance is a front-end-only
  concept; each real USE of `Continuation<...>` in another method's signature carries a `? super T`
  use-site wildcard instead (seen throughout Ground truth 1), but the interface DECLARATION itself is
  plain `<T>`. Consequence: Kettle should reference it as a plain, non-wildcarded `Continuation[T]` type
  argument from generated Scala 3 — simpler and more directly usable by a caller than trying to encode a
  wildcard, and the JVM only cares about the erased descriptor (`Lkotlin/coroutines/Continuation;`) at the
  actual call site anyway.
- `resumeWith(Object)`'s parameter is **not `kotlin.Result<T>`** at the JVM level — `kotlin.Result<T>` is
  itself a Kotlin *inline value class* wrapping one `private final Object value` field (confirmed:
  `Result.box-impl`/`Result.unbox-impl`/`Result.constructor-impl` all operate on a bare `Object`, per real
  `kotlin/Result.class`). It therefore erases at every call boundary to that raw `Object`. A caller of
  `resumeWith` receives, directly, EITHER the real success value `T` (bare, unwrapped) OR an instance of
  `kotlin.Result$Failure` (a real, distinct, public class wrapping `public final java.lang.Throwable
  exception`) if the coroutine failed. This is the exact, load-bearing mechanism `kettle-runtime`'s adapter
  must implement (see below) — there is no `kotlin.Result` object to unwrap generically; it's an
  `instanceof kotlin.Result$Failure` check.
- `COROUTINE_SUSPENDED` is **not a constant field of `IntrinsicsKt`** — it is a top-level Kotlin `val`,
  compiled to a static getter `getCOROUTINE_SUSPENDED(): Object` on
  `kotlin.coroutines.intrinsics.IntrinsicsKt__IntrinsicsKt` and reachable through the JVM multi-file-class
  facade `kotlin.coroutines.intrinsics.IntrinsicsKt` (`IntrinsicsKt extends IntrinsicsKt__IntrinsicsKt`,
  the SAME `@JvmMultifileClass`/`@JvmName` merging mechanism `MULTIFILE-01` (v1.4, Phase 33) already taught
  Kettle to replicate for `kotlinx-datetime`). The real call from Scala/Java is simply
  `kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()`, returning plain `Object` (no
  generic signature at all on that getter — the sentinel has NO nominal type of its own at the JVM level;
  see "Sentinel typing" below). The runtime VALUE returned is the `COROUTINE_SUSPENDED` entry of a real,
  private 3-value Kotlin enum (`kotlin.coroutines.intrinsics.CoroutineSingletons`: `COROUTINE_SUSPENDED`,
  `UNDECIDED`, `RESUMED`) — reference-identity comparison (`eq`) is the correct and only correct test.
- `kotlin.coroutines.EmptyCoroutineContext.INSTANCE` (`public static final EmptyCoroutineContext INSTANCE`)
  is the real, zero-dependency, always-correct value for `getContext()` in a Level-1 adapter — Level 1 does
  no dispatcher/interceptor/structured-concurrency work, so an empty context is honest, not a placeholder
  hack.

## Ground truth 3: TASTY encoding for the union return type and the `using` clause

### Union type (`T | COROUTINE_SUSPENDED`-shaped return)

Verified directly against real `dotc` source (not the TASTY spec doc, the actual pickler/unpickler code):

- `dotty.tools.tasty.TastyFormat` (`tasty/src/dotty/tools/tasty/TastyFormat.scala:180`): `ORtype` is tag
  **167**, grammar `ORtype Length left_Type right_Type -- left | right`. It is a **pure semantic Type
  production** — the grammar's separate "type trees" section (`IDENTtpt`/`SELECTtpt`/`SINGLETONtpt`/
  `REFINEDtpt`/`APPLIEDtpt`/`LAMBDAtpt`/`TYPEBOUNDStpt`/`ANNOTATEDtpt`/`MATCHtpt`/`BYNAMEtpt`) has **no**
  `ORtpt` counterpart — unlike `APPLIEDtype`(161)/`APPLIEDtpt`(162), which the pickler had to disambiguate
  by POSITION (`A1FIX-01`, v1.4), there is only ONE `OrType` tag, ever.
- `TreePickler.pickleType` (real `dotc` source, line ~294): `case tpe: OrType => writeByte(ORtype);
  withLength { pickleType(tpe.tp1, richTypes); pickleType(tpe.tp2, richTypes) }` — confirms both branches
  are recursively emitted through the SAME semantic `pickleType` function, i.e. both `left_Type` and
  `right_Type` must themselves be written in SEMANTIC form (the same `semantic = true` tag family Kettle's
  `appliedType`/`typeRef` ALREADY support, e.g. `SEMANTIC_APPLIED_TYPE_TAG = 161`), not the tree-position
  (`*tpt`) form.
- `TastyFormat.isTypeTreeTag` (real source, line 714): `ORtype` is **not** in that list. This directly
  determines the answer to "is it safe to write `ORtype` at a return-type/param-type position (which real
  `dotc`'s `TreeUnpickler.readTpt()` reads)?" — YES: `readTpt()`'s own dispatch is `if
  (isTypeTreeTag(nextByte)) readTree() else { val tp = readType(); ... TypeTree(tp) }`. Since `ORtype` fails
  `isTypeTreeTag`, `readTpt()` falls through to the semantic `readType()` branch and wraps the result in a
  `TypeTree` — **exactly the accepted, safe path**, with zero new unpickler-side special-casing needed.

**Conclusion (HIGH confidence, both sides of the wire code-verified, not merely spec-read): a return type
`T | Sentinel` can be emitted as a bare `ORtype Length <semantic T> <semantic Sentinel>` directly in the
existing return-type position of `Scala3TreePickler.defDef`, reusing the ALREADY-EXISTING `semantic = true`
code path (`typeRef(ref, owner, semantic = true)` / `appliedType(ref, owner, semantic = true)`) for both
operands.** This needs a genuinely new writer function (Kettle currently has no `orType`/union-type
function at all — confirmed, `grep -i "OrType\|union"` over `kettle-tasty-emitter/src/main` returns
nothing), but it is a small, structurally analogous addition, not a new TASTY mechanism, and — unlike the
`APPLIEDtpt`/`APPLIEDtype` bug — there is no tree-vs-semantic tag ambiguity to get wrong here, because only
one `OrType` tag exists at all.

### `using` clause (Continuation as a context parameter)

`Scala3TreePickler.defDef` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/
Scala3TreePickler.kt:386-424`) ALREADY emits a real, `CTXREC-01`-proven `using` clause: one ordinary `PARAM`
node per context parameter, each carrying a single trailing `GIVEN` flag byte
(`TastyFormat.GIVEN()`), framed with `SPLITCLAUSE`/`EMPTYCLAUSE` exactly as real `scalac` does. **The
emission MECHANISM is directly reusable for `Continuation[T]` with zero new TASTY-writer work** — it is
already exactly what's needed (a single `PARAM(name, type, GIVEN)`).

**What is NOT directly reusable, and needs a real design decision before implementation (MEDIUM confidence
— flagged, not asserted, per the "verify before asserting" discipline):** the EXISTING `contextParams`
field (`KFunctionDecl.contextParameters` / `Scala3DefDef.contextParams`) is semantically Kotlin's own
`context(name: Type)` feature, and its clause is unconditionally written FIRST (before the receiver clause,
before `params`) in `Scala3TreePickler.defDef`. This position was independently, real-`javap`-verified in
this research to be CORRECT for real Kotlin `context(...)` parameters:

```kotlin
context(log: Logger)
fun String.withCtx(n: Int): Int = n
```
compiles (real, pinned 2.4.0) to:
```
public static final int withCtx(sample3.Logger, java.lang.String, int);
  descriptor: (Lsample3/Logger;Ljava/lang/String;I)I
```
— the context parameter (`Logger`) really is first, even before the extension receiver (`String`). This
CONFIRMS `CTXREC-01`'s leading-clause choice is ABI-correct for Kotlin `context(...)`.

**Suspend's `Continuation` is the OPPOSITE: always LAST** (Ground truth 1 — after every real parameter,
after the receiver, before only a `$default`-mask parameter if one exists). Reusing
`KFunctionDecl.contextParameters`/`Scala3DefDef.contextParams` VERBATIM for the synthesized `Continuation`
parameter would put it in the wrong position relative to real Kotlin `context(...)` parameters if a
function ever had both (edge case, but the model must not conflate them), and — more importantly — the
model field's EXISTING KDoc contract ("They precede `extensionReceiver` and `valueParameters` in both IR
order and the compiled JVM method descriptor") would be violated by a caller that puts a trailing-only
value into it. **Recommendation:** add a dedicated field (e.g. `KFunctionDecl.isSuspend: Boolean` +
mapper-computed synthesized parameter, not a reuse of `contextParameters`), and give
`Scala3TreePickler.defDef` a genuinely separate trailing-`using`-clause capability for it — Scala 3 syntax
supports a trailing `using` clause natively (`def f(x: Int)(using c: Continuation[String]): String |
Suspended` is valid, idiomatic Scala 3), so this is a real but small, additive pickler capability, not a
redesign of the existing leading-clause mechanism. **What still needs a dedicated in-phase ground-truth
check, not resolved by this research:** whichever `RuntimeBackingSpec`/forwarder codegen path constructs
the ACTUAL `invokestatic`/`invokevirtual`/`invokeinterface` call into the real compiled Kotlin method (not
read in this pass — out of the milestone's provided file list) must independently place the `Continuation`
argument LAST in that real call regardless of where it appears in Kettle's own derived Scala 3 `DEFDEF`
clause layout; this is a forwarder-codegen concern that is architecturally separable from the TASTY-clause
question resolved above, but must be verified with a real ground-truth spike (mirroring
`ContextParameterGroundTruthTest`) before this milestone's phases that touch the forwarder are considered
done.

## `kettle-runtime`: the `Future`-adapter design (grounded in Ground truth 2)

```scala
// kettle-runtime, hand-written Scala 3, compiled by real scalac — NOT derived by Kettle's own emitter.
package kettle.runtime

import kotlin.coroutines.{Continuation, CoroutineContext, EmptyCoroutineContext}
import kotlin.Result
import kotlin.coroutines.intrinsics.IntrinsicsKt
import scala.concurrent.{Future, Promise}

/** The real COROUTINE_SUSPENDED sentinel has NO nominal JVM type of its own (Ground truth 2's
  * `getCOROUTINE_SUSPENDED(): Object` finding) — kettle-runtime supplies one so the derived union type
  * `T | CoroutineSuspended` is genuinely checkable from Scala, not a bare `T | Any`. */
opaque type CoroutineSuspended = AnyRef
object CoroutineSuspended:
  val instance: CoroutineSuspended =
    IntrinsicsKt.getCOROUTINE_SUSPENDED().asInstanceOf[CoroutineSuspended]
  def unapply(x: Any): Boolean =
    x.asInstanceOf[AnyRef] eq instance.asInstanceOf[AnyRef]   // real-enum reference-identity check

/** Adapts the raw Kotlin CPS protocol into a `scala.concurrent.Future`. Implements the REAL
  * `kotlin.coroutines.Continuation` interface directly — this is a genuine JVM interface implementation,
  * not a wrapper class Kettle's emitter needs to know about. */
final class FutureContinuation[T] extends Continuation[T]:
  private val promise = Promise[T]()
  def future: Future[T] = promise.future
  override def getContext(): CoroutineContext = EmptyCoroutineContext.INSTANCE
  override def resumeWith(result: Any): Unit = result match
    case failure: Result.Failure => promise.tryFailure(failure.exception)
    case success                 => promise.trySuccess(success.asInstanceOf[T])
```

Every fact this depends on is directly, real-bytecode-verified above: `Continuation<T>`'s two abstract
members and their exact erased descriptors; `resumeWith`'s raw-`Object`/`Result$Failure`-or-bare-value
contract; `EmptyCoroutineContext.INSTANCE`'s real shape; `getCOROUTINE_SUSPENDED()`'s real accessor.
Scala 3 extending a plain generic Java/Kotlin interface auto-generates the correct erasure-matching bridge
method for `resumeWith` (standard Scala/Java interop, handled entirely by real `scalac` compiling
`kettle-runtime` itself — no TASTY-emitter work at all, since `kettle-runtime` is hand-written, not
derived).

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|--------------------------|
| Synthesize the ABI shape mechanically in `kettle-mapper` from `isSuspend` + declared return type | Read the ABI directly off IR/metadata | Never for this milestone — Ground truth 1 proves neither front-end's extraction point sees the post-lowering shape at all; there is nothing to "read" |
| Cross-check with ASM on the metadata-frontend path only (optional, not required for Level 1) | Cross-check with ASM on the compiler-plugin path too | Never — the compiler-plugin path runs before any `.class` file exists; there is no classfile to cross-check against |
| `opaque type CoroutineSuspended = AnyRef` in hand-written `kettle-runtime` | A `case object`/plain marker class for the sentinel | Never — the real sentinel is an existing, real, singleton enum VALUE (`CoroutineSingletons.COROUTINE_SUSPENDED`) Kettle must reference by identity, not a new value Kettle invents; a fresh marker object would be reference-distinct from the real runtime value real Kotlin CPS machinery actually returns |
| A dedicated trailing-`using`-clause field/mechanism for `Continuation`, separate from `contextParameters` | Reuse `KFunctionDecl.contextParameters`/`Scala3DefDef.contextParams` verbatim | Never — real-measured ABI positions are opposite (`context(...)` first, `Continuation` last); reusing the field would either violate its own documented invariant or require re-verifying `CTXREC-01`'s already-proven leading-clause behavior is unaffected |
| Plain, non-wildcarded `Continuation[T]` type argument in generated Scala 3 | A wildcard/existential encoding matching the real `Continuation<? super T>` generic-signature form | Never for Level 1 — the wildcard is a source-level use-site-variance artifact the JVM erases anyway; a concrete `T` is simpler and strictly more usable by a Scala caller |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| `kotlinx-coroutines-core` as a `kettle-runtime`/`kettle-mapper` dependency | Explicitly out of Level-1 scope per the milestone brief; none of the real ABI facts above touch it — everything needed lives in plain `kotlin-stdlib` | Plain `kotlin.coroutines.*`/`kotlin.coroutines.intrinsics.*` (already on the classpath via `kettleKotlinVersion`) |
| Treating `kotlin.Result<T>` as a referenceable nominal parameter type for `resumeWith` | It is a Kotlin inline value class; the REAL compiled `resumeWith` descriptor is `(Ljava/lang/Object;)V` — a Scala override typed `resumeWith(r: Result[T])` would not match the real erased interface method at all | `resumeWith(result: Any): Unit`, with an `instanceof kotlin.Result$Failure` / pattern-match discriminator, exactly as shown above |
| A bespoke Kettle-invented "suspended" marker type unrelated to the real `CoroutineSingletons.COROUTINE_SUSPENDED` enum value | A caller/derived-forwarder that compares against the WRONG sentinel object would never observe a real suspension — real Kotlin CPS callers (and any real Kotlin library's own internals) compare against the literal singleton returned by `IntrinsicsKt.getCOROUTINE_SUSPENDED()` | `kettle.runtime.CoroutineSuspended`, backed by a real call to `IntrinsicsKt.getCOROUTINE_SUSPENDED()` and reference-identity (`eq`) comparison, as shown above |
| An `ORtpt` tree-position tag (does not exist) for the union return type | `TastyFormat.isTypeTreeTag`/the type-trees grammar section confirm no such tag exists — inventing one or guessing 162-style dual tags (the `APPLIEDtpt`/`APPLIEDtype` precedent) would be solving a problem `OrType` genuinely does not have | The single semantic `ORtype` (167) tag, written directly at the return-type position — `readTpt()` already falls through to `readType()` correctly for any non-type-tree tag |

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| `kotlin-stdlib` 2.4.0 (`kettleKotlinVersion`) | `tasty-core_3` 3.8.4 / `kettleScalaLtsVersion` 3.3.8 / `kettleScalaLatestVersion` 3.9.0 | No interaction — the suspend ABI is entirely a `kotlin-stdlib`/`kotlin-compiler` concern; nothing about it depends on which Scala 3 TASTY-format minor version Kettle targets. `ORtype` (167) is a stable, long-standing TASTY tag, well under the `28.3-0` floor Kettle already emits (`TastyVersionTarget.kt`) — no TASTY-version bump implied by this milestone. |
| `kotlin-compiler-embeddable` 2.4.0 (used for the real ground-truth spike in this research) | JDK 21 (repo's actual JVM, confirmed via `java -version` in this session) | Needs `kotlin-stdlib`, `kotlin-reflect` (any recent version — 1.8.10 sufficed for CLI bootstrap), `org.jetbrains:annotations` (any recent version — 26.0.2 sufficed), and (bootstrap-only, NOT a real dependency) any `kotlinx-coroutines-core-jvm` jar on the classpath purely to satisfy the CLI's own `CoreApplicationEnvironment` extension-point class loading — none of these four end up in the compiled `.class` output |
| `kctfork:core` 0.13.0 (existing pin, `libs.versions.toml`) | `kettleKotlinVersion` 2.4.0 | Already the documented ceiling (`VERSCFG-02`'s own KDoc: "the practically selectable Kotlin range is bounded by what kctfork 0.13.0 itself supports") — unaffected by this milestone since no new Kotlin-compiler-facing SPI surface is touched, only new IR/metadata field reads (`isSuspend`) already exposed by the pinned compiler |

## Sources

- **HIGH** — Real decompilation, this session: `kotlin-stdlib-2.4.0.jar` (`kotlin/coroutines/Continuation.class`, `kotlin/coroutines/intrinsics/{IntrinsicsKt,IntrinsicsKt__IntrinsicsKt,CoroutineSingletons}.class`, `kotlin/coroutines/EmptyCoroutineContext.class`, `kotlin/Result{,$Failure}.class`), located at `/Users/bartlomiejkozak/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.4.0/4e9f4b531dce5c7dee58ed2de9a8b9a763c8dc6c/kotlin-stdlib-2.4.0.jar`
- **HIGH** — Real compilation, this session: pinned `kotlin-compiler-2.4.0.jar`/`kotlin-compiler-embeddable-2.4.0.jar` (`K2JVMCompiler`) run headlessly against hand-written `suspend fun`/`context(...)` fixtures, decompiled with `javap`
- **HIGH** — Real Kotlin compiler source, this session: `kotlin-compiler-2.4.0-sources.jar` → `org/jetbrains/kotlin/backend/jvm/lower/AddContinuationLowering.kt` (the real JVM-lowering pass that performs the suspend-fn ABI transform, confirming it runs strictly after `IrGenerationExtension.generate`)
- **HIGH** — Real Scala 3 compiler source checkout, this session: `/Users/bartlomiejkozak/IdeaProjects/scala3/scala3` — `tasty/src/dotty/tools/tasty/TastyFormat.scala` (grammar, `ORtype`=167, `isTypeTreeTag`), `compiler/src/dotty/tools/dotc/core/tasty/TreePickler.scala` (`pickleType`'s `OrType` case, `pickleTpt`/`pickleDef`), `compiler/src/dotty/tools/dotc/core/tasty/TreeUnpickler.scala` (`readTpt`'s tree-vs-semantic dispatch)
- **HIGH** — Repo source, read directly this session: `.planning/PROJECT.md`, `kettle-compiler-plugin/.../IrModuleExtractor.kt`, `kettle-metadata-frontend/.../MetadataMemberExtractor.kt`, `kettle-model/.../UnsupportedFeature.kt`, `kettle-model/.../KotlinDecls.kt`, `kettle-model/.../Scala3Tree.kt`, `kettle-mapper/.../JvmErasure.kt`, `kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt`, `gradle.properties`, `gradle/libs.versions.toml`
- **HIGH** — grep-confirmed, this session: zero existing `isSuspend` reads anywhere in `kettle-mapper`/`kettle-model`/`kettle-metadata-frontend`/`kettle-compiler-plugin`/`kettle-tasty-emitter` `src/main`; zero existing `OrType`/union-type TASTY-writer code in `kettle-tasty-emitter`

---
*Stack research for: Kettle v1.7 Suspend Function Support*
*Researched: 2026-09-23*
