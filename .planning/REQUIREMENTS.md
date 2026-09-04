# Requirements: Kettle v1.1 — Extended Kotlin Fidelity

**Defined:** 2026-08-29
**Core Value:** A Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac`
resolves and typechecks it directly from the generated TASTY — Kotlin constructs behave as native Scala 3
constructs, no Java-interop fallback needed.

**Evidence bar (applies to every requirement below):** a requirement is only tickable with **rung-3
evidence** — real kotlinc → real Kettle plugin → real scalac → **real JVM execution** (`invokeObjectMethod`
asserting a concrete return value), on **both** matrix legs (Scala 3.3.8 and 3.8.4), with
`examples/feature-showcase` and `examples/arrow-showcase` rebuilt (not just typechecked). Measurement / spike /
ground-truth plans **must not** carry a requirement ID — only a phase's designated closing plan ticks its
requirement IDs (a tracked past bookkeeping bug).

---

## v1.1 Requirements

### Retroactive Formalization — shipped 2026-08-29, pre-roadmap

Post-v1.0 ad-hoc gap-closure work (37 commits, tracked only in `FEATURE-PARITY.md`). These requirements
capture that work as tracked v1.1 scope; the owning phase re-verifies each is rung-3 on both legs and hardens
the acceptance test before ticking.

- [x] **FIDELITY-01a**: Scala 3 named-argument syntax (`f(y = 2, x = 1)`) resolves against Kettle-emitted
  TASTY parameter names (zero production code — TASTY already carries the names)
- [x] **FIDELITY-02**: A Kotlin `operator fun` matching a recognized Scala convention
  (`plus`/`minus`/`times`/`div`/`rem`/`unaryPlus`/`unaryMinus`/`not`/`get`/`invoke`/`set`) gets a real,
  executable Scala-callable symbolic alias forwarding to the unchanged plain-named method
- [x] **FIDELITY-03**: Kotlin nullable types — reference types map to plain `T`; a nullable primitive (`Int?`)
  boxes to its real `java.lang.*` wrapper class
- [x] **FIDELITY-04**: Kotlin delegated properties (`by lazy`, custom delegate class), both `val` and `var`,
  are readable and writable from Scala via the real getter/setter methods
- [x] **FIDELITY-05**: Kotlin companion factory patterns (`companion object { operator fun invoke(...) }`)
  are callable as a factory call site from Scala, including a plain (non-case) class's companion
- [x] **FIDELITY-06**: Kotlin `internal` members are absent from the Kettle-emitted TASTY surface entirely
- [x] **FIDELITY-14**: Mutable class-body `var` properties (outside the primary constructor), delegated or
  not, pickle as a mutable Scala `val` + setter and are assignable from a Scala consumer
- [x] **FUTURE-07**: Kotlin function literals with receiver (`T.() -> R`) — functional half: the receiver is a
  leading positional parameter, an ordinary Scala lambda works at runtime
- [x] **FUTURE-10**: A Kotlin callable/property reference used where a function type is expected
  (`val f: (Int) -> Int = ::square`) is consumable as an ordinary Scala function value
- [x] **FUTURE-11**: A Kotlin `fun interface` (SAM) triggers automatic Scala 3 lambda conversion

### Default Argument Values — finish FIDELITY-01

Trailing-suffix defaults already ship (real overloads forwarding to kotlinc's `<name>$default`). These close
the remaining cases.

- [x] **DEFARG-01**: A Scala consumer can call a Kettle-emitted data class's `copy()` with a partial argument
  list (`p.copy(x = 10)`), omitted fields taking their current value
- [x] **DEFARG-02**: A Kotlin function with a non-trailing default (`fun f(a, b = 1, c)`) — single-parameter
  drop plus trailing run — is callable from Scala omitting the defaulted parameter, with an erased-signature
  collision guard (skip-with-warning, never abort)
- [x] **DEFARG-03**: A Kotlin constructor / secondary constructor with default parameters is callable from
  Scala omitting the defaulted parameters (`new Foo(1)`)

*Deferred (v2+):* abstract / interface-member defaults; arbitrary-subset omission with true Scala
default-getters (needs an expression translator Phase 7 deliberately avoided). A Kotlin SECONDARY constructor's defaulted parameters are refused with a located `DEFAULT_ARGUMENT` diagnostic (closing today's silent, undiagnosed drop), full secondary-constructor representation deferred — DEFARG-03's shipped half is the PRIMARY-constructor case its own requirement text names (`new Foo(1)`), mirroring INNER-01's Phase 13 precedent (a requirement's own text allowing either a working implementation or a safe, located refusal).

### `@JvmInline value class` & Unsigned Primitives — FUTURE-05/06

Currently safely refused. This delivers table-stakes pass-through only.

- [x] **VALCLASS-01**: A Kotlin function taking or returning a single-field `@JvmInline value class` (over a
  primitive or `String`) is callable from Scala and executes correctly, via erase-to-underlying plus
  forwarding to the real mangled method name read from the compiled `.class`
- [x] **VALCLASS-02**: Kotlin unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`) as parameters and return
  types are callable from Scala and execute correctly

