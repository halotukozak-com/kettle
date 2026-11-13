# Roadmap: Kettle

## Overview

Kettle builds a Kotlin compiler plugin that emits Scala 3 TASTY, letting a Scala 3 project depend on a Kotlin library
with native fidelity. Because no public TASTY writer exists, the journey starts by proving a verification harness and a
standalone emitter can each be trusted in isolation, then builds a Kotlin IR pipeline through progressively harder
mappings (core types, data classes, sealed hierarchies, extension functions, method bodies), and closes with a
real-world stress test against Arrow — the project's own stated acceptance bar.

## Phases

**Phase Numbering:**

- Integer phases (1, 2, 3): Planned milestone work
- Decimal phases (2.1, 2.2): Urgent insertions (marked with INSERTED)

Decimal phases appear between their surrounding integers in numeric order.

- [x] **Phase 1: Foundation & Test Harness** - Module scaffolding and a three-tier verification harness (structural,
  semantic-diff, real-scalac round trip) proven against a placeholder artifact
- [x] **Phase 2: TASTY Emitter Core** - A standalone pickler that turns a hand-built class tree model into TASTY a real
  Scala 3 compiler accepts, before any Kotlin IR is involved (completed 2026-08-02)
- [x] **Phase 3: Kotlin IR Extraction & Core Type Mapping** - First full vertical slice: plugin hook, IR extraction,
  mapper, and Gradle wiring for classes, generics/variance, objects, and top-level defs (completed 2026-08-15)
- [x] **Phase 4: Data Classes & Enums** - Kotlin data classes and enum classes translate into genuine Scala 3 case
  classes and enums (8/8 originally-planned plans executed 2026-08-19, plus a 5-plan gap-closure round 04-09..04-13 for
  runtime backing, completed 2026-08-24 — see 04-13-SUMMARY.md; DATA-01/DATA-02 both Complete in REQUIREMENTS.md)
  (completed 2026-08-24)
- [x] **Phase 5: Sealed Hierarchies** - Two-pass whole-module discovery so multi-file, nested Kotlin sealed hierarchies
  (completed 2026-08-25)
  stay exhaustiveness-checkable in Scala 3
- [x] **Phase 6: Extension Functions & Objects** - Kotlin extension functions become Scala 3 extension methods,
  (completed 2026-08-26)
  importable together without ambiguity
- [x] **Phase 7: Method-Body IR Translation** - Real control-flow translation (if/when/calls) so method bodies behave
  (completed 2026-08-27)
  correctly at runtime, not just typecheck
- [x] **Phase 8: Arrow Real-World Validation** - End-to-end validation against Arrow's stable surface, proving the core
  value proposition against a real library (completed 2026-08-28)
- [x] **Phase 9: Configurable Scala & Kotlin Versions** - Scala 3 and Kotlin versions are Gradle properties, not
  hardcoded, with CI matrix generation, a hardcode guard, and the EXT-02 SIP-54 floor revisit (completed 2026-08-28)
- [x] **Phase 10: Context Receivers & Mirror Support** - Kotlin context parameters translate into a leading Scala 3
  `using` clause, and Kettle-emitted data classes/sealed hierarchies get real Scala 3 `Mirror` instances usable by
  `derives`-based typeclass derivation (completed 2026-08-28)

## Phase Details

### Phase 1: Foundation & Test Harness

**Goal**: A developer can trust that any TASTY Kettle emits later can be verified three ways (structural parse, semantic
diff, real-compiler round trip), and the project is scaffolded into modules with no compiler-dependency leaks. **Depends
on**: Nothing (first phase)
**Requirements**: INFRA-01, INFRA-02, INFRA-03, INFRA-04 **Success Criteria** (what must be TRUE):

1. CI pipeline compiles Kettle against a pinned Kotlin version and both a pinned minimum (LTS-floor) and latest Scala 3
   version on every run
2. Developer can load an emitted (placeholder) TASTY file with `tasty-query` and inspect its semantic model in a test
3. Developer can run a real `scalac` compile-and-execute round trip against a hand-written Scala 3 consumer file and get
   a meaningful pass/fail result
4. Project is scaffolded as separate modules (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
   `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`), with `kettle-model` having zero compiler
   dependencies **Plans**: 5/5 plans executed

Plans:

- [x] 01-01-PLAN.md — Six-module Gradle scaffold on pinned Gradle 9.6.1 + version catalog, with an automated
  kettle-model dependency-purity guard (wave 1)
