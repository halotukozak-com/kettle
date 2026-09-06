# Architecture Research

**Domain:** Build-tool delivery layers for a headless jar-substitution engine (`kettle-consumer`) — sbt,
Mill, and scala-cli integrations analogous to v1.2's shipped Gradle artifact-transform delivery
**Researched:** 2026-09-06
**Confidence:** MEDIUM-HIGH — the existing Gradle mechanism (`KettleConsumerGradlePlugin` /
`KettleDerivedJarTransform` / `ConsumerMain`) was read directly from this repo (HIGH). sbt/Mill/scala-cli
integration-point claims are WebSearch-verified against official docs where cited; none were measured with
a live build in this repo (no sbt/Mill/scala-cli project exists here yet) — flagged MEDIUM per-tool below.
This file does not pick a single tool; that call belongs to STACK.md's parallel feasibility research. This
file gives the control-flow/module architecture for each candidate so the roadmap can sequence phases
regardless of which tool STACK.md ranks first, plus a recommended build order with explicit reasoning.

## Non-Negotiable Constraint (from CONTEXT + v1.2 precedent)

**Every new delivery layer is a consumer of the EXISTING `kettle-consumer` CLI contract, not a new
producer.** The contract, unchanged since Phase 21/23:

```
ConsumerMain <plainJar> <outJar> [<classpathRoot> ...]
```

