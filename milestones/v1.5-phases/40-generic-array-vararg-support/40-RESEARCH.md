# Phase 40: Generic-Array Vararg Support - Research

**Researched:** 2026-09-16
**Domain:** Kotlin IR/metadata vararg representation -> Scala 3 TASTY repeated-parameter pickling -> JVM
varargs interop, targeting real `org.http4k.routing.routes(vararg ...)`
**Confidence:** MEDIUM overall (HIGH on the extraction/model/descriptor side, MEDIUM-LOW on the single
most important mechanism — see "Open Questions" — which genuinely cannot be resolved by reading source
alone and is flagged as this phase's own mandatory first empirical spike)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Element-type scope (reification vs. full generic erasure)**
[auto] Selected: **Concrete/parametrized element types only** — this is what both SC1 `vararg
RoutingHttpHandler` and SC2 `vararg Pair<Method, HttpHandler>` actually need; a fully polymorphic `vararg
items: T` where `T` is itself an unbound type parameter is OUT of scope (deferred below).

**Call-site syntax on the Scala side**
[auto] Selected: **True `T*` repeated-parameter syntax** — matches the phase goal's own wording: "not a
fully-qualified non-vararg overload workaround." Both direct-arg calls (`routes(h1, h2, h3)`) and spread
calls (`routes(handlers*)`) should work if Scala's own varargs desugaring supports them for the emitted
method shape.

**Regression / fix scope**
[auto] Selected: **Scoped to the two named http4k call sites** — SC4 explicitly guards against regressing
"other routing-DSL call sites already working"; broadening beyond http4k's `routes(...)` risks scope creep
Phase 41's `consumer-showcase` rewrite will exercise anyway.

**Frozen-boundary flexibility**
[auto] Selected: **Plan-time estimate, not a hard limit** — ROADMAP names only `kettle-mapper`'s
`Scala3TypeMapping.kt`, but this research CONFIRMS (see "Architecture Patterns" below) that
`kettle-tasty-emitter` must also be touched: every top-level Kotlin function (including `routes`) is
reached through a Kettle-synthesized `$package` MODULE_FACADE forwarder with its own JVM descriptor and
body, not a direct reference to http4k's real bytecode — so `RuntimeBackingSpec.kt`/`JvmDescriptors.kt`
are genuinely in scope, not just `Scala3TypeMapping.kt`. `kettle-model` (`KotlinDecls.kt`'s `KValueParam`,
`kettle-model/scala3`'s `Scala3Param`) is also structurally required (see below) — narrower than
ROADMAP's own guess, but real, and must be disclosed explicitly per this project's established
frozen-boundary-expansion discipline (Phases 37/38/39 precedent).

### Claude's Discretion
- Exact reification strategy for the JVM array descriptor of the vararg's element type (e.g. how
  `Pair<Method, HttpHandler>`'s own generic shape is reflected in the emitted array descriptor) — **this
  research resolves it empirically against real http4k bytecode**: see "Code Examples" / "Don't Hand-Roll".
- Whether the fix is implemented as a new "isVararg" marking threaded through `KTypeRef`/mapper/emitter,
  or some other internal representation — this research recommends a concrete shape (see "Architecture
  Patterns"), but it remains the planner's/implementer's call.
- Nullability/boxing details for the vararg's element type, within whatever the existing
  `PRIMITIVE_ARRAY_ELEMENTS`-adjacent conventions already establish.

### Deferred Ideas (OUT OF SCOPE)
- Fully type-parameter-erased generic vararg support (`fun <T> f(vararg items: T)` where `T` is a
  genuinely unbound type parameter) — a materially harder, separate erasure problem; no current SC
  requires it. Future phase if a real-world gap surfaces.
- Broadening the fix to any other generic-array vararg call site beyond http4k's `routes(...)` —
  explicitly out of scope; would be discovered and addressed via `examples/consumer-showcase` in Phase 41
  if needed.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| VARARG-01 | A Kotlin `vararg` parameter of a generic type (`kotlin.Array<T>`) is consumable from Scala — confirmed fixed against real `org.http4k.routing.routes(vararg RoutingHttpHandler)` and `routes(vararg Pair<Method, HttpHandler>)` | This research: (1) confirms IR (`IrValueParameter.varargElementType`) and metadata (`KmValueParameter.varargElementType`) both already expose the vararg element type directly, greenfield in both extraction paths; (2) confirms `Scala3TypeMapping`'s existing `PRIMITIVE_ARRAY_ELEMENTS` pattern generalizes cleanly to `kotlin.Array<T>` at any position; (3) confirms via real `javap` on `http4k-core:6.58.0.0` the exact target descriptors/erasure Kettle must reproduce; (4) identifies the emitter's `$package` MODULE_FACADE forwarder as a second, previously-unnamed touchpoint; (5) surfaces the single genuinely unresolved mechanism (TASTY repeated-parameter typing + `JavaVarargs`/`JavaDefined` flag propagation) as a mandatory empirical spike before task planning proceeds |
</phase_requirements>

## Summary

Two independent things must both be true for SC1-SC4 to pass: (a) `kotlin.Array<T>` must become a
representable Scala 3 type at all (today it silently pickles an unresolvable `TYPEREF Array ->
TERMREFpkg kotlin`, the exact same defect class the `kotlin.FunctionN` and primitive-array fixes already
closed elsewhere — HIGH confidence, directly measured against the pinning test and the real http4k derive
probe); and (b) the specific parameter position carrying that array type must additionally be
**callable with Scala's own `T*` repeated-parameter syntax**, which is a strictly separate, harder
question about how Scala 3's compiler (`dotc`) decides a symbol's last parameter accepts varargs call
sugar at all, and — critically — whether it then erases the call-site arguments to a **raw JVM array**
(matching http4k's real, already-compiled bytecode) or to a **`scala.collection.immutable.Seq`** wrapper
(which would NOT match and would break at link/run time).

Primary-source digging into dotc itself (`Definitions.scala`, `ClassfileParser.scala`,
`ElimRepeated.scala`, `Flags.scala`, `StdNames.scala`) plus direct `javap` inspection of the exact
`tasty-core_3` jar Kettle already depends on for its own `TastyFormat` tag constants together show: (1)
there is exactly ONE repeated-parameter TYPE in dotc, `scala.<repeated>[T]` (`RepeatedParamClass`/
`RepeatedParamType`), used identically for Scala-authored and Java-imported varargs; (2) the decision of
whether a call site builds a raw array vs a Seq is governed by a SYMBOL FLAG, `JavaVarargs`/`JavaDefined`,
checked in `ElimRepeated`'s `tree.fun.symbol.is(JavaDefined)` branch; and (3) **no TASTY tree tag exists
for that flag at all** — confirmed by `javap`-ing the real `TastyFormat` class Kettle links against: only
`REPEATED` (a TERM tag, for pickled `SeqLiteral` bodies Kettle never emits) and the unrelated `JAVAattr`
(a whole-file compilation-unit attribute) contain the substring "JAVA"/"REPEATED" anywhere in the format.
This means the Java-vs-Scala varargs distinction is NOT something an ordinary `.tasty` file can pickle as
a tree modifier — it is set by dotc's own classfile-loading code path, and it is genuinely UNMEASURED
whether/how it applies to a symbol whose signature dotc trusts from a Kettle-synthesized `.tasty` sidecar
rather than from parsing a real `.class` file directly.

**Primary recommendation:** treat the `<repeated>[T]`-typing + Java-vararg-erasure mechanism as this
phase's own mandatory Wave-0 empirical spike (a minimal synthetic Kotlin `vararg` fixture, real derive ->
real scalac compile -> `javap` the CALLER's compiled bytecode -> real JVM execution) BEFORE writing the
rest of the task breakdown, exactly matching this project's own established methodology (Phases 37-39) and
exactly what CONTEXT.md's own "ground-truth measurement, which has not been done" language calls for.
Everything else this research found (extraction, generic mapping, descriptor erasure, forwarder plumbing)
is HIGH confidence and can be planned normally.

## Standard Stack

### Core
No new external library is needed. Everything routes through infrastructure this project already depends
on:

| Component | Version (verified) | Purpose | Why standard here |
|---|---|---|---|
| `org.jetbrains.kotlin:kotlin-compiler` (IR) | 2.4.0, pinned (matches existing `kotlin-compiler-plugin` dep) | `IrValueParameter.varargElementType: IrType?` | Already the extraction path for every other IR fact Kettle reads |
| `org.jetbrains.kotlin:kotlin-metadata-jvm` | 2.4.0, pinned (matches existing `kettle-metadata-frontend` dep) | `KmValueParameter.varargElementType: KmType?` | Already the extraction path for the metadata-frontend derivation route |
| `org.scala-lang:tasty-core_3` | 3.3.8 / 3.8.4 / 3.9.0 (matrix), already a `kettle-tasty-emitter` dependency | `TastyFormat`/`TastyBuffer` tag constants | Kettle's pickler already imports the REAL dotty artifact for tag numbers (not a hand-port) — verified no new tag is needed for the parameter TYPE (`APPLIEDtpt` generic machinery already suffices) |

**Version verification:** confirmed by inspecting the exact jars already resolved into this repo's Gradle
cache (`kotlin-compiler-2.4.0-sources.jar`, `kotlin-metadata-jvm-2.4.0-sources.jar`,
`tasty-core_3-3.8.4.jar`) — no version bump required for this phase.

### Alternatives Considered
| Instead of | Could use | Tradeoff |
|---|---|---|
| Generalizing `Scala3TypeMapping`'s existing `PRIMITIVE_ARRAY_ELEMENTS` pattern to `kotlin.Array<T>` | A brand-new, vararg-specific type-mapping path that only fires for a vararg-marked parameter | Rejected: `kotlin.Array<T>` is unrepresentable at ANY position today (not just vararg), the identical defect shape the primitive-array/FunctionN fixes already closed; scoping the fix to "vararg position only" would leave a near-identical latent bug for the next real library to trip over (the exact reasoning `PRIMITIVE_ARRAY_ELEMENTS`'s own KDoc already gives for fixing all 8 rows at once) |
| Pickling `scala.<repeated>[T]` for the vararg parameter type | Pickling plain `scala.Array[T]` (already representable) and hoping `T*` call syntax still resolves via some other dotc mechanism | Rejected as the default plan: real dotc source shows Scala 3's OWN varargs call-site syntax (`T*`) is gated on the parameter's type being `RepeatedParamType`, not a plain `Array[T]` — an ordinary `Array[T]`-typed parameter is NOT `T*`-callable in Scala 3 at all, only assignable via an explicit array literal. `<repeated>[T]` is required for SC1/SC2's own literal "not a fully-qualified non-vararg overload workaround" bar. |

**Installation:** none — no new dependency, only new usage of already-present ones.

## Architecture Patterns

### Recommended pipeline shape (extends existing seams, adds no new module)

```
IrValueParameter.varargElementType   ──┐
KmValueParameter.varargElementType   ──┴─► KValueParam.varargElementType: KTypeRef? (new, kettle-model)
                                           KValueParam.isVararg: Boolean (derived: varargElementType != null)
                                                │
                                                ▼
                               KotlinToScala3Mapper.mapFunction's existing
                               `params = valueParameters.map { ... Scala3Param(...) }` site
                                                │
                                                ▼
                     Scala3Param.isVararg: Boolean (new, kettle-model/scala3)
                        .type stays the GENERALIZED Array<T> mapping (unchanged descriptor path)
                                                │
                        ┌───────────────────────┴────────────────────────┐
                        ▼                                                ▼
        Scala3TreePickler.defDef's LAST-param writer          RuntimeBackingSpec's MODULE_FACADE
        (NEW: when isVararg, write `scala.<repeated>[T]`      forwarder for the `$package` facade
         tpt instead of `scala.Array[T]`  -- the ONLY          (UNCHANGED shape: Array<T> already
         actual TASTY-shape change this phase needs)           erases correctly via the existing
                                                                 JvmDescriptors "Array" branch)
```

### Pattern 1: Extraction is already greenfield-symmetric across both frontends
**What:** `IrValueParameter.varargElementType: IrType?` (IR path) and `KmValueParameter.varargElementType:
KmType?` (metadata path, `kotlin-metadata-jvm` 2.4.0) are BOTH non-null exactly when the parameter is a
Kotlin `vararg`, and BOTH give the ELEMENT type directly (`RoutingHttpHandler`, not `Array<out
RoutingHttpHandler>`) — no `out`-projection/star-projection handling is needed at all, sidestepping a
whole class of variance-representation work.
**When to use:** the single new field to add to `KValueParam` (`kettle-model/intermediate/KotlinDecls.kt`).
**Example (confirmed via source, not assumed):**
```kotlin
// Source: kotlin-compiler-2.4.0-sources.jar, org/jetbrains/kotlin/ir/declarations/IrValueParameter.kt
abstract class IrValueParameter : IrDeclarationBase(), IrValueDeclaration {
    abstract var varargElementType: IrType?   // non-null <=> this parameter is `vararg`
    // ...
}

// Source: kotlin-metadata-jvm-2.4.0-sources.jar, kotlin/metadata/Nodes.kt
public class KmValueParameter internal constructor(...) {
    /** Type of the value parameter. If this is a `vararg` parameter of type `X`, returns `Array<out X>`. */
    public lateinit var type: KmType
    /** Type of the `vararg` value parameter, or `null` if this is not a `vararg` parameter. */
    public var varargElementType: KmType? = null
}
```
Both fields are already read/written by the compiler's own `Readers.kt`/`Writers.kt` (metadata) — this is
not a speculative or unstable API.

### Pattern 2: `kotlin.Array<T>` generalizes the exact same table shape `PRIMITIVE_ARRAY_ELEMENTS` already
proved
**What:** `Scala3TypeMapping.toScala3` currently maps the 8 primitive-array types to `Scala3TypeRef.array(
primitiveElement)`, with the array target's element mapped RECURSIVELY re-attached. `kotlin.Array<T>`
needs the identical shape, EXCEPT the element is a full recursive `KTypeRef` (already handled by the
existing `mappedArguments = typeArguments.map { it.toScala3() }` recursion every other branch already
uses) instead of a fixed primitive lookup.
**When to use:** in `Scala3TypeMapping.KTypeRef.toScala3()`, add a branch keyed on `dottedName ==
"kotlin.Array"` (or a small set including it), analogous to but AFTER the existing `primitiveArrayElement`
check, mapping `Scala3TypeRef.array(typeArguments.single().toScala3())`. `unrepresentableReason`/
`unrepresentableConstruct` need a matching branch so `kotlin.Array<T>` is no longer silently accepted as
an ordinary (broken) class reference — it must route through the SAME recursive representability check
every type argument already gets, refusing e.g. `Array<SomeValueClass>` for the same reason a bare value
class is refused today.
**Example — reused, not new:**
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt (existing, unchanged shape)
private val PRIMITIVE_ARRAY_ELEMENTS: Map<String, Scala3TypeRef> = mapOf(
    "kotlin.ByteArray" to Scala3TypeRef("scala", "Byte"),
    // ...
)
// generalization target: "kotlin.Array" -> Scala3TypeRef.array(typeArguments.single().toScala3())
```

### Pattern 3: the actual JVM erasure target is already directly measured, not assumed
**What:** real `javap -v` on the exact `http4k-core:6.58.0.0` jar this project already resolves in its own
test (`kettle.http4kJvm.files`) shows:
```
// org/http4k/routing/HttpKt.class
public static final RoutingHttpHandler routes(RoutingHttpHandler...);
  descriptor: ([Lorg/http4k/routing/RoutingHttpHandler;)Lorg/http4k/routing/RoutingHttpHandler;
  flags: ACC_PUBLIC, ACC_STATIC, ACC_FINAL, ACC_VARARGS

public static final RoutingHttpHandler routes(kotlin.Pair<? extends Method, ? extends Function1<...>>...);
  descriptor: ([Lkotlin/Pair;)Lorg/http4k/routing/RoutingHttpHandler;
  flags: ACC_PUBLIC, ACC_STATIC, ACC_FINAL, ACC_VARARGS
```
Two load-bearing facts: (a) `ACC_VARARGS` is a real, already-compiled classfile flag on http4k's OWN
bytecode — entirely outside Kettle's control and irrelevant to JVM method LINKING (the JVM's own
`invokestatic` resolution matches purely on descriptor, not on ACC_VARARGS — that flag only affects
`javac`/source-level call-site sugar); (b) SC2's `Pair<Method, HttpHandler>` vararg element erases to the
RAW `[Lkotlin/Pair;` descriptor — generic type arguments are dropped, exactly the rule
`JvmDescriptors.descriptorOf`'s existing non-Array "ordinary applied type" branch already implements
(`descriptorOf(ref.copy(typeArguments = emptyList()))`), and its existing Array branch
(`"[" + descriptorOf(ref.typeArguments[0])`) already RECURSES into that same rule for the element —
meaning **no new code is needed in `JvmDescriptors.kt` for descriptor computation**; this was empirically
re-confirmed against real bytecode, not merely inferred from reading the code.
**When to use:** as the acceptance oracle for whatever the emitter path produces — the final derived
forwarder/caller bytecode must produce these exact descriptors.

### Pattern 4: top-level Kotlin functions (including `routes`) are NOT called directly — Kettle's own
`$package` MODULE_FACADE forwarder is the real target
**What:** `RuntimeBackingSpec.of`'s own KDoc states plainly: "A plain `object` or the `$package` facade...
now ALWAYS gets a `RuntimeBackingKind.MODULE_FACADE` spec" with real `MODULE$` + one forwarder per public
member. This means a Scala consumer's `routes(...)` call resolves to a Kettle-EMITTED, Kettle-CONTROLLED
class (with its own real `.class` AND `.tasty`, both in the SAME derived jar), which then internally
`INVOKESTATIC`s the real `org.http4k.routing.HttpKt.routes(...)`. This is the reason ROADMAP's
single-file (`Scala3TypeMapping.kt`-only) frozen-boundary expectation is too narrow — confirmed, not
guessed.
**When to use:** plan a task specifically for the `$package` forwarder's own vararg-shaped parameter —
its DESCRIPTOR needs the generalized `Array<T>` mapping (Pattern 2/3, likely needing NO new
forwarder-body-generation code since arrays are ordinary object references to ASM), while its DEFDEF
in TASTY needs the `<repeated>[T]` typing (Pattern 5) for `T*` call syntax to resolve against IT.

### Pattern 5 (the deep one): `scala.<repeated>[T]` is an ordinary applied-type reference, pickled through
the SAME generic machinery Kettle's pickler already has
**What:** dotc's repeated-parameter type is a completely ordinary class reference —
`RepeatedParamClass.typeRef` where `RepeatedParamClass` is `scala.<repeated>` (verified: `StdNames.scala`
literally defines `final val REPEATED_PARAM_CLASS: N = "<repeated>"`, `Definitions.scala` defines
`RepeatedParamClass` as a covariant poly-class over `Object`/`Seq`, and `RepeatedParamType =
RepeatedParamClass.typeRef`). It is APPLIED to the element type exactly like `Box[String]` or
`scala.Array[Int]` are — Kettle's existing `Scala3TreePickler.typeRef`/`appliedType` machinery, which
already pickles an arbitrary `Scala3TypeRef(packageName, simpleName, typeArguments)` as `APPLIEDtpt`, is
structurally already capable of emitting it with a one-line factory addition
(`Scala3TypeRef("scala", "<repeated>", typeArguments = listOf(element))`, symmetric with the existing
`Scala3TypeRef.array(element)` factory) — no new pickler code shape, just a new type-name input to code
that already exists.
**Example:**
```kotlin
// Source: kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt (existing factory, unchanged)
fun array(element: Scala3TypeRef): Scala3TypeRef =
    Scala3TypeRef("scala", "Array", typeArguments = listOf(element))
// proposed symmetric addition:
fun repeated(element: Scala3TypeRef): Scala3TypeRef =
    Scala3TypeRef("scala", "<repeated>", typeArguments = listOf(element))
```

### Anti-Patterns to Avoid
- **Reusing `KValueParam.type`/`Scala3Param.type` (the ARRAY shape) directly as the pickled TASTY param
  type for a vararg parameter.** The pickled TASTY type and the runtime/descriptor type are DIFFERENT for
  this one feature — a genuinely new split this codebase has not needed before. Conflating them either
  breaks `T*` call syntax (if pickled as plain `Array[T]`) or breaks descriptor computation for Kettle's
  OWN forwarder (if `<repeated>` were fed into `JvmDescriptors.descriptorOf`, which has no branch for it
  and would erase it to a bogus `Lscala/<repeated>;` reference type). Keep `Scala3Param.type` as the
  already-correct `Array<T>` mapping for descriptor/erasure purposes; add a SEPARATE `isVararg` flag the
  pickler alone reads to swap in `<repeated>[T]` purely in the pickled `tpt`.
- **Assuming the ACC_VARARGS classfile flag on http4k's real bytecode has anything to do with whether the
  Scala CALLER can use `T*` syntax.** It does not — ACC_VARARGS is a source-level (`javac`) call-site sugar
  signal for JAVA callers reading a real `.class` file directly; the JVM's own bytecode verifier/linker
  ignores it entirely, and Scala 3's own `T*` acceptance is governed by the TYPE (`RepeatedParamType`) plus
  a compiler-internal SYMBOL FLAG (`JavaVarargs`/`JavaDefined`) that has no TASTY representation at all
  (see Open Questions) — conflating "the real bytecode has ACC_VARARGS" with "Kettle's job is done" would
  be a plausible-looking but wrong shortcut.

## Don't Hand-Roll

| Problem | Don't build | Use instead | Why |
|---|---|---|---|
| Generic-array element representability | A vararg-specific one-off type-mapping branch | The generalized `kotlin.Array<T>` case in `Scala3TypeMapping`, reusing the exact `PRIMITIVE_ARRAY_ELEMENTS`/recursive-type-argument-mapping pattern already proven for 8 other array shapes | Any position (not just vararg) can carry `Array<T>` in real Kotlin source; scoping the fix to "only inside a vararg" leaves the identical bug for the next ordinary `Array<T>`-typed parameter/return/field a future library exercises |
| Element-type array descriptor (`[Lkotlin/Pair;` for a `Pair<Method,HttpHandler>` vararg) | A new "vararg descriptor" special case in `JvmDescriptors.kt` | The EXISTING `Array` branch (`"[" + descriptorOf(elementRef)`), which already recurses into the EXISTING "ordinary applied type drops its arguments" branch | Empirically re-confirmed via real `javap` on `http4k-core:6.58.0.0` — the composition of the two already-correct rules produces byte-identical output to kotlinc's own erasure with zero new code |
| Deciding whether a Scala `T*` call site should build a raw array or a `Seq` | Any Kettle-side heuristic (e.g. "always build an array because the callee is 'obviously' Java-shaped") | dotc's OWN `ElimRepeated` machinery, driven by the symbol's `JavaVarargs`/`JavaDefined` flag — Kettle cannot and should not try to reimplement Scala's own varargs erasure; the job is to discover, empirically, WHAT input (flag pickling? real backing classfile's own ACC_VARARGS? something else?) makes dotc's EXISTING logic produce the right answer for a TASTY-described symbol | This is precisely the phase's central open question — see below |

**Key insight:** almost everything on the "is this array type representable at all, and what descriptor
does it erase to" axis is ALREADY solved by existing, well-tested Kettle machinery (`PRIMITIVE_ARRAY_
ELEMENTS`'s pattern, `JvmDescriptors`'s Array/applied-type composition) and needs only mechanical
generalization. The ENTIRE genuinely new risk in this phase is narrow and concentrated: making dotc accept
AND correctly erase `T*` call syntax against a TASTY-only (no real matching ACC_VARARGS-bearing classfile
for the SAME symbol dotc trusts for typing) repeated parameter.

## Common Pitfalls

### Pitfall 1: assuming `scala.Array[T]` alone enables `T*` call syntax
**What goes wrong:** a plausible-looking "just map `Array<T>` and you're done" implementation compiles a
Scala consumer using an explicit array LITERAL fine, but `routes(h1, h2, h3)`/`routes(handlers*)` fails to
typecheck at all — dotc reports "too many arguments" or similar, because `Array[T]` is not
`RepeatedParamType`.
**Why it happens:** Scala's `T*` call sugar is gated specifically on the declared parameter TYPE being
`scala.<repeated>[T]`, not merely "the descriptor happens to be an array."
**How to avoid:** pickle `scala.<repeated>[T]` (Pattern 5) for the LAST vararg parameter's `tpt`
specifically, keeping the ordinary `Array<T>` mapping for descriptor/erasure purposes only.
**Warning signs:** a real scalac compile of the consumer fixture failing at TYPECHECK time (not link/run
time) with an arity/overload-resolution error.

### Pitfall 2: the JavaVarargs/JavaDefined flag has no TASTY tag — treating it as "just another modifier
byte to add"
**What goes wrong:** attempting to add a `JAVAVARARGS`/`JAVADEFINED` byte to `Scala3TreePickler.defDef`'s
flags block, mirroring how `ABSTRACT`/`EXTENSION` are already written, will not compile against the real
`TastyFormat` dependency — there is no such constant, confirmed by direct `javap` inspection of the exact
jar (`tasty-core_3-3.8.4.jar`) Kettle links against.
**Why it happens:** this flag is a compiler-INTERNAL, loader-provenance fact in real dotc (set based on
which code path — `ClassfileParser` vs `TreeUnpickler` — completed the symbol), not a source-level
modifier any real `.tasty` file has ever needed to carry (no genuine Scala source can declare a
`JavaDefined` method).
**How to avoid:** do NOT assume a flag-pickling fix exists. Spend Wave 0 determining empirically whether
dotc's array-vs-Seq call-site decision for a TASTY-described `<repeated>[T]` symbol depends on: (a)
nothing extra at all (works automatically); (b) the REAL backing `.class` file's own `ACC_VARARGS` bit
(which Kettle's own `$package`-facade forwarder classfile — Kettle's OWN ASM-emitted bytecode, Pattern 4 —
CAN set trivially, being fully Kettle-controlled); or (c) something else entirely.
**Warning signs:** a real scalac compile SUCCEEDS (typechecks `T*` syntax fine) but the compiled Scala
CALLER bytecode's `invokestatic` call site (inspect via `javap` on the CONSUMER's own compiled class, not
http4k's) shows it building a `scala.collection.immutable.Seq`/`ArraySeq` argument instead of a raw
`[Lorg/http4k/routing/RoutingHttpHandler;` array — this would typecheck but throw at real JVM execution
(`NoSuchMethodError`/`VerifyError`), exactly the kind of "compiles, breaks at runtime" gap Phase 37's SC2
already hit once for an unrelated reason and which this project's own "real derive -> real scalac compile
-> real JVM execution" rung exists specifically to catch.

### Pitfall 3: forgetting the vararg parameter must be the LAST parameter, and Kotlin's own restriction
**What goes wrong:** Kotlin allows (with caveats) a `vararg` parameter anywhere in the list, but SC1/SC2
both have it as the ONLY/LAST parameter. A general "any position" implementation is both unneeded (out of
scope per the locked regression/fix-scope decision) and would need to model Scala 3's OWN restriction that
a repeated parameter must be the LAST one in its clause — a mismatch that would silently produce dotc
`APPLIEDtpt`/arity errors for a shape neither SC requires.
**Why it happens:** over-generalizing beyond the two named call sites.
**How to avoid:** per the locked "Regression / fix scope" decision, refuse (with a located diagnostic, the
existing `UnsupportedConstruct`/`refuseAndAbort` pattern) a vararg parameter that is NOT the function's
last value parameter, rather than attempting to represent it.
**Warning signs:** none needed if scoped correctly from the start — this is a plan-time decision, not a
runtime risk.

## Code Examples

### Real target descriptors (ground truth, not assumed)
```
// Source: javap -v on org/http4k/routing/HttpKt.class inside the real, already-resolved
// http4k-core-6.58.0.0.jar (kettle.http4kJvm.files, the same jar Http4kConsumerProofTest already uses)
public static final RoutingHttpHandler routes(RoutingHttpHandler...);
  descriptor: ([Lorg/http4k/routing/RoutingHttpHandler;)Lorg/http4k/routing/RoutingHttpHandler;
  flags: ACC_PUBLIC, ACC_STATIC, ACC_FINAL, ACC_VARARGS

public static final RoutingHttpHandler routes(kotlin.Pair<? extends Method, ? extends Function1<...>>...);
  descriptor: ([Lkotlin/Pair;)Lorg/http4k/routing/RoutingHttpHandler;
  flags: ACC_PUBLIC, ACC_STATIC, ACC_FINAL, ACC_VARARGS
```
Both are declared on `org.http4k.routing.HttpKt` (the real kotlinc file-facade — matches the pre-existing
workaround text already in `Http4kConsumerProofTest.kt:799`: `org.http4k.routing.HttpKt.routes(java.util
.List.of(h))`).

### dotc's own repeated-parameter type and flag (primary source, cross-verified across 4 files + 1 real jar)
```scala
// Source: scala/scala3 main branch, compiler/src/dotty/tools/dotc/core/Definitions.scala
@tu lazy val RepeatedParamClass: ClassSymbol = enterSpecialPolyClass(
  tpnme.REPEATED_PARAM_CLASS, Covariant, Seq(ObjectType, SeqType))
def RepeatedParamType: TypeRef = RepeatedParamClass.typeRef

// Source: compiler/src/dotty/tools/dotc/core/StdNames.scala
final val REPEATED_PARAM_CLASS: N = "<repeated>"   // i.e. scala.<repeated>

// Source: compiler/src/dotty/tools/dotc/core/Flags.scala
val (_, JavaVarargs @ _, JavaAnnotation @ _) = newFlags(37, "<varargs>", "<java-annotation>")
// doc: "Symbol is a Java-style varargs method / a Java annotation"
val (JavaDefined @ _, JavaDefinedVal @ _, _) = newFlags(30, "<java>")
// doc: "Symbol is defined by a Java class"

// Source: compiler/src/dotty/tools/dotc/transform/ElimRepeated.scala (paraphrased from direct fetch)
// if tree.fun.symbol.is(JavaDefined) -> adaptToArray(expr)   // "java varargs are more restrictive than scala's"
// else                                -> arrayToSeq(expr)
```
```
// Source: javap -public on the REAL tasty-core_3-3.8.4.jar Kettle already depends on
public final class dotty.tools.tasty.TastyFormat$ ... {
  public final int REPEATED();     // term-tree tag 149, for pickled SeqLiteral bodies -- NOT this phase's concern
  public final int JAVAattr();     // whole-file compilation attribute -- NOT a per-method flag
  // no JAVAVARARGS()/JAVADEFINED() method exists anywhere in this class
}
```

## State of the Art

| Old approach | Current approach | When changed | Impact |
|---|---|---|---|
| No vararg-aware code path anywhere in Kettle (confirmed: zero hits for `isVararg`/`varargElementType`/
`VARARG`/`REPEATED` across `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`) | This phase
introduces the first vararg-aware fields/branches, end to end | Phase 40 (this phase) | Every subsequent
phase/consumer touching a vararg Kotlin API benefits; scoped narrowly to concrete element types per the
locked decision |
| `kotlin.Array<T>` silently mapped as an ordinary (broken) class reference at any position | `kotlin
.Array<T>` becomes representable via the generalized array-mapping pattern | This phase | Closes the SAME
defect class the `FunctionN`/primitive-array fixes already closed for other unbacked "magic" Kotlin types |

**Deprecated/outdated:** none — this is genuinely greenfield territory within this codebase, not a
migration.

## Open Questions

1. **Does dotc correctly erase a `T*` call site against a TASTY-only `scala.<repeated>[T]`-typed symbol to
   a raw JVM array (matching http4k's real bytecode), or to a `Seq` wrapper (which would break at runtime)?**
   - What we know: dotc's `ElimRepeated` phase branches on `symbol.is(JavaDefined)`; that flag has NO TASTY
     tree tag (confirmed via `javap` on the exact real dependency jar); `JavaDefined`/`JavaVarargs` are
     normally set exclusively by `ClassfileParser` for symbols loaded directly from a `.class` file, and
     dotc's own `SymbolLoaders.scala` selects a `newTastyLoader` (not a classfile loader) whenever a
     `.tasty` file is present for a class — meaning the completer path that would normally set
     `JavaDefined` may not run at all for a Kettle-described symbol.
   - What's unclear: whether dotc's tasty-loading path independently consults the SIBLING `.class` file's
     own real `ACC_VARARGS` bit (Kettle's OWN emitted `$package`-facade forwarder classfile, per Pattern 4,
     is fully Kettle-controlled and CAN carry this bit trivially) as a supplementary fact merge, or whether
     it is purely lost. Nothing in the dotc source excerpts found (via WebFetch, not a full local checkout)
     definitively confirms or rules this out — this genuinely needs either a deeper dotc source read (a
     full local clone/checkout was not available in this research session) or, more reliably, a direct
     empirical spike.
   - Recommendation: **Wave 0 of the plan should be a minimal, cheap, isolated spike** — a synthetic
     top-level Kotlin `fun echo(vararg s: String): Int` (or similar minimal fixture, following this
     project's own established synthetic-fixture-first-then-real-library pattern from Phases 36-39),
     derived through the real production pipeline with a provisional patch implementing Patterns 2/4/5,
     compiled against by a real Scala 3 consumer using BOTH `echo("a","b")` and `echo(arr*)` syntax, with
     the CONSUMER's own compiled bytecode `javap`-inspected for array-vs-Seq call-site shape, then actually
     executed on the real JVM. This determines, with certainty, exactly what additional signal (if any)
     Kettle must emit — informing the rest of the plan's task breakdown rather than guessing up front.

2. **Does the module-facade forwarder for `routes` need its OWN `ACC_VARARGS` bit set, and does it matter?**
   - What we know: ACC_VARARGS does not affect JVM linking (descriptor-only resolution); it only affects
     JAVA source-level call-site sugar for a caller reading the `.class` directly.
   - What's unclear: whether dotc's OWN typer, for a symbol it loads FROM Kettle's tasty (not by parsing
     Kettle's own classfile), cares about Kettle's forwarder classfile's ACC_VARARGS bit at all (see
     Question 1) — if the answer to Question 1 is "yes, dotc consults the real backing classfile," this
     becomes load-bearing; if "no," it's cosmetic-only (harmless to set regardless, cheap insurance).
   - Recommendation: set it regardless (trivial ASM `ACC_VARARGS` flag addition to the forwarder's method
     visitor) since it can only help and never hurts, but do NOT treat it as a substitute for resolving
     Question 1 via the spike.

3. **Is a Kotlin `vararg` parameter's TASTY-visible representation identical when reached via the IR
   extraction path (`kettle-compiler-plugin`, used for Kettle's own synthesized-fixture/self-test
   pipeline) vs the metadata path (`kettle-metadata-frontend`, used for the real http4k derive)?**
   - What we know: both `IrValueParameter.varargElementType` and `KmValueParameter.varargElementType` are
     structurally identical in shape (nullable element `KTypeRef`/`KmType`, non-null iff vararg) — no
     asymmetry expected.
   - What's unclear: whether a differential/round-trip test (the pattern `KModuleNormalizer.kt` already
     established for other IR-vs-metadata asymmetries, per STATE.md's Plan 38-02 entry) is worth adding for
     this new field, or whether it's out of scope since http4k is metadata-path-only for its own SCs.
   - Recommendation: add the field to both extractors for completeness/symmetry (cheap, mechanical), but
     treat metadata-path correctness (the real SC1/SC2 target) as the acceptance bar; IR-path correctness
     is a bonus, not a blocker, matching this project's own established metadata-path-primary precedent
     from Phase 38/39.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 (Jupiter), Gradle `test` task, `useJUnitPlatform()` — already configured project-wide |
| Config file | `build.gradle.kts` (root) + per-module `build.gradle.kts` (`libs.junit.jupiter`, `libs.junit.platform.launcher`) |
| Quick run command | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMappingTest*"` (unit, sub-second per case) |
| Full suite command | `./gradlew check` (this project's own established full-blanket-gate command, per every prior v1.5 phase's closing plan) |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| VARARG-01 | `kotlin.Array<T>` becomes representable at any position (generalized mapping) | unit | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMappingTest*"` | ❌ Wave 0 — the EXISTING pinning test (`generic kotlin Array is deliberately NOT primitive-array-mapped`) must be UPDATED/replaced, not left red |
| VARARG-01 | A synthetic vararg fixture derives, real-scalac-compiles with `T*` syntax, and real-JVM-executes correctly (array, not Seq, at the call site) | e2e (synthetic) | new test in `kettle-tasty-emitter` or `kettle-testkit`, following the `DataObjectFixtureTest`/`CompanionFixtureTest` synthetic-fixture-first pattern | ❌ Wave 0 |
| VARARG-01 | Real `org.http4k.routing.routes(vararg RoutingHttpHandler)` is callable via real Scala `T*` syntax, both Scala 3 matrix legs, real JVM execution | e2e (real library) | extends `Http4kConsumerProofTest.kt` (already resolves real `http4k-core:6.58.0.0` via `kettle.http4kJvm.files`) | ❌ new test method, existing file |
| VARARG-01 | Real `routes(vararg Pair<Method, HttpHandler>)` is callable the same way | e2e (real library) | same file as above | ❌ new test method, existing file |
| VARARG-01 (SC4) | No regression to existing routing-DSL call sites / non-generic-array vararg callability | regression | `Http4kConsumerProofTest`'s existing assertions (`previouslyEnclosingBoundRefused` set, prior passing probes) re-run green | ✅ existing test, must stay green |

### Sampling Rate
- **Per task commit:** the targeted unit test (`Scala3TypeMappingTest`) plus the synthetic e2e fixture —
  both fast.
- **Per wave merge:** `Http4kConsumerProofTest`'s full class (real http4k derive, real scalac, ~minutes —
  already `@Timeout`-guarded in this file at 20 minutes per real-library test, per existing convention).
- **Phase gate:** full `./gradlew check` on BOTH Scala 3 matrix legs (default + LTS floor), matching Phase
  37/38's own closing-plan precedent, BEFORE `/gsd:verify-work` — unless explicitly deferred per direct user
  instruction and disclosed in `deferred-items.md`, mirroring Phase 39's own precedent.

### Wave 0 Gaps
- [ ] A minimal synthetic Kotlin vararg fixture (concrete element type, e.g. `fun echo(vararg s: String):
  Int`) plus its own derive -> compile -> `javap`-the-caller -> execute spike — resolves Open Question 1
  BEFORE the rest of the plan's tasks are finalized.
- [ ] `Scala3TypeMappingTest`'s existing pinning test (`generic kotlin Array is deliberately NOT
  primitive-array-mapped`) needs updating once the generalized mapping lands — it currently asserts the
  OLD (broken) behavior and will need to become a positive assertion instead.
- [ ] New test method(s) on `Http4kConsumerProofTest.kt` for SC1/SC2's own real-library `T*` call syntax
  (none exist today — only the non-vararg workaround is currently tested/documented there).
- [ ] Framework install: none — JUnit 5/Gradle already fully configured project-wide.

## Sources

### Primary (HIGH confidence)
- Direct file reads of this repository's own source (not assumed): `Scala3TypeMapping.kt`,
  `KotlinDecls.kt`, `IrModuleExtractor.kt`, `MetadataMemberExtractor.kt`, `MetadataTypeMapper.kt`,
  `JvmDescriptors.kt`, `Scala3TreePickler.kt`, `Scala3Tree.kt`, `RuntimeBackingSpec.kt`,
  `KotlinToScala3Mapper.kt`, `Http4kConsumerProofTest.kt`, `UnsupportedFeature.kt`.
- `kotlin-compiler-2.4.0-sources.jar` (`org/jetbrains/kotlin/ir/declarations/IrValueParameter.kt`) —
  extracted and read directly from this machine's Gradle cache, the EXACT version this project depends on.
- `kotlin-metadata-jvm-2.4.0-sources.jar` (`kotlin/metadata/Nodes.kt`, `Readers.kt`, `Writers.kt`) — same.
- `tasty-core_3-3.8.4.jar` — `javap -public` run directly against the EXACT jar this project's
  `kettle-tasty-emitter` depends on, confirming the real, complete `TastyFormat` tag surface.
- `http4k-core-6.58.0.0.jar` (`org/http4k/routing/HttpKt.class`) — `javap -v` run directly against the
  EXACT jar this project's own `Http4kConsumerProofTest` already resolves via `kettle.http4kJvm.files`.

### Secondary (MEDIUM confidence)
- `scala/scala3` GitHub source (`main` branch, via `WebFetch`, not a local checkout — content is
  LLM-summarized from the fetched file, not a byte-exact quote in every case): `Definitions.scala`,
  `ClassfileParser.scala`, `ElimRepeated.scala`, `Flags.scala`, `StdNames.scala`, `TastyFormat.scala`
  (tasty repo), `SymbolLoaders.scala`. Cross-verified where possible against the real jar (`TastyFormat`
  tag surface independently re-confirmed via `javap`); NOT independently re-verified for `ElimRepeated`'s
  exact branch condition or `SymbolLoaders`' exact tasty-vs-classfile preference logic beyond what the
  fetch tool returned.

### Tertiary (LOW confidence)
- None presented as fact without at least the above cross-check; Open Question 1 is explicitly flagged
  rather than resolved with unverified confidence.

## Metadata

**Confidence breakdown:**
- Standard stack / extraction (IR + metadata `varargElementType`): HIGH — read directly from the exact
  source jars this project depends on.
- Generic-array type mapping + descriptor erasure: HIGH — generalizes an existing, already-proven pattern,
  and independently re-confirmed against real `http4k-core` bytecode via `javap`.
- Module-facade forwarder involvement: HIGH — directly quoted from this repo's own `RuntimeBackingSpec.kt`
  KDoc, not inferred.
- TASTY repeated-parameter typing + Java-vararg call-site erasure mechanism: MEDIUM-LOW — grounded in
  primary dotc source (cross-file-consistent, and the TASTY-format piece independently `javap`-confirmed
  against the real dependency jar), but the single most load-bearing fact (how/whether `JavaDefined`
  propagates for a TASTY-loaded, classfile-backed symbol) could not be conclusively confirmed via source
  reading alone in this session — explicitly flagged as the phase's own mandatory empirical spike rather
  than asserted.

**Research date:** 2026-09-16
**Valid until:** ~30 days (stable domain: dotc's varargs mechanism and Kotlin's IR/metadata vararg
representation are both mature, slow-moving surfaces; the only fast-moving risk is this project's own
concurrent-commit churn, already a recognized pattern per STATE.md's Phase 39 entries — re-check
`Scala3TypeMapping.kt`/`KotlinDecls.kt`/`Scala3Tree.kt` for drift if planning is delayed materially)
