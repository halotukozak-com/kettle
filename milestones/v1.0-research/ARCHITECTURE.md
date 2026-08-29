# Architecture Research

**Domain:** Cross-language compiler artifact generation (Kotlin compiler plugin emitting Scala 3 TASTY)
**Researched:** 2026-08-01 **Confidence:** MEDIUM-HIGH (extension-point mechanics and TASTY module boundaries verified
against official docs/source; exact internal pickling sequence is inferred from dotc source structure, not exercised
end-to-end)

## Standard Architecture

### System Overview

```
┌──────────────────────────────────────────────────────────────────────┐
│                     kotlinc (K2) — one compilation                    │
├────────────────────────────────────────────────────────────────────┤
│  Parse → FIR (resolved) → Fir2Ir (synthesizes data-class members,    │
│  desugars, builds raw IrModuleFragment)                              │
│         │                                                             │
│         ▼                                                             │
│  ┌───────────────────────────────────────────────────────────────┐   │
│  │   IrGenerationExtension.generate(IrModuleFragment, ctx)        │◄──┼── Kettle hooks in HERE
│  │        (Kettle's single entry point into the compiler)         │   │   (before JVM lowerings)
│  └───────────────────────────────┬───────────────────────────────┘   │
│                                    │ read-only walk                    │
│                                    ▼                                   │
│  JVM backend lowerings (default-arg $default, coroutines, inline     │
│  class boxing, name mangling) → ASM bytecode → .class files          │
│  (Kettle never touches this path — .class output is untouched)       │
└──────────────────────────────────────────────────────────────────────┘
         │ (read side-channel, one direction only)
         ▼
┌──────────────────────────────────────────────────────────────────────┐
│                          Kettle pipeline (own code)                    │
│  ┌────────────┐  ┌───────────────┐  ┌───────────────┐  ┌──────────┐  │
│  │ IR Extractor│─▶│ Intermediate  │─▶│ Kotlin→Scala3 │─▶│  TASTY   │  │
│  │ (reads IR) │  │ Model (neutral)│  │ Semantic Mapper│  │ Emitter  │  │
│  └────────────┘  └───────────────┘  └───────────────┘  └────┬─────┘  │
│                                                                │        │
│                          ┌─────────────────────────────────────┘        │
│                          ▼                                              │
│              ┌────────────────────────┐                                 │
│              │ Stdlib Symbol Lookup    │ (tasty-query, read-only,       │
│              │ (scala.Any, Product...) │  resolves refs into real       │
│              └────────────────────────┘  scala3-library TASTY)          │
└──────────────────────────────────────────────────────────────────────┘
         │ writes bytes
         ▼
   build/classes/.../Foo.tasty   (co-located with Foo.class, same dir)
         │
         ▼  packaged together by the normal Gradle `Jar` task
   published .jar  ──▶  consumed by a Scala 3 project's stock `scalac`
                        (no Kettle code runs on the consumer side)
```

### Component Responsibilities

| Component                         | Responsibility                                                                                                                                                                                               | Typical Implementation                                                                                                                                          |
|-----------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Compiler plugin entry point       | Register with kotlinc, expose only `IrGenerationExtension`                                                                                                                                                   | `CompilerPluginRegistrar` with `supportsK2 = true`; **no FIR extension needed** — Kettle only reads, never adds declarations back into Kotlin's own compilation |
| IR Extractor                      | Walk `IrModuleFragment` (all `IrFile`s/classes/functions/properties) once per module, after Fir2Ir but before JVM lowerings                                                                                  | Visitor over Kotlin IR (`IrElementVisitor`), reading `IrClass`, `IrSimpleFunction`, `IrProperty`, `IrType`, annotations, modality/visibility flags              |
| Intermediate Model                | Language-neutral, versioned in-memory model of declarations (kind, members, type params + variance, supertypes, receiver/extension info) — decoupled from `org.jetbrains.kotlin.ir.*` types                  | Plain data classes/sealed hierarchy in Kettle's own package; this is the seam the future Scala 2 path can also target                                           |
| Kotlin→Scala3 Semantic Mapper     | Pure data transform: intermediate model → Scala 3 tree model (case class, sealed hierarchy, extension method, enum, variance mapping)                                                                        | Pure functions, no compiler API dependency either direction — the most heavily unit-testable component                                                          |
| Stdlib Symbol Lookup              | Resolve external references (`scala.Any`, `scala.Product`, `java.lang.Object`, `scala.Function1`, `scala.Tuple`, …) against a real `scala3-library` TASTY/classpath so emitted refs are structurally correct | `tasty-query` (read-only) pointed at a bundled/known `scala3-library` jar                                                                                       |
| TASTY Emitter (pickler)           | Serialize Scala 3 tree model → `.tasty` bytes, matching a pinned TASTY minor version                                                                                                                         | Custom pickler built on `tasty-core` (buffer/tag primitives), modeled on (not reusing) dotc's `TreePickler`/`TastyPickler`                                      |
| Build integration (Gradle plugin) | Wire compiler plugin into `kotlinc` invocation; ensure `.tasty` lands next to `.class` so the normal `Jar` task packages it                                                                                  | `KotlinCompilerPluginSupportPlugin` + `applyToCompilation`, separate Gradle-module artifact from the compiler-plugin artifact                                   |

