# Feature Research

**Domain:** Kotlin Multiplatform `expect`/`actual` support, JVM-`actual`-only scope, for Kettle's
Kotlin→Scala-3-TASTY generation pipeline (compiler-plugin path + consumer-side ASM/`@Metadata` path)
**Researched:** 2026-10-05
**Confidence:** MEDIUM-HIGH (official Kotlin docs content retrieved via WebFetch summarization rather than
verbatim quoting in most cases — treat specific wording as MEDIUM, structural/architectural claims as HIGH
since they are corroborated by Kettle's own already-shipped v1.4 `kotlinx-datetime-jvm` consumption and by a
real upstream source file read verbatim)

## Headline Verdict

**This is overwhelmingly a scoping/documentation change, not a new-engineering milestone.** By the time a
Kotlin Multiplatform library's JVM target is compiled and published, `expect`/`actual` has fully resolved
away — the JVM jar Kettle's pipelines ever see contains **ordinary Kotlin/JVM bytecode + ordinary
`@Metadata`**, ABI-indistinguishable from a plain non-multiplatform Kotlin/JVM library, for every shape
except one (`actual typealias`, which uses the *exact* metadata construct — `KmTypeAlias` — Kettle already
parses since v1.1's `typealias` support, TYPEALIAS-01/02). Kettle has, in fact, **already consumed real
multiplatform JVM output** without the project realizing it was doing so: `kotlinx-datetime-jvm` (v1.4,
`examples/consumer-showcase`) is a Kotlin Multiplatform library whose `Instant`/`LocalDateTime`/`DayOfWeek`
types are real `expect`/`actual` declarations resolved to ordinary JVM classes before Kettle ever touches
them. The one genuine wrinkle Kettle hit (`@JvmMultifileClass`/`@JvmName` facade merging, MULTIFILE-01/02)
is a **direct, structural consequence** of how Kotlin's unified JVM+common compilation model lays out
`expect`/`actual` top-level functions/properties across source-set boundaries — and it is **already fixed**.

The honest remaining work is validation breadth (proving the existing machinery holds across more real
multiplatform libraries/shapes it hasn't specifically been pointed at yet) plus precise scope-boundary
language (where "JVM-actual-only" starts and stops), not new derivation logic.

## Feature Landscape

### Table Stakes (Must Work for ANY "Multiplatform Support" Claim)

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Consume a published multiplatform library's `-jvm` artifact (e.g. `kotlinx-datetime-jvm`, `kotlinx-coroutines-core-jvm`, `okio-jvm`) through the existing `kettle-metadata-frontend`/`kettle-consumer` ASM+`@Metadata` pipeline, unchanged | Minimum bar for "Kettle supports Kotlin Multiplatform JVM libraries" | LOW | **Already proven** — v1.4 consumed `kotlinx-datetime-jvm` end-to-end. The `-jvm` classifier/artifact-coordinate split is resolved by Gradle's own Module Metadata variant resolution *before* Kettle's artifact transform ever runs; it is invisible to Kettle by construction, not something Kettle must special-case. |
| Derive `actual class Foo { actual fun bar() = ... }` where the JVM target's compiled shape is an ordinary class with ordinary methods | This is the base case of the whole feature request | LOW | Confirmed via real upstream source (`kotlinx-datetime` `core/jvm/src/Instant.kt`, v0.6.1): `public actual class Instant internal constructor(internal val value: jtInstant) : Comparable<Instant>` — an ordinary wrapper class, zero `expect`/`actual` trace in the compiled artifact. Same code path as any plain Kotlin class Kettle already derives (v1.0 TYPE-02 onward). |
| Derive `actual fun`/`actual val` top-level and member declarations as ordinary functions/properties | Same reasoning as above, for the function/property shapes | LOW | By the time compiled, `actual fun foo()` is an ordinary JVM method; `expect fun foo()` in common generates **no bytecode of its own** (no body, so nothing to emit) — it exists only as a compile-time contract enforced by `kotlinc`, never reaching a published JVM classfile as a separate symbol. |
| Derive `actual object Foo` as an ordinary Kotlin object/companion | Common shape for platform-specific singletons (factories, platform utility holders) | LOW | Ordinary `object` derivation Kettle already has (`object`/companion-surface support, v1.0 + v1.5 COMPANION-01/02). No `expect`/`actual`-specific wrinkle at the bytecode level. |
| Derive `actual typealias Foo = some.jvm.Class` (the single most common real-world `expect`/`actual` shape, e.g. `actual typealias Month = java.time.Month`, `actual typealias PlatformDate = java.util.Date`) | Pervasive pattern wherever a JVM equivalent of the common-code concept already exists in the JDK or another JVM library | LOW | **Zero new mapper/extraction work.** A typealias — multiplatform or not — carries no classfile of its own; it is recorded as a `KmTypeAlias` entry in the declaring file-facade's `@Metadata`, the *exact* construct Kettle's `kettle-metadata-frontend` already parses for ordinary (non-multiplatform) `typealias` since v1.1 (TYPEALIAS-01/02). Every *use site* of the alias elsewhere in the jar already resolved to the real aliased type (`java.time.Month`, etc.) by the time `kotlinc` emitted bytecode — Kettle never even needs to resolve the alias itself in most cases, since consuming code references the real type directly. |
| Tolerate `@JvmMultifileClass`/`@JvmName`-merged facades that mix commonMain-originated and jvmMain-originated top-level declarations under one class name | Kotlin's unified JVM+common compilation model splits a multiplatform module's top-level declarations across source-set-scoped files, then merges them into one facade per package/file-class for the JVM target — this is *how* `expect`/`actual` top-level functions coexist with ordinary common functions on one classpath | MEDIUM (already paid) | **Already fixed in v1.4** (MULTIFILE-01/02) — found via exactly this situation in real `kotlinx-datetime-jvm` (`LocalDateTime`/`DayOfWeek` had both a common-source declaration and a JVM-specific one merging into what would otherwise be two conflicting top-level facades). This fix is general (keys off `@JvmMultifileClass`/`@JvmName`, not off `expect`/`actual` markers), so it should hold for *any* other multiplatform library hitting the same facade-merge shape — but this is an assumption that deserves a second real-library data point before being called fully proven for the general case. |
| Document/lift the "JVM-only" restriction precisely — state explicitly that Kettle reads the JVM target's own compiled artifact, never a `.klib`, never a non-JVM target's output | Scope correctness: avoids both under-claiming (saying multiplatform isn't supported when ordinary-shaped JVM actuals already work) and over-claiming (implying JS/Native/klib ingestion, which is architecturally a different, unbuilt capability) | LOW | Pure documentation/scoping task. See Anti-Features below for why klib ingestion is explicitly out of scope. |

### Differentiators (Prove Real Breadth, Not Required for a Minimal Claim)

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| Real validation against 2-3 more real multiplatform libraries beyond `kotlinx-datetime` (candidates: `kotlinx-coroutines-core-jvm`, `okio-jvm`, `kotlinx-serialization-core-jvm`) specifically targeting their `expect`/`actual`-heavy types | Closes the "only one real data point" gap and would surface any genuinely new shape before a user does | MEDIUM | `okio` and `kotlinx-coroutines` are both heavy `expect`/`actual` users (platform-specific I/O primitives, platform-specific dispatcher/thread primitives respectively) and both are plausible real dependencies of libraries Kettle's users already consume. Kettle has **already derived `kotlinx-coroutines`'s own concepts via a different route** (`kettle-coroutines-runtime`, v2.0) but that was built *against the JVM actuals as ordinary classes*, not with multiplatform-awareness as a goal — reinforcing that the existing pipeline already silently handles this shape. |
| `actual` declarations that add extra members beyond what `expect` declared (Kotlin explicitly permits this) | Real libraries do this routinely (platform-specific convenience members) | LOW | No new work — Kettle just derives whatever members the actual class/object genuinely has, exactly as for any ordinary Kotlin class. The `expect` side's narrower surface is invisible to a JVM-only consumer. |
| `expect`/`actual` combined with constructs already on Kettle's fidelity surface — value classes, suspend functions, default arguments, generics-with-variance, sealed hierarchies/enums | Real libraries combine these freely (e.g. an `actual value class` wrapping a platform primitive, an `actual suspend fun`) | LOW-MEDIUM | Each resolves to its *already-supported* ordinary shape before Kettle sees it: `actual value class` → ordinary `@JvmInline value class` (VALCLASS-01..08, v1.1/v2.0); `actual suspend fun` → ordinary CPS-transformed suspend method (`kettle-runtime`, v1.7); `actual fun` with default arguments → ordinary `$default`/`OverloadMarker` convention (DEFAULTBRIDGE-01, v1.5); `expect enum class`/`actual enum class` → ordinary enum (table-stakes `enum` support, v1.0). No net-new mapper logic predicted for any of these combinations — only test-fixture breadth. |
| A written scope statement distinguishing "Kettle handles a multiplatform library's JVM target" from "Kettle understands `expect`/`actual` as a language construct" | Prevents a future contributor/user from assuming Kettle has (or needs) any `expect`/`actual`-aware code path at all | LOW | Accurate framing: Kettle's engine never needs to recognize `expect`/`actual` as such — it recognizes ordinary classes/functions/typealiases, full stop. This is itself the differentiator worth stating plainly in docs: "no new IR/metadata concept, because there isn't one left to see." |

### Anti-Features (Commonly Assumed In-Scope for "Multiplatform Support", Actually Wrong Here)

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|------------------|-------------|
| Reading `.klib` files directly (metadata klibs or native klibs) | "Multiplatform support" sounds like it should mean understanding the multiplatform *build artifacts*, including klibs | Architecturally a completely different input format (serialized Kotlin IR + linkdata, not `.class`+`@Metadata`) that only non-JVM targets (JS/Native/Wasm) and the common/metadata compilation produce — **JVM and Android targets never produce klibs, only ordinary `.jar`/`.aar`**. Building klib ingestion would be a from-scratch new front-end, wildly out of proportion to "JVM-actual-only" scope, and serves JS/Native consumption Kettle explicitly excludes. | Keep consuming the already-resolved JVM-target `.jar` exactly as today; let Gradle/sbt/Mill's own dependency resolution (via Gradle Module Metadata variant-awareness) pick the right `-jvm` artifact before Kettle ever sees it — already proven transparent in v1.4. |
| Source-level/IDE-style `expect`/`actual` resolution (matching an `expect` declaration to its `actual` counterpart, validating signature compatibility, etc.) | Feels like "real" multiplatform support should involve understanding the *relationship* between expect and actual | Kettle never has access to `expect` declarations at all in this scope (they produce no JVM bytecode) — there is nothing to match against. This capability only matters to `kotlinc` itself and to IDE tooling (which already has it), not to a tool consuming an already-compiled JVM artifact. | None needed — a non-problem for this scope. |
| Cross-platform fidelity (deriving a Scala facade that also "knows about" the JS/Native actual, or picking the "most portable" shape) | Sounds complete/principled | Directly contradicts the explicit JVM-actual-only milestone scope, and Kettle has no JS/Native/Wasm TASTY target anyway — Scala 3 doesn't target those platforms in a way that would make this meaningful | None needed — explicitly excluded by the milestone framing already. |
| Treating `actual typealias` as requiring "resolve the alias" logic distinct from ordinary `typealias` handling | The word "actual" suggests special status | It is the *same* `KmTypeAlias` metadata shape `kettle-metadata-frontend` parses today; adding an `expect`/`actual`-aware branch would be duplicate, unnecessary code | Reuse TYPEALIAS-01/02's existing code path unmodified. |
| Treating Android as part of "JVM-actual-only" scope without a separate decision | Android targets are JVM-bytecode-based too, so it can look like "just another JVM-adjacent target" | Android has its own packaging (`.aar`), its own metadata/desugaring wrinkles (e.g. the real `java.time.Instant` desugaring issue documented in `kotlinx-datetime` issue #64 for API <26), and was not named in this milestone's scope ("JVM target" vs "Android target" are two distinct KMP targets) | Explicitly out of scope unless a future milestone names it; flag this distinction in the scoping doc so nobody assumes Android is covered "for free." |

## Feature Dependencies

```
"actual typealias" JVM consumption
    └──requires (already satisfied)──> kettle-metadata-frontend's existing KmTypeAlias / typealias
                                        extraction (TYPEALIAS-01/02, v1.1) — zero new code

"actual class"/"actual fun"/"actual val"/"actual object" JVM consumption
    └──requires (already satisfied)──> ordinary class/function/property/object derivation
                                        (v1.0 baseline fidelity surface) — zero new code

"actual" declarations combined with value classes / suspend fns / default args / generics
    └──requires (already satisfied)──> VALCLASS-01..08 (v1.1/v2.0), kettle-runtime suspend
                                        bridge (v1.7), DEFAULTBRIDGE-01 (v1.5), generics-with-
                                        variance (v1.0/v1.1) — zero new code, composition only

Multiplatform top-level-declaration facade merging (expect/actual split across source sets)
    └──requires (already satisfied)──> @JvmMultifileClass/@JvmName merge fix
                                        (MULTIFILE-01/02, v1.4) — already general, not
                                        expect/actual-specific; needs ONE more real-library
                                        data point to raise confidence from "proven once" to
                                        "proven general"

Gradle/sbt/Mill picking the correct "-jvm" artifact variant
    └──requires (already satisfied, outside Kettle)──> Gradle Module Metadata variant
                                        resolution, happens BEFORE Kettle's artifact transform
                                        ever runs — proven transparent in v1.4

klib ingestion (JS/Native/metadata klibs)
    └──conflicts with──> JVM-actual-only milestone scope — explicitly excluded, not a
                          dependency of anything in this milestone
```

### Dependency Notes

- **`actual typealias` requires the same `KmTypeAlias` machinery as ordinary `typealias`:** multiplatform-ness
  adds no new metadata shape here. This is the single most load-bearing finding of this research — it means
  the most common real-world `expect`/`actual` pattern (aliasing to a real JDK/JVM class) needs **zero**
  Kettle engineering, only a test fixture and a documentation sentence.
- **Every other `actual` shape requires only the pre-existing v1.0-v2.0 fidelity surface:** classes, functions,
  properties, objects, enums, value classes, suspend functions, default arguments, generics — multiplatform
  JVM compilation resolves `expect`/`actual` down to exactly these ordinary shapes before Kettle's front-ends
  (either the compiler-plugin IR path or the consumer-side ASM/`@Metadata` path) ever observe the artifact.
- **The multi-file-class merge fix (v1.4) is a load-bearing but already-closed dependency:** it is the one
  place where multiplatform's *source-set-splitting* compilation model (not `expect`/`actual` per se, but the
  common+platform source-set structure that makes `expect`/`actual` possible) left an observable trace in
  compiled JVM output that the pre-v1.4 engine couldn't handle. It has one real proof point
  (`kotlinx-datetime-jvm`); getting a second (`okio-jvm` or `kotlinx-coroutines-core-jvm`) would convert this
  from "proven for one library" to "proven as a general mechanism."
- **klib ingestion conflicts with, rather than supports, this milestone's goal:** building it would expand
  scope into JS/Native consumption, which is explicitly excluded and architecturally unrelated to "read the
  JVM target's compiled output."

## MVP Definition

### Launch With (v-this-milestone)

Minimum viable scope to honestly claim "Kettle supports Kotlin Multiplatform libraries' JVM `actual`
declarations":

- [ ] A documentation/scope statement (likely `docs/` + `PROJECT.md`) stating precisely what "JVM-actual-only
      multiplatform support" means: Kettle reads the already-resolved JVM-target artifact, which contains
      ordinary compiled Kotlin/JVM output with no `expect`/`actual` trace left in it — not a new capability,
      a scope clarification of existing capability
- [ ] A real regression-test fixture exercising each table-stakes shape (`actual class`, `actual fun`,
      `actual val`, `actual object`, `actual typealias` to a real JDK type) to convert "should already work"
      into "measured to work," matching this project's own "measured, not assumed" discipline
- [ ] At minimum one additional real-library proof point beyond `kotlinx-datetime-jvm` (recommend
      `okio-jvm` or `kotlinx-coroutines-core-jvm`, both real `expect`/`actual`-heavy published JVM artifacts)
      consumed end-to-end via the existing pipeline, unmodified, to generalize the MULTIFILE-01/02 confidence
      beyond "proven once"

### Add After Validation (v-this-milestone, if a gap is actually found)

- [ ] Any located gap the above fixtures/libraries surface — treat exactly like v1.4/v1.5's engine-gap-closure
      pattern: root-cause to file/line against the real triggering construct, then fix with a regression test,
      not speculatively

### Future Consideration (explicitly future milestones, not this one)

- [ ] Android target (`.aar`) consumption — a distinct KMP target with its own packaging/desugaring wrinkles,
      not named in this milestone's scope
- [ ] JS/Native/Wasm target or klib-based consumption — architecturally unrelated (different input format
      entirely), would be a new front-end, not an extension of this one
- [ ] Source-level `expect`/`actual` relationship awareness (matching, validating) — only meaningful to
      `kotlinc`/IDE tooling, which already has it; irrelevant to a compiled-JVM-artifact consumer

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|----------------------|----------|
| Document precise JVM-actual-only scope | HIGH (prevents both under- and over-claiming) | LOW | P1 |
| Regression fixtures for each `actual` shape (class/fun/val/object/typealias) | HIGH (converts assumption to proof) | LOW | P1 |
| Second real-library proof point for multi-file-class merge generality | MEDIUM (closes the one real residual-risk item) | MEDIUM | P1 |
| Broader real-library sweep (3+ libraries) | MEDIUM (extra confidence, diminishing returns after #2) | MEDIUM | P2 |
| Android target support | LOW for this milestone (explicitly out of scope) | HIGH (new packaging/desugaring concerns) | P3 (future milestone) |
| klib ingestion / JS/Native support | LOW for this milestone (explicitly out of scope) | VERY HIGH (new front-end entirely) | P3 (future milestone, if ever) |

**Priority key:**
- P1: Must have for this milestone's honest completion
- P2: Should have if time allows, strengthens the evidence base
- P3: Explicitly future/out-of-scope, do not pull into this milestone

## Competitor/Reference Analysis

Not applicable in the usual "competing product" sense — the relevant comparison is against Kotlin's own
compiler/tooling behavior and real published multiplatform libraries' actual compiled shape, which is the
basis of every finding above (not a competitor's feature set).

| Reference | How It Resolves expect/actual at JVM-target build time | Wrinkle for a JVM-jar consumer | Kettle's plan |
|-----------|----------------------------------------------------------|----------------------------------|----------------|
| `kotlinx-datetime` | Unified JVM+common compilation → ordinary classes (`Instant` wraps `java.time.Instant`) + multi-file-class-merged top-level functions | `@JvmMultifileClass`/`@JvmName` facade merge | Already fixed (MULTIFILE-01/02, v1.4); already consumed real jvm artifact |
| `okio` | `expect`/`actual` for platform I/O primitives (`actual typealias`-style and `actual class`-style mixed) | Not yet measured directly against Kettle | Recommended as the milestone's real-library proof point |
| `kotlinx-coroutines` | Heavy `expect`/`actual` for dispatchers/platform primitives; JVM target already indirectly touched via `kettle-coroutines-runtime` (v2.0) but not via multiplatform-awareness | Not yet measured as a multiplatform artifact specifically | Candidate second proof point |
| `kotlinx-serialization` | Lighter `expect`/`actual` usage (mostly platform I/O integration modules) | Low risk given lighter usage | Optional third proof point if time allows |
| Ktor | `expect class Engine`-style platform-specific internals, typically not exposed as public API surface consumers derive against | Low practical relevance — consumers mostly hit ordinary interfaces, not the expect/actual internals | Not prioritized; mention in docs as "likely fine, unmeasured" |

## Sources

- [Expected and actual declarations — kotlinlang.org](https://kotlinlang.org/docs/multiplatform/multiplatform-expect-actual.html) — MEDIUM confidence (WebFetch summarization of official docs; shapes/compatibility-rules list cross-checked against training knowledge, consistent)
- [kotlinx-datetime `core/jvm/src/Instant.kt` (v0.6.1), real upstream source](https://github.com/Kotlin/kotlinx-datetime/blob/v0.6.1/core/jvm/src/Instant.kt) — HIGH confidence (verbatim declaration quoted: `public actual class Instant internal constructor(internal val value: jtInstant) : Comparable<Instant>`)
- [kotlinx-datetime-jvm — Maven Central](https://central.sonatype.com/artifact/org.jetbrains.kotlinx/kotlinx-datetime-jvm) — HIGH confidence (artifact-coordinate/classifier structure)
- [A More Reliable Compilation Scheme for Kotlin Multiplatform Modules — JetBrains Blog, 2026-09](https://blog.jetbrains.com/kotlin/2026/09/a-more-reliable-compilation-scheme-for-kotlin-multiplatform-modules/) — MEDIUM confidence (confirms separate-compilation change is a common-code-resolution/build-time concern, not a JVM-artifact-format change; also confirms metadata klibs are the library-author-side publishing concern, invisible to a JVM-jar consumer)
- Kotlin docs / community discussion on `actual typealias` and type-erasure semantics (Baeldung "Type Aliases in Kotlin", kotlinlang discuss thread "Expect-actual using typealias") — MEDIUM confidence (multiple independent sources agree: typealiases carry no runtime/bytecode representation of their own)
- General KMP artifact-structure discussion ("A closer look at the Kotlin Multiplatform Artifacts", kotlinlang API guidelines "Building a Kotlin library for multiplatform") — MEDIUM confidence (confirms JVM/Android targets produce `.jar`/`.aar`, all other targets produce `.klib` — JVM is never klib-packaged)
- Kettle's own project history (`.planning/PROJECT.md`, v1.4 "kotlinx-datetime JVM multi-file-class merge not handled" finding and fix) — HIGH confidence (first-party, already-validated-on-real-JVM evidence, the single strongest data point in this research)

---
*Feature research for: Kotlin Multiplatform `expect`/`actual` (JVM-`actual`-only) support in Kettle*
*Researched: 2026-10-05*
