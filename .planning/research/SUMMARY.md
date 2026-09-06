# Project Research Summary

**Project:** Kettle v1.3 — build-tool delivery beyond Gradle (sbt, Mill, scala-cli)
**Domain:** Build-tool plugin/integration layer for a headless, already-shipped dependency-jar-transform CLI (`kettle-consumer`)
**Researched:** 2026-09-06
**Confidence:** MEDIUM-HIGH

## Executive Summary

Kettle v1.3 is not a new product — it is three (or two-plus-one-deferred) thin delivery adapters in front of an already-shipped, unchanged headless engine (`kettle-consumer`'s `ConsumerMain <plainJar> <outJar> [classpathRoot...]` CLI contract). The core question this research answers is: does each of sbt, Mill, and scala-cli expose an extension point analogous to the Gradle `@CacheableTransform` mechanism v1.2 already validated, and if so, what does using it correctly (and safely) look like? The answer is a clean three-way split: **sbt and Mill both expose a genuine, well-precedented override point** (overriding the classpath-producing task/target that sits between dependency resolution and the compiler — `Compile`/`Runtime` scoped `dependencyClasspath`/`externalDependencyClasspath` in sbt, `compileClasspath`/`runClasspath` targets in Mill), while **scala-cli has no extension point of any kind** — confirmed by an exhaustive read of its directive reference and its own stated "no plugins, no tasks" design philosophy.

The recommended approach is: build sbt first (largest existing Scala-native user base, "apply once" `AutoPlugin` ergonomics closest to Gradle's bar), Mill second (architecturally cleanest — its `PathRef` content-hashing gives near-automatic, Gradle-like caching — but smaller ecosystem for real-world validation), and treat scala-cli as either explicitly deferred or scoped down to a documented `scala-cli export --sbt|--mill` redirect plus, at most, a manual coordinate-substitution helper — not a fourth "artifact transform" analogue, because none exists there. Before writing the first new adapter, extract the Gradle-plugin-local classifier (`carriesKotlinMetadata`/`isKotlinRuntimeJar`) and cache-key logic into a new shared, tool-agnostic module (`kettle-consumer-support`) so three codebases don't independently drift on the same denylist.

The key risks cluster around isolation and caching, not fidelity (Kotlin-fidelity coverage is already closed/proven and explicitly out of scope for re-validation here). sbt's plugin classpath shares a classloader lineage with the host build and other plugins (no Gradle-style `detachedConfiguration` isolation), so `kettle-consumer`'s own transitive deps (ASM, `kotlin-metadata-jvm`, `tasty-core`) must never sit directly on the plugin's own dependencies — they must be resolved into an isolated sub-project/worker and invoked via a genuine forked subprocess, never in-process (sbt's `run`-task sandbox trick is a documented trap: `sys.exit` inside `ConsumerMain` would kill the whole sbt session). Separately, none of the three tools give Kettle a free, Gradle-equivalent content-hash-addressed derived-artifact cache (sbt: none natively; Mill: yes but only at whole-task granularity unless decomposed; scala-cli: none at all) — this milestone must design and own a single shared on-disk cache format (`(jarContentHash, kettleVersion, scalaVersion) → path`) rather than assume each tool's own dependency-resolution cache (Coursier's download cache) covers this need, which it explicitly does not.

## Key Findings

### Recommended Stack

