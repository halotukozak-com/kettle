# Roadmap: Kettle

## Overview

Kettle builds a Kotlin compiler plugin that emits Scala 3 TASTY, letting a Scala 3 project depend on a Kotlin library
with native fidelity. Because no public TASTY writer exists, the journey started by proving a verification harness and a
standalone emitter could each be trusted in isolation, then built a Kotlin IR pipeline through progressively harder
mappings (core types, data classes, sealed hierarchies, extension functions, method bodies), closed with a real-world
stress test against Arrow, made the Scala/Kotlin version matrix configurable, and finished with context parameters and
`Mirror` support. **v1.1** deepened per-construct fidelity: formalized the post-v1.0 gap-closure work as tracked
requirements, finished default argument values, added new constructs (`typealias`, interface delegation, `inner class`,
complex type bounds), shipped value-class / unsigned pass-through, and resolved the generic-constructor
type-inference gap — with two genuinely hard sub-cases (BOUNDS-01/BOUNDS-02) formally deferred to v2 rather
than forced. **v1.2** adds a third TASTY-generation path: a consumer points Kettle at an already-published,
*plain* Kotlin jar (`.class` + `kotlin-metadata-jvm`, no cooperation from the library author) and gets
Kettle-quality TASTY out — a new `@Metadata`+bytecode extraction front-end feeding the unchanged
`kettle-mapper` / `kettle-tasty-emitter` cores, a derived-jar emitter (the dependency's `.class` files patched
with a `TASTY` attribute + the generated `.tasty` + runtime-backing classes), and a Gradle artifact-transform
delivery step — gated by a measurement-first feasibility spike and validated against Arrow consumed as its own
published jars.

## Milestones

- ✅ **v1.0 Kotlin-to-Scala 3 TASTY Bridge** — Phases 1-10 (shipped 2026-08-28) — see
  [`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v1.1 Extended Kotlin Fidelity** — Phases 11-18 (SHIPPED 2026-09-04)
- ✅ **v1.2 Consumer-Side TASTY Generation** — Phases 19-24 (COMPLETE 2026-09-06, 22/22 requirements Validated; pending `/gsd:complete-milestone`)

## Phases

<details>
<summary>✅ v1.0 Kotlin-to-Scala 3 TASTY Bridge (Phases 1-10) — SHIPPED 2026-08-28</summary>

- [x] Phase 1: Foundation & Test Harness (5/5 plans) — completed 2026-08-01
- [x] Phase 2: TASTY Emitter Core (5/5 plans) — completed 2026-08-02
- [x] Phase 3: Kotlin IR Extraction & Core Type Mapping (10/10 plans) — completed 2026-08-15
- [x] Phase 4: Data Classes & Enums (13/13 plans) — completed 2026-08-24
- [x] Phase 5: Sealed Hierarchies (6/6 plans) — completed 2026-08-25
- [x] Phase 6: Extension Functions & Objects (6/6 plans) — completed 2026-08-26
- [x] Phase 7: Method-Body IR Translation (2/2 plans) — completed 2026-08-27
- [x] Phase 8: Arrow Real-World Validation (11/11 plans) — completed 2026-08-28
- [x] Phase 9: Configurable Scala & Kotlin Versions (4/4 plans) — completed 2026-08-28
- [x] Phase 10: Context Receivers & Mirror Support (6/6 plans) — completed 2026-08-28

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md).

</details>

<details>
<summary>✅ v1.1 Extended Kotlin Fidelity (Phases 11-18) — SHIPPED 2026-09-04</summary>

- [x] Phase 11: Retroactive Formalization & Row 27 Spike (3/3 plans) — completed 2026-08-30
- [x] Phase 12: Type Aliases & Interface Delegation (3/3 plans) — completed 2026-09-02
- [x] Phase 13: Inner Classes (3/3 plans) — completed 2026-09-03
- [x] Phase 14: Default Argument Values (Full) (5/5 plans) — completed 2026-09-03
- [x] Phase 15: Complex Type-Parameter Bounds (3/3 plans) — completed 2026-09-03 (BOUNDS-01 deferred to v2)
- [x] Phase 16: Generic-Constructor Type Inference & F-Bounds (4/4 plans) — completed 2026-09-03 (BOUNDS-02 deferred to v2)
- [x] Phase 17: Value Classes & Unsigned Primitives (4/4 plans) — completed 2026-09-04
- [x] Phase 18: Milestone Validation (4/4 plans) — completed 2026-09-04

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.1-ROADMAP.md`](milestones/v1.1-ROADMAP.md).

</details>

### ✅ v1.2 Consumer-Side TASTY Generation — Phases 19-24 (COMPLETE 2026-09-06)

**Milestone Goal:** A Scala 3 project can generate Kettle-quality TASTY from an *already-published, plain* Kotlin JVM
artifact (`.class` bytecode + Kotlin `@Metadata`) with NO cooperation from the library author and NO Kettle step in the
Kotlin build. The genuinely new work is (a) a `kotlin-metadata-jvm` + ASM extraction front-end (`kettle-metadata-frontend`,
NO kotlinc) that produces the existing `kettle-model` IR, (b) a classpath-wide classifier resolver, (c) a **derived-jar
emitter** (Scala 3 has no standalone-`.tasty` classpath mode — v1.2 produces a replacement jar), and (d) a Gradle
artifact-transform delivery pre-step. `kettle-model` untouched; `kettle-mapper` reused (± one additive
`KSourceLocation.UNKNOWN`-tolerance change); `kettle-tasty-emitter`'s pickler + runtime-backing *cores* reused, its two
orchestrator passes (`RuntimeBackingPass`, `TastyAttributionPass`) get new consumer-side callers.

**Cross-cutting rules for every v1.2 phase:**

- **Rung-3 evidence for every requirement tick** — a real plain-kotlinc jar published **WITHOUT any Kettle plugin** →
  Kettle generates the derived jar → real `scalac` `-Werror` → **real JVM execution** (`ConsumerJarOracle`
  asserting a concrete value, never `.compile().success`), on **both** Scala 3 matrix legs (3.3.8 LTS and 3.8.4)
  independently, plus `attribution.runtimeBacking.skipped.isEmpty()` for every shipped construct. Every acceptance
  fixture jar's build is grep-asserted free of `dev.kettle`.
- **Both legs at every phase close.** The v1.1 fast-leg speed lever does **not** carry forward by default — the
  derived-jar / consumer-side-TASTY mechanism is new surface where malformed TASTY can hide, so the full
  `./gradlew build --continue` gate + `-Ycheck` on one leg run at every v1.2 phase close.