`ConsumerMain.main()` (`kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt`) reads one
already-resolved Kotlin jar, writes one derived jar, and takes zero-or-more classpath roots for
supertype/classifier resolution during derivation (mirrors `DerivedJarAssembler.assemble`'s `classpath`
parameter). It has **zero** build-tool imports (`checkConsumerPurity`, Phase 23, enforces this
automatically on `kettle-consumer`'s own four classpaths). Every new module in this milestone talks to this
CLI **out of process**, exactly as `KettleDerivedJarTransform` already does via `ExecOperations.javaexec`.
**Do not propose changing this contract** — v1.2 already proved it sufficient for one build tool's very
different plumbing (attribute-based variant selection); a second and third tool reusing it unchanged is the
whole point of the v1.3 candidate goal, and the milestone context explicitly frames it this way.

Two pieces of logic that currently live OUTSIDE this CLI contract, inside `kettle-gradle-plugin` (NOT
inside `kettle-consumer/src/main`), must be re-decided for each new delivery layer — they are Gradle-shaped
policy sitting in front of the CLI, not part of the CLI itself:

1. **"Should this jar even be sent to `ConsumerMain`?"** — `KettleDerivedJarTransform.carriesKotlinMetadata`
   (constant-pool scan for `kotlin/Metadata`) and `.isKotlinRuntimeJar` (three-signal denylist: filename
   prefix, `Kotlin-Runtime-Component:` manifest line, `.kotlin_module` entry) — both private/internal to
   `KettleDerivedJarTransform.kt`, not exposed as a library.
2. **"Where does the tool classpath / kotlin-stdlib resolution root come from?"** — `detachedConfiguration`
   resolution of `dev.kettle:kettle-consumer:$KETTLE_VERSION` and a pinned `kotlin-stdlib` root, both
   Gradle-`Configuration`-shaped, in `KettleConsumerGradlePlugin.kt`.

Neither lives in a build-tool-agnostic module today. This is the single biggest **new** architectural
decision this milestone must make before writing a second delivery layer (see Pattern 1 below).

## Standard Architecture (per candidate delivery layer)

### System Overview — shared shape across all three tools

```
┌──────────────────────────────────────────────────────────────────────────────┐
│                     Build tool's own dependency resolution                   │
│  (sbt: Coursier via `update`/`libraryDependencies` ; Mill: Coursier via      │
│   `ivyDeps`/`resolvedIvyDeps` ; scala-cli: Coursier via `//> using dep`)      │
├──────────────────────────────────────────────────────────────────────────────┤
│                    NEW: Kettle delivery-layer module (per tool)              │
│  ┌───────────────────┐   ┌──────────────────────┐   ┌─────────────────────┐ │
│  │ Jar classification│   │ Cache lookup / miss   │   │ Out-of-process       │ │
│  │ (Kotlin? runtime?  │──▶│ (jar hash, kettle ver,│──▶│ ConsumerMain invoke  │ │
│  │  already derived?) │   │  scala ver) key        │   │ (ProcessBuilder /   │ │
│  └───────────────────┘   └──────────────────────┘   │  ForkOptions/similar)│ │
│                                                        └──────────┬──────────┘ │
├────────────────────────────────────────────────────────────────────┴──────────┤
│              UNCHANGED: kettle-consumer (ConsumerMain CLI, headless)          │
│              UNCHANGED: kettle-mapper / kettle-tasty-emitter / kettle-model   │
│              UNCHANGED: kettle-metadata-frontend                             │
├────────────────────────────────────────────────────────────────────────────────┤
│         Substituted classpath fed back into the build tool's own             │
│         compile/run/test task graph (compile- AND runtime-scoped, both)      │
└────────────────────────────────────────────────────────────────────────────────┘
```

The top and bottom bars are genuinely different per tool (that's the whole research question); the middle
two bars are the **new, reusable-in-spirit** logic this milestone adds three times (once per tool), unless
factored into a shared library (Pattern 1).

### Component Responsibilities

| Component | Responsibility | Gradle's existing implementation (reference) |
|-----------|----------------|------------------------|
| Jar classifier | Decide whether a resolved jar is a plain Kotlin jar (derive it), a Kotlin-runtime jar (pass through unchanged), or a non-Kotlin jar (pass through unchanged) | `KettleDerivedJarTransform.carriesKotlinMetadata` / `.isKotlinRuntimeJar` — currently Gradle-module-local, candidate to extract (Pattern 1) |
| Cache | Key derived-jar output on `(input jar content hash, Kettle version, Scala version)`; skip re-derivation on a hit | Gradle's own transform-output cache (zero hand-rolled code) — **not available to sbt/Mill/scala-cli**, see Caching section below |
| Tool-classpath resolution | Resolve `dev.kettle:kettle-consumer:<version>` (+ transitive `kettle-metadata-frontend`/`kettle-mapper`/`kettle-tasty-emitter`, ASM, `kotlin-metadata-jvm`) as the OUT-OF-PROCESS classpath `ConsumerMain` runs on — never the build's own compile/runtime classpath | `detachedConfiguration` in `KettleConsumerGradlePlugin.apply()` |
| Out-of-process invoke | Shell `ConsumerMain <in> <out> [roots...]`, propagate non-zero exit as a build failure | `ExecOperations.javaexec {}` inside `KettleDerivedJarTransform.transform()` |
| Classpath substitution | Feed the derived jar back in place of the original on BOTH compile and runtime scopes | Gradle: a dedicated `dev.kettle.derived` attribute requested independently on `compileClasspath` AND `runtimeClasspath` (23-RESEARCH.md Q4 — each `Configuration` needed its own explicit request) |

## Recommended Project Structure

Two structural questions apply to every one of the three candidate tools: (1) new module vs. extending an
existing one, (2) whether the two pieces of Gradle-local policy above become a shared library.

```
kettle-consumer-support/                        # NEW, tool-agnostic (Pattern 1 — recommended)
└── src/main/kotlin/dev/kettle/consumer/support/
    ├── KotlinJarClassifier.kt                  # carriesKotlinMetadata / isKotlinRuntimeJar, hoisted
    │                                              out of kettle-gradle-plugin, made public
    └── DerivedJarCacheKey.kt                    # (jarContentHash, kettleVersion, scalaVersion) -> path
                                                   naming/hashing helper, shared cache-dir-layout logic

kettle-gradle-plugin/                            # UNCHANGED shape; KettleDerivedJarTransform's private
└── ...                                            classifier methods become thin callers into the new
                                                     shared module (small, low-risk refactor of a module
                                                     v1.3 IS allowed to touch)

kettle-sbt-plugin/                               # NEW module, first tool (see Build Order)
└── src/main/scala/dev/kettle/sbt/
    ├── KettlePlugin.scala                       # AutoPlugin, trigger = allRequirements
    ├── KettleClasspathTask.scala                # overrides (Compile/Runtime) externalDependencyClasspath
    └── KettleOnDiskCache.scala                  # (jar hash, kettle ver, scala ver) -> cached derived jar,
                                                    since sbt has no Gradle-transform-equivalent cache

kettle-mill-plugin/                              # NEW module, if/when Mill is built
└── src/dev/kettle/mill/
    └── KettleModule.scala                       # a `JavaModule`/`ScalaModule` mixin trait; Mill's own
                                                     Target-hash caching covers most of what sbt needs
                                                     KettleOnDiskCache for (see Caching section)

kettle-scalacli-plugin/ (or kettle-scala-cli-launcher/)   # NEW, if/when scala-cli is built — NOT a
└── src/main/kotlin/dev/kettle/scalacli/                    "plugin" in the sbt/Mill sense; see Pattern 3
    └── KettleScalaCliLauncher.kt                            (wrapper/launcher control flow, not a hook)
```

### Structure Rationale

- **`kettle-consumer-support` (new, shared):** the classifier + cache-key logic is genuinely build-tool-
  agnostic already (it operates on `java.io.File`/byte arrays and plain strings) — the ONLY reason it lives
  inside `kettle-gradle-plugin` today is that no second consumer existed yet. Extracting it once, before
  building a second delivery layer, avoids copy-pasting `isKotlinRuntimeJar`'s three-signal denylist into
  three separate Kotlin/Scala codebases and having them drift. This module sits ALONGSIDE
  `kettle-consumer` (same "headless, build-tool-agnostic" tier) but is a distinct module because
  `kettle-consumer`'s own `src/main` is frozen for this milestone (per the question's constraint) —
  `kettle-consumer-support` is new, so it never touches the frozen file.
- **One new module per build tool**, not one shared "delivery" module with tool-conditional code — matches
  the existing precedent (`kettle-gradle-plugin` is Gradle-only) and keeps each tool's own dependency
  (sbt's plugin API, Mill's build-tool-as-a-library API, or nothing at all for the scala-cli launcher) from
  leaking into the others' compile classpaths — the same "keep `tasty-core`/ASM off the buildscript
  classpath" discipline the Gradle transform already follows, generalized to "keep sbt's/Mill's own APIs
  out of each other's modules too."

## Architectural Patterns

### Pattern 1: Extract the classifier + cache-key logic into a shared, tool-agnostic module BEFORE the
second delivery layer is built

**What:** Move `carriesKotlinMetadata`/`isKotlinRuntimeJar` (currently private/internal to
`KettleDerivedJarTransform.kt`) into a new `kettle-consumer-support` module, made public, with the same
three-signal denylist and constant-pool scan. Add a small `DerivedJarCacheKey` helper (content-hash a file,
combine with `kettleVersion`/`scalaVersion` strings into a stable cache-directory-safe name) alongside it.

**When to use:** Before writing the FIRST new build-tool module (sbt, per the recommended order below) —
retrofitting `kettle-gradle-plugin` to call the shared module is a small, low-risk, mechanical refactor
(move + re-export), and doing it first means the sbt plugin is written against the real shared abstraction
from day one instead of a second copy-paste that then has to be reconciled later.

**Trade-offs:** Touches `kettle-gradle-plugin/src/main` (allowed — only `kettle-model`/`kettle-mapper`/
`kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-consumer`'s OWN `src/main` are off-limits per this
milestone's constraint). Adds one new module to the dependency graph. The alternative (copy-paste the
denylist into each new plugin) is faster for exactly one more tool but guarantees drift the moment
`isKotlinRuntimeJar`'s denylist needs a new entry (it has already grown once, 24-03) — three copies to keep
in sync is a real, not hypothetical, maintenance cost given this project's own history of iterating that
list.

**Example (illustrative shape, not final API):**
```kotlin
// kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt
object KotlinJarClassifier {
    fun carriesKotlinMetadata(jar: File): Boolean = /* unchanged constant-pool scan, hoisted */
    fun isKotlinRuntimeJar(jar: File): Boolean = /* unchanged three-signal denylist, hoisted */
}
```

### Pattern 2: Task/Target-level classpath override (sbt and Mill)

**What:** Both sbt and Mill resolve dependencies via Coursier into an internal report, then derive
compile-scope and runtime-scope classpaths from it as separate tasks/targets. A Kettle plugin overrides
those derived classpath tasks/targets (NOT the raw resolution step), mapping each resolved jar through
"classify → cache-lookup-or-derive → substitute," and returns the transformed classpath. This is the direct
analogue of Gradle's artifact transform, expressed as a task/target override instead of an attribute-driven
variant selection.

- **sbt:** override `(Compile / externalDependencyClasspath)` and `(Runtime / externalDependencyClasspath)`
  (or the higher-level `dependencyClasspath` in each scope) — sbt's own classpath machinery already treats
  Compile and Runtime as independent scoped tasks (https://www.scala-sbt.org/1.x/docs/Classpaths.html,
  WebSearch-verified), which is the SAME "compile and runtime are independent, each needs its own explicit
  wiring" shape 23-RESEARCH.md Q4 measured for Gradle — not a Gradle-specific quirk, a general "compile vs.
  runtime are separate resolution scopes in every JVM build tool built on this lineage" fact.
- **Mill:** override the `compileClasspath`/`runClasspath` targets (or the transitive-jar-producing
  targets they read from) inside a `JavaModule`/`ScalaModule` mixin trait
  (https://mill-build.org/mill/javalib/dependencies.html,
  https://mill-build.org/mill/0.11.x/Extending_Mill.html — WebSearch-verified: custom targets are
  first-class, cached automatically on their upstream input hash). Mill's Target model is a closer
  structural match to Gradle's content-hash-keyed transform cache than sbt's — see Caching section.

**When to use:** For sbt and Mill specifically — both expose a typed, override-able classpath-producing
task/target that sits between "resolve dependencies" and "hand classpath to the compiler," which is
exactly the seam the Gradle transform occupies.

**Trade-offs:** Requires re-deriving BOTH the compile-scope and runtime-scope override (the same
"criterion 4, both configurations" work Gradle needed) — a real, recurring cross-cutting cost, not a
one-time thing. Neither tool auto-detects "this project has Scala 3 + this Kotlin dependency" the way the
Gradle transform's attribute matching does automatically for every jar on the classpath — the override
must decide per-jar which ones to touch (this is exactly Pattern 1's classifier's job, called from inside
the override).

**Example (sbt, illustrative — not measured in this repo, no sbt project exists yet):**
```scala
// kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala
object KettlePlugin extends AutoPlugin {
  override def trigger = allRequirements  // auto-applies to every (sub)project, no enablePlugins(...) needed
  override lazy val projectSettings = Seq(
    Compile / externalDependencyClasspath := substituteDerived((Compile / externalDependencyClasspath).value),
    Runtime / externalDependencyClasspath := substituteDerived((Runtime / externalDependencyClasspath).value),
  )
}
```

### Pattern 3: Wrapper/launcher, not a plugin (scala-cli)

**What:** scala-cli has no general build-time plugin/hook API analogous to sbt's `AutoPlugin` or Mill's
module-trait system (WebSearch: scala-cli's own docs describe `//> using` directives, CLI options, and
Coursier repository configuration — no extension point for "run code before/after dependency resolution,
before compilation" was found). The only tractable shape is a **thin launcher** that:
1. Parses the project's `//> using dep "..."` directives (or accepts the same dependency list on its own
   CLI) to find the declared Kotlin coordinates.
