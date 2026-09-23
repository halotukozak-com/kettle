# Feature Research: Kotlin `suspend fun` Level-1 ABI Support (v1.7)

**Domain:** Kotlin-to-Scala-3-TASTY derivation — adding mechanical `suspend fun` ABI mapping (no
kotlinx-coroutines primitives) to Kettle's existing compiler-plugin and consumer-side front-ends, plus a new
`kettle-runtime` bridge module.
**Researched:** 2026-09-23
**Confidence:** MEDIUM-HIGH (JVM ABI mechanics: HIGH, confirmed via official Kotlin docs/YouTrack/JetBrains
compiler source references and a Baeldung-documented Java-interop pattern that is structurally the same
problem Kettle's `kettle-runtime` needs to solve. Real-world usage-shape prevalence: MEDIUM, WebSearch-verified
against widely-known, representative libraries — Room, Retrofit, Ktor — not exhaustively surveyed against
Kettle's own four showcase libraries, which turn out NOT to exercise `suspend` themselves, a genuine gap
called out below.)

## Feature Landscape

### How `suspend fun` actually appears in real Kotlin libraries

Every shape below is a **real, common pattern** in production Kotlin libraries, not a hypothetical. Grounding:
Room (`androidx.room`), Retrofit's coroutine adapter, Ktor's client/server suspend surface, and the Kotlin
language spec/compiler source itself (`coroutines-codegen.md`, JetBrains/kotlin).

1. **Top-level / member `suspend fun`, arbitrary signature** — the base case. e.g. Room DAO methods
   (`@Query(...) suspend fun getUserById(id: Int): User?`), Retrofit service methods
   (`@GET("users") suspend fun getUsers(): List<User>`). This is the shape the milestone's "any plain
   `suspend fun`" scope decision is built around.
2. **`suspend` functions declared in an `interface`/`abstract class`, meant to be CALLED (not implemented) by
   the consumer** — Room `@Dao interface UserDao { suspend fun insert(u: User) }`, Retrofit's generated proxy
   implementing a `suspend fun`-bearing service interface. From the Scala caller's point of view this is
   indistinguishable from case 1 once Kettle has already-derived member-function machinery in place — the
   `suspend` ABI transform applies per-method regardless of whether the enclosing type is a class or
   interface.
