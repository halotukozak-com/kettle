# Phase 10: Context Receivers & Mirror Support - Research

**Researched:** 2026-08-28
**Domain:** Kotlin context parameters -> Scala 3 given/context encoding (CTXREC-01); `scala.deriving.Mirror`
verification for Kettle-emitted types (MIRROR-01); feature-parity bookkeeping (PARITY-01)
**Confidence:** HIGH (every load-bearing claim below is a direct measurement against this repo's own pinned
`kotlin-compiler:2.4.0` and `scala3-compiler_3:3.3.8`/`3.8.4`, taken during this research session, not
training-data recall)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
(CONTEXT.md's `<decisions>` section contains discretion notes, not hard locks — reproduced in full below since
every one of them frames CTXREC-01/MIRROR-01/PARITY-01's scope.)

### Claude's Discretion

**CTXREC-01 scope (Claude's Discretion, research-dependent)**
- Exact Kotlin-side syntax to target (`context(Foo)` unnamed receiver clause vs. newer named context
  parameters) is deferred to RESEARCH.md — verify against real Kotlin 2.4.0 compiler behavior, not assumed.
- TASTY encoding for a Scala 3 context function type (`Foo ?=> R`) needs measuring against real dotc output
  (javap/tasty-query/decompiled `.tasty`), following this project's own "measured, not assumed" discipline for
  every new TASTY shape (established since Phase 1).
- Scope this to the SAME boundary EXT-01 used for extension receivers: represent the shape faithfully, prove
  it real-pipeline (a real Kotlin `context(Foo)` function, a real Scala 3 caller supplying the context via
  `given`, EXECUTED not just typechecked) — do not attempt to also translate `Raise`'s own DSL usage of context
  receivers (that's FIDELITY-07's already-noted residual gap, a compound of CTXREC-01 + the function-type work
  already done; out of this phase's scope unless research finds it trivial once CTXREC-01 lands).

**MIRROR-01 scope (Claude's Discretion, verification-first)**
- Do NOT write new production Kettle code for the core case unless a real gap is found — the empirical
  finding already proves it works. Effort here is proof, not implementation: a dedicated
  `kettle-compiler-plugin` acceptance test (real pipeline, not the example script) covering (a) `Mirror.Product`
  for a data class, (b) `Mirror.Sum` for a sealed hierarchy, (c) a `derives`-clause-based typeclass derivation
  specifically, executed with real values, not just compiled.
- If research/testing surfaces a genuine gap, scope a real fix for that specific gap, not a speculative
  general one.

**PARITY-01 scope (Claude's Discretion)**
- Update FEATURE-PARITY.md rows 132-135 (Mirror support) from "Deferred (v2+)" to "Complete" once MIRROR-01
  is proven, citing the acceptance test. Update the enum Mirror-adjacent row too if MIRROR-01's proof subsumes
  it. Add a CTXREC-01 row/section once that lands.

**General:** All implementation-detail choices not covered above are at Claude's discretion, informed by this
document.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope. `arrow.core.raise`'s own context-receiver-shaped DSL usage is
explicitly named as OUT of this phase's scope (FIDELITY-07's own tracked residual note), not deferred to a
future phase beyond what's already tracked.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| CTXREC-01 | Kotlin context receivers (`context(Foo)`) translated into a Scala 3 given/context-callable shape in emitted TASTY, so a real Scala 3 caller can invoke by supplying the context via `given` | Section "Standard Stack" (Kotlin 2.4.0's REAL syntax is named **context parameters**, `context(name: Type)`, not the old unnamed `context(Foo)` receiver clause — measured); "Architecture Patterns" Pattern 1-3 (measured IR shape, two candidate TASTY encodings with a recommendation, measured JVM erasure, measured runtime-backing reuse); "Code Examples" (real IR dump, real TASTY AST dumps, real javap output); "Common Pitfalls" 1-3 |
| MIRROR-01 | Kettle-emitted data classes/sealed hierarchies get real `scala.deriving.Mirror` instances usable by `derives`-based typeclass derivation | Section "Architecture Patterns" Pattern 4 (mechanism confirmed, zero Kettle code involved); "Code Examples" (real generic-case-class Mirror round trip, real "derives-equivalent" typeclass derivation for a foreign-declared type); "Open Questions" 1 (nested sealed hierarchy Mirror.Sum not directly re-measured this session, reasoned by direct analogy to already-proven `@Child`-list machinery) |
| PARITY-01 | `.planning/FEATURE-PARITY.md` kept current, reflecting this phase's additions | Section "Architecture Patterns" Pattern 5 (exact rows/section to edit, and what evidence justifies each edit) |

</phase_requirements>

## Summary

Both halves of this phase turned out to be measurable, in full, against this repo's own pinned toolchain —
nothing here rests on training-data recall. **CTXREC-01**: Kotlin 2.4.0 (this project's pin) ships **context
parameters** (`context(name: Type)`) as a **stable**, no-flag-needed feature — the older unnamed `context(Foo)`
"context receiver" syntax this repo's own `FUTURE-02`/`CONTEXT_RECEIVER_OR_RAISE` wording anticipated is being
phased out upstream and was never the right target. A real `kctfork` compile of `context(logger: Logger) fun
greet(name: String): String` measured `IrParameterKind.Context`'s exact shape: a REAL, Kotlin-legal parameter
name (not `<this>`'s synthetic-name problem EXT-01 had to solve), ordered *before* any `ExtensionReceiver` and
*before* any `Regular` parameter in both `IrFunction.parameters` and the real compiled JVM method descriptor.
On the Scala 3 side, real `scalac` measurements show TWO valid target encodings exist — a literal context
FUNCTION TYPE (`Logger ?=> String`, erasing through `scala.ContextFunction1` plus a synthesized inner
`$anonfun` DEFDEF and a `ContextResultCount` annotation) and an ordinary `using`-clause method (`def
f(using logger: Logger): String`, a ONE-FLAG (`GIVEN`) addition to the exact `PARAM`/`SPLITCLAUSE` DEFDEF shape
`Scala3TreePickler.defDef()` already writes for EXT-01's receiver clause) — and **both erase to the byte-
identical JVM descriptor and support byte-identical caller syntax** (implicit `given`-scope auto-supply AND
explicit `f(using x)` application, both measured executing correctly). Given CONTEXT.md's own instruction to
"scope this to the SAME boundary EXT-01 used," this document recommends the `using`-clause encoding as primary:
it reuses EXT-01's proven pickler machinery almost verbatim, needs no new TASTY type reference, and — because
its erased parameter position exactly matches Kotlin's own real erasure position — plausibly needs **zero**
new runtime-backing code (a one-line descriptor-building change in `RuntimeBackingSpec.facadeForwarders`).

**MIRROR-01**: this session's own prior finding — `scala.deriving.Mirror` already works for Kettle-emitted
case classes/sealed hierarchies with zero Kettle-side code — is re-confirmed and extended: a **generic** Kettle
data class (`data class Wrapper<T>(val value: T, val label: String)`) round-tripped through a real
`kettle-compiler-plugin` + real `scalac` pipeline, `Mirror.ProductOf[Wrapper[Int]]` resolved correctly with
correct `MirroredElemLabels` and correct real field values via `Tuple.fromProductTyped` — no gap. What "usable
by a `derives` clause" concretely means for a Kotlin-sourced type was also clarified and proven: since a
`derives` clause can only be written on a type's own Scala declaration (which Kettle-emitted types don't have),
the equivalent, and only possible, proof shape is `given SomeTypeclass[KotlinType] = SomeTypeclass.derived`
(explicit derivation FOR an existing/foreign type) — measured to invoke the exact same `Mirror`-based
`derived` machinery a `derives` clause would trigger internally, with identical output to a genuinely
`derives`-clause-native comparison type compiled in the same run.

**Primary recommendation:** Implement CTXREC-01 by mirroring EXT-01 exactly — add `KFunctionDecl
.contextParameters: List<KValueParam>`, extract `IrParameterKind.Context` params (ordered, real names) ahead of
`extensionReceiver`/`valueParameters`, map them to a new `Scala3Param`-with-`isContextual` (or a dedicated
`Scala3DefDef.contextParams: List<Scala3Param>`) field, and extend `Scala3TreePickler.defDef()` to write a
leading `GIVEN`-flagged PARAM clause (with `SPLITCLAUSE` before any following clause) — no new TASTY type
reference, no body-wrapping. For MIRROR-01, write the acceptance test the phase already calls for (no
production code needed for the core case); flip `FEATURE-PARITY.md` rows 132-135 once it's green.

## Standard Stack

There is no new external library dependency for this phase — the "stack" here is this repo's own already-pinned
compiler toolchain, used to MEASURE (not assume) both language surfaces.

### Core (already pinned, unchanged by this phase)

| Component | Version | Purpose | Confirmed by |
|-----------|---------|---------|--------------|
| `org.jetbrains.kotlin:kotlin-compiler` | 2.4.0 (`gradle.properties: kettleKotlinVersion`) | Real kotlinc, source of `IrParameterKind.Context` | direct `kctfork` compile this session |
| `org.scala-lang:scala3-compiler_3` | 3.3.8 / 3.8.4 (`gradle.properties`) | Real scalac, TASTY ground truth for context functions AND `using`-clause methods | `scala-cli`/`ScalaOracle` compiles this session, both legs' pins used |
| `dev.zacsweers.kctfork:core` (kctfork) | already a `kettle-compiler-plugin` test dependency | In-process real kotlinc + Kettle registrar harness (`KettleCompilation`) | already used project-wide; reused unmodified for this session's probes |
| `dev.kettle.testkit.ScalaOracle` | project-internal | Real scalac invocation + TASTY dump helper | already used project-wide (`Scala3ShapeGroundTruthTest` et al.) |

### Kotlin-side syntax verification (HIGH confidence — official source + direct compile)

Kotlin's context-receiver design underwent a **rename and redesign**, not just a stabilization, and this
project's own existing `FUTURE-02`/`CONTEXT_RECEIVER_OR_RAISE` wording ("context receiver / Raise DSL") still
names the OLD, now-being-removed feature:

- Kotlin 1.6.20-2.1.x: **context receivers**, unnamed `context(Foo)` clause, behind `-Xcontext-receivers`
  (experimental the whole time).
- Kotlin 2.1-2.2: **context parameters** introduced as a REDESIGN (not an alias) under `-Xcontext-parameters`
  (preview) — the key semantic change: a context parameter is *named* (`context(foo: Foo)`) and, unlike a
  context *receiver*, does **not** act as an implicit receiver (no unqualified member access; you write
  `foo.log(...)`, not bare `log(...)`).
- Kotlin 2.3: API surface stabilized further; migration from context receivers to context parameters
  recommended, with JetBrains stating an intent to remove context receivers around 2.3.
- **Kotlin 2.4.0 (this project's pin): context parameters are STABLE — no compiler flag needed at all.**
  (Source: [kotlinlang.org "What's new in Kotlin 2.4.0"](https://kotlinlang.org/docs/whatsnew24.html), the
  [JetBrains 2.4.0 release blog post](https://blog.jetbrains.com/kotlin/2026/06/kotlin-2-4-0-released/), and
  [kotlinlang.org's context-parameters doc page](https://kotlinlang.org/docs/context-parameters.html).)
- Directly confirmed by compiling `context(logger: Logger) fun greet(name: String): String` through this
  repo's own `KettleCompilation.compile` (real `kotlin-compiler:2.4.0`, `inheritClassPath = true`, **no extra
  compiler flags passed**) — it compiled successfully with zero errors.

**Consequence for CTXREC-01's Kotlin-side scope**: target **context parameters** (`context(name: Type)`), not
the unnamed `context(Foo)` receiver-clause syntax CTXREC-01's own requirement text and `FUTURE-02`'s existing
label both still name. The unnamed form is the deprecated/being-removed one; targeting it would mean building
support for a feature actively being phased out in the exact compiler version this project pins.

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Literal `scala.ContextFunction1[Foo, R]` return-type encoding for `Foo ?=> R` | `using`-clause encoding (`def f(using x: Foo): R`) | Both proven to erase identically and support identical caller syntax (see Pattern 2/3 below); the `using` form reuses EXT-01's exact pickler machinery, the `ContextFunction1` form needs a new applied-type reference, a body-wrapping `LAMBDA`+nested-`DEFDEF` transform, and a new `ContextResultCount` annotation — measured 3x the shape complexity for zero measured behavioral gain |
| Kotlin's old `context(Foo)` unnamed receiver clause | Kotlin's stable `context(name: Type)` context parameters | The unnamed form needs `-Xcontext-receivers` even in 2.4.0 and is being removed upstream; targeting it burns effort on a feature this project's own pinned compiler is phasing out |

**Version verification:** `kettleKotlinVersion=2.4.0` (confirmed live in `gradle.properties`, unchanged since
Phase 9). Scala 3 pins unchanged (`kettleScalaLtsVersion`/`kettleScalaLatestVersion`, VERSCFG-01..04, Phase 9).
No `npm`/package-registry check applies — this is a JVM/Gradle-version-catalog project.

## Architecture Patterns

### Pattern 1: `IrParameterKind.Context` — measured real shape (HIGH confidence, directly measured)

Compiled this fixture through `KettleCompilation.compile` (real `kotlin-compiler:2.4.0`, no extra flags):

```kotlin
package kettle.sample

interface Logger { fun log(message: String) }

context(logger: Logger)
fun greet(name: String): String { logger.log("greeting " + name); return "hello " + name }

context(logger: Logger, extra: String)
fun greetTwo(name: String): String { logger.log(extra); return "hello2 " + name }

class Box(val value: Int)
context(logger: Logger)
fun Box.described(): String { logger.log("describing"); return "box:" + value }
```

Measured `IrFunction.parameters` (order and kind, dumped directly from the real IR module):

```
greet:      Context 'logger' : Logger,  Regular 'name' : String
greetTwo:   Context 'logger' : Logger,  Context 'extra' : String,  Regular 'name' : String
described:  Context 'logger' : Logger,  ExtensionReceiver '<this>' : Box
```

Key facts, all directly measured (not inferred):
1. **The name is real and legal.** `IrParameterKind.Context`'s `.name.asString()` is the Kotlin-source
   parameter name (`"logger"`, `"extra"`) — a plain, legal Scala/Java identifier. This is a MEANINGFUL
   difference from `ExtensionReceiver`, whose IR name (`<this>`, EXT-01/06-RESEARCH.md) is NOT a legal
   identifier and needed synthesis (`receiverName()`). **No equivalent synthesis is needed for context
   parameters.**
2. **Order: Context parameters come FIRST**, before `ExtensionReceiver`, before `Regular`. Multiple context
   parameters preserve Kotlin source declaration order.
3. **JVM erasure (javap, real compiled `.class`, same fixture):**
   ```
   public static final String greet(Logger, String);          // (Logger;String;)Ljava/lang/String;
   public static final String greetTwo(Logger, String, String); // (Logger;String;String;)Ljava/lang/String;
   public static final String described(Logger, Box);          // (Logger;Box;)Ljava/lang/String;
   ```
   Context parameters become **ordinary leading JVM method parameters** — no wrapper type, no synthetic
   annotation, no bridge method. This is the EXACT SAME "just another parameter position, source-level sugar
   only" pattern EXT-01 already proved for `ExtensionReceiver` (06-RESEARCH.md), now confirmed for `Context`
   too, and it precedes `ExtensionReceiver` in position when both are present (`described`: `(Logger, Box)`).

### Pattern 2: Two measured Scala 3 TASTY encodings for "callable via `given`" (HIGH confidence, directly measured)

Compiled this fixture with real `scalac` (both `def` and `val` context-function forms, plus a `using`-clause
method) via `ScalaOracle.compile`, then dumped the real `.tasty` `ASTs` section with this repo's own
`AstDecoder`/`TastyDump` (the same instrument `Scala3ShapeGroundTruthTest` uses):

```scala
trait Logger:
  def log(msg: String): Unit

def greetCF: Logger ?=> String =
  summon[Logger].log("cf"); "hello-cf"

def greetUsing(using logger: Logger): String =
  logger.log("using"); "hello-using"
```

**`greetCF` (literal context function type) pickles as:**
```
DEFDEF "greetCF"
  APPLIEDtpt                                <- return type
    TYPEREF "ContextFunction1"              <- scala.ContextFunction1[Logger, String]
    IDENTtpt "Logger"
    IDENTtpt "String"
  BLOCK
    LAMBDA -> DEFDEF "$anonfun"             <- body is WRAPPED in a synthesized closure
      PARAM "<tag10>"
        GIVEN                                <- the synthetic lambda param is GIVEN-flagged
      BLOCK ...(real body)...
  ANNOTATION -> TYPEREF "ContextResultCount" <- scala.annotation.internal.ContextResultCount(1)
```

**`greetUsing` (ordinary `using`-clause method) pickles as:**
```
DEFDEF "greetUsing"
  PARAM "logger"
    IDENTtpt "Logger"
    GIVEN                                    <- ONE flag on an ordinary PARAM node
  IDENTtpt "String"                          <- return type, unwrapped
  BLOCK ...(real body, no wrapping)...
```

**`greetUsing` is structurally near-identical to what `Scala3TreePickler.defDef()` ALREADY writes for EXT-01's
receiver clause** (`PARAM(receiver) [SPLITCLAUSE] (params)`) — the only new element is the `GIVEN` flag byte
(`TastyFormat.GIVEN()`, tag 37, confirmed live in a real pickled file) on the `PARAM` node. `greetCF` needs a
genuinely new applied-type reference (`ContextFunction1`), a body-transforming `LAMBDA`/nested-`DEFDEF` wrap,
AND a new annotation — three new mechanisms Kettle's pickler has never needed before, none of which extend the
already-proven EXT-01 shape.

**JVM erasure is IDENTICAL for both** (javap, both real compiled): `greetCF` and `greetUsing` both erase to
`(Logger)String` — `greetCF`'s Java-facing `Signature` attribute cosmetically claims a zero-arg `Function1`-
returning method for `javac`-style callers, but the REAL descriptor (what the JVM verifier and Kettle's own
descriptor-safety runtime-backing checks compare against) is byte-identical to `greetUsing`'s.

**Caller-side behavior, real-executed (both auto-`given` and explicit `using` supply), both shapes:**
```scala
given Logger with def log(msg: String) = println("LOG: " + msg)
println(greetCF)                          // implicit given auto-supply -> "hello-cf" (LOG: cf printed)
println(greetUsing)                       // implicit given auto-supply -> "hello-using" (LOG: using printed)
println(greetUsing(using explicitLogger)) // explicit `using` application -> works
println(greetCF(using explicitLogger))    // explicit `using` application -> ALSO works, same syntax
```
**No caller-visible difference was measured between the two encodings** — both satisfy "a real Scala 3 caller
can invoke by supplying the context via `given`" (CTXREC-01 success criterion 1) identically.

### Pattern 3: multi-clause shape for a context-param-plus-regular-params function (HIGH confidence, measured)

For a Kotlin function with BOTH context and regular parameters (`described`, `greetTwo`/mixed), the natural
Scala 3 shape is TWO parameter clauses: `def f(using x: Foo)(y: Bar): R`. Measured directly (real scalac):

```
DEFDEF "greetMixed"
  PARAM "logger"  IDENTtpt Logger  GIVEN
  SPLITCLAUSE
  PARAM "name"    IDENTtpt String
  IDENTtpt String                    <- return type
  BLOCK ...
```

erasing to `(Logger, String)` — **exactly** the measured Kotlin-side order for the analogous
`context(logger: Logger) fun f(name: String)` shape. This is the SAME `PARAM ... SPLITCLAUSE PARAM ...`
structure `defDef()` already writes when EXT-01's `receiverParam != null && params.isNotEmpty()`
(`kettle-tasty-emitter/.../Scala3TreePickler.kt:400-416`) — a context-parameter clause can reuse that exact
branch, just needing the clause to carry N (context) `GIVEN`-flagged `PARAM`s instead of exactly one
(receiver) unflagged `PARAM`, ahead of the existing receiver/regular clause(s).

**Recommended `KFunctionDecl`/`Scala3DefDef` shape** (mirrors `extensionReceiver`'s own precedent exactly):

```kotlin
// kettle-model: KotlinDecls.kt
data class KFunctionDecl(
    // ...unchanged fields...
    val extensionReceiver: KValueParam? = null,
    val contextParameters: List<KValueParam> = emptyList(), // NEW, ordered, real Kotlin-legal names
    // ...
)
```
```kotlin
// kettle-model: Scala3Tree.kt
data class Scala3DefDef(
    // ...unchanged fields...
    val receiverParam: Scala3Param? = null,
    val contextParams: List<Scala3Param> = emptyList(), // NEW
    val params: List<Scala3Param> = emptyList(),
    // ...
)
```

`IrModuleExtractor.extractFunction` changes from (current, line ~297-320):
```kotlin
val skipped = function.parameters.filter { it.kind == IrParameterKind.Context }.map { it.kind.name }
```
to extracting them as real `KValueParam`s (ordered, using the real IR name directly — no `receiverName()`-style
synthesis needed, per Pattern 1 finding 1), removing `Context` from what forces `isOutOfScope`.

`Scala3TreePickler.defDef()` changes: build a `contextClause` analogous to today's `receiverClause` (one
`PARAM` per context param, each with a trailing `GIVEN` flag byte inside its own buffer, same
`lengthFramedPicked(TastyFormat.PARAM(), inner)` idiom), placed BEFORE the receiver/regular clause(s), each
transition needing the existing `SPLITCLAUSE` rule generalized from "receiver present AND params non-empty" to
"any two adjacent non-empty clauses" (context, then receiver, then regular).

**Runtime backing — likely near-zero new code (MEDIUM-HIGH confidence, one call site identified, not yet
changed/tested):** `RuntimeBackingSpec.facadeForwarders()` builds a forwarder's JVM descriptor as
`listOfNotNull(def.receiverParam?.type) + def.params.map { it.type }` (`RuntimeBackingSpec.kt:270-276`) — since
Pattern 1 measured that Kotlin's OWN real erasure ALSO puts context parameters in the leading position, this
line likely only needs `def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type) + def.params
.map { it.type }` for the forwarder descriptor to match the real Kotlin-compiled method's real descriptor
exactly — the SAME descriptor-safety check `CaseClassRuntimeBacking`/`ModuleFacadeRuntimeBacking` already
perform would then pass with no other change. **Not verified by an actual forwarder-emission test this
session** — flagged as an Open Question below for the planner/executor to confirm during implementation, not
assumed as fact.

### Pattern 4: `scala.deriving.Mirror` for Kettle-emitted types — confirmed working, including generics (HIGH
confidence, directly measured this session)

Re-confirms this session's own prior finding (`examples/arrow-showcase/scala-consumer/Main.scala`, commit
`27b9f75`) and extends it to a **generic** data class via a real `kettle-compiler-plugin` +
`KettleEmittedClasspath` + `ScalaOracle` round trip (the same harness `FunctionTypeAcceptanceTest` uses):

```kotlin
// real Kotlin, compiled through the real Kettle plugin
data class Wrapper<T>(val value: T, val label: String)
```
```scala
// real Scala 3 consumer, compiled against Kettle's real emitted TASTY, then EXECUTED
val m = summon[Mirror.ProductOf[Wrapper[Int]]]
val w = Wrapper(42, "meaning")
val elems = Tuple.fromProductTyped(w)(using m)
val labels = constValueTuple[m.MirroredElemLabels]
// measured result: labels=(value,label) elems=(42,meaning)  -- correct, both compile-time and runtime
```

**No gap for generics.** `MirroredElemLabels`/`MirroredElemTypes` synthesis and `Tuple.fromProductTyped`'s real
field extraction both work correctly for a type-parameterized Kettle-emitted case class — Scala 3's own typer
derives `Mirror` purely from the type's symbol shape (`isCase` flag + companion `apply`/`unapply` arity),
unaffected by whether the case class is generic, confirmed directly rather than assumed.

**What "usable by a `derives` clause" concretely means for a Kotlin-sourced type (measured, not assumed):** a
`derives` clause can only be written on a type's OWN Scala declaration — impossible for a Kotlin-sourced type,
which Kettle does not (and structurally cannot) let a Scala file re-declare. The concrete, and only possible,
equivalent proof is an EXPLICIT derivation for the existing/foreign type:
```scala
case class ForeignPoint(x: Int, y: Int)              // simulates a Kotlin-sourced type
given Show[ForeignPoint] = Show.derived              // the "derives"-clause-equivalent for a type you don't own

case class NativePoint(x: Int, y: Int) derives Show  // comparison: genuinely `derives`-clause-native
```
Measured (real scalac, real execution): both produce correct, identical-shaped output
(`ForeignPoint(1,2)`/`NativePoint(3,4)`) — `given T = Typeclass.derived` invokes the EXACT SAME `Mirror`-based
`derived` machinery a `derives` clause triggers internally; it is not a lesser or different proof. **This is
the shape MIRROR-01's acceptance test should use** for its "derives-clause-based typeclass derivation"
requirement, since a literal `derives` clause on a Kettle-emitted type is not achievable by construction.

### Pattern 5: `FEATURE-PARITY.md` edits (PARITY-01)

- Rows 132-135 (`Data class Mirror support` / `Sealed hierarchy Mirror support`, currently `🔭 Deferred
  (v2+, phase assigned)`) → flip to `✅ Complete`, citing whatever acceptance test class MIRROR-01's plan adds
  (mirroring the citation style every other `✅ Complete` row already uses, e.g. row 17's FIDELITY-11
  citation).
- The "Enum `Mirror`-adjacent scaffolding" row (currently `🚧 Partial`) — leave as `Partial` unless the new
  acceptance test specifically also proves a full `Mirror.Sum` (not just the narrower `MirroredMonoType`/
  `values`/`valueOf`/`fromOrdinal` scaffolding 04-06 built) for an ENUM specifically, which is a distinct
  question from sealed-hierarchy `Mirror.Sum` (already proven, `Shape`/`Circle`/`Rectangle`/`Triangle`).
- Row 7 in the "Raw Kotlin-Scala interop pain points" table (`Context parameters/receivers`, currently `🔭
  Deferred (v2+, phase assigned — CTXREC-01, Phase 10)`) → flip to `✅ Complete` once CTXREC-01's acceptance
  test is green, and correct its own left-hand description ("Invisible to Scala's `given`/implicit system,
  must pass positionally") since that's the RAW-interop pain point being fixed, not a residual description.
- The dedicated "Context Receivers & Mirror Support (Phase 10, deferred...)" section (rows just above the
  Traceability table) needs both its "Kotlin construct"/"Status" cells and its own section header
  ("...deferred...") updated once each item lands — this is the section CONTEXT.md's own PARITY-01 note calls
  out directly ("closing the loop on rows 132-135").
- **Terminology correction recommended alongside PARITY-01's edit**: `FUTURE-02`'s own label ("Context
  receivers / Kotlin `Raise` DSL translation") and `UnsupportedConstruct.CONTEXT_RECEIVER_OR_RAISE`'s label
  ("context receiver / Raise DSL") both still name the OLD, deprecated Kotlin feature this research found is
  NOT what Kotlin 2.4.0 actually offers (context PARAMETERS, not context receivers) — worth a documentation
  pass while touching this area, though not load-bearing for any requirement's pass/fail.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Synthesizing a legal Scala identifier for a context parameter's name | A `receiverName()`-style synthesis pass (EXT-01's `<this>` workaround) | The real Kotlin IR name directly (`p.name.asString()`) | Measured: `IrParameterKind.Context`'s name is ALREADY a legal, real Kotlin-source identifier — no synthesis needed, unlike `ExtensionReceiver`'s `<this>` |
| A `Mirror` synthesis mechanism for Kettle-emitted types | Any new Kettle-side `Mirror`-instance-building code | Nothing — Scala 3's own typer already synthesizes `Mirror` purely from the type's existing `isCase`/companion-arity shape Kettle's CASE_CLASS/sealed-hierarchy encoding (DATA-01/SEALED-01..03) already produces | Directly measured (this session and the prior arrow-showcase finding): zero Kettle-side Mirror code exists today and it already works, including for generics |
| A body-wrapping transform to make a function "return a context function value" (`LAMBDA`/nested-`DEFDEF`/`ContextResultCount`) | The literal `Foo ?=> R` / `scala.ContextFunction1` TASTY encoding | The `using`-clause (`GIVEN`-flagged `PARAM`) encoding | Measured byte-identical JVM erasure and byte-identical caller syntax for both; the `using` form reuses EXT-01's exact, already-proven pickler machinery with one new flag byte, the other needs three new mechanisms for no measured behavioral gain |

**Key insight:** this phase's hardest-sounding problem (CTXREC-01) resolves, once measured, into the SAME
"it's just another JVM parameter position, TASTY-side syntax is a typechecking-only distinction" pattern this
project already proved for `ExtensionReceiver` in Phase 6 — the temptation to build the more literal,
heavier `ContextFunction1`-based encoding should be resisted unless a real caller-visible behavioral gap in the
`using`-clause encoding is found (none was, in this session's testing).

## Common Pitfalls

### Pitfall 1: Targeting the wrong Kotlin syntax (context receivers instead of context parameters)
**What goes wrong:** Building extraction/mapping code around the OLD unnamed `context(Foo)` receiver-clause
shape (needs `-Xcontext-receivers`, an implicit-receiver-like member-access model) because that's what
`FUTURE-02`'s own existing label and CTXREC-01's requirement prose literally say.
**Why it happens:** The requirement text predates this research; Kotlin's own naming/design changed underneath
it (context receivers -> context parameters is a REDESIGN, not a rename, per JetBrains' own blog post).
**How to avoid:** Target `context(name: Type)` (named context PARAMETERS) — stable, no flag, in Kotlin 2.4.0,
directly confirmed by a real compile this session. A context parameter is referenced by name (`logger.log(...)`)
and does NOT act as an implicit receiver — do not build unqualified-member-access support for it.
**Warning signs:** Any fixture using `-Xcontext-receivers` or writing `context(Foo)` (bare type, no parameter
name) — that flag/syntax targets the deprecated feature.

### Pitfall 2: Assuming `Foo ?=> R` is the ONLY valid "callable via given" TASTY shape
**What goes wrong:** Investing in the `scala.ContextFunction1` + `LAMBDA`/nested-`DEFDEF` + `ContextResultCount`
encoding as the ONLY acceptable interpretation of CTXREC-01's success criterion, because the requirement text
literally names `Foo ?=> R`.
**Why it happens:** The requirement's own prose names the context-FUNCTION-TYPE syntax specifically, but its
underlying INTENT (per its own success-criterion wording) is caller-visible: "invoke by supplying the context
via `given`" — which the simpler `using`-clause shape satisfies identically, measured.
**How to avoid:** Treat this as an open scope-interpretation question for planning (see Open Questions), not a
closed one — this document recommends the `using`-clause shape on effort/risk grounds and CONTEXT.md's own
"same boundary as EXT-01" instruction, but flags the terminology gap explicitly rather than silently resolving
it.
**Warning signs:** A plan that budgets for a NEW TASTY type reference, a body-rewriting transform, and a new
annotation for what CTXREC-01 needs, when neither is required for identical caller-visible behavior.

### Pitfall 3: Forgetting the clause-ordering interaction with `ExtensionReceiver`
**What goes wrong:** A function with BOTH a context parameter and an extension receiver (`described` in
Pattern 1) gets its context parameter placed AFTER the receiver, or the two get merged into one clause.
**Why it happens:** EXT-01's existing code only ever handles ONE optional receiver clause; adding context
parameters naively could either prepend them to `params` (wrong: they'd land in the SAME clause as the
receiver, which real Scala 3 clause syntax forbids mixing `using` and non-`using` params in) or append them
after the receiver (wrong order vs. the measured real erasure).
**How to avoid:** Context parameters form their OWN clause(s), placed BEFORE the receiver clause (if any) and
before the regular-params clause, exactly matching Pattern 1's measured order: Context, then
ExtensionReceiver, then Regular.
**Warning signs:** A hand-built fixture combining `context(...)` with an extension-function receiver
(`described`-shaped) producing a descriptor mismatch against the real Kotlin-compiled host method.

## Code Examples

### Real measured `IrParameterKind.Context` IR dump (this session, `kotlin-compiler:2.4.0`)
```
--- function greet ---
  kind=Context name='logger' type=kettle.sample.Logger
  kind=Regular name='name' type=kotlin.String
--- function greetTwo ---
  kind=Context name='logger' type=kettle.sample.Logger
  kind=Context name='extra' type=kotlin.String
  kind=Regular name='name' type=kotlin.String
--- function described ---
  kind=Context name='logger' type=kettle.sample.Logger
  kind=ExtensionReceiver name='<this>' type=kettle.sample.Box
```

### Real javap output confirming JVM erasure (both Kotlin-side and Scala-side, `using`-clause form)
```
// Kotlin, context(logger: Logger) fun greet(name: String): String
public static final java.lang.String greet(kettle.sample.Logger, java.lang.String);
  descriptor: (Lkettle/sample/Logger;Ljava/lang/String;)Ljava/lang/String;

// Scala 3, def greetUsing(using logger: Logger): String
public static java.lang.String greetUsing(kettle.sample.Logger);
  descriptor: (Lkettle/sample/Logger;)Ljava/lang/String;

// Scala 3, def greetCF: Logger ?=> String   -- IDENTICAL erased descriptor to greetUsing
public static scala.Function1<kettle.sample.Logger, java.lang.String> greetCF();
  descriptor: (Lkettle/sample/Logger;)Ljava/lang/String;
  Signature: ()Lscala/Function1<Lkettle/sample/Logger;Ljava/lang/String;>;   // cosmetic only
```

### Real TASTY AST dump, `using`-clause-plus-regular-params DEFDEF (the shape CTXREC-01 should target)
```
DEFDEF "greetMixed"
  PARAM "logger" -> IDENTtpt Logger, GIVEN
  SPLITCLAUSE
  PARAM "name" -> IDENTtpt String
  IDENTtpt String              // return type
  BLOCK ...
```
(`GIVEN` = `TastyFormat.GIVEN()`, tag 37; `SPLITCLAUSE` = tag 46 — both confirmed live via this repo's own
`AstDecoder`/`TastyFormat` reflection-driven tag naming, not hardcoded.)

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Kotlin "context receivers" (`context(Foo)`, unnamed, `-Xcontext-receivers`, implicit-receiver-like) | Kotlin "context parameters" (`context(name: Type)`, named, no implicit receiver) | Introduced 2.1-2.2 (preview), stabilized 2.4.0 (this project's pin) | This project's own `FUTURE-02` requirement wording and `UnsupportedConstruct.CONTEXT_RECEIVER_OR_RAISE` label both still name the OLD feature; CTXREC-01 should target the NEW one |

**Deprecated/outdated:** Kotlin context receivers (`-Xcontext-receivers`) are being phased out upstream
(JetBrains stated intent to remove them "around 2.3"); do not build new support for that flag/syntax.

## Open Questions

1. **Does `RuntimeBackingSpec.facadeForwarders()` need ANY change beyond the descriptor-building line, once
   `contextParams` exists?**
   - What we know: the descriptor-building formula (`listOfNotNull(receiverParam?.type) + params.map{it.type}`)
     would, by direct analogy, extend cleanly to prepend `contextParams.map { it.type }` — and Pattern 1's
     measured JVM erasure order confirms this position is exactly where Kotlin's own compiled method expects
     it.
   - What's unclear: this was NOT verified by actually emitting a forwarder and confirming a real
     `INVOKESTATIC`/descriptor-safety-check round trip this session (out of this research's time budget — it
     is an implementation-verification step, not a research one).
   - Recommendation: the planner should treat this as a fast, low-risk implementation task with a specific,
     falsifiable prediction to test (the one-line change above), not as an open design question.

2. **Does `scala.deriving.Mirror.Sum` hold for a NESTED (multi-level) Kettle-emitted sealed hierarchy, not
   just the flat `Shape`/`Circle`/`Rectangle`/`Triangle` and generic-case-class shapes this session measured?**
   - What we know: Phase 5's `NestedSealedHierarchyAcceptanceTest` already proves nested sealed hierarchies
     typecheck and exhaustiveness-check correctly at every level via the same `@Child`-annotation machinery
     `Mirror.Sum` synthesis reads from; no code path exists that would treat a nested hierarchy's `@Child` list
     differently for `Mirror` purposes than for pattern-match exhaustiveness purposes.
   - What's unclear: not DIRECTLY re-measured with an actual `Mirror.SumOf` summon against a nested hierarchy
     this session (time-budget tradeoff — this session prioritized the generic-case-class question, which had
     no prior coverage at all, over the nested-hierarchy question, which already has strong indirect evidence).
   - Recommendation: MIRROR-01's acceptance test should include a nested sealed hierarchy case alongside the
     flat one, both as a defensive check and because CONTEXT.md's own investigation list named it explicitly;
     expect it to pass by analogy, but confirm rather than skip.

3. **Should CTXREC-01 target the literal `Foo ?=> R` context-function-type encoding, or the `using`-clause
   encoding this document recommends?**
   - What we know: both are measured to be behaviorally identical for every caller-visible dimension tested
     (JVM erasure, implicit `given` auto-supply, explicit `using` application). The `using`-clause encoding is
     dramatically cheaper to implement (reuses EXT-01's exact machinery) and matches CONTEXT.md's own "same
     boundary as EXT-01" instruction more literally.
   - What's unclear: whether "translated into Scala 3 context functions (`Foo ?=> R`)" in the requirement's
     own text is a literal syntactic mandate or a description of the desired CALLER EXPERIENCE (which the
     `using`-clause shape also delivers). This is a genuine scope-interpretation call, not a technical unknown.
   - Recommendation: proceed with the `using`-clause encoding as primary (this document's recommendation), but
     the plan should say so explicitly and cite this open question, so a reviewer can object before
     implementation rather than after.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `test` task per module — already the project-wide standard |
| Config file | none dedicated — module-level `build.gradle.kts` `test { useJUnitPlatform() }` (unchanged by this phase) |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.<NewAcceptanceTestClass>"` (or `:kettle-tasty-emitter:test`/`:kettle-mapper:test` for lower-level unit tests) |
| Full suite command | `./gradlew build --continue` (both `-PscalaTestVersion=3.3.8` and `=3.8.4` legs, per this project's established VERSCFG-01..04 matrix discipline), plus `:kettle-model:checkModelPurity` |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|--------------|
| CTXREC-01 | A real Kotlin `context(foo: Foo)`-parameter function is emitted as a callable-via-`given` Scala 3 DEFDEF and EXECUTES correctly when a real Scala 3 caller supplies the context (both implicit auto-supply and explicit `using` application) | acceptance (real kotlinc -> real Kettle plugin -> real scalac -> real JVM execution) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ContextParameterAcceptanceTest"` | ❌ Wave 0/1 — new test class, mirroring `ExtensionReceiverIrProbeTest`'s IR-probe pattern plus `FunctionTypeAcceptanceTest`'s real-pipeline-execution pattern |
| CTXREC-01 | IR extraction ground truth (`IrParameterKind.Context`'s name/order/kind, promoted from this research's ad hoc probe to a permanent frozen-constant test, mirroring `ExtensionReceiverIrProbeTest`) | unit (IR probe) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ContextParameterIrProbeTest"` | ❌ Wave 0/1 |
| MIRROR-01 | `Mirror.Product`/`Mirror.Sum` for a Kettle-emitted data class/sealed hierarchy, PLUS a `given Typeclass[KettleType] = Typeclass.derived`-shaped typeclass derivation, EXECUTED with real values | acceptance (real pipeline) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.MirrorAcceptanceTest"` | ❌ Wave 0/1 — new test class, mirroring `FunctionTypeAcceptanceTest`'s harness usage |
| PARITY-01 | `FEATURE-PARITY.md` rows 132-135 and the CTXREC-01 row/section reflect the above once green | manual-only (documentation edit, not a test) | n/a — reviewed by the plan-checker/verifier reading the diff | n/a |

### Sampling Rate
- **Per task commit:** targeted `--tests` run for the new/changed test class(es) above.
- **Per wave merge:** full downstream gate (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test
  :kettle-compiler-plugin:test :kettle-gradle-plugin:test`), both Scala matrix legs — this project's own
  established closing-plan discipline (04-13/05-06/06-06/07-02/09-04 all did this before ticking requirements).
- **Phase gate:** full suite green (`./gradlew build --continue` both legs + `checkModelPurity`) before
  `/gsd:verify-work`, and only the closing plan may mark CTXREC-01/MIRROR-01/PARITY-01 `[x]` in
  REQUIREMENTS.md, per this project's own multi-plan-requirements bookkeeping discipline (see project memory:
  "executor marks multi-plan requirements complete too early").

### Wave 0 Gaps
- [ ] `ContextParameterIrProbeTest.kt` (`kettle-compiler-plugin`) — freezes `IrParameterKind.Context`'s real
  name/order/kind shape as permanent constants (this research's own scratch probe, promoted to a real test;
  do NOT recreate the scratch `ZZZContextParamProbeTest.kt` this research wrote and deleted — write it fresh
  as a permanent, properly-named test) — covers CTXREC-01.
- [ ] `ContextParameterAcceptanceTest.kt` (`kettle-compiler-plugin`) — real pipeline, both the `using`-clause
  shape (or whichever shape planning settles on per Open Question 3) and the mixed context+regular-params
  clause shape (Pattern 3) — covers CTXREC-01.
- [ ] `MirrorAcceptanceTest.kt` (`kettle-compiler-plugin`) — `Mirror.Product`/`Mirror.Sum`/`derives`-equivalent
  derivation, including a generic case class and a nested sealed hierarchy — covers MIRROR-01.
- [ ] No new test framework/config needed — JUnit 5 + the existing `KettleCompilation`/`KettleEmittedClasspath`/
  `ScalaOracle` harnesses cover every shape this phase needs.

## Sources

### Primary (HIGH confidence — direct measurement against this repo's pinned toolchain, this session)
- `KettleCompilation.compile` (real `kotlin-compiler:2.4.0`, no flags) — `IrParameterKind.Context`'s real
  name/order/kind shape, and confirmed `context(name: Type)` compiles with zero extra compiler flags.
- `javap -p -s -v` against real kotlinc-compiled `.class` output — `context(...)` erasure to leading JVM
  parameters.
- `scala-cli`/`ScalaOracle.compile` (real `scala3-compiler_3:3.3.8`) + this repo's own `AstDecoder`/`TastyDump`
  — real TASTY `ASTs` section dumps for `Foo ?=> R`, `using`-clause methods, and the mixed-clause shape.
- `javap -p -s -v` against real scalac-compiled `.class` output — confirmed identical erasure for both Scala 3
  encodings.
- A real `scala-cli run` execution — confirmed identical caller-visible behavior (implicit `given` auto-supply
  and explicit `using` application) for both Scala 3 encodings.
- A real `kettle-compiler-plugin` + `KettleEmittedClasspath` + `ScalaOracle` round trip — confirmed
  `Mirror.ProductOf` works for a GENERIC Kettle-emitted data class, with correct runtime field extraction.
- A real `scala-cli run` execution — confirmed `given Typeclass[T] = Typeclass.derived` (for a
  non-`derives`-clause-bearing type) produces identical output to a genuinely `derives`-clause-native
  comparison type.
- This repo's own source: `IrModuleExtractor.kt` (lines ~287-330, `extractFunction`), `KotlinToScala3Mapper.kt`
  (lines ~749-838, `mapFunction`), `Scala3TreePickler.kt` (lines ~382-460, `defDef`), `RuntimeBackingSpec.kt`
  (lines ~256-300, `facadeForwarders`), `KotlinDecls.kt`/`Scala3Tree.kt` (model shapes), `UnsupportedFeature.kt`
  (`CONTEXT_RECEIVER_OR_RAISE`) — read directly this session.

### Secondary (MEDIUM confidence — official docs, cross-checked against the direct measurements above)
- [kotlinlang.org: "What's new in Kotlin 2.4.0"](https://kotlinlang.org/docs/whatsnew24.html) — context
  parameters promoted to Stable in 2.4.0.
- [JetBrains blog: "Kotlin 2.4.0 Released"](https://blog.jetbrains.com/kotlin/2026/06/kotlin-2-4-0-released/)
  — same claim, independent source.
- [kotlinlang.org: "Context parameters"](https://kotlinlang.org/docs/context-parameters.html) — exact
  `context(name: Type)` syntax, `_`/`contextOf<T>()` anonymous form, explicit-context-argument flag scope.
- [JetBrains blog: "Update on Context Parameters" (April 2025)](https://blog.jetbrains.com/kotlin/2025/04/update-on-context-parameters/)
  — context receivers -> context parameters redesign history, stated removal intent for context receivers.

### Tertiary (LOW confidence — none used; every claim above was either directly measured or corroborated by an
official JetBrains/kotlinlang source)

## Metadata

**Confidence breakdown:**
- Standard stack (Kotlin-side syntax target): HIGH — directly compiled against the pinned `kotlin-compiler:
  2.4.0`, cross-checked with two independent official JetBrains/kotlinlang sources.
- Architecture (IR shape, TASTY encodings, JVM erasure, caller behavior, Mirror behavior): HIGH — every claim
  is a direct measurement taken this session (IR dumps, javap output, TASTY AST dumps, real executed output),
  not inferred or assumed.
- Runtime-backing forwarder reuse (Open Question 1): MEDIUM — a strong, specific, falsifiable prediction from
  reading the real forwarder-building code, but not itself verified by emitting a forwarder this session.
- Nested-sealed-hierarchy Mirror.Sum (Open Question 2): MEDIUM — strong indirect evidence (shared `@Child`
  machinery already proven for both purposes), not directly re-measured this session.
- Scope interpretation (`?=>` literal vs. `using`-clause encoding, Open Question 3): a judgment call, not a
  fact — flagged explicitly rather than silently resolved.

**Research date:** 2026-08-28
**Valid until:** Kotlin/Scala 3 versions are pinned via Gradle properties and only move on an explicit version
bump (VERSCFG-01/02); this document's findings are tied to `kettleKotlinVersion=2.4.0` and
`kettleScalaLtsVersion`/`kettleScalaLatestVersion`'s CURRENT values (3.3.8/3.8.4) — re-verify the Pattern 1/2/3
measurements if either pin changes before this phase is implemented.
