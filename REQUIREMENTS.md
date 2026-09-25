# Requirements: Kettle v1.7 — Suspend Function Support

**Defined:** 2026-09-23
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from Kettle-generated TASTY, no Java-interop fallback needed.

**Milestone scope note:** "Level 1" only — any plain Kotlin `suspend fun`, mapped mechanically to its real
compiled JVM ABI. Full `kotlinx-coroutines` primitives (`CoroutineScope`, `launch`/`async`, `Flow`,
structured concurrency, cancellation, dispatchers) are explicitly OUT of this milestone — see `v2
Requirements` and PROJECT.md's `COROUTINES-01` deferred entry.

## v1 Requirements

### Detection

- [x] **SUSPEND-01**: Both front-ends detect a Kotlin `suspend fun` instead of silently discarding the
  signal — the compiler-plugin path reads `IrSimpleFunction.isSuspend`, the consumer-side path reads
  `KmFunction.isSuspend`, and the shared `KFunctionDecl` IR carries a new `isSuspend: Boolean` field
  (confirmed via real code reading 2026-09-23: neither front-end reads this today, and `KFunctionDecl` has
  no such field) — Validated 2026-09-23 via `49-GATE-EVIDENCE.md`'s `## Bookkeeping call`: both extractors
  proven reading their real sources on a real compile by the committed, re-runnable
  `dev.kettle.plugin.SuspendDetectionDifferentialTest` (7/7, both Scala legs); honest limit recorded — the
  gate's own `kettle-gradle-plugin` failures (external HTTP 429, module untouched by this phase) do not
  reflect on this requirement, argued explicitly in the gate evidence rather than assumed

### ABI Mapping

- [x] **SUSPEND-02**: A derived Scala 3 facade for a plain top-level or member `suspend fun` matches the
  real compiled JVM ABI: `Continuation[T]` threaded as a trailing `using` (context) parameter, return type
  expressed as the union `T | COROUTINE_SUSPENDED`, both verified against the exact pinned Kotlin compiler
  version's real compiled output (not assumed) — Validated 2026-09-24 via `51-GATE-EVIDENCE.md`
- [x] **SUSPEND-03**: A derived Scala 3 facade for a Kotlin `suspend` extension function correctly composes
  the existing receiver-as-leading-parameter mechanism (EXT-01/02) with the new trailing `Continuation`
  `using` parameter (SUSPEND-02) — proven under composition, not assumed by analogy — Validated 2026-09-24
  via `52-GATE-EVIDENCE.md` (SC1 + SC2 PASS: descriptor equality against kotlinc's real host method, real-JVM
  execution on both CPS outcomes)
- [x] **SUSPEND-04**: A derived Scala 3 facade for a `suspend fun` declared on a class or interface, called
  (not implemented) from Scala, works identically to the top-level/member case (SUSPEND-02) — covering the
  dominant real-world shape (Room/Retrofit-style DAO and service interfaces) — Validated 2026-09-24 via
  `53-GATE-EVIDENCE.md` (SC1-SC4 PASS: concrete class member, abstract interface member, interface default
  method, open/override virtual dispatch, all executed on a real JVM on both CPS outcomes)
- [x] **SUSPEND-05**: Overloaded suspend/non-suspend pairs sharing the same declared name derive as two
  distinguishable, independently callable Scala members — new TASTY-emitter territory (two same-name
  members differing only by a trailing `using` clause and a union return type), proven via a dedicated test,
  not assumed to fall out of SUSPEND-02 for free — Validated 2026-09-24 via `54-GATE-EVIDENCE.md` (SC1 + SC2
  PASS: two distinct DEFDEFs per name confirmed by direct TASTY inspection of Kettle's own and the real
  derived facade, both overloads of every pair executed on a real JVM with their own correct results)

### Runtime Bridge

