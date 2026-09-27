# Feature Research

**Domain:** Kotlin→Scala 3 TASTY compiler — v2.0 "Deferred-to-v2 Closure" milestone, non-coroutines backlog
**Researched:** 2026-09-27
**Confidence:** MEDIUM (item-level confidence noted individually; several items have no confirmed real-library
trigger and are flagged LOW)

## Framing

All 10 items are **residual-fidelity gaps** in an already-shipping compiler, not net-new product features in
the usual sense. "Table stakes" here means: *a real, unmodified, already-published Kotlin library's ordinary
public API surface would hit this gap during normal consumption* (the same bar `examples/consumer-showcase`
already holds itself to). "Differentiator" means: *closing it is real correctness/completeness work, but the
triggering shape is rare enough in real Kotlin code that most consumers would never notice its absence.*
"Anti-feature/process item" is used for the one item (#10) that is not a fidelity feature at all but an
internal validation-rigor proof.

## Feature Landscape

### Table Stakes (A Real Kotlin Library Would Trigger These)

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| BOUNDS-02 method-level F-bound erasure (`fun <T : Comparable<T>> …`) | Kotlin's OWN stdlib signature for `Iterable<T>.sorted()` is `fun <T : Comparable<T>> Iterable<T>.sorted(): List<T>` (confirmed, kotlinlang.org API docs) — one of the most-called extension functions in the entire ecosystem. `maxOf`/`minOf`/`coerceIn`/`sortedBy`/`compareTo`-chains all share the shape. Any Scala consumer calling `.sorted()` transitively through kotlin-stdlib on ANY Kotlin type hits this erasure residual. | MEDIUM | Same root cause as BOUNDS-01 (`JvmErasure` erasing the bounded type-param to `Object` in forwarders) — no new blocker, "just" the fix already scoped for BOUNDS-01. High leverage: fixing the shared erasure mechanism likely closes this AND BOUNDS-01's forwarder half together. |
| Value class implementing an interface (`kotlin.time.Duration : Comparable<Duration>`) | `kotlin.time.Duration` is a stdlib `@JvmInline value class` implementing `Comparable<Duration>` (confirmed via JetBrains/kotlin source + kotlinlang.org docs) — used pervasively for timeouts, delays, measurement across the whole ecosystem (Ktor, coroutines, OkHttp Kotlin extensions, etc.). Any API returning/accepting `Duration`, or any comparison (`d1 < d2`), exercises the currently-refused interface-implementing-value-class sub-case. | MEDIUM-HIGH | Rides the existing VALCLASS-01/02 erase-to-underlying mechanism (v1.1 Phase 17) but needs the interface-vtable/bridge-method side that mechanism explicitly does not yet handle. |
| `kotlin.Result<T>` value class (generic/nullable/`Any`-underlying position) | `Result<T>`'s underlying storage is `Any?` (a boxed success value or a wrapped `Throwable`), not a primitive/String — the exact "non-primitive underlying type" deep-cut sub-case. `runCatching { … }` returning `Result<T>` is idiomatic, common Kotlin, and directly adjacent to the suspend-fun ABI mapping this project already ships (v1.7) since `Continuation.resumeWith(Result<T>)` is the JVM's real coroutine resumption contract. | HIGH | Depends on VALCLASS-01/02 AND intersects `kettle-runtime`'s existing `FutureContinuation`/suspend-mapping code (v1.7) — closing this has a second payoff (cleaner coroutine interop), not just isolated value-class correctness. |
| Value class as a generic type argument (`List<UserId>`) | The "typed ID" idiom (`@JvmInline value class UserId(val value: UUID)` collected in `List<UserId>`) is a widely-documented, widely-used Kotlin DDD pattern (Lord Codes, Medium/DDD-in-Kotlin writeups, multiple independent sources) — any domain-modeling Kotlin library exposing collections of ID-like value classes hits this on the CONSUMER path specifically. | MEDIUM | Consumer-path-only gap; the IR-plugin path already has its own pre-existing limit here (per PROJECT.md), so the target is IR-path parity, not new capability. Shares the `APPLIEDtpt`/162 tag family already root-caused and fixed once (A1FIX-01, v1.4 Phase 34.1) — likely a port, not a fresh investigation. |
| Nested-plain-class `val` accessor-name gap (`Owner$Nested.name()` vs real `getName()`) | EVERY ordinary Kotlin class (nested or not) compiles `val`/`var` properties to real JVM `getX()`/`setX()` accessors — this is not an edge case of Kotlin's property model, it's the default for 100% of nested non-data classes with properties. Any real library with a nested helper/builder/config class with properties hits this. | LOW | Isolated shared-mapper/emitter naming-convention bug (frozen since v1.2 Phase 24) — narrow blast radius, no dependency on generics/erasure machinery. |
| Interface/abstract member default parameter values | Kotlin *does* permit default parameter values on a body-less interface member declaration (confirmed: Kotlin generates the same `$default` bridge mechanism for interface abstract signatures as for concrete ones) — this is a real, legal, unremarkable Kotlin idiom (e.g., configurable-callback interfaces, plugin/listener SPIs with optional-parameter hooks) that a real consumer would write without knowing it's unsupported. | MEDIUM | Direct extension of DEFARG-01/02/03's existing `$default`-bridge mechanism (v1.1 Phase 14) plus the interface-forwarding mechanism DELEG-01/FUTURE-11 already exercise — no new architectural concept, "just" the abstract/no-body case. |

### Differentiators (Real, But Rare — Closing Them Is Completeness/Robustness, Not Urgent Correctness)

| Feature | Value Proposition | Complexity | Notes |
|---------|--------------------|------------|-------|
| BOUNDS-01 all-interface intersection bound RUNTIME round-trip (`where T : A, T : B`, both interfaces) | Emission-side (typecheck) already ships (v1.1 Phase 15) — this closes the last mile so a value assignable to both interfaces dispatches correctly through the type parameter at runtime, matching real kotlinc erasure (erase to first bound + bridge methods for the rest) instead of Kettle's own forwarder collapsing to `Object`. | HIGH | No confirmed real-published-library public API found using an ALL-interface multiple-bound generic signature (searched; only found the trivial Java `<T extends Object & Comparable<? super T>>` shape, which has a class bound, not the "all-interface" case this bug is specifically about). Genuinely rare in idiomatic Kotlin. Recommend a purpose-built fixture as the primary validation target, not a real-library hunt. |
| BOUNDS-02 class-level F-bound (`class Sorter<T : Comparable<T>>`) | Closes the CRTP/"curiously recurring generic pattern" builder shape (`class Builder<T : Builder<T>>`) — a known, named pattern (confirmed via CRGP/F-bounded-polymorphism sources, cites Log4j-style builders) but noticeably less common in idiomatic Kotlin than in Java, where fluent builder inheritance is more prevalent. | HIGH | This is the item with the genuinely NEW blocker: a dotc `[E046]` cyclic-reference error needing a `TYPEREFsymbol` + prefix writer the pickler does not have today — no existing Kettle mechanism to extend, this is new pickler engineering. Higher risk/cost than its real-world trigger frequency justifies rushing; sequence after the method-level (table-stakes) half. |
| `PermittedSubclasses` (JVM attribute) consumption | Would let Kettle recover sealed-hierarchy exhaustiveness straight from real JVM bytecode (JEP 409) even without/inconsistent with Kotlin `@Metadata` — a genuine robustness improvement and forward-looking bet (Kotlin/JDK ecosystem is trending toward JDK 17+ as the floor over time). | LOW-MEDIUM | Researched and found NO evidence any of this project's own real validation libraries (Arrow, http4k, kotlinx-datetime, OkHttp) — or other major Kotlin libraries checked (kotlinx.coroutines, Ktor, Exposed) — currently publish with `jvmTarget>=17` by default; most Kotlin libraries still target 1.8/11 for broad compatibility (confirmed: unset `jvmTarget` defaults to 1.8). The capture-side work (EXTRACT-02, v1.2 Phase 20) is already done; only the consumption wiring remains, so cost is genuinely low even though urgency is low. Validate via a purpose-built `jvmTarget=17`-compiled fixture jar, since no real dependency currently forces this. |
| Inner class of a generic outer, consumer path (`Outer<T>.Inner`) | Real pattern (custom `Iterable`/collection-style types define an inner `Iterator` referencing the outer's type parameter), but the IR-plugin path already handles it correctly (v1.1 Phase 13, INNER-01) — this closes a path-PARITY gap, not a net-new capability. | MEDIUM | Consumer-path-only; no confirmed named real-published library reproducing this exact shape was found (searched; Kotlin's own stdlib collection types are compiler-intrinsic, not a useful external trigger). Recommend porting the already-proven INNER-01 mechanism from `kettle-compiler-plugin`'s IR path into `kettle-metadata-frontend`, validated with a purpose-built fixture matching INNER-01's original test shape. |

### Anti-Feature / Process-Validation Item (Not a Fidelity Feature)

| Item | Why It Looks Like a Feature | Why It Isn't One | What To Do Instead |
|------|------------------------------|-------------------|---------------------|
| DELIVER-02 Zinc per-file granularity proof | Reads like "improve incremental compilation," inviting scope creep into building new Zinc-integration mechanism. | The underlying substitution/caching mechanism (jar-hash + Kettle-version + Scala-version content-hash cache, v1.2 Phase 23) is already shipped and already satisfies the narrower REQUIREMENTS.md wording (non-blocking per PROJECT.md). What's missing is only a MEASUREMENT: does a real dependency-version bump invalidate exactly the expected `.tasty` units under Zinc's own name-hash/API-diff tracking, not Kettle's coarser transform-cache granularity. | Treat as a spike/proof phase (reusing TSPIKE-01's sbt scratch-project harness from v1.3 Phase 26), not a build task. Success criterion is a measurement result (a table of "changed dependency → recompiled files"), not new production code. If it reveals a real gap, THAT becomes a follow-up item — don't pre-build a fix for an unconfirmed problem. |

