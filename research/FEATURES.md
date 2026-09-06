# Feature Research

**Domain:** Build-tool delivery plugins for consumer-side Kotlin→TASTY substitution (sbt, Mill, scala-cli),
extending the shipped `dev.kettle.consumer` Gradle artifact-transform UX to other JVM build tools
**Researched:** 2026-09-06
**Confidence:** MEDIUM — mechanisms for sbt/Mill are grounded in official docs + precedented plugin patterns
(HIGH confidence on the extension points themselves, MEDIUM on the exact task names/wiring since no
existing plugin does literally this); scala-cli's *lack* of a usable extension point is the one HIGH-confidence,
well-corroborated negative finding of this research pass. Community demand signals are LOW confidence — see
"Community Demand Grounding" — because the concept (consume a plain Kotlin jar as native TASTY) is novel
enough that no tracker shows anyone asking for it by name.

## What Already Exists (DO NOT re-research or rebuild)

The v1.2 milestone shipped `kettle-metadata-frontend` (extraction from `.class`+`@Metadata`) and
`kettle-consumer` (a headless, build-tool-agnostic derived-jar assembler CLI), fronted today by exactly one
delivery mechanism: the Gradle `dev.kettle.consumer` plugin, a `@CacheableTransform` artifact transform
cached by `(jar content hash, Kettle version, Scala version)`. v1.3's job is **three more thin adapters**
in front of that same unchanged core — not a fourth generation path, not a new cache-key scheme, not new
Kotlin-fidelity coverage. Every finding below assumes `kettle-consumer`'s existing CLI contract (jar in,
Kettle version pin, target Scala version, output dir → derived jar out) is reused as-is; anything a build-tool
plugin needs that the CLI doesn't yet expose (e.g., a dry-run/report mode, a shared cross-tool cache
directory flag) is a small, additive CLI surface change, not a `kettle-model`/`kettle-mapper`/
`kettle-tasty-emitter` change.

## Feature Landscape

### Table Stakes (Users Expect These — Must Match the Gradle UX Bar)