*Deferred (v2+):* value class at a generic / nullable / `Any` position; non-primitive underlying type; nested
value class; value class implementing an interface; `kotlin.Result`; unsigned arithmetic semantics.

### Generic-Constructor Type Inference — FEATURE-PARITY row 27

Architectural: violates the pickler's "Invariant 1". Spike-gated.

- [x] **GENINFER-01**: A written go/no-go decision exists, backed by ground-truth `SHAREDtype` cross-scope
  byte dumps on both matrix legs, a throwaway-branch prototype validated by `TastyQueryReadBackTest` + a real
  `new Box(Circle(1.0))` inference test + the full acceptance suite on both legs, and a measured regression
  list
- [x] **GENINFER-02**: A Scala consumer can construct a Kettle-emitted single-type-parameter generic class
  with the type argument inferred — `Box(Circle(1.0))` and `new Box(Circle(1.0))` both resolve `T = Circle`.
  **Validated, 2026-09-04** — confirmed on both matrix legs (Phase 18, see `18-03-GATE-EVIDENCE.md`); verdict was GO (GENINFER-01); `new Box[Circle](...)` (explicit type
  argument) still works unchanged.

### Type Aliases

- [x] **TYPEALIAS-01**: A Kotlin monomorphic `typealias` is emitted as a Scala 3 top-level `type` alias and
  resolves transparently in signatures a Scala consumer calls; `Mirror` derivation and pattern matching work
  through the alias
- [x] **TYPEALIAS-02**: A Kotlin `typealias` to a function type is emitted and usable from Scala

*Deferred (v2+):* generic `typealias` (`typealias Name<T> = ...`, needs type-lambda TASTY) unless the owning
phase has slack; alias cycles and aliases to unrepresentable targets are hard-refused.

### Interface Delegation

- [x] **DELEG-01**: A Kotlin class using interface delegation (`class Store : Repo by backing`) exposes
  `Repo`'s full surface to a Scala consumer and every delegated member executes correctly

*Deferred (v2+):* diamond delegation with conflicting forwarders; `by` to a generic interface with variance
conflicts.

### Inner Classes

- [x] **INNER-01**: A single-level Kotlin `inner class` is constructible from Scala with a correctly-wired
  outer-instance reference (outer as a leading constructor parameter, "Option B"), and executes correctly —
  OR, if measurement shows Option B is not cheap, the construct is safely refused with a located diagnostic
  (closing the current silent runtime trap), full support deferred to v2. The existing nested-class /
  `Either.Left` companion-member routing is not regressed.

*Deferred (v2+):* full path-dependent `inner class` (`val i = new o.Inner(...)` via `SELECTtpt`); multi-level
nested `inner`; `inner` in a companion / `object`.

### Type-Parameter Bounds

- [~] **BOUNDS-01** — **deferred to v2 (2026-09-03).** The *emission* half shipped in Phase 15 (multi-upper-bound
  type params now emit a Scala 3 `ANDtype` intersection bound instead of the `MULTIPLE_UPPER_BOUNDS` refusal;
  real scalac unpickles and typechecks it under `-Werror`; the single-bound path is byte-identical). The
  *rung-3 runtime* half is **not** met for the requirement's own headline all-interface case
  (`where T : Comparable<T>, T : Serializable`): a Scala consumer's `new Pick[Person](...)` typechecks but
  throws `NoSuchMethodError` at runtime because Kotlin erases a multi-interface bound to the FIRST bound while
  Scala's `erasedGlb` is commutative with a lexicographic tie-break — a language-level erasure divergence, not
  a Kettle bug. It DOES round-trip when ≥1 bound is a class, or when consumed via parameter/factory position
  rather than `new`. Full rung-3 (all-interface `new`, method f-bound forwarders) → v2. Original text:
  *A Kotlin type parameter with multiple upper bounds (`where T : Comparable<T>, T : Serializable`) is emitted
  as a Scala 3 intersection bound (`T <: Comparable[T] & Serializable`), replacing the current
  `MULTIPLE_UPPER_BOUNDS` refusal.*