## Feature Dependencies

```
BOUNDS-01 (runtime forwarder fix)
    └──shares root cause with──> BOUNDS-02 method-level (same JvmErasure erasedGlb residual)

BOUNDS-02 class-level (new TYPEREFsymbol/prefix-writer pickler work)
    └──independent of──> BOUNDS-01 / BOUNDS-02 method-level (different blocker entirely)
    └──builds on precedent of──> A1FIX-01 (v1.4 Phase 34.1's semantic-flag TASTY tag-selection fix) —
        precedent for "add a missing pickler capability," not a reusable mechanism

Value-class deep cut (interface-implementing, generic/nullable/Any-underlying, nested, kotlin.Result)
    └──requires──> VALCLASS-01/02 (v1.1 Phase 17 erase-to-underlying + mangled-name forwarder) as foundation
    └──kotlin.Result sub-case also touches──> kettle-runtime's FutureContinuation (v1.7) — shared surface,
        not a hard dependency

Unsigned-arithmetic correctness (+/-/comparison semantics)
    └──requires──> VALCLASS-02 (v1.1 Phase 17, raw round-trip only) as foundation — this item is explicitly
        "finish what VALCLASS-02 started," not a new mechanism

Default args on abstract members
    └──requires──> DEFARG-01/02/03 ($default bridge mechanism, v1.1 Phase 14)
    └──requires──> DELEG-01/FUTURE-11 (interface-forwarding/default-method mechanisms) for the no-body case

PermittedSubclasses consumption
    └──requires──> EXTRACT-02 (v1.2 Phase 20, ASM capture — already done)
    └──enhances──> SEALED-01/02/03 (v1.0, sealed-hierarchy detection) as an alternate detection source

Nested-plain-class val accessor-name gap
    └──independent── (isolated shared-mapper/emitter naming fix, no upstream dependency)

Inner class of generic outer (consumer path)
    └──requires porting──> INNER-01 (v1.1 Phase 13, IR-plugin path's existing, proven mechanism)

Value class in generic position / APPLIEDtpt (consumer path)
    └──requires porting──> A1FIX-01 (v1.4 Phase 34.1's semantic:Boolean flag mechanism, IR-plugin path)
    └──matches limit of──> IR-plugin path's own pre-existing APPLIEDtpt boundary (parity target, not a new
        capability ceiling)

DELIVER-02 Zinc granularity proof
    └──requires──> transform-cache mechanism (v1.2 Phase 23) + TSPIKE-01 sbt harness (v1.3 Phase 26) — both
        already shipped; this is measurement only
```

