# Project Research Summary

**Project:** Kettle (Kotlin-to-TASTY compiler plugin)
**Domain:** Cross-language JVM compiler tooling **Researched:** 2026-08-01 **Confidence:** MEDIUM-HIGH

## Executive Summary

Kettle is building something with no direct precedent: a Kotlin compiler plugin that emits Scala 3's TASTY binary format
so Scala 3 projects can consume Kotlin libraries with native fidelity. The single most consequential finding across all
four research dimensions is the same fact stated four different ways — **there is no public library for writing TASTY.**
`tasty-query` reads it; `dotc`'s internal `TreePickler` writes it but is hard-wired to a live compiler's `Symbol`/
`Context` graph and cannot be embedded. Kettle must build a from-scratch tree-walking pickler on top of `tasty-core`'s
low-level buffer/format primitives, using `dotc`'s pickler source as a design reference, never a dependency.

The recommended approach: hook Kotlin's `IrGenerationExtension` (the single most stable extension point available, since
K1/FIR-frontend extensions are either gone or explicitly unstable), extract a language-neutral intermediate model, run
it through a pure-function semantic mapper into a Scala 3 tree model, and pickle that with a custom `tasty-core`-based
emitter. Five clean, largely mechanical mappings (classes, generics/variance, objects, top-level defs, enums) form the
foundation; two harder, higher-value mappings (data classes, sealed hierarchies) require real design decisions and
depend on each other; and method-body IR translation for control flow is a hidden, cross-cutting dependency underneath
nearly every checkbox in PROJECT.md — it's not a separate feature, it's what makes every other feature real rather than
empty scaffolding.

The key risk is not effort volume, it's false confidence: TASTY that "parses" is not proof of correctness. Only a real
`scalac` compile-and-run round trip catches the failure modes that actually matter (wrong nullable-type erasure,
incomplete sealed-hierarchy metadata, extension-method import ambiguity). This is why the research strongly recommends
building the three-tier test pyramid (parse → semantic diff → real-compiler round trip) as one of the very first phases,
not a late addition — it directly serves the project's own explicit "comprehensive test coverage" priority, and every
subsequent feature phase should be held to the tier-3 bar, not just tiers 1–2.

## Key Findings

### Recommended Stack

Kotlin 2.4.0 targeting only `IrGenerationExtension` (no FIR frontend extensions needed, since Kettle only reads
fully-resolved IR rather than injecting new Kotlin-visible declarations) — this confines exposure to the most stable
slice of an inherently unstable plugin API. TASTY writing is built on `org.scala-lang:tasty-core_3` (buffer/format
primitives only, not the full compiler), with `ch.epfl.scala:tasty-query_3` used read-only for stdlib symbol resolution
and semantic-diff test verification, and a full `scala3-compiler_3` reserved strictly for the acceptance-test oracle.
Arrow Meta is dead (archived April 2025, pre-K2) — scaffold instead from the official `Kotlin/compiler-plugin-template`.

**Core technologies:**

- `org.jetbrains.kotlin:kotlin-compiler:2.4.0` (`compileOnly`, not `-embeddable`) — the plugin SPI, matches the official
  template
- `org.scala-lang:tasty-core_3` — hand-write the pickler on these primitives; no writer library exists to depend on
  instead
- `ch.epfl.scala:tasty-query_3:1.8.0` — read-only test oracle for semantic-diff verification, much lighter than booting
  a full `scala3-compiler`
- Gradle 9.6.1, two separate artifacts (`compiler-plugin` + `gradle-plugin`) to avoid classloader conflicts — a
  documented, well-known trap for Kotlin plugin authors

### Expected Features

**Must have (table stakes) — mirrors PROJECT.md's Active requirements:**

- Classes/interfaces + inheritance, generics/variance, objects/companion objects, top-level functions/properties, enum
  classes — clean, mostly mechanical mappings once the pipeline exists
