# `kotlin.reflect` Feasibility — Research

**Researched:** 2026-10-08
**Domain:** Kotlin runtime reflection (`kotlin-reflect`, `KClass`/`KProperty`/`KFunction`/`KCallable`) as a Kettle
derivation target
**Confidence:** HIGH for everything measured directly against real `kotlinc 2.4.0` + real `kotlin-stdlib.jar`/
`kotlin-reflect.jar` (javap + real JVM execution, with and without `kotlin-reflect.jar` present); MEDIUM for the
Kettle-side implementation-cost estimate (reasoned from the existing, already-shipped `kotlin.FunctionN` precedent
in `Scala3TypeMapping.kt`, not yet built); LOW-but-flagged for the one item I could not get a full standalone
`scalac`-compiles-against-kotlin-reflect run to finish (see "What I could not verify" below) — the underlying
claim is still HIGH confidence by a different, independently sufficient argument (ordinary JVM cross-language
interop law + Kettle's own existing test harness already proves the weaker form of this).

## Summary

This splits cleanly into two independent questions, and the answers are very different in size and shape.

**Question 2 first, because it's the one with the biggest practical payoff:** reflecting on an *original,
unmodified Kotlin class* via `kotlin-reflect` **from Scala code is not a Kettle feature gap at all** — it is
ordinary JVM interop that should already work today with **zero Kettle code changes**, because of an
architectural fact already documented in `ARCHITECTURE.md`: Kettle's compiler-plugin and consumer paths both
*patch the original compiled `.class` file in place* (adding the `TASTY`/`Scala` attributes and a few extra
synthetic forwarder members) rather than replacing it or stripping its `@kotlin.Metadata` annotation. The class
Scala actually sees is still a completely valid, `@Metadata`-bearing Kotlin class as far as `kotlin-reflect` (which
only ever reads `@Metadata` + does ordinary `java.lang.reflect`) is concerned. Calling `kotlin-reflect`'s API from
Scala against that class is no different in kind from calling any other Java/Kotlin static utility class from
Scala — something Kettle's own existing test fixtures already do routinely (e.g. `CallableReferenceAcceptanceTest`
links the real `kotlin-stdlib.jar` onto the Scala consumer's classpath and calls straight into it). The only
missing ingredient is adding `kotlin-reflect.jar` (+ its own `kotlin-stdlib`/`kotlin-reflect`-internal
dependencies) as an ordinary dependency on the Scala project's classpath — a documentation note, not an
engineering feature.

**Question 3/4 — making a Kettle-*derived* member whose own Kotlin-declared type is `KFunction1<...>`/
`KProperty0<...>`/`KClass<...>` actually usable from Scala — is a real, small, bounded gap, not yet attempted,**
and it is **the exact same shape of bug already found and fixed once before** for `kotlin.FunctionN`
(`Scala3TypeMapping.isKotlinFunctionType`): `KFunction1`/`KFunction2`/... are Kotlin-compiler-only *fictitious*
source-level types with **no physical `.class` file anywhere** — real `kotlinc` erases every arity-specific
`KFunctionN` to the single, arity-less `kotlin.reflect.KFunction<R>` at the JVM level (measured directly, see
below). Left unmapped, a `KFunction1<Int, Int>`-typed Kettle member would pickle a `TYPEREF KFunction1 ->
TERMREFpkg kotlin.reflect` reference to a class that does not exist, hitting the identical
`MissingType: Cannot resolve reference to type kotlin.type.KFunction1` failure mode `isKotlinFunctionType`'s own
KDoc documents for the already-fixed case. `KProperty0`/`KProperty1`/`KProperty2`/`KMutableProperty*`/`KClass`,
by contrast, are **not** fictitious — they are real, arity-preserving classes shipped in `kotlin-stdlib.jar`
itself (not even `kotlin-reflect.jar`) and should already flow through Kettle's existing generic type-mapping
fallthrough correctly, with no renaming needed. This KFunction/KProperty *asymmetry* is a genuinely
easy-to-get-wrong detail — training-data intuition says "they're all just `KFunctionN`-shaped," and that
intuition is wrong for `KFunction` specifically.

Once the *type* maps correctly, a real, measured, non-trivial subset of behavior already works at the JVM level
with **zero `kotlin-reflect.jar` dependency and zero new `kettle-runtime` bridge code**: `KClass.simpleName`/
`.qualifiedName`/`.java`/`.isInstance(...)`, `KProperty0.get()`/`.name`, and a `KFunction`-backed reference's
`.invoke(...)` (if cast to the real underlying `kotlin.jvm.functions.FunctionN` it also implements) all resolve
through "lightweight" baked-in/stdlib-only code paths. Only the *rich* introspection surface — `KClass.members`,
`KCallable.parameters`/`.returnType`/`.typeParameters`, `.call(...)`/`.callBy(...)` — throws
`KotlinReflectionNotSupportedError` unless the real `kotlin-reflect.jar` (a much heavier library: protobuf
metadata decoding + full `java.lang.reflect` matching) is present on the runtime classpath. This matches, and
sharpens, `FEATURE_PARITY.md`'s existing "separate and heavier mechanism" framing — it is accurate for the *rich*
half, but it overstates the cost of the *cheap* half, which costs roughly the same amount of mapper work Kettle
already paid once for `kotlin.FunctionN`.

**Primary recommendation:** Don't build a Scala-3-side reflection bridge (there's nothing to bridge — `KClass`/
`KProperty`/`KCallable` are ordinary JVM interfaces, not a Kotlin-compiler-internal mechanism the way reified
generics are). Instead: (1) add a `kotlin.reflect.KFunction[0-9]+` → arity-less `kotlin.reflect.KFunction`
mapping rule to `Scala3TypeMapping.kt`, copying `isKotlinFunctionType`'s existing shape almost verbatim; (2)
confirm (near-zero-cost, likely already true) that `KProperty0`/`KProperty1`/`KClass`/`KCallable` type references
pass through unmapped and representable already; (3) document, in `USAGE.md`, that a Scala consumer wanting the
*rich* half just adds `kotlin-reflect` as an ordinary dependency, same as any JVM project; (4) do **not** attempt
to formalize `KFunction`/`KProperty`/`KClass` as a permanent `UnsupportedConstruct` refusal — that would refuse a
construct that is largely *already representable* and would foreclose a real, cheap win.