- **Differential equivalence test from construct one** — run the shipped IR-plugin front-end AND the metadata
  front-end on the same Kotlin source, diff the emitted `kettle-model` / `.tasty`; the IR-plugin path is the oracle.
- **"Measured, not assumed" — spike-first.** Anything metadata-version-skew- or `.class`↔`.tasty`-pairing-related is
  settled by a ground-truth measurement plan (a `*GroundTruthTest`) before implementation, per the founding discipline.
- **`checkFrontendPurity` enforced** — `kettle-metadata-frontend`'s runtime classpath never carries `kotlin-compiler` /
  dotc / Scala; `kotlin-metadata` + `asm` are added to `kettle-model`'s `checkModelPurity` denylist as a tripwire.
- **Do NOT re-open the pickler.** `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` pickler + backing cores are a
  "do not touch" boundary (the one exception: the pre-blessed `KSourceLocation.UNKNOWN` tolerance in `kettle-mapper`
  diagnostic messages). A construct that seems to need a mapper/pickler change is a signal the front-end isn't
  populating `kettle-model` faithfully — fix the front-end. Known metadata-sourced generics hitting the pre-existing
  `class X : Interface<Concrete>` (`APPLIEDtpt`/162) pickler gap are refused with the existing diagnostic, not fixed.
- **"Refuse more, ship less" is a pre-blessed close for CPARITY-06** (v1.1 precedent) — any construct not clearing the
  rung-3 bar stays a located skip-with-warning + Java-interop fallback, never a silent gap.
- **Sequential** plan execution within every phase (concurrent-Gradle-build hazard); only a phase's **designated closing
  plan** ticks its requirement IDs (measurement / spike / ground-truth plans carry **none**); every ROADMAP / STATE /
  REQUIREMENTS edit is hand-verified before commit.

