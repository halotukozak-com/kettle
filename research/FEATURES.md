# Feature Research

**Domain:** Cross-language compiler interop — Kotlin compiler plugin emitting Scala 3 TASTY **Researched:** 2026-08-01
**Confidence:** MEDIUM (TASTY's official overview docs confirm the format captures full post-typecheck ASTs and
Scala-3-specific constructs like unions/intersections/parameterized traits, but the spec itself does not publicly
enumerate a field-by-field mapping for every AST node kind — tree-shape details below are inferred from JVM bytecode
behavior of both languages, cross-checked with official Kotlin docs and the Scala 3 TASTY overview. Byte-level claims
about Kotlin coroutine/delegate internals are sourced from community deep-dives, not official spec, and are flagged LOW
where that is the sole source.)

## Feature Landscape

### Table Stakes (Users Expect These)

These are the features PROJECT.md already names as v1 requirements. Without all of them, "a Kotlin library behaves as
native Scala 3" is false, and the whole value proposition collapses back to "just use Java interop."

| Feature                                                               | Why Expected                                                                                                                                                                                                          | Complexity  | Notes                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
|-----------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Classes/interfaces + inheritance                                      | Baseline OOP mapping; everything else builds on this                                                                                                                                                                  | LOW–MEDIUM  | Kotlin classes/interfaces and Scala 3 classes/traits are both compiled to ordinary JVM classes/interfaces already — the JVM shapes are nearly identical. Main work is re-expressing Kotlin IR class/member trees as TASTY class/member trees (symbol tables, `Definitions` linkage) rather than a semantic gap.                                                                                                                                                                                                                                                                                       |
| Data classes → case classes                                           | Kotlin data classes and Scala case classes serve the same purpose (value-style equality/copy/destructuring) and users expect `copy()`, structural `equals`/`hashCode`, and pattern-match destructuring to "just work" | MEDIUM      | Kotlin auto-generates `equals`/`hashCode`/`toString`/`copy`/`componentN()`; Scala case classes auto-generate `equals`/`hashCode`/`toString`/`copy`/`unapply`/`productElement`. The generated *methods* differ in name and shape (`componentN` vs `productElement`+`unapply`), so faithful emission means synthesizing genuine case-class-shaped TASTY members, not just copying Kotlin's synthetic methods as-is.                                                                                                                                                                                     |
| Sealed classes/interfaces → sealed hierarchies                        | This is Arrow's (and most idiomatic Kotlin FP code's) primary modeling tool for ADTs; without it, exhaustive `match` on a Kotlin `Either`/`Option`-style type is impossible from Scala                                | MEDIUM–HIGH | Map to a **sealed trait/abstract class + case-class subtypes** (not a Scala 3 `enum`) — see Dependency notes below for why enums are the wrong default target. Requires: (a) marking the base type `sealed` in TASTY so the Scala 3 compiler's exhaustiveness checker can enumerate known subtypes, (b) correct subtype linkage even when Kotlin permits subclasses to live in separate files (same-module sealed hierarchies, allowed since Kotlin 1.5), (c) faithful translation of each subtype's shape (many sealed subtypes are themselves data classes, e.g. Arrow's `Either.Left`/`Right`).    |
| Extension functions → Scala 3 extension methods                       | Named explicitly by user; Arrow's entire API surface (`.left()`, `.map`, `.getOrElse`, typeclass-style extensions) is delivered as extension functions                                                                | MEDIUM      | Both compile to a static-ish method with the receiver as an implicit first parameter — the JVM shapes are structurally close. The gap is that Scala 3 needs the TASTY tree tagged with the `Extension` modifier/flag (and typically grouped under an `extension (x: T)` clause) so that `receiver.method()` dot-syntax resolves; without that tag it's just a static helper method, not a discoverable extension. Kotlin's receiver-as-first-JVM-arg convention and Scala 3's extension-method convention are compatible enough that this is a tagging/reshaping problem, not a semantic-gap problem. |
| Objects/companion objects → Scala objects                             | Singletons and static-style members are pervasive in both languages (factory methods, constants, typeclass instances)                                                                                                 | LOW–MEDIUM  | Both Kotlin objects and Scala objects compile to a singleton class with a static `INSTANCE`/`MODULE$` field — already structurally aligned at the JVM level. For *companion* objects specifically, TASTY needs the companion-linkage relationship (class ↔ its companion module) recorded explicitly so Scala 3 treats members as "on the companion," not just an unrelated nested object.                                                                                                                                                                                                            |
| Generics + variance (in/out ↔ -/+)                                    | Kotlin and Scala 3 both use declaration-site variance with near-identical semantics; Arrow's `Either<out A, out B>` etc. depend on this                                                                               | LOW–MEDIUM  | This is the cleanest mapping in the whole feature set: Kotlin `out T`/`in T` correspond directly to Scala `+T`/`-T`. Star-projections (`List<*>`) and use-site variance (Kotlin's `List<out T>` at call sites, closer to Java wildcards) need explicit handling since Scala 3 doesn't have use-site variance in the same form — likely projected to existential-ish bounds or the declared variance, needs a concrete decision per case.                                                                                                                                                              |
| Top-level functions/properties                                        | Scala 3 (unlike Scala 2) supports genuine top-level defs/vals, so this is a first-class target, not a package-object workaround                                                                                       | LOW         | Good fit: Kotlin already compiles top-level declarations into a synthetic `FooKt` facade class; Scala 3 TASTY needs top-level defs represented directly (no wrapper class exposed), which TASTY supports natively since Scala 3 dropped the package-object requirement for top-level members.                                                                                                                                                                                                                                                                                                         |
| Enum classes → Scala 3 enums                                          | Direct conceptual match; both are closed sets of singleton-like cases                                                                                                                                                 | LOW–MEDIUM  | Kotlin `enum class` (fixed set of instances, optionally with constructor args and abstract members per-entry) maps cleanly onto Scala 3 `enum` (which also supports per-case constructor args and can carry abstract members). This is a much cleaner 1:1 mapping than sealed-class-hierarchy handling — keep enum-class support separate/simpler from general sealed-hierarchy support (see dependency notes).                                                                                                                                                                                       |
| Method-body IR translation (control flow, `when`, `if`, loops, calls) | Every table-stakes construct above is empty scaffolding unless the *bodies* of methods (the actual logic) are translated faithfully — TASTY stores full post-typecheck ASTs, not just signatures                      | HIGH        | This is the largest hidden table-stakes item, easy to underweight because it's not called out as its own PROJECT.md checkbox but is implied by "generated TASTY represents Kotlin data classes / extension functions / etc." A `when` expression over a sealed hierarchy needs to become a genuine Scala 3 `match` (or the underlying `if`/`isInstanceOf` chain) in the TASTY tree — this is where "does downstream Scala code actually get correct exhaustiveness checking and correct runtime behavior" gets decided, not just at the type-signature level.                                         |