- Data classes → case classes and sealed hierarchies → sealed trait + case classes (**not** Scala 3 `enum` — Kotlin
  sealed hierarchies allow heterogeneous, cross-file subclass shapes `enum` can't represent)
- Extension functions → Scala 3 extension methods (Arrow's entire API surface is delivered this way)
- Method-body IR translation for control flow — the hidden dependency underneath almost every other checkbox; signatures
  are trivial, faithfully translating what's *inside* is where the real complexity lives
- End-to-end Arrow validation against its stable surface (`Either`, `Ior`, extension functions, generics) and a
  comprehensive per-feature automated test suite (explicit user priority)

**Should have / v1.x (differentiators):**

- Default & named parameters, operator overloading, delegated properties, companion factory → `apply` patterns
- Nullable-type fidelity (`T?` → `T | Null`, see Critical Pitfalls) — real decision, deferred until there's a concrete
  downstream consumer to validate the explicit-nulls interaction against

**Defer / explicitly out of scope (anti-features):**

- Coroutines/`suspend` (open-ended CPS-transform problem, no Scala 3 equivalent), full Java-interop annotation
  semantics, Kotlin Multiplatform constructs, Arrow's `Raise`/context-receiver DSL (still experimental upstream),
  reified generics, byte-for-bit `lazy val` reconstruction

### Architecture Approach

Five-module pipeline: `kettle-model` (zero compiler deps, the intermediate model + Scala3 tree model — the seam a future
Scala 2 path will also target) → `kettle-mapper` (pure functions, most heavily unit-testable component) →
`kettle-tasty-emitter` (built on `tasty-core`, never on `scala3-compiler`) → `kettle-compiler-plugin` (the
`IrGenerationExtension` hook) → `kettle-gradle-plugin` (kept as a separate artifact to avoid classloader conflicts). A
dedicated `kettle-testkit` module validates the emitter in isolation via hand-built fixtures and a real Scala 3
toolchain acting purely as an oracle, before the Kotlin-reading side needs to be trusted at all.

**Major components:**

1. **IR Extractor** — walks `IrModuleFragment` once per module (post Fir2Ir, pre-JVM-lowering), producing the neutral
   intermediate model
2. **Semantic Mapper** — pure transform, intermediate model → Scala 3 tree model (case
   class/sealed/extension/enum/variance rules)
3. **TASTY Emitter** — custom pickler on `tasty-core`, resolves external stdlib refs via read-only `tasty-query` lookups
   rather than hand-encoding them

A key architectural consequence of the compile-time/runtime split: **method bodies mostly don't need to be real code**
in emitted TASTY (only signatures are typechecked by consumers), except for `inline`/given-macro support — which is out
of v1 scope. This should shape effort allocation directly: invest heavily in signature/shape fidelity everywhere, invest
in body fidelity only where truly required.

### Critical Pitfalls

1. **No TASTY writer library exists** — budget for a bespoke pickler as core architecture, not a detail to discover
   mid-implementation; cross-validate every emitted file both structurally (`tasty-query`) and via a real `scalac` round
   trip.
2. **TASTY compatibility is one-directional and version-floored** — pin a documented minimum Scala 3 version (3.3 LTS is
   the ecosystem-recommended floor) and CI-test against it, not just the newest installed version; Scala 3.8+ introduced
   a structural break that even Scala 2.13's TASTy reader can never bridge.
3. **Sealed-hierarchy exhaustiveness needs whole-module knowledge before emission** — a naive per-file/per-class plugin
   phase will silently under-report cross-file subclasses; this must be an explicit two-pass process (discover all
   subclasses, then emit).
4. **`T?` is not `Option[T]`** — Kotlin's nullable types erase to a plain reference; the ABI-faithful target is Scala
   3's `T | Null` under explicit nulls, matching erasure. Mapping to `Option` silently breaks the calling convention for
   any real cross-language call.
5. **"Parses as valid TASTY" proves nothing** — only a genuine `scalac` compile-and-execute round trip against real call
   sites catches semantic and runtime mismatches; this must be the acceptance bar per feature, not a single deferred
   end-to-end test.

## Implications for Roadmap

Based on research, suggested phase structure:

### Phase 1: Foundation & Verification Harness

**Rationale:** Pitfalls research is explicit that the three-tier test pyramid (parse → semantic diff → real-compiler
round trip) must exist from day one, not be bolted on later — it's the only thing that actually catches the failure
modes this domain produces. Architecture research independently arrives at the same conclusion via `kettle-testkit`.
**Delivers:** Module scaffolding (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`,
`kettle-gradle-plugin`, `kettle-testkit`), pinned Kotlin/Scala 3/tasty-core version matrix in CI, the verification
harness itself (structural, semantic-diff, and real-`scalac` round-trip test tiers) proven against a trivial placeholder
artifact. **Addresses:** Test-suite requirement from PROJECT.md **Avoids:** Pitfall 10 ("parses" ≠ "correct"), Pitfall 2
(version-floor drift), Pitfall 8 (Kotlin plugin API instability — establish the compatibility-matrix discipline early)

### Phase 2: TASTY Emitter Core

**Rationale:** Architecture and Stack research agree the emitter should be built and proven standalone (hand-built
tree-model fixtures, no real `kotlinc` needed) before the Kotlin-reading side is trusted at all. **Delivers:** A working
pickler on `tasty-core` primitives that can emit a minimal class TASTY a real Scala 3 compiler accepts as a dependency;
stdlib symbol resolution via read-only `tasty-query` lookups. **Uses:** `tasty-core`, `tasty-query` (stack)
**Implements:** TASTY Emitter component (architecture)

### Phase 3: Kotlin IR Extraction & Core Type Mapping

**Rationale:** First real vertical slice through the whole pipeline, scoped to the cleanest, most mechanical mappings so
the plumbing (compiler plugin → Gradle wiring → emitter) is proven end-to-end before harder features arrive.
**Delivers:** `IrGenerationExtension` hook, IR Extractor + intermediate model, mapper rules for
classes/interfaces/inheritance, generics/variance, top-level functions/properties; Gradle plugin wiring so `.tasty`
lands next to `.class` in a real build. **Addresses:** Classes/interfaces, generics/variance, top-level
functions/properties (FEATURES.md table stakes)

### Phase 4: Data Classes & Enum Classes

**Rationale:** Both are clean, largely independent mappings once core class translation exists; data classes are also an
explicit prerequisite for sealed-hierarchy fidelity (most real sealed subtypes, including Arrow's, are data classes).
**Delivers:** Data class → case class mapping (correct `copy`/`equals`/`hashCode`/`unapply` shape, not a copy of
Kotlin's synthetic methods), enum class → Scala 3 `enum` mapping. **Addresses:** Data classes, enum classes
(FEATURES.md)

### Phase 5: Sealed Hierarchies

**Rationale:** Depends on data classes (Phase 4) and is architecturally the highest-risk table-stakes feature — Pitfall
3 requires a two-pass whole-module design, not an incremental extension of per-class emission. **Delivers:** Two-pass
sealed-supertype → subclasses discovery, sealed trait + case-class emission (never Scala 3 `enum` for this case),
multi-file and nested/multi-level hierarchy support. **Avoids:** Pitfall 3 (incomplete cross-file subclass discovery),
Pitfall 4 (non-transitive sealed / exhaustiveness strictness asymmetry)

### Phase 6: Extension Functions & Objects/Companion Objects

**Rationale:** Both are needed together for Arrow-realistic code (construction helpers mix extension-function and
companion-object patterns); extension functions are Arrow's primary method-delivery mechanism. **Delivers:** Extension
method emission with correct `Extension` TASTY tagging, companion-object linkage, companion factory patterns.
**Avoids:** Pitfall 7 (extension-method import ambiguity — verify the target Scala 3 version has SIP-54 multi-source
overloads)

### Phase 7: Method-Body IR Translation

**Rationale:** Flagged by all three non-stack research dimensions as the hidden, load-bearing dependency underneath
every feature above — a perfectly-shaped empty case class or sealed hierarchy is trivial; one whose methods run real
logic (as in Arrow) needs faithful control-flow translation. Positioned after the shape-level features so translation
has concrete, realistic bodies to target from the features already built. **Delivers:** `if`/`when`/call translation
sufficient for `when`-over-sealed-type to become a genuine Scala 3 `match` with working exhaustiveness checking.
**Addresses:** Method-body IR translation, `when`↔`match` exhaustiveness (FEATURES.md)

### Phase 8: Arrow Real-World Validation

**Rationale:** Synthetic per-feature tests won't catch the combinations a real library exercises (a sealed hierarchy
whose members also have extension functions and variance, at volume). This is the project's own stated acceptance bar,
applied as a dedicated phase rather than an afterthought. **Delivers:** End-to-end validation against Arrow's stable
surface (`Either`, `Ior`, `Option`, extension-function-delivered operations, generics-with-variance at volume),
explicitly excluding `Raise`/context-receiver APIs; the concrete "a real Scala 3 project compiles against it" acceptance
test named in PROJECT.md. **Addresses:** Real-world validation requirement (PROJECT.md, FEATURES.md)

### Phase Ordering Rationale

- Foundation and emitter core come first because architecture research is explicit that the emitter should be provable
  in isolation (hand-built fixtures) before the Kotlin-reading side needs to be trusted — this avoids debugging two
  unproven systems at once.
- Data classes before sealed hierarchies is a hard dependency, not a preference (FEATURES.md dependency graph).
- Method-body translation is placed after the shape-level features (not folded into each one, not left to the very end)
  so it has realistic, already-built target shapes to translate into, while still landing before the Arrow validation
  phase that needs real logic to actually run.
- Arrow validation is last because it's explicitly a stress test for combinations, not a substitute for per-feature
  correctness — it needs the full feature set in place to be meaningful.

### Research Flags

Phases likely needing deeper research during planning:

- **Phase 2 (TASTY Emitter Core):** No public writer exists; exact section-write order/header format details need direct
  inspection of `TastyPickler.scala`/`TreePickler.scala` source, not just this research pass.
- **Phase 5 (Sealed Hierarchies):** Two-pass whole-module analysis design has no prior art for this exact cross-language
  combination — needs careful design during planning, with explicit multi-file test fixtures from the start.
- **Phase 7 (Method-Body IR Translation):** Largest, least-scoped item in the whole feature set (flagged HIGH complexity
  in FEATURES.md); likely needs its own scoping pass to bound what control-flow subset is realistic for v1.

Phases with standard patterns (skip research-phase):

- **Phase 3 (Core Type Mapping):** Classes, generics/variance, objects, and top-level defs are described as near-1:1
  JVM-level mappings across all four research docs — comparatively low ambiguity.
- **Phase 4 (Data Classes & Enums):** Both have well-documented target shapes (Scala case classes, Scala 3 `enum`) with
  clear, established Scala-side conventions to match.

## Confidence Assessment

| Area         | Confidence  | Notes                                                                                                                                                                                                                                                                    |
|--------------|-------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Stack        | MEDIUM-HIGH | Kotlin plugin architecture and TASTY writer/library-availability facts verified directly against official docs and live source (JetBrains template, scala3 repo); exact patch versions for test-tooling libraries recommended for re-confirmation at implementation time |
| Features     | MEDIUM      | Table-stakes JVM-level shapes are well-grounded in official docs; exact TASTY tree-tagging mechanics and some Kotlin-internal bytecode specifics (coroutines, delegates) are inferred/cross-sourced rather than spec-verified line-by-line                               |
| Architecture | MEDIUM-HIGH | Extension-point mechanics and TASTY module boundaries verified against official docs/source; exact internal pickling sequence is inferred from dotc source structure, not exercised hands-on                                                                             |
| Pitfalls     | MEDIUM-HIGH | TASTY versioning, exhaustiveness rules, and Kotlin plugin API instability verified against current official docs/blog/YouTrack; several specific Kotlin→Scala semantic-mismatch conclusions are reasoned analysis, since no prior art does this exact translation        |

**Overall confidence:** MEDIUM-HIGH

### Gaps to Address

- Nullable-type target (`T | Null` vs plain type) needs an explicit decision before implementation reaches that
  mapping — depends on whether validation/consumer projects enable Scala 3 explicit nulls (Features, Pitfalls).
- Exact TASTY minor version corresponding to the intended Scala 3 LTS floor wasn't pinned to a precise number — confirm
  against `TastyFormat.scala` history when the target version is finalized (Stack).
- Whether `IrGenerationExtension` alone is sufficient for full v1 feature fidelity (vs. ever needing a FIR extension)
  should be validated empirically once implementation starts on the harder features (Architecture, Stack).
- No independent prior art exists for "Kotlin→TASTY translation semantics" as a whole — several reasoned conclusions
  (nullable mapping, interface linearization mismatch, sealed two-pass design) should be validated with small empirical
  spikes early, not trusted as settled fact (Pitfalls).
- Current Arrow module/version structure should be re-confirmed at implementation time — library surfaces shift, and
  this research targeted the modern, non-HKT-emulation-era API (Features).

## Sources

### Primary (HIGH confidence)

- kotlinlang.org — Custom compiler plugins, K2 compiler migration guide, compatibility guide for 2.4.x, sealed
  classes/interfaces, nullability in Java and Kotlin
- github.com/Kotlin/compiler-plugin-template — official JetBrains scaffold (fetched directly)
- github.com/scala/scala3 — `TastyFormat.scala`, `tasty-core` module contents (fetched directly)
- docs.scala-lang.org — An Overview of TASTy, Binary Compatibility, SIP-54 (Multi-Source Extension Overloads)
- scala-lang.org/blog — State of the TASTy reader (2026-02-20)
- github.com/scalacenter/tasty-query — confirmed read-only scope
- arrow-kt.io — Either & Ior, typed errors / Raise DSL, own error wrappers
- YouTrack KT-49508 — Stabilize the K2 Compiler Plugin API (open tracking issue)
- JetBrains/kotlin docs/fir/fir-plugins.md, IrGenerationExtension.kt source

### Secondary (MEDIUM confidence)

- WebSearch cross-checks: Arrow Meta archive status, kctfork/kotlin-compile-testing versions, tasty-query release
  cadence, Scala 3.8/3.9 LTS status
- Community deep-dives: Kotlin suspend/continuation internals, reified generics, Scala trait linearization (Noel Welsh)
- kt.academy, Xebia, bnorm.dev — Kotlin/Scala compiler plugin implementation walkthroughs

### Tertiary (LOW confidence)

- ScalablyTyped — cited as a structural analogy for cross-language translation pipelines, not direct precedent (targets
  source generation, not binary compiler artifacts)
- Byte-level Kotlin delegate/coroutine bytecode framing — secondary community write-ups, not official spec

---
*Research completed: 2026-08-01*
*Ready for roadmap: yes*