### Dependency Notes

- **Shared-root-cause pairing (BOUNDS-01 + BOUNDS-02 method-level):** Both are the SAME `JvmErasure`
  forwarder-erasure bug wearing two different type-signature shapes (intersection bound vs. self-bound). A
  single erasure-mechanism fix plausibly closes both — sequence them as one phase/theme, not two, and measure
  BOTH real triggers (a purpose-built intersection-bound fixture AND a real `.sorted()`/`maxOf` call) against
  the same fix before declaring it closed.
- **BOUNDS-02 class-level is architecturally separate:** its blocker (dotc `[E046]`, needing new pickler
  machinery) has zero mechanism overlap with the erasure fix above — don't let scheduling convenience (both
  are "BOUNDS-02") imply they're one unit of work. It is the single highest-risk item in this list.
- **Two consumer-path items are ports, not exploration:** #8 (inner class of generic outer) and #9 (value
  class in generic position) both have an ALREADY-WORKING reference implementation on the IR-plugin path
  (INNER-01, A1FIX-01). The research question for these two is "why does the metadata-frontend/ASM path not
  reach the same code path," not "how does this construct work" — cheaper and lower-risk than the other
  items despite touching real generics machinery.
- **Value-class deep cut and unsigned arithmetic share a foundation but are separable:** VALCLASS-01/02 is the
  common ancestor, but "implement an interface" (vtable/bridge concern) and "correct unsigned arithmetic"
  (operator-semantics concern) are orthogonal extensions of it — safe to parallelize across two different
  phases/plans without contention.