3. **`suspend` functions declared in an `interface`/`abstract class`, meant to be IMPLEMENTED/overridden by
   the Scala caller** (so that Kotlin runtime code later calls back into Scala-authored logic) — e.g. a
   pluggable strategy/engine interface (`interface HttpClientEngine { suspend fun execute(...): Response }`
   in Ktor's real architecture). This is a genuinely different, harder direction: Scala code would need to
   produce a real CPS-compatible override (participate correctly in `resumeWith`/state-machine calling
   convention from the Kotlin caller's side), not just call an already-compiled Kotlin method. See
   Anti-Features.
4. **`suspend` extension functions** — very common (`suspend fun HttpClient.get(url): HttpResponse`-shaped
   APIs are the norm in coroutine-first Kotlin libraries). ABI-wise this is the receiver-as-leading-positional-
   parameter shape Kettle already derives for ordinary extension functions (EXT-01/02), PLUS the trailing
   `Continuation` parameter.
5. **Suspend properties — DO NOT EXIST.** Confirmed via official Kotlin documentation and JetBrains YouTrack
   (`KT-15555`, still open as a feature request, not shipped): "Property getters and setters, constructors,
   and some operator functions... cannot have the suspend modifier." **This is not a gap in Kettle — there is
   nothing to map.** Worth stating explicitly in the milestone's own scope documentation so nobody later
   files this as a missing feature. HIGH confidence (official docs + open language-design YouTrack ticket).
6. **Suspend lambdas passed as parameters** (`fun <T> retry(times: Int, block: suspend () -> T): T`-shaped
   higher-order functions) — real and common (retry/backoff helpers, `withTimeout`-style wrappers, custom
   coroutine-adjacent utility libraries), but this is a **suspend function TYPE**, not a `suspend fun`
   declaration — the compiled shape is a `kotlin.jvm.functions.FunctionN` whose LAST type parameter is
   `Continuation<? super T>` and whose declared arity is bumped by one, with a `kotlin.Metadata`-level flag
   marking it as a suspend-lambda type so kotlinc's callers treat `invoke` specially. Consuming this from Scala
   (i.e., Scala CONSTRUCTING a value that Kotlin code can call as a suspend lambda) is a distinct, harder
   mapping problem than mapping a `suspend fun` DECLARATION — see Anti-Features.
7. **Overloaded suspend / non-suspend pairs, same declared name** — real (a library offering both a blocking
   and a suspending variant, or Kotlin-generated `$default`-bridge overloads combined with `suspend`). At the
   JVM level these are ALREADY distinct signatures (the suspend variant carries an extra trailing
   `Continuation` parameter), so overload resolution is not ambiguous at the bytecode level — the risk is
   entirely in how Kettle's own TASTY emission represents two derived Scala members that end up looking
   identical except for a trailing `using` clause and a different return type.

### Table Stakes (must hold for the milestone's "usable, not just technically correct" bar)

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| `isSuspend` detection in both front-ends | Root cause of the whole gap — confirmed neither `IrModuleExtractor` nor `MetadataMemberExtractor` reads it today | LOW | Already an explicit target feature in PROJECT.md; both signals (`IrSimpleFunction.isSuspend`, `KmFunction.isSuspend`) are simple booleans already exposed by the underlying APIs Kettle already depends on |
| Top-level / member `suspend fun` → `Continuation[T]` `using` param + `T \| COROUTINE_SUSPENDED` return | The base case every other shape builds on; matches real compiled JVM ABI exactly (confirmed via JetBrains compiler docs: every suspend fun gets a hidden trailing `Continuation` param and its state machine returns either the real value or the `COROUTINE_SUSPENDED` sentinel) | LOW-MEDIUM | Directly mirrors CTXREC-01's existing context-receiver-to-`using`-clause mechanism — same shape, different source signal. Union-return-type emission (`T \| COROUTINE_SUSPENDED`) is new pickler work but Scala 3 natively supports union types |
| Suspend extension functions | Extremely common in coroutine-first library APIs (Ktor-style `suspend fun Receiver.member(...)`) | LOW-MEDIUM | Composes two already-separate mechanisms: EXT-01/02's receiver-as-leading-param + the new Continuation-context-param mapping. Verify parameter ORDER (receiver first positional, Continuation trailing `using`) holds under composition — not yet proven, just plausible |
| `suspend fun` on classes/interfaces, called (not implemented) by Scala | Room/Retrofit-shaped DAOs and service interfaces are a dominant real-world `suspend` usage pattern | LOW-MEDIUM | Rides existing member-function derivation; only the per-method signature transform is new |
| Correct 2-path return handling: "did not suspend" (real value, sometimes a boxed primitive) vs "did suspend" (`COROUTINE_SUSPENDED` sentinel) | Without this the derived facade is unusable — a caller can't tell whether to read the return value or wait for `resumeWith` | MEDIUM | Must be a reference-equality check against the REAL `kotlin.coroutines.intrinsics.CoroutineSingletons.COROUTINE_SUSPENDED` singleton (JVM erases the return type to `Object`); primitive-returning suspend funs (e.g. Room's `suspend fun count(): Int`, a real, common shape) come back boxed and must be unboxed correctly by the adapter |
| Exception propagation on BOTH failure paths | A `suspend fun` can fail either by throwing synchronously (before any suspension point) OR by the runtime later calling `continuation.resumeWith(Result.failure(e))` (after suspension) — both are real, both must surface as a failed `Future`, and this exact asymmetry is a documented real foot-gun in the Java-interop literature (Baeldung's coroutine-from-Java guide) | MEDIUM | Genuinely easy to miss one path when only testing the happy case; needs explicit dual-path test coverage |
| `kettle-runtime`'s `Continuation[T]` bound to the real `kotlin.coroutines.Continuation` + real `COROUTINE_SUSPENDED` sentinel | Without binding to the REAL Kotlin runtime types (not reimplementations), the derived facade is not actually callable against real compiled Kotlin bytecode | LOW | A type/value binding, not new logic — same "erase-to-underlying + real class" discipline Kettle already applies elsewhere (e.g. value classes) |
| `kettle-runtime` `Future`-based convenience adapter (construct `Continuation`, drive the call, resolve/fail a `Future`) | The bare mechanical ABI (raw `Continuation` `using` param + union return) is real but NOT independently usable — a caller would otherwise have to hand-implement `Continuation.resumeWith` and the sentinel check themselves for every single call site | MEDIUM | This is the actual ergonomics deliverable; structurally the same problem Baeldung's Kotlin-suspend-from-Java guide solves for Java callers today (custom `Continuation` → `CompletableFuture`), just retargeted to Scala's `Future`/`Promise` |
| Overloaded suspend/non-suspend pairs derive as two distinguishable, both-callable Scala members | Real pattern (blocking + suspending variant of the same API); JVM already disambiguates via the extra trailing param, so this should "just work" once the base mapping is right, but needs explicit verification | LOW-MEDIUM | Flag for a dedicated regression test — not guaranteed by the ABI alone, TASTY emission for two same-name members differing only in a trailing `using` clause + return-type union is new emitter territory |
| Real end-to-end proof: real `suspend fun`, both "did not suspend" and "did suspend, resumed later" paths, real JVM | Matches the milestone's own explicit acceptance bar in PROJECT.md | N/A (validation, not a feature) | **Gap found this research pass:** none of the four libraries already in `examples/consumer-showcase` (Arrow, http4k, kotlinx-datetime, OkHttp) meaningfully exercise `suspend fun` in their core public API surface — Arrow's coroutine integration lives in a separate `arrow-fx-coroutines` module not currently vendored, http4k/OkHttp are callback/blocking-oriented, kotlinx-datetime has none. The milestone will likely need either a small purpose-built fixture library or a new real target (e.g. a minimal Room-shaped or Retrofit-shaped real dependency) rather than reusing the existing showcase set as-is — worth flagging for roadmap phase sequencing |

### Differentiators (real ergonomic value beyond the bare minimum, not required to be "usable")

| Feature | Value Proposition | Complexity | Notes |
|---------|--------------------|------------|-------|
| Auto-generated `Future`-returning convenience wrapper per derived `suspend fun` (not just a manually-invoked `kettle-runtime` helper) | Removes the need for every call site to manually construct a `Continuation` via the runtime adapter — closer to "just call it like a normal async method" | MEDIUM | A codegen/emission-side addition on top of the table-stakes raw ABI facade; genuinely improves DX but is additive, not required for correctness |
| Configurable `ExecutionContext`/executor for where the `Future` resolves | Lets callers control threading instead of being locked into whatever thread `resumeWith` happens to be called from (which depends entirely on the underlying suspend fun's own internal dispatch, itself out of Level-1's control) | LOW-MEDIUM | Nice-to-have API surface on the `kettle-runtime` adapter |
| Clear, located diagnostic for any suspend shape still refused (rather than a silent gap re-appearing) | Directly continues this project's own "refuse more, ship less, never silent" discipline already applied to every other construct | LOW | Consistent with existing `UnsupportedConstruct` registry pattern already used project-wide |

### Anti-Features (explicitly OUT of Level-1 scope — do not imply support)

These are the genuine foot-guns: capabilities a caller might reasonably assume are included once they see
"suspend function support," but that Level 1's bare-`Continuation`-ABI design cannot honestly provide.

| Feature | Why It Looks Like It Should Be Included | Why It's Genuinely Out of Scope for Level 1 | What To Do Instead |
|---------|------------------------------------------|-----------------------------------------------|---------------------|
| `kotlinx-coroutines` builders (`launch`, `async`, `runBlocking`), `CoroutineScope`, structured concurrency | "Suspend function support" sounds like it should let you use coroutines idiomatically | Explicitly and already excluded by the milestone's own scope decision — reimplementing a meaningful slice of a concurrency runtime, not a TASTY-mapping problem | Document plainly: Level 1 gives ABI-level callability only; full coroutine ergonomics is a separate, deferred future milestone (already tracked) |
| `Flow<T>` (cold streams, `suspend collect(FlowCollector)`) | Flow is extremely common alongside `suspend fun` in the same real libraries (Room, Retrofit-adjacent APIs) — users will assume both come together | Flow needs cold-stream/backpressure/cancellation semantics that are a materially larger, separate mapping problem than a single suspending call; explicitly named out-of-scope by the milestone context | State explicitly: Flow is NOT covered; do not derive a callable facade for `Flow`-returning methods that implies it works — either refuse cleanly with a diagnostic or leave it in the existing silent-gap state only if explicitly disclosed, never implied working |
| Structured-concurrency guarantees (parent/child cancellation propagation, `Job` hierarchy) | Real coroutine code assumes cancellation propagates through a `Job` tree | A bare `Continuation` driven by `kettle-runtime` has no `Job` and no `CoroutineScope` — any suspend fun that internally relies on structured concurrency (spawns children, expects a cancellable parent scope) may behave differently or incompletely when invoked this way | Document as a known limitation: functions that are "leaf" suspend calls (pure computation, single I/O op) are the safe/intended target; functions relying on child-coroutine spawning internally are NOT guaranteed correct even though they'll compile and often run |
| Cancellation (`CancellationException` semantics, cooperative cancellation checks) | "Async support" implies cancel-ability | No `Job` is provided by the bare adapter, so there's nothing to cancel; a `Future` doesn't have a native cancel-and-propagate-into-Kotlin-coroutine mechanism | Do not expose a `.cancel()` on the `Future` adapter that pretends to do anything meaningful inside the Kotlin call; if a cancel API is offered at all, document exactly what it does (probably nothing to the in-flight Kotlin-side computation) |
| Dispatcher / thread-context propagation (`Dispatchers.Main`/`IO`/`Default`) | Real coroutine code is dispatcher-aware; users will assume `withContext(Dispatchers.IO)`-style behavior "just works" | `kettle-runtime`'s bridge Continuation will carry a minimal/`EmptyCoroutineContext`-shaped context by default, not a real `ContinuationInterceptor`; a suspend fun that itself calls `withContext(...)` still generally works (kotlinx-coroutines' own dispatch machinery handles context-less callers reasonably in most cases per the JVM continuation-passing design), but this is exactly the kind of behavior that should be MEASURED, not assumed, before any claim is made | Explicitly test and document actual behavior against a real suspend fun that internally dispatches, rather than asserting it statically; do not promise dispatcher-aware behavior as a feature |
| Scala constructing a suspend LAMBDA to pass INTO Kotlin (`suspend () -> T`-typed parameters) | Real higher-order Kotlin APIs take suspend lambdas (retry/backoff helpers etc.); looks like a natural companion to "suspend function support" | This is the REVERSE direction of Level 1's actual target — synthesizing a JVM value that correctly implements Kotlin's suspend-`FunctionN` ABI (special arity/Continuation-typed trailing param + `kotlin.Metadata` suspend-lambda flag) from a Scala closure is a genuinely separate, harder mapping problem, not covered by "map a `suspend fun` declaration" | Explicitly refuse/skip function-typed suspend parameters for now (already the effective status quo); revisit only as a future, explicitly-scoped addition, never imply it works because a sibling `suspend fun` mapping shipped |
| Scala IMPLEMENTING/overriding a Kotlin `suspend fun` member so Kotlin code can call back into it | Interfaces meant to be implemented by callers ARE a real, common `suspend` shape (case 3 above) | Requires the Scala override to participate correctly in the CPS calling convention FROM the Kotlin caller's side (i.e., be a valid target of `resumeWith`-driven invocation, potentially itself needing to suspend) — the reverse of "call an already-compiled Kotlin suspend method," and not what the milestone's target features (Continuation-as-context-param on DERIVED methods, `kettle-runtime` calling adapter) are built to do | Document as explicitly unsupported: Level 1 covers CALLING Kotlin-defined `suspend fun`s from Scala, not Scala-authored implementations of Kotlin suspend interface members |
| Suspend properties, suspend constructors, suspend operator overloads (`suspend operator fun getValue`) | Sound like natural extensions of "suspend everywhere" | **These don't exist in the Kotlin language at all** — confirmed via official docs and open YouTrack feature requests (`KT-15555` properties, `KT-27871` suspend operators, still unshipped as of this research) | Nothing to build; explicitly note in scope docs so these are never mistaken for missing coverage |

## Feature Dependencies

```
isSuspend detection (both front-ends)
    └──requires──> nothing new (both underlying signals already exposed by existing dependencies)

Continuation[T] using-param + T|COROUTINE_SUSPENDED return mapping
    └──reuses──> CTXREC-01 (existing context-receiver → using-clause mechanism)
    └──requires──> isSuspend detection

Suspend extension functions
    └──requires──> Continuation-context-param mapping (above)
    └──reuses──> EXT-01/02 (existing receiver-as-leading-positional-param mechanism)

Suspend member functions on classes/interfaces (called, not implemented)
    └──requires──> Continuation-context-param mapping (above)
    └──reuses──> existing member-function derivation (unchanged shape otherwise)

Overloaded suspend/non-suspend pairs
    └──requires──> Continuation-context-param mapping (above)
    └──requires──> TASTY emitter support for two same-name members differing only by trailing
                    using-clause + return-type union (NEW emitter-side work, not yet proven)

kettle-runtime: Continuation[T] / COROUTINE_SUSPENDED real-type bindings
    └──requires──> nothing new (a binding, mirrors existing "erase-to-underlying + real class"
                    discipline used for value classes)

kettle-runtime: Future-based adapter
    └──requires──> kettle-runtime type bindings (above)
    └──requires──> correct 2-path return handling (sentinel check + primitive unboxing)
    └──requires──> dual exception-path handling (synchronous throw AND resumeWith(failure))

Real end-to-end proof (both suspend/no-suspend paths, real JVM)
    └──requires──> ALL of the above
    └──requires──> a real (or purpose-built fixture) target library with genuine suspend fun usage
                    — GAP: none of the 4 existing consumer-showcase libraries qualify, see Table Stakes

Anti-features (Flow, structured concurrency, dispatchers, suspend-lambda-as-parameter,
Scala-implements-Kotlin-suspend-interface) ──conflicts with── implying Level-1 completeness
    └──must be explicitly documented as NOT covered, not silently absent
```

### Dependency Notes

- **Continuation-context-param mapping reuses CTXREC-01:** the milestone context itself already frames this
  as "mirroring CTXREC-01's existing context-receiver mapping" — confirmed as the right mental model here;
  both are "thread an extra implicit value as a trailing `using` parameter" mechanisms.
- **Suspend extension functions require composing two previously-independent mechanisms** (EXT-01/02 receiver
  handling + the new Continuation mapping) that have never been combined before — this composition should be
  its own explicit test surface, not assumed to fall out for free.
- **The overload-pair case needs new TASTY-emitter work**, not just mapper work — two members sharing a name
  but differing only in a trailing `using` clause and a union return type is not a shape any existing
  construct (default arguments, operator overloads) has exercised; treat it as its own small research/design
  question rather than assuming it "just works" by analogy.
- **The real-library validation target is a genuine open gap**, not a solved problem: Kettle's own existing
  four-library showcase set (Arrow, http4k, kotlinx-datetime, OkHttp) does not include a library with a real
  `suspend fun` surface. Whoever scopes phases for this milestone needs to either (a) identify a new real,
  unmodified target library with genuine `suspend` usage (Room and Retrofit-adapter-shaped APIs are the most
  representative, well-documented real-world patterns found in this research), or (b) build a small, honestly-
  labeled vendored fixture — consistent with this project's own stated preference for real-library validation
  over synthetic examples where feasible, but the milestone context doesn't currently name a candidate.

## MVP Definition

### Launch With (Level 1, this milestone)

- [ ] `isSuspend` detection in both front-ends — the root-cause fix, everything else depends on it
- [ ] Top-level/member `suspend fun` → `Continuation[T]` `using` param + `T | COROUTINE_SUSPENDED` return —
      the base mapping every other shape composes with
- [ ] Suspend extension functions — real, common shape, low incremental cost once the base mapping exists
- [ ] Suspend functions on classes/interfaces called (not implemented) by Scala — the dominant real-world
      shape (Room/Retrofit-style)
- [ ] `kettle-runtime`: real `Continuation[T]`/`COROUTINE_SUSPENDED` bindings
- [ ] `kettle-runtime`: `Future`-based adapter with correct 2-path return handling, primitive unboxing, and
      dual exception-path propagation — without this the raw ABI mapping is technically correct but not
      actually usable
- [ ] Real end-to-end proof on both the "did not suspend" and "did suspend, resumed later" paths, real JVM —
      the milestone's own explicit acceptance bar; needs a real-or-fixture target library decision first

### Add After Validation (if Level 1 proves solid)

- [ ] Overloaded suspend/non-suspend pairs — likely fine given the JVM ABI already disambiguates, but treat as
      its own explicit test/verification pass rather than assumed
- [ ] Auto-generated `Future`-returning convenience wrapper per derived suspend method (vs. manual adapter
      invocation) — pure ergonomics, not required for "usable"
- [ ] Configurable `ExecutionContext` on the runtime adapter

### Future Consideration (explicitly deferred, tracked separately, not this milestone)

- [ ] Full `kotlinx-coroutines` primitives (`CoroutineScope`, `launch`/`async`, structured concurrency,
      cancellation, dispatchers) — already named as a separate future milestone in PROJECT.md
- [ ] `Flow<T>` support — a materially larger, separate cold-stream mapping problem
- [ ] Scala constructing suspend-lambda values to pass into Kotlin higher-order APIs — reverse-direction
      problem, not addressed by this milestone's design
- [ ] Scala implementing/overriding Kotlin `suspend fun` interface members for Kotlin to call back into —
      also reverse-direction, needs its own CPS-compatible-override design

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|----------------------|----------|
| `isSuspend` detection (both front-ends) | HIGH | LOW | P1 |
| Base `suspend fun` → Continuation/union mapping | HIGH | MEDIUM | P1 |
| Suspend extension functions | HIGH | LOW-MEDIUM | P1 |
| Suspend member functions (class/interface, called) | HIGH | LOW-MEDIUM | P1 |
| `kettle-runtime` type bindings | HIGH | LOW | P1 |
| `kettle-runtime` `Future` adapter (2-path + exceptions) | HIGH | MEDIUM | P1 |
| Real end-to-end proof (+ target-library decision) | HIGH | MEDIUM (mostly validation effort + finding/building a target) | P1 |
| Overloaded suspend/non-suspend pairs | MEDIUM | LOW-MEDIUM | P2 |
| Auto-generated `Future` wrapper convenience surface | MEDIUM | MEDIUM | P2 |
| Configurable `ExecutionContext` | LOW-MEDIUM | LOW | P3 |
| Suspend-lambda-as-parameter mapping | LOW (explicitly deferred) | HIGH | P3 / deferred |
| Scala-implements-Kotlin-suspend-interface | LOW (explicitly deferred) | HIGH | P3 / deferred |

**Priority key:**
- P1: Must have — this is the milestone's actual deliverable
- P2: Should have if time allows, doesn't block "usable" bar
- P3: Explicitly deferred / future milestone

## Sources

- [Coroutines under the hood — kt.academy](https://kt.academy/article/cc-under-the-hood) — MEDIUM confidence,
  cross-checked against JetBrains compiler-team documentation below
- [JetBrains/kotlin `coroutines-codegen.md` — official compiler backend documentation](https://github.com/JetBrains/kotlin/blob/master/compiler/backend/src/org/jetbrains/kotlin/codegen/coroutines/coroutines-codegen.md)
  — HIGH confidence, authoritative source for the `Continuation`/`COROUTINE_SUSPENDED` compiled-signature
  transform
- [How does suspension work in Kotlin coroutines? — kt.academy](https://kt.academy/article/cc-suspension) —
  MEDIUM confidence
- [`suspendCoroutine` — official kotlinlang.org stdlib API docs](https://kotlinlang.org/api/latest/jvm/stdlib/kotlin.coroutines/suspend-coroutine.html)
  — HIGH confidence, official docs
- [Support suspend get/set of properties — KT-15555, JetBrains YouTrack](https://youtrack.jetbrains.com/issue/KT-15555/Support-suspend-get-set-of-properties)
  — HIGH confidence, confirms suspend properties are a real, still-unshipped feature request, not an
  existing language construct
- [Support getValue/setValue suspend operators — KT-27871, JetBrains YouTrack](https://youtrack.jetbrains.com/issue/KT-27871)
  — HIGH confidence, confirms suspend operator overloads also don't exist yet
- [Calling Kotlin Suspending Functions from Java — Baeldung on Kotlin](https://www.baeldung.com/kotlin/suspend-functions-from-java)
  — MEDIUM-HIGH confidence; directly analogous problem to `kettle-runtime`'s `Future` adapter (custom
  `Continuation` → completable future pattern), same "resumeWith on success/failure, check against the
  suspended sentinel" shape Kettle needs
- Room DAO / Retrofit / Ktor suspend-fun usage patterns — MEDIUM confidence, WebSearch-verified against
  widely-known, representative real-world coroutine-first Kotlin libraries (Android's official Room
  documentation shape, Retrofit's documented coroutine adapter usage)
- `.planning/research/unsupported-construct-triage.md` (this repo) — Bucket D1 (`SUSPEND_FUNCTION`/
  `FUTURE-03`), the project's own prior internal analysis this research builds on directly
- `.planning/PROJECT.md` (this repo) — Current Milestone v1.7 scope decision, CTXREC-01/EXT-01/02 existing
  mechanisms cited as reuse targets
- `examples/consumer-showcase/` directory listing (this repo) — confirms the real-library validation style
  Kettle uses, and surfaces the gap that none of its 4 current libraries exercise `suspend fun`

---
*Feature research for: Kettle v1.7 — Kotlin `suspend fun` Level-1 ABI support*
*Researched: 2026-09-23*