- [x] **SUSPEND-06**: A new `kettle-runtime` module provides `Continuation[T]` bound to the real
  `kotlin.coroutines.Continuation` interface and `COROUTINE_SUSPENDED` bound to the real
  `kotlin.coroutines.intrinsics` sentinel — real, callable JVM types, not reimplementations — Validated
  2026-09-24 via `50-GATE-EVIDENCE.md`'s `## Bookkeeping call` (backed by SC1+SC2, both PASS): `kotlin-
  runtime` builds cleanly on both Scala legs with zero `kotlinx-coroutines-core` on any classpath,
  `Continuation[T]` compiles to no `.class` file (a pure alias), and `COROUTINE_SUSPENDED` is bound via
  `MethodHandles.publicLookup().findStatic` against the real `IntrinsicsKt.getCOROUTINE_SUSPENDED()`,
  reference-identity (`if_acmpne`) confirmed by both bytecode and a 5/5-both-legs regression test
- [x] **SUSPEND-07**: `kettle-runtime` provides a `Future`-based adapter that drives a raw CPS call to
  completion: correctly distinguishes the "did not suspend" (real value, including boxed-primitive
  unboxing) and "did suspend, resumed later" (`COROUTINE_SUSPENDED` sentinel, reference-identity check)
  paths, and correctly propagates failure on BOTH the synchronous-throw path and the
  `resumeWith(Result.failure(...))`-after-suspension path — Validated 2026-09-24 via
  `50-GATE-EVIDENCE.md`'s `## Bookkeeping call` (backed by SC3+SC4, both PASS): `FutureContinuation`
  genuinely `implements kotlin.coroutines.Continuation<T>`, each of the three required CPS outcomes has
  its own dedicated passing test on both legs, and the double-`resumeWith` policy (first outcome wins,
  later ones logged and dropped via the non-throwing `Promise.tryComplete`) is documented in source and
  covered by a 5/5-both-legs test

### Validation