## MVP Definition (Within This Milestone's Non-Coroutines Scope)

### Close First (highest real-world leverage per unit of risk)

- [ ] BOUNDS-02 method-level erasure residual — closes kotlin-stdlib's own `sorted()`/`maxOf`/`minOf` family,
  the single most ubiquitous real trigger in this entire list
- [ ] Nested-plain-class `val` accessor-name gap — lowest complexity, isolated, unblocks any nested-class-
  with-properties consumption silently failing today
- [ ] Value class implementing an interface (starting with `Comparable`, covering `kotlin.time.Duration`) —
  real stdlib type, high real-world frequency, natural first deep-cut sub-case since `Comparable` is also
  BOUNDS-02's own bound target (shared test fixtures possible)

### Close Next (real but requires the above as foundation, or path-parity ports)

- [ ] `kotlin.Result<T>` (generic/nullable/Any-underlying value class) — pairs naturally with the coroutines
  workstream this milestone also includes (shared `kettle-runtime` surface)
- [ ] Default args on abstract members — direct, low-novelty extension of an existing, well-understood
  mechanism
- [ ] Value class in generic position / `APPLIEDtpt` (consumer path) and inner class of generic outer
  (consumer path) — both are IR-path-parity ports with an existing reference implementation to copy from
- [ ] Unsigned-arithmetic correctness semantics

### Defer Within Scope, Sequence Last (real but higher risk or lower urgency)

- [ ] BOUNDS-01 runtime round-trip — genuinely rare real trigger; do after the shared BOUNDS-02 method-level
  fix since they likely resolve together
- [ ] `PermittedSubclasses` consumption — capture side already done, but zero currently-known real trigger;
  low cost, low urgency, fine to slot wherever convenient
- [ ] BOUNDS-02 class-level F-bound — highest-risk single item (new pickler capability required); budget it
  its own dedicated phase, don't bundle with anything else