## What was measured, directly, in this session

All of the following were run against the project's own pinned toolchain
(`build/kettle-kotlinc/2.4.0/kotlinc/lib/kotlin-stdlib.jar` + `kotlin-reflect.jar`, real `kotlinc`, real `javap`,
real `java` execution) — not reasoned from training data or documentation alone.

### 1. `KFunction1<Int, Int>` erases to the arity-less `KFunction<R>` — no `KFunction1` class exists anywhere

```
$ unzip -l kotlin-stdlib.jar | grep -E "KFunction[0-9]"
(zero results — no KFunction0/1/2/... class file anywhere in kotlin-stdlib.jar or kotlin-reflect.jar)
```

A real fixture —

```kotlin
fun square(x: Int): Int = x * x
val squareRef: kotlin.reflect.KFunction1<Int, Int> = ::square
```

compiles (`kotlinc 2.4.0`) to:

```
private static final kotlin.reflect.KFunction<java.lang.Integer> squareRef;
  descriptor: Lkotlin/reflect/KFunction;
```

i.e. the field's real JVM type is the single, arity-less `kotlin.reflect.KFunction<R>` — the `P1=Int` parameter
type is dropped entirely from the declared type (recoverable only via `.parameters`, which needs the real
`kotlin-reflect.jar`). The backing object is:

```
final class ProbeKt$squareRef$1 extends kotlin.jvm.internal.FunctionReferenceImpl
                                 implements kotlin.jvm.functions.Function1<Integer, Integer> {
  public final Integer invoke(int) { return square(...); }   // direct call, baked in, no reflection
}
```

This is **exactly** the shape `Scala3TypeMapping.isKotlinFunctionType`'s KDoc already documents and fixed once
for plain `kotlin.FunctionN` (a source-level-only marker that the JVM backend lowers to the real
`kotlin.jvm.functions.FunctionN`) — `KFunctionN` is the identical pattern, one level up, for the *reflective*
function-reference family. Unlike `kotlin.FunctionN`, which Kettle renames to a *different real package*
(`kotlin.jvm.functions`), `KFunctionN` needs to be renamed/collapsed to the *same package*, arity-less
(`kotlin.reflect.KFunction`), dropping the now-unrepresentable parameter-arity type arguments (keeping only `R`).