## Recommended Project Structure

```
kettle/
├── kettle-model/              # Intermediate model + Scala3 tree model (pure Kotlin/Scala data types, zero compiler deps)
│   ├── intermediate/          # Language-neutral: KClass, KFunction, KProperty, KTypeParam...
│   └── scala3tree/            # Target-shaped: Scala3ClassDef, Scala3DefDef, CaseClassFlag, SealedFlag...
├── kettle-mapper/              # Kotlin→Scala3 semantic translation (pure functions over kettle-model)
│   └── rules/                 # DataClassRule, SealedHierarchyRule, ExtensionFunctionRule, EnumRule, VarianceRule...
├── kettle-tasty-emitter/       # TASTY binary writer, depends on tasty-core (not scala3-compiler, not tasty-query for writing)
│   ├── pickler/                # NamesPickler, TreePickler-equivalent, PositionsPickler (minimal/synthetic), header
│   └── stdlib/                 # Stdlib Symbol Lookup wrapper around tasty-query (read path)
├── kettle-compiler-plugin/     # kotlinc-facing module: CompilerPluginRegistrar, IrGenerationExtension, IR Extractor
│   └── extract/                # Visitors over IrModuleFragment -> kettle-model.intermediate
├── kettle-gradle-plugin/       # KotlinCompilerPluginSupportPlugin; depends on plugin *coordinates*, not compiler-plugin classes directly
└── kettle-testkit/             # Round-trip validation harness: build minimal tree models by hand, pickle, verify via a real Scala 3 toolchain acting as oracle
```

### Structure Rationale

- **`kettle-model` has zero compiler dependencies (either side):** it's the contract between "reading Kotlin" and
  "writing TASTY." This is what lets the mapper and emitter be tested with hand-built fixtures, without ever invoking
  `kotlinc`, and is also what a future Scala 2 → TASTY path would target instead of `kettle-compiler-plugin` (swap the
  extractor, keep the mapper + emitter).
- **`kettle-tasty-emitter` never imports `scala3-compiler`.** It imports the small, independently published `tasty-core`
  artifact for binary primitives (buffer, varint/nat encoding, tag constants, name-table encoding) and imports
  `tasty-query` only for read-only stdlib symbol lookups. This avoids depending on dotc's `Symbols`/`Contexts`/
  `Denotations` graph, which is designed for a live compiler run, not for externally constructing trees.
- **`kettle-compiler-plugin` and `kettle-gradle-plugin` are separate modules/artifacts.** The compiler plugin runs
  inside the (possibly embeddable/shaded) Kotlin compiler classloader; the Gradle plugin runs in the Gradle daemon's
  classloader. Merging them is a well-known source of classpath conflicts for Kotlin compiler plugin authors — the
  Gradle plugin should reference the compiler plugin only via Maven coordinates on a `compilerPluginClasspath`
  configuration, never as a compile-time class dependency.
- **`kettle-testkit` exists specifically so the TASTY emitter can be validated in isolation**, before the Kotlin-reading
  side of the pipeline is trustworthy — feed it hand-built Scala 3 tree model fixtures (e.g. "trait Foo extends Any"),
  pickle them, and use a real Scala 3 toolchain (dotc/scalac, invoked only as a verification oracle, never as production
  code) to confirm the bytes typecheck.

## Architectural Patterns

### Pattern 1: Single IR-extension vantage point, no FIR mutation