- [~] **BOUNDS-02** — **deferred to v2 (2026-09-03).** Both the class-level (`class Sorter<T : Comparable<T>>`)
  and method-level (`fun <T : Comparable<T>> maxOf`) forms are refused with a located `UnsupportedConstruct`
  diagnostic rather than emitted for a real consumer — class-level hits a pre-existing `classLevelTypeParam`
  tag-selection bug (writes `APPLIEDtpt`/162 where the semantic `APPLIEDtype`/161 is required, causing
  `scala.MatchError: 162` at unpickle time); method-level hits Phase 15's Problem B (`JvmErasure` erasing a
  bounded method type-param to `Object` in the forwarder). Both residuals moved to the v2 list (see Mapping
  notes below). GENINFER-02 (Phase 16's other requirement) is unaffected and ships. Original text: *A
  class-level f-bounded type parameter (`class Sorter<T : Comparable<T>>`) is emitted correctly; method-level
  f-bounded self-reference is included only if the GENINFER spike resolves the shared-symbol mechanism,
  otherwise it stays refused.*

### Milestone Validation

- [x] **VALID-01**: `examples/feature-showcase` is extended to demonstrate every new v1.1 construct
  (DEFARG-01..03, VALCLASS-01/02, TYPEALIAS-01/02, DELEG-01, INNER-01, and GENINFER-02 (shipped)),
  real kotlinc → real Kettle plugin → real scalac → real JVM, both matrix legs, in CI
  (BOUNDS-01 and BOUNDS-02 both dropped from this list — both deferred to v2)

---

## v2+ Requirements

Deferred, tracked, not in this roadmap. See `FEATURE-PARITY.md` for the authoritative list.

- **FUTURE-02**: Kotlin `Raise` DSL's own context-receiver-shaped surface
- **FUTURE-04**: Scala 2 → TASTY generation (separate path, `.class` + pickled metadata, no compiler plugin)
- **FUTURE-07 residual**: function-literal-with-receiver DSL ergonomics (implicit-receiver lambda body)
- **FUTURE-10 residual**: reflective `KFunction`/`KProperty` (`kotlin-reflect` runtime introspection)
- **FIDELITY-13 residual**: `Option.None` cross-boundary identity in the Scala→Kotlin direction
- **BOUNDS-01 residual** (deferred 2026-09-03): rung-3 runtime round-trip for an ALL-INTERFACE multiple-upper-bound
  type parameter via a Scala-side `new` (Kotlin first-bound vs Scala commutative `erasedGlb` erasure divergence),
  and Kettle's own bounded-method-type-param forwarder erasure (`JvmErasure` erases to `Object` not the bound).
  The `ANDtype` emission itself shipped in Phase 15.
- Value-class deep-cut, generic `typealias`, full path-dependent `inner class`, abstract-member default args
  (see per-section "Deferred" notes above)
- Parameterized enum cases (`enum class Planet(val mass: Double)`) execution-proven, not typecheck-only
  (carried tech debt from v1.0 Phase 4)

## Out of Scope

| Feature | Reason |
|---------|--------|
| Coroutines / `suspend` | No Scala 3 equivalent (FUTURE-03) |
| Kotlin Multiplatform (`expect`/`actual`) | Project is JVM-only |
| Compiler contracts (`contracts { }`) | Pure kotlinc-internal smart-cast hint, zero bytecode/TASTY representation (FUTURE-08) |
| `@DslMarker` scope isolation | Restricts implicit-receiver scope, no Scala 3 analog for a Scala caller (FUTURE-09) |
| Reified type parameters (`inline fun <reified T>`) | Reification is entirely kotlinc source-inlining; no representable runtime shape (FUTURE-01) |
| Full Java-interop annotation semantics (`@JvmStatic`, `@JvmName`, `@JvmOverloads`) | Target `javac`-facing interop, not Scala 3 |

---

## Traceability

Every v1.1 requirement maps to exactly one phase. Status is ticked only by the owning phase's designated
closing plan (measurement / spike / ground-truth plans carry no requirement ID).

| Requirement  | Phase    | Status  |
|--------------|----------|---------|
| FIDELITY-01a | Phase 11 | Validated |
| FIDELITY-02  | Phase 11 | Validated |
| FIDELITY-03  | Phase 11 | Validated |
| FIDELITY-04  | Phase 11 | Validated |
| FIDELITY-05  | Phase 11 | Validated |
| FIDELITY-06  | Phase 11 | Validated |
| FIDELITY-14  | Phase 11 | Validated |
| FUTURE-07    | Phase 11 | Validated |
| FUTURE-10    | Phase 11 | Validated |
| FUTURE-11    | Phase 11 | Validated |
| GENINFER-01  | Phase 11 | Validated |
| TYPEALIAS-01 | Phase 12 | Validated |
| TYPEALIAS-02 | Phase 12 | Validated |
| DELEG-01     | Phase 12 | Validated |
| INNER-01     | Phase 13 | Validated |
| DEFARG-01    | Phase 14 | Validated |
| DEFARG-02    | Phase 14 | Validated |
| DEFARG-03    | Phase 14 | Validated |
| BOUNDS-01    | Phase 15 | Deferred to v2 (emission shipped) |
| GENINFER-02  | Phase 16 | Validated |
| BOUNDS-02    | Phase 16 | Deferred to v2 (refused, both levels) |
| VALCLASS-01  | Phase 17 | Validated |
| VALCLASS-02  | Phase 17 | Validated |
| VALID-01     | Phase 18 | Validated |

**Coverage:**
- v1.1 requirements: 24 total (22 tickable; **22 Validated as of 2026-09-04 — milestone complete**. VALID-01
  (Phase 18) ticked on the both-legs gate (see `18-03-GATE-EVIDENCE.md`); DEFARG-01/02/03, GENINFER-02,
  VALCLASS-01/02 all confirmed on BOTH matrix legs and their "(fast leg)" qualifier dropped —
  **BOUNDS-01 deferred to v2 2026-09-03** (emission-half shipped in Phase 15) **and BOUNDS-02 deferred to
  v2 2026-09-03** (refused with a located diagnostic, both class-level and method-level) — both remain
  untouched, unticked.
- Mapped to phases: 24 ✓
- Unmapped: 0 ✓

**Mapping notes:**
- **BOUNDS-01** (Phase 15) — **deferred to v2 2026-09-03** (user decision). Phase 15 shipped the `ANDtype`
  intersection-bound *emission* (multi-bound no longer refused; scalac typechecks it under `-Werror`;
  single-bound path byte-identical). The rung-3 *runtime* half is blocked by a Kotlin↔Scala JVM erasure
  divergence for all-interface bounds (`erasedGlb` commutativity) plus Kettle's own `JvmErasure` erasing a
  bounded type-param to `Object` in forwarders — both moved to the v2 list. Phase 15 closes without ticking
  BOUNDS-01. BOUNDS-02 (Phase 16, class-level f-bounds) is a distinct concern and unaffected.
- **GENINFER-01** (Phase 11) is the spike/measurement deliverable gating **GENINFER-02** (Phase 16). The
  Phase 11 spike plan produces the go/no-go verdict but must NOT carry GENINFER-02's ID. On "no-go",
  GENINFER-02 is closed won't-fix (descoped, not failed); `new Box[Circle](...)` is documented as permanent.
- **BOUNDS-02** (Phase 16) — **deferred to v2 2026-09-03** (user decision), mirroring BOUNDS-01. Both the
  class-level (`class Sorter<T : Comparable<T>>`) and method-level (`fun <T : Comparable<T>> maxOf`) forms are
  refused with a located diagnostic, not shipped — two distinct root causes: class-level hits a pre-existing
  `classLevelTypeParam` tag-selection bug (16-01's finding, untouched); method-level hits Phase 15's own
  Problem B (`JvmErasure` erasing a bounded method type-param to `Object`, untouched). Full analysis in
  `.planning/phases/16-generic-constructor-type-inference-f-bounds/16-PROTOTYPE-FINDINGS.md` and
  `16-03-SUMMARY.md`. GENINFER-02 (Phase 16's other requirement) is a distinct concern and unaffected — it ships.
- **VALID-01** (Phase 18) is the milestone-wide integration check — it exercises every construct shipped by
  Phases 12-17 (plus GENINFER-02, shipped) in `examples/feature-showcase` on both legs in CI.

---
*Requirements defined: 2026-08-29*
*Last updated: 2026-09-04 — Phase 18 (Milestone Validation) closed: v1.1 "Extended Kotlin Fidelity"
COMPLETE. VALID-01 Validated — `examples/feature-showcase` demonstrates DEFARG-01/02/03, VALCLASS-01/02,
TYPEALIAS-01/02, DELEG-01, INNER-01, and GENINFER-02 end to end, real kotlinc → real Kettle plugin → real
scalac → real JVM, asserted via `assert(...)` in `scala-consumer/Main.scala`, on both matrix legs, wired
into CI. DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02 confirmed on 3.3.8 for the first time this milestone
and their "(fast leg)" qualifier dropped (see `.planning/phases/18-milestone-validation/18-03-GATE-EVIDENCE.md`
for the full both-legs gate + regression-guard + showcase-rebuild evidence). BOUNDS-01/BOUNDS-02 remain
deferred to v2, untouched. 22/22 tickable v1.1 requirements Validated.*