2. Resolves those coordinates via Coursier itself (same library scala-cli uses internally) to get the
   plain jars.
3. Runs the classify → cache-lookup-or-derive → `ConsumerMain` pipeline exactly like the other two tools.
4. Re-invokes the REAL `scala-cli` as a subprocess, either (a) with `--jar`/`--extra-jars` pointing at the
   derived jars and the original Kotlin coordinates suppressed some other way, or (b) publishing the
   derived jars into a **local, GAV-identical Maven-layout "shadow repository"**
   (`~/.cache/kettle/shadow-repo/<group>/<artifact>/<version>/...`) and prepending it as a
   higher-priority Coursier repository via `--repository file:///...` — letting scala-cli's OWN normal
   `//> using dep` resolution pick the derived jar up transparently because it resolves to the identical
   coordinate, just from a repo checked first. Option (b) is the more elegant one: it needs **no dependency
   suppression trick** and generalizes to sbt/Mill too (all three are Coursier-based — WebSearch-confirmed
   sbt has used Coursier as its default resolver since 1.3, Mill and scala-cli are Coursier-native by
   design), making it a candidate SHARED substitution mechanism across all three tools rather than a
   scala-cli-only workaround — see Open Questions.

**When to use:** scala-cli only, among the three candidates — it is the ONLY one of the three with no
task/target-override seam to hook into.

