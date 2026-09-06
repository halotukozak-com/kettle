# Kettle

## What This Is

Kettle generates TASTY — Scala 3's typed AST serialization format — from Kotlin JVM libraries, via THREE
architecturally distinct paths: (1) a **Kotlin compiler plugin** with full compiler/IR access, for libraries
built with Kettle in their own build (shipped v1.0/v1.1); (2) a **consumer-side extraction front-end** that
reads an already-published, plain Kotlin `.class`+`@Metadata` jar with NO cooperation from the library author
and NO Kettle step in that jar's own build, delivered as a Gradle artifact-transform pre-step, not a scalac
plugin (shipped v1.2); and (3) a still-deferred **Scala 2 → TASTY** path. As of v1.2, the compiler-plugin path
covers case classes, sealed hierarchies, extension functions, enums, generics-with-variance, top-level
defs/properties, `Mirror`-based `derives` derivation, context parameters, default argument values,
`typealias`, interface delegation, inner classes, `@JvmInline value class`/unsigned primitives, and
named-argument/operator/nullable/delegated-property/visibility fidelity; the consumer-side path reconstructs
the same `kettle-model` IR from ASM+`@Metadata` alone and reuses the unchanged `kettle-mapper`/
`kettle-tasty-emitter` cores, layering the v1.1 fidelity surface on additively as reach allows. Both paths are
proven against a real-world library (Arrow) and end-to-end, real-scalac-compiled and real-JVM-executed on
both the Scala 3 LTS and latest matrix legs.

## Core Value

A Scala 3 project can add a Kotlin library as a dependency — whether built with Kettle (compiler-plugin path)
or simply published as a plain jar (consumer-side path, v1.2) — and `scalac` resolves and typechecks it
directly from Kettle-generated TASTY, with no Java-interop fallback needed. **Validated in v1.0** against
Arrow; **deepened in v1.1** — default arguments, value classes, generic-constructor inference, typealiases,
interface delegation, and inner classes now hold the same bar, on both Scala 3 matrix legs. **Extended in
v1.2** — the same bar now holds for a Kotlin library the user does NOT control the build of: one Gradle
plugin (`dev.kettle.consumer`) + one normal `implementation(...)` dependency is enough, validated against real
published `io.arrow-kt:arrow-core` with zero Kettle anywhere in Arrow's own build, plus a real two-kotlinc-
major version-skew slice (1.9.25 vs 2.4.0).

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

<details>
<summary>Previous milestone: v1.2 Consumer-Side TASTY Generation (shipped 2026-09-06)</summary>

**Goal:** Generate Kettle-quality TASTY from an already-published, plain Kotlin JVM artifact — `.class`
bytecode + Kotlin `@Metadata` — with NO cooperation from the library author and NO Kettle step in the
Kotlin build. A third TASTY-generation path alongside the shipped compiler-plugin path and the still-deferred
Scala 2 path.

**Delivered:**
- A feasibility spike (Phase 19, CSPIKE-01) measured both foundation blockers ground-truth (standalone-TASTY/
  `.class` pairing; metadata-version skew) before any construct-specific work — verdict: GO
- `kettle-metadata-frontend` (EXTRACT-01/02/03/05/06): a new extraction front-end reading `kotlin-metadata-jvm`
  + ASM, reconstructing the same `kettle-model` IR the IR-based front-end produces, proven byte-for-byte
  equivalent via a differential-equivalence harness against that IR-plugin oracle. `PermittedSubclasses` is
  captured but not yet consumed (honest partial — real Arrow's Java-8 bytecode carries no such attribute, so
  nothing forces consumption)
- Real, production `kettle-consumer` derived-jar assembler (DJAR-01/02/03/04): data classes, enums, and
  sealed hierarchies (Mirror-derivable, exhaustive matching) consumed from a plain published jar,
  deterministically and substitution-safe; signed-jar + multi-release-jar hygiene
- Extension functions, context parameters, and metadata-version-skew tolerance shipped as first-class
  consumer-path features (CPARITY-04/05, EXTRACT-04)