- [x] 01-02-PLAN.md — Classloader-isolated in-process Scala 3 oracle (dotc Driver) + placeholder fixture source (wave 2)
- [x] 01-03-PLAN.md — tasty-query read-back: TastyInspector + semantic-model assertions on emitted TASTY (wave 3)
- [x] 01-04-PLAN.md — Real compiler round trip: compile a Scala 3 consumer against emitted output, execute it, assert
  the runtime value (wave 3)
- [x] 01-05-PLAN.md — Two-leg Scala 3 version matrix CI (3.3.8 LTS floor / 3.8.4 latest) + README (wave 4)

### Phase 2: TASTY Emitter Core

**Goal**: The TASTY-writing core works and is provable standalone, using hand-built fixtures, before the Kotlin-reading
side needs to be trusted. **Depends on**: Phase 1 **Requirements**: EMIT-01, EMIT-02, EMIT-03 **Success Criteria** (what
must be TRUE):

1. A hand-built minimal class tree model pickles into TASTY bytes that a real Scala 3 compiler accepts as a classpath
   dependency
2. Emitted TASTY resolves external stdlib references (`scala.Any`, `scala.Product`, etc.) via read-only `tasty-query`
   lookup against a real `scala3-library` jar, not hand-encoded shapes
3. The emitter targets one documented, fixed minimum Scala 3 TASTY minor version **Plans**: 5/5 plans complete

Plans:

- [x] 02-01-PLAN.md — Phase 2 test harness, four TASTY ground-truth facts, and the minimal tree model (wave 1)
- [x] 02-02-PLAN.md — TASTY container: pinned 28.3-0 header, name table, UUID section assembly, companion-class TASTY
  attributes (wave 2)
- [x] 02-03-PLAN.md — EMIT-02 stdlib symbol resolution via read-only tasty-query lookup against a real scala3-library
  (wave 2)
- [x] 02-04-PLAN.md — The tree pickler: MinimalClassDef into an ASTs section, plus the TastyEmitter facade that writes
  .tasty + .class (wave 3)
- [x] 02-05-PLAN.md — Acceptance: real-compiler compile-and-execute round trip on both matrix legs, TASTY-is-really-read
  discriminator, version documentation (wave 4)

### Phase 3: Kotlin IR Extraction & Core Type Mapping

**Goal**: The full pipeline — Kotlin compiler plugin, IR extraction, mapper, emitter, Gradle wiring — works end-to-end
for the cleanest, most mechanical Kotlin constructs. **Depends on**: Phase 2 **Requirements**: TYPE-01, TYPE-02,
TYPE-03, TYPE-04, TYPE-05 **Success Criteria** (what must be TRUE):

1. Running a Gradle build on a Kotlin module with the plugin applied produces a `.tasty` file alongside the normal
   `.class` output
2. A Kotlin class/interface with inheritance appears in emitted TASTY with correct supertype linkage, consumable from
   Scala 3
3. A Kotlin generic class with `in`/`out` variance appears with matching `-`/`+` variance in emitted TASTY
4. A top-level Kotlin function/property is callable from Scala 3 without an exposed wrapper class
5. A Kotlin object/companion object appears as a Scala object with correct companion linkage **Plans**: 10/10 plans
   complete

Plans:

- [x] 03-01-PLAN.md — Ground-truth scalac shapes, grammar-driven AST decoder, additive name-table entries (wave 1)
- [x] 03-02-PLAN.md — Kotlin-neutral intermediate model + target-shaped Scala 3 tree model in kettle-model (wave 1)
- [x] 03-03-PLAN.md — General class/trait tree pickler: multi-parent, generics/variance, members (wave 2)
- [x] 03-04-PLAN.md — Kotlin compiler plugin registration + IrModuleFragment -> KModule extraction (wave 2)
- [x] 03-05-PLAN.md — Pickler support for objects/companions and the $package top-level facade (wave 3)
- [x] 03-06-PLAN.md — kettle-mapper: KModule -> Scala3SourceUnit, with diagnostics for unrepresentable shapes (wave 3)
- [x] 03-07-PLAN.md — Wire mapper + emitter + class-file attribution into the compiler plugin's real callback (wave 4)
- [x] 03-08-PLAN.md — Real-scalac acceptance for TYPE-02..05 from real Kotlin source (wave 5)
- [x] 03-09-PLAN.md — kettle-gradle-plugin: KotlinCompilerPluginSupportPlugin + build-local publish repo (wave 6)
- [x] 03-10-PLAN.md — TYPE-01 acceptance: a real GradleRunner build emits .tasty beside .class (wave 7)