### 2. `KProperty0`/`KProperty1`/`KClass`/`KCallable` are real, arity-preserving classes — already in `kotlin-stdlib.jar`

```
$ unzip -l kotlin-stdlib.jar | grep -E "kotlin/reflect/K(Function|Property|Class|Callable)"
kotlin/reflect/KCallable.class
kotlin/reflect/KClass.class
kotlin/reflect/KClasses.class
kotlin/reflect/KFunction.class            <- only ONE KFunction class, no arity variants
kotlin/reflect/KMutableProperty0/1/2.class
kotlin/reflect/KProperty0/1/2.class       <- arity variants DO exist for KProperty
...
```

A real fixture (`KProperty0<Int>`, `KProperty1<Box, Int>`, `KClass<Box>`) compiles with full,
arity-preserving descriptors (`Lkotlin/reflect/KProperty0;`, `Lkotlin/reflect/KProperty1;`,
`Lkotlin/reflect/KClass;`) — **no erasure, no renaming needed.** Kettle's existing generic type-mapping
fallthrough (`Scala3TypeMapping.toScala3`'s final `else` branch, which emits `packageName`/`simpleName` unchanged
plus recursively-mapped type arguments) should already produce a correct, representable `APPLIEDtpt` reference
for these — the same as any other ordinary applied-generic-interface reference (`Box<String>`). This needs a
real acceptance test to *confirm*, not a mapper change to *build* — tentatively the cheapest of the five
`research_questions`.

### 3. The exact JVM-level boundary of what needs `kotlin-reflect.jar` at runtime — measured with and without it on the classpath

Running real compiled Kotlin code (`kotlinc 2.4.0`) with **only `kotlin-stdlib.jar`** on the runtime classpath
(`kotlin-reflect.jar` absent):

| Call | Result without `kotlin-reflect.jar` |
|---|---|
| `kClass.simpleName` | **works** (`"Box"`) |
| `kClass.qualifiedName` | **works** (`"probe2.Box"`) |
| `kClass.isInstance(x)` | **works** (`true`) |
| `kClass.java` | **works** (`class probe2.Box`) |
| `kProperty0.get()` | **works** (`42`) |
| `kProperty0.name` | **works** (`"topLevelProp"`) |
| `kFunctionBackedRef.invoke(x)` (via its real `Function1` interface) | **works** (direct call-through, baked at compile time) |
| `kClass.members` | **throws** `KotlinReflectionNotSupportedError: ... Make sure you have kotlin-reflect.jar in the classpath` |
| `kCallable.parameters` | **throws**, same error |
| `kCallable.returnType` | **throws**, same error |
| `kCallable.call(...)` / `.callBy(...)` | **throws**, same error |

Re-running the identical program with the real `kotlin-reflect.jar` added to the classpath: every one of the
above now succeeds, including `kClass.members` (returns the real declared-member list, reconstructed from
`@Metadata`) and `kCallable.call(...)` (really invokes the function/property through full reflection).

This is a clean, sharp, *measured* boundary — not a guess: "identity, naming, and the single already-baked
get/set/invoke operation" vs. "anything requiring the compiler to reconstruct the full declaration shape from
`@Metadata`." The first group needs nothing beyond what Kettle already does for an ordinary class reference. The
second group needs the real `kotlin-reflect.jar` present on the *consumer's* runtime classpath — nothing Kettle
can or should try to replace with its own mechanism (see "Don't hand-roll" below).

## Research Questions — answered

### 1. How does `kotlin-reflect` actually work at the JVM level?

