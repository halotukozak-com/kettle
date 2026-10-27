# Phase 23: Gradle Artifact-Transform Delivery + Caching - Context

**Gathered:** 2026-09-05
**Status:** Ready for planning

> Decisions below were made autonomously (standing autonomy grant + Auto Mode). Like every v1.2
> phase so far, this is build-tool engineering with no user-facing vision question. The delivery
> *mechanism* (artifact transform, not scalac plugin) was already resolved by measurement in
> `19-SPIKE-VERDICT.md` §1 and §3 — this phase implements it.

<domain>
## Phase Boundary

After Phases 19-22 proved the `kettle-consumer` pipeline headless and correct on real plain jars,
this phase delivers it to a real Scala 3 Gradle build with zero manual steps, and makes it cached
and incremental-safe. Three requirements:

1. **DELIVER-01** — a Scala 3 Gradle consumer applies one plugin + declares normal Kotlin
   dependencies; `scalac` then typechecks and the program executes against consumer-generated
   TASTY on both matrix legs, with NO manual invocation — via a **Gradle artifact transform**
   (out-of-process `kettle-consumer` call, `tasty-core` kept off the buildscript classpath), never
   a scalac compiler plugin.
2. **DELIVER-02** — the derived jar for a given `(dependency jar content hash, Kettle version,
   Scala 3 version)` is generated once and cached; a second consecutive build is a no-op, an
   unchanged dependency does not regenerate, a version bump invalidates exactly the right targets
   under Zinc incremental compilation.
3. **DELIVER-03** — the consumer pipeline stays **headless** (`ConsumerMain.main()` +
   `ConsumerJarOracle`, already shipped in Phase 21) — independent of the Gradle plugin, so a
   pipeline bug and a delivery bug stay in separate failure domains.

Plus ROADMAP success criterion 4 (not its own requirement ID but a must-hold): Gradle substitutes
the transform output for the original artifact on BOTH `compileClasspath` and `runtimeClasspath`;
with the original Kotlin jar also transitively present, the derived jar wins (substitution /
attribute-based transform, not prepend) — verified by the loaded class carrying the `TASTY`
attribute.

**Out of this phase:** Arrow / real-library validation + the remaining v1.1 fidelity surface
(Phase 24, CPARITY-06, CVALID-01/02); any sbt/Mill/scala-cli plugin (a later milestone —
`kettle-consumer` is already headless precisely so those stay cheap).
</domain>

<decisions>
## Implementation Decisions

### Delivery mechanism — Gradle artifact transform (locked by prior measurement)
- A `TransformAction<Parameters>` registered via `dependencies.registerTransform(...)`, keyed on a
  Kettle-owned attribute (e.g. an `artifactType`/custom-attribute pair: input `jar` /
  un-transformed → output `kettle-derived-jar`). The Scala compile classpath requests the
  transformed attribute; Gradle runs the transform lazily, once per input artifact, and caches the
  output in its own transform cache.