- A single Gradle plugin `dev.kettle.consumer` (DELIVER-01/02/03): one configuration block + normal
  `implementation(...)` → derived jars substituted automatically via a `@CacheableTransform` artifact
  transform, cached by (jar hash, Kettle version, Scala version) — no manual step
- The milestone's falsifiable acceptance bar (CVALID-01/02): real published `io.arrow-kt:arrow-core:2.2.3`
  (zero Kettle in Arrow's own build) compiles `-Werror` and executes on both Scala 3 matrix legs,
  `-Ycheck:all` clean both legs; a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0) consumed
  correctly, both legs
- The v1.1 fidelity surface layered onto the consumer path additively (CPARITY-06, "refuse more, ship less"):
  nullable types, operators, delegated properties, companion factories, default arguments, typealiases,
  interface delegation, inner classes (first real `$outer` synthesis on this path), value classes — every
  unreached construct a located skip-with-warning or IR-path-consistent refusal, never silent
- Zero pickler-boundary exception at Phases 23 and 24 (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
  `src/main` byte-unchanged) — a stricter bar than v1.1's

See `.planning/milestones/v1.2-ROADMAP.md`, `.planning/milestones/v1.2-REQUIREMENTS.md`,
`.planning/v1.2-MILESTONE-AUDIT.md`, and `.planning/MILESTONES.md` for the full archived record.

</details>

## Current Milestone: Planning v1.3

**Status:** v1.2 shipped 2026-09-06. Next milestone (v1.3) not yet formally scoped — run
`/gsd:new-milestone` to start its questioning/research/requirements/roadmap cycle.