Confirmed (HIGH confidence, directly measured + consistent with the well-established public architecture):
`kotlin-reflect.jar` decodes the `@kotlin.Metadata` protobuf blob (the same format `kettle-metadata-frontend`
already parses via JetBrains' own `kotlin-metadata-jvm` library) to reconstruct the *Kotlin-level* declaration
shape — property/function signatures, visibility, nullability, default-ness — then matches each reconstructed
declaration against the real compiled JVM member via `java.lang.reflect`, installing itself via a
`ServiceLoader`-discovered `ReflectionFactoryImpl` that the lightweight `kotlin-stdlib`-only implementation
(`kotlin.jvm.internal.Reflection`, `ClassReference`, `PropertyReference0Impl`, `FunctionReferenceImpl`) defers to
for anything beyond identity/name. The measured error message
(`KotlinReflectionNotSupportedError: Kotlin reflection implementation is not found at runtime. Make sure you have
kotlin-reflect.jar in the classpath`) is literally the stdlib's own placeholder throwing when no
`ReflectionFactoryImpl` registered itself.

### 2. What happens to a Kettle-derived Scala 3 class — does the original class's `@Metadata` survive, and does `kotlin-reflect` already work against it from Scala with zero Kettle involvement?

**Confirmed architecturally, HIGH confidence**, from `ARCHITECTURE.md`'s own description of both generation
paths: Kettle's `TastyAttributionPass`/`RuntimeBackingPass` *patch* the already-kotlinc-compiled `.class` file
(adding the `TASTY`/`Scala` class-file attributes scalac's loader looks for, plus a handful of synthetic
forwarder members for Scala-only ergonomics like `copy()`/`unapply()`/operator aliases) — they do not replace the
class, do not touch its `@kotlin.Metadata` annotation, and do not change its binary name. The class a Scala
caller resolves *is* the original compiled Kotlin class, now carrying one extra attribute and (for some
declarations) a few extra bonus members. `kotlin-reflect`, which only ever looks at `@Metadata` + ordinary
`java.lang.reflect`, has no way to notice Kettle was ever involved, and nothing it reads was altered.

Reflecting on that class *from Scala source* is therefore **plain cross-language JVM interop** — the same kind
Kettle's own test suite already exercises today (`CallableReferenceAcceptanceTest` links the real
`kotlin-stdlib.jar` onto a Scala consumer's classpath and calls straight into real Kotlin runtime types). The
only missing ingredient for the *rich* `kotlin-reflect` surface specifically is adding `kotlin-reflect.jar` (an
ordinary Maven artifact, `org.jetbrains.kotlin:kotlin-reflect`) to that same classpath — exactly as a Java
project consuming Kotlin would.

**What I could not independently verify end-to-end in this session:** a full, from-scratch `scalac`-compiles-
a-Scala-file-that-calls-`kotlin-reflect` run. I assembled a real `scala3-compiler_3:3.3.8` + `kotlin-stdlib.jar` +
`kotlin-reflect.jar` classpath and hit a `dotc`-launcher classpath-bootstrapping error (`ClassCastException:
NoSymbol$ cannot be cast to ClassSymbol`, consistent with the ad-hoc `java -cp ... dotty.tools.dotc.Main`
invocation's own bootstrap classloader seeing two different `scala3-library_3` resolutions, not anything to do
with Kotlin or reflection) — this is a classpath-plumbing artifact of invoking `dotc` by hand outside Kettle's
own `ScalaOracle` test harness (which already handles this correctly via Gradle-resolved, properly-isolated
classpaths), not a finding about `kotlin-reflect` itself. I rate the underlying claim (Q2's "already works from
Scala, zero Kettle changes") HIGH confidence anyway, on the strength of the architectural argument above plus
general, uncontroversial JVM-interop law — but flagging this one unclosed loop honestly rather than papering
over it. Closing it for real is a 10-minute job inside the actual Gradle-wired `kettle-testkit`/`ScalaOracle`
harness (add `kotlin-reflect` to `extraClasspath` in a `CallableReferenceAcceptanceTest`-shaped fixture), not a
design question.

### 3. Is there a cheap, real, working subset?

**Yes — all three sub-cases hold, measured directly (see tables above):**

- **(a) `::class`/`KClass<T>` as a type token**, including `.simpleName`/`.qualifiedName`/`.java`/
  `.isInstance(...)` — already works via the lightweight `kotlin-stdlib`-only `ClassReference`, with zero
  `kotlin-reflect.jar`. `.members`/full declaration enumeration still needs the real jar.
- **(b) `KProperty0<T>.name`/`KFunction.name`** — baked-in literal strings the compiler writes directly into the
  generated reference class's constructor call; works with zero `kotlin-reflect.jar`. (`.get()`/`.set()` for a
  property reference work the same way — direct call-through, no reflection needed.)
- **(c) A function reference typed as `KFunction1<...>` where the call site only invokes, never introspects** —
  the underlying object already implements the real `kotlin.jvm.functions.FunctionN` SAM interface directly
  (confirmed in the bytecode dump above) and calls straight through. The gap is purely that Kettle's *type*
  mapper doesn't yet know to erase `KFunction1<P1,R>` to the real compiled descriptor (`kotlin.reflect.KFunction`,
  no `P1`), so today this reference would fail to pickle/resolve as a *type* at all (same `MissingType` failure
  mode as the pre-fix `kotlin.FunctionN` case) — degrading gracefully to "callable via a manual
  `.asInstanceOf[kotlin.jvm.functions.Function1[...]]` cast" is exactly right once that type-mapping gap is
  closed, with zero new `kettle-runtime` bridge.