- [ ] DELIVER-02 Zinc granularity proof — a measurement spike, not a build task; can run independently of
  everything else and doesn't block any other item

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|----------------------|----------|
| BOUNDS-02 method-level erasure | HIGH | MEDIUM | P1 |
| Nested-class `val` accessor-name gap | MEDIUM | LOW | P1 |
| Value class implementing interface (`Comparable`/`Duration`) | HIGH | MEDIUM-HIGH | P1 |
| `kotlin.Result<T>` value class | MEDIUM-HIGH | HIGH | P2 |
| Default args on abstract members | MEDIUM | MEDIUM | P2 |
| Value class in generic position (consumer path) | MEDIUM | MEDIUM | P2 |
| Inner class of generic outer (consumer path) | LOW-MEDIUM | MEDIUM | P2 |
| Unsigned-arithmetic correctness | MEDIUM | MEDIUM | P2 |
| BOUNDS-01 runtime round-trip | LOW | HIGH | P3 |
| `PermittedSubclasses` consumption | LOW | LOW-MEDIUM | P3 |
| BOUNDS-02 class-level F-bound | LOW-MEDIUM | HIGH | P3 |
| DELIVER-02 Zinc granularity proof | LOW (internal rigor) | LOW | P3 |

**Priority key:** P1: closes a gap real, unmodified Kotlin library code plausibly hits today. P2: real but
needs P1 groundwork or is a lower-frequency real trigger. P3: rare real trigger, high cost, or (DELIVER-02)
not a fidelity feature at all — sequence for schedule convenience, not urgency.

## Candidate Real-Library Validation Targets (Beyond Arrow/http4k/kotlinx-datetime/OkHttp)