The Gradle bar, restated precisely: one config addition, zero manual steps, automatic detection of which
deps are plain Kotlin jars (no user allow-list), correct `(jar hash, Kettle version, Scala version)` caching,
no stale-derived-jar risk under the tool's own incremental-build model.

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| sbt: one-line `addSbtPlugin` activation, zero required settings | Matches Gradle's "one configuration block"; sbt plugin authors' own convention is `trigger = allRequirements` so a bare `addSbtPlugin(...)` line is the *entire* config surface | MEDIUM | Official sbt docs confirm `Compile / dependencyClasspath` (type `Seq[Attributed[File]]`) is a per-`Configuration`-scoped, override-able task, and each entry's `Attributed` map carries the originating `ModuleID`/`Artifact` — exactly the metadata needed to run the same "is this a plain Kotlin jar" detection the Gradle transform runs. Must be overridden consistently across `Compile`, `Runtime`, and (if enabled) `Test`/`IntegrationTest` scopes, plus cross-module `exportedProducts`/`exportedProductJars` in multi-project builds — this is *why* it's MEDIUM not LOW: several scopes, one correct answer, easy to miss one and get a silent partial substitution. |
| sbt: automatic detection, no allow-list | Gradle path substitutes ANY plain Kotlin dependency jar it finds, not just ones the user names | LOW | Detection logic (does this jar carry Kotlin `@Metadata`?) already exists in `kettle-metadata-frontend`/`kettle-consumer`; the sbt plugin only needs to run it per resolved file, reusing the existing check unchanged. |
| Mill: trait mixin (`with KettleConsumerModule`) + one `//| mvnDeps` header import line | Matches "a Mill trait mixin" bar from the milestone brief; Mill's own convention for pulling in contrib/community modules is exactly this two-line shape (header import + trait mixin), demonstrated by real contrib modules (e.g. `ScalaPBModule`) | LOW-MEDIUM | Mill's task-override idiom (`override def compileClasspath = Task { ... super.compileClasspath() ... }`) is the cleanest of the three tools for this — `resolvedMvnDeps`/`resolvedIvyDeps` and `compileClasspath`/`runClasspath` are all plain overridable `Task`s returning `Seq[PathRef]`, and Mill's own contrib modules already post-process resolved dependency jars in an analogous way (`ScalaPBModule.scalaPBSources` unzips resolved dep jars via `defaultResolver().classpath(...)`). |
| Mill: derived-jar identity must be content-hash-named, not rely on default `PathRef` quick-hash | No stale-derived-jar risk under Mill's own Task memoization | LOW | Mill's default `PathRef` equality/quick-hash is mtime+size-based, not full-content, for performance. Since v1.2's existing cache key is already `(jar content hash, Kettle version, Scala version)`-named, the Mill plugin should keep naming derived-jar files by that same hash (already the existing pattern) so a changed *source* jar with unlucky same-mtime-window never gets a stale-cache false-positive — a straightforward reuse of an existing decision, not new design. |
| Mill: automatic detection, no allow-list | Same rationale as sbt row | LOW | Same reused detection logic. |
| Correct `(jar hash, Kettle version, Scala version)` caching, reused unchanged, on sbt/Mill | This is the exact cache key DELIVER-02 already validated for Gradle; re-deriving a different key scheme per tool would be a real regression | LOW | Pure reuse — the risk is entirely in *plumbing* the key through each tool's own caching, not inventing a new key. |
| A single headless `kettle-consumer` CLI invocation underlies all three plugins | Consistency/no re-implementation risk; also the literal quality-gate requirement | LOW | All three (sbt, Mill, and any scala-cli helper) shell out to (or in-process-embed) the same unchanged `kettle-consumer` CLI contract from v1.2 DELIVER-03 — this is an architectural constraint, not a feature to "build." |
| scala-cli: SOME documented path to Kettle-derived deps, even if not automatic | Users following the milestone's own "add one plugin/config" framing will look for a scala-cli equivalent and need an honest answer, not silence | LOW (documentation only) | **Not achievable at the same automatic, one-line bar today** — see Anti-Features and Architecture Note below. Table stakes for scala-cli in v1.3 is realistically: document `scala-cli export --sbt` (or `--mill`) + apply the real sbt/Mill Kettle plugin as the supported path, since scala-cli's own team already positions `export` as the intended escape hatch for "outgrew scala-cli's capabilities" (VirtusLab docs, `--power`/experimental-flagged). |

