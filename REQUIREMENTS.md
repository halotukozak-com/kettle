# Requirements: Kettle v2.5 — Fidelity Gap Closure

**Defined:** 2026-10-13
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` resolves and
typechecks it directly from Kettle-generated TASTY, with no Java-interop fallback needed. This milestone
closes deferred fidelity gaps recorded in `docs/FEATURE_PARITY.md`'s "Deferred (candidates for future
work)" table, across three clusters the user confirmed during v2.4's own Phase 81 (via `AskUserQuestion`):
erasure/value-class gaps, default-argument gaps, and ergonomics/DSL + small fidelity reach.

## Scope Note

A fourth cluster from the same `FEATURE_PARITY.md` review — delivery/tooling breadth (Metals/BSP, a
`doctor`/dry-run subcommand, a scala-cli-native wrapper, sbt 2.x, Maven Central publication, `.klib` input,
KMP Android target) — was explicitly declined by the user and is NOT part of this milestone. The Arrow
package-facade overload-matching limit (`ARROWFACADE-01`) and full `kotlin-reflect` support are both
separately tracked (the former already closed in v2.4 Phase 82; the latter its own future milestone per
project memory) and are not re-scoped here.

`BOUNDS-02`'s method-level half (open since v2.0 Phase 60 as an explicit scope decision: fix the erasure
divergence vs. accept it permanently) is resolved for this milestone: the user chose to attempt the fix.

## v1 Requirements

### Erasure & value-class gaps

- [ ] **BOUNDS-02**: Method-level F-bounded type parameters (`fun <T : Comparable<T>> f()`, most visibly
  kotlin-stdlib's own `sorted()`/`maxOf()`/`minOf()`) work correctly end-to-end from a real Scala 3
  consumer, closing the same `erasedGlb`/`JvmErasure`-erasing-to-`Object` residual BOUNDS-01 (Phase 59)
  already fixed for class-level bounds. Class-level half already closed (v2.0 Phase 60); this closes the
  method-level half, the user's explicit choice over accepting it as a permanent boundary.
- [ ] **VALCLASS-09**: A `@JvmInline value class` in a generic, nullable, or `Any` position is consumable
  from a real Scala 3 caller instead of being refused with a located diagnostic.
- [ ] **VALCLASS-10**: A `@JvmInline value class` over a non-primitive, non-`String` underlying type is
  consumable from a real Scala 3 caller.
- [ ] **VALCLASS-11**: A nested value class, and an interface-implementing value class, are both consumable
  from a real Scala 3 caller.
- [ ] **VALCLASS-12**: `kotlin.Result` (the value-class deep-cut case) is consumable from a real Scala 3
  caller in a direct return or receiver position — closing the same erasure gap found independently in
  Arrow's `Raise` DSL during v2.4 Phase 82.
- [ ] **VALCLASS-13**: A value class in a class-member, property, or constructor-parameter position is
  consumable from a real Scala 3 caller (today only top-level functions ship).
- [ ] **VARARG-02**: A bounded type parameter used as a `vararg` element type (e.g. Arrow's
  `Comparison.kt` `sort` family) erases to its real bound instead of `Object`, so the derived facade
  forwarder resolves instead of being skipped.
- [ ] **ERASURE-02**: `Nothing` erases to `java.lang.Void` (matching kotlinc's own real erasure) instead of
  `scala.runtime.Nothing$` wherever Kettle derives a `Nothing`-typed parameter or return, closing the
  erasure mismatch found in parts of Arrow's `Raise` DSL during v2.4 Phase 82.

### Default-argument gaps

- [ ] **DEFARG-05**: A default argument value declared on an abstract or interface member is usable from a
  real Scala 3 caller (today only concrete-member defaults ship).
- [ ] **DEFARG-06**: An arbitrary subset of a method or constructor's parameters can be omitted via
  default values from a real Scala 3 caller (today only the trailing run plus a single non-trailing drop
  are supported).

### Ergonomics, DSL, and small fidelity reach

- [ ] **RAISE-01**: Arrow's `Raise` DSL (`raise`, `ensure`, `recover`, context-parameter-based error
  handling) is usable end-to-end from a real Scala 3 caller against real published Arrow — closing the gap
  where the underlying context-parameter mechanism ships but `Raise`'s own DSL usage of it does not.
- [ ] **FIDELITY-16**: A function literal with a receiver (`T.() -> R`) used in its idiomatic DSL style
  (not just as a plain functional value) is callable from Scala 3 with reasonable ergonomics.
- [ ] **EXTRACT-08**: The `PermittedSubclasses` classfile attribute, already captured during extraction
  (`EXTRACT-02`, v1.2), is consumed by a mapping step wherever it changes derived output, closing the
  honest partial left open since v1.2.
- [ ] **FIDELITY-17**: A nested plain (non-`data`) class's property accessor is emitted under kotlinc's
  real JVM name (e.g. `getName()`) instead of Kettle's current frozen `Owner$Nested.name()` choice.
- [ ] **INNER-03**: An inner class of a generic outer class is consumable on the consumer-metadata-frontend
  path with the same fidelity as the compiler-plugin path already has, instead of falling back to Java
  interop.
- [ ] **FIDELITY-18**: `class X : Interface<Concrete>` (a class whose supertype list has an applied generic
  interface as a mixin parent) is consumable from a real Scala 3 caller instead of being refused by the
  mapper.

## Out of Scope

| Feature | Reason |
|---------|--------|
| Metals/BSP-visible derived symbols for sbt and Mill | Delivery/tooling breadth — explicitly declined by the user for this milestone |
| A `doctor`/dry-run diagnostic subcommand | Delivery/tooling breadth — explicitly declined |
| A true scala-cli-native wrapper | Delivery/tooling breadth — explicitly declined; the shadow-repo approach was already measured as a no-go (v1.3) |
| sbt 2.x support | Delivery/tooling breadth — explicitly declined; measured mutually incompatible with sbt 1.x plugin artifacts (v1.3) |
| Real Maven Central / sbt-plugin-registry publication | Delivery/tooling breadth — explicitly declined; a distribution concern, not a correctness one |
| `.klib` as an input | Delivery/tooling breadth — explicitly declined; a separate binary format needing a new front-end |
| Kotlin Multiplatform Android (`.aar`) target | Delivery/tooling breadth — explicitly declined; a distinct packaging/desugaring model |
| Arrow package-facade overload-matching limit (`ARROWFACADE-01`) | Already closed, v2.4 Phase 82 — not re-scoped here |
| Full `kotlin-reflect` support (`KFunctionN`/`KPropertyN`/`KClass` reflection beyond what v2.3 already shipped) | Separately tracked as its own future milestone per project memory |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|--------------|-------|--------|
| BOUNDS-02 | TBD | Pending |
| VALCLASS-09 | TBD | Pending |
| VALCLASS-10 | TBD | Pending |
| VALCLASS-11 | TBD | Pending |
| VALCLASS-12 | TBD | Pending |
| VALCLASS-13 | TBD | Pending |
| VARARG-02 | TBD | Pending |
| ERASURE-02 | TBD | Pending |
| DEFARG-05 | TBD | Pending |
| DEFARG-06 | TBD | Pending |
| RAISE-01 | TBD | Pending |
| FIDELITY-16 | TBD | Pending |
| EXTRACT-08 | TBD | Pending |
| FIDELITY-17 | TBD | Pending |
| INNER-03 | TBD | Pending |
| FIDELITY-18 | TBD | Pending |

**Coverage:**
- v1 requirements: 16 total
- Mapped to phases: 0/16 (roadmap not yet created)
- Unmapped: 16 ⚠️ (expected — filled by `/gsd:new-milestone`'s roadmap step)

---
*Requirements defined: 2026-10-13*
*Last updated: 2026-10-13 after initial definition.*
