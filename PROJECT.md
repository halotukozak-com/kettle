# Kettle

## What This Is

Kettle is a Kotlin compiler plugin (with a Scala 2 counterpart still planned, not yet started) that generates
TASTY — Scala 3's typed AST serialization format — from compiled Kotlin libraries. This lets Scala 3 projects
depend on Kotlin JVM libraries with full native language fidelity instead of falling back to lossy plain-Java
interop. As of v1.1, this covers case classes, sealed hierarchies, extension functions, enums,
generics-with-variance (including generic-constructor type-argument inference), top-level defs/properties,
`Mirror`-based `derives` typeclass derivation, Kotlin context parameters via Scala 3 `using` clauses, default
argument values (constructor/`copy()`/non-trailing), `typealias`, interface delegation, single-level inner
classes, `@JvmInline value class`/unsigned primitives, and named-argument/operator/nullable/delegated-property/
visibility fidelity — all proven against a real-world library (Arrow) and end-to-end, real-scalac-compiled and
real-JVM-executed on both the Scala 3 LTS and latest matrix legs.

## Core Value

A Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac` resolves and
typechecks it directly from the generated TASTY — extension methods, data classes, sealed class hierarchies,
`Mirror` derivation, and context parameters behave as if they were native Scala 3 constructs, with no
Java-interop fallback needed. **Validated in v1.0** against Arrow; **deepened in v1.1** — default arguments,
value classes, generic-constructor inference, typealiases, interface delegation, and inner classes now hold
the same bar, on both Scala 3 matrix legs.

<details>
<summary>Previous milestone: v1.1 Extended Kotlin Fidelity (shipped 2026-09-04)</summary>

**Goal:** Deepen Kotlin→Scala 3 TASTY fidelity — finish the partial features, add genuinely new language
constructs, and fix the one architectural gap blocking generic-constructor type inference.

**Delivered:**
- Finished default argument *values* (DEFARG-01/02/03) — non-trailing defaults, constructor/`copy()`
  parameters (abstract-member defaults deferred to v2)
- Full `@JvmInline value class` / unsigned primitive support (VALCLASS-01/02) — erase-to-underlying + real
  mangled-name-forwarder mechanism; deep-cut sub-cases safely refused
- Generic-constructor type-argument inference (GENINFER-02) — `Box(x)` / `new Box(x)` now infer `T`, via the
  milestone's one deliberate, narrowly-scoped exception to the pickler's "Invariant 1" rule
- New constructs: `typealias` → Scala 3 `type` alias (TYPEALIAS-01/02); interface delegation
  (TYPEALIAS/DELEG-01, `class X : Y by z`); `inner class` with outer reference (INNER-01)
- Retroactively formalized the 2026-08-29 post-v1.0 gap-closure work (FIDELITY-02..06, FUTURE-07/10/11,
  mutable `var` properties) as tracked, Validated v1.1 requirements
- **Deferred to v2** (both explicit, documented user decisions, not oversights): BOUNDS-01 (all-interface
  intersection-bound runtime round-trip — a real Kotlin↔Scala JVM erasure divergence) and BOUNDS-02 (both
  class-level and method-level f-bounds — a `classLevelTypeParam` TASTY tag bug plus the same erasure
  residual)

See `.planning/milestones/v1.1-ROADMAP.md`, `.planning/milestones/v1.1-REQUIREMENTS.md`, and
`.planning/MILESTONES.md` for the full archived record.

</details>

## Current Milestone: v1.2 Consumer-Side TASTY Generation

**Goal:** A Scala 3 project can generate Kettle-quality TASTY from an *already-published, plain* Kotlin
JVM artifact — `.class` bytecode + Kotlin `@Metadata` (`kotlin-metadata-jvm`) — with NO cooperation from
the library author and NO Kettle step in the Kotlin build. A third TASTY-generation path alongside the
shipped compiler-plugin path (v1.0/v1.1) and the still-deferred Scala 2 path.

**Target features:**
- A new extraction front-end (`kotlin-metadata-jvm` + ASM, NO kotlinc dependency) that reads Kotlin
  `@Metadata` + `.class` bytecode and produces the same `kettle-model` intermediate representation the
  IR-based front-end produces — so `kettle-mapper` and the `kettle-tasty-emitter` pickler + runtime-backing
  *cores* are reused (`kettle-model` unchanged; `kettle-mapper` at most one small additive
  `KSourceLocation`-tolerance change)
- A **derived-jar emitter**: Scala 3 has no standalone-`.tasty` classpath mode (confirmed against dotty
  `ClassfileParser`), so v1.2 produces a replacement jar = the dependency's `.class` files patched with a
  `TASTY` attribute + the generated `.tasty` + any runtime-backing classes
- Delivery as a **build-tool pre-step** (a Gradle artifact transform, sbt later) that swaps the resolved
  Kotlin dependency jar for the Kettle-generated derived jar, cached by (jar hash, Kettle version, Scala
  version). **NOT a Scala 3 compiler plugin** — a `PluginPhase` runs after the frontend has already fixed
  the classpath and loaded dependency symbols, so it physically cannot inject the Kotlin dep's TASTY; and a
  plugin drags `kotlin-metadata-jvm`/ASM into dotc and forces a fragile per-binary-version dotc dependency
- Parity on the core v1.0 surface first (classes, data classes, sealed hierarchies, enums, generics,
  extension functions, top-level defs/properties), then the v1.1 fidelity surface as reach allows
- Validated against the same real-world library (Arrow) consumed as a plain published jar, no Kettle plugin
  in its build
- `.klib` (Kotlin/Native/Multiplatform container format) is a stretch goal, not foundation — `.class` +
  `kotlin-metadata-jvm` (JVM domain) is the committed scope

**Locked scope decisions** (from `project_kettle_v1_2_intent` memory + the v1.2 research, 2026-09-04): the
genuinely new work is (a) the metadata+bytecode extraction front-end, (b) a classpath-wide classifier
resolver, (c) the derived-jar emitter, (d) the build-tool delivery transform. `kettle-model` untouched;
`kettle-mapper` reused (± one additive tolerance change); `kettle-tasty-emitter`'s pickler + backing cores
reused, its two *orchestrator passes* (`RuntimeBackingPass`, `TastyAttributionPass`) get new consumer-side
callers. `.klib` deferred. Two foundation blockers to resolve by a measurement spike first: the
standalone-TASTY / `.class`-pairing question, and metadata-version-skew policy.

## Requirements

### Validated

- ✓ Kotlin compiler plugin hooks into `kotlinc` compilation and emits a `.tasty` file alongside normal `.class`
  output — v1.0 (Phase 3)
- ✓ Generated TASTY represents regular Kotlin classes/interfaces and inheritance — v1.0 (Phase 3, TYPE-02)
- ✓ Generated TASTY represents Kotlin data classes as Scala 3 case classes — v1.0 (Phase 4, DATA-01)
- ✓ Generated TASTY represents Kotlin sealed classes/interfaces as Scala 3 sealed hierarchies usable in
  exhaustive pattern matching, including multi-file and nested hierarchies — v1.0 (Phase 5, SEALED-01/02/03)
- ✓ Generated TASTY represents Kotlin extension functions as Scala 3 extension methods, with cross-file
  same-name resolution on SIP-54-capable Scala versions — v1.0 (Phase 6, EXT-01/02)
- ✓ Generated TASTY represents Kotlin objects/companion objects as Scala objects — v1.0 (Phase 3, TYPE-05)
- ✓ Generated TASTY represents generics with correct variance (in/out) — v1.0 (Phase 3, TYPE-03)
- ✓ Generated TASTY represents Kotlin enum classes as Scala 3 enums — v1.0 (Phase 4, DATA-02)
- ✓ Generated TASTY represents top-level Kotlin functions and properties — v1.0 (Phase 3, TYPE-04)
- ✓ A real Scala 3 project can add a Kotlin library built with Kettle as a dependency and `scalac`
  resolves/typechecks it via generated TASTY (end-to-end acceptance test) — v1.0 (Phase 8, ARROW-01)
- ✓ Comprehensive automated test suite covering each supported Kotlin feature, not just happy-path — v1.0
  (every phase; 867 tests green across 5 modules at milestone close)
- ✓ Validation suite runs Kettle against a real-world Kotlin library (Arrow) rather than synthetic examples
  only — v1.0 (Phase 8, ARROW-02/03), including `examples/arrow-showcase`, a real Gradle-built jar consumed by
  a real `scala-cli` Scala 3 program
- ✓ Kotlin context parameters translate into a Scala 3 `using` clause, invocable via `given`/explicit `using`
  — v1.0 (Phase 10, CTXREC-01)
- ✓ Kettle-emitted data classes/sealed hierarchies get real `scala.deriving.Mirror` instances usable by
  `derives` — v1.0 (Phase 10, MIRROR-01) — proven to require ZERO dedicated Kettle-side Mirror code
- ✓ Scala 3 and Kotlin compiler versions are configurable Gradle properties, not hardcoded — v1.0 (Phase 9,
  VERSCFG-01..04)
- ✓ Named arguments resolve against Kettle-emitted TASTY parameter names — v1.1 (Phase 11, FIDELITY-01a)
- ✓ Operator overloading (`operator fun`) gets a real executable Scala-callable symbolic alias — v1.1
  (Phase 11, FIDELITY-02)
- ✓ Nullable types: reference types map to plain `T`, nullable primitives box to their real wrapper — v1.1
  (Phase 11, FIDELITY-03)
- ✓ Delegated properties (`by lazy`, custom delegate), `val` and `var` — v1.1 (Phase 11, FIDELITY-04)
- ✓ Companion factory patterns (`companion object { operator fun invoke }`) → factory call site — v1.1
  (Phase 11, FIDELITY-05)
- ✓ `internal` visibility excluded from the emitted TASTY surface — v1.1 (Phase 11, FIDELITY-06)
- ✓ Function literals with receiver — functional half (receiver as leading positional param) — v1.1
  (Phase 11, FUTURE-07)
- ✓ Callable/property references used as a function type — v1.1 (Phase 11, FUTURE-10 function-type half)
- ✓ Functional interfaces (`fun interface`, SAM) → automatic Scala 3 lambda conversion — v1.1 (Phase 11,
  FUTURE-11)
- ✓ Mutable class-body `var` properties readable and writable from Scala — v1.1 (Phase 11, FIDELITY-14)
- ✓ A written go/no-go verdict on generic-constructor type inference, backed by ground-truth measurement —
  v1.1 (Phase 11, GENINFER-01 — verdict: GO)
- ✓ Kotlin `typealias` (monomorphic and alias-to-function-type) emitted as a Scala 3 `type` alias — v1.1
  (Phase 12, TYPEALIAS-01/02) — zero new production code (Scala 3's own typer handles it)
- ✓ Interface delegation (`class X : Y by z`) exposes forwarding members callable from Scala — v1.1
  (Phase 12, DELEG-01) — zero new production code
- ✓ Single-level Kotlin `inner class` constructible from Scala with a correctly-wired outer instance —
  v1.1 (Phase 13, INNER-01) — outer folded into the inner class's primary constructor, no pickler change
- ✓ Data-class `copy()` with a partial argument set — v1.1 (Phase 14, DEFARG-01)
- ✓ Non-trailing Kotlin default parameters (`fun f(a, b = 1, c)`) — v1.1 (Phase 14, DEFARG-02)
- ✓ Constructor default parameters — v1.1 (Phase 14, DEFARG-03; secondary-ctor-with-default safely refused)
- ✓ Generic-constructor type-argument inference: `Box(x)` / `new Box(x)` infer `T` — v1.1 (Phase 16,
  GENINFER-02) — the milestone's one deliberate, narrowly-scoped exception to the pickler's Invariant-1
  address-bookkeeping rule
- ✓ `@JvmInline value class` over a primitive or `String`, table-stakes parameter/return position — v1.1
  (Phase 17, VALCLASS-01) — erase-to-underlying + real `.class`-scan mangled-name forwarder
- ✓ Kotlin unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`) as parameters/return types — v1.1
  (Phase 17, VALCLASS-02) — rides VALCLASS-01's mechanism unchanged