### Phase 4: Data Classes & Enums

**Goal**: Kotlin data classes and enum classes translate into shapes indistinguishable in use from native Scala 3 case
classes and enums. **Depends on**: Phase 3 **Requirements**: DATA-01, DATA-02 **Success Criteria** (what must be TRUE):

1. A Kotlin data class is usable from Scala 3 as a genuine case class — `copy`/`equals`/`hashCode`/`unapply` all behave
   correctly, not just structurally present
2. A Kotlin enum class is usable from Scala 3 as a genuine Scala 3 `enum`
   **Plans**: 13/13 plans complete — 8/8 originally-planned plans (04-01..04-08, executed 2026-08-19)
   plus the 5-plan gap-closure round for runtime backing (04-09..04-13, completed 2026-08-24 — see 04-13-SUMMARY.md).
   DATA-01/DATA-02 both `[x]` Complete in REQUIREMENTS.md.

### Phase 5: Sealed Hierarchies

**Goal**: Kotlin sealed class/interface hierarchies, including nested and multi-file ones, are exhaustively
pattern-matchable from Scala 3 at every level. **Depends on**: Phase 4 **Requirements**: SEALED-01, SEALED-02, SEALED-03
**Success Criteria** (what must be TRUE):

1. A Kotlin sealed class/interface is represented as a Scala 3 sealed trait + case-class hierarchy (never a Scala 3
   `enum`)
2. Subclasses of a sealed hierarchy declared across multiple files within the same module are all discovered before
   TASTY emission (two-pass whole-module analysis, not per-file)
3. A Scala 3 `match` over a nested/multi-level Kotlin sealed hierarchy is exhaustiveness-checked correctly at every
   level, not just the root **Plans**: 6 plans in 4 waves

Plans:

- [x] 05-01-PLAN.md — Real-scalac ground truth: sealed trait / sealed abstract class flag order, class-shaped and
  object-shaped `@Child` arguments, multi-level direct-children-only scoping (wave 1, measurement only)
- [x] 05-02-PLAN.md — `KClassDecl.isSealed`/`sealedSubclasses` + `IrModuleExtractor` reading `IrClass.sealedSubclasses`,
  with a real multi-file discovery test (wave 1)
- [x] 05-03-PLAN.md — `Scala3Annotation` type/term argument shapes, pickler `@Child` branch + flag order, hand-built
  real-scalac `SealedShapeAcceptanceTest` (wave 2)
- [x] 05-04-PLAN.md — `SealedHierarchySynthesis` + mapper wiring, including the refuse-to-seal safety rule and object
  subtypes keeping their sealed parent (wave 3)
- [x] 05-05-PLAN.md — `NestedSealedExhaustivenessAcceptanceTest`: hand-built two- and three-level exhaustiveness proven
  live at every level (wave 3)
- [ ] 05-06-PLAN.md — Real-Kotlin-through-real-pipeline acceptance (SEALED-01/02/03) and requirements bookkeeping (wave
  4)

### Phase 6: Extension Functions & Objects

**Goal**: Kotlin extension functions are usable from Scala 3 as first-class extension methods, matching Arrow's primary
API delivery mechanism. **Depends on**: Phase 5 **Requirements**: EXT-01, EXT-02 **Success Criteria** (what must be
TRUE):

1. A Kotlin extension function is callable from Scala 3 using dot-syntax on the receiver type, correctly tagged as an
   `Extension` in TASTY
2. Multiple generated extension methods sharing the same name, imported together in one Scala 3 file, do not produce
   spurious ambiguity errors **Plans**: 6 plans in 3 waves

Plans:

- [ ] 06-01-PLAN.md — Ground truth: the measured TASTY EXTENSION flag / PARAM-SPLITCLAUSE-EMPTYCLAUSE clause shapes, the
  live SIP-54 multi-source resolution proof, and the real Kotlin IR extension-receiver parameter (wave 1, measurement
  only)
- [ ] 06-02-PLAN.md — Additive model fields: `KFunctionDecl.extensionReceiver` and `Scala3DefDef.receiverParam`, with
  their invariants (wave 1)
- [ ] 06-03-PLAN.md — Pickler: `defDef()` emits the receiver clause plus the trailing EXTENSION byte, with a hand-built
  real-scalac `ExtensionShapeAcceptanceTest` and golden-byte zero-diff guards (wave 2)
