# Requirements: Kettle v2.0 — Deferred-to-v2 Closure

**Defined:** 2026-09-27
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from Kettle-generated TASTY, no Java-interop fallback needed.

**Milestone scope note:** works through the entire "Deferred to v2" backlog accumulated across v1.1-v1.7
(explicit prior-milestone decisions, not oversights — see `PROJECT.md`'s own "Deferred to v2" section for
the full history of each item). Same "measured, not assumed" discipline as every prior milestone: a real
ground-truth spike before any fix that touches erasure/pickler/runtime-object-graph territory, real
scalac/JVM proof after. `COROUTINES-01` is explicitly in scope despite being materially larger than every
other item — confirmed by explicit user decision 2026-09-27.

## v1 Requirements

### Tech Debt Paydown (v1.7 carryover — done first, before COROUTINES-01 builds on kettle-runtime)

- [ ] **RUNTIME-01**: `kettle-runtime`'s `Future.fromSuspend[T]` correctly unboxes Kotlin's real `Unit`
  singleton on the "did not suspend" fast path, instead of resuming with `kotlin.Unit.INSTANCE`
  (`toString() == "kotlin.Unit"`) where Scala's `()` is expected — closes the gap disclosed identically in
  Phases 53/54/55's own gate evidence.
- [ ] **ERASURE-01**: `JvmErasure.overloadKey` (kettle-mapper) accounts for `Scala3DefDef.trailingUsingParam`
  so a suspend function and a same-own-params non-suspend twin never produce an identical key — closes the
  latent trap Phase 54 confirmed harmless "today" but flagged as unsafe for any future suspend-shaped
  synthesized-overload feature (including `COROUTINES-02`'s own reverse-direction bridge).

### Generics & Bounds

- [ ] **BOUNDS-01**: Multiple upper-bound type parameters (`where T : A, T : B` / `<T : A & B>`), all-interface
  bounds, round-trip correctly through a real JVM execution — not just typecheck — resolving the
  Kotlin↔Scala `erasedGlb` commutativity divergence plus Kettle's own `JvmErasure` erasing a bounded
  type-param to `Object` in forwarders.
- [ ] **BOUNDS-02**: F-bounded type parameters (`class Sorter<T : Comparable<T>>`, `fun <T : Comparable<T>>
  f()`) work correctly end-to-end, both class-level (a genuine dotc `[E046]` cyclic-reference error needing
  a `TYPEREFsymbol`+prefix writer this pickler doesn't have) and method-level (the same erasure residual as
  BOUNDS-01) — the method-level half is confirmed table-stakes, triggered by kotlin-stdlib's own `fun <T :
  Comparable<T>> Iterable<T>.sorted(): List<T>`.

### Value-Class & Numeric Semantics

- [ ] **VALCLASS-03**: A value class in generic/nullable/`Any` position, with a non-primitive underlying
  type, or nested inside another value class, is supported rather than refused with a located diagnostic.
- [ ] **VALCLASS-04**: A value class implementing an interface (e.g. `Comparable<T>`, matching real
  `kotlin.time.Duration`) works correctly end-to-end on a real JVM.
- [ ] **VALCLASS-05**: `kotlin.Result` is supported as a value-class parameter/return position, including
  its interaction with v1.7's suspend-facade ABI (`Continuation[T]`/`Future.fromSuspend`).
- [ ] **VALCLASS-06**: A value class in a generic position (`List<UserId>`) and a class extending a generic
  interface with a concrete type argument (`class X : Interface<Concrete>`, the `APPLIEDtpt`/162 shape)
  work correctly, matching the already-shipped IR-plugin-path mechanism on whichever generation path is
  exercised.
- [ ] **UNSIGNED-01**: Unsigned arithmetic (`+`, `-`, comparison) on `UInt`/`ULong`/`UByte`/`UShort` is
  semantically correct (not just raw pass-through) — including boundary-value cases where an operand's
  signed representation is negative but its unsigned value is not.

### Mapper & Consumer-Path Residuals

- [ ] **DEFARG-04**: Default argument values on abstract members (interface/abstract-class methods) are
  supported, extending v1.1's concrete-member-only default-argument mechanism.
- [ ] **EXTRACT-07**: `PermittedSubclasses` captured by the consumer-side extractor (from `.class` bytecode
  via ASM, EXTRACT-02) is actually consumed — sealed-hierarchy exhaustiveness checking holds for a real
  JVM-17+-targeted Kotlin library on the consumer path, not just captured-and-discarded.
- [ ] **FIDELITY-15**: A nested plain (non-`data`) class's `val` property accessor name matches kotlinc's
  real compiled getter convention (`getName()`), not Kettle's own divergent naming choice.
- [ ] **INNER-02**: An inner class of a generic outer class is constructible from Scala on the consumer
  path, matching the already-shipped IR-plugin-path mechanism (INNER-01).

### Tooling Ergonomics

- [ ] **METALS-01**: [ground-truth spike first] Determine via a real BSP-export probe whether a classpath
  override propagates to sbt's and Mill's own independently-computed BSP export paths, making Kettle-derived
  runtime-backing symbols navigable in Metals — record a written verdict (GO/NO-GO per delivery layer,
  matching this project's own TSPIKE precedent), implement only if GO.
- [ ] **DOCTOR-01**: A uniform `kettle doctor`/`--dry-run` diagnostic subcommand works across all delivery
  layers (Gradle, sbt, Mill), listing which dependencies would be substituted with derived jars and why.
- [ ] **DELIVER-02**: [measurement] A dependency-version bump invalidates exactly the right build targets
  under Zinc's own per-file incremental-compilation granularity (sbt), not just the already-proven
  transform-cache granularity — a real, measured proof, not assumed to follow from the transform-cache
  result.
- [ ] **SCALACLI-02**: [re-check only] Confirm via a fresh, dated check whether scala-cli has gained any
  post-resolution extension point since v1.3's TSPIKE research found none — if still none, this stays
  explicitly out of scope (no forced implementation); if a new extension point exists, escalate to the user
  for a scope decision before building anything.

### Coroutines Support (COROUTINES-01, the milestone's largest item — built last, in its own sub-sequence)

- [ ] **COROUTINES-02**: A new, standalone `kettle-coroutines-runtime` module exists, exposing real
  `kotlinx-coroutines-core` types (`Job`, `CoroutineScope`, `Deferred<T>`, `Dispatchers`) to Scala 3 code —
  without any change to `kettle-runtime`'s existing `checkRuntimePurity` guard (which scans only
  `kettle-runtime`'s own classpaths, not a downstream consumer's).
- [ ] **COROUTINES-03**: Scala code can call `launch`/`async`, passing a Scala-constructed value for the
  `suspend CoroutineScope.() -> T`-typed parameter, executed correctly on a real JVM — the reverse bridge
  direction from v1.7's own suspend-fn mapping (Scala constructing a value Kotlin's CPS machinery calls
  into, not Scala calling a derived Kotlin suspend fun).
- [ ] **COROUTINES-04**: Scala code can collect a real Kotlin `Flow<T>` by implementing `FlowCollector<T>`
  correctly, including at least one non-`reified`-generic `Flow` operator exercised end-to-end (verified
  distinct from any `reified`-generic operator, which cannot be called from outside Kotlin source at all).
- [ ] **COROUTINES-05**: Structured concurrency and cancellation propagate correctly end-to-end — a real,
  JVM-executed parent-cancels-child proof (not just typechecked), including correct `CancellationException`
  propagation (not silently swallowed by a generic error path).
- [ ] **COROUTINES-06**: A real, honestly-labeled milestone-acceptance proof for coroutines support — a real,
  unmodified, coroutines-using Kotlin library if one is identified as suitable during phase research, else a
  purpose-built, honestly-labeled fixture (matching v1.7's own SUSPEND-08 precedent when no suitable real
  library exists) — compiled, derived, and executed on a real JVM, both Scala 3 matrix legs.

## Ground-Truth Spikes (feed the above, not independently ticked)

- **COROUTINES-01**: Ground-truth spike — the real compiled ABI shape for a suspend-function-TYPE parameter
  (`launch`/`async`/`Flow` builders' `block: suspend CoroutineScope.() -> T` parameter), verified via real
  `javap`/decompilation against real compiled call sites, BEFORE any of COROUTINES-02..06 is implemented —
  this is the single most load-bearing, currently-unverified claim for the entire coroutines sub-sequence
  (flagged LOW-MEDIUM confidence by research). Also measures whether `kotlinx-coroutines-core-jvm` (vs. the
  unclassified/Multiplatform `-core` artifact) resolves consistently across Gradle/sbt/Mill.
- A shared erasure ground-truth spike (real kotlinc `javap` output for a genuine multi-interface-bound
  fixture) feeds both BOUNDS-01 and BOUNDS-02's method-level half — one spike, not two.

## Out of Scope

Carried forward from prior milestones' own "Out of Scope" sections (PROJECT.md) — reasoning unchanged,
re-confirmed still valid for v2.0:

| Feature | Reason |
|---------|--------|
| Scala 2 → TASTY generation | Still deferred pending further Kotlin-path coverage; sequencing choice, not a rejection |
| `.klib` (Kotlin/Native/Multiplatform container format) | A genuinely separate binary format; stretch goal for a later milestone |
| A consumer-side Scala 3 compiler plugin reading `@Metadata` directly | Closed architectural door — a dotc `PluginPhase` runs after the frontend has already fixed the classpath, physically cannot inject TASTY at that point |
| Kotlin Multiplatform constructs (`expect`/`actual`) | Project is explicitly JVM-only |
| Compiler contracts (`contracts { ... }`) | Narrower than originally scoped; still deferred (FUTURE-08) |
| `@DslMarker` scope isolation, callable/property references (`::foo`) | Still deferred (FUTURE-09/10) |
| Reified generics (`inline fun <reified T>`) | Re-typechecked at call sites, no direct TASTY analog; still deferred (FUTURE-01) |
| `Raise` DSL's own context-receiver-shaped surface | CTXREC-01 delivered the underlying mechanism; the DSL usage itself remains unaddressed (FUTURE-02) |
| Platform-specific `kotlinx-coroutines` dispatcher extensions (`Dispatchers.Main` from `-android`/`-javafx`/`-swing`) | Out of scope per Kettle's own JVM-only platform constraint — `COROUTINES-01..06` cover only `kotlinx-coroutines-core` |
| Hand-reimplementing `Job`/`CoroutineScope`/cancellation semantics as new Scala classes | The explicit anti-pattern this milestone's own research flagged — real types must be derived/exposed, never reimplemented |
| cats-effect/ZIO/Ox as the coroutines mapping target | Wrong semantic model — none share `kotlinx-coroutines`' actual `Job`-tree/cancellation contract; would mean re-deriving that behavior by hand |

## Traceability

Which phases cover which requirements. Filled during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| RUNTIME-01 | TBD | Pending |
| ERASURE-01 | TBD | Pending |
| BOUNDS-01 | TBD | Pending |
| BOUNDS-02 | TBD | Pending |
| VALCLASS-03 | TBD | Pending |
| VALCLASS-04 | TBD | Pending |
| VALCLASS-05 | TBD | Pending |
| VALCLASS-06 | TBD | Pending |
| UNSIGNED-01 | TBD | Pending |
| DEFARG-04 | TBD | Pending |
| EXTRACT-07 | TBD | Pending |
| FIDELITY-15 | TBD | Pending |
| INNER-02 | TBD | Pending |
| METALS-01 | TBD | Pending |
| DOCTOR-01 | TBD | Pending |
| DELIVER-02 | TBD | Pending |
| SCALACLI-02 | TBD | Pending |
| COROUTINES-02 | TBD | Pending |
| COROUTINES-03 | TBD | Pending |
| COROUTINES-04 | TBD | Pending |
| COROUTINES-05 | TBD | Pending |
| COROUTINES-06 | TBD | Pending |

**Coverage:**
- v1 requirements: 22 total
- Mapped to phases: 0
- Unmapped: 22 ⚠️ (roadmap creation next)

---
*Requirements defined: 2026-09-27*
*Last updated: 2026-09-27 after initial definition — 22 v1 requirements across 6 themes (tech-debt paydown,
generics/bounds, value-class/numeric semantics, mapper/consumer-path residuals, tooling ergonomics,
coroutines support), full "Deferred to v2" backlog confirmed in scope including COROUTINES-01.*