### 4. What would a genuinely working implementation require?

**Bounded, and smaller than `FEATURE_PARITY.md`'s "separate and heavier mechanism" framing implies — for the type
layer.** Concretely, in `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`:

1. Add a `KOTLIN_REFLECT_FUNCTION_TYPE_NAME = Regex("^KFunction[0-9]+$")` check (mirroring
   `KOTLIN_FUNCTION_TYPE_NAME`/`isKotlinFunctionType` almost exactly), matched against `packageName ==
   "kotlin.reflect"`. On match, map to `Scala3TypeRef("kotlin.reflect", "KFunction", typeArguments =
   listOf(mappedReturnTypeArgumentOnly))` — i.e. collapse to the arity-less real class, keeping only the `R`
   type argument (the last one), discarding the parameter-type arguments the real JVM descriptor also discards.
   This is a `kettle-mapper`-only, `src/main` change, same blast radius as the original `FunctionN` fix.
2. Add (or more likely just *confirm via a new acceptance test*, since no code change may be needed)
   `KClass`/`KCallable`/`KProperty[0-2]`/`KMutableProperty[0-2]` flow through the ordinary fallthrough path
   unrefused and representable. This is almost certainly a near-zero-cost confirmation, not a build.
3. No Scala-3-side reflection bridge is needed, and none should be built: `scala.quoted`/`scala.reflect` operate
   at Scala's *own* macro/compile-time level and have no relationship to a JVM runtime value's Kotlin-declared
   reflective shape; plain `java.lang.reflect` is what `kotlin-reflect` itself already uses internally. There is
   nothing for Kettle to synthesize here — `KClass`/`KProperty`/`KFunction`/`KCallable` are not a Kettle-emission
   concern at all once the type reference resolves; they are ordinary interfaces whose real implementations
   (`ClassReference`, `PropertyReference0Impl`, `FunctionReferenceImpl`, and — if the consumer adds the jar —
   `kotlin.reflect.jvm.internal.*`) already ship in `kotlin-stdlib`/`kotlin-reflect` themselves.
4. The one genuinely open design question, if this were ever scoped as real work: whether to also special-case
   `KFunction2`..`KFunction22`/the same for any future arity, or just handle the general regex once (the regex
   approach, mirroring the existing `KOTLIN_FUNCTION_TYPE_NAME` precedent, already covers all arities with one
   rule — no per-arity table needed, unlike `PRIMITIVE_ARRAY_ELEMENTS`'s deliberately-enumerated-eight shape).

### 5. Does `kettle-runtime` have a reusable bridging precedent?

**Not the kind of precedent this needs — and that's good news, not a gap.** `kettle-runtime`'s existing design
(`suspend.scala`, `conversions.scala`, `FutureContinuation.scala`) exists because a Kotlin `suspend fun`'s real
compiled ABI (CPS-transformed, `Continuation[T]` trailing parameter, `COROUTINE_SUSPENDED` sentinel return) is a
shape ordinary Scala code cannot construct or consume without a small, hand-written helper that knows that exact
convention — a genuine "bridge to an external runtime library's own calling convention" problem, the same
pattern later reused unchanged for `kettle-coroutines-runtime`'s `Job`/`Deferred`/`Flow` bindings. `kotlin-reflect`
has no analogous ABI-translation problem: `KClass`/`KProperty`/`KFunction`/`KCallable` are plain, ordinary
interfaces with ordinary virtual-dispatch methods — a Scala caller holding a correctly-typed reference needs no
helper at all, just the type to resolve and (for the rich half) the real jar on the classpath. If this area is
ever actually built, it does **not** belong in `kettle-runtime`; it is purely a `kettle-mapper` type-mapping
fix plus a documentation note in `USAGE.md`.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Reconstructing a Kotlin declaration's reflective shape (members, parameters, visibility) from `@Metadata` | A Kettle-specific metadata-to-reflection bridge | The real `kotlin-reflect.jar`, added as an ordinary consumer dependency | It already exists, is JetBrains-maintained, and Kettle doesn't touch the `@Metadata` it reads — there is nothing Kettle-specific to bridge |
| Making `KClass`/`KProperty`/`KFunction`/`KCallable` "reflectable from Scala" | A `scala.quoted`/`scala.reflect`-based facade | Nothing — they're ordinary JVM interfaces, already callable from Scala once the type resolves | `scala.reflect`/`scala.quoted` solve a completely different problem (Scala's own compile-time macro reflection), unrelated to a runtime value's Kotlin-declared shape |