- [ ] 06-04-PLAN.md — `IrModuleExtractor` reads `IrParameterKind.ExtensionReceiver` into the model, with a deterministic
  legal receiver-name policy (wave 2)
- [ ] 06-05-PLAN.md — `KotlinToScala3Mapper.mapFunction` threads the receiver, rejects generic receivers by diagnostic,
  plus `ExtensionMappingTest` (wave 2)
- [ ] 06-06-PLAN.md — Real-Kotlin-through-real-pipeline acceptance (EXT-01/EXT-02) and requirements bookkeeping (wave 3)

**Scope note**: the "& Objects" suffix is vestigial — no requirement ID maps to objects for Phase 6; TYPE-05 (Phase 3)
already covers Kotlin objects/companion objects and is Complete. No plan budgets object-specific work.

### Phase 7: Method-Body IR Translation

**Goal**: Method bodies carry real, faithfully-translated control flow so Scala 3 callers get correct typechecking and
runtime behavior, not just correct signatures. **Depends on**: Phase 6 **Requirements**: BODY-01, BODY-02 **Success
Criteria** (what must be TRUE):

1. A Kotlin method with `if`/call control flow, called from Scala 3, typechecks correctly and produces the correct
   runtime result
2. A Kotlin `when` expression over a sealed hierarchy is translated into a genuine Scala 3 `match` with working
   exhaustiveness checking **Plans**: 2 plans in 2 waves

Plans:

- [ ] 07-01-PLAN.md — Real-Kotlin-through-real-pipeline acceptance (`MethodBodyAcceptanceTest`,
  `WhenOverSealedAcceptanceTest`), promoting 07-RESEARCH.md's real-execution experiments; zero production code changed;
  BODY-01/BODY-02 deliberately left Pending (wave 1)
- [ ] 07-02-PLAN.md — `Scala3DefDef` KDoc correction recording the measured body-less-DEFDEF finding, plus requirements
  bookkeeping closing BODY-01/BODY-02 (wave 2)

### Phase 8: Arrow Real-World Validation

**Goal**: The full Kettle pipeline is validated end-to-end against a real, non-trivial Kotlin library, proving the core
value proposition rather than only synthetic per-feature correctness. **Depends on**: Phase 7 **Requirements**:
ARROW-01, ARROW-02, ARROW-03 **Success Criteria** (what must be TRUE):