- [x] **SUSPEND-08**: A real, end-to-end proof — a purpose-built, honestly-labeled Kotlin fixture (not one
  of the four existing `examples/consumer-showcase` libraries, none of which exercise `suspend fun`) is
  compiled, derived, and called from real Scala 3 code, executed on a real JVM, exercising BOTH the "did not
  suspend" fast path and the "genuinely suspends and resumes later" path (via `kotlin.coroutines
  .suspendCoroutine`, stdlib-only, no `kotlinx-coroutines` dependency pulled in) — Validated 2026-09-25 via
  `55-GATE-EVIDENCE.md` (SC1-SC4 PASS: a purpose-built toy warehouse-ledger fixture compiled through kotlinc
  + Kettle and consumed by -Werror scalac on both 3.3.8 and 3.9.0; fast path, genuine suspendCoroutine
  suspend/resume, and cross-thread resumeWith(Result.failure) -> failed Future, all executed on a real JVM)

## v2 Requirements

Deferred to a future milestone. Tracked but not in this roadmap.

### Coroutines (full kotlinx-coroutines primitives)

- **COROUTINES-01**: `CoroutineScope`, `launch`/`async`, structured concurrency, cancellation, dispatchers —
  a materially larger, separate future effort (a meaningful slice of a concurrency runtime, not a
  TASTY-mapping problem); explicit user decision 2026-09-23
- **FLOW-01**: `Flow<T>` (cold streams, backpressure, cancellation semantics) — a materially larger, separate
  mapping problem than a single suspending call
- **SUSPENDLAMBDA-01**: Scala constructing a suspend-lambda value (`suspend () -> T`-typed parameter) to
  pass INTO Kotlin higher-order APIs — the reverse mapping direction from this milestone's target, needs its
  own design
- **SUSPENDOVERRIDE-01**: Scala implementing/overriding a Kotlin `suspend fun` interface member so Kotlin
  code can call back into it — also reverse-direction, needs a CPS-compatible-override mechanism this
  milestone does not build

### Ergonomics (P2/P3, not required for "usable")

- **SUSPENDFUTURE-01**: Auto-generated `Future`-returning convenience wrapper per derived suspend method
  (vs. manually invoking the `kettle-runtime` adapter) — pure ergonomics on top of SUSPEND-02..07
- **SUSPENDCTX-01**: Configurable `ExecutionContext`/executor for where the adapter's `Future` resolves

## Out of Scope

| Feature | Reason |
|---------|--------|
| Suspend properties, suspend constructors, suspend operator overloads | These don't exist in the Kotlin language — confirmed via official docs and open, unshipped YouTrack feature requests (KT-15555, KT-27871). Nothing to map. |
| `kotlinx-coroutines` builders/primitives, `Flow`, structured concurrency, cancellation, dispatchers | Explicitly deferred — see v2 Requirements `COROUTINES-01`/`FLOW-01` |
| Dispatcher/thread-context propagation (`Dispatchers.Main`/`IO`) claimed as working | `kettle-runtime`'s bridge Continuation carries a minimal context by default; actual behavior against a real dispatching suspend fun must be measured and documented, never asserted as supported |
| A `.cancel()` API on the `Future` adapter that implies real Kotlin-side cancellation | No `Job`/`CoroutineScope` exists in Level 1's design; nothing meaningful to cancel |

## Traceability

Which phases cover which requirements. Filled during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| SUSPEND-01 | Phase 49 | Validated |
| SUSPEND-02 | Phase 51 | Validated |
| SUSPEND-03 | Phase 52 | Validated |
| SUSPEND-04 | Phase 53 | Validated |
| SUSPEND-05 | Phase 54 | Validated |
| SUSPEND-06 | Phase 50 | Validated |
| SUSPEND-07 | Phase 50 | Validated |
| SUSPEND-08 | Phase 55 | Validated |

**Coverage:**
- v1 requirements: 8 total
- Mapped to phases: 8
- Unmapped: 0 ✓
- Validated: 8 (SUSPEND-01, SUSPEND-02, SUSPEND-03, SUSPEND-04, SUSPEND-05, SUSPEND-06, SUSPEND-07, SUSPEND-08)
- Pending: 0

---
*Requirements defined: 2026-09-23*
*Last updated: 2026-09-25 after Phase 55 closed — SUSPEND-08 Validated via `55-GATE-EVIDENCE.md` (8/8 total);
every v1.7 requirement Validated, milestone ready for audit.*
*Previously: 2026-09-24 after Phase 54 closed — SUSPEND-05 Validated via `54-GATE-EVIDENCE.md`
(7/8 total), SUSPEND-08 still Pending, mapped to its own not-yet-started Phase 55.*
*Previously: 2026-09-24 after Phase 53 closed — SUSPEND-04 Validated via `53-GATE-EVIDENCE.md`
(6/8 total), SUSPEND-05/08 still Pending, each mapped to its own not-yet-started phase (54-55).*
*Previously: 2026-09-24 after Phase 52 closed — SUSPEND-03 Validated via `52-GATE-EVIDENCE.md`
(5/8 total), SUSPEND-04/05/08 still Pending, each mapped to its own not-yet-started phase (53-55).*
*Previously: 2026-09-24 after Phase 51 closed — SUSPEND-02 Validated via `51-GATE-EVIDENCE.md`
(4/8 total), SUSPEND-03..05/08 still Pending, each mapped to its own not-yet-started phase (52-55).*
*Previously: 2026-09-24 after Phase 50 closed — SUSPEND-06/07 Validated via `50-GATE-EVIDENCE.md`
(3/8 total), SUSPEND-02..05/08 still Pending, each mapped to its own not-yet-started phase (51-55).*
*Previously: 2026-09-23 after Phase 49 closed — SUSPEND-01 Validated (1/8), SUSPEND-02..08 still Pending,
each mapped to its own not-yet-started phase (50-55).*
*Previously: 2026-09-23 after roadmap creation — 7 phases (49-55), all 8 v1 requirements mapped 1:1,
zero orphaned requirements. See `.planning/ROADMAP.md` for full phase goals/success criteria.*
