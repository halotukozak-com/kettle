# Pitfalls Research

**Domain:** Cross-language JVM compiler tooling — Kotlin-to-TASTY compiler plugin (Kettle)
**Researched:** 2026-08-01 **Confidence:** MEDIUM-HIGH (TASTY versioning and exhaustiveness rules verified against
current official Scala docs/blog; Kotlin plugin API status verified against JetBrains docs/YouTrack; semantic-mismatch
conclusions are reasoned from verified primitives but the specific "Kotlin→Scala" combination is not independently
documented anywhere — flagged LOW where noted)

## Critical Pitfalls

### Pitfall 1: No library exists to

*write* TASTY — you are reimplementing scalac's internal pickler format, not a public API

**What goes wrong:**
Teams assume TASTY is "just a serialization format with a spec" (like `.class` files) and that some library (e.g.
`tasty-query`) can be used to emit it. In reality, `tasty-query` (the Scala Center's compiler-independent TASTY library)
is explicitly **read-only** — it parses and semantically analyzes `.tasty` files but has no write/emit API. The only
production writer of TASTY is scalac's own internal pickler (`dotty.tools.dotc.core.tasty`), which is not published as a
stable, standalone, embeddable artifact for third parties. Kettle is therefore building a from-scratch TASTY writer
against an internal compiler serialization format, not against a documented public API.

**Why it happens:**
The existence of an "Overview of TASTy" doc and a versioned spec creates a false impression that TASTY is like a
bytecode ISA with an independent encoder/decoder ecosystem. In practice the ecosystem has exactly one production writer
(scalac itself) and reading tools only exist because *reading* is the operation the ecosystem needed (Scala 2 interop,
tooling, IDEs). Writing was never a use case anyone else needed until now.

**How to avoid:**

- Do not scope-plan around "use library X to emit TASTY" — budget for building and maintaining a bespoke TASTY
  tree-builder + pickler from the spec and, more importantly, from reading scalac's own pickler source as the ground
  truth (the spec doc lags the real implementation on edge cases).
- Cross-validate every emitted `.tasty` file two ways: (a) can `tasty-query` read it back into a coherent semantic
  model, and (b) can an unmodified `scala3-compiler` of the target version load it as a classpath dependency and
  typecheck real call sites against it (see Pitfall 10 — this second check is the only one that actually proves
  correctness).
- Track scalac's dotty repo (not just the spec doc) for pickle-format changes between minor versions; treat the spec as
  documentation of intent, the source as ground truth.

**Warning signs:**

- Emitted TASTY "parses" with `tasty-query` but the corresponding Scala 3 project gets `TypeError`/`ClassfileError`/
  `MissingRequirementError` at the call site — this is the single biggest false-confidence trap in the whole project
  (see Pitfall 10).
- Scala 3 patch releases (3.x.y → 3.x.z) that shouldn't change anything start breaking consumption — indicates you
  accidentally depended on non-guaranteed internal pickle details rather than the stable subset.

**Phase to address:**
Foundational — must be resolved (or explicitly risk-accepted) before any "TASTY emission" phase begins. This is core
architecture, not a detail to discover mid-implementation.

---

### Pitfall 2: Targeting the wrong TASTY/Scala-3 version boundary breaks every downstream consumer at once

**What goes wrong:**
TASTY is versioned per Scala 3 **minor** release (format `major.minor-experimental`), and compatibility is
**one-directional**: Scala 3.x can consume TASTY produced by any Scala 3.y where y ≤ x, but not the reverse. If Kettle
pins its emitted TASTY version too new, every consumer on an older (even by one minor version) Scala 3 toolchain fails
to read it — with an error that looks like a Kettle bug but is actually a version-targeting decision. Verified further:
Scala 3.8 made a *structural* break — it started shipping `scala-library` compiled by Scala 3 itself (previously reused
the Scala 2.13 stdlib), introducing union types, capture-checking, and other constructs the older Scala 2.13
TASTy-reader can never parse. This proves the boundary is not just "bump a version number" — different Scala 3 eras can
rely on genuinely different foundational library shapes.

**Why it happens:**
"TASTY is versioned" reads as an implementation detail until a team actually ships a library and gets bug reports from
users on Scala 3.3 LTS while the team develops/tests against Scala 3.6+. Nobody tests against the *oldest* supported
version by default — CI naturally drifts toward "whatever's newest and installed."

**How to avoid:**

- Explicitly decide and document a minimum target Scala 3 minor version (Scala 3.3 LTS is the documented
  ecosystem-recommended floor for TASTY-dependent publishing) and compile/test Kettle's output against that floor
  version's `scala3-compiler`, not just the newest one.
- Add a compatibility matrix to CI: emit TASTY once, then attempt to load it with N pinned Scala 3 minor-version
  compilers (e.g., 3.3 LTS, 3.4, latest stable) as separate consumer smoke tests.
- Do not chase Scala 3.8+ compatibility promises (e.g. eventual "Scala 2.13 can read it") — that direction is explicitly
  a dead end per the 2026 TASTy reader status post: "Scala 2.13 TASTy reader will never be able to consume Scala 3.8 and
  later artifacts."

**Warning signs:**

- Works in the maintainer's local environment (latest Scala 3) but users on LTS report
  `TASTY signature has changed since compilation` or similar version-mismatch errors.
- CI has only one Scala 3 version pinned.

**Phase to address:**
TASTY-emission-core phase should fix and document the target version floor; a later validation/testing phase should add
the multi-version consumer matrix.

---

### Pitfall 3: Sealed hierarchy exhaustiveness depends on complete, whole-module knowledge of subclasses — Kotlin's per-file compiler plugin phases can see this incompletely

**What goes wrong:**
Scala's exhaustiveness checker (and the JVM-level `@Child` annotations that carry sealed-hierarchy metadata into
compiled artifacts so *separately compiled* consumers can still do exhaustiveness checking) require that, at the moment
the sealed supertype is finalized/emitted, **all** of its direct subclasses are known. Kotlin's own rule is looser:
subclasses just need to be in the same package **and the same compilation unit/module** — they may legally live in
different files. If Kettle's compiler-plugin phase processes and emits TASTY for a sealed class before the whole module
has been resolved (e.g., processing file-by-file, or using an IR-generation hook that runs before all sibling files'
class shapes are finalized), it can emit an incomplete children list. The Scala 3 consumer will then treat the hierarchy
as non-exhaustively coverable even when the Kotlin source was logically complete — or worse, silently accept a `match`
as exhaustive when a subclass is actually missing from the emitted metadata, producing a false sense of safety with a
real `MatchError` risk at runtime.