Target sbt 1.13.0 as the primary sbt line (largest install base; sbt 2.0.8 is only ~2 months GA as of this research and is a secondary/stretch target sharing logic via `sbt2-compat`) and Mill 1.1.8 as a co-first or immediately-following target. scala-cli 1.16.0 is recommended as an explicit non-goal for automatic in-process integration in v1.3 — only a documented export-redirect or, as a stretch, a thin external wrapper binary. `kettle-consumer` itself (this repo's existing `0.1.0-SNAPSHOT`) is unchanged; every recommendation treats its CLI contract as fixed.

**Core technologies:**
- sbt 1.13.0 (`AutoPlugin` + `projectSettings` overriding `Compile`/`Runtime` scoped `dependencyClasspath`) — decade-old, well-documented idiom; largest current install base
- Mill 1.1.8 (`JavaModule`/`ScalaModule` mixin trait overriding `compileClasspath`/`runClasspath` targets) — simplest mental model of the three, automatic content-hash task caching by construction
- scala-cli 1.16.0 — deferred/non-goal for true in-process integration; no extension point exists at all
- A new hand-rolled, cross-tool on-disk cache inside `kettle-consumer`/`ConsumerMain` — the single biggest new recommendation this research surfaces, since Gradle's free transform-cache correctness has no equivalent guarantee on sbt 1.x, Mill (coarse-grained by default), or scala-cli (none)

### Expected Features

**Must have (table stakes) — Gradle-UX parity bar:**
- sbt: one-line `addSbtPlugin` activation (`trigger = allRequirements`), zero required settings, automatic plain-Kotlin-jar detection (no allow-list), correct multi-scope (Compile/Runtime, and cross-module `exportedProducts` in multi-project builds) substitution
- Mill: trait mixin + one header-import line, same automatic detection, content-hash-named derived jars (never rely on Mill's default mtime-based `PathRef` quick-hash)
- Reused, unchanged `(jar hash, Kettle version, Scala version)` cache key across all tools — re-deriving a new key scheme per tool would be a real regression
- scala-cli: SOME documented path (the `export --sbt|--mill` redirect), even though not automatic — silence is not acceptable given the milestone's own "add one config" framing

**Should have (differentiators):**
- `--dry-run`/diagnostic mode across tools, listing which deps would be substituted and why
- Shared sbt+Mill on-disk cache location (not per-tool-siloed) to avoid redundant regeneration in mixed-tool/CI environments
- A uniform `kettle doctor` verify subcommand
- scala-cli manual helper printing a `using dep ...,url=file:///...` line

**Defer (v2+ / pending spike, do not promise yet):**
- Metals/BSP-visible derived symbols (navigate-to-definition into synthetic members) — real, unverified risk that classpath overrides may not propagate to each tool's independently-computed BSP export path; needs its own targeted spike before being promised
- True scala-cli-native automatic substitution — blocked indefinitely on upstream scala-cli adding a post-resolution extension point
- Mill intra-build Kotlin-module-depended-on-by-Scala-module scenario — a materially different (library-author-controlled) scenario, out of this milestone's consumer-side framing

### Architecture Approach

Every new delivery layer is a consumer of the existing, frozen `kettle-consumer` CLI contract, invoked strictly out-of-process (mirroring Gradle's `ExecOperations.javaexec`) — never touching `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-consumer`'s own `src/main`. Two pieces of logic currently living inside `kettle-gradle-plugin` (jar classification, tool-classpath resolution) must be re-decided per tool and are the single biggest new architectural decision: extract them into a new shared module before building the second delivery layer.

**Major components:**
1. `kettle-consumer-support` (new, shared, tool-agnostic) — `KotlinJarClassifier` (hoisted `carriesKotlinMetadata`/`isKotlinRuntimeJar`) and `DerivedJarCacheKey` (content-hash + version → path naming), extracted from `kettle-gradle-plugin` before the first new adapter is written
2. `kettle-sbt-plugin` (new) — `AutoPlugin` overriding `Compile`/`Runtime` `externalDependencyClasspath`, isolated tool classpath via a synthetic `extraProjects` sub-project, genuine forked-subprocess invocation, hand-rolled on-disk cache (sbt has no native content-hash cache on the 1.x line)
3. `kettle-mill-plugin` (new) — `JavaModule`/`ScalaModule` mixin trait overriding `compileClasspath`/`runClasspath`, tool classpath via `CoursierModule`/`defaultResolver`, subprocess via `os.proc`, preferring Mill's own Target-caching (with `PathRef`-wrapped output, required for remote-cache portability) over a hand-rolled cache
4. `kettle-scalacli-plugin`/launcher (new, if pursued) — not a "plugin" in the sbt/Mill sense; a wrapper/launcher control flow (Pattern 3) that pre-resolves declared coordinates, derives via `ConsumerMain`, and either substitutes `--jar` args or populates a GAV-identical local shadow Maven repository prepended via `--repository` (the more elegant, potentially cross-tool-generalizable option, flagged as an open feasibility question)

### Critical Pitfalls

1. **sbt plugins split across two incompatible Scala majors (2.12 for sbt 1.x, 3.8.4 for sbt 2.x)** — a single plugin artifact cannot serve both; this must be a locked, explicit up-front scoping decision (which major(s), one or two plugin modules) before any implementation phase, not discovered mid-phase.
2. **Sharing a classloader with the host build leaks Kettle's own tool dependencies** — sbt's global-plugins classloader is parent-first over project-local plugins, and Mill's worker isolation still lives inside one long-lived daemon; never place ASM/`kotlin-metadata-jvm`/`tasty-core` directly on the plugin's own `libraryDependencies`/`mvnDeps` — resolve them into an isolated sub-project/worker and invoke via a genuine forked subprocess.
3. **Substituting via a custom coursier `Repository` fights coursier's own checksum verification and eager POM/coordinate caching** — do the substitution AFTER resolution completes (post-process the resolved classpath/report), exactly as Gradle's artifact-transform layer already does, never by hooking the resolver itself.
4. **scala-cli has no plugin/extension mechanism at all** — an architectural finding, not an implementation gap; must be resolved as its own locked scoping/spike decision before phase planning, budgeted as a much smaller (wrapper-script or documented-redirect) deliverable, not a peer-sized fourth "transform" phase.
5. **In-process invocation via sbt's `run`-task classloader-sandbox trick is not process isolation** — `sys.exit` inside `ConsumerMain` would kill the entire sbt session; always fork a genuine subprocess, mirroring the Gradle `ExecOperations` precedent exactly.

## Implications for Roadmap

Based on research, suggested phase structure:

### Phase 1: Shared classifier/cache-key extraction (`kettle-consumer-support`)
**Rationale:** The classifier (`carriesKotlinMetadata`/`isKotlinRuntimeJar`) and cache-key logic are already build-tool-agnostic in shape; extracting them once, before the second delivery layer is written, avoids copy-pasting a denylist that has already grown once (24-03) into three separate codebases.
**Delivers:** A new, tool-agnostic module; a small, low-risk refactor of `kettle-gradle-plugin` to call into it (allowed under this milestone's frozen-file constraint, since only `kettle-consumer`'s own `src/main` and upstream modules are off-limits).
**Addresses:** Foundational reuse required by every subsequent phase's table-stakes features (FEATURES.md).
**Avoids:** Pitfall of three independently-drifting copies of the runtime-jar denylist.

### Phase 2: Foundation spikes — scope-lock decisions and cache design
**Rationale:** Several critical unknowns must be resolved BEFORE implementation commits, mirroring v1.2's own Phase 19 foundation-blocker discipline: (a) which sbt major(s) are in scope, (b) whether the "GAV-identical shadow Maven repository" idea can be a single shared substitution mechanism across all three tools, (c) how to isolate `kettle-consumer`'s own tool classpath from each host build's classloader.
**Delivers:** Locked scoping decisions (sbt major(s), scala-cli treatment) and a validated shared on-disk cache format (`(jarContentHash, kettleVersion, scalaVersion) → path`) design doc.
**Avoids:** Pitfall 1 (sbt major split discovered mid-phase), Pitfall 4 (scala-cli scope surprise), and the Open Questions flagged in ARCHITECTURE.md.

### Phase 3: sbt delivery mechanism
**Rationale:** Largest existing Scala-native user base; `AutoPlugin` + `allRequirements` auto-trigger is the closest ergonomic match to Gradle's "apply once" bar of the three remaining tools; a real-world sbt-built consumer is more readily available for validation than a from-scratch Mill/scala-cli project.
**Delivers:** `kettle-sbt-plugin` overriding `Compile`/`Runtime` `externalDependencyClasspath`, isolated via `extraProjects`, subprocess-invoked, with a negative-control test proving both scopes are genuinely wired (mirroring `ConsumerTransformSubstitutionControlTest`'s Gradle precedent) and a hostile-global-plugin classloader-leak test.
**Uses:** sbt 1.13.0, `scala.sys.process.Process`, hidden `Configuration` for tool-classpath resolution, hand-rolled `Tracked.inputChanged`/`FileInfo.hash` (or a Kettle-owned on-disk cache) since sbt 1.x has no native content-hash cache.
**Avoids:** Pitfall 2 (classloader leak), Pitfall 9 (`run`-task sandbox trap), Pitfall 5 (Zinc staleness on in-place jar overwrite — content-hash-name every derived jar).

### Phase 4: Mill delivery mechanism
**Rationale:** Architecturally the cleanest of the three (Target-hash caching closest to Gradle's own model) but a smaller ecosystem for real-world validation targets — sequencing second lets it reuse the now-proven shared classifier/cache module and any lessons from the sbt phase.
**Delivers:** `kettle-mill-plugin` mixin trait overriding `compileClasspath`/`runClasspath`, subprocess-invoked via `os.proc`, derivation task returning a `PathRef` (required for remote-cache portability), own module source kept small/isolated to avoid Mill's conservative code-change invalidation cascading unrelated `build.mill` edits into unnecessary re-derivation.
**Implements:** Pattern 2 (task/target-level classpath override) from ARCHITECTURE.md; prefers Mill's own Target-caching, falling back to the shared on-disk cache only if cross-invocation/CI persistence proves insufficient.

### Phase 5: scala-cli — documented redirect (and, only if separately justified, a wrapper/launcher)
**Rationale:** Not a "plugin" in the sbt/Mill sense at all; requires an architecturally novel wrapper/launcher control-flow shape with no precedent in this project (every prior delivery mechanism has been a hook INTO a tool, never a wrapper AROUND one). Sequencing last lets the two hook-based tools be shipped and battle-tested first.
**Delivers:** At minimum, documentation of the `scala-cli export --sbt|--mill` redirect as the honest v1.3 answer. If pursued further as its own explicitly-scoped, separately-estimated deliverable: a `kettle-scala-cli` launcher (Pattern 3) using the shadow-repository substitution mechanism, with its own on-disk cache (mandatory here — scala-cli has zero persistent cross-invocation cache of any kind).
**Avoids:** Pitfall 3 (coursier checksum/caching hazards if a custom-repository route is chosen) and Pitfall 4 (treating scala-cli as a peer-sized fourth "transform" phase when no such primitive exists).

### Phase Ordering Rationale

- Shared-extraction-first avoids the exact kind of copy-paste drift this project has already experienced once (the runtime-jar denylist growing in 24-03).
- Foundation spikes are sequenced before any tool-specific implementation because several unknowns (sbt major split, shared shadow-repo feasibility, tool-classpath isolation) are cross-cutting and could reorder or invalidate later phases if discovered late — mirrors v1.2's own Phase 19 precedent.
- sbt-then-Mill-then-scala-cli ordering is architecture-shape-driven (ergonomic parity achievable vs. requiring a novel control-flow inversion) and validation-target-driven (existing real-world sbt/Mill consumers vs. none), not a final feasibility verdict — STACK.md explicitly flags this order should be re-validated if a blocking sbt-specific issue surfaces.
- Every phase's own test suite must exercise both a cold and a pre-warmed Coursier cache (Pitfall 8) and, for sbt/Mill, a "hostile neighboring plugin/dependency" scenario (Pitfall 2/10) — these are cross-cutting test-discipline requirements, not phase-specific work, and should be written into each phase's acceptance criteria rather than treated as a one-off.

### Research Flags

Phases likely needing deeper research during planning:
- **Phase 2 (foundation spikes):** Genuinely unmeasured — no sbt/Mill/scala-cli project exists in this repo yet; every mechanism claim here is documentation-grounded, not live-build-verified. Needs a real measurement spike mirroring Phase 19/23's `GradleRunner`-style probes before implementation is scoped.
- **Phase 3 (sbt):** sbt plugin's own tool-classpath isolation (`extraProjects` pattern) and the sbt 1.x-vs-2.x classpath-type fork are both flagged MEDIUM confidence, not independently measured.
- **Phase 5 (scala-cli):** The shadow-repository substitution idea is a promising but entirely unspiked architectural simplification with its own chicken-and-egg cold-cache problem — needs its own feasibility spike before being assumed viable.

Phases with standard patterns (skip research-phase):
- **Phase 1 (shared extraction):** Mechanical refactor of already-understood, already-shipped logic; no new research needed.
- **Phase 4 (Mill):** Mill's Target-override idiom and `PathRef`/caching contract are HIGH-confidence, directly-sourced from official docs and real contrib-module precedent (`ScalaPBModule`, `mill-osgi`) — implementation-ready patterns exist.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | MEDIUM-HIGH | sbt/Mill mechanisms grounded in Context7-fetched official docs and direct source reads (`JavaModule.scala`, sbt Book-of-sbt); scala-cli's negative finding (no extension point) is closer to HIGH, resting on an exhaustive directive-reference read. Nothing measured with a real build in this pass — a documentation-grounded survey, not a measured spike. |
| Features | MEDIUM | sbt/Mill extension-point mechanisms HIGH confidence (official docs); exact task names/wiring MEDIUM (no existing plugin does literally this yet). scala-cli's lack of a usable extension point is HIGH confidence. Community demand signals are explicitly LOW confidence — the concept is novel enough that no tracker shows anyone asking for it by name. |
| Architecture | MEDIUM-HIGH | Existing Gradle mechanism read directly from this repo (HIGH). sbt/Mill/scala-cli integration-point claims are WebSearch-verified against official docs but not measured with a live build in this repo (MEDIUM per-tool). |
| Pitfalls | MEDIUM-HIGH | Pitfalls 1 (sbt Scala-major split) and 4 (scala-cli's no-plugin design) are HIGH confidence, sourced from official/current 2026 announcements and the tool's own stated philosophy. Pitfalls 2-3 (classloader leaks, coursier checksum fights) are MEDIUM — real, multiply-documented, but not independently re-measured with a live build in this pass. |

**Overall confidence:** MEDIUM-HIGH

### Gaps to Address

- **No live sbt/Mill/scala-cli project exists in this repo yet** — every mechanism claim across all four research files is documentation-grounded, not measured. The single most important gap: budget a real measurement spike (mirroring Phase 19/23's role for the consumer-side path) before committing full implementation effort to any tool, especially the sbt 1.x-vs-2.x classpath-type fork and Mill's per-artifact cache granularity.
- **sbt plugin's own tool-classpath isolation is unmeasured** — sbt plugins run on the build's own classpath with no Gradle-style `detachedConfiguration` equivalent; whether `extraProjects` cleanly keeps `tasty-core`/ASM off the plugin's own resolved classpath needs a concrete spike, not an assumption.
- **Whether the "GAV-identical shadow Maven repository" idea generalizes as a single shared substitution mechanism across all three tools** — an open, unspiked architectural question that could materially change the phase structure above (potentially replacing three separate task/target-override implementations with one shared mechanism) if it proves feasible.
- **Metals/BSP-visible derived-symbol behavior is unverified per tool** — a real "correct build, wrong IDE experience" split-brain risk (classpath overrides may not propagate to each tool's independently-computed BSP export path); explicitly deferred pending its own targeted spike, not promised as a v1.3 differentiator.
- **Community demand for build-tool-specific Kotlin-jar consumption is genuinely thin, and one recent counter-signal (Lunatech "Interop Summit" post) argues the addressable audience may be narrower than assumed** — a real open question for requirements/roadmap scoping discussion, not resolved by this research pass; Kettle's existing v1.0-v1.2 answer (Arrow as a real, widely-used, idiomatic Kotlin library) is the strongest counter-example so far.
- **sbt's global-plugins-directory classloader leak and Mill's daemon-shared worker isolation** are both documented but not independently re-verified against current (2026) sbt 2.x/Mill 1.1.8 internals in this pass — flagged for validation at first implementation.

## Sources

### Primary (HIGH confidence)
- Context7 `/sbt/sbt` — `AutoPlugin`/`projectSettings`, `externalDependencyClasspath`/`fileConverter` usage (direct source read)
- Context7 `/com-lihaoyi/mill` — Task caching model, `unmanagedClasspath` override example, Remote Caching
- Context7 `/virtuslab/scala-cli` — full directive surface confirming no post-resolution extension point exists
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt`, `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt`, `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt` (read directly from this repo)
- `.planning/milestones/v1.2-phases/23-gradle-artifact-transform-delivery-caching/23-RESEARCH.md`, `23-GATE-EVIDENCE.md`, `.planning/PROJECT.md` — the shipped Gradle precedent every finding is measured against
- https://raw.githubusercontent.com/com-lihaoyi/mill/main/libs/javalib/src/mill/javalib/JavaModule.scala — exact `compileClasspath`/`runClasspath`/`resolvedMvnDeps` signatures
- https://www.scala-lang.org/blog/2026/06/29/sbt2.html, https://eed3si9n.com/sbt-2.0.0 — sbt 2.0 GA announcement, Scala-3.8.4 build-definition requirement
- https://eed3si9n.com/sbt-plugin-classpath-isolation/ — `extraProjects` isolation pattern, `run`-task sandbox `sys.exit` caveat
- https://mill-build.org/mill/depth/caching.html, .../extending/running-jvm-code.html, .../fundamentals/out-dir.html — Task.Worker isolation, PathRef-only remote-cache portability
- https://scala-cli.virtuslab.org/docs/reference/scala-command/directives/, .../commands/export/ — exhaustive directive read; export --sbt|--mill escape hatch

### Secondary (MEDIUM confidence)
- https://www.scala-lang.org/blog/2026/03/02/sbt2-compat.html, https://www.scala-sbt.org/2.x/docs/en/changes/sbt-2.0-change-summary.html — `HashedVirtualFileRef` classpath type, sbt2-compat bridging
- https://www.scala-sbt.org/1.x/docs/Caching.html, .../Howto-Track-File-Inputs-and-Outputs.html — `Tracked.inputChanged`/`FileInfo.hash`, `sbt-scalafmt` precedent
- https://github.com/sbt/sbt/issues/4000, #1347 — plugin classloader-sharing behavior
- https://github.com/coursier/coursier/issues/1692, #319, #2377; https://get-coursier.io/docs/cache — checksum verification and eager POM/coordinate caching
- https://github.com/lefou/mill-osgi, https://github.com/coursier/sbt-shading, https://github.com/sbt/sbt-assembly — real precedents for overridden-task jar transformation, not fully identical in lifecycle position
- [lampepfl/dotty#12086](https://github.com/lampepfl/dotty/issues/12086) — real filed Scala-3-misreports-Kotlin-inner-class-types issue, tool-agnostic evidence for the interop gap Kettle targets

### Tertiary (LOW confidence)
- [Lunatech — "Interop Summit: Why do we only import Java libraries?" (2025-02-14)](https://blog.lunatech.com/posts/2025-02-14-interop-summit) — skeptical counter-signal on addressable demand for Kotlin-library consumption; single opinionated source, needs weighing during requirements scoping
- Community demand grounding overall (FEATURES.md) — no tracker evidence either way for this specific capability; explicitly flagged as a genuine gap, not a resolved finding

---
*Research completed: 2026-09-06*
*Ready for roadmap: yes*