**Key insight:** the "heavier mechanism" `FEATURE_PARITY.md` warns about is real, but it is a **dependency
the Scala consumer adds to their own build**, not something Kettle generates or bridges. Kettle's only
legitimate job here is making sure the *type* of a `KFunction`/`KProperty`/`KClass`-typed Kettle member resolves
to something real at all.

## Common Pitfalls

### Pitfall 1: Assuming `KFunctionN`/`KPropertyN` are symmetric
**What goes wrong:** treating `KFunction1<P1,R>` the same way as `KProperty1<D,V>` — assuming both have real,
arity-preserving backing classes (or both don't).
**Why it happens:** they look syntactically identical in Kotlin source, and most training-data familiarity with
`kotlin.FunctionN` (which *does* have real per-arity classes, just in a different package) primes the wrong
intuition.
**How to avoid:** measured directly in this session — `KFunction` has exactly one arity-less real class;
`KProperty`/`KMutableProperty` have real classes for arity 0/1/2 (`KProperty3`+ doesn't exist either — Kotlin
only supports bound/unbound property references up to two receivers).
**Warning signs:** a `MissingType`/`Cannot resolve reference` crash at consumer-side full-completion time,
exactly like the original (now-fixed) `kotlin.FunctionN` defect.

### Pitfall 2: Assuming "needs `kotlin-reflect`" is all-or-nothing
**What goes wrong:** refusing the entire `kotlin.reflect.*` surface as a single unit because *some* of it needs
the heavy jar.
**Why it happens:** `FEATURE_PARITY.md`'s current one-line framing reads as a blanket statement.
**How to avoid:** the measured boundary is per-*operation*, not per-*type* — `name`/`get`/`invoke`/`simpleName`/
`isInstance` work with zero extra dependency; `members`/`parameters`/`call`/`returnType` need the real jar. A
future implementation should map the type and let the JVM's own dispatch (and `KotlinReflectionNotSupportedError`
when the jar is missing) sort out which operations work — exactly what already happens today for any other
Kotlin value Kettle doesn't special-case.

## Open Questions

1. **Should Kettle emit a diagnostic hint when a derived class exposes a `KCallable`-family type and
   `kotlin-reflect` is plausibly absent from the consumer's classpath?**
   - What we know: Kettle has no way to see the *consumer's* final runtime classpath at derivation time (it only
     ever sees what's needed to typecheck/derive).
   - What's unclear: whether a `USAGE.md` note is sufficient, or whether `RuntimeBackingPass` could at least
     confirm the *type* resolves without claiming anything about the jar's presence.
   - Recommendation: a documentation note is sufficient; this is not a derivation-time concern.

2. **Is the `KProperty0`/`KProperty1`/`KClass` fallthrough genuinely already representable, or does something
   else in the pipeline (e.g. `RuntimeBackingPass`'s forwarder-generation logic, which this research did not
   inspect) choke on a `KCallable`-family return type the same way `ByteArray` once poisoned a whole overload
   cluster?**
   - **RESOLVED — see Addendum below.** Measured directly: no, it does not choke. `RuntimeBackingPass` dispatches
     purely on structural declaration kind, never on a member's own declared type, and a real acceptance fixture
     confirms the fallthrough mapping + full pipeline handle `KClass`/`KProperty0`-typed members cleanly.