| Item | Candidate | Confidence | Why |
|------|-----------|------------|-----|
| BOUNDS-02 method-level | **kotlin-stdlib itself** (`Iterable<T>.sorted()`, `maxOf`, `minOf`, `coerceIn`) | HIGH | Confirmed exact signature `fun <T : Comparable<T>> Iterable<T>.sorted(): List<T>` on kotlinlang.org; transitively exercised by nearly every existing example already, no new dependency needed |
| Value class implementing interface | **`kotlin.time.Duration`** (stdlib, `@JvmInline value class … : Comparable<Duration>`) | HIGH | Confirmed via JetBrains/kotlin source (`Duration.kt`) and kotlinlang.org API docs; zero new dependency, and Duration is already commonly returned by Ktor/coroutines-adjacent APIs |
| `kotlin.Result<T>` | **stdlib `runCatching { … }` / any suspend-fun caller already in `kettle-runtime`'s v1.7 surface** | HIGH | `Result<T>`'s wire contract IS the coroutine `Continuation.resumeWith` contract this project already ships against; no new library needed, reuse existing suspend fixtures |
| Value class in generic position / typed IDs | **A purpose-built fixture modeled on the "typed ID" idiom** (no single canonical published library found; the pattern is a coding convention, not a specific library's public API) | MEDIUM | Multiple independent sources (Lord Codes, DDD-in-Kotlin writeups) confirm the idiom is widespread, but it's per-project convention, not centralized in one dependency — a fixture is more representative than any one real jar |
| Unsigned-arithmetic correctness | **`kotlinx-io`'s `CRC32Sink`** (real `UInt` xor/shift/`UIntArray`-table checksum implementation) | MEDIUM | Found via web search describing kotlinx-io's CRC32 support using UInt operations; recommend direct verification of the current `kotlinx-io` source/version before committing it as a phase's acceptance target, since this wasn't fetched from primary source |
| Unsigned-arithmetic correctness (alternate) | **`com.ionspin.kotlin:bignum`** (arbitrary-precision arithmetic, internally `UIntArray`/`ULong`-based, public API converts from/to `UInt`/`ULong`) | MEDIUM | Confirmed via GitHub README/changelog: uses `ULong`/`UInt` inline classes heavily and exposes `fromULong()`/`fromUInt()`; good candidate for exercising boxed unsigned arithmetic in generic/collection contexts, though its top-level arithmetic operators are on `BigInteger`/`BigDecimal`, not raw `UInt`/`ULong` themselves — verify the specific call sites that hit `UInt`/`ULong` operators directly before locking it in |
| BOUNDS-01 (all-interface intersection bound) | None found — no confirmed real published library exposes an all-interface multiple-bound generic in its public API | LOW | Searched specifically; only found the Java `Collections.max`-style shape, which has a class bound (`Object`), not "all-interface." Recommend a purpose-built fixture as the primary target rather than searching further. |
| BOUNDS-02 class-level F-bound (CRTP builder) | None found in the Kotlin ecosystem specifically (CRGP/F-bounded builder pattern is well-documented for Java/Log4j, not confirmed for a real published Kotlin library) | LOW | The pattern is real and named, but idiomatic Kotlin tends to favor other builder styles (DSL-with-lambda-receivers) over Java-style CRTP builders; a purpose-built fixture is the honest choice here |
| `PermittedSubclasses` consumption | None of this project's own current validation libraries (Arrow, http4k, kotlinx-datetime, OkHttp) trigger it; no other major library confirmed to default to `jvmTarget>=17` | LOW | Confirmed via search: default `jvmTarget` when unset is 1.8; most published libraries target 1.8/11 for compatibility. Recommend a purpose-built fixture explicitly compiled with `jvmTarget=17` |
| Inner class of generic outer (consumer path) | None found as a clean, named external target; Kotlin's own stdlib collection/iterator types are compiler-intrinsic, not useful as an external consumer-path trigger | LOW | Recommend reusing/adapting INNER-01's original v1.1 Phase 13 fixture shape rather than hunting for a real library |
| Default args on abstract members | No specific named real library confirmed, but the shape (optional-parameter SPI/listener interface methods) is a common enough Kotlin idiom that almost any plugin-style library is plausible; not independently verified against a specific real jar | LOW-MEDIUM | Treat as a fixture-first item; if time allows, spot-check whether Arrow or http4k (already in-repo) happen to expose any interface method with a default parameter as a bonus real-world data point |

## Sources

- [Kotlin `Iterable<T>.sorted()` API docs](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.collections/sorted.html) — confirms `fun <T : Comparable<T>>` F-bound shape (BOUNDS-02 method-level real trigger)
- [`kotlin.time.Duration` API docs](https://kotlinlang.org/api/latest/jvm/stdlib/kotlin.time/-duration/) and [source](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/src/kotlin/time/Duration.kt) — confirms `@JvmInline value class … : Comparable<Duration>`
- [Kotlin unsigned integer types docs](https://kotlinlang.org/docs/unsigned-integer-types.html) and [UInt.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/unsigned/src/kotlin/UInt.kt)/[ULong.kt](https://github.com/JetBrains/kotlin/blob/master/libraries/stdlib/unsigned/src/kotlin/ULong.kt) sources
- [kotlin-multiplatform-bignum GitHub](https://github.com/ionspin/kotlin-multiplatform-bignum) — unsigned-heavy arbitrary-precision arithmetic library candidate
- [Kotlin interfaces documentation](https://kotlinlang.org/docs/interfaces.html) — `DefaultImpls`/JVM-8-default-method mechanism for interface default args
- [JEP 409: Sealed Classes](https://openjdk.org/jeps/409) and [KEEP sealed-interface-freedom proposal](https://github.com/Kotlin/KEEP/blob/master/proposals/sealed-interface-freedom.md) — `PermittedSubclasses` JVM attribute semantics and Kotlin's own plan to recognize it
- [Kotlin Gradle project configuration docs](https://kotlinlang.org/docs/gradle-configure-project.html) — confirms default `jvmTarget` (1.8 when unset)
- Curiously Recurring Generic Pattern / F-bounded polymorphism discussion threads (Kotlin Discussions forum, Wikipedia CRTP article) — confirms the pattern's real-but-Java-leaning usage profile
- Typed-ID / value-class DDD idiom writeups (Lord Codes "Enforcing type safety of IDs in Kotlin"; multiple independent Medium/dev.to DDD-in-Kotlin articles) — confirms `List<ValueClassId>` as a widespread real pattern
- `.planning/PROJECT.md` (this repository) — full "Deferred to v2" backlog text, root-cause descriptions, and prior-milestone precedent for each item (primary source for all "expected behavior" framing above)

---
*Feature research for: Kettle v2.0 "Deferred-to-v2 Closure" milestone — non-coroutines backlog*
*Researched: 2026-09-27*