1. A real Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac` resolves/typechecks
   it via generated TASTY with no Java-interop fallback
2. Kettle successfully processes Arrow's stable core surface (`Either`, `Option`, `Ior`, extension functions,
   generics-with-variance), excluding `Raise`/context-receiver APIs
3. An automated test suite covers each supported Kotlin feature individually, not just happy-path cases **Plans**: 11
   plans in 8 waves

Plans:

- [x] 08-01-PLAN.md — Vendor a pinned JVM-only arrow-core subset (Arrow 2.2.3) + `SourceFile.fromPath` harness; all
  three 08-RESEARCH.md Open Questions resolved in writing (wave 1)
- [x] 08-02-PLAN.md — JVM ground truth: the real kotlinc file-facade naming (plain / `@file:JvmName` /
  `@file:JvmMultifileClass`), extension-function static shape, and `object` `INSTANCE` field (wave 1, measurement only)
- [x] 08-03-PLAN.md — TASTY ground truth: signature-position applied generics, method-level DEFDEF type parameters,
  nested-class TYPEDEF placement, and `@Child` naming a nested child (wave 1, measurement only)
- [x] 08-04-PLAN.md — The reusable "skip with warning, never abort" unsupported-feature registry (`UnsupportedFeature`/
  `UnsupportedConstruct`/`KSourceLocation`), proven on a small deliberate fixture (wave 2)
- [x] 08-05-PLAN.md — `MODULE$` module-facade runtime backing: `ModuleFacadeRuntimeBacking` thin forwarders, plus the
  first tests in the repo to EXECUTE a generated top-level/extension function (wave 3)
- [x] 08-06-PLAN.md — Lift the stale applied-generic-type and method-type-parameter mapper gates, with recursive type
  argument mapping and rung-3 acceptance (wave 4)
- [x] 08-07-PLAN.md — Nested-class support (Arrow's `Either.Left`/`Ior.Both` shape), gated on 08-03's GO/NO-GO
  feasibility verdict (wave 5)
- [x] 08-08-PLAN.md — ARROW-02/ARROW-03 curated call sites: `ArrowEither`/`ArrowOption`/`ArrowIor` acceptance tests at
  tier 3, positive AND opposite-branch cases (wave 6)
- [x] 08-09-PLAN.md — ARROW-02 extension-function acceptance against real Arrow, plus the subordinate whole-module smoke
  test and the committed `ARROW-COVERAGE-BASELINE.md` ratchet (wave 7)
- [x] 08-10-PLAN.md — ARROW-01 end-to-end: a real Gradle-built jar on a real scalac classpath, executed, with a
  stripped-TASTY negative control (wave 6)
- [x] 08-11-PLAN.md — Requirements bookkeeping (the only plan permitted to tick ARROW-01/02/03), roadmap/validation
  close-out, README real-world-validation section (wave 8)

## Progress

**Execution Order:**
Phases execute in numeric order: 1 → 2 → 3 → 4 → 5 → 6 → 7 → 8 → 9 → 10

| Phase                                       | Plans Complete | Status      | Completed  |
|---------------------------------------------|----------------|-------------|------------|
| 1. Foundation & Test Harness                | 5/5            | Complete    | 2026-08-01 |
| 2. TASTY Emitter Core                       | 5/5            | Complete    | 2026-08-02 |
| 3. Kotlin IR Extraction & Core Type Mapping | 10/10          | Complete    | 2026-08-15 |
| 4. Data Classes & Enums                     | 13/13          | Complete    | 2026-08-24 |
| 5. Sealed Hierarchies                       | 6/6            | Complete    | 2026-08-26 |
| 6. Extension Functions & Objects            | 6/6            | Complete    | 2026-08-26 |
| 7. Method-Body IR Translation               | 2/2            | Complete    | 2026-08-27 |
| 8. Arrow Real-World Validation              | 11/11          | Complete    | 2026-08-28 |
| 9. Configurable Scala & Kotlin Versions     | 4/4 | Complete    | 2026-08-28 |
| 10. Context Receivers & Mirror Support      | 6/6 | Complete    | 2026-08-28 |

### Phase 9: Configurable Scala & Kotlin Versions

**Goal**: The Scala 3 and Kotlin compiler versions Kettle builds/tests against are configurable rather than hardcoded,
so the project can track new Scala/Kotlin releases (including symbolic channels like Scala's `3.LTS`/`3.NEXT`) without
source changes. **Depends on**: Phase 8 **Requirements**: VERSCFG-01, VERSCFG-02, VERSCFG-03, VERSCFG-04 **Success Criteria** (what must be TRUE):

1. The Scala 3 versions used for the test matrix are set via a configurable Gradle property (or equivalent), not
   hardcoded in build files
2. The Kotlin compiler version Kettle builds against is set via a configurable Gradle property (or equivalent), not
   hardcoded in build files
3. Deferred from Phase 6 (2026-08-26): EXT-02's SIP-54 multi-source extension-resolution gap on the Scala 3.3.8 LTS
   floor (see STATE.md) should be revisited once version selection is configurable — e.g. by tracking Scala's `3.LTS`
   channel forward until it naturally includes SIP-54, rather than a one-time hardcoded floor bump
   **Plans**: 4 plans in 4 waves (fully sequential — every plan edits shared build files and runs a real Gradle
   build in the same checkout, and this repo has three documented occurrences of a concurrent-Gradle-build hazard;
   see STATE.md's 08-05/08-10 entries)

Plans:

- [x] 09-01-PLAN.md — `gradle.properties` becomes the single source of truth for the Scala 3 test matrix;
  `tasty-core` gets an independent pin so a test-matrix bump can't change Kettle's own production dependency (wave 1)
- [x] 09-02-PLAN.md — One `kotlinVersion` property drives all four Kotlin roles, with the Kotlin Gradle Plugin's
  version declared in `settings.gradle.kts`'s `pluginManagement` block (wave 2)
- [x] 09-03-PLAN.md — CI matrix generated from `gradle.properties`, a `printResolvedVersions` task, resolution
  assertions, and a guard that fails if a version literal reappears outside `gradle.properties` (wave 3)
- [x] 09-04-PLAN.md — EXT-02 SIP-54 floor revisit via a shared, unit-tested `ScalaVersions` gate,
  `docs/version-configuration.md` (incl. the `3.LTS`/`3.NEXT` negative finding), and requirements bookkeeping (wave 4)

### Phase 10: Context Receivers & Mirror Support

**Goal**: Kotlin context parameters translate into a leading Scala 3 `using` clause, and Kettle-emitted data classes/
sealed hierarchies get real Scala 3 `Mirror` instances usable by `derives`-based typeclass derivation — extending
fidelity beyond v1's core feature set. **Depends on**: Phase 9 **Requirements**: CTXREC-01, MIRROR-01, PARITY-01
**Success Criteria** (what must be TRUE):

1. A Kotlin function using `context(name: Type)` (Kotlin 2.4.0's stable context parameters) is emitted with a
   leading Scala 3 `using` clause that a real Scala 3 caller invokes by supplying the context via `given` or
   explicit `using` — the `?=>` context-function-VALUE encoding was measured to be behaviorally identical and
   deliberately not built
2. A Kettle-emitted Kotlin data class has a real `Mirror.Product` instance, and a Kettle-emitted sealed hierarchy has a
   real `Mirror.Sum` instance, both usable by a real Scala 3 `derives` clause (e.g. deriving a typeclass instance
   against a Kettle-emitted type the same way it would work against a native Scala 3 case class/sealed trait)
3. `.planning/FEATURE-PARITY.md` (or its successor) is kept current, reflecting this phase's additions

**Deferred (2026-08-27):** Added at user request during Phase 8 planning, explicitly deferred rather than expanding
Phase 8's scope — Phase 8's ARROW-02 continues to exclude `Raise`/context-receiver APIs per its own locked 08-CONTEXT.md
decision, since Kotlin's context-receiver proposal is still experimental/evolving upstream. This phase revisits that
exclusion once Phase 8 (and ideally Phase 9's version configurability) are done, on a longer-lived, less time-pressured
basis.

**Plans**: 6 plans in 6 waves (fully sequential — every plan runs a real Gradle build in the same checkout,
and this repo has three documented occurrences of a concurrent-Gradle-build hazard; see STATE.md's 08-05 and
08-10 entries. Phase 9 adopted the same fully-sequential shape for the same reason.)

**Locked encoding decision (planning, 2026-08-28):** CTXREC-01 targets Kotlin 2.4.0's STABLE context
PARAMETERS (`context(name: Type)`) — not the deprecated, being-removed unnamed `context(Foo)` context
receivers the requirement's original prose named — and emits them as a leading Scala 3 `using` clause (one
`GIVEN` flag on an ordinary `PARAM`, reusing EXT-01's proven pickler machinery), not the literal
`Foo ?=> R` context-function-VALUE encoding. 10-RESEARCH.md measured both Scala 3 encodings to erase to the
identical JVM descriptor and to support identical caller syntax (implicit `given` auto-supply AND explicit
`f(using x)`, both real-executed), so the `using` form satisfies Success Criterion 1 in full at a fraction of
the cost. MIRROR-01 needs zero production code — the mechanism already works and this phase proves it.

Plans:

- [x] 10-01-PLAN.md — MIRROR-01 real-pipeline acceptance: `Mirror.Product` (incl. a generic data class),
  `Mirror.Sum` (incl. a nested hierarchy, root and intermediate node), and a `derives`-equivalent typeclass
  derivation, all EXECUTED; zero production code (wave 1)
- [x] 10-02-PLAN.md — Ground truth: the real `IrParameterKind.Context` IR shape and real scalac's
  `GIVEN`-flagged using-clause TASTY shape, plus the extension+using GO/NO-GO verdict (wave 2, measurement
  only)
- [x] 10-03-PLAN.md — Additive model fields (`KFunctionDecl.contextParameters`, `Scala3DefDef.contextParams`)
  and the pickler's leading `GIVEN` clause, with a hand-built real-scalac acceptance test and golden-byte
  zero-diff guards (wave 3)
- [x] 10-04-PLAN.md — `IrModuleExtractor` reads `IrParameterKind.Context`; `KotlinToScala3Mapper` threads
  `contextParams` with representability and collision refusals (wave 4)
- [x] 10-05-PLAN.md — `RuntimeBackingSpec` forwarder descriptors, and CTXREC-01 rung-3 acceptance: real
  Kotlin through the real pipeline, EXECUTED via `given` and via explicit `using` (wave 5)
- [x] 10-06-PLAN.md — Full two-leg gate, `FEATURE-PARITY.md` close-out, and requirements bookkeeping (the
  only plan permitted to tick CTXREC-01/MIRROR-01/PARITY-01) (wave 6)