**Trade-offs:** This inverts the control flow from "hook into the tool" to "wrap the tool" — the launcher
becomes something the user invokes INSTEAD of `scala-cli` directly (e.g. `kettle-scala-cli run app.scala`),
which is a materially different UX from "add one plugin line" (Gradle/sbt/Mill). Whether that still counts
as "no manual step" depends on how the launcher is packaged/distributed (a shell alias, a Coursier-installed
app, a `//> using` directive that itself triggers the wrapper — scala-cli does support custom "app"
installation via `cs install`, which is a plausible distribution path, WebSearch, not verified against a
live install in this research pass).

## Data Flow

### Dependency resolution → jar substitution → compile (shared shape, tool-specific plumbing)

```
[Build tool resolves dependency coordinates via Coursier]
    ↓
[Resolved jar set: N jars, each a File on disk, tool-specific report shape]
    ↓
[NEW per-tool module: for each jar]
    ↓ classify (kettle-consumer-support: KotlinJarClassifier)
    ├─ not a Kotlin jar / is a kotlin-runtime jar → pass through unchanged
    └─ is a plain Kotlin jar → cache lookup on (contentHash, kettleVersion, scalaVersion)
           ├─ HIT  → use cached derived jar path
           └─ MISS → invoke `ConsumerMain <jar> <cacheSlot> [classpathRoots...]` OUT OF PROCESS
                       ↓
                     [UNCHANGED kettle-consumer → kettle-metadata-frontend → kettle-mapper →
                      kettle-tasty-emitter → kettle-model pipeline, exactly as today]
                       ↓
                     derived jar written to cacheSlot
    ↓
[Substituted classpath: same N entries, Kotlin ones now pointing at derived jars]
    ↓ (BOTH compile-scope AND runtime-scope classpaths substituted independently — every tool)
[Build tool's own compiler/runner invoked with the substituted classpath]
```