**Why it happens:**
Kotlin's compiler-plugin extension points (FIR checkers/generators, `IrGenerationExtension`) are designed around normal
Kotlin compilation, which doesn't require "all subclasses known before emitting the class" the way TASTY
sealed-hierarchy emission does. It's easy to wire a plugin that reacts class-by-class rather than doing a dedicated
whole-module discovery pass first.

**How to avoid:**

- Implement sealed-hierarchy handling as an explicit two-pass process: Pass 1 walks the entire module's IR/FIR to build
  a complete sealed-supertype → subclasses map; Pass 2 emits TASTY only after Pass 1 is complete for the whole
  compilation unit.
- Never emit a sealed class's TASTY node opportunistically the first time it's encountered — always look it up in the
  pre-built complete map.
- Add golden tests specifically for sealed hierarchies whose subclasses are spread across multiple Kotlin files, and for
  sealed interfaces (Kotlin 1.5+ feature) as well as sealed classes, since interfaces have their own subclass-discovery
  path.

**Warning signs:**

- Adding a new subclass to a sealed hierarchy in a *different file* from the sealed root causes Scala-side
  exhaustiveness checks against the library to remain stale/incomplete without any Kettle-side error.
- Any test with a single-file sealed hierarchy passes but the identical hierarchy split across two files fails — a
  strong signal of a single-file-scoped assumption baked into the plugin phase ordering.

**Phase to address:**
Sealed-hierarchy generation phase; explicitly needs multi-file/multi-class integration tests, not just per-class unit
tests. Flag for deeper research when planning this phase.

---

### Pitfall 4:

`match` exhaustiveness is a warning in Scala by default, an error in Kotlin — asymmetric strictness creates false
confidence

**What goes wrong:**
Kotlin (since 1.7) makes non-exhaustive `when` over a sealed type a hard compile **error** when used as an expression.
Scala 3, by contrast, reports non-exhaustive `match` over a sealed hierarchy as a **warning** ("match may not be
exhaustive") unless the consuming project explicitly enables `-Werror`/`-Xfatal-warnings`. If Kettle's pitch to Kotlin
library authors is "your sealed hierarchy gets exhaustiveness checking for free in Scala," that claim is only true for
Scala consumers who've opted into fatal warnings — by default, a Scala consumer with a stale/incomplete `match` will
compile with a warning and get a runtime `MatchError` in production, exactly the failure mode sealed classes exist to
prevent. Additionally, Scala's `sealed` is explicitly **not transitive**: a sealed trait's direct children are
exhaustiveness-checkable, but if those children are not *themselves* sealed, matching on one of them re-opens
non-exhaustiveness. A naive one-level-only translation of Kotlin's sealed hierarchy (which nests exhaustiveness at every
level of a sealed class tree) can silently lose exhaustiveness guarantees at deeper levels if intermediate Kotlin sealed
subclasses aren't also marked `sealed` on the Scala side.

**Why it happens:**
Both languages market "sealed = exhaustive pattern matching," so the assumption of equivalence is natural but wrong at
the default-tooling-strictness level, and wrong at the "sealed is transitive" level too.

**How to avoid:**

- Document explicitly (in generated docs or a companion README for consumers) that Scala consumers should enable
  `-Werror` (or at minimum treat this specific warning as fatal) to get equivalent safety to Kotlin's default.
- When translating a multi-level Kotlin sealed hierarchy, mark every intermediate node `sealed` on the Scala side too,
  not just the root — verify this recursively in tests, not just for two-level hierarchies.

**Warning signs:**

- Any test suite that only checks "top-level sealed hierarchy is exhaustive" and doesn't test nested/multi-level sealed
  class chains from real code (Arrow has several).