- ✓ `examples/feature-showcase` demonstrates every v1.1 construct end-to-end on both Scala 3 matrix legs,
  in CI — v1.1 (Phase 18, VALID-01) — the milestone's falsifiable acceptance bar, zero regressions found

### Active

v1.2 committed scope (see `## Current Milestone: v1.2 Consumer-Side TASTY Generation` above;
`.planning/REQUIREMENTS.md` once the roadmap is built):

- [ ] Read Kotlin `@Metadata` from a compiled `.class` (via `kotlin-metadata-jvm`) and reconstruct the
  declaration surface a Kotlin library exposes
- [ ] Read `.class` bytecode (via ASM) for the JVM-level facts metadata doesn't carry (real erased
  descriptors, mangled method names, synthetic members)
- [ ] Produce the existing `kettle-model` intermediate representation from those two sources, so
  `kettle-mapper` + `kettle-tasty-emitter` are reused with zero changes
- [ ] Deliver as a consumer-side mechanism (Scala 3 compiler plugin or a pre-compile step) that emits
  `.tasty` for a resolved Kotlin dependency jar, no Kettle step in that jar's own build
- [ ] Core-surface parity with v1.0 (classes, data classes, sealed hierarchies, enums, generics with
  variance, extension functions, top-level defs/properties)