### Key Data Flows

1. **Cache-key computation is now Kettle's own responsibility, not the build tool's** (except possibly
   Mill — see Caching section) — this is the single largest NEW cross-cutting concern relative to Gradle,
   where the entire `(jar hash, Kettle version, Scala version)` key was free (Gradle's own transform
   identity computation). For sbt and scala-cli, Kettle must compute and check this key itself.
2. **Compile-scope and runtime-scope substitution are two separate wiring points in every tool measured**,
   not a Gradle-specific quirk — matches 23-RESEARCH.md Q4's finding generalized across the whole Coursier-
   based JVM build-tool lineage.

## Caching: where it lives per tool

| Tool | Does the tool's own cache mechanism cover `(jar hash, kettle ver, scala ver)`? | Recommendation |
|---|---|---|
| Gradle (shipped v1.2, reference) | YES — Gradle's transform-output cache keys on `@InputArtifact` content hash + `@Input`/`@Nested` parameters automatically; zero hand-rolled cache (23-RESEARCH.md) | N/A, already shipped |
| sbt | NO general equivalent. sbt's `FileFunction.cached(cacheDir)(FilesInfo.hash -> FilesInfo.exists) { ... }` (`sbt.util.FileFunction`, part of sbt's own IO/caching utilities, WebSearch-confirmed as the standard "input-hash-gated task" idiom, e.g. used by sbt's own `compile`/`packageBin`) covers the CONTENT-HASH half but does not natively fold in extra string parameters like Kettle/Scala version — those must be encoded into the cache directory PATH itself (e.g. `cacheBaseDir / kettleVersion / scalaVersion / <jarHash>`) | **A new, Kettle-owned on-disk cache**, directory-keyed exactly as above, wrapped in `FileFunction.cached` for sbt's own up-to-date-checking UX (so `sbt compile` itself reports the classpath task as unchanged, not just Kettle's own derivation skipping work) |
| Mill | PARTIAL-TO-YES. Mill Targets cache automatically on a hash of ALL their transitive inputs, recursively, stored under `out/<module>/<target>.json`/`out/<module>/<target>.dest` (WebSearch: "Targets are cached when first run until their inputs change" — mill-build.org). If `kettleVersion`/`scalaVersion` are themselves Mill inputs (e.g. read from a `T.input { ... }` or plain `def` returning a version string) feeding the SAME target that reads the resolved classpath, Mill's own signature/hash computation naturally folds them into the cache key — structurally the closest match to Gradle's model of the three tools | **Prefer Mill's own Target-caching** over a hand-rolled cache; only fall back to an explicit on-disk cache if a concrete gap is found (e.g. cross-`./mill` process persistence, or sharing across machines/CI, which Mill's local `out/` dir does not do by itself — analogous to needing `@CacheableTransform`'s build-cache half in Gradle) |
| scala-cli | NO persistent build-tool-level cache of ANY kind across invocations for this purpose — scala-cli's own caching is Coursier's artifact-download cache (`~/.cache/coursier`) plus an ephemeral Bloop/BSP compile-server cache; neither is a content-addressed "derived artifact" cache, and scala-cli has no cross-run memoization concept comparable to Gradle transforms or Mill targets (WebSearch, consistent with scala-cli's single-file/scripting design goals) | **A new, Kettle-owned on-disk cache is mandatory here, not optional** — same directory-keyed scheme as sbt's, but with NO host build-tool mechanism to piggyback on for even the up-to-date-reporting UX; the launcher (Pattern 3) must do its own hit/miss decision on every invocation |

**Recommendation:** design ONE shared on-disk cache format now (Pattern 1's `DerivedJarCacheKey` +
directory-under-`~/.cache/kettle/derived-jars/<kettleVersion>/<scalaVersion>/<jarContentHash>.jar` or
equivalent), used identically by the sbt plugin and the scala-cli launcher, and used by Mill ONLY as a
fallback if Mill's own Target-caching is found insufficient for cross-invocation persistence at
implementation time — this keeps exactly one cache implementation to reason about/test instead of three,
while still letting Mill get "free" in-process caching from its own model where that's genuinely better.

## Anti-Patterns

### Anti-Pattern 1: Assuming "the build tool already caches dependency resolution, so Kettle doesn't need
to"

**What people might do:** reason that since sbt/Mill/scala-cli all cache RESOLVED artifacts (via Coursier's
own download cache) that's equivalent to caching Kettle's DERIVED output, and skip building a Kettle-owned
cache.
**Why it's wrong:** Coursier's cache is keyed on the ORIGINAL artifact's coordinate/checksum, not on
"(original jar, Kettle version, Scala version) → derived jar." A cache hit on the original Kotlin jar's
download says nothing about whether a previously-derived jar for that same content + the current
Kettle/Scala version already exists — exactly the gap Gradle's transform-output cache closed automatically
and that sbt/scala-cli have no equivalent for.
**Do this instead:** build the explicit `(jarContentHash, kettleVersion, scalaVersion)` cache described
above; treat Coursier's own cache as answering an entirely different, unrelated question ("do I need to
re-download this jar from the network").

### Anti-Pattern 2: Wiring only the compile-scope classpath override and assuming it "obviously" covers
runtime too

**What people might do:** given sbt's/Mill's classpath model LOOKS like a single unified thing per module,
override only the compile-time-visible classpath task/target.
**Why it's wrong:** 23-RESEARCH.md Q4 measured this exact mistake for Gradle (compileClasspath's attribute
request did not propagate to runtimeClasspath) and the underlying reason — compile and runtime are
independent resolution scopes — is a general Ivy/Coursier-lineage fact, not Gradle-specific. A program
that compiles clean against derived TASTY but then loads the ORIGINAL (un-derived) jar at runtime silently
reintroduces the exact "TASTY ignored" failure mode Kettle exists to prevent, at the worst possible point
(runtime, not compile-time).
**Do this instead:** explicitly override BOTH the compile-scope and runtime-scope classpath-producing
task/target in every tool, and — mirroring `ConsumerTransformSubstitutionControlTest`'s Gradle precedent —
write a negative-control test per tool proving the substitution is genuinely wired (revert one scope's
override, confirm the ORIGINAL jar resolves there while the other scope still gets the derived one).

## Integration Points

### External Services / Tools

| Tool | Integration Pattern | Notes |
|---|---|---|
| sbt | `AutoPlugin` with `override def trigger = allRequirements`, overriding `Compile`/`Runtime` scoped `externalDependencyClasspath` | Matches Gradle's "apply once, auto-covers every subproject" UX bar — sbt plugins CAN auto-trigger project-wide (WebSearch-confirmed standard `AutoPlugin` idiom), unlike Mill (see below) |
| Mill | A `JavaModule`/`ScalaModule` mixin trait (e.g. `with KettleModule`) that users add per-module in their `build.mill`/`build.sc`, overriding `compileClasspath`/`runClasspath` targets | **New cross-cutting concern vs. Gradle:** Mill's own idiom (mirroring `mill-scalafmt` and similar community plugins, WebSearch) is per-module trait mixing, not a single global `apply()` — a Mill consumer must add `with KettleModule` to every Scala module in their build, not "add one plugin line" once. This is a real UX/ergonomics gap relative to both Gradle's and sbt's "apply once" story and should be flagged as a phase-scoping/documentation concern, not silently assumed away |
| scala-cli | No plugin API found; a wrapper/launcher process (Pattern 3) that pre-resolves, derives, and either re-invokes `scala-cli` with substituted `--jar` args or (preferred) populates a GAV-identical local shadow repository and prepends it via `--repository` | **New cross-cutting concern vs. Gradle:** no persistent build-tool-level cache AND no hook-based integration point at all — both concerns compound (every invocation both re-decides "derive or reuse" AND must re-invoke the real tool as a subprocess rather than being invoked itself) |
| Coursier (shared substrate) | All three tools resolve dependencies through Coursier (sbt since 1.3, Mill and scala-cli natively) | Not previously relevant to Gradle (which has its own resolution engine); this project-wide fact is what makes the "GAV-identical shadow repository" idea (Pattern 3) a candidate SHARED mechanism across sbt/Mill/scala-cli rather than three unrelated implementations — worth a dedicated feasibility spike before committing to per-tool task/target overrides for all three (see Open Questions) |

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| New delivery-layer module ↔ `kettle-consumer` | Out-of-process CLI invocation only (`ConsumerMain <in> <out> [roots...]`), exactly as Gradle's transform already does via `ExecOperations.javaexec` | Unchanged contract; each tool supplies its own process-spawning primitive (sbt: `scala.sys.process` or `java.lang.ProcessBuilder`; Mill: `os.proc` — Mill's own subprocess-execution library, already idiomatic for exactly this shape; scala-cli launcher: plain `ProcessBuilder`, since the launcher is itself a standalone JVM program, not running inside scala-cli's own process) |
| New delivery-layer module ↔ `kettle-consumer-support` (new, Pattern 1) | Direct library call (JVM classpath dependency, not a process boundary) | Shared classifier + cache-key logic; a compile-time dependency of every new delivery-layer module, same tier as `kettle-consumer` itself |
| `kettle-gradle-plugin` ↔ `kettle-consumer-support` (retrofit) | Direct library call, replacing the current private/internal methods | Small, mechanical refactor; not required for v1.3 to function, but strongly recommended before writing a second copy of the same logic (Pattern 1) |
| Tool-classpath resolution (which jars `ConsumerMain` itself runs with) | Each tool's OWN dependency-resolution mechanism, pointed at `dev.kettle:kettle-consumer:<version>` (+ transitives) — NEVER the consumer's own compile/runtime classpath | sbt: a `detachedConfiguration`-equivalent resolution (e.g. `Def.task` pulling from a dedicated, separate `ModuleID` resolution, or bundling the tool jars INSIDE the sbt plugin's own jar via `sbt-buildinfo`/shading — needs a concrete spike, not yet measured); Mill: `mill.util.Jvm.resolveDependencies`-style API (Mill has first-class "resolve me these coordinates on demand" support, more natural fit than sbt's plugin-classpath entanglement); scala-cli launcher: since it's a standalone JVM app, it can simply depend on `kettle-consumer` directly at build time, no runtime resolution trick needed at all — **the launcher shape sidesteps this whole "keep tasty-core off MY classpath" problem, because there is no shared host-tool classpath to protect it from** |

## Suggested Build Order

**sbt first, Mill second, scala-cli third (or last/deferred) — pending STACK.md's own feasibility
confirmation**, for these reasons, weighted in this order:

1. **Ergonomic parity with the shipped Gradle UX bar is achievable for sbt (AutoPlugin auto-trigger) and
   Mill (per-module trait) but requires an architecture change (wrapper/launcher) for scala-cli.** Shipping
   the tool that most closely preserves "add one thing, no manual step" first keeps the milestone's
   acceptance bar comparable to v1.2's, rather than immediately confronting the hardest integration-shape
   problem.
2. **sbt has the largest existing Scala-native user base** (explicitly named in the milestone's own
   question as a candidate reason) — shipping it first maximizes near-term real-world validation
   opportunities (an sbt-built consumer of a plain Kotlin jar is a more readily-available real-world target
   than a from-scratch Mill or scala-cli project), continuing this project's own "measured against a real
   consumer" discipline.
3. **Mill's Target-caching model is architecturally the cleanest of the three** (closest to Gradle's own
   content-hash-keyed transform cache) but Mill's smaller ecosystem means fewer real third-party Kotlin-jar
   consumers exist today to validate against — a genuine advantage for IMPLEMENTATION simplicity, a genuine
   disadvantage for VALIDATION-target availability. Building it second lets the shared
   `kettle-consumer-support` module (Pattern 1) and the on-disk cache format (if needed as Mill's fallback)
   already exist and be reused rather than re-derived.
4. **scala-cli last, or explicitly descoped/deferred within v1.3**, because it is not a "plugin" in the
   sbt/Mill sense at all — it requires inventing a NEW control-flow shape (wrapper/launcher, Pattern 3) that
   has no precedent in this project's own architecture (every prior delivery mechanism, compiler-plugin AND
   Gradle-transform, was a HOOK INTO an existing tool, never a WRAPPER AROUND one). Sequencing it last means
   the two "hook into an existing tool" tools are both shipped and battle-tested (their own shared
   classifier/cache code stable) before tackling the one candidate that inverts the control flow — reduces
   the risk of the launcher's genuinely novel shape absorbing lessons that turn out differently once sbt
   and Mill are real, shipped precedent rather than research-stage guesses.