- **The transform's `@Input`/`@Nested` parameters carry the Kettle version and the Scala 3 version
  string.** Gradle's transform cache key is `(input artifact content hash + normalized parameter
  values)` — so DELIVER-02's `(jar content hash, Kettle version, Scala 3 version)` triple is
  satisfied by Gradle's own transform-output caching with zero hand-rolled cache. Do NOT invent a
  Maven coordinate + `resolutionStrategy.dependencySubstitution` scheme (that was the framing for a
  build tool without artifact transforms); artifact transforms are strictly better here and are
  what §1/§3 of the spike verdict already assume.
- **The transform action runs `kettle-consumer` OUT OF PROCESS** (`JavaExec`-style — Gradle
  transforms can't spawn `JavaExec` tasks directly, so use a `WorkerExecutor` with
  `processIsolation()` and an explicit classpath, or shell out via `ProcessBuilder`/`ExecOperations`
  to `ConsumerMain`). `tasty-core` / `scala3-*` and `kotlin-metadata-jvm` + ASM must NOT land on the
  consumer build's buildscript classpath — mirrors the existing `kettle-gradle-plugin`'s
  `TastyAttributionMain` out-of-process rule (`KettleGradlePlugin.registerAttributionTask` KDoc).
  The transform's tool classpath is a `detachedConfiguration` on
  `dev.kettle:kettle-consumer:<version>` (+ its runtime deps), resolved the same way
  `kettle-gradle-plugin` already resolves the emitter artifact.

### Plugin identity and module placement
- **New plugin ID: `dev.kettle.consumer`** (ROADMAP criterion 1's exact wording), distinct from the
  existing library-author `dev.kettle` plugin.
- **Default: a second plugin class in the existing `kettle-gradle-plugin` module**, not a new
  module — it shares the publishing wiring, the `kettleVersionResource` mechanism, the build-local
  test-repo publish setup, and the `GradleRunner`/`KettleSampleProject` test harness. The consumer
  plugin is a plain `Plugin<Project>` (NOT `KotlinCompilerPluginSupportPlugin`) and must not need
  `kotlin-gradle-plugin-api` on its path. If the planner finds the shared `build.gradle.kts` can't
  cleanly carry both without KGP leaking into the consumer plugin's runtime classpath, a new
  `kettle-consumer-gradle-plugin` module is the fallback — Claude's discretion at plan time, decide
  by what keeps the classpaths clean.

### Which dependencies get transformed
- **Transform every jar on the Scala compile/runtime classpath; no-op silently on any jar with no
  `@Metadata`.** The `DerivedJarAssembler` already handles a `@Metadata`-less / non-Kotlin jar
  gracefully (Phase 20/22 work). This keeps the consumer's config to literally "apply the plugin" —
  no per-dependency opt-in list. A jar Kettle can't process (obfuscated/shaded, per PITFALLS
  pitfall "this jar looks shaded") surfaces as a diagnostic, not a silent pass.
- The plugin wires the transform against the `scala` plugin's `compileClasspath` and
  `runtimeClasspath` (criterion 4 — both). Assume the standard Gradle `scala` plugin with a Scala
  3.x `scalaVersion` (Scala 3 has been supported by the built-in `scala` plugin since Gradle 7.3).
  If a project applies no `scala` plugin, the Kettle consumer plugin is inert (with a one-line
  info-level notice), not an error.

### Headless separation (DELIVER-03) — already done, this phase just proves it stays true
- `ConsumerMain.main()` + `ConsumerJarOracle` shipped in Phase 21. This phase adds NO coupling from
  `kettle-consumer` back to any Gradle type. A test asserts `kettle-consumer`'s
  `build.gradle.kts` / compiled classpath has no `org.gradle` dependency, mirroring
  `checkFrontendPurity`/`checkModelPurity`.

### Caching / incremental (DELIVER-02) — what the tests must show
- Second consecutive build: the transform is NOT re-executed (Gradle reports the transformed
  artifact from cache / `UP-TO-DATE`-equivalent for transforms).
- Touching an unrelated source file in the consumer: transform not re-run.
- Bumping the Kotlin dependency's version (new jar content hash): transform re-runs for that one
  artifact only; Zinc/the `scala` plugin's incremental compilation then recompiles exactly the
  Scala sources that referenced it, not the whole module.
- Bumping `-PscalaTestVersion` (the transform's Scala-version parameter): every derived jar
  regenerates (different TASTY-compat target), old cache entries untouched.
- These are behaviours to VERIFY with real `GradleRunner` builds asserting `TaskOutcome` /
  transform-execution logs — not new design.

### Rung-3 bar for this phase
- The acceptance test is a real `GradleRunner` build of a real Scala 3 project that
  `implementation(...)`s a real plain-kotlinc-built Kotlin jar, applies `dev.kettle.consumer`, and
  whose `compileScala` + a real JVM run of the compiled program succeed on BOTH matrix legs
  (3.3.8, 3.8.4), strictly sequential. The loaded class is asserted to carry the `TASTY` attribute
  (criterion 4). This is the published-jar analogue of the existing
  `ScalaConsumerDependencyTest` (which does the same for the library-author path).

### Genuine open questions for RESEARCH to resolve by measurement (not pre-decided)
1. **Can a Gradle artifact transform feed the `scala` plugin's `compileClasspath`?** The `scala`
   plugin resolves `compileClasspath` with a fixed set of attributes. Measure: does requesting a
   custom transformed attribute on that configuration work, or must the transform register on
   `artifactType` (`jar` → `jar`) so it applies transparently without the consumer configuration
   requesting anything? The `artifactType`-based approach (transform every `jar` artifact) is the
   likely answer — confirm against a real Gradle build.
2. **Transform action → out-of-process execution.** `TransformAction` has no `JavaExec`. Measure
   which works cleanly: `@Inject ExecOperations` + `javaexec {}` inside `transform()`, or a
   `WorkerExecutor` with `processIsolation()`. Pick the one that keeps `tasty-core` off the
   buildscript classpath AND gives a usable error when `ConsumerMain` exits non-zero.
3. **Does the built-in `scala` plugin on current Gradle actually drive Scala 3.3.8 / 3.8.4?**
   Confirm the two matrix legs both compile through `compileScala` with `scalaVersion` set, or
   determine the minimum Gradle version / extra config needed. If the built-in plugin can't, name
   the alternative (e.g. a thin manual `JavaExec` on `scala3-compiler_3` mirroring
   `ConsumerJarOracle`) — but the built-in plugin is strongly preferred for a real "just add the
   plugin" story.
4. **`runtimeClasspath` substitution (criterion 4's "both").** Confirm the same
   `artifactType`-based transform applies to `runtimeClasspath` automatically, or what extra
   registration it needs.
5. **Dependency-verification interaction** (PITFALLS pitfall 3): if the consumer build has
   `dependency-verification` enabled, does a transformed artifact need a verification entry?
   Measure or document the required consumer-side config.

### Carried-forward partials (restated so the planner doesn't re-derive them; neither blocks this phase)
- **EXTRACT-02's `PermittedSubclasses` partial** — captured but unconsumed. Not this phase's
  requirement.
- **`MetadataTypeMapper.classifierRef` nested-class-name (dot-vs-`$`) gap** — still unexercised.
  This phase's fixtures are delivery-mechanism fixtures (small Kotlin jars); if one references a
  nested classifier the gap could surface — keep fixtures to top-level shapes unless a test
  specifically needs otherwise.
- The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy (21-05) — known,
  non-blocking, available for cleanup, not required.

### Bookkeeping discipline (tracked past bug — every phase has hit it)
- Phase 23 requirement IDs: DELIVER-01, DELIVER-02, DELIVER-03. Non-closing plans carry
  `requirements: []`; only the designated closing plan ticks all three, only after all ROADMAP
  success criteria hold with evidence.
- Hand-verify `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` after every `gsd-tools` call (known
  corruption bug).
- Sequential plan execution (concurrent-Gradle-build hazard) — doubly important this phase since
  the tests THEMSELVES run nested `GradleRunner` builds.
- Both matrix legs for every rung-3 measurement.

### Claude's Discretion
- Plan decomposition (how many plans; how the transform registration, the out-of-process wiring,
  the caching/incremental verification, and the both-legs acceptance test are grouped).
- Whether the consumer plugin lives in `kettle-gradle-plugin` or a new module (decide by classpath
  cleanliness at plan time).
- Exact attribute names, transform parameter shapes, fixture Kotlin source.
- Whether to reuse `KettleSampleProject` or build a parallel consumer-project test helper.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The load-bearing measured specs
- `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` — §1 (Blocker A: derived
  jar is content + `.tasty` + runtime-backing classes, delivered by SUBSTITUTION never prepend; the
  "original jar first on classpath" and "bare `.tasty` on 3.8.4" negative controls), §3 (delivery
  is a build-tool pre-step / artifact transform, NOT a scalac plugin — with the measured
  justification).
- `.planning/research/PITFALLS.md` — Pitfall 3 (patching a jar you don't own: read-only caches,
  classpath ordering, signed jars, sealed jars, MRJARs, dependency-verification) and the
  decision-table rows on "deliver as `scalac -Xplugin`" (never) and "Gradle/sbt/Coursier caches"
  (copy bytes out, derived coordinate, substitution).

### Requirements + roadmap
- `.planning/REQUIREMENTS.md` — DELIVER-01, DELIVER-02, DELIVER-03 (full text + acceptance bar) and
  the traceability rows.
- `.planning/ROADMAP.md` §"Phase 23: Gradle Artifact-Transform Delivery + Caching" — goal + 4
  success criteria; the v1.2 cross-cutting rules block (incl. the now-two pre-blessed
  pickler-boundary exceptions).

### Kettle source this phase builds on or mirrors
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt` — the existing
  library-author plugin; `registerAttributionTask` is the exact pattern for out-of-process tool
  invocation with a `detachedConfiguration` tool classpath and `tasty-core` kept off the
  buildscript path. The consumer plugin mirrors that discipline.
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ScalaConsumerDependencyTest.kt` — the
  library-author-path analogue of this phase's acceptance test (real Gradle-built jar on a real
  scalac classpath); the consumer-path acceptance test is its sibling.
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleSampleProject.kt` +
  `KettleGradlePluginFunctionalTest.kt` — the `GradleRunner` harness to reuse.
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt` — the headless entry point
  the transform action invokes out of process (`ConsumerMain <plainJar> <outJar> [classpathRoot...]`).
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` — the assembler,
  including the Phase 22 signed-jar / MRJAR hygiene the transform now exercises end-to-end for real.