### Differentiators (Competitive Advantage)

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| `--dry-run`/diagnostic mode (all tools) listing which deps *would* be substituted, and why (or why refused) | Builds trust in an otherwise-invisible substitution mechanism; genuinely useful when a user sees an unexpected stack trace and wants to know "is this jar derived or original?" | LOW-MEDIUM | Reuses existing detection/report logic from `kettle-consumer`; just skip the actual write-and-substitute step and print a table. A small, additive CLI flag on the existing headless core, not new generation logic. |
| Shared cross-tool derived-jar cache location (e.g. a single `~/.kettle/cache`-style directory, not per-tool-siloed) | A monorepo or CI matrix mixing sbt/Mill (or a dev switching tools) never regenerates the same derived jar twice | LOW-MEDIUM | Cache key scheme is already tool-agnostic (`jar hash, Kettle version, Scala version`); the only new work is agreeing on and wiring a shared cache *location* across the sbt/Mill plugins (Gradle's own transform cache stays Gradle-local by Gradle's own design, so full three-way sharing may not be possible — worth scoping to "sbt+Mill share" as the realistic win). |
| Metals/BSP-visible derived symbols (navigate-to-definition into synthetic case-class members, hover showing real Scala 3 signatures, not Java-interop-shaped ones) | The single most visible "does this actually feel native" proof point for a developer | MEDIUM-HIGH | Real risk, not assumed free: Metals reads classpaths via each tool's own BSP export path — sbt's via the `sbt-bloop`/built-in BSP server, Mill's via its own embedded BSP server — which may compute classpaths *independently* of the same task the compiler-facing classpath override targets. If the substitution isn't visible on the BSP-reported classpath too, this creates a "correct build, wrong IDE experience" split-brain (compiles fine, but Metals still shows Java-interop-shaped types). Needs its own targeted verification per tool before being promised as a v1.3 differentiator — flag for phase-specific research, don't assume solved by the classpath-override work alone. |
| A uniform `kettle doctor`/verify subcommand across tools (surfacing cache staleness, version skew, refused constructs identically regardless of build tool) | Reduces "which tool am I even in" cognitive overhead for teams running mixed sbt/Mill/Gradle repos | LOW-MEDIUM | Reuses existing v1.2 `kettle-consumer` CLI diagnostics; thin per-tool wrapper only. |
| scala-cli helper: `kettle derive-for-scala-cli <coordinate>` prints the exact `//> using dep coord,url=file:///.../derived.jar` line to paste in | Gives scala-cli users *something* concrete today, respecting scala-cli's real (narrow) extension surface — confirmed `//> using dep` supports a `url=` override attribute pointing at an arbitrary jar | LOW | Explicitly NOT automatic — a one-time, manual, must-re-run-on-version-bump helper. Do not oversell this as parity; it is a scoped-down differentiator, not a table-stakes substitute. |