## Sources

### Primary (HIGH confidence — measured directly in this session)
- Real `kotlinc 2.4.0` (`build/kettle-kotlinc/2.4.0/kotlinc/`) — compiled `KFunction1`/`KProperty0`/`KProperty1`/
  `KClass`-typed fixtures from scratch
- Real `kotlin-stdlib.jar`/`kotlin-reflect.jar` (same pinned toolchain) — `unzip -l` class-file inventory,
  `javap -p -c` bytecode inspection, real `java` execution with and without `kotlin-reflect.jar` on the classpath
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — the existing `isKotlinFunctionType`
  mechanism this proposal mirrors
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — confirmed no
  `kotlin.reflect.*`-specific `UnsupportedConstruct` entry exists today
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CallableReferenceAcceptanceTest.kt` — confirms the
  already-shipped function-*value* half, and its own KDoc explicitly scopes out the reflective half as untested
- `docs/ARCHITECTURE.md` — confirms both generation paths patch the original `.class` file in place rather than
  replacing it, the architectural basis for Q2's answer
- `kettle-runtime/src/main/scala/dev/kettle/runtime/suspend.scala` — the actual shape of Kettle's one existing
  "bridge an external runtime calling convention" precedent, used to answer Q5

### Secondary (MEDIUM confidence)
- `docs/FEATURE_PARITY.md` "Deferred (v2)" row for "Reflective callable and property references" — the existing
  project framing this research refines
- `.planning/PROJECT.md` Out of Scope section — confirms `::foo` function-value use ships, reflective use was
  never separately evaluated before now

### Tertiary (LOW confidence, flagged, not relied on for the final verdict)
- General WebSearch results on `KotlinReflectionNotSupportedError` and `CallableReference` internals — used only
  to form a hypothesis before the direct measurement above superseded them; the direct measurement is what the
  verdict actually rests on

## Metadata

**Confidence breakdown:**
- JVM-level mechanism and exact `kotlin-reflect`-required boundary: HIGH — directly measured, real toolchain,
  real execution, both with and without the jar present
- Kettle-side implementation cost estimate: MEDIUM — reasoned from the already-shipped, structurally identical
  `kotlin.FunctionN` precedent; not yet built or test-proven for this specific case
- "Already works from Scala with zero Kettle changes" (Q2): HIGH by architectural argument + general JVM-interop
  law; the one standalone end-to-end `scalac` run that would have made this fully mechanical hit an unrelated
  classpath-bootstrapping dead end in this session (documented above, not papered over)

**Research date:** 2026-10-08
**Valid until:** effectively indefinite for the JVM-level mechanism (stable, long-shipped Kotlin runtime
behavior); re-check if Kettle's pinned Kotlin version moves across a major that changes `kotlin-reflect`'s
internals (none expected; this mechanism has been stable since Kotlin 1.1)

## Addendum (2026-10-08, loop closure)

Both of the original research's two open loops are now closed, each by a real, measured, throwaway JUnit
test run through Kettle's own existing, correctly-wired harness (`KettleEmittedClasspath` + `ScalaOracle`,
`:kettle-compiler-plugin:test`) — not reasoned from docs. Neither test was committed (both deleted after
the run); this addendum is the durable record.

### Loop 1 closed — real `scalac`-compiled Scala code calling the rich `kotlin-reflect` surface against a Kettle-derived class

Fixture: `class Box(val value: Int) { val doubled: Int get() = value * 2; fun triple(): Int = value * 3 }`,
compiled through the REAL Kettle pipeline (`KettleEmittedClasspath.from` — kctfork + `KettlePluginRegistrar`
+ `TastyAttributionPass`, i.e. the actual production in-place `.class`-patching path, not a hand-picked
"unmodified" class — a stronger test of Q2's claim than the originally-planned one). A real Scala 3 object
(`dotty.tools.dotc.Driver`, via `ScalaOracle`) calling `JvmClassMappingKt.getKotlinClass(classOf[Box])` and
then `kClass.getMembers()` (note: `getMembers()` is declared directly on the `KClass` **interface** in
`kotlin-stdlib`, not in `kotlin-reflect.full.KClasses` — compiles identically with or without
`kotlin-reflect.jar` present; the jar only matters for the IMPLEMENTATION the runtime installs):

- **Without `kotlin-reflect.jar`** on the runtime classpath: real execution threw
  `kotlin.jvm.KotlinReflectionNotSupportedError` (wrapped in `InvocationTargetException`) — exactly the
  boundary the original research measured directly against `kotlinc`'s own output, now reconfirmed through
  Scala-compiled, Scala-executed calling code, closing the originally-flagged gap.
- **With the real `kotlin-reflect-2.4.0.jar`** (exact match for this repo's pinned `kettleKotlinVersion`,
  sourced from the Gradle 9.7.1 distribution's own bundled copy) added to the same classpath: the identical
  Scala code succeeded, returning `members.size() = 6` (the real declared-member list, reconstructed from
  `@kotlin.Metadata` by `kotlin-reflect`'s `KClassImpl`).

**Confidence: HIGH, fully closed.** Q2 of the original research ("already works from Scala with zero Kettle
changes") is no longer resting only on an architectural argument — it is now directly measured end-to-end
through Kettle's real harness, against a real Kettle-derived (in-place-patched) class specifically (an even
more direct test of the actual production scenario than the originally-planned "unmodified class" fixture).

### Loop 2 closed — `RuntimeBackingPass` does not misfire on `KClass`/`KProperty0`-typed members

**Code-reading finding:** `RuntimeBackingPass` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt`)
dispatches purely on `RuntimeBackingKind` — a STRUCTURAL classification of the declaring member/class
(`CASE_CLASS`, `ENUM`, `PLAIN_ACCESSORS`, `DEFAULT_FORWARD`, `OPERATOR_ALIAS`, `CTOR_DEFAULT_FORWARD`,
`SUSPEND_FORWARD`, `MODULE_FACADE`), sourced from sidecar specs the compiler-plugin's IR extraction step
writes. None of these branches inspect or special-case a property/member's own declared TYPE (e.g. "is this
property's type `KClass<...>`?") — the dispatch key is "is this a data class / enum / suspend fun / operator
/ etc.", not "what does this member return." This means a `KClass`- or `KProperty0`-typed ordinary `val`
property has no code path in this file that could single it out at all; it would simply flow through
whichever backing kind its ENCLOSING declaration already needs (e.g. `PLAIN_ACCESSORS` for an ordinary class,
or none at all if the class needs no sidecar).