- `kettle-testkit` `ConsumerJarOracle` — the rung-3 execution harness (already Scala-matrix-wired).

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `KettleGradlePlugin.registerAttributionTask` — the out-of-process-tool-invocation pattern
  (`detachedConfiguration` tool classpath + `JavaExec` + `CommandLineArgumentProvider`), directly
  transferable to the transform action's tool wiring.
- `kettleVersionResource` / `KETTLE_VERSION` lazy-load — the mechanism for the plugin to know its
  own version (== the `kettle-consumer` artifact version it resolves). Reuse verbatim.
- `KettleSampleProject` + `GradleRunner` harness — for the nested-build acceptance/caching tests.
- `ConsumerMain` + `ConsumerJarOracle` — headless engine + rung-3 harness, unchanged.
- The build-local `kettle-test-repo` publish setup in `kettle-gradle-plugin/build.gradle.kts` —
  extend its `kettleTestRepoPublishTasks` list to include `:kettle-consumer` so the transform's
  tool classpath resolves by coordinate exactly as a real consumer's would.

### Established Patterns
- Out-of-process for anything touching `dotty.tools.tasty` — non-negotiable, keeps the emitter/
  tasty-core off the consumer buildscript classpath.
- "Measured, not assumed" — the artifact-transform-into-`scala`-plugin-classpath question gets a
  real `GradleRunner` probe in research, not a guess from the Gradle docs.