### Anti-Features (Commonly Requested, Often Problematic)

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|------------------|-------------|
| Reimplementing/wrapping each tool's own dependency-resolution engine (Coursier version/conflict resolution, transitive-dep graph logic) | Feels like it would give more control over what gets substituted | Massive surface area, duplicate-of-upstream maintenance burden, and directly violates the "thin adapter over unchanged `kettle-consumer`" architecture that made v1.2 tractable | Only ever post-process *already-resolved* files (`Attributed[File]`/`PathRef` outputs) — never touch resolution, version selection, or conflict logic. This mirrors Gradle's own artifact-transform model, which runs strictly after resolution too. |
| A custom scala-cli fork/patched binary, or reverse-engineering scala-cli's internal preprocessing pipeline to inject a resolver hook | scala-cli's using-directive pipeline description ("parsing, lexing, and preprocessing") sounds hookable | No public extension point for this exists today (confirmed: `//> using dep/plugin/repository/compilerPlugin` are the only dependency-adjacent directives; BSP/Bloop wiring is internal); scala-cli's own team already labels its one relevant escape hatch (`export`) as experimental/`--power`-gated, i.e., "not stable API, don't build on it" | Document the `scala-cli export --sbt\|--mill` redirect (official, intended for exactly this "outgrew scala-cli" scenario) instead of chasing an unsupported internal API. |
| One universal plugin artifact magically working across Gradle/sbt/Mill via reflection or shared-classloader tricks | Sounds like less code to maintain | Each tool's plugin API, task/config model, and classloading are structurally foreign to each other (Gradle's `TransformAction`, sbt's `AutoPlugin`+settings-key model, Mill's `Task`-graph traits) — a "universal" shim would be far more fragile than three small, idiomatic, tool-native adapters | Three separate, thin, tool-idiomatic plugin projects (`kettle-sbt-plugin`, `kettle-mill-plugin`, scala-cli documentation-only), all invoking the same unchanged `kettle-consumer` CLI/core. |
| Auto-mutating the user's `build.sbt`/`build.mill`/script to insert the config line for them (an "installer") | Feels more magical/turnkey | Gradle path never did this either (a real precedent already in this project); silently rewriting user build files is exactly the kind of surprise this project's own evidentiary/no-silent-behavior discipline (`PROJECT.md`'s "refuse more, ship less", "never silent") argues against | Document the one-line/one-trait addition; let the user paste it, same as Gradle. |
| Reimplementing Kotlin-fidelity coverage per build tool (treating this as "three more validation targets needing their own construct-by-construct fidelity work") | Sounds thorough | `kettle-metadata-frontend`/`kettle-mapper`/`kettle-tasty-emitter` are already tool-agnostic and validated against real Arrow in v1.2; re-validating fidelity per build tool would be pure duplication of already-Validated requirements | Each new build-tool plugin's own acceptance bar should be "does the SAME already-proven derived jar get correctly substituted and consumed," not "does Kotlin fidelity still hold" — that question is already closed. |

## Feature Dependencies

```
[kettle-consumer headless CLI, v1.2 DELIVER-03 contract]
    └──required-by──> [sbt: KettleConsumerPlugin AutoPlugin]
    └──required-by──> [Mill: KettleConsumerModule trait]
    └──required-by──> [scala-cli: kettle derive-for-scala-cli helper] (reduced-scope differentiator only)

[Existing (jar hash, Kettle version, Scala version) cache key, v1.2 DELIVER-02]
    └──required-by──> [sbt caching correctness]
    └──required-by──> [Mill caching correctness]
    └──enhances──> [Shared cross-tool cache location] (sbt+Mill differentiator)

[Automatic plain-Kotlin-jar detection, existing in kettle-metadata-frontend/kettle-consumer]
    └──required-by──> [sbt: no-allow-list automatic substitution]
    └──required-by──> [Mill: no-allow-list automatic substitution]
    └──enhances──> [--dry-run diagnostic mode] (reuses detection, skips the write step)

[sbt/Mill classpath-substitution override] ──must-also-reach──> [each tool's own BSP export path]
                                                                     └──blocks──> [Metals-visible derived symbols]
                                                                     (a real, unverified dependency — see differentiator note)

[scala-cli: no public post-resolution extension point] ──conflicts-with──> [automatic one-line scala-cli parity]
    └──resolved-via──> [documented `scala-cli export --sbt|--mill` redirect] (table stakes for scala-cli, v1.3)
```

### Dependency Notes

- **Every tool's plugin requires the existing `kettle-consumer` CLI contract:** none of the three adapters
  should touch `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`; any CLI-contract additions (dry-run
  flag, shared-cache-dir flag) are small, additive, and backward-compatible with the Gradle plugin's existing
  invocation.
- **sbt/Mill classpath override must also reach BSP:** if this dependency isn't satisfied, the Metals
  differentiator silently fails even though compilation itself is correct — a split-brain risk worth its own
  verification spike before being promised in a roadmap phase, not assumed to fall out for free from the
  compile-classpath override alone.
- **scala-cli's gap is resolved via redirect, not engineering:** the `export --sbt|--mill` path conflicts
  with (i.e., makes moot) any attempt at true scala-cli-native automatic substitution — pursuing both would
  be redundant; the redirect is the honest v1.3 answer given today's public scala-cli extension surface.

## MVP Definition

### Launch With (v1.3 core)

- [ ] sbt plugin (`sbt-kettle-consumer` or similar), one-line `addSbtPlugin` activation, automatic detection,
      correct multi-configuration-scope substitution (Compile/Runtime at minimum), reused cache key — parity
      with the Gradle bar
- [ ] Mill plugin (`mill-kettle-consumer` contrib-style module), trait mixin + header import, same automatic
      detection and cache-key reuse
- [ ] Documented scala-cli redirect (`export --sbt`/`--mill` + apply the real plugin) — the honest, low-cost
      answer for scala-cli users given today's extension-surface reality

### Add After Validation (v1.3.x)

- [ ] `--dry-run`/diagnostic mode across sbt and Mill — trigger: once basic substitution ships and real users
      hit "why did this jar get swapped" confusion
- [ ] Shared sbt+Mill cache location — trigger: once both plugins independently work and cache-location
      duplication is observed as wasteful in practice (e.g. CI cache-restore time)
- [ ] scala-cli helper CLI (`kettle derive-for-scala-cli`) — trigger: if scala-cli users specifically ask for
      *something* beyond the export redirect

### Future Consideration (v2+)

- [ ] Metals/BSP-visible derived-symbol verification and any needed per-tool BSP-path fix — deferred until a
      dedicated spike measures whether the gap is real per tool (do not assume; do not promise until measured)
- [ ] True scala-cli-native automatic substitution — deferred indefinitely, blocked on scala-cli itself
      exposing a public post-resolution extension point; revisit only if/when upstream scala-cli adds one
- [ ] Mill same-repo Kotlin-module-depends-on-by-Scala-module (intra-build, compiler-plugin-path-adjacent,
      leveraging Mill's native `kotlinlib` + cross-language `moduleDeps`) — a genuinely different scenario
      (library author controls the Kotlin build) from this milestone's consumer-side scope; interesting but
      out of v1.3's own framing, flag only

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|----------------------|----------|
| sbt plugin, automatic substitution, Gradle-parity caching | HIGH | MEDIUM | P1 |
| Mill plugin, automatic substitution, Gradle-parity caching | HIGH | LOW-MEDIUM | P1 |
| scala-cli documented export redirect | MEDIUM | LOW (docs only) | P1 |
| `--dry-run` diagnostic mode (sbt/Mill) | MEDIUM-HIGH | LOW-MEDIUM | P2 |
| Shared sbt+Mill cache location | MEDIUM | LOW-MEDIUM | P2 |
| scala-cli manual-helper CLI | LOW-MEDIUM | LOW | P3 |
| Metals/BSP-visible derived symbols | HIGH (if achievable) | MEDIUM-HIGH, unverified | P3 (pending spike) |
| Mill intra-build cross-language module deps | LOW (out of framing) | UNKNOWN | P3/defer |

**Priority key:**
- P1: Must have for launch
- P2: Should have, add when possible
- P3: Nice to have, future consideration / pending its own verification spike

## Community Demand Grounding (per tool, honest reporting)

This is the one area where I found genuinely thin, mostly-negative-signal evidence — reported honestly
rather than padded.

- **No tracker (sbt, Mill, or scala-cli) shows anyone asking for "native Kotlin TASTY consumption" by name.**
  This is expected, not alarming: the concept (a Kotlin dependency typechecking as if it were Scala 3 source,
  via generated TASTY, with zero library-author cooperation) doesn't exist anywhere else, so nobody has a
  vocabulary to ask for it yet. Absence of a feature request is not evidence of absence of latent demand —
  but it is also not evidence *for* demand. LOW confidence either way; this is a genuine gap, not a finding.
- **Generic Kotlin↔Scala interop pain is real and documented**, but is currently expressed as *Java-interop*
  friction, not build-tool-specific asks: a real dotc/Scala 3 issue
  ([lampepfl/dotty#12086](https://github.com/lampepfl/dotty/issues/12086)) reports Scala 3 misreporting types
  for inner classes appearing in Kotlin method signatures when consumed via plain Java interop — direct
  evidence that Scala-3-consumes-Kotlin-via-Java-interop is a real, currently-broken experience today, which
  is exactly the gap Kettle's whole premise targets. This is tool-agnostic evidence (affects any build tool
  compiling against a Kotlin jar), not sbt/Mill/scala-cli-specific. MEDIUM confidence (a real, filed compiler
  bug, not speculation).
- **A skeptical counter-signal exists and should be weighed honestly**: a 2025 community post ("Interop
  Summit — Why do we only import Java libraries?", Lunatech blog) argues the *opposite* case — that
  practically no Scala developer can name a Kotlin-only library they'd actually want to consume, and that
  Java remains "the common denominator" for good practical reasons (nullability handling, concurrency-model
  mismatches, metadata/name-mangling overhead). It doesn't mention sbt/Mill/scala-cli specifically, and its
  case study is about Gradle/Groovy interop friction, not TASTY generation — but it's a real, recent,
  on-topic voice arguing the addressable audience for "depend on a Kotlin library, not just a Java one" may
  be narrower than the roadmap should assume. Treat as a genuine open question for requirements/roadmap
  scoping discussion, not something this research can resolve — Kettle's own v1.0-v1.2 answer to this so far
  has been "Arrow is real, widely-used, and genuinely Kotlin-idiomatic" (data classes, sealed hierarchies,
  extension functions) as the counter-example; whether that same "worth it" case holds for a long tail of
  smaller Kotlin libraries per build-tool community is unverified.
- **Mill's own positioning is a mild positive signal, narrowly**: Mill markets itself explicitly as a build
  tool "for Java, Scala, AND Kotlin" and ships a first-class `kotlinlib` module set — meaning Mill's existing
  user base is more likely than sbt's or scala-cli's to already be a polyglot Kotlin+Scala shop. This is a
  weak, indirect signal (about the user population, not a specific feature request) and should be read as
  such — MEDIUM-LOW confidence.
- **sbt and scala-cli communities show no Kotlin-specific interop discussion found** in this pass beyond the
  generic TASTY-version-skew issues already tracked for other reasons (scala-cli #232, #325 — both about
  TASTY *version* compatibility within Scala itself, unrelated to Kotlin). Treat sbt/scala-cli demand as
  unproven either way, not disproven.

## Sources

- [sbt Reference Manual — Classpaths, sources, and resources](https://www.scala-sbt.org/1.x/docs/Classpaths.html) — `Attributed[File]`/`ModuleID` metadata on `dependencyClasspath` entries (HIGH confidence, official docs)
- [sbt Reference Manual — Artifacts](https://www.scala-sbt.org/1.x/docs/Artifacts.html)
- Context7 `/com-lihaoyi/mill` — `resolvedMvnDeps`/`resolvedIvyDeps`, `compileClasspath` task-override idiom, real contrib-module precedent (`ScalaPBModule`) (HIGH confidence, official docs via Context7)
- [Mill Kotlin support (`mill-kotlin`, lefou)](https://github.com/lefou/mill-kotlin) and Mill's own `kotlinlib` docs — Mill's polyglot Kotlin+Scala positioning (HIGH confidence for capability, LOW confidence as a demand signal)
- Context7 `/virtuslab/scala-cli` — `//> using dep/plugin/repository` directive surface; confirms no post-resolution extension point exists in the documented directive set (HIGH confidence, official docs via Context7)
- [Scala CLI — Export command docs](https://scala-cli.virtuslab.org/docs/commands/export/) and [SBT and Mill guide](https://scala-cli.virtuslab.org/docs/guides/power/sbt-mill/) — `export --sbt|--mill` as the officially documented escape hatch (HIGH confidence, official docs)
- [scala/scala3#12086 — Kotlin interop wrong-type reporting for inner classes](https://github.com/lampepfl/dotty/issues/12086) (MEDIUM confidence — real filed issue, tool-agnostic)
- [havrikov/kotlin-scala-interop-issue](https://github.com/havrikov/kotlin-scala-interop-issue) — a real Kotlin-compiler-side interop replication package (MEDIUM confidence, single-source)
- [leviysoft/scala-kotlin-compat](https://github.com/leviysoft/scala-kotlin-compat) — an existing manual Scala↔Kotlin stdlib bridge library, evidence some teams already pay an interop tax today (LOW-MEDIUM confidence)
- [Lunatech — "Interop Summit: Why do we only import Java libraries?" (2025-02-14)](https://blog.lunatech.com/posts/2025-02-14-interop-summit) — skeptical counter-signal on addressable demand (LOW-MEDIUM confidence, single opinionated source, but recent and on-topic)
- `.planning/PROJECT.md` — existing v1.2 architecture, `kettle-consumer` CLI contract, cache-key precedent, "refuse more, ship less" / no-silent-behavior discipline

---
*Feature research for: Kettle v1.3 (build-tool delivery beyond Gradle — sbt, Mill, scala-cli)*
*Researched: 2026-09-06*