**Phase to address:**
Sealed-hierarchy phase (translation correctness) + documentation/DX pass (consumer guidance). Confidence: HIGH for the
warning-vs-error asymmetry (verified against Kotlin discussion threads on the 1.6→1.7 change and general knowledge of
scalac's default warning behavior); MEDIUM for exact current scalac wording.

---

### Pitfall 5: Kotlin nullable `T?` is not Scala

`Option[T]` at the runtime/ABI level — mapping it that way breaks binary layout and JVM interop simultaneously

**What goes wrong:**
It's tempting to translate Kotlin's `T?` to Scala's `Option[T]` because both "represent absence," but they are not the
same thing at the JVM level. Kotlin's `T?` erases to the *same* JVM type as `T` (a plain reference that may be `null`,
with nullability tracked only via `@Nullable`/`@NotNull` annotations or Kotlin-specific metadata) — there is no wrapper
object. Scala's `Option[T]` is a real heap-allocated (or in some cases optimized) sum type with `Some`/`None` — a
structurally different value with a different JVM signature. If Kettle maps `T?` parameters/returns to `Option[T]` in
the emitted TASTY signatures, the Scala-visible method signature will not match the actual Kotlin-compiled bytecode
signature underneath it — call sites will either fail to link (wrong descriptor) or, worse, "work" at the type level but
pass/expect the wrong actual values (unwrapped null vs `Some`/`None`) causing `ClassCastException` or silent corruption
at runtime. The far more faithful mapping is Scala 3's **explicit nulls** feature: `T | Null`, which is a
compile-time-only union type that erases to plain `T` at runtime — this actually matches Kotlin's `T?` representation
(same erasure, same "just a possibly-null reference" runtime shape). This does require the consuming Scala project to
compile with `-Yexplicit-nulls` to get full type-safety benefit, and without it, `T | Null` still behaves correctly at
the JVM level (it's the same erased type), just without the Scala-side null-safety diagnostics.

**Why it happens:**
"Both are ways of saying optional" is true at the conceptual API-design level and false at the
ABI/runtime-representation level — exactly the kind of "looks similar but isn't" trap that causes rewrites, because the
bug only surfaces when real bytecode calls the real emitted signature, not in a synthetic unit test that only checks
types.

**How to avoid:**

- Map `T?` → `T | Null` in emitted TASTY (matching JVM erasure), not `Option[T]`.
- Never introduce wrapper allocation (`Option`, custom `Optional`-like types) for a Kotlin type that Kotlin itself
  represents as a plain possibly-null reference — any such translation changes the calling convention and must be
  treated as a correctness bug, not a design choice.
- Test with a real Scala 3 project that both compiles *with* and *without* `-Yexplicit-nulls`, to confirm the
  erasure-level compatibility holds regardless of that flag.

**Warning signs:**

- Any test that only asserts "the emitted type name contains `Option`" or "the emitted type name contains `| Null`"
  without executing an actual cross-language call and checking a `null` value flows through correctly end-to-end.

**Phase to address:**
Core type-translation phase (this is one of the first mapping decisions and touches nearly every emitted signature).
Flag for deep testing — needs runtime interop tests, not just type-shape tests. Confidence: MEDIUM-HIGH (Scala 3
explicit-nulls erasure behavior and Kotlin `T?` erasure are both individually well-established; the specific
recommendation to prefer `T | Null` over `Option[T]` for this translation is reasoned, not independently documented as
"the" answer anywhere found).

---

### Pitfall 6: Kotlin's interface-default-method conflict resolution is not equivalent to Scala trait linearization — naive

`extends X with A with B` translation can silently change method dispatch order

**What goes wrong:**
Kotlin supports single class inheritance plus multiple interface implementation, where conflicting default methods from
different interfaces force the implementing class to explicitly override and choose/combine behavior (`super<A>.foo()`
syntax) — there is no implicit linearization. Scala traits, by contrast, use C3-style linearization: when a class mixes
in multiple traits, `super` calls follow a computed linearization order, and diamond-shaped hierarchies resolve
implicitly based on mixin order (`class C extends A with B with D` — order matters and is implicit). If Kettle
translates a Kotlin class with a superclass + N interfaces into a Scala class with an
`extends X with I1 with I2 with ... with IN` chain, the resulting linearization-based `super` dispatch order in Scala
may not match the explicit, non-linearized resolution Kotlin actually performed — especially for interfaces whose
default methods call other default methods on the same interface (`super` chains). This is a genuine "looks similar but
isn't" gap: both look like "multiple interface inheritance," but the dispatch semantics differ once any default-method
conflict or `super` chaining exists.

**Why it happens:**
Multiple-interface-implementation superficially maps 1:1 onto Scala trait mixins, and for classes/interfaces with no
method-name overlap and no `super` calls, the translation is behaviorally identical — the mismatch only appears for the
harder cases (overlapping default methods, delegation chains), which are exactly the cases advanced libraries like Arrow
are more likely to exercise.

**How to avoid:**

- Preserve Kotlin's explicit resolution rather than relying on Scala's implicit linearization: where Kotlin source
  contains an explicit `super<InterfaceName>.method()` override resolving a conflict, emit that as an explicit
  forwarding override in the generated TASTY class body, rather than trusting mixin order to reproduce it.
- Build test cases specifically for diamond interface hierarchies with default methods that call other default methods,
  not just simple non-overlapping interfaces.

**Warning signs:**

- Tests only cover interfaces with disjoint method sets; no test exercises two interfaces implementing the *same* method
  signature with different default bodies.

**Phase to address:**
Interface/inheritance translation phase. Research flag: MEDIUM confidence — the individual mechanics (Kotlin explicit
override, Scala linearization) are well-established; interaction risk is reasoned rather than found as documented prior
art, since this is a novel cross-language translation nobody has publicly done before.

---

### Pitfall 7: Extension-method emission can hit ambiguity/import-resolution differences unrelated to your translation logic — Scala 3's own extension-resolution rules are still evolving

**What goes wrong:**
Kotlin resolves extension functions **statically** based on the declared (compile-time) type of the receiver at the call
site — always unambiguous once overload resolution completes, because Kotlin has no notion of "multiple imported
extensions with the same name colliding." Scala 3's extension-method resolution instead layers together: members in
scope, given-instance extensions, and imported extensions, with a documented historical gap where two *legitimately
different* extension methods sharing a name, imported from two different modules, produced a flat "ambiguous reference"
compile error even though the receiver types differed and resolution should have been possible. This was significant
enough to require a language change (SIP-54, "Multi-Source Extension Overloads") specifically to let the compiler try
each import and pick the one whose receiver type matches, rather than failing outright. This matters directly for Kettle
because it will be **auto-generating many extension methods** from Kotlin library code (Arrow especially — a library
that leans heavily on extension functions). If multiple generated Kotlin-derived extensions (or a generated extension
colliding with a hand-written Scala extension of the same name) get imported together in a consumer's scope, pre-SIP-54
semantics would produce false ambiguity errors that don't exist in the original Kotlin code, defeating the "drop-in
fidelity" goal. Confirm the target Scala 3 minor version has this SIP implemented before relying on multiple same-named
extensions being importable together — do not assume it's true of all currently-relevant Scala 3 versions.

**Why it happens:**
Kotlin's extension resolution model (single static dispatch, no import-source ambiguity concept) has no equivalent
failure mode, so a team porting extension functions naturally doesn't anticipate that the *target* language's resolution
algorithm has its own independent set of rules and historical gaps that have nothing to do with the correctness of the
generated TASTY itself.

**How to avoid:**

- Track which Scala 3 minor version stabilizes/ships the improved multi-source extension resolution and treat it as a
  floor version, similar to Pitfall 2's version-floor concern — don't let the two constraints (TASTY-version floor and
  extension-resolution floor) diverge without a documented decision.
- Build integration tests that import two or more generated extension methods with the same simple name (common in real
  Kotlin libraries with per-type `toX()` style extensions) into a single Scala 3 file and verify they resolve rather
  than just testing extensions in isolation.

**Warning signs:**

- Extension-method tests only ever import and call one extension at a time — never the realistic case of a consumer
  wildcard-importing an entire generated extensions object alongside other libraries.

**Phase to address:**
Extension-function generation phase; validation-against-Arrow phase (Arrow is extension-function-heavy, so this is
exactly where it will surface). Confidence: HIGH for the SIP-54 problem statement (verified directly against the
official SIP doc); MEDIUM for exactly which Scala 3 version ships it — verify at implementation time, don't assume
"current stable" already has it.

---

### Pitfall 8: The Kotlin compiler-plugin API itself is explicitly unstable across even minor Kotlin version bumps — Kettle's own build/release cadence becomes coupled to Kotlin's release cadence

**What goes wrong:**
JetBrains documents the Kotlin compiler plugin API as **Experimental** with no backward-compatibility guarantee: "a
plugin compiled with Kotlin 2.0.0 probably will not work with Kotlin 2.2.20 due to binary incompatible changes." Plugins
using FIR/frontend-related extension points (which Kettle will need, since sealed-hierarchy/exhaustiveness metadata and
full semantic type info require frontend, not just IR, access) are explicitly called out as needing more invasive
rewrites across Kotlin versions than IR-only plugins. JetBrains has an open, still-unresolved tracking issue (KT-49508,
"Stabilize the K2 Compiler Plugin API") — this is not a solved problem you can design around once and forget.

**Why it happens:**
Teams building on "the compiler plugin API" implicitly assume it behaves like a normal public library API (semver,
deprecation cycles) because it's reachable via normal Gradle/Maven artifacts and documented on kotlinlang.org — but
JetBrains explicitly disclaims stability for it.

**How to avoid:**

- Pin and CI-test against a specific known-good Kotlin compiler version per Kettle release; do not promise "works with
  any Kotlin 2.x" without an explicit compatibility matrix, tested per version, similar to the Scala-3-version matrix in
  Pitfall 2.
- Isolate FIR/frontend-touching code behind a clear internal seam so that a Kotlin version bump's required rewrite is
  localized, not scattered through the whole emitter.
- Budget ongoing maintenance time for "Kotlin bumped a minor version, plugin needs adjustment" as a recurring cost, not
  a one-time integration task — this is confirmed as a known, recurring pain point in the Kotlin plugin ecosystem (e.g.,
  Dokka's own K2-migration issue explicitly discusses staying on stable-only API surface for this reason).

**Warning signs:**

- Kettle only tested against one pinned Kotlin version in CI; no compatibility matrix; releases don't state a supported
  Kotlin version range.

**Phase to address:**
Project-setup/tooling phase (establish the version-matrix CI discipline early) and revisited every time Kotlin ships a
new minor version. Confidence: HIGH — directly sourced from JetBrains' own K2 migration guide and open YouTrack issue.

---

### Pitfall 9: Incremental compilation and a "must run after full resolution" plugin are in tension — naive integration silently produces stale or missing TASTY on rebuilds

**What goes wrong:**
Kotlin's incremental compiler tracks changed files and recompiles only the affected subset; Kettle's plugin conceptually
needs whole-module knowledge (see Pitfall 3 — complete sealed-hierarchy maps, complete extension-function inventories,
etc.) at the point it emits TASTY. If the plugin's extension point runs per-file/per-incremental-unit rather than being
explicitly wired to run (or invalidate its own outputs) whenever *any* file in the relevant module changes, incremental
rebuilds can silently emit TASTY based on stale cross-file information — a change to a sibling file (e.g., a new sealed
subclass added elsewhere) may not trigger regeneration of the sealed root's TASTY node.

**Why it happens:**
Kotlin's incremental compilation model is designed for compiling Kotlin correctly, not for satisfying a companion
whole-module emission tool's global-information dependency; this is a known category of pain even for well-established
plugins (Gradle build cache interaction with incremental compilation is separately known to be broken/order-sensitive),
so a bespoke cross-module-dependency plugin compounds an already-fragile area.

**How to avoid:**

- Explicitly disable or bypass incremental compilation for the Kettle plugin's own output (treat the plugin's run as
  effectively "full rebuild scope" for the TASTY-relevant analysis, even if `kotlinc` itself compiles incrementally)
  until/unless a specific incremental strategy for cross-file metadata (e.g., a persisted sealed-hierarchy index
  invalidated correctly) is deliberately designed and tested.
- Add a CI check comparing "clean build TASTY output" vs "incremental rebuild after touching one file" byte-for-byte (or
  semantically, via `tasty-query`) to catch staleness regressions automatically.

**Warning signs:**

- Local `./gradlew build` (clean) produces correct output, but repeated incremental builds during development produce
  subtly different/stale TASTY without an explicit test catching it.

**Phase to address:**
Build-integration phase, after core emission logic is proven; needs its own explicit test category ("incremental rebuild
correctness"), not just clean-build tests. Confidence: MEDIUM — general incremental-compilation fragility is
well-documented; the specific interaction with a whole-module-dependent plugin is reasoned, not found as documented
prior art (no other plugin does exactly this).

---

### Pitfall 10: "It parses as valid TASTY" is not evidence of correctness — the only real test is a Scala 3 compiler successfully typechecking real call sites and executing them

**What goes wrong:**
There are at least three independent failure modes that all look identical from "did it produce bytes that a TASTY
reader can open" perspective, but represent completely different (and increasingly severe) levels of brokenness:

1. Bytes are malformed / not valid TASTY at all → caught trivially by any reader.
2. Bytes are valid TASTY, `tasty-query` can build a coherent semantic model from them, **but** the semantic content is
   wrong (wrong type, wrong variance, wrong method signature, missing sealed child) → only caught by comparing the
   *meaning* against the original Kotlin source, not by "does it parse."
3. Bytes are valid TASTY, semantically match the original Kotlin *type shapes* correctly, **but** produce a runtime
   signature/behavior mismatch when actually called from compiled Scala 3 bytecode (see Pitfall 5's `Option` vs
   `T | Null` case as a concrete example) → only caught by an actual end-to-end compile-and-run test against real Scala
   3 call sites, never by static structural comparison alone. Teams commonly stop testing at level 1 or 2 because those
   are much easier to automate (parse-and-diff), and level 3 requires a full second toolchain (an actual Scala 3
   project, `scalac`, and runtime execution) wired into the test harness — exactly the class of work that gets deferred
   as "we'll add real integration tests later."

**Why it happens:**
Level 1/2 testing is fast, deterministic, and easy to unit-test in the Kotlin-plugin's own test suite (no
cross-toolchain dependency); level 3 testing requires standing up a genuine two-compiler pipeline (Kotlin plugin emits
TASTY → real `scalac`/`scala3-compiler` consumes it as a classpath dependency → compiles a Scala 3 source file that
calls into it → runs the result and asserts on runtime values). This is exactly the kind of infrastructure investment
that's easy to postpone.

**How to avoid:**

- Design the test harness from day one around a **three-tier verification pyramid**, not two: (a) structural/parse tests
  via `tasty-query` or similar, (b) semantic diff tests (does the emitted signature/variance/hierarchy match an expected
  golden model derived from the Kotlin source), and (c) full round-trip tests: real `scalac`/Scala-3-compiler compiles a
  hand-written Scala 3 test file against the Kettle-emitted classpath artifact and the result is *executed*, with
  assertions on actual runtime values (not just "it compiled").
- Treat tier (c) as the actual acceptance bar for every feature (sealed classes, data classes, extension functions,
  generics/variance) — this matches the project's own stated acceptance criterion ("a real Scala 3 project can add a
  Kotlin library built with Kettle as a dependency and `scalac` resolves/typechecks it") and should be applied
  per-feature during development, not deferred to a single end-to-end milestone test.
- For the Arrow validation target specifically, don't just "compile Arrow with Kettle" as a binary pass/fail — pull
  specific Arrow call sites (e.g., pattern-matching on `Either`/`Option`-like sealed hierarchies, calling Arrow
  extension functions) into the tier- (c) test suite as concrete runtime-behavior assertions.

**Warning signs:**

- Test suite has zero tests that invoke an actual `scalac`/Scala 3 compiler process as part of the test; all "TASTY
  correctness" tests only inspect emitted bytes or structures in-process.
- "Fidelity" is asserted by eyeballing decompiled/pretty-printed TASTY output rather than by executing generated Scala
  call sites.

**Phase to address:**
This is not a single phase — it's a cross-cutting testing-strategy decision that must be established at the very start
(test-harness/infrastructure phase) and applied incrementally to every feature phase (sealed classes, data classes,
extension functions, generics, enums) rather than bolted on at the end. Given the project's explicit priority on
comprehensive testing, this should be one of the first roadmap phases, not a late one.

## Technical Debt Patterns

| Shortcut                                                                                              | Immediate Benefit                                          | Long-term Cost                                                                                           | When Acceptable                                                                                                                                              |
|-------------------------------------------------------------------------------------------------------|------------------------------------------------------------|----------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Testing only "parses as valid TASTY" (tier 1/2 in Pitfall 10) without real-compiler round-trip tests  | Fast, no cross-toolchain test infra needed early           | Silent semantic/runtime bugs ship undetected until real users hit them (see Pitfall 10)                  | Only acceptable for the very first exploratory spike; never acceptable once a feature is claimed "supported"                                                 |
| Mapping Kotlin `T?` to `Option[T]` for a quick demo                                                   | Simple, familiar Scala idiom, no `-Yexplicit-nulls` needed | Breaks JVM-level calling convention/erasure vs actual Kotlin bytecode (Pitfall 5)                        | Never acceptable once real interop (calling actual compiled Kotlin methods) is in scope — only fine for a documentation example unconnected to real bytecode |
| Emitting sealed-class children opportunistically per-file instead of a two-pass whole-module analysis | Simpler plugin phase wiring, faster initial implementation | Incomplete/incorrect sealed-hierarchy exhaustiveness for hierarchies spanning multiple files (Pitfall 3) | Only acceptable if scope is explicitly restricted to single-file sealed hierarchies as a documented limitation                                               |
| Pinning to and testing against only the newest installed Scala 3 / Kotlin versions                    | Less CI setup, faster iteration                            | Breaks for real users on LTS/older pinned versions (Pitfalls 2, 8)                                       | Acceptable only pre-v1 during internal spikes; not acceptable once a version-support claim is published                                                      |
| Skipping incremental-rebuild-specific tests                                                           | Less test infra                                            | Stale TASTY silently shipped after incremental rebuilds (Pitfall 9)                                      | Acceptable if build tooling explicitly forces full rebuilds for Kettle-enabled modules (documented, not silent)                                              |

## Integration Gotchas

| Integration                           | Common Mistake                                                                                                                                                 | Correct Approach                                                                                                                       |
|---------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------|
| Consuming Scala 3 toolchain           | Assuming "any Scala 3.x" works uniformly                                                                                                                       | Pin and test a documented minimum-version floor (e.g. 3.3 LTS) and the latest stable, per Pitfall 2                                    |
| Kotlin compiler plugin API            | Assuming semver-like stability across Kotlin releases                                                                                                          | Pin to specific tested Kotlin versions; treat every Kotlin minor bump as a migration task (Pitfall 8)                                  |
| `tasty-query` (for verification)      | Assuming it can also *write* TASTY                                                                                                                             | Use it strictly as a read/verify tool; it is not a solution to the "how do we emit TASTY" problem (Pitfall 1)                          |
| Arrow (validation target)             | Treating "Arrow compiles with Kettle" as pass/fail without checking real call-site semantics (extension functions, sealed `Either`/`Option`-style hierarchies) | Build targeted round-trip tests against specific Arrow API surfaces exercising sealed hierarchies and extension functions (Pitfall 10) |
| Gradle/build tool incremental caching | Assuming Kettle's plugin output is safe under normal incremental/build-cache reuse                                                                             | Explicitly test and, if needed, disable incremental reuse for Kettle-touched modules until proven safe (Pitfall 9)                     |

## Performance Traps

| Trap                                                                                                                                                        | Symptoms                                                                      | Prevention                                                                                                                                                            | When It Breaks                                                                                                |
|-------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------|
| Whole-module two-pass analysis (needed for sealed-hierarchy correctness, Pitfall 3) implemented naively (e.g., re-walking entire IR per sealed class found) | Compile times balloon on large modules/libraries with many sealed hierarchies | Build the sealed-hierarchy map once per module compilation, cache it, and look up from it — don't re-scan per class                                                   | Noticeable once validated against a real, larger library like Arrow rather than small synthetic test fixtures |
| Byte-level TASTY diffing in CI (tier-1/2 tests, Pitfall 10) comparing full output on every change                                                           | CI test suite slows as feature surface grows                                  | Prefer semantic diffing (via `tasty-query`'s parsed model) over raw byte diffing where possible; reserve byte-exact checks for format-stability regression tests only | Becomes a CI bottleneck once dozens of feature fixtures accumulate                                            |

## Security Mistakes

| Mistake                                                                                                                             | Risk                                                                                                                                                                                 | Prevention                                                                                                                                                        |
|-------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Trusting TASTY-format assumptions without validating against a real, unmodified `scala3-compiler` before publishing (Pitfall 1, 10) | Supply-chain risk: a subtly malformed/incorrect generated artifact gets published and consumed by real projects, causing hard-to-diagnose failures downstream in unrelated codebases | Require the full tier-(c) round-trip test (Pitfall 10) as a release gate, not just an internal sanity check, before any published Kettle-generated artifact ships |

## UX Pitfalls

| Pitfall                                                                                                                                                    | User Impact                                                                                                      | Better Approach                                                                                                                                                                                                                             |
|------------------------------------------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Claiming "full native Scala 3 fidelity" without documenting the version-floor and strictness caveats (Pitfalls 2, 4, 7)                                    | Consumers hit confusing version-mismatch or unexpected-ambiguity errors and assume Kettle itself is broken       | Ship explicit compatibility documentation: supported Scala 3 version range, note that `-Werror` is needed for Kotlin-equivalent exhaustiveness strictness, and note the minimum Scala 3 version needed for reliable multi-extension imports |
| Silent behavioral differences in nullable-type handling (Pitfall 5) surfacing only as runtime `ClassCastException`/`NullPointerException` in consumer code | Consumers debug a mysterious runtime crash in their own code with no clue the root cause is in the interop layer | Document the exact `T?` → `T                                                                                                                                                                                                                | Null` mapping and its runtime implications explicitly, and fail loudly/early (compile-time) rather than at an unrelated runtime call site if a mapping mismatch is ever detected |

## "Looks Done But Isn't" Checklist

- [ ] **Sealed hierarchy support:** Often missing multi-file/multi-module subclass discovery — verify with a hierarchy
  split across at least two Kotlin files, not just single-file fixtures (Pitfall 3)
- [ ] **Sealed hierarchy support:** Often missing nested/multi-level sealed exhaustiveness — verify a sealed-of-sealed
  hierarchy at least two levels deep remains exhaustive-checkable on the Scala side (Pitfall 4)
- [ ] **Nullable type translation:** Often verified only at the type-signature level — verify an actual `null` value
  flows correctly through a real compiled call from Scala into Kotlin-derived code and back (Pitfall 5)
- [ ] **Extension function generation:** Often tested in isolation — verify two or more generated same-named extensions
  can be imported together in one Scala 3 file without spurious ambiguity errors (Pitfall 7)
- [ ] **Interface/trait translation:** Often tested only with disjoint-method interfaces — verify a diamond hierarchy
  with overlapping default methods and explicit `super<X>` resolution translates with matching dispatch behavior
  (Pitfall 6)
- [ ] **"TASTY emitted successfully":** Often verified only by structural parse/tasty-query inspection — verify with an
  actual `scalac`/Scala 3 compile-and-execute round trip per feature (Pitfall 10)
- [ ] **Multi-version compatibility:** Often only tested against the latest installed Scala 3 / Kotlin — verify against
  the documented minimum-version floor for both toolchains (Pitfalls 2, 8)
- [ ] **Incremental build correctness:** Often only tested via clean builds — verify TASTY output stays correct/fresh
  after an incremental rebuild that touches a sibling file (Pitfall 9)

## Recovery Strategies

| Pitfall                                                            | Recovery Cost      | Recovery Steps                                                                                                                                                                                                                                                                         |
|--------------------------------------------------------------------|--------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| No TASTY-writer library exists (Pitfall 1)                         | HIGH               | Accept as fundamental architecture; if the bespoke pickler proves too fragile, fall back to researching whether a narrower subset (e.g., only what's needed for the specific supported feature set) can be hand-verified feature-by-feature rather than aiming for full TASTY coverage |
| Wrong version-floor targeted (Pitfall 2)                           | MEDIUM             | Add the missing older-version consumer test to CI, identify the specific incompatible construct, and either avoid it or gate it behind a feature flag/version check in the emitter                                                                                                     |
| Sealed hierarchy metadata incomplete (Pitfall 3)                   | MEDIUM             | Retrofit the two-pass whole-module analysis; requires re-emission of all previously-generated sealed-class TASTY but is a mechanical, contained fix once the analysis pass exists                                                                                                      |
| `Option[T]` mapping shipped instead of `T                          | Null` (Pitfall 5)  | HIGH                                                                                                                                                                                                                                                                                   | Requires a breaking change to every previously emitted nullable-parameter signature; budget as a major-version bump if discovered post-release, not a patch |
| Extension-method ambiguity issues (Pitfall 7)                      | LOW-MEDIUM         | Usually resolvable by bumping the documented minimum Scala 3 version once the relevant SIP is stable, or by namespacing generated extensions more carefully as an interim workaround                                                                                                   |
| Kotlin plugin API breakage after a Kotlin version bump (Pitfall 8) | MEDIUM (recurring) | Budget as ongoing maintenance; isolate FIR-touching code behind a seam so fixes are localized per Kotlin release                                                                                                                                                                       |

## Pitfall-to-Phase Mapping

| Pitfall                                                         | Prevention Phase                                             | Verification                                                                                                          |
|-----------------------------------------------------------------|--------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------|
| No TASTY-writer library exists / must reimplement pickler (1)   | Foundational architecture / TASTY-emission-core phase        | Successful tier-(c) round trip (real `scalac` compiles+runs against emitted output) for a minimal "hello world" class |
| Version-floor targeting (2)                                     | TASTY-emission-core phase; revisited at each release         | CI matrix compiling against pinned minimum and latest Scala 3 versions                                                |
| Incomplete sealed-hierarchy metadata across files (3)           | Sealed-hierarchy generation phase                            | Multi-file sealed hierarchy test passes exhaustiveness check on Scala side                                            |
| Exhaustiveness strictness asymmetry / non-transitive sealed (4) | Sealed-hierarchy generation phase + documentation pass       | Nested (2+ level) sealed hierarchy test remains exhaustive-checkable; consumer docs mention `-Werror`                 |
| `T?` vs `Option`/`T                                             | Null` runtime mismatch (5)                                   | Core type-translation phase                                                                                           | Round-trip test passing actual `null` through a real compiled Scala→Kotlin call |
| Interface linearization mismatch (6)                            | Interface/inheritance translation phase                      | Diamond-hierarchy test with overlapping default methods produces matching dispatch order                              |
| Extension-method import ambiguity (7)                           | Extension-function generation phase; Arrow validation phase  | Multi-extension same-name import test compiles without spurious ambiguity                                             |
| Kotlin plugin API instability across versions (8)               | Project-setup/tooling phase; ongoing per Kotlin release      | Documented supported-version matrix, tested in CI per Kotlin minor bump                                               |
| Incremental compilation staleness (9)                           | Build-integration phase                                      | Incremental-rebuild-vs-clean-build semantic diff test                                                                 |
| "Parses" ≠ "correct" testing gap (10)                           | Test-harness/infrastructure phase; applied per feature phase | Tier-(c) real-compiler round-trip test exists and passes for every claimed-supported feature                          |

## Sources

- [State of the TASTy reader and Scala 2.13 ↔ Scala 3 compatibility (2026-02-20)](https://www.scala-lang.org/blog/state-of-tasty-reader.html) —
  HIGH confidence, official Scala blog, directly addresses version-boundary questions
- [Binary Compatibility — Scala 3 language reference](https://www.scala-lang.org/api/3.4.1/docs/docs/reference/language-versions/binary-compatibility.html) —
  HIGH confidence, official docs
- [Scala Center — tasty-query (GitHub)](https://github.com/scalacenter/tasty-query) — HIGH confidence, official project
  description confirms read-only scope
- [An Overview of TASTy — Scala 3 docs](https://docs.scala-lang.org/scala3/guides/tasty-overview.html) — HIGH
  confidence, official
- [SIP-54: Multi-Source Extension Overloads](https://docs.scala-lang.org/sips/multi-source-extension-overloads.html) —
  HIGH confidence, official SIP document
- [K2 compiler migration guide — Kotlin docs](https://kotlinlang.org/docs/k2-compiler-migration-guide.html) — HIGH
  confidence, official JetBrains docs
- [KT-49508 — Stabilize the K2 Compiler Plugin API (YouTrack)](https://youtrack.jetbrains.com/issue/KT-49508/Stabilize-the-K2-Compiler-Plugin-API) —
  HIGH confidence, official open tracking issue confirms ongoing instability
- [Kotlin sealed classes and interfaces — official docs](https://kotlinlang.org/docs/sealed-classes.html) — HIGH
  confidence, official docs (same-package/module, multi-file since 1.5)
- [Scala Sealed Traits deep-dive (Noel Welsh)](https://noelwelsh.com/posts/everything-about-sealed/) — MEDIUM
  confidence, well-known community reference; confirms "sealed is not transitive" and same-file requirement
- [Kotlin Discussions — improved exhaustiveness checks for
  `when` in Kotlin 2.1.0](https://discuss.kotlinlang.org/t/solved-improved-exhaustiveness-checks-for-when-expressions-with-sealed-classes-in-kotlin-2-1-0/30622) —
  MEDIUM confidence, community/official discussion thread
- [Arrow — Working with typed errors / Raise DSL](https://arrow-kt.io/learn/typed-errors/working-with-typed-errors/) —
  MEDIUM confidence, official Arrow docs; confirms Arrow's move away from `Kind`-based HKT encoding toward `Raise`
  /context-based typed errors, relevant to what "real Arrow code" looks like for the validation target today
- Kotlin `T?` erasure semantics and Scala 3 explicit-nulls (`T | Null`) erasure behavior — MEDIUM confidence,
  established language-design knowledge cross-checked against official docs' general description of erasure and explicit
  nulls; the specific "prefer `T | Null` over `Option[T]` for this translation" recommendation is reasoned analysis, not
  independently found as documented prior art (flagged LOW-for-recommendation-specificity,
  HIGH-for-underlying-mechanics)

---
*Pitfalls research for: Kotlin-to-TASTY compiler plugin (Kettle)*
*Researched: 2026-08-01*
