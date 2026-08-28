emittedTastyCount: 29
unsupportedCount: 241

| UnsupportedConstruct | count |
|---|---|
| applied generic type | 0 |
| higher-kinded type | 0 |
| Kotlin function type | 239 |
| nested class | 0 |
| nested-class type reference | 0 |
| method-level type parameter | 0 |
| context receiver / Raise DSL | 0 |
| suspend function | 0 |
| reified type parameter | 0 |
| delegated property | 0 |
| default argument | 0 |
| operator overload | 0 |
| type alias | 0 |
| multiple upper bounds | 0 |
| declaration in the default (unnamed) package | 0 |
| name that is not a plain identifier | 0 |
| sealed hierarchy with an unemittable child | 2 |
| member name collision with a synthesized member | 0 |
| unsupported construct | 0 |

Measured (not estimated) on 2026-08-28 against the real vendored arrow-core 2.2.3 subset (08-01,
`ArrowSourceFixture`, 28 `.kt` files), through the real Kettle pipeline, on `-PscalaTestVersion=3.3.8`:
`ArrowEmittedClasspath.output.files.count { it.endsWith(".tasty") }` is 29 and
`ArrowEmittedClasspath.output.kettleWarnings.size` is 241.

**Top constructs by count, and what closing each would require:**

1. **Kotlin function type (239 of 241, the overwhelming majority).** Every one of these is a real Arrow
   member whose signature includes a Kotlin function-typed parameter or receiver — `.map`, `.flatMap`,
   `.fold`, `.filter`, the entire `arrow.core.raise` DSL (`Raise<E>.() -> A`-shaped), `Atomic.update`/
   `loop`/`tryUpdate`, `Iterable.flattenOrAccumulate`, `Ior.flatten`, and more. Closing this is a genuine
   v2-scale feature, not a bug fix: it means mapping `kotlin.FunctionN`/an extension-function-type reference
   to a real `scala.FunctionN` (or `Recv ?=> A => B`-shaped) TASTY type, choosing how a Kotlin lambda
   PARAMETER is represented at a Scala 3 call site (SAM-conversion semantics differ between the two
   languages), and giving `ModuleFacadeRuntimeBacking`'s forwarders a way to bridge a
   `kotlin.jvm.functions.FunctionN` argument to/from a `scala.FunctionN` one at the JVM bytecode boundary —
   this is the single largest lever on Kettle's real-world Arrow coverage, by a wide margin.
2. **Sealed hierarchy with an unemittable child (2 of 241).** Both instances are
   `arrow.core.raise.RaiseCancellationException`'s own `@Child` list pointing at a non-public subclass
   (`NoTraceImpl`) Kettle cannot itself emit — SEALED-01's own registry category, already tracked, already
   diagnosable (Kettle emits `RaiseCancellationException` as an ordinary open type instead of a sealed one
   rather than silently mis-picturing its hierarchy). Closing this narrow case would mean either representing
   a non-public sealed-hierarchy member some other way, or accepting Kotlin's own visibility choice as a
   permanent, correctly-diagnosed limitation — it does not generalize the way the function-type gap does.
3. **Every other category: 0.** Real Arrow's surface, once the two categories above are set aside, is
   fully representable by Kettle today — no applied-generic-type, higher-kinded-type, nested-class,
   method-type-parameter, type-alias, multiple-upper-bounds, or name-collision refusal fired even once
   against the real vendored subset. This is the honest, durable answer to "how far is Kettle from full
   Arrow support": ONE feature (Kotlin-lambda-parameter representability) accounts for essentially the
   entire remaining gap.