- [x] **Phase 19: Consumer-Side Feasibility Spike** — Measurement + prototype only, near-zero production code; resolves
  both foundation blockers (standalone-TASTY/`.class`-pairing; metadata-version skew) + five prerequisites, ends with a
  written go / adjust-scope verdict (mirrors v1.1's Phase 11 Row-27 spike) — **GO**, verdict in `19-SPIKE-VERDICT.md`
- [x] **Phase 20: Core v1.0 Surface Parity from a Plain Jar** — `kettle-metadata-frontend` + classpath classifier
  resolver + the differential test harness; classes/interfaces/inheritance, generics-with-variance, objects/companions,
  top-level defs/properties consumed and executed from a plain published jar, both legs — **CLOSED**, gate evidence in
  `20-GATE-EVIDENCE.md`
- [x] **Phase 21: Data / Enum / Sealed + Derived-Jar Assembly** — pulled early deliberately: the first constructs that
  force the derived-jar / `.class`-overlay assembly (the riskiest new integration point), hit with known shapes;
  `kettle-consumer` drives the unchanged `RuntimeBackingPass` over a copied work dir — **CLOSED**, gate evidence in
  `21-GATE-EVIDENCE.md`
- [x] **Phase 22: Extensions / Context Params / Mirror / Version-Skew Policy** — extension functions + context
  parameters + `Mirror` derivation from a plain jar; the `readLenient` version-skew policy and signed/MRJAR jar hygiene
  — **CLOSED**, gate evidence in `22-GATE-EVIDENCE.md`
- [x] **Phase 23: Gradle Artifact-Transform Delivery + Caching** — the `dev.kettle.consumer` Gradle plugin; artifact
  transform keyed on `(jar hash, Kettle version, Scala 3 version)`; one config block, per-version cache, headless
  `kettle-consumer` kept independently testable — **CLOSED**, gate evidence in `23-GATE-EVIDENCE.md`
- [x] **Phase 24: Arrow Plain-Jar Validation + v1.1 Fidelity Reach** — Arrow consumed as its own published jars (no
  Kettle in its build) through the full pipeline, both legs `-Werror` + `-Ycheck`, real JVM execution — the falsifiable
  gate; the v1.1 fidelity surface layered on additively, "refuse more, ship less" pre-blessed; CVALID-01/02 closed here
  — **CLOSED**, gate evidence in `24-GATE-EVIDENCE.md`. **v1.2 MILESTONE COMPLETE — 22/22 requirements Validated.**

### Phase 19: Consumer-Side Feasibility Spike

**Goal**: A written go / adjust-scope verdict for consumer-side TASTY generation exists, backed by ground-truth
measurement of both foundation blockers and the five supporting prerequisites, with near-zero production code — the
v1.2 analogue of v1.1's Phase 11 Row-27 spike. A "no-go / adjust scope" outcome reshapes the milestone before any
construct-specific work is built.
**Depends on**: Phase 18 (v1.1 complete)
**Requirements**: CSPIKE-01
**Success Criteria** (what must be TRUE):

1. On BOTH Scala 3 matrix legs, a hand-built **derived jar** — a real published Kotlin toy's `.class` files patched with
   a matching `TASTY` attribute + the generated `.tasty` + backing classes — resolves, and a real Scala 3 consumer
   compiles against it and executes a concrete value through the new `ConsumerJarOracle` harness (proven on a 2-class
   toy end-to-end); a deliberately mismatched TASTY UUID produces the loud dotty error, and the newest leg is checked
   for any standalone-`.tasty` classpath mode.
2. `MetadataVersionGroundTruthTest` pins `readStrict` vs `readLenient` behavior for the toy library's `@Metadata`
   compiled by an older kotlinc, the pinned 2.4.0, and a synthetic too-new version — a too-new jar reads leniently with
   exactly one module-level diagnostic and never aborts; a `@Metadata`-stripped/obfuscated class is detected and
   refused with a clear message.
3. A written **go / adjust-scope verdict** document exists, covering: the derived-jar packaging + invented-coordinate
   identity + classpath-**substitution** mechanism (delivery = build-tool pre-step, **not** a scalac plugin —
   research-confirmed); the metadata-version-skew policy + reader-ceiling constant; a field-by-field walk of
   `KotlinDecls.kt` (each field marked full / partial / needs-v1.2-fallback); the metadata-vs-bytecode source-of-truth
   matrix; the `kettle-tasty-emitter/classfile/` pure-`bytes→bytes`-vs-filesystem-orchestrator audit; and whether
   `kettle-mapper` survives unchanged or needs the pre-blessed `KSourceLocation.UNKNOWN` tolerance.
4. Module topology is settled — `kettle-metadata-frontend` scaffolded with a proven `checkFrontendPurity` task,
   `kotlin-metadata` + `asm` added to the `checkModelPurity` denylist tripwire, `kettle-model` `build.gradle.kts` gains
   no non-test dependency; `ConsumerJarOracle` lives in `kettle-testkit` and its fixture build is grep-asserted free of
   `dev.kettle`.

**Plans**: 4 plans (strictly sequential — one wave each; concurrent-Gradle-build hazard)
- [x] 19-01-PLAN.md — module topology (`kettle-metadata-frontend` + `checkFrontendPurity` + denylist tripwire),
  the plain-kotlinc toy fixture jar, and the `ConsumerJarOracle` rung-3 harness — completed 2026-09-04
- [x] 19-02-PLAN.md — Blocker A: the hand-built derived jar rung-3-executes on both legs, plus the mismatched-UUID,
  bare-`.tasty` and original-jar-first negative controls — completed 2026-09-04
- [x] 19-03-PLAN.md — Blocker B: the permanent `MetadataVersionGroundTruthTest` skew matrix + the Audit-1
  `@Metadata` surface probes — completed 2026-09-04
- [x] 19-04-PLAN.md — the three audits, `19-SPIKE-VERDICT.md`, the both-legs phase gate, and the CSPIKE-01 tick —
  completed 2026-09-04, **verdict: GO**

### Phase 20: Core v1.0 Surface Parity from a Plain Jar

**Goal**: `kettle-metadata-frontend` produces the existing `kettle-model` IR from `@Metadata` + ASM for the core v1.0
surface, and a real Scala 3 consumer compiles `-Werror` and executes that surface from a plain published jar —
classes/interfaces/inheritance, generics with variance, objects/companions, top-level defs/properties, body-less method
dispatch to the real bytecode already on the classpath. Foundation before coverage: the resolver, jar enumeration, and
the harness must exist before any construct is worth adding.
**Depends on**: Phase 19 (go verdict)
**Requirements**: EXTRACT-01, EXTRACT-02, EXTRACT-03, EXTRACT-05, EXTRACT-06, CPARITY-01
**Success Criteria** (what must be TRUE):

1. Given a plain kotlinc-built jar (no `dev.kettle` in its build), the front-end reconstructs the declaration surface
   from `@Metadata` (kind, type parameters with variance/reified, supertypes with type arguments, functions,
   properties, primary/secondary constructors, visibility including `internal`, modality, `isData`/`isValue`/`isInner`,
   companion, nested classes) AND reads the JVM-level facts `@Metadata` omits from `.class` bytecode via ASM (real
   erased descriptor / `@JvmName` / mangled name per method, `SourceFile`, `InnerClasses` nesting + static-ness,
   `ACC_SYNTHETIC`/`ACC_BRIDGE` screening, `PermittedSubclasses`).
2. The classpath-wide classifier resolver indexes every entry in the dependency jar up front (and resolves into
   transitive supertypes from other jars) so every type-parameter and supertype reference is fully qualified and
   class-vs-interface is known; an unresolved classifier is a located skip-with-warning, never a crash; a Java class
   with no `@Metadata` is left to scalac's own Java reader.
3. On BOTH matrix legs a real Scala 3 consumer compiles `-Werror` and executes (real JVM value asserted via
   `ConsumerJarOracle`) against consumer-generated TASTY for: a plain class (`new Point(1,2).x`), a generic class with
   `in`/`out` variance, an `object` / companion object, and a top-level function + property (including a
   `@JvmMultifileClass` facade member whose forwarder targets the real part class).
4. The differential equivalence test compiles a fixture BOTH ways — the shipped IR-plugin path as oracle and the
   metadata path — and diffs the emitted `kettle-model` / `.tasty`; any divergence is attributed to a named construct.
5. `checkFrontendPurity` passes; `kettle-model` and `kettle-mapper` `src/main` are byte-unchanged (or `kettle-mapper`
   carries only the pre-blessed `KSourceLocation.UNKNOWN` tolerance); both showcases and the full downstream gate are
   green on both legs.

**Plans**: 7 plans (strictly sequential — one wave each; concurrent-Gradle-build hazard)
- [x] 20-01-PLAN.md — the new plain-kotlinc `coreFixture` source set (4 locked constructs + interface/impl),
  its hygiene test, and the fixture/dependency wiring across the three consuming modules
- [x] 20-02-PLAN.md — the single `readLenient` call site, the diagnostic channel, the classpath-wide
  `ClasspathIndex`/classifier resolver (EXTRACT-03), and the one-helper-per-fact ASM + JVM-signature gateways
- [x] 20-03-PLAN.md — `MetadataTypeMapper` (types, variance, numeric type-parameter-id scope) and
  `MetadataMemberExtractor` (functions, properties, IR-parity eligibility)
- [x] 20-04-PLAN.md — `MetadataClassExtractor` (supertype partition, companion/nested recursion) and
  `MetadataModuleExtractor` (jar/dir enumeration, `SourceFile` file-grouping, `@JvmMultifileClass` routing)
- [x] 20-05-PLAN.md — the differential-equivalence harness (EXTRACT-05): one compile, two front-ends, a
  construct-attributed diff, with the IR-plugin path as oracle
- [x] 20-06-PLAN.md — the CPARITY-01 rung-3 proof: the real front-end's `KModule` -> derived jar -> real
  scalac `-Werror` -> real JVM execution, all four constructs, on BOTH matrix legs
- [x] 20-07-PLAN.md — the both-legs phase gate, `20-GATE-EVIDENCE.md`, and the ONLY requirement tick of this
  phase (EXTRACT-01/02/03/05/06 + CPARITY-01)

### Phase 21: Data / Enum / Sealed + Derived-Jar Assembly

**Goal**: Kotlin data classes, enums, and sealed hierarchies consumed from a plain published jar work as Scala 3 case
classes / enums / exhaustive hierarchies, and the **derived-jar assembler** — the single riskiest new integration
point — is proven by driving the unchanged `RuntimeBackingPass` over `.class` files copied out of the immutable
dependency jar into a Kettle-owned work dir. Pulled early deliberately: hit the overlay-jar mechanism with
well-understood shapes, not late with Arrow.
**Depends on**: Phase 20
**Requirements**: DJAR-01, DJAR-02, DJAR-03, CPARITY-02, CPARITY-03
**Success Criteria** (what must be TRUE):

1. `kettle-consumer` emits a derived jar for a plain Kotlin dependency = the original `.class` files with a matching
   `TASTY` attribute added, plus the generated `.tasty` files, plus runtime-backing classes — by copying every
   sidecar-referenced real class into a Kettle-owned work dir and running the **unchanged** `RuntimeBackingPass`, then
   re-jarring; the resolved artifact in the Gradle/Coursier cache is byte-unchanged afterward.
2. On BOTH matrix legs a real Scala 3 consumer executes (real JVM value asserted): `apply` / `unapply` / `copy` on a
   plain-published `data class`, `values` / `fromOrdinal` on a plain-published `enum class`, an exhaustive `match` at
   every level of a multi-file nested `sealed` hierarchy, and `scala.deriving.Mirror`-based `derives` (zero Kettle code).
3. `attribution.runtimeBacking.skipped` is empty for every shipped construct, proven by real JVM execution (no
   `NoSuchMethodError`); cross-class sealed classification loads each subclass's metadata and refuses-to-seal with a
   located diagnostic when a subclass jar entry is missing, rather than emitting a dangling `@Child`.
4. The derived jar is **deterministic** — byte-identical for byte-identical inputs — and enters the resolution graph by
   dependency **substitution** so it shadows the original on both compile and runtime classpath (verified: the loaded
   class carries the `TASTY` attribute even with the original jar transitively present).

**Plans**: 6 plans (strictly sequential — one wave each; concurrent-Gradle-build hazard)
- [x] 21-01-PLAN.md — the plain-kotlinc `dataEnumSealedFixture` source set (data class, bodied-entry enum,
  multi-file two-level sealed hierarchy), its hygiene test, and the `MemberKind.SYNTHESIZED` probe that
  answers Open Question 1 by measurement before any filter is written
- [x] 21-02-PLAN.md — the two real front-end gaps: `MetadataMemberExtractor`'s synthesized data-class/enum
  member filter and `KEnumEntry.hasBodyOverride`'s ASM `InnerClasses` fallback, proven against the
  IR-plugin oracle by a new differential-equivalence test
- [x] 21-03-PLAN.md — the real `kettle-consumer` module (DJAR-01): the promoted derived-jar assembler, a
  headless `main()`, and the determinism / input-jar-integrity / no-orphan-`.tasty` structural proofs
- [x] 21-04-PLAN.md — the CPARITY-02/03 rung-3 proof through the REAL assembler: `apply`/`unapply`/`copy`,
  `values`/`fromOrdinal`, exhaustive `match` at both sealed levels, and `Mirror` derivation, on BOTH legs
- [x] 21-05-PLAN.md — the two negative controls: a missing sealed subclass refuses-to-seal with a located
  diagnostic (never a dangling `@Child`), and the derived jar wins by substitution, not prepending
- [x] 21-06-PLAN.md — the both-legs phase gate, `21-GATE-EVIDENCE.md`, and the ONLY requirement tick of this
  phase (DJAR-01/02/03 + CPARITY-02/03) — completed 2026-09-05

### Phase 22: Extensions / Context Params / Mirror / Version-Skew Policy

**Goal**: Kotlin extension functions and context parameters consumed from a plain published jar resolve via Scala 3
dot-syntax / `using` clauses and execute; the metadata-version-skew tolerance and signed/multi-release jar hygiene are
implemented as first-class features; `Mirror` derivation holds on the consumer path. Rides the resolver + derived-jar
assembly once both are proven.
**Depends on**: Phase 21
**Requirements**: EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05
**Success Criteria** (what must be TRUE):

1. On BOTH matrix legs a real Scala 3 consumer calls a Kotlin extension function via dot-syntax and a Kotlin
   context-parameter function via `given` / explicit `using`, both from a plain published jar, and `ConsumerJarOracle`
   asserts the executed value; operator aliases route through Kettle-authored Scala-3 `extension` members so the
   dependency jar's own classes are never mutated for them.
2. `scala.deriving.Mirror` derivation works for data classes and sealed hierarchies consumed from a plain published jar
   on both legs, with no dedicated Kettle-side Mirror code.
3. A dependency jar compiled by a kotlinc newer or older than Kettle's pinned `kotlin-metadata-jvm` is read
   **leniently** — recognized constructs emit, unrecognized constructs are skipped with a located diagnostic plus one
   module-level metadata-version warning, never an abort; a jar with stripped/obfuscated (`@Metadata`-less) classes is
   detected and refused with a clear message.
4. A signed dependency jar (signature stripped / re-derived, `Sealed:` neutralised) and a multi-release jar (every
   `META-INF/versions/N/` copy patched, versioned entries preserved) are each handled correctly or refused with a
   diagnostic naming why; the front-end reads both `contextParameters` (named) and legacy `contextReceiverTypes`.

**Plans**: 7 plans (strictly sequential — one wave each; concurrent-Gradle-build hazard)
- [x] 22-01-PLAN.md — extension function + context-parameter fixture, rung-3 proof (dot-syntax + given/using),
  and the pinned `contextReceiverTypes` vacuous-satisfaction regression test
- [x] 22-02-PLAN.md — the extension-operator-alias mapper/emitter fix (`p1 + p2`) + rung-3 proof, both legs
- [x] 22-03-PLAN.md — CPARITY-05's own dedicated `Mirror.ProductOf`/`Mirror.SumOf` proof, both legs
- [x] 22-04-PLAN.md — EXTRACT-04's too-new-`mv` exactly-one-module-level-diagnostic wiring + end-to-end proof
- [x] 22-05-PLAN.md — signed-jar hygiene (real `jarsigner` fixture, signature stripping + manifest
  regeneration, rung-3 proof)
- [x] 22-06-PLAN.md — multi-release-jar hygiene (toy MRJAR fixture, versioned-copy TASTY patching, rung-3
  proof)
- [x] 22-07-PLAN.md — the both-legs phase gate, `22-GATE-EVIDENCE.md`, and the EXTRACT-04/DJAR-04/CPARITY-04/
  CPARITY-05 ticks — completed 2026-09-05

### Phase 23: Gradle Artifact-Transform Delivery + Caching

**Goal**: A Scala 3 Gradle project adds Kettle with one configuration block and its Kotlin dependencies are
automatically substituted with derived jars before `scalac` runs — generated once per `(jar content hash, Kettle
version, Scala 3 version)` and cached — while the headless `kettle-consumer` pipeline stays independently testable so
pipeline bugs and delivery bugs remain separable. After the pipeline works headless (Phases 19-22), so the transform's
failure domain is isolated.
**Depends on**: Phase 22
**Requirements**: DELIVER-01, DELIVER-02, DELIVER-03
**Success Criteria** (what must be TRUE):

1. A Scala 3 Gradle consumer adds the `dev.kettle.consumer` plugin + a normal `implementation("<kotlin lib>")` and,
   with NO manual step, `scalac` typechecks and the program executes against consumer-generated TASTY on both matrix
   legs — via a Gradle **artifact transform** (out-of-process `kettle-consumer` invocation via `JavaExec`, tasty-core
   kept off the buildscript classpath), not a scalac compiler plugin.
2. The derived jar for a given `(dependency jar content hash, Kettle version, Scala 3 version)` is generated once and
   cached; a second consecutive build is a no-op (transform not re-run), an unchanged dependency does not regenerate,
   and a dependency-version bump invalidates exactly the right targets under Zinc/Bloop incremental compilation.
3. The consumer pipeline runs **headless** — a plain entry point (`main()`) plus the `ConsumerJarOracle` test harness,
   independent of the Gradle plugin — so a pipeline bug and a delivery bug stay in separate failure domains.
4. Gradle substitutes the transform output for the original artifact on both `compileClasspath` and `runtimeClasspath`;
   with the original Kotlin jar also transitively present, the derived jar wins (substitution, not prepend), verified
   by the loaded class carrying the `TASTY` attribute.

**Plans**: 5 plans (strictly sequential — one wave each; concurrent-Gradle-build hazard, doubly important
since this phase's own tests run NESTED GradleRunner builds)
- [x] 23-01-PLAN.md — KettleConsumerGradlePlugin + KettleDerivedJarTransform + the publishing-chain fix + a
  combined scala-plugin-plus-transform sanity probe — completed 2026-09-06
- [x] 23-02-PLAN.md — DELIVER-01 + ROADMAP criterion 4 acceptance (both legs): real compile + real JVM
  execution + TASTY-attribute check, plus the substitution-not-prepend negative control — completed 2026-09-06
- [x] 23-03-PLAN.md — DELIVER-02 caching/incremental proofs: second-build no-op, unrelated-touch no-op,
  dependency-hash-bump invalidation, Scala-version-bump invalidation — completed 2026-09-06
- [x] 23-04-PLAN.md — DELIVER-03 checkConsumerPurity gate + the dependency-verification regression guard — completed 2026-09-06
- [x] 23-05-PLAN.md — the both-legs phase gate, 23-GATE-EVIDENCE.md, and the DELIVER-01/02/03 ticks — completed 2026-09-06

### Phase 24: Arrow Plain-Jar Validation + v1.1 Fidelity Reach

**Goal**: Arrow, consumed as its own real published jars with NO Kettle anywhere in its build, produces derived jars
against which a real Scala 3 consumer compiles `-Werror` and executes on both matrix legs — the milestone's
falsifiable acceptance bar (mirrors v1.0 Phase 8 / v1.1 Phase 18) — with the v1.1 fidelity surface layered onto the
consumer path additively as reach allows.
**Depends on**: Phase 23
**Requirements**: CPARITY-06, CVALID-01, CVALID-02
**Success Criteria** (what must be TRUE):

1. `examples/arrow-showcase` re-pointed at Maven Central `io.arrow-kt:arrow-core` + the Kettle-derived jar (Arrow's own
   build grep-asserted free of `dev.kettle`) compiles `-Werror` and executes on a real JVM using `Either` / `Option` /
   `Ior` / extension functions / generics-with-variance, on BOTH Scala 3 matrix legs, with a `-Ycheck` pass on the
   generated TASTY on at least one leg.
2. A version-skew slice — the same fixture library published by at least two different kotlinc majors — is consumed
   correctly (or cleanly skipped-with-diagnostic) on both matrix legs, plus a `-Ycheck` pass on the generated TASTY.
3. The v1.1 fidelity surface (nullable types, operators, delegated properties, companion factories, default arguments,
   `typealias`, interface delegation, inner classes, `@JvmInline value class` / unsigned primitives, generic-constructor
   inference) is layered onto the consumer path additively; anything not reached stays a located skip-with-warning with
   a Java-interop fallback, never a silent gap — a "refuse more, ship less" close is an acceptable milestone outcome.
4. The full downstream test gate and the differential equivalence suite are green on both matrix legs independently;
   `REQUIREMENTS.md` traceability and `FEATURE-PARITY.md` reflect the final shipped / deferred status of every v1.2
   requirement. Only this closing phase ticks CVALID-01, CVALID-02, and CPARITY-06.

**Plans**: 7 plans

Plans:
- [x] 24-01-PLAN.md — classifierRef dot-vs-`$` fix + nested-classifier differential proof + `-Ycheck:all` Wave-0 probe
- [x] 24-02-PLAN.md — headless Arrow rung-3: `arrowGlueFixture` + multi-jar `ConsumerJarOracle` + `ArrowConsumerProofTest`, both legs
- [x] 24-03-PLAN.md — kotlin-stdlib denylist in `KettleDerivedJarTransform` + one full `dev.kettle.consumer` end-to-end Arrow run, both legs
- [x] 24-04-PLAN.md — version-skew slice: real kotlinc 1.9.25 `JavaExec` fixture + `VersionSkewConsumerProofTest`, both legs
- [x] 24-05-PLAN.md — v1.1 fidelity reach, XS-S batch (nullable, typealias, interface delegation, operators, delegated/mutable properties, companion factories, default arguments) + differential proof
- [x] 24-06-PLAN.md — v1.1 fidelity reach, M batch (inner classes + value-class top-level-fun slice + generic-ctor refusal) + `24-REACH-LEDGER.md`
- [x] 24-07-PLAN.md — closing: full both-legs gate + `24-GATE-EVIDENCE.md` + `FEATURE-PARITY.md` Consumer-Side (v1.2) section + tick CPARITY-06/CVALID-01/CVALID-02 — completed 2026-09-06

## Progress

**Execution order:** Phases execute in numeric order: 11 → 12 → 13 → 14 → 15 → 16 → 17 → 18 (v1.1, complete);
19 → 20 → 21 → 22 → 23 → 24 (v1.2).

| Phase                                             | Milestone | Plans Complete | Status      | Completed  |
|---------------------------------------------------|-----------|----------------|-------------|------------|
| 1. Foundation & Test Harness                      | v1.0      | 5/5            | Complete    | 2026-08-01 |
| 2. TASTY Emitter Core                             | v1.0      | 5/5            | Complete    | 2026-08-02 |
| 3. Kotlin IR Extraction & Core Type Mapping       | v1.0      | 10/10          | Complete    | 2026-08-15 |
| 4. Data Classes & Enums                           | v1.0      | 13/13          | Complete    | 2026-08-24 |
| 5. Sealed Hierarchies                             | v1.0      | 6/6            | Complete    | 2026-08-25 |
| 6. Extension Functions & Objects                  | v1.0      | 6/6            | Complete    | 2026-08-26 |
| 7. Method-Body IR Translation                     | v1.0      | 2/2            | Complete    | 2026-08-27 |
| 8. Arrow Real-World Validation                    | v1.0      | 11/11          | Complete    | 2026-08-28 |
| 9. Configurable Scala & Kotlin Versions           | v1.0      | 4/4            | Complete    | 2026-08-28 |
| 10. Context Receivers & Mirror Support            | v1.0      | 6/6            | Complete    | 2026-08-28 |
| 11. Retroactive Formalization & Row 27 Spike      | v1.1      | 3/3            | Complete    | 2026-08-30 |
| 12. Type Aliases & Interface Delegation           | v1.1      | 3/3            | Complete    | 2026-09-02 |
| 13. Inner Classes                                 | v1.1      | 3/3            | Complete    | 2026-09-03 |
| 14. Default Argument Values (Full)                | v1.1      | 5/5            | Complete    | 2026-09-03 |
| 15. Complex Type-Parameter Bounds                 | v1.1      | 3/3            | Complete*   | 2026-09-03 |
| 16. Generic-Constructor Type Inference & F-Bounds | v1.1      | 4/4            | Complete*   | 2026-09-03 |
| 17. Value Classes & Unsigned Primitives           | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 18. Milestone Validation                          | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 19. Consumer-Side Feasibility Spike               | v1.2      | 4/4            | Complete    | 2026-09-04 |
| 20. Core v1.0 Surface Parity from a Plain Jar     | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 21. Data / Enum / Sealed + Derived-Jar Assembly   | v1.2      | 6/6            | Complete    | 2026-09-05 |
| 22. Extensions / Context Params / Skew Policy     | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 23. Gradle Artifact-Transform Delivery + Caching  | v1.2      | 5/5            | Complete    | 2026-09-06 |
| 24. Arrow Plain-Jar Validation + v1.1 Reach       | v1.2      | 7/7            | Complete    | 2026-09-06 |

**v1.0: 10/10 phases, 68/68 plans, 100% complete.**
**v1.1: 8/8 phases, 29 plans complete — MILESTONE COMPLETE.** (*Phase 15 closed with BOUNDS-01 deferred to v2 —
emission shipped; Phase 16 closed with GENINFER-02 shipped and BOUNDS-02 deferred to v2 in full — both
class-level and method-level f-bounds refused; Phase 17 closed FULL SHIP — VALCLASS-01/02 shipped, value-class
deep-cut deferred to v2 with located diagnostics; Phase 18 ran the milestone's single both-legs gate
(3.3.8 + 3.8.4, zero 3.3.8-only regressions found) and discharged every "fast-leg-provisional" tick from
Phases 14-17 — DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02 all confirmed on both matrix legs, VALID-01
ticked. v1.1 "Extended Kotlin Fidelity" SHIPPED 2026-09-04: 22/22 tickable requirements Validated, BOUNDS-01/02
deferred to v2.)
**v1.2: 6/6 phases, 36 plans complete — MILESTONE COMPLETE (started 2026-09-04, completed 2026-09-06).**
"Consumer-Side TASTY Generation" is COMPLETE — 22/22 requirements Validated, 0 Pending. Phase numbering
continues from 19 (v1.1 ended at Phase 18). All 22 v1.2 requirements mapped to Phases 19-24; CVALID-01/02 +
CPARITY-06 closed Phase 24 (24-07) — see `24-GATE-EVIDENCE.md` for the full both-legs falsifiable-gate
evidence.
Phase 24 / plan 1 of 7 (24-01) closed the `MetadataTypeMapper.classifierRef` dot-vs-`$` gap (carried since Phase 20)
and settled Open Question 1 (`-Ycheck:all` MEASURED passing on both legs against the already-shipped Phase-21/22
consumer-path TASTY) — `requirements: []`, no tick this plan.
24-02 proved CVALID-01's core surface headless (`ArrowConsumerProofTest`, real published `arrow-core-jvm-2.2.3` through the real
`DerivedJarAssembler`, `-Werror` + `-Ycheck:all`, both legs) + 4 `kettle-metadata-frontend/src/main` bug fixes.
24-03 proved CVALID-01's "consumed as a dependency" wording end-to-end: `KettleDerivedJarTransform` gains a three-signal
Kotlin-runtime-jar denylist (kotlin-stdlib / -reflect / kotlinx-coroutines / jetbrains-annotations pass through byte-identical),
and `ArrowTransformAcceptanceTest` runs ONE full nested-`GradleRunner` build of a Scala 3 project applying `dev.kettle.consumer`
+ `implementation("io.arrow-kt:arrow-core:2.2.3")` — `:compileScala` SUCCESS, real JVM executes `Either`/`Option`/`Ior`/
`Either.swap()`/variance, TASTY attribute on the substituted `arrow-core-jvm` jar, GREEN on both legs. `requirements: []`.
24-04 proved CVALID-02's version-skew slice: one `kettle.skew.*` fixture compiled to a jar TWICE — pinned KGP kotlinc 2.4.0
(`@Metadata mv=[2,4,0]`) and a REAL kotlinc 1.9.25 via a `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` Gradle `JavaExec`
(`mv=[1,9,0]`, `-no-stdlib` + explicit 1.9.x stdlib). `VersionSkewConsumerProofTest`: both jars derived with zero front-end
diagnostics / zero runtime-backing skips and CONSUMED CORRECTLY — a real Scala 3 consumer of `Pair2`/`Season`/`Box`/`Node`
compiles `-Werror` and executes `2|2|7|A3|By` on Scala 3.3.8 AND 3.8.4, `-Ycheck:all` on the `kt19` TASTY green on both legs.
Real second-kotlinc route used; the synthetic `-Xmetadata-version` fallback (`MetadataVersionGroundTruthTest`, permanent) was
not needed and not silently substituted. `requirements: []` — no tick this plan (only 24-07 ticks CVALID-01/02/CPARITY-06).
24-05 proved CPARITY-06's XS-S batch: one plain-kotlinc `reachFixture` jar (`kettle.reach.*`) carrying nullable types /
nullable-primitive boxing, class-member operators, delegated & mutable properties, companion factories, default arguments,
monomorphic typealias (incl. alias-to-nested-type `LeafAlias = Tree.Leaf`, routed through 24-01's `classifierRef` fix) and
interface delegation. `FidelityReachProofTest` (19 rung-3 tests, both legs, real `DerivedJarAssembler`): all 8 v1.1 constructs
SHIPPED executing concrete values on Scala 3.3.8 AND 3.8.4; the generic-supertype delegation case REFUSED (`APPLIEDtpt`/162),
and two default-argument *call shapes* (companion-`apply` `Prefs(fontSize = 20)`, arbitrary-subset / nested-class omission)
REFUSED as located gaps matching the IR path's own v1.1 scoping. `FidelityReachDifferentialTest`: IR-oracle vs metadata-front-end
normalized-`KModule` equality over the whole fixture, green from construct one — **zero production code**, no
`kettle-metadata-frontend/src/main` spec-population needed. The 24-04 nested-plain-class `val`-accessor gap (`v()` vs kotlinc
`getV()`) confirmed to touch `Tree.Leaf` / `DefaultsOuter.Nested` (proofs exercise those structurally, not via field reads).
`requirements: []` — no tick this plan.
24-06 proved CPARITY-06's M batch (the "refuse more, ship less" boundary). `InnerAndValue.kt` added to `reachFixture`.
**Inner classes SHIP rung-3 both legs** (`InnerClassConsumerProofTest`): `new Outer.Inner(o, 5).describe()` = `"x:5"`
(folded `$outer` param, Option B, reads BOTH outer + inner state); identity control `"a:1|b:2"`. `InnerClassDifferentialTest`
— the FIRST fixture exercise of `MetadataClassExtractor.OUTER_BASE_NAME` / `isOuterGeneric` ("fully general but UNTESTED"
per its own KDoc since Phase 20): the metadata `$outer` synthesis produces a normalized `KModule` byte-identical to the
Phase-13 IR oracle for `Outer.Inner`, **zero front-end logic change**. Inner class of a generic outer (`GenericOuter.View`,
`isOuterGeneric`): LOCATED SKIP both legs (frozen mapper `INNER_CLASS` diagnostic, Java-interop fallback), matches the IR path.
**`@JvmInline value class` top-level-`fun` slice SHIPS both legs** (`ValueClassConsumerProofTest`): `render(mint(42L))` =
`"user-42"`, `slugify("Hello")` = `"hello"`, `twice(21)` = `42` (`kotlin.UInt` rides the same erase+mangle) — the metadata
front-end already populates `isValueClass`/`valueClassUnderlying`, zero mapper/emitter spec-population. Every deeper value-class
shape REFUSED with the located `FUTURE-05` diagnostic; `class AppliedIntRepo : GRepo<Int>` REFUSED loudly (`APPLIEDtpt`/162),
asserted not fixed. **`24-REACH-LEDGER.md` written** — the full per-construct CPARITY-06 record (all 10 v1.1 construct groups
have a shipped slice; 1 LOCATED SKIP; a bounded set of IR-path-matching refusals; `classifierRef` gap CLOSED (24-01);
EXTRACT-02 `PermittedSubclasses` still-deferred with the measured reason — real published Arrow is Java 8, no attribute
exists). Production code: ONE 2-line `kettle-metadata-frontend/src/main` fix (the value-class/annotation-class declaration
skip is now located at its own `SourceFile` — the last unlocated front-end diagnostic). `kettle-model`/`kettle-mapper`/
`kettle-tasty-emitter`/`kettle-consumer` `src/main` byte-unchanged. `requirements: []` — no tick this plan.
Phase 19 closed 2026-09-04 with a **GO** verdict (`19-SPIKE-VERDICT.md`) — both foundation blockers resolved by
measurement on both matrix legs. Phase 20 closed 2026-09-05, 7/7 plans, both-legs gate green
(`20-GATE-EVIDENCE.md`): the real `kettle-metadata-frontend` module (`MetadataReader`/`ClasspathIndex`/
`AsmClassFacts`/`JvmSignatureFacts`/`MetadataTypeMapper`/`MetadataMemberExtractor`/`MetadataClassExtractor`/
`MetadataModuleExtractor`) reconstructs the core v1.0 surface from `@Metadata` + ASM alone, the classpath-wide
classifier resolver (EXTRACT-03) indexes every dependency-jar entry up front, the differential-equivalence
harness (EXTRACT-05) proves structural equality against the shipped IR-plugin oracle, and CPARITY-01's rung-3
proof executes a plain class / both variance directions / object+companion / `@JvmMultifileClass` facade
against a real derived jar on both Scala 3.3.8 and 3.8.4 — EXTRACT-01/02/03/05/06 and CPARITY-01 all Validated
(EXTRACT-02's `PermittedSubclasses` field documented as captured-but-unconsumed, deferred to Phase 21 with the
sealed-hierarchy construct). Zero `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` changes across
the whole phase. Phase 21 closed 2026-09-05, 6/6 plans, both-legs gate green (`21-GATE-EVIDENCE.md`): the real
`kettle-consumer` module (`DerivedJarAssembler.assemble()`, promoted from Phase 19's throwaway helper) emits a
deterministic derived jar for a plain Kotlin `data`/`enum`/multi-file-nested-`sealed`-hierarchy fixture by
copying every sidecar-referenced `.class` into a Kettle-owned work dir and running the unchanged
`RuntimeBackingPass`/`TastyAttributionPass`; `apply`/`unapply`/`copy`, `values`/`fromOrdinal`, and an exhaustive
`match` at both levels of the two-level sealed hierarchy all execute on both Scala 3.3.8 and 3.8.4, with a
falsifiable exhaustivity control and `Mirror.ProductOf`/`Mirror.SumOf` derivation (zero Kettle code, CPARITY-05
explicitly not ticked); the cross-class refuse-to-seal negative control (a missing subclass degrades to an
unsealed parent with a located diagnostic, never a dangling `@Child`) and the substitution negative control
(the derived jar wins only by classpath substitution, never prepending) both hold against the real assembler —
DJAR-01/02/03 and CPARITY-02/03 all Validated (EXTRACT-02's `PermittedSubclasses` partial and
`MetadataTypeMapper.classifierRef`'s nested-class-name gap both remain documented, still-open, carried forward
to Phase 22). Zero `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` changes across the whole
phase. Phase 22 closed 2026-09-05, 7/7 plans, both-legs gate green (`22-GATE-EVIDENCE.md`): a plain Kotlin
extension function resolves via Scala 3 dot-syntax (`Point(3,4).doubled().x` → `6`), a `context(logger: Logger)`
function via implicit `given` and explicit leading `using` (→ `15`), and an extension operator via symbolic
`+` (`(Point(1,1) + Point(2,2)).x` → `3`) — the operator alias routed through a Kettle-authored `Point$package$`
facade `Forwarder`, the dependency jar's own classes SHA-256-unchanged (CPARITY-04); `Mirror.ProductOf[Money]`
(both fields) and a discriminating `Mirror.SumOf[Shape].ordinal` derive and execute from a plain jar with zero
hand-rolled Mirror code (CPARITY-05, its own dedicated `MirrorFormalValidationTest`); a too-new `@Metadata`
version reads leniently with exactly one `<module>`-level diagnostic and never an abort, the `@Metadata`-less
refusal separate (EXTRACT-04); and a real `jarsigner`-signed jar (signature stripped, manifest regenerated) plus
a toy JEP 238 MRJAR (every `META-INF/versions/9/` copy TASTY-patched, `Multi-Release: true` preserved) each
assemble and execute on both legs — full support, no refusal invoked (DJAR-04). EXTRACT-04 + DJAR-04 +
CPARITY-04/05 all Validated. The one pre-blessed pickler-boundary exception this phase — 22-02's
extension-operator-alias routing in `kettle-mapper`/`kettle-tasty-emitter` `src/main` — is named and traced
file-by-file; `kettle-model/src/main` byte-unchanged the whole phase. EXTRACT-02's `PermittedSubclasses` partial
and `MetadataTypeMapper.classifierRef`'s nested-class-name gap both remain still-open, carried forward to Phase
24.

**Phase 23 close (23-05, 2026-09-06):** the `dev.kettle.consumer` Gradle plugin ships — a Scala 3 Gradle
consumer applies one plugin + a normal `implementation(...)` and gets consumer-generated TASTY with no
manual step, via a `KettleDerivedJarTransform` `@CacheableTransform` (custom `dev.kettle.derived` attribute,
`ConsumerMain` invoked out of process via `ExecOperations`) — NOT a scalac plugin. `ConsumerTransformAcceptanceTest`:
real nested `GradleRunner` build, `:compileScala` `SUCCESS` + real JVM execution to `8` + `TASTY` attribute on
the substituted `runtimeClasspath` jar, both legs (`BUILD SUCCESSFUL` 3.3.8 `43s` / 3.8.4 `24s`).
`ConsumerTransformCachingTest`: second build a no-op (marker `0`), dependency-hash bump + `scalaVersion`-param
bump both cache-MISS — DELIVER-02 proven at transform-cache-invalidation granularity. `checkConsumerPurity`:
new automated gate, zero `org.gradle` on any `kettle-consumer` classpath (DELIVER-03). Both-legs full gate
green (3.3.8 `6m41s`, 3.8.4 `6m58s`; 1415 tests / 0 / 0). DELIVER-01/02/03 all Validated. **No pre-blessed
pickler-boundary exception this phase** — `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`
`src/main` all byte-unchanged (contrast Phases 20-22, each of which had one). All new code is in
`kettle-gradle-plugin/src/main` + `build.gradle.kts` edits. EXTRACT-02's `PermittedSubclasses` partial and
`MetadataTypeMapper.classifierRef`'s nested-class-name gap confirmed untouched again — carried to Phase 24.

**Phase 24 close (24-07, 2026-09-06):** the v1.2 milestone's falsifiable acceptance gate holds. Both-legs
full gate green (3.3.8 `8m 4s`, 3.8.4 `4s`; 1492 tests / 0 / 0, byte-identical both legs — up from Phase
23's 1415); all three purity guards (`checkFrontendPurity`/`checkModelPurity`/`checkConsumerPurity`) green;
the 5-class differential-equivalence suite (19 tests) green both legs; the 16-class `--rerun` regression
guard over every Phase-24 test class green both legs; both showcases rebuilt + executed both legs, output
byte-identical (module one expected JVM identity-hashcode literal). **CVALID-01**: the real published
`io.arrow-kt:arrow-core-jvm:2.2.3` jar (Arrow's own build grep-asserted free of `dev.kettle`) produces a
derived jar a real Scala 3 consumer compiles `-Werror` and executes on BOTH matrix legs, headless
(`ArrowConsumerProofTest`) AND end-to-end via the real `dev.kettle.consumer` Gradle plugin
(`ArrowTransformAcceptanceTest`), with `-Ycheck:all` PASSED on BOTH legs. **CVALID-02**: a REAL second
kotlinc major (1.9.25 vs the pinned 2.4.0) both derive with zero diagnostics/skips and execute
`2|2|7|A3|By` on both legs, `-Ycheck:all` green on the kotlinc-1.9.25 TASTY on both legs. **CPARITY-06**:
"refuse more, ship less" pre-blessed close — all 10 v1.1 construct groups SHIPPED a slice both legs
(nullable types, operators, delegated/mutable properties, companion factories, default arguments,
`typealias`, interface delegation, single-level inner classes, `@JvmInline value class` + unsigned
primitives, generic-constructor inference), 1 LOCATED SKIP (generic-outer inner class), a bounded set of
REFUSED cases all matching the pre-existing IR-plugin path's own limits (`24-REACH-LEDGER.md`). The
`MetadataTypeMapper.classifierRef` dot-vs-`$` gap CLOSED (24-01); EXTRACT-02's `PermittedSubclasses` STILL
DEFERRED with a measured reason (real published Arrow is Java 8 bytecode — no `PermittedSubclasses`
attribute exists at that JVM target; nothing in scope forces its consumption). **NO pre-blessed
pickler-boundary exception this phase** — `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
`kettle-consumer`/`kettle-compiler-plugin` `src/main` ALL byte-unchanged the whole phase; all new
production code is `kettle-metadata-frontend/src/main` (4 files, in-scope front-end) +
`kettle-gradle-plugin/src/main` (2 files, in-scope delivery layer). CPARITY-06, CVALID-01, CVALID-02 all
Validated — see `24-GATE-EVIDENCE.md` + `.planning/FEATURE-PARITY.md`'s new "Consumer-Side (v1.2)" section.
**v1.2 "Consumer-Side TASTY Generation" is COMPLETE: 6/6 phases, 36 plans, 22/22 requirements Validated.**
Ready for `/gsd:audit-milestone`.