### Differentiators (Competitive Advantage)

Harder features. These are what make Kettle useful for **real** Kotlin libraries (like Arrow) rather than toy classes,
but each carries meaningfully higher translation risk and should come after table stakes are proven end-to-end.

| Feature                                                                    | Value Proposition                                                                                                                                                                                                                                          | Complexity  | Notes                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       |
|----------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Default & named parameters                                                 | Extremely common in idiomatic Kotlin APIs (including Arrow's constructors/DSL builders); without it, every call site loses ergonomics and Scala consumers must supply every argument                                                                       | MEDIUM      | Actually a *favorable* pairing: Scala already has its own default-parameter mechanism (synthetic `x$default$N` companion methods) and native named-argument call syntax, so the target shape already exists in Scala 3's own compiler model — this isn't "bytecode-hack vs bytecode-hack," it's "two different synthetic-method conventions for the same source-level feature," and TASTY represents defaults as tree-level default value expressions above the bytecode layer. The real cost is faithfully re-expressing Kotlin's default-value *expressions* (which can be arbitrary code referencing earlier parameters) as Scala-compatible TASTY trees, which requires general expression-IR translation — this pulls in the same complexity as method-body translation above.                                                                                                                         |
| Operator overloading                                                       | Kotlin's `operator fun plus/get/set/invoke/compareTo/...` conventions correspond to Scala's symbolic-method convention (`+`, `apply`, `update`, ordering) — supporting this lets `a + b`, `xs(i)`, `f(x)` "just work" from Scala on a Kotlin-authored type | MEDIUM      | Not a semantic gap — the two languages use different *naming conventions* for the same JVM mechanism (a method the language recognizes specially at call sites). Since we control the emitted TASTY method name directly (not constrained to reuse Kotlin's `plus`/`get`/`invoke` names), each Kotlin operator convention can be re-emitted under Scala's symbolic name. Requires a maintained conversion table (Kotlin operator name → Scala operator symbol) and correct arity/variance handling per operator.                                                                                                                                                                                                                                                                                                                                                                                            |
| Nullable types (`T?`) — fidelity choice                                    | Kotlin's null-safety is central to its API design (nearly every Arrow signature uses `T?` or `Either`); getting this wrong makes every Kotlin API feel like raw Java interop again, defeating the project's core value proposition                         | MEDIUM–HIGH | Two real target options, not a settled decision: **(a)** emit as a plain (non-null) type, matching today's Java-interop behavior — cheap, but loses the null-safety information Kotlin encodes, so this is really just "no worse than Java interop." **(b)** emit as Scala 3's `T                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           | Null` union type under its **explicit nulls** feature — a closer semantic match (Kotlin `T?` and Scala 3 `T | Null` are structurally very similar: both are "ordinary type or a null value" unions), but explicit nulls is an **opt-in, non-default Scala 3 compiler flag**, so downstream consumers only get real safety if they've enabled it, and mixing explicit-nulls types into a codebase that hasn't enabled the flag has rough edges. This needs an explicit decision, not an assumption — recommend option (b) as the differentiator (real fidelity), gated behind detecting/flagging when the consuming project has explicit nulls enabled, falling back to (a) otherwise. |
| Delegated properties (`by lazy`, `Delegates.observable`, custom delegates) | Common idiom in Kotlin for lazy singletons, observable state, and custom property semantics — appears throughout real-world Kotlin code                                                                                                                    | MEDIUM      | At the JVM level a delegated property is "just" a hidden field holding a delegate object plus a getter/setter that calls `getValue()`/`setValue()` on it — there is no special bytecode magic, so the underlying value is reachable through ordinary method calls regardless of what TASTY tree shape is chosen. The pragmatic path: expose as a plain `val`/`var` backed by a getter/setter that forwards to the delegate — functionally correct dot-syntax access from Scala, without attempting to reconstruct Scala's own `lazy val` bitmap-field mechanism (which has a different internal shape). Full fidelity (e.g., making a `by lazy` val show up as an idiomatic Scala `lazy val` in TASTY, rather than a def-backed getter) is a nice-to-have refinement, not required for correctness.                                                                                                         |
| Inline functions with `reified` type parameters                            | Common in Kotlin generic utility APIs (e.g. `inline fun <reified T> ...`) including some Arrow helpers                                                                                                                                                     | HIGH        | `reified` only exists because the Kotlin compiler inlines the function body at every call site and substitutes the concrete type — there is no non-inlined JVM method carrying the same runtime-type-availability behavior. This means the *feature itself* (as Kotlin defines it) cannot be represented as a single ordinary TASTY method signature; genuine fidelity would require either (a) treating it like a Scala 3 `inline def` with a `scala.compiletime` type-class-tag style mechanism (a real but nontrivial re-implementation on the Scala side, since Scala's own reified-type story is `ClassTag`/`TypeTest`-based, not inline-substitution-based), or (b) emitting a type-erased fallback signature that compiles but loses the reification guarantee. Treat as differentiator-tier at best; do not assume this is solvable with the same machinery as ordinary inline/generic translation. |
| `when` exhaustiveness ↔ Scala 3 `match` exhaustiveness                     | Arrow-style code relies heavily on exhaustive `when` over sealed hierarchies; Scala users expect the equivalent compiler-enforced exhaustiveness on `match`                                                                                                | MEDIUM      | This mostly falls out "for free" once (a) sealed-hierarchy translation (table stakes) and (b) method-body IR translation (table stakes) are both correct — Scala 3's own compiler performs exhaustiveness checking on `match` against whatever sealed hierarchy TASTY declares, so there's no separate exhaustiveness-checking logic to build. The remaining differentiator-tier work is translating Kotlin `when` expressions (which support subject-less boolean chains, range checks, multiple labels per branch, and `is` type checks) into the closest faithful Scala 3 `match` pattern shape, rather than a generic `if`-chain that would compile but wouldn't get exhaustiveness checking from Scala's compiler.                                                                                                                                                                                     |
| Companion-object factory patterns as Scala 3 `apply`/smart constructors    | Idiomatic in both ecosystems (Kotlin: `companion object { fun of(...) }`, Scala: companion `apply`) — Arrow leans on this for constructing `Either`/`Option`/etc. via extension-style helpers                                                              | LOW–MEDIUM  | Mostly inherits from companion-object support (table stakes) plus default/named-parameter support; the main differentiator-tier addition is recognizing Kotlin factory-method naming conventions (`of`, `invoke`-via-companion, etc.) and optionally re-exposing them under Scala's `apply` convention so `Foo(...)` call syntax works from Scala, not just `Foo.of(...)`.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |

### Anti-Features (Explicitly Out of Scope for v1)

Features that look appealing (full Kotlin coverage, "everything that's possible" as stated in PROJECT.md) but would sink
the schedule or introduce open research problems if attempted before the core pipeline is proven.

| Feature                                                                                                                                                                         | Why Requested                                                                                                                                                                                                                          | Why Problematic                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               | Alternative                                                                                                                                                                                                                                                                                                                                                   |
|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Coroutines / `suspend` functions — full semantic translation                                                                                                                    | Coroutines are everywhere in modern Kotlin, and Arrow itself has coroutine-flavored APIs; "everything that's possible" suggests covering them                                                                                          | `suspend` functions are compiled via a continuation-passing-style transform: the compiler rewrites the function into a state machine, appends a hidden `Continuation` parameter, and changes the return type to `Any?` with a sentinel for "suspended." There is no equivalent language-level construct in Scala 3's core (no built-in coroutine/continuation primitive tied to the type system) — a faithful translation would mean either emitting Scala 3 signatures that reference Kotlin's `Continuation`/`kotlinx.coroutines` runtime types directly (workable but is really "Java-interop-style raw exposure," not native fidelity) or building a from-scratch effect-translation layer (an open research project on its own, not a v1-scope feature). | Ship without `suspend` support in v1. If a Kotlin library exposes `suspend` APIs, exclude those members from TASTY generation (or expose them at the raw-JVM-signature level, equivalent to today's Java interop) rather than attempting semantic translation. Revisit once the non-coroutine pipeline is proven — PROJECT.md already lists this as deferred. |
| Full Java-interop edge cases (checked exceptions modeling, `@JvmStatic`/`@JvmOverloads`/`@JvmName` interop annotation semantics, wildcard-heavy generic Java-facing signatures) | Kotlin has a rich set of JVM-interop annotations specifically to control how it looks from Java; tempting to fully honor all of them for "maximum compatibility"                                                                       | These annotations exist to shape Kotlin's *Java*-facing surface, which is a different target than Kotlin's own semantic model — chasing every interop annotation risks building a Java-compatibility layer instead of a Kotlin-to-Scala3-native-semantics layer, which is explicitly not the goal (PROJECT.md: "full native fidelity instead of lossy Java interop").                                                                                                                                                                                                                                                                                                                                                                                         | Translate from Kotlin's own semantic/IR model (what the Kotlin compiler frontend sees), not from the Java-facing bytecode view. Treat `@JvmStatic`/`@JvmName`/etc. as irrelevant to TASTY generation since they target a different consumer (javac), not Scala 3.                                                                                             |
| Kotlin Multiplatform-specific constructs (`expect`/`actual` declarations, platform-specific source sets)                                                                        | Arrow and other modern Kotlin libraries are increasingly multiplatform, so "handle everything Arrow uses" could be read as needing multiplatform awareness                                                                             | This project is explicitly JVM-only (PROJECT.md constraint); `expect`/`actual` resolution is a build-system/multi-target concept with no meaning once you're only ever compiling the JVM target's actual bytecode. Attempting to model this would require reasoning about source sets the compiler plugin has no visibility into at JVM-target compile time.                                                                                                                                                                                                                                                                                                                                                                                                  | Only ever compile/read the JVM-target actual declarations (what `kotlinc -Xmulti-platform` already resolves to for the JVM target) — from the plugin's point of view this looks like ordinary JVM Kotlin, no special handling needed or possible.                                                                                                             |
| Context receivers / context parameters (used by Arrow's `Raise<E>` DSL for typed errors)                                                                                        | Arrow's modern typed-error API (`Raise` DSL) is built on Kotlin context receivers, so "validate against real-world Arrow" could be read as requiring this                                                                              | Kotlin context receivers are themselves an experimental, still-evolving Kotlin feature (acknowledged as such by Kotlin's own docs), and their intended long-term replacement (context parameters) was still stabilizing as of this research. Building translation for a moving-target experimental host-language feature, into a Scala 3 near-equivalent (context function types / `given` clauses) that itself has its own nuances, is a second experimental-to-experimental translation layered on top of an already-ambitious project.                                                                                                                                                                                                                     | Validate against Arrow's stable, non-context-receiver surface first (`Either`, `Ior`, sealed hierarchies, extension functions, generics — all present without needing `Raise`/context receivers). Treat `Raise`-DSL/context-receiver support as a clearly-labeled future milestone, not a v1 Arrow-validation blocker.                                        |
| Reconstructing genuine Scala 3 `lazy val` / native delegate semantics bit-for-bit                                                                                               | Delegated properties look like they "should" map to Scala's own `lazy val` mechanism for maximum idiomaticity                                                                                                                          | Kotlin's delegate mechanism (hidden field holding a `Lazy`/delegate object + forwarding getter) and Scala's `lazy val` mechanism (bitmap flag field + double-checked init inlined into the accessor) are different internal shapes; forcing a byte-for-bit reconstruction of Scala's mechanism from Kotlin's is unnecessary work since a plain forwarding getter/setter is already functionally correct and dot-syntax-compatible.                                                                                                                                                                                                                                                                                                                            | Expose delegated properties as ordinary get/set-backed members (see Differentiators table) rather than attempting to synthesize Scala's specific `lazy val` internal bytecode pattern.                                                                                                                                                                        |
| HKT (higher-kinded type) emulation layers                                                                                                                                       | Older functional-Kotlin material (and older Arrow versions, pre-0.11) used a `Kind<F, A>`-style emulation trick to fake higher-kinded types, which might look like something worth specially supporting for "FP library compatibility" | Modern Arrow (the version actively maintained and the realistic v1 validation target) dropped the `Kind`/higher-kinded emulation pattern in favor of concrete generic types + suspend-based composition; building special support for the old emulation pattern would target a largely historical API shape rather than the library surface real users depend on today.                                                                                                                                                                                                                                                                                                                                                                                       | Validate against current Arrow (concrete `Either`/`Option`/`Ior` and friends, ordinary generics), not the pre-0.11 HKT-emulation-era API. Confirm current Arrow module structure at implementation time since library structure may have shifted further since this research.                                                                                 |

## Feature Dependencies

```
Classes/interfaces + inheritance (foundation)
    ├──requires──> Generics + variance (class type parameters need variance translation)
    ├──enables───> Data classes → case classes
    ├──enables───> Sealed classes/interfaces → sealed hierarchies
    ├──enables───> Objects/companion objects → Scala objects
    └──enables───> Enum classes → Scala 3 enums

Method-body IR translation (control flow, calls, `when`/`if`)
    ├──enables───> `when` exhaustiveness ↔ match exhaustiveness   (needs sealed hierarchies too)
    ├──enables───> Default parameter *value expressions* (arbitrary code)
    └──enables───> Operator overloading (call-site translation of `a + b` etc.)

Sealed classes/interfaces → sealed hierarchies
    └──requires──> Data classes → case classes (most real sealed subtypes, e.g. Arrow's
                    Either.Left/Right, are themselves data classes)
    └──enhances──> `when` exhaustiveness ↔ match exhaustiveness

Extension functions → Scala 3 extension methods
    └──requires──> Classes/interfaces + inheritance (needs a resolvable receiver type)
    └──enhances──> Companion-object factory patterns (Arrow's `.left()`/`.right()`-style helpers)

Objects/companion objects → Scala objects
    └──enables───> Companion-object factory patterns as Scala 3 `apply`/smart constructors
    └──enhances──> Default & named parameters (factory methods are where these show up most)

Nullable types (T?) fidelity choice
    └──conflicts (partially)──> downstream consumers without explicit-nulls enabled
                                  (the `T | Null` target option only pays off if the
                                  consuming Scala 3 project opts into explicit nulls)

Inline + reified generics
    └──conflicts──> ordinary method-signature translation (reified types have no single
                     non-inlined JVM signature to translate — fundamentally different shape)

Coroutines/suspend (anti-feature)
    └──conflicts──> "native fidelity" framing (would surface Kotlin runtime types directly,
                     which is the Java-interop pattern the project exists to avoid)

Context receivers / Raise DSL (anti-feature)
    └──requires (if ever built)──> stable Kotlin context-parameters feature landing first
                                     (currently experimental, moving target)
```

### Dependency Notes

- **Sealed hierarchies should not default to Scala 3 `enum`, even though `enum` is the newer, cleaner Scala 3 ADT
  construct.** Scala 3 enums require all cases to be declared together in one enum body with a shared, regular shape.
  Kotlin sealed classes/interfaces impose no such constraint — subclasses can be `data class`, plain `class`, or nested
  `object`, can live in separate files (same-module sealed hierarchy, permitted since Kotlin 1.5), and can carry
  arbitrary extra members per subtype. The general, always-correct target is a **sealed trait/abstract class +
  independent case-class/object subtypes**; reserve Scala 3 `enum` emission specifically for the narrower case of Kotlin
  `enum class` (fixed, uniform, closed set of instances), which really is a 1:1 match.
- **Data classes → case classes is a prerequisite for sealed-hierarchy fidelity**, not an independent feature, because
  the overwhelming majority of real sealed-class subtypes in idiomatic Kotlin (including Arrow's `Either.Left(value)`/
  `Right(value)`) are themselves data classes. Shipping sealed-hierarchy support without solid data-class translation
  would only handle the (rarer) object-only sealed hierarchies.
- **Method-body IR translation is the hidden dependency underneath almost every other checkbox.** PROJECT.md's
  requirements list reads like a set of independent, checkable items ("represents data classes," "represents extension
  functions," etc.), but every one of them only matters if the *code inside* those declarations is also translated
  correctly — a perfectly-shaped empty case class is trivial; a case class whose methods actually run Kotlin business
  logic (as in Arrow) requires full expression/statement IR translation to be correct. Treat this as its own phase-sized
  concern, not folded silently into "data classes" or "extension functions."
- **The nullable-types fidelity choice interacts with downstream consumer configuration**, which is unusual among these
  features — most translation choices are unilateral (Kettle decides, done), but choosing the `T | Null` union-type
  target only delivers value if the consuming Scala 3 project has opted into the `-Yexplicit-nulls`-style feature. This
  is worth flagging explicitly for the roadmap/requirements phase as a decision point, not an implementation detail.

## MVP Definition

### Launch With (v1)

Directly mirrors PROJECT.md's Active requirements — this is deliberately the same list, re-expressed with the dependency
reasoning above made explicit.

- [ ] Classes/interfaces + inheritance — foundation everything else depends on
- [ ] Data classes → case classes — required both standalone and as a prerequisite for sealed-hierarchy fidelity
- [ ] Sealed classes/interfaces → sealed trait + case-class hierarchies (not `enum`) — core Arrow-validation target
  (`Either`, `Ior`)
- [ ] Extension functions → Scala 3 extension methods (with correct `Extension` tagging) — core Arrow-validation target
- [ ] Objects/companion objects → Scala objects (with companion linkage) — needed for factory-style construction
  patterns pervasive in Kotlin/Arrow
- [ ] Generics + declaration-site variance (`out`/`in` ↔ `+`/`-`) — needed for `Either<out A, out B>`-style Arrow
  generics
- [ ] Enum classes → Scala 3 enums — cleanest, lowest-risk mapping, worth including in v1 for completeness
- [ ] Top-level functions/properties — natural fit given Scala 3 already supports top-level defs
- [ ] Method-body IR translation for control flow used inside the above (calls, `if`, `when` over sealed types) —
  otherwise the shapes above are empty scaffolding
- [ ] End-to-end acceptance test: real Scala 3 project depends on a Kettle-built Kotlin library and `scalac`
  resolves/typechecks it
- [ ] Per-feature automated test suite (explicit user priority)
- [ ] Validation against Arrow's stable core surface (`Either`, `Option`, `Ior`, extension functions, generics) —
  excluding `Raise`/context-receiver-based APIs

### Add After Validation (v1.x)

Trigger: v1 pipeline proven end-to-end against Arrow's stable surface; these extend fidelity without touching the core
pipeline shape.

- [ ] Default & named parameters — add once method-body/expression IR translation (built for v1) is solid, since
  default-value expressions reuse that machinery
- [ ] Operator overloading — add once extension-method emission (v1) is solid, since it's largely a naming-convention
  layer on the same mechanism
- [ ] Nullable types (`T?`) fidelity — resolve the `T | Null`-vs-plain-type decision once there's a real downstream
  Scala 3 consumer to validate against (need to know whether validation targets enable explicit nulls)
- [ ] Delegated properties (plain getter/setter forwarding, not native `lazy val` reconstruction) — add once basic
  property translation is proven
- [ ] Companion-object factory patterns re-exposed as `apply` — natural follow-on once companion objects (v1) and
  default parameters (v1.x) both exist

### Future Consideration (v2+)

- [ ] Inline functions with `reified` type parameters — defer until there's a concrete decision on which fallback
  strategy (inline-def re-implementation vs erased-signature fallback) to pursue; treat as a research spike, not a
  scheduled feature
- [ ] `when`-to-`match` shape refinement beyond the basic case (multi-label branches, range checks, boolean chains) —
  basic sealed-type `when`→`match` ships in v1's method-body translation; richer `when` shapes are a refinement
- [ ] Context receivers / Kotlin `Raise` DSL translation — defer until Kotlin's context-parameters feature stabilizes
  upstream
- [ ] Coroutines/`suspend` — explicitly deferred per PROJECT.md; revisit only after the non-coroutine pipeline is proven
  and only with a dedicated design spike (this is closer to a second project than a feature addition)
- [ ] Scala 2 → TASTY generation path — already sequenced as a separate, later milestone in PROJECT.md

## Feature Prioritization Matrix

| Feature                                       | User Value     | Implementation Cost | Priority                       |
|-----------------------------------------------|----------------|---------------------|--------------------------------|
| Classes/interfaces + inheritance              | HIGH           | LOW–MEDIUM          | P1                             |
| Data classes → case classes                   | HIGH           | MEDIUM              | P1                             |
| Sealed hierarchies (trait + case classes)     | HIGH           | MEDIUM–HIGH         | P1                             |
| Extension functions → extension methods       | HIGH           | MEDIUM              | P1                             |
| Objects/companion objects                     | HIGH           | LOW–MEDIUM          | P1                             |
| Generics + variance                           | HIGH           | LOW–MEDIUM          | P1                             |
| Enum classes → Scala 3 enums                  | MEDIUM         | LOW–MEDIUM          | P1                             |
| Top-level functions/properties                | MEDIUM         | LOW                 | P1                             |
| Method-body IR translation                    | HIGH           | HIGH                | P1                             |
| Default & named parameters                    | HIGH           | MEDIUM              | P2                             |
| Operator overloading                          | MEDIUM         | MEDIUM              | P2                             |
| Nullable types (`T?`) fidelity                | HIGH           | MEDIUM–HIGH         | P2                             |
| Delegated properties                          | MEDIUM         | MEDIUM              | P2                             |
| Companion factory → `apply`                   | MEDIUM         | LOW–MEDIUM          | P2                             |
| `when`/`match` exhaustiveness (beyond basics) | MEDIUM         | MEDIUM              | P2                             |
| Inline + reified generics                     | LOW–MEDIUM     | HIGH                | P3                             |
| Context receivers / `Raise` DSL               | LOW (v1 scope) | HIGH                | P3                             |
| Coroutines/`suspend`                          | LOW (v1 scope) | HIGH (open-ended)   | P3 (excluded from v1 entirely) |

**Priority key:**

- P1: Must have for launch (v1)
- P2: Should have, add when possible (v1.x)
- P3: Nice to have, future consideration (v2+) — several of these are explicit anti-features for v1, not merely deferred
  conveniences

## Arrow-kt Stress-Test Analysis

Arrow's public API surface (`Either<A, B>`, `Ior<A, B>`, `Option<A>`, plus extension-function-delivered operations like
`.left()`/`.right()`/`.map`/`.flatMap`/`.getOrElse`) was specifically named in PROJECT.md as the real-world validation
target. Concrete fidelity risks identified:

1. **`Either`/`Ior` are sealed hierarchies whose cases are themselves data classes with type parameters** (`Left(a: A)`,
   `Right(b: B)`, `Both(a: A, b: B)` for `Ior`). This directly exercises the
   sealed-hierarchy-depends-on-data-class-translation dependency noted above, plus generic variance (`out A, out B`) on
   both the sealed base and each case.
2. **Arrow's method surface (`.map`, `.flatMap`, `.fold`, etc.) is delivered almost entirely via extension functions**,
   not instance methods — this makes extension-method translation (with correct `Extension` TASTY tagging) load-bearing
   for basically every operation a Scala consumer would want to call on an `Either`/`Ior` value, not an edge case.
3. **Construction helpers (`.left()`, `.right()`, companion-style `of`/smart constructors) mix extension-function and
   companion-object patterns** — stress-tests the extension-function ↔ companion-object interaction noted in the
   dependency graph.
4. **Arrow's typed-error DSL (`Raise<E>`) is built on Kotlin context receivers**, a still-experimental host-language
   feature. This is explicitly scoped out for v1 (see Anti-Features) — validation should target Arrow's stable `Either`/
   `Ior`/extension-function surface, which is fully usable without ever touching `Raise`.
5. **Historical Arrow (pre-0.11) used a `Kind<F, A>` higher-kinded-type emulation pattern** for typeclass-style APIs;
   current, actively-maintained Arrow does not use this pattern. Confirm the actual current Arrow module/version used
   for validation at implementation time, since library structure may shift further before implementation begins — do
   not build around the older emulation pattern.
6. **Arrow leans on generics-with-variance extensively** (`Either<out A, out B>`), which is a clean mapping (see Table
   Stakes) but at high volume — a good forcing function for making sure variance translation is robust across many call
   sites, not just a single hand-picked example.

## Sources

- [An Overview of TASTy — Scala 3 official docs](https://docs.scala-lang.org/scala3/guides/tasty-overview.html) — HIGH
  confidence: confirms TASTY stores the full post-typecheck AST plus complete type/position info, and exists to capture
  Scala-3-specific constructs (unions, intersections, parameterized traits) beyond what plain JVM class files express.
  Does not itself enumerate a full node-by-node mapping table.
- [Kotlin custom compiler plugins — official docs](https://kotlinlang.org/docs/custom-compiler-plugins.html) —
  MEDIUM–HIGH confidence: confirms plugin architecture (frontend/IR-generation/backend hooks) and that Kotlin IR retains
  full declaration-level information suitable for cross-target code generation.
- [Either & Ior (& Result) — Arrow official docs](https://arrow-kt.io/learn/typed-errors/wrappers/either-and-ior/) —
  HIGH confidence, official source: confirms `Either`/`Ior` sealed-class shape and extension-function-delivered API
  surface.
- [Working with typed errors — Arrow official docs](https://arrow-kt.io/learn/typed-errors/working-with-typed-errors/)
  and [Your own error wrappers — Arrow official docs](https://arrow-kt.io/learn/typed-errors/own-error-types/) — HIGH
  confidence: confirm `Raise<E>` DSL is built on Kotlin context receivers and that this is an explicitly experimental
  Kotlin feature with known limitations (single-receiver restriction, pending "context parameters" replacement).
- [Explicit Nulls in Scala 3 — Scala 3 internals docs](https://cs-214.epfl.ch/scala-3.7.2-docs/docs/internals/explicit-nulls.html)
  and community explainers — MEDIUM confidence: confirms explicit nulls is an opt-in (non-default) Scala 3 feature using
  `T | Null` union types once enabled, with `Null` removed from the normal `AnyRef` hierarchy under the flag.
- Kotlin nullability & Java interop
  docs: [Nullability in Java and Kotlin](https://kotlinlang.org/docs/java-to-kotlin-nullability-guide.html) — HIGH
  confidence (official): confirms `T`/`T?` compile to identical bytecode, with `@Nullable`/JSpecify annotations as the
  only carrier of nullability info at the JVM level.
- Kotlin suspend/coroutine internals: community deep-dives
  ([Kotlin Suspend Function Internals](https://kotlin-deepdive.com/en/guides/suspend-function-internals), [Digging into Kotlin Continuations](https://jorgecastillo.dev/digging-into-kotlin-continuations))
  and
  the [Kotlin language spec, coroutines chapter](https://kotlinlang.org/spec/asynchronous-programming-with-coroutines.html) —
  MEDIUM confidence overall (language spec is official; bytecode-shape specifics sourced from community analysis,
  cross-checked across multiple independent write-ups agreeing on the continuation-parameter/state-machine shape).
- Kotlin inline/reified
  generics: [Baeldung on Kotlin — Reified Functions](https://www.baeldung.com/kotlin/reified-functions) and multiple
  independent community explainers agreeing on the inline-substitution mechanism — MEDIUM confidence (no single official
  deep-dive found, but strong cross-source agreement on the core mechanism, which also matches Kotlin's own official
  generics documentation on type erasure).
- Kotlin delegated
  properties: [Kotlin official docs — Delegated Properties](https://kotlinlang.org/docs/delegated-properties.html) —
  HIGH confidence for the language-level mechanism (getValue/setValue forwarding); bytecode-level "hidden field" framing
  is LOW confidence, sourced from secondary community write-ups rather than official spec.

---
*Feature research for: Kotlin-to-TASTY compiler plugin (Kettle)*
*Researched: 2026-08-01*