**What:** Kettle registers only `IrGenerationExtension`, called once with the whole module's `IrModuleFragment` after
Fir2Ir conversion, before JVM-specific lowerings. It does not register FIR extensions
(`FirDeclarationGenerationExtension` etc.) because those exist to *add* declarations back into Kotlin's own compilation
via a predicate/provider system — not to export a whole-module read. **When to use:** Any plugin whose job is "read
everything fully resolved, produce a side artifact" rather than "modify what Kotlin itself compiles."
**Trade-offs:** At this point, Kotlin's own synthesized members (data class `copy`/`componentN`/`equals`/`hashCode`/
`toString`) already exist as real IR declarations with bodies — good, no need to re-derive them. But JVM-specific
transforms (default-argument `$default` methods, coroutine state-machine rewriting, name mangling for internal
visibility) have *not* happened yet, so the shapes seen here are closer to "logical Kotlin" than "final bytecode" —
which is exactly what's wanted for mapping to Scala 3 semantics, but means the extractor must not assume JVM-lowered
signatures.

### Pattern 2: Reference-implementation-not-dependency for TASTY writing

**What:** `tasty-query` (scalacenter) is a mature, actively maintained library for *reading* TASTY, Scala 2 pickles, and
`.class` files into a unified semantic API — but it is read-only; there is no evidence it supports writing/generating
TASTY. Dotc's own `TreePickler`/`TastyPickler` (in `scala3-compiler`) *do* write TASTY, but operate over dotc's live
`Symbols`/`Contexts`/`Denotations`, which assume a running compilation and are not meant to be constructed externally.
`tasty-core` is a small, independently published artifact (`org.scala-lang:tasty-core_3`) containing only the
format-level primitives: `TastyBuffer` (byte/varint writer, address patching), `TastyFormat` (tag constants), name-table
and header support, `TastyReader`. It has no dependency on the Symbols/Types/Contexts graph. **When to use:** Building a
from-scratch TASTY writer for a non-scalac frontend. **Trade-offs:** Requires re-implementing tree-serialization logic
(the equivalent of dotc's `TreePickler`) against Kettle's own tree model — more upfront work than "just calling a
writer," but avoids fighting dotc's internal Symbol/Context lifecycle, and dotc's `TreePickler.scala` source
(Apache-2.0) is readable and usable as a design reference throughout.

**Example (shape, not exact API):**

```scala
val buf = new TastyBuffer(initialSize = 4096)
buf.writeNat(TastyFormat.TEMPLATE)   // structural tag, from tasty-core's TastyFormat
buf.writeNat(nameTable.addName("MyClass"))
// ... recursively pickle members using Kettle's own Scala3 tree model ...
```

### Pattern 3: External stdlib references resolved by lookup, not by hand

**What:** Every emitted class ultimately needs to reference real Scala 3 standard-library symbols (`scala.Any`,
`scala.AnyRef`/`java.lang.Object`, `scala.Product`, `scala.Equals`, `scala.Function0..N`, `scala.Tuple*`) with the
correct owner chain and type-parameter arity. TASTY external references are resolved by classpath at unpickling time (by
qualified name + shape), not by address — so Kettle doesn't need dotc's Symbol identity, just the correct shape. **When
to use:** Whenever the mapper needs to emit "extends Product with Serializable" (case classes), function types, tuples,
or any other stdlib-anchored construct. **Trade-offs:** Hand-encoding these shapes from memory/training data is a
correctness trap (arities, owner packages, and signatures can be subtly wrong and only fail at `scalac` typecheck time
on the consumer side). Looking them up via `tasty-query` against a real, versioned `scala3-library` jar bundled with
Kettle is slower to wire up initially but removes an entire class of latent bugs and keeps the reference set
automatically correct for whichever Scala 3 minor version Kettle targets.

## Data Flow

### Compile-time flow (Kotlin source → .tasty bytes)

```
Kotlin source (.kt)
    ↓ kotlinc K2 frontend (parse, resolve — FIR fully typed/resolved)
    ↓ Fir2Ir (synthesizes data-class members, builds raw IrModuleFragment)
    ↓ ── Kettle's IrGenerationExtension.generate() fires here ──
IR Extractor walks IrModuleFragment
    ↓ builds
Intermediate Model (language-neutral: KClass/KFunction/KProperty/KTypeParam...)
    ↓ pure transform
Kotlin→Scala3 Semantic Mapper (data class→case class, sealed→sealed, extension fun→extension, enum→enum, variance)
    ↓ produces
Scala3 Tree Model (Scala3ClassDef/Scala3DefDef/... with case/sealed/enum flags)
    ↓ + external refs resolved via Stdlib Symbol Lookup (tasty-query, read-only)
TASTY Emitter (pickler, built on tasty-core)
    ↓ writes
Foo.tasty  (co-located with Foo.class in the same output directory)
    ↓
kotlinc backend continues unmodified: JVM lowerings → ASM bytecode → Foo.class
    ↓
Gradle `Jar` task zips the shared output directory (.class + .tasty together) → published .jar
```

### Consumption flow (downstream, entirely stock tooling)

```
Scala 3 project adds Kettle-built .jar as a dependency
    ↓
scalac's own (unmodified) TASTY unpickler reads Foo.tasty for typechecking
    ↓
scalac links against Foo.class bytecode at the JVM level for actual execution
```

Kettle's responsibility ends at producing valid bytes on disk. No Kettle runtime library is required by consumers — this
is the same separation-of-concerns scalac itself already relies on (TASTY drives compile-time typechecking; `.class`
drives runtime execution). This has a direct architectural consequence for the emitter: **method bodies mostly don't
need to be real code.** Signatures must be correct (they're what `scalac` typechecks callers against and what must erase
compatibly with the real `.class` descriptor), but bodies for ordinary methods can be stubbed (e.g. a trivial "not
implemented" expression) since they are never executed from TASTY. The one exception is `inline` defs / given macros,
where the body genuinely is inlined into caller-side TASTY — those need real, faithfully-translated bodies. This should
shape emitter effort allocation: invest heavily in signature/shape fidelity across all features; invest in body fidelity
only for the inline/given-macro subset (likely out of v1 scope per PROJECT.md, but worth flagging now so it isn't
accidentally over-engineered).

### Key data flows

1. **One module, one pass:** `IrGenerationExtension.generate()` is called once per module compilation with the entire
   `IrModuleFragment` (all files) — this is the natural point to assemble one coherent Kettle output pass, rather than
   per-file, since supertype/sealed-hierarchy relationships often span files within a module (e.g. a sealed interface
   and its implementing case classes).
2. **One direction, no feedback into kotlinc:** nothing Kettle does can or should alter `.class` output. If
   mapping/emission of a specific declaration fails or is unsupported, that failure must be isolated to that declaration
   (skip + diagnostic) — it must never fail or corrupt the surrounding `kotlinc` compilation. This argues for
   per-declaration try/catch isolation in the mapper/emitter, with a strict-vs-lenient mode toggle for CI/validation
   runs.

## Scaling Considerations

Reinterpreted for this domain as "growth in language-feature coverage and real-world library size," not concurrent
users.

| Scale                                       | Architecture Adjustments                                                                                                                                                                                                                                                                                 |
|---------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Single synthetic test class                 | Mapper + emitter tested with hand-built Intermediate Model / Scala3 Tree Model fixtures — no real `kotlinc` invocation needed; fast, isolated unit tests per mapping rule                                                                                                                                |
| Small real Kotlin module (integration test) | Full pipeline through the real compiler plugin against a tiny test Gradle project; assert on produced `.tasty` shape by reading it back with `tasty-query`, and/or attempt a real `scalac` compile of a small Scala 3 consumer file                                                                      |
| Whole real-world library (Arrow)            | Per-declaration isolation matters most here: unsupported constructs (coroutines, reified generics, delegated properties — explicitly out of v1 scope) must degrade to "skip with warning," not abort the module; needs a small "unsupported feature registry" so gaps are diagnosable rather than silent |

### Scaling Priorities

1. **First bottleneck: TASTY shape correctness, not performance.** The risk in this domain is fidelity/correctness (does
   `scalac` accept the bytes and see correct semantics), not throughput — a single module rarely exceeds a few hundred
   declarations. Prioritize a validation harness (round-trip through a real Scala 3 toolchain as oracle) over any
   performance work.
2. **Second bottleneck: partial-feature real-world libraries.** Once table-stakes features work on synthetic tests, real
   libraries like Arrow will exercise combinations (e.g. a sealed hierarchy whose members also have extension functions
   and variance) that synthetic per-feature tests won't catch — this is why PROJECT.md's "validate against Arrow"
   requirement matters architecturally, not just as a checklist item.

## Anti-Patterns

### Anti-Pattern 1: Embedding dotc's Symbols/Contexts/TreePickler directly

**What people do:** Depend on `scala3-compiler` and try to construct dotc `Symbol`/`Denotation`/`Context` objects by
hand to feed the real `TreePickler`, reasoning "it's the real pickler, so it's guaranteed correct."
**Why it's wrong:** That object graph is designed for and tightly coupled to a live compilation run (completers,
denotation transformers, phase-dependent state). Faking it well enough to drive `TreePickler` correctly is typically
harder and more fragile than reimplementing the (comparatively small, well-specified) tree-serialization logic against a
purpose-built tree model, using `tasty-core`'s format primitives directly. **Do this instead:** Use `tasty-core` for
binary primitives and format tag constants; treat dotc's `TreePickler.scala`/`TastyPickler.scala` source as a *reference
to read*, not a dependency to embed.

### Anti-Pattern 2: Extracting from FIR instead of IR

**What people do:** Try to do the whole-module extraction from FIR extensions (`FirDeclarationGenerationExtension` et
al.), since FIR is "fully resolved."
**Why it's wrong:** FIR's plugin API is oriented around predicate-based lookup for *adding* declarations to Kotlin's own
compilation (results are cached per-call, not a natural "walk everything once" API), and synthesized special members
(data class `copy`/`componentN`/etc.) aren't necessarily in their final IR shape yet at the FIR stage. **Do this
instead:** Extract from `IrGenerationExtension.generate(IrModuleFragment, ...)` — one call, whole module,
post-synthesis, pre-JVM-lowering.

### Anti-Pattern 3: One artifact for both the Gradle plugin and the compiler plugin

**What people do:** Ship a single Gradle plugin jar that directly imports and calls the compiler-plugin's
`CompilerPluginRegistrar`/`IrGenerationExtension` classes. **Why it's wrong:** The compiler plugin executes inside the
Kotlin compiler's classloader (which may be the embeddable/shaded compiler), while the Gradle plugin executes inside the
Gradle daemon's classloader — direct class references across that boundary are a well-documented source of
`NoClassDefFoundError`/classloader-identity bugs for Kotlin compiler plugin authors. **Do this instead:** Keep them as
separate published artifacts; the Gradle plugin (`KotlinCompilerPluginSupportPlugin`) references the compiler plugin
only by Maven coordinates on a `compilerPluginClasspath` configuration.

### Anti-Pattern 4: Full-fidelity method body translation for v1

**What people do:** Try to faithfully translate every Kotlin method body's control flow/expressions into the Scala 3
tree model. **Why it's wrong:** Given the compile-time/runtime split (TASTY drives typechecking, `.class` drives
execution), ordinary method bodies in the emitted TASTY are not executed by consumers — only signatures need to be
correct. Investing heavily in body translation for non-inline members is effort spent on something largely invisible to
the acceptance test. **Do this instead:** Stub ordinary bodies; reserve real body-translation effort for `inline`
/given-macro support, which is explicitly out of v1 scope per PROJECT.md.