**This order should be re-validated against STACK.md's own findings** — if STACK.md's feasibility research
finds a blocking issue with sbt specifically (e.g., no clean way to resolve the tool classpath without
`compileOnly`-style leakage, a concrete sbt-plugin-classpath entanglement problem not yet spiked here), Mill
may need to move first. The reasoning above is architecture-shape-driven (what integration point exists,
how ergonomically close to Gradle's UX it can get, how novel the control flow is), not a final feasibility
verdict — that verdict is STACK.md's job.

## Open Questions

1. **Does the "GAV-identical shadow Maven repository" idea (Pattern 3) generalize cleanly enough to become
   the ONE shared substitution mechanism for all three tools**, rather than three separate task/target
   overrides plus a launcher? This was not spiked in this research pass (no sbt/Mill/scala-cli project
   exists in this repo yet) — it's a promising architectural simplification (all three tools already use
   Coursier, and repository-priority-based resolution is a well-understood Coursier mechanism) but carries
   its own chicken-and-egg problem (the FIRST resolution of a not-yet-derived coordinate still needs to hit
   the REAL repository, so at minimum a two-pass resolve is unavoidable for a cold cache, in every tool).
   Recommended as this milestone's own first feasibility spike, mirroring v1.2 Phase 19's CSPIKE-01
   precedent (measure both foundation blockers — "can each tool be pointed at a higher-priority local Maven
   repo" and "does that repo need to be re-populated before or after the FIRST real resolve" — before
   committing implementation effort to any one tool's task/target-override plumbing).
2. **sbt plugin's own classpath, for resolving `dev.kettle:kettle-consumer:<version>` as the OUT-OF-PROCESS
   tool classpath** — not measured in this pass. sbt plugins run on the build's OWN classpath (unlike
   Gradle's clean `detachedConfiguration` separation), so keeping `tasty-core`/ASM/`kotlin-metadata-jvm` off
   the sbt plugin's own resolved classpath (mirroring the Gradle transform's `compileOnly`-equivalent
   discipline) needs its own concrete spike — a real, not hypothetical, risk given sbt plugins are
   themselves just another resolved dependency graph, with no built-in "detached configuration" concept
   equivalent to Gradle's.
