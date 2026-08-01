# Stack Research

**Domain:** Kotlin compiler plugin emitting Scala 3 TASTY (typed-AST binary format)
**Researched:** 2026-08-01
**Confidence:** MEDIUM-HIGH (compiler-plugin tooling verified against official JetBrains template/docs pinned to Kotlin 2.4.0 as of this research date; TASTY-writing approach is HIGH confidence on "no public writer library exists" but MEDIUM on some downstream implementation details since this is inherently a from-scratch integration)

## Recommended Stack

### Core Technologies

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| Kotlin | **2.4.0** (stable, released June 2026) | Language/compiler whose plugin API you're targeting | K1 (the legacy frontend) was **fully removed** in 2.4.0 — `-language-version 1.9` now errors (KT-80590). There is no longer a "should I target K1 or K2" question: **K2/FIR is the only frontend**. This also means training-data assumptions about `ComponentRegistrar`/old descriptor-based frontend extensions are obsolete — don't reach for them. |
| `org.jetbrains.kotlin:kotlin-compiler` | 2.4.0, `compileOnly` | The compiler-plugin SPI: `CompilerPluginRegistrar`, `CommandLineProcessor`, `IrGenerationExtension`, FIR extension classes | This is the artifact the **official** `Kotlin/compiler-plugin-template` depends on (verified from its `libs.versions.toml` and `compiler-plugin/build.gradle.kts`, both pinned to `kotlin = "2.4.0"`). **Not** `kotlin-compiler-embeddable` (see "What NOT to Use"). |
| `IrGenerationExtension` (single backend extension point, no FIR extension needed for the core translation) | — | Kettle's actual job: after a Kotlin module is fully resolved and lowered into IR, walk the `IrModuleFragment` and emit a `.tasty` file. This is read-only translation, not code generation into the Kotlin compilation itself. | This is the **one architecturally load-bearing choice** in this research: Kettle does not need to make the Kotlin compiler accept new syntax, add synthetic Kotlin declarations, or influence type-checking — it only needs a fully-resolved, fully-typed IR tree of *already-valid* Kotlin code to translate. That means Kettle can avoid the entire FIR frontend-extension surface (`FirDeclarationGenerationExtension`, `FirSupertypeGenerationExtension`, etc.), which is explicitly documented as "Experimental... may change at any time." Backend-only (`IrGenerationExtension`) plugins have comparatively lower migration churn across Kotlin releases per the official migration guide, since the IR backend already existed pre-K2. This confines Kettle's exposure to the most stable part of an inherently unstable API surface. |
| `org.scala-lang:tasty-core_3` | Track the **lowest** Scala 3 minor version you want consumers to load TASTY on (see Version Compatibility) — verified current at `3.8.4`, also published for LTS line e.g. `3.3.x` | Low-level, standalone TASTY binary primitives: `TastyBuffer` (varint/section encoding), `TastyFormat` (opcodes/tags/BNF grammar constants), `TastyVersion`, `TastyHash`, `TastyHeaderUnpickler` | **There is no public "TASTY writer" library.** The only tree-walking pickler that turns a typed AST into TASTY bytes (`TastyPickler`/`TreePickler`) lives in `dotty.tools.dotc.core.tasty`, inside the full `scala3-compiler` artifact, and is hard-wired to dotc's own internal `Symbol`/`Type`/`Tree` model — it cannot be handed a Kotlin IR tree without first re-building dotc's entire symbol/type universe, which is impractical. `tasty-core_3`, by contrast, is a small standalone module (depends only on `scala3-library_3`) that ships exactly the byte-level primitives (buffer, varint/name-table encoding, opcode constants, header/version writer) needed to hand-write a correct TASTY byte stream *without* re-implementing that low-level encoding from the BNF spec by hand. This is confirmed by inspecting the `tasty/src/dotty/tools/tasty/` module of the `scala/scala3` repo directly. **Conclusion: Kettle's TASTY emitter is a from-scratch tree pickler you write, built on top of `tasty-core`'s buffer/format primitives — not a wrapper around an existing writer.** |
| Gradle | 9.6.1 (current, per official template's wrapper) | Build tool that wires the compiler plugin into `kotlinc` invocations | Kotlin compiler plugins are, as of the official docs, **currently only supported with Gradle** as the build-tool integration point (no first-class Maven plugin-registration path documented). Package as: a `compiler-plugin` module (the actual `CompilerPluginRegistrar`/IR extension, artifact loaded onto kotlinc's plugin classpath) + a `gradle-plugin` module implementing `KotlinCompilerPluginSupportPlugin` (registers the compiler-plugin artifact + its ID with any `KotlinCompilation`). |
| JDK | 17+ runtime to run `kotlinc`; **21 LTS recommended** | Runtime for the Kotlin compiler itself and for any embedded `scala3-compiler` used in acceptance tests | Kotlin 2.4.0 can *target* newer bytecode (up to Java 26) but the compiler process itself needs a reasonably current JDK; Scala 3.9 LTS (in RC as of this research) also bumps its minimum JDK to 17. JDK 21 LTS is the safe common denominator for both toolchains running in the same CI. (MEDIUM confidence — verify against `scala3-compiler`'s actual JDK floor before locking in.) |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `ch.epfl.scala:tasty-query_3` | **1.8.0** (released April 2026, latest per GitHub releases) | Compiler-independent Scala 3 TASTY *reader*: loads `.tasty` files and exposes a semantic model (classes, methods, types, given/using, etc.) without needing to run `scalac` | Use as the primary **test oracle**: after Kettle emits a `.tasty` file, load it back with `tasty-query` and assert on the resulting symbol table (e.g. "the sealed hierarchy has N children," "the case class has fields X, Y with types Z") — this validates semantic correctness far more cheaply than round-tripping through a real `scalac` invocation for every test case. It is cross-JVM/JS but you only need the JVM artifact. |
| `org.scala-lang:scala3-compiler_3` | Match whichever Scala 3 version you validate against (e.g. `3.8.4`, or the LTS `3.3.x` line) | Full Scala 3 compiler, embeddable as a library | Use **only** for the true end-to-end acceptance test named in PROJECT.md: programmatically invoke `dotc` (or shell out to `scalac`) against a small real Scala 3 source file that depends on a Kettle-generated `.tasty`, and assert it type-checks. Don't use this for unit-level TASTY validation — that's what `tasty-query` is for; reserve the heavyweight full-compiler path for the small number of true acceptance tests. |
| `org.jetbrains.kotlin:kotlin-compiler-internal-test-framework` | 2.4.0 | JetBrains' own golden-file test harness for compiler plugins (`.fir.txt` / `.fir.ir.txt` dumps, `box`/`diagnostics` test dirs, JUnit5 codegen via `GenerateTests`) | This is what `Kotlin/compiler-plugin-template` itself uses. Use it for testing the *Kotlin-facing* side of the plugin — that valid Kotlin compiles cleanly with the plugin attached, that IR dumps look as expected at each stage. Higher setup ceremony than `kotlin-compile-testing`, but it's the same framework the Kotlin team dogfoods, so it stays in lockstep with compiler internals. |
| `dev.zacsweers.kctfork:core` (Kotlin Compile Testing, ZacSweers fork) | 0.12.1 (per Maven Central, most recently updated fork of the original `tschuchortdev/kotlin-compile-testing`) | Lighter-weight in-process Kotlin compilation for tests, Google Compile-Testing-style API | Use for quick, assertion-style unit tests (e.g. "given this Kotlin source, the plugin doesn't crash and produces a `.tasty` file with these bytes/properties") where the ceremony of golden-file `testData/` directories is overkill. **Must pin its version to match whatever `kotlin-compiler` version you build against** — it only supports one embeddable compiler version at a time and breaks silently otherwise. |
| JUnit 5 | latest 5.x | Test runner | Used by both the internal test framework and kctfork; standard choice, no reason to deviate. |

## Installation

```kotlin
// compiler-plugin/build.gradle.kts
dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-compiler:2.4.0")

    testImplementation("org.jetbrains.kotlin:kotlin-compiler-internal-test-framework:2.4.0")
    testImplementation("dev.zacsweers.kctfork:core:0.12.1")
    testImplementation("ch.epfl.scala:tasty-query_3:1.8.0")
    testImplementation("org.scala-lang:tasty-core_3:3.8.4")     // low-level buffer/format primitives, used by the emitter itself, not just tests
    testImplementation("org.scala-lang:scala3-compiler_3:3.8.4") // acceptance-test only
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.0")
}

// gradle-plugin/build.gradle.kts
dependencies {
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin-api:2.4.0")
}
```

```
# Runtime (non-test) dependency of the compiler-plugin module itself:
org.scala-lang:tasty-core_3   # the emitter is built on this, not just referenced in tests
```

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| Hand-write a TASTY tree pickler on top of `tasty-core`'s `TastyBuffer`/`TastyFormat` | Depend on `scala3-compiler`'s internal `TastyPickler`/`TreePickler` directly | Never realistically — those classes require dotc's own `Symbol`/`Type`/`Tree` graph as input, meaning you'd have to reconstruct dotc's entire type system in-memory from Kotlin IR first. At that point you've built more machinery than the from-scratch pickler requires. Only reconsider if a future Scala Center effort publishes a compiler-independent "TASTY builder" API (none exists as of this research). |
| Backend-only `IrGenerationExtension` for the core Kotlin→TASTY translation | Also implement FIR frontend extensions (`FirDeclarationGenerationExtension`, etc.) | Only needed if Kettle later wants to *change what Kotlin code type-checks as* (e.g. surface a Kettle-specific annotation that generates new Kotlin-visible members) or wants IDE-visible effects. Out of scope for the current requirements, which only ask for a side-effect artifact (`.tasty` file) alongside normal `.class` output. |
| `ch.epfl.scala:tasty-query_3` for read-back verification in tests | `org.scala-lang:scala3-tasty-inspector` (the compiler's own `TastyInspector` API) | `TastyInspector` requires the full `scala3-compiler` on the classpath and effectively boots dotc's context; `tasty-query` is compiler-independent and much lighter for high-volume per-feature unit tests. Use `TastyInspector`/full `scala3-compiler` only for the true acceptance test that must exercise real `scalac` type-checking end to end. |
| `kotlin-compiler-internal-test-framework` (official, golden-file) as the primary Kotlin-side test harness | `dev.zacsweers.kctfork` only | Use kctfork-only if you want to minimize setup ceremony for a smaller number of targeted tests; use the internal framework (matching the official template) if you want IR/FIR dump-diffing at scale across "one test per Kotlin feature," which the PROJECT.md testing directive ("rob dużo testów") implies you'll want. Recommend using **both**, as the official template itself is structured to support. |
| Pin `tasty-core_3` to a version aligned with the **oldest** Scala 3 line you want to support (e.g. the `3.3.x`/`3.9.x` LTS series) | Pin to bleeding-edge Scala 3 (`3.8.x`/Next line) | TASTY minor-version bumps are **backward but not forward compatible** — a compiler can read older-minor TASTY but not newer-minor TASTY. Emitting at a low, LTS-aligned minor version maximizes the range of downstream `scalac` versions that can consume Kettle-generated libraries. Only track bleeding-edge if you specifically need a TASTY feature only present in a newer minor version. |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| Arrow Meta (`arrow-kt/arrow-meta`) | Archived (repositories marked public-archive as of April 2025, per GitHub). It predates K2/FIR entirely and was built around the old descriptor-based K1 frontend, which no longer exists in Kotlin 2.4.0. Reviving it would mean rewriting its core around FIR anyway — at which point you gain nothing over starting from the official template. | `Kotlin/compiler-plugin-template` (official, JetBrains-maintained, already targets FIR + `IrGenerationExtension`, pinned to Kotlin 2.4.0) |
| `org.jetbrains.kotlin:kotlin-compiler-embeddable` | Removed from the Kotlin Gradle Plugin's own runtime classpath; JetBrains' own docs/tooling warn that having `kotlin-compiler-embeddable` on the build classpath alongside KGP "may lead to unpredictable and inconsistent behavior." The official plugin template no longer uses it — it depends on plain `kotlin-compiler`. | `org.jetbrains.kotlin:kotlin-compiler` (`compileOnly`), as verified in the official template's `build.gradle.kts` |
| K1-era `ComponentRegistrar` / legacy frontend extension points | Deleted outright: Kotlin 2.4.0 raises a hard error on `-language-version 1.9` (KT-80590); the old frontend no longer exists to extend. Any training-data knowledge/tutorials referencing `ComponentRegistrar` (as opposed to `CompilerPluginRegistrar`) or K1 frontend extension points are describing a compiler that can no longer be targeted. | `CompilerPluginRegistrar` (registered via `META-INF/services`) + `FirExtensionRegistrar`/`IrGenerationExtension` |
| KSP / KSP2 for the core Kotlin→TASTY generation | KSP is an annotation-processing-style API: it gives you a symbol-resolution view for *generating new source/resource files*, not full resolved IR of the entire module suitable for mechanically translating every declaration (data classes, sealed hierarchies, extension functions) to a binary AST format with full type fidelity. It is architecturally the wrong tool for "read the whole compiled module's IR and emit an alternate serialization of it." | A real compiler plugin (`IrGenerationExtension`) with access to the full `IrModuleFragment` |
| Hand-rolling the TASTY binary encoding (varints, name tables, section framing) from the `TastyFormat.scala` BNF spec alone | Redundant and risky — `tasty-core_3` already ships exactly these primitives (`TastyBuffer`, `TastyFormat`, `TastyVersion`) as a small, officially-maintained, version-matched JVM artifact. Reimplementing them invites subtle encoding bugs that only surface as "TASTy signature has wrong version" or corrupt-file errors in a real `scalac`, which are painful to debug from scratch. | Depend on `org.scala-lang:tasty-core_3` and build your own tree-walking pickler *on top of* its buffer/format layer, not below it |

## Stack Patterns by Variant

**If a future milestone builds the Scala 2 → TASTY path (explicitly out of scope now, per PROJECT.md):**
- No Kotlin compiler plugin API is involved at all — that path reads `.class` files + Scala 2's pickled metadata format directly, with no compiler hook.
- The TASTY-writing half of the stack (`tasty-core_3` + your hand-written pickler) should be factored into a shared module now, so the future Scala 2 path can reuse the writer without duplicating it. This is a forward-looking module-boundary hint, not a requirement for the current milestone.

**If you need FIR frontend extensions later (e.g. to also expose Kettle-specific new Kotlin syntax/annotations, not just translate existing declarations):**
- Add `FirDeclarationGenerationExtension`/`FirSupertypeGenerationExtension` as needed, following the `SimpleClassGenerator`-style pattern in the official template.
- Accept that this reintroduces exposure to the most volatile part of the plugin API ("Experimental... may change at any time" per official docs) — don't take on this cost unless a concrete requirement demands it.

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| `org.jetbrains.kotlin:kotlin-compiler:2.4.0` | `dev.zacsweers.kctfork:core:0.12.1` | kctfork embeds/loads a specific compiler version internally; if you bump `kotlin-compiler`, re-verify kctfork supports it before bumping — it explicitly documents supporting only one embeddable compiler version at a time. |
| `org.scala-lang:tasty-core_3:<X>` | Any `scalac`/`dotc` whose TASTY **major** version matches and whose TASTY **minor** version is >= the minor version `tasty-core_3:<X>` was built to write | TASTY compatibility is backward-only across minor versions within a major series (currently major version 28, as of the `TastyFormat.scala` constants inspected during this research). A consumer on an older minor version than what you emit **will fail to read** the file ("forwards incompatible release" errors are a known, common failure mode in the ecosystem, e.g. reported against ScalaPB/Gradle). Deliberately target a **low** minor version aligned with the Scala 3 LTS line for maximum downstream compatibility. |
| `ch.epfl.scala:tasty-query_3:1.8.0` | TASTY files up to whatever Scala 3 version tasty-query's release notes claim support for (verify per-release; it tracks the format closely and needs bumping as new TASTY minor versions ship) | If you start emitting a newer TASTY minor version than the pinned `tasty-query` release supports, read-back tests will fail with format errors that are a test-harness limitation, not a bug in Kettle's output — check `tasty-query`'s changelog before assuming a test failure indicates broken emission. |
| Kotlin `2.4.0` toolchain | Gradle `9.6.1` | Matches the versions pinned together in the official `Kotlin/compiler-plugin-template` as of this research; there's no independent reason to deviate. |

## Sources

- Official Kotlin docs: [Custom compiler plugins](https://kotlinlang.org/docs/custom-compiler-plugins.html) — architecture, frontend/backend split, stability warnings — HIGH confidence
- Official Kotlin docs: [K2 compiler migration guide](https://kotlinlang.org/docs/k2-compiler-migration-guide.html) — FIR vs IR migration paths, which existing plugins have migrated — HIGH confidence
- Official Kotlin docs: [Compatibility guide for Kotlin 2.4.x](https://kotlinlang.org/docs/compatibility-guide-24.html) — confirms K1 (`-language-version 1.9`) removal in 2.4.0 (KT-80590) — HIGH confidence
- `github.com/Kotlin/compiler-plugin-template` (fetched directly: `build.gradle.kts`, `compiler-plugin/build.gradle.kts`, `gradle/libs.versions.toml`, `SimplePluginRegistrar.kt`, `SimpleClassGenerator.kt`, `META-INF/services` entries, `gradle-wrapper.properties`) — the official JetBrains scaffold, pinned to Kotlin 2.4.0 / Gradle 9.6.1, confirms `kotlin-compiler` (not embeddable) as the SPI dependency and `CompilerPluginRegistrar`/`FirExtensionRegistrar` as current registration points — HIGH confidence
- `github.com/scala/scala3` (fetched directly: `tasty/src/dotty/tools/tasty/TastyFormat.scala`, directory listing of `tasty/src/dotty/tools/tasty/`) — TASTY major/minor/experimental version scheme, confirmed current major version 28, confirmed `tasty-core` module contents (`TastyBuffer`, `TastyFormat`, `TastyHash`, `TastyVersion`, `TastyHeaderUnpickler`, `TastyReader`) — HIGH confidence
- `repo1.maven.org` POM for `org.scala-lang:tasty-core_3:3.8.4` (fetched directly) — confirms it depends only on `scala3-library_3`, not the full compiler — HIGH confidence
- [docs.scala-lang.org: An Overview of TASTy](https://docs.scala-lang.org/scala3/guides/tasty-overview.html) — general TASTY description; did **not** cover versioning/compatibility specifics (explicitly noted as a gap) — MEDIUM confidence, supplemented by direct source inspection above
- WebSearch (multiple queries, cross-checked against official sources above where possible): Scala minor-version backward/forward compatibility rules, Scala 3.8.4/3.3.8 LTS current versions, Scala 3.9 LTS RC status, `tasty-query` GitHub releases (latest `v1.8.0`, April 2026) — MEDIUM confidence (WebSearch-sourced, partially corroborated by official blog excerpts surfaced in search)
- `github.com/scalacenter/tasty-query` releases API (fetched directly) — confirms latest release `v1.8.0` — HIGH confidence
- WebSearch: Arrow Meta archive status (April 2025) — MEDIUM confidence (single-source WebSearch claim, not independently re-verified via direct GitHub archive-flag check)
- WebSearch: `dev.zacsweers.kctfork` current version `0.12.1`, `kotlin-compiler-embeddable` removal from KGP runtime — MEDIUM confidence (WebSearch-derived version numbers; recommend re-confirming exact patch version against Maven Central at implementation time since these move quickly)

---
*Stack research for: Kotlin-to-TASTY compiler plugin (Kettle)*
*Researched: 2026-08-01*