## Integration Points

### External Services / Libraries

| Library                                                                           | Integration Pattern                                                                                                                                         | Notes                                                                                                                               |
|-----------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------|
| Kotlin compiler (`kotlin-compiler-embeddable` / K2 plugin APIs)                   | `CompilerPluginRegistrar` + `IrGenerationExtension`, registered via `META-INF/services`                                                                     | No FIR extension needed for v1; read-only usage of IR types                                                                         |
| `tasty-core` (`org.scala-lang:tasty-core_3`)                                      | Direct dependency of the emitter module for buffer/tag/name-table primitives                                                                                | Lightweight, versioned alongside TASTY format changes; no compiler internals pulled in                                              |
| `tasty-query` (`ch.epfl.scala:tasty-query`)                                       | Read-only dependency, used to resolve external stdlib symbol shapes and (in the test harness) to assert on Kettle's own output shape                        | Confirmed read-only; do not expect it to gain writing support — treat as a permanent read-side dependency                           |
| `scala3-compiler` / `scalac` (as an external toolchain, not a library dependency) | Invoked only inside the validation harness (`kettle-testkit`) as an acceptance oracle — compile a tiny Scala 3 file against Kettle-produced `.tasty`/`.jar` | Never linked into production Kettle code; this keeps Kettle's own dependency graph light and avoids the Symbols/Contexts trap above |
| Kotlin Gradle Plugin API (`KotlinCompilerPluginSupportPlugin`)                    | Separate `kettle-gradle-plugin` module, references compiler-plugin coordinates via `compilerPluginClasspath`                                                | Standard pattern used by other Kotlin compiler plugins (e.g. kotlinx.serialization, Compose compiler)                               |