- Both matrix legs, strictly sequential, for every rung-3 measurement.
- `checkFrontendPurity`/`checkModelPurity`-style negative gates — add a "no `org.gradle` on
  `kettle-consumer`" check for DELIVER-03.

### Integration Points
- `.planning/REQUIREMENTS.md` traceability table (DELIVER-01/02/03 rows) — the closing plan ticks
  these.
- `settings.gradle.kts` — already includes `kettle-gradle-plugin` and `kettle-consumer`; a new
  module (fallback only) would be added here.
- `examples/feature-showcase` + `examples/arrow-showcase` — rebuilt on both legs at phase close;
  consider whether one gains a consumer-plugin variant (Claude's discretion — not required).

</code_context>

<specifics>
## Specific Ideas

- The `ScalaConsumerDependencyTest` KDoc enumerates three things only a real packaged-jar-on-real-
  scalac-classpath test catches (jar-entry TASTY lookup, real Gradle task execution, sidecar
  leakage). The consumer-path acceptance test should consciously cover the same three for the
  transform path.
- Gradle's transform cache is content-addressed and shared across builds on the machine (like the
  modules-2 cache) — which is a feature here (DELIVER-02 "generated once") but means the caching
  tests must use an isolated Gradle user home (`GradleRunner.withTestKitDir` / `--project-cache-dir`)
  so a warm machine cache doesn't mask a broken cache key.
- Phase 22's signed-jar + MRJAR hygiene now gets its first end-to-end exercise through a real build
  — worth one acceptance-test fixture that is a signed or multi-release Kotlin jar, proving the
  hygiene survives the transform path, not just the direct-assembler path.

</specifics>

<deferred>
## Deferred Ideas

- sbt / Mill / scala-cli plugins reusing headless `kettle-consumer` — a later milestone (v1.3+).
- Arrow-as-plain-jar validation + v1.1 fidelity reach — Phase 24.
- The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy cleanup — noted,
  not required.
- A consumer-plugin variant of the showcases — Claude's discretion, not a requirement.

</deferred>

---

*Phase: 23-gradle-artifact-transform-delivery-caching*
*Context gathered: 2026-09-05*