**Starting brief** (corrected against v1.2's own locked finding — not a substitute for the milestone's own
questioning phase): `project_kettle_v1_2_intent` memory's original framing — "a consumer-side Scala 3
compiler plugin reading Kotlin `@Metadata` directly" — was v1.2's OWN pre-research ask, and v1.2's research
explicitly ruled it out: a dotc `PluginPhase` runs after the frontend has already fixed the classpath and
loaded dependency symbols, so it physically cannot inject the Kotlin dep's TASTY — exactly why v1.2 built a
Gradle artifact-transform pre-step instead (see the matching Key Decisions row below). That architectural
door is closed, not a v1.3 candidate. The natural, un-contradicted next step: **build-tool plugins beyond
Gradle** (sbt, Mill, scala-cli) driving the same, already build-tool-agnostic `kettle-consumer` headless
core, each via that tool's own dependency-resolution/pre-step hook — the same "derived jar substitution"
idea Gradle proved, in each tool's own idiom. Candidate carry-forwards to revisit: EXTRACT-02's
`PermittedSubclasses` (captured, unconsumed — revisit if a validation
target ever needs it); the frozen nested-plain-class `val` accessor-name gap (`Owner$Nested.name()` vs
kotlinc's `getName()`) found at v1.2 Phase 24, which is a shared-mapper/emitter choice, not a v1.2-front-end
gap.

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
- ✓ A written go/adjust-scope verdict for consumer-side TASTY generation, backed by ground-truth measurement
  of both foundation blockers — v1.2 (Phase 19, CSPIKE-01 — verdict: GO)
- ✓ Extraction front-end reconstructs the full core v1.0 declaration surface from `@Metadata` + ASM,
  proven byte-for-byte equivalent to the IR-plugin oracle via differential equivalence — v1.2 (Phase 20,
  EXTRACT-01/03/05/06)
- ✓ `.class` bytecode read (via ASM) for JVM-level facts `@Metadata` omits (erased descriptors, mangled
  names, `PermittedSubclasses`) — v1.2 (Phase 20, EXTRACT-02 — `PermittedSubclasses` captured, unconsumed;
  honest partial, see Current Milestone brief)
- ✓ Classes/interfaces/inheritance, generics-with-variance, objects/companions, top-level defs/properties
  consumed from a plain published jar, real scalac `-Werror` + real JVM execution, both legs — v1.2
  (Phase 20, CPARITY-01)
- ✓ Data classes, enums, sealed hierarchies consumed from a plain published jar as Scala 3 case
  classes/enums/exhaustive hierarchies — v1.2 (Phase 21, CPARITY-02/03)
- ✓ Derived-jar assembler: `.class` files copied out of the immutable dependency jar into a Kettle-owned
  work dir, driving the unchanged `RuntimeBackingPass`/`TastyAttributionPass`, deterministic and
  substitution-safe — v1.2 (Phase 21, DJAR-01/02/03)
- ✓ Metadata-version-skew tolerance (`readLenient`/`readStrict`) as a first-class feature — v1.2 (Phase 22,
  EXTRACT-04)
- ✓ Signed-jar and multi-release-jar hygiene in the derived-jar assembler — v1.2 (Phase 22, DJAR-04)
- ✓ Extension functions and context parameters consumed from a plain published jar resolve via Scala 3
  dot-syntax/`using` clauses and execute — v1.2 (Phase 22, CPARITY-04)
- ✓ `Mirror` derivation holds on the consumer path — v1.2 (Phase 22, CPARITY-05)
- ✓ A Scala 3 Gradle project adds Kettle with one configuration block and its Kotlin dependencies are
  automatically substituted with derived jars before `scalac` runs — v1.2 (Phase 23, DELIVER-01)
- ✓ Derived jars generated once per (jar content hash, Kettle version, Scala 3 version) and cached via
  Gradle's own transform cache — v1.2 (Phase 23, DELIVER-02)
- ✓ Headless `kettle-consumer` CLI invoked out-of-process by the Gradle transform with the right args and
  classpath — v1.2 (Phase 23, DELIVER-03)
- ✓ The v1.1 fidelity surface layered onto the consumer path additively; every unreached construct a
  located skip-with-warning + Java-interop fallback, never silent ("refuse more, ship less") — v1.2
  (Phase 24, CPARITY-06)
- ✓ Real published `io.arrow-kt:arrow-core:2.2.3`, zero Kettle in its own build, consumed as its own jars:
  compiles `-Werror`, executes `Either`/`Option`/`Ior`/extension-functions/variance, both legs,
  `-Ycheck:all` both legs — v1.2 (Phase 24, CVALID-01)
- ✓ Two real kotlinc majors (1.9.25, 2.4.0) — version-skew slice consumed correctly, both legs,
  `-Ycheck:all` both legs — v1.2 (Phase 24, CVALID-02)

### Active

None — v1.3 not yet scoped. Run `/gsd:new-milestone` (see `## Current Milestone: Planning v1.3` above for
the starting brief).

### Deferred to v2/v1.3 (from v1.1/v1.2, explicit user decisions — not oversights)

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
- EXTRACT-02's `PermittedSubclasses` remains captured-but-unconsumed (v1.2 Phase 20) — real Arrow's Java-8
  bytecode carries no such attribute, so nothing in v1.2's own acceptance bar forced consumption; revisit if
  a future validation target needs it
- The nested-plain-class (non-`data`) `val` property accessor-name gap (`Owner$Nested.name()` emitted vs
  kotlinc's real `getName()`) found at v1.2 Phase 24 — a frozen shared-mapper/emitter naming choice,
  confirmed orthogonal to metadata-version skew; no v1.2 construct verdict depends on it, closing it is a
  future shared-mapper change
- Inner class of a generic outer, on the consumer path (v1.2 Phase 24) — located skip, Java-interop fallback
- Value class in a generic position (`List<UserId>`), `class X : Interface<Concrete>` (`APPLIEDtpt`/162) on
  the consumer path (v1.2 Phase 24) — refused, matching the pre-existing IR-plugin path's own limits, not a
  new gap
- DELIVER-02's "a dependency-version bump invalidates exactly the right targets under Zinc/Bloop incremental
  compilation" proven only at transform-cache-invalidation granularity, never Zinc per-file granularity
  (v1.2 Phase 23, non-blocking — the narrower REQUIREMENTS.md wording is satisfied)

### Out of Scope

- Scala 2 → TASTY generation (`.class` + Scala 2 pickled metadata reader, no compiler plugin) — still deferred
  until further Kotlin-path coverage lands; sequencing choice, not a rejection (unchanged from v1.0/v1.1/v1.2)
- `.klib` (Kotlin/Native / Multiplatform container format) as a v1.2 input — a genuinely separate binary
  format/problem; v1.2's committed scope was `.class` + `kotlin-metadata-jvm` (the JVM domain) only. Remains
  a stretch goal for a later milestone, not settled scope.
- Build-tool plugins beyond Gradle (Mill, sbt, scala-cli) driving `kettle-consumer` — the headless core is
  already decoupled from Gradle by design, but wiring a second build tool was explicitly deferred past v1.2;
  candidate v1.3+ scope (see `## Current Milestone: Planning v1.3` above)
- A consumer-side Scala 3 **compiler plugin** reading Kotlin `@Metadata` directly (v1.2's own original,
  pre-research ask) — NOT a v1.3 candidate, a closed architectural door: v1.2's research measured that a
  dotc `PluginPhase` runs after the frontend has already fixed the classpath and loaded dependency symbols,
  so it physically cannot inject the Kotlin dep's TASTY at that point. This is why v1.2 built a Gradle
  artifact-transform pre-step instead; the same physical constraint applies to any Scala 3 compiler
  regardless of build tool, so this path stays closed unless dotc itself gains a different extension point.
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
- **v1.2 shipped 2026-09-06** — 6 phases (19-24), 36 plans, ~86,500 lines of Kotlin/Scala across 8 modules
  (up from ~61,700 at v1.1 close) — two new production modules, `kettle-metadata-frontend` and
  `kettle-consumer`, plus consumer-path additions to `kettle-gradle-plugin`; 517 files changed,
  +50,799/-2,024 lines, 177 commits since v1.1. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
  `src/main` byte-unchanged the whole milestone except one pre-blessed exception (Phase 22, extension-
  operator-alias routing). See `.planning/MILESTONES.md` for the full shipped summary and
  `.planning/milestones/v1.0-ROADMAP.md`/`v1.0-REQUIREMENTS.md`/`v1.1-ROADMAP.md`/`v1.1-REQUIREMENTS.md`/
  `v1.2-ROADMAP.md`/`v1.2-REQUIREMENTS.md` for the archived phase-by-phase records.
- Tech stack: Kotlin compiler plugin (IR-based extraction) for the compiler-plugin path; a new
  `kettle-metadata-frontend` (`kotlin-metadata-jvm` + ASM, no kotlinc dependency) for the consumer-side path
  as of v1.2 — both feed the same pure-Kotlin intermediate model (`kettle-model`, guarded by
  `checkModelPurity`), the same Scala3-tree mapper (`kettle-mapper`), and the same hand-built TASTY pickler
  (`kettle-tasty-emitter`, using `dotty.tools.tasty`'s format constants directly). Delivery: a Gradle plugin
  (`KotlinCompilerPluginSupportPlugin`, id `dev.kettle`) for the compiler-plugin path; a second Gradle plugin
  (`dev.kettle.consumer`, a `@CacheableTransform` artifact transform, NOT a scalac plugin) for the
  consumer-side path, both in `kettle-gradle-plugin`. Scala 3 versions 3.3.8 (LTS floor) and 3.8.4 (latest)
  are both tested in CI; Kotlin is pinned at 2.4.0 for the compiler-plugin path, with a real kotlinc 1.9.25
  also exercised for the consumer-side path's version-skew validation (v1.2 Phase 24) — all via configurable
  Gradle properties.
- Three distinct generation paths by design:
    - **Kotlin → TASTY, compiler-plugin path**: full compiler/IR access during compilation, for libraries
      built with Kettle in their own build — **shipped in v1.0/v1.1**
    - **Kotlin → TASTY, consumer-side path**: reads an already-published, plain `.class`+`@Metadata` jar, no
      cooperation from the library author, no Kettle step in that jar's build, delivered as a Gradle
      artifact-transform pre-step — **shipped in v1.2**
    - **Scala 2 → TASTY** (future): implemented as a post-hoc reader working only from `.class` files and
      Scala 2's pickled metadata — no compiler plugin involved — **not started**
- Real-world validation target: [Arrow](https://arrow-kt.io) — validated in Phase 8 (compiler-plugin path:
  `Either`, `Option`, `Ior`, extension functions, generics-with-variance) and again in v1.2 Phase 24
  (consumer-side path: the same core surface consumed from real published `io.arrow-kt:arrow-core:2.2.3`
  jars with zero Kettle in Arrow's own build). `Raise`/context-receiver APIs explicitly excluded from both
  validation passes. `examples/arrow-showcase` is a maintained, real end-to-end demo of the compiler-plugin
  path.
- **This project's founding evidentiary discipline** ("measured, not assumed"): every new TASTY/JVM shape is
  verified against real dotc/scalac/kotlinc output before being implemented, and every requirement's tick
  requires rung-3 evidence (real kotlinc/plain-jar → real Kettle mechanism → real scalac → real JVM
  execution), not typecheck-only success — held through v1.0, v1.1, and v1.2.
- **Multi-plan-requirements bookkeeping discipline** (a real past bug this project's own memory tracks): only
  a phase's designated CLOSING plan may mark that phase's requirement IDs `[x]` Complete — verified held
  across every multi-plan phase in v1.0, v1.1, AND v1.2 (`gsd-tools` itself corrupted STATE.md/ROADMAP.md on
  every v1.2 phase close; hand-verification before each commit caught and reverted it every time).
- **Known non-blocking tech debt carried from v1.0** (see `.planning/milestones/v1.0-MILESTONE-AUDIT.md`):
  parameterized enum cases (`enum class Planet(val mass: Double)`) remain typecheck-only, not
  execution-proven (Phase 4); a documented pre-existing flaky multi-module parallel-test-execution race
  unrelated to Kettle's own code (Phase 3).
- **v1.1 speed decision** (user, 2026-09-03, "strasznie to wolno idzie"): Phases 14-17 verified on the FAST
  Scala 3 leg (3.8.4) only per phase, with the full both-legs gate batched into Phase 18. **Re-evaluated for
  v1.2: not carried forward** — every v1.2 phase ran the full both-legs gate at its own close (23-05,
  24-07), a stricter-than-v1.1 discipline that held without a speed complaint this milestone.
- **v1.1/v1.2 "refuse more, ship less" precedent**: v1.1 shipped BOUNDS-01/BOUNDS-02 and two constructor
  cases as safe, located refusals rather than forced implementations. v1.2 extended this explicitly to
  CPARITY-06 alone (the v1.1-fidelity-reach requirement) — a bounded set of REFUSED/LOCATED-SKIP cases, all
  matching the pre-existing IR-plugin path's own limits — while requiring CVALID-01's core Arrow surface to
  clear the bar in full, no exceptions. Confirmed an acceptable, precedented milestone-closing pattern when
  scoped this way — carry into v1.3 planning with the same care about which requirement it may apply to.
- **v1.1 milestone audit** (`.planning/milestones/v1.1-MILESTONE-AUDIT.md`): PASSED, 22/22 tickable
  requirements Validated, zero critical integration gaps, zero broken E2E flows.
- **v1.2 milestone audit** (`.planning/v1.2-MILESTONE-AUDIT.md`, to be archived to
  `.planning/milestones/v1.2-MILESTONE-AUDIT.md`): PASSED, 22/22 requirements Validated, zero critical
  integration gaps, zero broken E2E flows, all 4 ROADMAP cross-cutting success criteria met with quoted
  per-leg evidence.

## Constraints

- **Platform**: JVM only — both Kotlin and Scala compile to JVM bytecode
- **Kotlin generation, compiler-plugin path**: full compiler/IR access — chosen for richer type fidelity;
  validated correct through v1.0/v1.1
- **Kotlin generation, consumer-side path (v1.2)**: `.class` bytecode + `@Metadata` only, via ASM +
  `kotlin-metadata-jvm`, no kotlinc dependency — feeds the same `kettle-model` the IR path produces
- **Scala 2 generation approach (future)**: `.class` file + Scala 2 pickled metadata only, no compiler plugin
- **Testing**: heavy emphasis on automated test coverage, per-feature test suites, rung-3 (real-execution, not
  typecheck-only) evidence for every requirement tick — explicit user directive, held throughout v1.0/v1.1/v1.2
- **Sequencing**: Kotlin → TASTY (compiler-plugin path, then consumer-side path) ships before Scala 2 → TASTY
  (both Kotlin paths now shipped; Scala 2 path not started)
- **Concurrent-Gradle-build hazard**: never run two full Gradle builds against the same non-worktree checkout
  concurrently — a real, repeatedly-observed hazard (documented at 08-05, 08-10, and every v1.2 phase close)
  that shaped fully sequential plan-execution ordering within each phase, doubly important for phases whose
  own tests run nested `GradleRunner` builds (v1.2 Phases 23-24)

## Key Decisions

| Decision                                                                   | Rationale                                                                                                               | Outcome   |
|----------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------|-----------|
| Kotlin path ships before Scala 2 path                                      | Kotlin compiler plugin has full compiler access, likely faster to reach high fidelity and prove the TASTY emission core | ✓ Good — v1.0 shipped Kotlin path only, validated against Arrow |
| Kotlin generation via compiler plugin, not bytecode-only                   | Full compiler/IR access enables broader feature fidelity (generics, sealed hierarchies, extension functions)            | ✓ Good |
| Scala 2 generation via `.class` + metadata only, no compiler plugin        | User's explicit architectural choice                                                                                    | — Pending (not started through v1.2) |
| Previous planning history discarded, fresh start                          | User chose to reset rather than carry forward prior artifacts                                                           | ✓ Good |
| Success measured by real Scala 3 project compiling against generated TASTY | Concrete, falsifiable acceptance test rather than unit-test-only validation                                             | ✓ Good — extended in-flight to require real JVM *execution*, not just compile, after early gaps (e.g. `MODULE$`) were found surviving typecheck-only tests |
| Method bodies emitted as body-less `DEFDEF`, runtime dispatches to kotlinc's own compiled bytecode (Phase 7) | Satisfies BODY-01/02's observable success criteria without building an expression/statement IR-to-TASTY translator | ✓ Good — no regressions found through Phase 10 |
| Kotlin function types map to the real `kotlin.jvm.functions.FunctionN` class, not a bridging shim (FIDELITY-07, Phase 8) | The Kotlin IR type name (`kotlin.FunctionN`) is a fictional marker; the real compiled JVM class is a genuine SAM interface Scala 3's own SAM conversion already handles | ✓ Good — dropped 239 of 241 measured coverage-ratchet refusals in one fix |
| CTXREC-01 targets a Scala 3 `using`-clause encoding, not the literal `Foo ?=> R` context-function-VALUE encoding (Phase 10) | Both were measured to erase to the identical JVM descriptor and support identical caller syntax (`given` auto-supply and explicit `using`); the `using` clause reuses EXT-01's existing PARAM/SPLITCLAUSE pickler machinery at a fraction of the cost | ✓ Good — confirmed by `ContextParameterGroundTruthTest`/`ContextParameterAcceptanceTest`, zero regressions |
| MIRROR-01 required zero new production Kettle code (Phase 10) | Scala 3's own typer synthesizes `Mirror` instances purely from a type's symbol shape (`isCase` + companion `apply`/`unapply` arity), which Kettle's existing DATA-01/SEALED-01..03 encoding already produces | ✓ Good — proven for monomorphic and generic case classes, flat and nested sealed hierarchies |
| Only a phase's designated closing plan may tick that phase's requirement IDs | A real past bug: an executor previously marked multi-plan requirements complete too early | ✓ Good — held across every multi-plan phase in v1.0, v1.1, AND v1.2, verified at all milestone audits |
| Generic-constructor inference (GENINFER-02) pickles the primary constructor exactly like a generic method — a second, narrow exception to the pickler's Invariant-1 address-bookkeeping rule (Phase 16) | A Phase-11 measurement spike (GENINFER-01) produced a written GO verdict before any implementation; the exception is DEFDEF-local, structurally identical to an existing 08-06 exception | ✓ Good — zero golden-byte movement, zero regressions confirmed on both matrix legs at Phase 18 |
| Value classes erase to their underlying type everywhere in emitted TASTY ("erase-everywhere"), never surfaced as an `opaque type`/`AnyVal` (Phase 17) | Measured against a native Scala 3 `opaque type` comparison reference; erase-everywhere required zero pickler change and matched kotlinc's own real name-mangling behavior | ✓ Good — `Scala3TreePickler.kt` byte-identical across the whole phase, both matrix legs green |
| BOUNDS-01 (Phase 15) and BOUNDS-02 (Phase 16) deferred to v2 in full rather than fixed in-milestone | User explicitly chose refuse-and-defer over an in-scope fix for two separate, genuine architectural findings (a Kotlin↔Scala JVM erasure divergence; a TASTY tag-selection bug) — both against the default recommendation offered | ✓ Good — kept v1.1 shipping on schedule; both residuals are documented and located, not silent |
| Phases 14-17 verified fast-leg-only (Scala 3.8.4), both-legs (3.3.8+3.8.4) gate batched into Phase 18 | User's explicit "this is going too slowly" speed request; the milestone's one Invariant-1-adjacent change (GENINFER-02) was the main risk, and Phase 18's dedicated both-legs gate gives unambiguous regression attribution if anything broke | ✓ Good — zero 3.3.8-only regressions found, confirmed by real full-gate execution, not skipped |
| v1.2 delivery is a Gradle artifact transform, explicitly NOT a Scala 3 compiler plugin (locked scope, 2026-09-04 research) | A dotc `PluginPhase` runs after the frontend has already fixed the classpath and loaded dependency symbols — it physically cannot inject the Kotlin dep's TASTY at that point; a plugin would also drag `kotlin-metadata-jvm`/ASM into dotc and force a fragile per-binary-version dotc dependency | ✓ Good — `KettleDerivedJarTransform` + `dev.kettle.consumer` plugin proven end-to-end against real Arrow, both legs (Phase 23/24) |
| v1.2's extraction front-end reuses `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` unchanged, rather than building a parallel IR (locked scope, 2026-09-04) | The target-shape/erase decisions in the mapper are front-end-agnostic; reusing the pickler+backing cores meant only the extraction front-end (`kettle-metadata-frontend`) and delivery mechanism (`kettle-consumer`, Gradle transform) were genuinely new | ✓ Good — `src/main` in the three frozen modules byte-unchanged the whole milestone except one pre-blessed Phase-22 exception; a `DifferentialEquivalenceTest`-style harness proved structural equality against the IR-plugin oracle at every phase |
| v1.2 Phase 24's CPARITY-06 closed via "refuse more, ship less" while CVALID-01's core Arrow surface was required to clear in full, no exceptions | Distinguishing the milestone's falsifiable acceptance bar (Arrow, the real-world validation target) from the reach-as-allowed v1.1-fidelity layer let the milestone ship on schedule without softening its actual bar | ✓ Good — CVALID-01 exceeded its own bar (`-Ycheck:all` on both legs, not just the required one), while CPARITY-06's bounded refusals all matched pre-existing IR-path limits, introducing no new gap |

---
*Last updated: 2026-09-06 — v1.2 milestone (Consumer-Side TASTY Generation) shipped, 22/22 requirements
Validated; v1.3 not yet scoped*