- [ ] Validate against Arrow consumed as a plain published jar (no Kettle plugin in Arrow's build)

### Deferred to v2 (from v1.1, explicit user decisions — not oversights)

- Multiple upper-bound type parameters (`where T : A, T : B`) — the *emission* half (intersection-type
  typecheck) shipped in v1.1 Phase 15; the rung-3 *runtime* round-trip for all-interface bounds is blocked
  by a real Kotlin↔Scala JVM erasure divergence (`erasedGlb` commutativity) plus Kettle's own `JvmErasure`
  erasing a bounded type-param to `Object` in forwarders (BOUNDS-01, deferred 2026-09-03)
- F-bounded type parameters (`class Sorter<T : Comparable<T>>`, `fun <T : Comparable<T>> f()`) — both
  class-level (a `classLevelTypeParam` TASTY tag-selection bug, `APPLIEDtpt`/162 vs the semantic
  `APPLIEDtype`/161) and method-level (the same erasure residual as BOUNDS-01) refused with a located
  diagnostic, deferred to v2 in full (BOUNDS-02, deferred 2026-09-03)
- Value-class deep-cut: generic/nullable/`Any` position, non-primitive underlying type, nested value class,
  interface-implementing value class, `kotlin.Result` — all refused with a located diagnostic (v1.1 Phase 17)
- Unsigned-arithmetic semantics (raw round-trip only ships in v1.1; unsigned-correct `+`/`-`/comparison
  semantics are a separate, unaddressed concern)
- Default argument values on abstract members (v1.1 Phase 14 shipped concrete-member defaults only)

### Out of Scope

- Scala 2 → TASTY generation (`.class` + Scala 2 pickled metadata reader, no compiler plugin) — still deferred
  until further Kotlin-path coverage lands; sequencing choice, not a rejection (unchanged from v1.0/v1.1)
- `.klib` (Kotlin/Native / Multiplatform container format) as a v1.2 input — a genuinely separate binary
  format/problem; v1.2's committed scope is `.class` + `kotlin-metadata-jvm` (the JVM domain) only. `.klib`
  is a stretch goal for a later v1.2 phase or v1.3, not v1.2's foundation.
- Coroutines/`suspend` functions — no direct Scala 3 equivalent exists; permanently out of scope (FUTURE-03)
- Kotlin Multiplatform constructs (`expect`/`actual`) — project is explicitly JVM-only
- Compiler contracts (`contracts { ... }`) — Deferred v2+, narrower than originally scoped (FUTURE-08)
- `@DslMarker` scope isolation, callable/property references (`::foo`) — Deferred v2+ (FUTURE-09/10)
- Reified generics (`inline fun <reified T>`) — re-typechecked at call sites, no direct TASTY analog; Deferred
  v2+ (FUTURE-01)
- `Raise` DSL's own context-receiver-shaped surface — CTXREC-01 (v1.0) delivered the underlying context-
  parameter mechanism; `Raise`'s specific DSL usage of it remains unaddressed (FUTURE-02)

## Context

- Repository: `kettle` (github.com/halotukozak/kettle)
- **v1.0 shipped 2026-08-28** — 10 phases, 68 plans, ~45,300 lines of Kotlin/Scala across `kettle-model`,
  `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`.
- **v1.1 shipped 2026-09-04** — 8 phases (11-18), 29 plans, ~61,700 lines of Kotlin/Scala across the same
  6 modules (up from ~45,300 at v1.0 close); 222 files changed, +54,156/-1,842 lines, 192 commits since v1.0.
  See `.planning/MILESTONES.md` for the full shipped summary and `.planning/milestones/v1.0-ROADMAP.md`/
  `v1.0-REQUIREMENTS.md`/`v1.1-ROADMAP.md`/`v1.1-REQUIREMENTS.md` for the archived phase-by-phase records.
- Tech stack: Kotlin compiler plugin (IR-based extraction), a pure-Kotlin intermediate model (`kettle-model`,
  guarded by a `checkModelPurity` Gradle task with zero Scala/dotty compile-time dependency), a Scala3-tree
  mapper (`kettle-mapper`), a hand-built TASTY pickler (`kettle-tasty-emitter`, using `dotty.tools.tasty`'s
  format constants directly rather than a full dotc dependency), and a Gradle plugin
  (`KotlinCompilerPluginSupportPlugin`, id `dev.kettle`) wiring it all into a real build. Scala 3 versions
  3.3.8 (LTS floor) and 3.8.4 (latest) are both tested in CI; Kotlin is pinned at 2.4.0, all via configurable
  Gradle properties (`gradle.properties`) as of Phase 9.
- Two distinct generation paths by design:
    - **Kotlin → TASTY**: implemented as a Kotlin compiler plugin with full compiler/IR access during
      compilation (richer type fidelity than post-hoc bytecode reading) — **shipped in v1.0**
    - **Scala 2 → TASTY** (future): implemented as a post-hoc reader working only from `.class` files and
      Scala 2's pickled metadata — no compiler plugin involved — **not started**
- Real-world validation target: [Arrow](https://arrow-kt.io) — validated in Phase 8 (`Either`, `Option`,
  `Ior`, extension functions, generics-with-variance), with `Raise`/context-receiver APIs explicitly excluded
  from that validation pass (later partly addressed by Phase 10's context-parameter work, though `Raise`'s own
  DSL surface remains out of scope). `examples/arrow-showcase` is a maintained, real end-to-end demo.
- **This project's founding evidentiary discipline** ("measured, not assumed"): every new TASTY/JVM shape is
  verified against real dotc/scalac/kotlinc output (javap, TASTY byte dumps, tasty-query) before being
  implemented, and every requirement's tick requires rung-3 evidence (real kotlinc → real Kettle plugin → real
  scalac → real JVM execution), not typecheck-only success — this discipline caught real gaps early
  (FIDELITY-07/09/10/11/12/13, all found and fixed the same session they surfaced) and should continue into
  v1.1.
