# Kettle

## What This Is

Kettle is a Kotlin compiler plugin (with a Scala 2 counterpart still planned, not yet started) that generates
TASTY — Scala 3's typed AST serialization format — from compiled Kotlin libraries. This lets Scala 3 projects
depend on Kotlin JVM libraries with full native language fidelity instead of falling back to lossy plain-Java
interop. As of v1.0, this is shipped and proven against a real-world library (Arrow): case classes, sealed
hierarchies, extension functions, enums, generics-with-variance, top-level defs/properties, `Mirror`-based
`derives` typeclass derivation, and Kotlin context parameters via Scala 3 `using` clauses all work end-to-end,
real-scalac-compiled and real-JVM-executed.

## Core Value

A Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac` resolves and
typechecks it directly from the generated TASTY — extension methods, data classes, sealed class hierarchies,
`Mirror` derivation, and context parameters behave as if they were native Scala 3 constructs, with no
Java-interop fallback needed. **Validated in v1.0**, including against a real, non-trivial library (Arrow),
not just synthetic examples.

## Current Milestone: v1.1 Extended Kotlin Fidelity

**Goal:** Deepen Kotlin→Scala 3 TASTY fidelity — finish the partial features, add genuinely new language
constructs, and fix the one architectural gap blocking generic-constructor type inference.

**Target features:**
- Finish default argument *values* (FIDELITY-01) — non-trailing defaults, constructor/`copy()` parameters,
  abstract members (trailing-suffix run already ships)
- Full `@JvmInline value class` / unsigned primitive support (FUTURE-05/06) — real name mangling, box/unbox,
  `constructor-impl` awareness (currently only safely refused)
- Generic-constructor type-argument inference (FEATURE-PARITY row 27) — cross-scope address-based symbol
  sharing in the pickler so `Box(x)` / `new Box(x)` infer `T` (currently only `new Box[T](x)` works)
- New constructs: `typealias` → Scala 3 `type` alias; interface delegation (`class X : Y by z`); `inner class`
  with outer reference; complex/named type-parameter bounds (`where T : A, T : B`)
- Retroactively formalize the 2026-08-29 post-v1.0 gap-closure work (FIDELITY-02..06, FUTURE-07/10/11,
  mutable `var` properties) as tracked, Validated v1.1 requirements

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
- ✓ Named arguments resolve against Kettle-emitted TASTY parameter names — post-v1.0 2026-08-29 (FIDELITY-01,
  zero production code; to be formalized in v1.1)
- ✓ Operator overloading (`operator fun`) gets a real executable Scala-callable symbolic alias — post-v1.0
  2026-08-29 (FIDELITY-02; to be formalized in v1.1)
- ✓ Nullable types: reference types map to plain `T`, nullable primitives box to their real wrapper — post-v1.0
  2026-08-29 (FIDELITY-03; to be formalized in v1.1)
- ✓ Delegated properties (`by lazy`, custom delegate), `val` and `var` — post-v1.0 2026-08-29 (FIDELITY-04;
  to be formalized in v1.1)
- ✓ Companion factory patterns (`companion object { operator fun invoke }`) → factory call site — post-v1.0
  2026-08-29 (FIDELITY-05; to be formalized in v1.1)
- ✓ `internal` visibility excluded from the emitted TASTY surface — post-v1.0 2026-08-29 (FIDELITY-06, zero
  production code; to be formalized in v1.1)
- ✓ Function literals with receiver — functional half (receiver as leading positional param) — post-v1.0
  2026-08-29 (FUTURE-07; to be formalized in v1.1)
- ✓ Callable/property references used as a function type — post-v1.0 2026-08-29 (FUTURE-10 function-type half,
  zero production code; to be formalized in v1.1)
- ✓ Functional interfaces (`fun interface`, SAM) → automatic Scala 3 lambda conversion — post-v1.0 2026-08-29
  (FUTURE-11, zero production code; to be formalized in v1.1)
- ✓ Mutable class-body `var` properties readable and writable from Scala — post-v1.0 2026-08-29 (to be
  formalized in v1.1)

### Active

v1.1 committed scope (see `## Current Milestone` above; `.planning/REQUIREMENTS.md` once the roadmap is built):

- [ ] Default argument *values* — full: non-trailing defaults, constructor/`copy()` parameters, abstract
  members (FIDELITY-01; trailing-suffix run already ships)
- [ ] Full `@JvmInline value class` / unsigned primitive support — name mangling, box/unbox (FUTURE-05/06;
  currently only safely refused)
- [ ] Generic-constructor type-argument inference — cross-scope address-based symbol sharing in the pickler
  (FEATURE-PARITY row 27; currently only `new Box[T](x)` works)
- [ ] `typealias` → Scala 3 `type` alias in emitted TASTY
- [ ] Interface delegation (`class X : Y by z`) → forwarding members
- [ ] `inner class` with outer-instance reference
- [ ] Complex / named type-parameter bounds (`where T : A, T : B`)

### Out of Scope

- Scala 2 → TASTY generation (`.class` + Scala 2 pickled metadata reader, no compiler plugin) — still deferred
  until further Kotlin-path coverage lands; sequencing choice, not a rejection (unchanged from v1.0)
- **Kotlin binary → TASTY generation, consumer-side, no compiler plugin required from the library author**
  (read a prebuilt `.class` + Kotlin `@Metadata`/`kotlin-metadata-jvm`, generate TASTY locally) — requested
  2026-09-02, deferred to a NEW milestone (**v1.2**) after v1.1 ships, via `/gsd:new-milestone` with its own
  research/requirements/roadmap. A third, architecturally distinct TASTY-generation path alongside the
  shipped compiler-plugin path and the still-deferred Scala 2 path — comparable in scope to the latter, not
  a v1.1 fidelity phase. Scope call already made: start `.class` + `kotlin-metadata-jvm` only (same JVM
  domain, reuses `kettle-mapper`/`kettle-tasty-emitter`, only the extraction front-end changes); `.klib`
  (Kotlin/Native/Multiplatform's own container format) is a separate, larger problem — stretch goal for a
  later v1.2 phase, not its foundation.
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
  See `.planning/MILESTONES.md` for the full shipped summary and `.planning/milestones/v1.0-ROADMAP.md`/
  `v1.0-REQUIREMENTS.md` for the archived phase-by-phase record.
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
- **Known non-blocking tech debt carried into v1.1 planning** (see `.planning/v1.0-MILESTONE-AUDIT.md` /
  `.planning/milestones/v1.0-MILESTONE-AUDIT.md`): parameterized enum cases (`enum class Planet(val mass:
  Double)`) remain typecheck-only, not execution-proven (Phase 4); a documented pre-existing flaky
  multi-module parallel-test-execution race unrelated to Kettle's own code (Phase 3).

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
| Only a phase's designated closing plan may tick that phase's requirement IDs | A real past bug: an executor previously marked multi-plan requirements complete too early | ✓ Good — held across every multi-plan phase in v1.0, verified at milestone audit |

---
*Last updated: 2026-08-29 — v1.1 milestone (Extended Kotlin Fidelity) started*