3. **Whether Mill's own Target-caching is sufficient WITHOUT a Kettle-owned on-disk cache at all**, or
   whether cross-`./mill` invocation / cross-CI-runner persistence still needs one (analogous to
   `@CacheableTransform`'s remote-build-cache half, which Gradle's LOCAL transform cache alone did not
   cover) — flagged in the Caching table above as a concrete implementation-time question, not resolved
   here.

## Sources

- **Primary (HIGH confidence, read directly from this repo):**
  `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt`,
  `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt`,
  `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt`,
  `.planning/milestones/v1.2-phases/23-gradle-artifact-transform-delivery-caching/23-RESEARCH.md`,
  `.planning/milestones/v1.2-phases/23-gradle-artifact-transform-delivery-caching/23-GATE-EVIDENCE.md`,
  `.planning/PROJECT.md`.
- **Secondary (MEDIUM confidence, WebSearch, not independently measured with a live sbt/Mill/scala-cli
  build in this repo):**
  - sbt classpaths/scopes: https://www.scala-sbt.org/1.x/docs/Classpaths.html,
    https://www.scala-sbt.org/1.x/docs/Library-Management.html,
    https://www.scala-sbt.org/1.x/docs/Plugins.html (AutoPlugin/allRequirements auto-trigger idiom)
  - Mill targets/caching/extension: https://mill-build.org/mill/0.11.x/Extending_Mill.html,
    https://mill-build.org/mill/javalib/dependencies.html,
    https://mill-build.org/mill/0.9.12/Configuring_Mill.html
  - scala-cli directives/CLI options (no plugin API found):
    https://scala-cli.virtuslab.org/docs/reference/scala-command/cli-options/,
    https://scala-cli.virtuslab.org/docs/reference/directives/,
    https://docs.scala-lang.org/sips/scala-cli.html (SIP-46)
  - sbt-on-Coursier-since-1.3, Mill/scala-cli Coursier-native design — training-data-supported, consistent
    with, not contradicted by, the WebSearch results above; not independently re-verified against a
    changelog in this pass — treat as MEDIUM, not HIGH.

---
*Architecture research for: build-tool delivery layers beyond Gradle (sbt, Mill, scala-cli), Kettle v1.3*
*Researched: 2026-09-06*