### Internal Boundaries

| Boundary                                          | Communication                                                                                   | Notes                                                        |
|---------------------------------------------------|-------------------------------------------------------------------------------------------------|--------------------------------------------------------------|
| `kettle-compiler-plugin` ↔ `kettle-model`         | Extractor produces `kettle-model.intermediate` values; no compiler types cross this boundary    | Enables testing the model without `kotlinc`                  |
| `kettle-model` ↔ `kettle-mapper`                  | Pure function `IntermediateModel → Scala3TreeModel`                                             | The seam intended to be shared by a future Scala 2 extractor |
| `kettle-mapper` ↔ `kettle-tasty-emitter`          | Emitter consumes `Scala3TreeModel` values plus resolved external refs from Stdlib Symbol Lookup | Emitter has no knowledge of Kotlin at all                    |
| `kettle-gradle-plugin` ↔ `kettle-compiler-plugin` | Maven coordinates only (`compilerPluginClasspath`), never direct class references               | See Anti-Pattern 3                                           |

## Sources

- [JetBrains/kotlin — docs/fir/fir-plugins.md](https://github.com/JetBrains/kotlin/blob/master/docs/fir/fir-plugins.md) —
  FIR extension points, predicate/provider model, FIR→IR handoff of plugin-generated declarations (HIGH confidence,
  official source)
- [JetBrains/kotlin — IrGenerationExtension.kt](https://github.com/JetBrains/kotlin/blob/master/compiler/ir/backend.common/src/org/jetbrains/kotlin/backend/common/extensions/IrGenerationExtension.kt)
  (HIGH confidence, official source)
- [Kotlin Compiler Plugins overview](https://kt.academy/article/ak-compiler-plugin)
  and [Notes on Writing a Scala 3 Compiler Plugin — Xebia](https://xebia.com/blog/notes-on-writing-a-scala-3-compiler-plugin/)
  (MEDIUM confidence, community-verified against official docs)
- [scalacenter/tasty-query](https://github.com/scalacenter/tasty-query) — confirmed read-only, no writing/generation
  support found in README or docs (MEDIUM-HIGH confidence; absence-of-feature claim based on thorough README/doc review,
  not exhaustive source audit)
- `tasty-core` artifact contents verified directly via GitHub API/raw source (`scala/scala3` repo,
  `tasty/src/dotty/tools/tasty/`: `TastyBuffer.scala`, `TastyFormat.scala`, `TastyReader.scala`,
  `TastyHeaderUnpickler.scala`, `TastyVersion.scala`) — confirmed `TastyBuffer` supports writing
  (writeByte/writeNat/writeInt/address patching) independent of Symbols/Types/Contexts (HIGH confidence, verified
  against live source)
- [Binary Compatibility — Scala 3 docs](https://docs.scala-lang.org/scala3/reference/language-versions/binary-compatibility.html)
  and [State of the TASTy reader — Scala blog](https://www.scala-lang.org/blog/state-of-tasty-reader.html) — TASTY
  forward/backward compatibility guarantees within a major TASTY version line (HIGH confidence, official)
- [An Overview of TASTy — Scala 3 docs](https://docs.scala-lang.org/scala3/guides/tasty-overview.html) — states TASTY is
  designed to be compiler-independent and that generating TASTy from other frontends (even Java) is "conceivable"/has a
  proof-of-concept; does not provide implementation-level detail (MEDIUM confidence, high-level official source)
- [KotlinCompilerPluginSupportPlugin API docs](https://kotlinlang.org/api/kotlin-gradle-plugin/kotlin-gradle-plugin-api/org.jetbrains.kotlin.gradle.plugin/-kotlin-compiler-plugin-support-plugin/)
  and [Writing Your Second Kotlin Compiler Plugin, Part 6 — bnorm.dev](https://blog.bnorm.dev/writing-your-second-compiler-plugin-part-6)
  (MEDIUM confidence — official API reference plus community implementation walkthrough)
- [ScalablyTyped](https://scalablytyped.org/) — cited as prior-art shape (facade/translation pipeline: source-language
  reader → semantic model → target-language generator) for a structurally similar cross-language translation tool,
  though it targets source-code generation rather than a binary compiler artifact (LOW-MEDIUM confidence, analogy not
  direct precedent)

---
*Architecture research for: Kotlin-to-TASTY compiler plugin (Kettle)*
*Researched: 2026-08-01*
