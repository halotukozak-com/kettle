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

- [x] **RUNTIME-01**: `kettle-runtime`'s `Future.fromSuspend[T]` correctly unboxes Kotlin's real `Unit`
  singleton on the "did not suspend" fast path, instead of resuming with `kotlin.Unit.INSTANCE`
  (`toString() == "kotlin.Unit"`) where Scala's `()` is expected — closes the gap disclosed identically in
  Phases 53/54/55's own gate evidence. — Validated 2026-09-28 via `56-GATE-EVIDENCE.md` (SC1 + SC3 PASS: fast
  and resumed paths hold scala.runtime.BoxedUnit.UNIT by reference identity; the real derived-facade Unit
  test now returns `true:()` on both legs)
- [x] **ERASURE-01**: `JvmErasure.overloadKey` (kettle-mapper) accounts for `Scala3DefDef.trailingUsingParam`
  so a suspend function and a same-own-params non-suspend twin never produce an identical key — closes the
  latent trap Phase 54 confirmed harmless "today" but flagged as unsafe for any future suspend-shaped
  synthesized-overload feature (including `COROUTINES-02`'s own reverse-direction bridge). — Validated
  2026-09-28 via `56-GATE-EVIDENCE.md` (SC2 + SC3 PASS: overloadKey appends the trailing Continuation; the
  pinned tally pair now gets distinct keys)

### Generics & Bounds

- [x] **BOUNDS-01** (one residual disclosed, see below): Multiple upper-bound type parameters (`where T : A, T : B` / `<T : A & B>`), all-interface
  bounds, round-trip correctly through a real JVM execution — not just typecheck — resolving the
  Kotlin↔Scala `erasedGlb` commutativity divergence plus Kettle's own `JvmErasure` erasing a bounded
  type-param to `Object` in forwarders. — Validated 2026-09-28 via `59-GATE-EVIDENCE.md` (real-JVM dispatch
  of a Kotlin-built all-interface intersection value, aligned-order and mixed-bound direct calls; both
  erasure tables pinned to kotlinc javap; residual: a Scala-side call or construction whose interface order
  differs from dotc's lexicographic erasedGlb choice still fails to link, a structural dotc/kotlinc
  divergence disclosed there as a named residual)
- [ ] **BOUNDS-02** (Class-level half closed, see below): F-bounded type parameters (`class Sorter<T :
  Comparable<T>>`, `fun <T : Comparable<T>> f()`) work correctly end-to-end, both class-level (a genuine
  dotc `[E046]` cyclic-reference error needing a `TYPEREFsymbol`+prefix writer this pickler doesn't have)
  and method-level (the same erasure residual as BOUNDS-01) — the method-level half is confirmed
  table-stakes, triggered by kotlin-stdlib's own `fun <T : Comparable<T>> Iterable<T>.sorted(): List<T>`. —
  Class-level half closed 2026-09-29 via `60-GATE-EVIDENCE.md`: a `TYPEREFsymbol`+prefix writer on the
  existing Picked/Patch machinery closes
  dotc's `[E046]` cyclic-reference crash for both the argument-position (`Sorter`) and CRTP head-position
  (`Builder`) self-reference shapes, proven end-to-end through the real compiler-plugin path on both Scala
  legs with zero golden-byte movement; residual: class-level bounds that are one of several bounds or that
  name a sibling type parameter stay refused (no measured TASTY form). Still Pending: the method-level
  half's own stdlib direct-reach decision (real stdlib `sorted`/`maxOf`/`minOf` bytecode executes correctly
  through Kettle's F-bounded wrapper path, measured 2026-09-28 in `59-GATE-EVIDENCE.md`, but kotlin-stdlib's
  own top-level symbols remain structurally unreachable from Scala — an open user decision, not yet made,
  see `STATE.md` Blockers)

### Value-Class & Numeric Semantics

- [x] **VALCLASS-03**: A value class in generic/nullable/`Any` position, with a non-primitive underlying
  type, or nested inside another value class, is supported rather than refused with a located diagnostic.
  — Validated 2026-09-29 via `62-GATE-EVIDENCE.md` (real class derivation, real JVM execution both legs,
  zero golden movement; residual: a value class declaring its own type parameters, and a nested chain
  with an interface-implementing intermediate, both stay refused)
- [x] **VALCLASS-04**: A value class implementing an interface (e.g. `Comparable<T>`, matching real
  `kotlin.time.Duration`) works correctly end-to-end on a real JVM. — Validated 2026-09-29 via
  `62-GATE-EVIDENCE.md` (SC1 PASS: real stdlib `Duration.compareTo` dispatch and a Kettle-derived
  interface-implementing value class both execute correctly on a real JVM, both legs; static-only-member
  bridging — Duration's own arithmetic operators — is a SEPARATE, newly-added `VALCLASS-07`, not implied
  by this requirement's own wording)
- [x] **VALCLASS-05**: `kotlin.Result` is supported as a value-class parameter/return position, including
  its interaction with v1.7's suspend-facade ABI (`Continuation[T]`/`Future.fromSuspend`). — Validated
  2026-10-01 via `62.2-GATE-EVIDENCE.md` (direct-position box/unbox bridging for an ordinary function and a
  suspend function's own synchronous fast path; the real async resumeWith path was already correct with
  zero kettle-runtime change, per this phase's own research measurement; real JVM execution both legs, zero
  golden-byte movement)
- [x] **VALCLASS-07**: A value class's own ordinary (non-interface-override) member function with no real
  instance-dispatchable twin (e.g. `kotlin.time.Duration`'s own arithmetic operators) is callable from
  Scala via a new, patched bridge method, matching `OPERATOR_ALIAS`/`DEFAULT_FORWARD`'s own existing
  bridge-patching shape. [Scope widened 2026-09-30 by user decision to also cover a value-class member
  with a real but name-mangled instance form, e.g. `Duration.compareTo`.] — Validated 2026-09-30 via
  `62.1-GATE-EVIDENCE.md` (a new root-direct VALUE_CLASS_MEMBER_BRIDGE runtime backing patches an instance
  bridge onto the value class that INVOKEVIRTUALs kotlinc's real mangled instance form when one exists,
  otherwise GETFIELDs the underlying value and INVOKESTATICs the real static twin; real stdlib Duration
  plus/minus/times/div/unaryMinus and raw-argument compareTo execute on a real JVM both legs; residual
  shapes stay refused with a located diagnostic)
- [x] **VALCLASS-06**: A value class in a generic position (`List<UserId>`) and a class extending a generic
  interface with a concrete type argument (`class X : Interface<Concrete>`, the `APPLIEDtpt`/162 shape)
  work correctly, matching the already-shipped IR-plugin-path mechanism on whichever generation path is
  exercised. — Validated 2026-09-29 via `61-GATE-EVIDENCE.md` (SC2/SC3 PASS: `class X : Interface<Concrete>`
  proven on both generation paths, real scalac post-A1FIX, both legs; `List<UserId>`'s own "work correctly"
  half satisfied as refusal-consistency, freshly re-verified not assumed — representability itself is
  `VALCLASS-03`'s own, separate scope, owned by Phase 62, not this requirement — `VALCLASS-03` since
  Validated 2026-09-29 via `62-GATE-EVIDENCE.md`, see above, not still-Pending as this bullet originally
  read at Phase 61's own closing time)
  [clarified 2026-09-29: `List<UserId>`'s "matching the already-shipped IR-plugin-path mechanism" wording
  does not describe a shipped representability mechanism on either path — no such mechanism exists for this
  shape on either front end; both paths simply refuse it consistently, which is what this bullet's own
  "work correctly" is read to require here]
- [x] **VALCLASS-08**: A class implementing a generic interface with a primitive type argument that
  overrides a bare supertype type parameter (`class AppliedIntRepo : GRepo<Int>`) boxes correctly at the
  override's RETURN position, matching real kotlinc's own specialized-override/synthetic-bridge split
  (the "A10" generic-bridge boxing defect, previously undisclosed as its own requirement, folded silently
  into VALCLASS-06's text). — FIXED 2026-09-29 via `61-GATE-EVIDENCE.md` (full, not same-module-only,
  cross-jar override detection on both front-ends; RETURN-position-only trigger reusing the existing
  `NULLABLE_PRIMITIVE_BOXES` table; real JVM execution both legs, including the parameter-position and
  nullable-interaction sub-shapes and a two-level identity-passthrough interface hierarchy; a deeper,
  type-reshaping interface chain remains unmeasured, see `61-GATE-EVIDENCE.md`'s own Structurally open
  #3). Minted as `VALCLASS-08`, not `VALCLASS-07` — `VALCLASS-07` was already claimed mid-phase by a
  concurrent Phase 62-04 commit (`b8c91389`) for an unrelated value-class-member-bridging concern.
- [x] **UNSIGNED-01**: Unsigned arithmetic (`+`, `-`, comparison) on `UInt`/`ULong`/`UByte`/`UShort` is
  semantically correct (not just raw pass-through) — including boundary-value cases where an operand's
  signed representation is negative but its unsigned value is not. — Validated 2026-09-30 via
  `63-GATE-EVIDENCE.md` (SC1+SC2+SC3 PASS: real kotlinc-compiled, javap-verified forwarder dispatches
  comparison/division/remainder to Kotlin's real Integer/Long.compareUnsigned/divideUnsigned/
  remainderUnsigned for all four unsigned types at the sign-bit/high-bit boundary; a Scala consumer's own
  direct-position comparison of two separately-erased UInt values is a permanent, disclosed,
  out-of-requirement-scope residual, not silently fixed or dropped — see 63-GATE-EVIDENCE.md's Shape 2a
  disclosure)

### Mapper & Consumer-Path Residuals

- [x] **DEFARG-04**: Default argument values on abstract members (interface/abstract-class methods) are
  supported, extending v1.1's concrete-member-only default-argument mechanism. — Validated 2026-09-28 via
  `58-GATE-EVIDENCE.md` (SC1 PASS: real JVM at jvmTarget 1.8 and 21, javap-verified interface-flagged
  INVOKESTATIC forwarder, both Scala legs)
- [x] **EXTRACT-07**: `PermittedSubclasses` captured by the consumer-side extractor (from `.class` bytecode
  via ASM, EXTRACT-02) is actually consumed — sealed-hierarchy exhaustiveness checking holds for a real
  JVM-17+-targeted Kotlin library on the consumer path, not just captured-and-discarded. — Validated
  2026-09-28 via `58-GATE-EVIDENCE.md` (SC2 PASS: real http4k-core JVM-21 bytecode measurement, zero
  disagreements, explicit tested precedence rule against ASM-patched fixtures)
- [x] **FIDELITY-15**: A nested plain (non-`data`) class's `val` property accessor name matches kotlinc's
  real compiled getter convention (`getName()`), not Kettle's own divergent naming choice. — Validated
  2026-09-28 via `58-GATE-EVIDENCE.md` (SC3 PASS: real JVM execution on both front-end paths, javap-verified
  getDoubled() INVOKEVIRTUAL passthrough)
- [x] **INNER-02**: An inner class of a generic outer class is constructible from Scala on the consumer
  path, matching the already-shipped IR-plugin-path mechanism (INNER-01). — Validated 2026-09-29 via
  `61-GATE-EVIDENCE.md` (SC1/SC3 PASS: promoted-type-parameter mapper rewrite, real JVM execution both
  front-ends both legs, zero unchecked cast, zero golden-byte movement; residual: real kotlinc ACCEPTS an
  inner class's own type parameter shadowing its outer's name, so a real rename/substitution pass was
  built rather than a defensive refuse, per 61-02's own ground truth)

### Tooling Ergonomics

- [x] **METALS-01**: [ground-truth spike first] Determine via a real BSP-export probe whether a classpath
  override propagates to sbt's and Mill's own independently-computed BSP export paths, making Kettle-derived
  runtime-backing symbols navigable in Metals — record a written verdict (GO/NO-GO per delivery layer,
  matching this project's own TSPIKE precedent), implement only if GO. — Validated 2026-09-28 via
  `57-VERDICT.md` (sbt native BSP GO, sbt Bloop GO, Mill BSP NO-GO)
- [x] **DOCTOR-01**: A uniform `kettle doctor`/`--dry-run` diagnostic subcommand works across all delivery
  layers (Gradle, sbt, Mill), listing which dependencies would be substituted with derived jars and why. —
  Validated 2026-09-28 via `58-GATE-EVIDENCE.md` (SC4 PASS: real three-tool subprocess proof,
  DOCTOR-SHAPE-IDENTICAL: yes, Gradle's cache=TOOL_MANAGED disclosed as a same-shape design difference)
- [x] **DELIVER-02**: [measurement] A dependency-version bump invalidates exactly the right build targets
  under Zinc's own per-file incremental-compilation granularity (sbt), not just the already-proven
  transform-cache granularity — a real, measured proof, not assumed to follow from the transform-cache
  result. — Validated 2026-09-28 via `57-VERDICT.md` (ZINC-VERDICT: GO, Kettle leg recompile set
  byte-identical to a no-Kettle control leg)
- [x] **SCALACLI-02**: [re-check only] Confirm via a fresh, dated check whether scala-cli has gained any
  post-resolution extension point since v1.3's TSPIKE research found none — if still none, this stays
  explicitly out of scope (no forced implementation); if a new extension point exists, escalate to the user
  for a scope decision before building anything. — Validated 2026-09-28 via `57-VERDICT.md` (NO-GO, stays
  out of scope, checked 2026-09-28)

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
- [x] **COROUTINES-05**: Structured concurrency and cancellation propagate correctly end-to-end — a real,
  JVM-executed parent-cancels-child proof (not just typechecked), including correct `CancellationException`
  propagation (not silently swallowed by a generic error path). — Validated 2026-10-01 via
  `68-GATE-EVIDENCE.md` (SC1+SC2+SC3 all PASS, both-legs blanket gate itself a clean PASS, first attempt, no
  retry needed: cancelling a `Job` through the project's own `launch()` wrapper stops a real running child
  fast, real JVM; the real `kotlinx.coroutines.JobCancellationException` is delivered distinctly from an
  ordinary failure through both the forward bridge (`Future.fromSuspend`/`recover`/`transform`) and the
  reverse bridge (`suspendThen`), with zero production code change anywhere (no bug existed);
  `withContext(Dispatchers.Default)` resumes on a real, different, named thread, composing only the existing
  Phases 65-66 bridge with zero new mechanism).
- [x] **COROUTINES-06**: A real, honestly-labeled milestone-acceptance proof for coroutines support — a real,
  unmodified, coroutines-using Kotlin library if one is identified as suitable during phase research, else a
  purpose-built, honestly-labeled fixture (matching v1.7's own SUSPEND-08 precedent when no suitable real
  library exists) — compiled, derived, and executed on a real JVM, both Scala 3 matrix legs. — Validated
  2026-10-01 via `69-GATE-EVIDENCE.md` (SC1-SC3 all PASS under this phase's own narrow verdict rule: a
  purpose-built, honestly-labeled acceptance fixture composing `launch`/async, a Scala-constructed `Flow`
  (via `FlowKt.flow` + the existing, unmodified Phase 67 `FlowOperatorBlock`), and real cancellation in ONE
  coherent scenario executes correctly on both Scala legs, real JVM; cancelling a real parent `Job`
  mid-collection stops the child far short of completion with `childJob.isCancelled` confirmed true; zero
  production code change anywhere — every mechanism composed from Phases 65-68's existing bridge; the
  blanket gate's own overall exit was FAIL/CANCELLED, attributable entirely to the identical Maven Central
  429 condition (`kotlin-stdlib:2.3.21`, confined to `:kettle-gradle-plugin:test`'s nested sub-builds) every
  other v2.0 closing plan this session has independently hit, zero relation to any Phase 69 commit; all nine
  SC-critical `kettle-coroutines-runtime` test classes confirmed green, zero failures/skips, both legs, from
  real JUnit XML)

## Ground-Truth Spikes (feed the above, not independently ticked)

- **COROUTINES-01**: Ground-truth spike — the real compiled ABI shape for a suspend-function-TYPE parameter
  (`launch`/`async`/`Flow` builders' `block: suspend CoroutineScope.() -> T` parameter), verified via real
  `javap`/decompilation against real compiled call sites, BEFORE any of COROUTINES-02..06 is implemented —
  this is the single most load-bearing, currently-unverified claim for the entire coroutines sub-sequence
  (flagged LOW-MEDIUM confidence by research). Also measures whether `kotlinx-coroutines-core-jvm` (vs. the
  unclassified/Multiplatform `-core` artifact) resolves consistently across Gradle/sbt/Mill. Mapped to
  Phase 64. Recorded 2026-09-29 (out of numeric order — Phase 62 still in progress, Phase 63 not started;
  authorized by 64-CONTEXT.md's disjoint-file-region reasoning): all four required measurements
  (suspend-lambda ABI shape, cross-build-tool artifact resolution, Job-cancellation round-trip,
  GO/NO-GO verdict) confirmed via
  `.planning/phases/64-coroutines-ground-truth-spike/64-GATE-EVIDENCE.md` (measurements themselves
  committed `a3121122`). GO verdict: thin facade over the real Job tree, for Phases 65-69.
- A shared erasure ground-truth spike (real kotlinc `javap` output for a genuine multi-interface-bound
  fixture) feeds both BOUNDS-01 and BOUNDS-02's method-level half — one spike, not two. Mapped to Phase 57.
  Recorded 2026-09-28:
  `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-kotlinc-javap-bounds-erasure.txt`.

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
| RUNTIME-01 | Phase 56 | Validated |
| ERASURE-01 | Phase 56 | Validated |
| BOUNDS-01 | Phase 59 | Validated |
| BOUNDS-02 | Phase 60 | Pending |
| VALCLASS-03 | Phase 62 | Validated |
| VALCLASS-04 | Phase 62 | Validated |
| VALCLASS-05 | Phase 62.2 | Validated |
| VALCLASS-06 | Phase 61 | Validated |
| VALCLASS-07 | Phase 62.1 | Validated |
| VALCLASS-08 | Phase 61 | Validated |
| UNSIGNED-01 | Phase 63 | Validated |
| DEFARG-04 | Phase 58 | Validated |
| EXTRACT-07 | Phase 58 | Validated |
| FIDELITY-15 | Phase 58 | Validated |
| INNER-02 | Phase 61 | Validated |
| METALS-01 | Phase 57 | Validated |
| DOCTOR-01 | Phase 58 | Validated |
| DELIVER-02 | Phase 57 | Validated |
| SCALACLI-02 | Phase 57 | Validated |
| COROUTINES-02 | Phase 65 | Pending |
| COROUTINES-03 | Phase 66 | Pending |
| COROUTINES-04 | Phase 67 | Pending |
| COROUTINES-05 | Phase 68 | Validated |
| COROUTINES-06 | Phase 69 | Validated |

**Coverage:**
- v1 requirements: 22 originally defined + 2 minted mid-milestone (`VALCLASS-08`, Phase 61's own closing
  plan, the A10 generic-bridge override-boxing fix — previously undisclosed as its own requirement,
  folded silently into VALCLASS-06's text; `VALCLASS-07`, Phase 62's own closing plan, formalizing the
  already-shipped `VALUE_CLASS_MEMBER_BRIDGE` diagnostic's own concern — static-only-member bridging —
  as a tracked requirement, owned by newly-inserted Phase 62.1) = 24 total
- Mapped to phases: 24
- Unmapped: 0 — zero orphaned requirements
- Validated: 20 (RUNTIME-01, ERASURE-01, METALS-01, DELIVER-02, SCALACLI-02, DEFARG-04, EXTRACT-07,
  FIDELITY-15, DOCTOR-01, BOUNDS-01, VALCLASS-06, INNER-02, VALCLASS-08, VALCLASS-03, VALCLASS-04,
  UNSIGNED-01, VALCLASS-07, VALCLASS-05, COROUTINES-05, COROUTINES-06)
- Pending: 4 (BOUNDS-02's method-level stdlib direct-reach decision, COROUTINES-02, COROUTINES-03,
  COROUTINES-04 — the last three ENGINEERING COMPLETE, each blocked only on its own still-open blanket-gate
  re-run, environmental Maven Central 429, not resolved by Phase 69's own close)

Ground-truth spikes (not independently ticked, feed the requirements above): the shared BOUNDS erasure
spike → Phase 57 (feeds Phases 59-60); the COROUTINES-01 ABI/purity/Job-cancellation spike → Phase 64
(feeds Phases 65-66) — Recorded 2026-09-29, GO verdict, see `64-GATE-EVIDENCE.md`.

Phase sequencing rationale (full detail in `ROADMAP.md`'s closing narrative): tech-debt paydown (56) first
since COROUTINES-02..06 build on that exact surface; ground-truth spikes (57) and contained fixes (58) next,
parallel-safe with each other; the shared `kettle-mapper`/`JvmErasure`/`Scala3TreePickler` cluster split
across three sequential phases (59, 60, 61) to preserve golden-byte-movement attribution; the value-class/
unsigned cluster next (62, 63); `COROUTINES-01`'s own six-step sub-sequence last (64-69), specifically after
every generics/erasure item above closes.

---
*Requirements defined: 2026-09-27*
*Last updated: 2026-10-01 after Phase 69 closed — COROUTINES-06 Validated via `69-GATE-EVIDENCE.md` (SC1-SC3
all PASS under this phase's own narrow verdict rule: a purpose-built, honestly-labeled acceptance fixture
composing `launch`/async, a Scala-constructed `Flow` (via `FlowKt.flow` + the existing, unmodified Phase 67
`FlowOperatorBlock`), and real cancellation in ONE coherent scenario executes correctly on both Scala legs,
real JVM; this also closes `68-GATE-EVIDENCE.md`'s own disclosed residual — Scala-authored `FlowCollector.emit`
cancellation mid-suspension; zero production code change anywhere — every mechanism composed from Phases
65-68's existing bridge; the blanket gate's own overall exit was FAIL/CANCELLED, attributable entirely to the
identical Maven Central 429 condition (`kotlin-stdlib:2.3.21`, confined to `:kettle-gradle-plugin:test`'s
nested sub-builds) every other v2.0 closing plan this session has independently hit, zero relation to any
Phase 69 commit). This closes Phase 69 at the PHASE level only — it is the last phase in the v2.0 ROADMAP's
own numbered sequence, but does NOT constitute "the whole v2.0 milestone is complete": Phase 65/66/67
(`COROUTINES-02/03/04`) remain, freshly re-checked at this close, ENGINEERING COMPLETE / gate-PENDING
(environmental: the same Maven Central 429 condition), named here explicitly rather than silently assumed
resolved. The milestone-level audit/complete/cleanup lifecycle is a separate, later step not performed by
this plan.*
*Previously: 2026-10-01 after Phase 68 closed — COROUTINES-05 Validated via `68-GATE-EVIDENCE.md`
(SC1+SC2+SC3 all PASS, both-legs blanket gate itself a clean PASS on the first attempt — no retry needed,
unlike every other v2.0 closing plan this session: cancelling a `Job` through the project's own `launch()`
wrapper stops a real running child fast, real JVM; the real `kotlinx.coroutines.JobCancellationException` is
delivered distinctly from an ordinary failure through both the forward bridge (`Future.fromSuspend`/
`recover`/`transform`) and the reverse bridge (`suspendThen`), zero production code change anywhere — no bug
existed; `withContext(Dispatchers.Default)` resumes on a real, different, named thread, composing only the
existing Phases 65-66 bridge with zero new mechanism). A disclosed, clearly-labeled non-bug (a generic
`NonFatal` recover absorbing a real cancellation) is an inherent `scala.concurrent.Future` fact, not counted
against the verdict. Two structurally-open residuals disclosed, not independently measured this phase:
whether a Scala-authored `FlowCollector.emit` body cancelled mid-suspension behaves identically (out of this
phase's own literal ROADMAP scope), and whether pre-first-suspension-point cancellation is handled by
`Future.fromSuspend`'s own top-level `Try(call)` (very likely safe, not independently measured). Phase
65/66/67's own closing gates remain separately open (`COROUTINES-02/03/04` still Pending, named explicitly,
not silently assumed resolved) — Phase 68 depended only on Phase 67's own engineering, not its bookkeeping
tick. Phase 69 (Coroutines Milestone Acceptance) is next.*
*Previously: 2026-10-01 after Phase 62.2 closed — VALCLASS-05 Validated via `62.2-GATE-EVIDENCE.md`
(SC1+SC2+SC3+SC4 all PASS from targeted, real-JVM, both-legs test evidence: real kotlinc → Kettle → scalac
→ JVM round trip for both an ordinary function and a suspend function's own facade forwarder, both CPS
paths — `Result.success(...)` boxes correctly, `Result.failure(...)` surfaces as a normal, successfully-
resumed boxed `Result` value rather than a failed `Future`, a genuine coroutine crash (constructed via
`resumeWithException`, never `resume(Result.failure(e))`) still fails the `Future`; zero golden-byte
movement on every existing suspend-facade/value-class fixture, both legs; overall blanket-gate exit code
FAIL attributable entirely to the identical environmental Maven-Central rate-limiting condition Phase 63's
own gate and Phase 62.1's own gate independently classified earlier in this same session, zero relation to
any Phase 62.2 commit). This phase's real engineering surface differed from `62.2-CONTEXT.md`'s
carried-forward framing in BOTH directions, measured before any runtime code was written: SMALLER in
`kettle-runtime` (the already-shipped async `resumeWith` path was already correct — zero new `Continuation`
subtype, `FutureContinuation.scala`/`Continuation.scala` byte-for-byte unchanged across the whole phase);
LARGER in `kettle-mapper`/`kettle-tasty-emitter` (all three refuse gates relaxed in lockstep, a new
`DIRECT_BOX_BRIDGE` box/unbox bridge mechanism built from scratch, reused inside the suspend forwarder's own
synchronous fast path). Phase 62.1/62.2/63 are now ALL closed. Phase 68 (Structured Concurrency &
Cancellation) is the genuinely next plannable phase per `ROADMAP.md`'s own current checklist.*
*Previously: 2026-09-30 after Phase 62.1 closed — VALCLASS-07 Validated via `62.1-GATE-EVIDENCE.md`
(SC1+SC2+SC3+SC4 all PASS from targeted, real-JVM, both-legs test evidence: real stdlib `Duration`
arithmetic — `plus`/`minus`/`times`/`div`/`unaryMinus` — executes correctly via a new patched instance
bridge, shape 1, `hasDispatchableTwin == false`; the requirement's own wording is widened at this tick to
also cover shape 2 — a value-class member with a real but name-mangled instance form, e.g.
`Duration.compareTo` — proven via a RED/GREEN real-JVM pair, `NoSuchMethodError` against the original class,
correct comparison through the patched one; the new bridge composes cleanly with Phase 62's own
companion-`apply` construction on the same class pair; zero golden-byte movement on every pre-existing
value-class fixture, both legs; overall blanket-gate exit code FAIL attributable entirely to the identical
environmental Maven-Central rate-limiting condition Phase 63's own gate independently classified
~30 minutes earlier in this same session, zero relation to any Phase 62.1 commit). Two still-open, disclosed
pre-existing findings carried forward as tracked follow-up, not silently fixed: a whole-stdlib derivation
crash on any top-level `unary_-` extension operator, and `MetadataClassExtractor.hasRealDispatchableTwin`
matching by name only (see `62.1-GATE-EVIDENCE.md`'s own New findings).*
*Previously: 2026-09-30 after Phase 63 closed — UNSIGNED-01 Validated via `63-GATE-EVIDENCE.md` (SC1+SC2+
SC3 PASS from targeted, real-JVM, both-legs test evidence: forwarder-mediated boundary-value comparison,
division, and remainder all correct for UInt/ULong/UByte/UShort; `+`/`-` regression-only check also PASS;
overall blanket-gate exit code FAIL attributable entirely to a live, independently-confirmed,
pre-existing/environmental Maven-Central/Gradle-Plugin-Portal rate-limiting outage confined to
`kettle-gradle-plugin:test`, zero relation to any Phase 63 commit). Shape-2a (direct-position native
comparison of two separately-erased UInt values) disclosed as a permanent, structural, by-design residual,
not required by this requirement's own wording and not silently fixed; shape-2b (nullable-position
`.compareTo` dispatch) disclosed as an already-working bonus capability riding Phase 62's own
class-derivation mechanism, zero new engineering. Zero production code added — this phase was genuinely
test-only. Phase 62.1 or Phase 62.2 is next (both closing plans pending, no hard ordering dependency between
them).*
*Previously: 2026-09-29 after Phase 62 closed — VALCLASS-03 Validated (generic/nullable/`Any`/nested
value-class representability, real class derivation, real JVM execution both legs, zero golden movement)
and VALCLASS-04 Validated (real `kotlin.time.Duration`/Kettle-derived interface dispatch, real JVM both
legs; static-only-member bridging named as the separate `VALCLASS-07`, not implied by this requirement's
own wording) via `62-GATE-EVIDENCE.md`. VALCLASS-05 (`kotlin.Result`) stays `[ ]`/Pending, re-scoped and
re-pointed to newly-inserted Phase 62.2 per this phase's own explicit sizing decision (SC3 measured
`DEFERRED`, not `PASS`/`FAIL`). A NEW requirement `VALCLASS-07` (static-only-member bridging, e.g.
Duration's own arithmetic operators) is minted, formalizing the already-shipped
`VALUE_CLASS_MEMBER_BRIDGE` diagnostic's own concern as a tracked requirement, owned by newly-inserted
Phase 62.1 — not a collision with Phase 61's own `VALCLASS-08` mint (a different, unrelated concern).
Two new phases inserted into `ROADMAP.md` between Phase 62 and Phase 63: Phase 62.1 (Value-Class
Operator/Member Bridging, `VALCLASS-07`) and Phase 62.2 (kotlin.Result Suspend Continuation,
`VALCLASS-05`), mirroring the Phase 34.1 precedent. Coverage now 15/24 Validated (VALCLASS-03/04 added,
VALCLASS-07 added as a new Pending row). Phase 62.1 or Phase 63 is next (no hard ordering dependency
between them, planner's own next-step choice).*
*Previously: 2026-09-29 after Phase 64 closed (out of numeric order — Phase 62 still in
progress, Phase 63 not started) — COROUTINES-01 ground-truth spike Recorded (GO verdict for the
thin-facade-over-the-real-Job-tree architecture; all four required measurements confirmed
internally consistent) via `64-GATE-EVIDENCE.md`. Does not change the Validated/Pending counts
(13/23) — ground-truth spikes are not independently ticked. Phase 62 remains the project's
primary sequential next phase.*
*Previously: 2026-09-29 after Phase 61 closed — INNER-02 Validated (promoted-type-parameter mapper
rewrite, real JVM both front-ends both legs), VALCLASS-06 Validated (`class X : Interface<Concrete>`
proven both paths, `List<UserId>` refusal-consistency re-verified, representability left to VALCLASS-03/
Phase 62), and a NEW requirement `VALCLASS-08` minted and immediately Validated for the A10
generic-bridge override-boxing fix (full cross-jar detection, both front-ends, real JVM both legs) via
`61-GATE-EVIDENCE.md` (13/23), Phase 62 next.*
*Previously: 2026-09-29 after Phase 60 closed — BOUNDS-02 class-level half closed via
`60-GATE-EVIDENCE.md` (SC1-SC4 all PASS), stays `[ ]`/Pending overall (method-level stdlib direct-reach
decision still open), Phase 61 next.*
*Previously: 2026-09-28 after Phase 59 closed — BOUNDS-01 Validated, BOUNDS-02 method-level half measured
PARTIAL via `59-GATE-EVIDENCE.md` (10/22), Phase 60 next.*
*Previously: 2026-09-28 after Phase 58 closed — DEFARG-04 (SC1 PASS), EXTRACT-07 (SC2 PASS), FIDELITY-15
(SC3 PASS) and DOCTOR-01 (SC4 PASS) all Validated via `58-GATE-EVIDENCE.md` (9/22), Phase 59 next.*
*Previously: 2026-09-28 after Phase 57 closed — METALS-01 (sbt native BSP GO, sbt Bloop GO, Mill BSP
NO-GO), DELIVER-02 (GO) and SCALACLI-02 (NO-GO, stays out of scope) all Validated via `57-VERDICT.md`
(5/22), Phase 58 next.*
*Previously: 2026-09-28 after Phase 56 closed — RUNTIME-01 and ERASURE-01 Validated via
`56-GATE-EVIDENCE.md` (2/22), Phase 57 next.*
*Previously: 2026-09-27 — roadmap created: 22/22 v1 requirements mapped across 14 phases (56-69), zero
orphaned requirements. See `.planning/ROADMAP.md`'s Phase Details for full goals/success criteria per phase.*