- **Multi-plan-requirements bookkeeping discipline** (a real past bug this project's own memory tracks): only
  a phase's designated CLOSING plan may mark that phase's requirement IDs `[x]` Complete — verified held
  across every multi-plan phase in v1.0 (3, 4, 5, 6, 8, 10).
- **Known non-blocking tech debt carried from v1.0** (see `.planning/milestones/v1.0-MILESTONE-AUDIT.md`):
  parameterized enum cases (`enum class Planet(val mass: Double)`) remain typecheck-only, not
  execution-proven (Phase 4); a documented pre-existing flaky multi-module parallel-test-execution race
  unrelated to Kettle's own code (Phase 3).
- **v1.1 speed decision** (user, 2026-09-03, "strasznie to wolno idzie"): Phases 14-17 verified on the FAST
  Scala 3 leg (3.8.4) only per phase, with the full both-legs (3.3.8 + 3.8.4) gate, regression guard, and
  showcase rebuilds batched into Phase 18 as a single milestone-wide gate — confirmed zero regressions
  (`.planning/milestones/v1.1-phases/18-milestone-validation/18-03-GATE-EVIDENCE.md`). This is a
  per-milestone speed lever, not a permanent relaxation of the "both legs at every phase close" discipline —
  re-evaluate its applicability for v1.2 rather than assuming it carries forward by default.
- **v1.1 "refuse more, ship less" precedent**: three requirements (INNER-01's secondary constructors,
  DEFARG-03's secondary-ctor defaults, and — most substantially — BOUNDS-01/BOUNDS-02 in full) shipped as a
  safe, located refusal rather than a forced implementation, after ground-truth measurement showed the full
  case was genuinely harder than expected. Confirmed to be an acceptable milestone outcome, not a failure —
  carry this precedent into v1.2 planning.
- **v1.1 milestone audit** (`.planning/milestones/v1.1-MILESTONE-AUDIT.md`): PASSED, 22/22 tickable
  requirements Validated, zero critical integration gaps, zero broken E2E flows.

## Constraints

- **Platform**: JVM only — both Kotlin and Scala compile to JVM bytecode
- **Kotlin generation approach**: Kotlin compiler plugin (full compiler/IR access), not bytecode-only reading
  — chosen for richer type fidelity; validated correct through v1.0
- **Scala 2 generation approach (future)**: `.class` file + Scala 2 pickled metadata only, no compiler plugin
- **Testing**: heavy emphasis on automated test coverage, per-feature test suites, rung-3 (real-execution, not
  typecheck-only) evidence for every requirement tick — explicit user directive, held throughout v1.0
- **Sequencing**: Kotlin → TASTY ships before Scala 2 → TASTY (Kotlin path now shipped; Scala 2 path not
  started)
- **Concurrent-Gradle-build hazard**: never run two full Gradle builds against the same non-worktree checkout
  concurrently — a real, repeatedly-observed hazard (documented at 08-05, 08-10) that shaped v1.0's fully
  sequential plan-execution ordering within each phase

## Key Decisions

| Decision                                                                   | Rationale                                                                                                               | Outcome   |
|----------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------|-----------|
| Kotlin path ships before Scala 2 path                                      | Kotlin compiler plugin has full compiler access, likely faster to reach high fidelity and prove the TASTY emission core | ✓ Good — v1.0 shipped Kotlin path only, validated against Arrow |
| Kotlin generation via compiler plugin, not bytecode-only                   | Full compiler/IR access enables broader feature fidelity (generics, sealed hierarchies, extension functions)            | ✓ Good |
| Scala 2 generation via `.class` + metadata only, no compiler plugin        | User's explicit architectural choice                                                                                    | — Pending (not started in v1.0) |
| Previous planning history discarded, fresh start                          | User chose to reset rather than carry forward prior artifacts                                                           | ✓ Good |
| Success measured by real Scala 3 project compiling against generated TASTY | Concrete, falsifiable acceptance test rather than unit-test-only validation                                             | ✓ Good — extended in-flight to require real JVM *execution*, not just compile, after early gaps (e.g. `MODULE$`) were found surviving typecheck-only tests |
| Method bodies emitted as body-less `DEFDEF`, runtime dispatches to kotlinc's own compiled bytecode (Phase 7) | Satisfies BODY-01/02's observable success criteria without building an expression/statement IR-to-TASTY translator | ✓ Good — no regressions found through Phase 10 |
| Kotlin function types map to the real `kotlin.jvm.functions.FunctionN` class, not a bridging shim (FIDELITY-07, Phase 8) | The Kotlin IR type name (`kotlin.FunctionN`) is a fictional marker; the real compiled JVM class is a genuine SAM interface Scala 3's own SAM conversion already handles | ✓ Good — dropped 239 of 241 measured coverage-ratchet refusals in one fix |
| CTXREC-01 targets a Scala 3 `using`-clause encoding, not the literal `Foo ?=> R` context-function-VALUE encoding (Phase 10) | Both were measured to erase to the identical JVM descriptor and support identical caller syntax (`given` auto-supply and explicit `using`); the `using` clause reuses EXT-01's existing PARAM/SPLITCLAUSE pickler machinery at a fraction of the cost | ✓ Good — confirmed by `ContextParameterGroundTruthTest`/`ContextParameterAcceptanceTest`, zero regressions |
| MIRROR-01 required zero new production Kettle code (Phase 10) | Scala 3's own typer synthesizes `Mirror` instances purely from a type's symbol shape (`isCase` + companion `apply`/`unapply` arity), which Kettle's existing DATA-01/SEALED-01..03 encoding already produces | ✓ Good — proven for monomorphic and generic case classes, flat and nested sealed hierarchies |
| Only a phase's designated closing plan may tick that phase's requirement IDs | A real past bug: an executor previously marked multi-plan requirements complete too early | ✓ Good — held across every multi-plan phase in v1.0 AND v1.1, verified at both milestone audits |
| Generic-constructor inference (GENINFER-02) pickles the primary constructor exactly like a generic method — a second, narrow exception to the pickler's Invariant-1 address-bookkeeping rule (Phase 16) | A Phase-11 measurement spike (GENINFER-01) produced a written GO verdict before any implementation; the exception is DEFDEF-local, structurally identical to an existing 08-06 exception | ✓ Good — zero golden-byte movement, zero regressions confirmed on both matrix legs at Phase 18 |
| Value classes erase to their underlying type everywhere in emitted TASTY ("erase-everywhere"), never surfaced as an `opaque type`/`AnyVal` (Phase 17) | Measured against a native Scala 3 `opaque type` comparison reference; erase-everywhere required zero pickler change and matched kotlinc's own real name-mangling behavior | ✓ Good — `Scala3TreePickler.kt` byte-identical across the whole phase, both matrix legs green |
| BOUNDS-01 (Phase 15) and BOUNDS-02 (Phase 16) deferred to v2 in full rather than fixed in-milestone | User explicitly chose refuse-and-defer over an in-scope fix for two separate, genuine architectural findings (a Kotlin↔Scala JVM erasure divergence; a TASTY tag-selection bug) — both against the default recommendation offered | ✓ Good — kept v1.1 shipping on schedule; both residuals are documented and located, not silent |
| Phases 14-17 verified fast-leg-only (Scala 3.8.4), both-legs (3.3.8+3.8.4) gate batched into Phase 18 | User's explicit "this is going too slowly" speed request; the milestone's one Invariant-1-adjacent change (GENINFER-02) was the main risk, and Phase 18's dedicated both-legs gate gives unambiguous regression attribution if anything broke | ✓ Good — zero 3.3.8-only regressions found, confirmed by real full-gate execution, not skipped |

---
*Last updated: 2026-09-04 — v1.2 milestone (Consumer-Side TASTY Generation) started*