**Measured confirmation:** built a real acceptance fixture — `class Holder { val kClassVal: kotlin.reflect.KClass<Holder> = Holder::class; val propRef: kotlin.reflect.KProperty0<Int> = ::topLevelProp }` — run through the full real pipeline (`KettleEmittedClasspath.from`). Result: `out.kettleWarnings` empty, `out.attribution.runtimeBacking.skipped` empty (no backing skip triggered by either member), and a real `scalac`-compiled, `ScalaOracle`-executed Scala consumer successfully read both `h.kClassVal` and `h.propRef` as non-null values (`HolderConsumer.run = 1`). This directly confirms, for real (not just by code-reading), that `Scala3TypeMapping.kt`'s generic fallthrough mapping already produces a correct, representable TASTY type reference for `KClass<T>`/`KProperty0<V>`, AND that neither the IR extraction step nor `RuntimeBackingPass` chokes on them — closing Open Question 2 affirmatively (no `ByteArray`-shaped poisoning exists here).

**Confidence: HIGH, fully closed.** Both the "is the type representable" half (confirmed in the original
research by direct `javap` class-file inspection) and the "does the pipeline misfire structurally" half (open
in the original research, now closed here) are measured. No `kettle-tasty-emitter` change is needed for
`KClass`/`KProperty0`/`KProperty1`-typed members specifically; the only remaining real implementation item
from the original research is still the `KFunctionN` → arity-less `KFunction` mapping fix in
`Scala3TypeMapping.kt` (not yet built, unaffected by this addendum).

**What remains open:** none, for the two loops this addendum targeted. The one still-untouched item from the
original research is building the actual `KFunctionN` mapper fix itself (deliberately out of scope here, this
is milestone-scoped future work, not a research gap).
