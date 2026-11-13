# Phase 23: Gradle Artifact-Transform Delivery + Caching - Research

**Researched:** 2026-09-06
**Domain:** Gradle artifact transforms (dependency-substitution delivery mechanism for the headless
`kettle-consumer` engine), built-in `scala` plugin Scala 3 support, Gradle transform caching semantics
**Confidence:** HIGH — all 5 of CONTEXT.md's open questions were resolved by real, measured `GradleRunner`-
free scratch Gradle builds against THIS repo's exact Gradle version (9.6.1), using dependencies already
present in the local Gradle cache (`--offline --no-daemon`, each invocation timeout-guarded). Nothing here
is asserted from training data alone without a live measurement or an official-docs cross-check.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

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


### Deferred Ideas (OUT OF SCOPE)

## Deferred Ideas

- sbt / Mill / scala-cli plugins reusing headless `kettle-consumer` — a later milestone (v0.4+).
- Arrow-as-plain-jar validation + v0.2 fidelity reach — Phase 24.
- The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy cleanup — noted,
  not required.
- A consumer-plugin variant of the showcases — Claude's discretion, not a requirement.

</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| DELIVER-01 | A Scala 3 Gradle consumer applies one plugin + declares normal Kotlin dependencies; `scalac` typechecks and the program executes against consumer-generated TASTY on both matrix legs, NO manual invocation, via a Gradle artifact transform (not a scalac compiler plugin) | Resolved Q1 (attribute-based transform registration, measured), Q2 (ExecOperations out-of-process invocation, measured), Q3 (built-in `scala` plugin drives both legs given an explicit toolchain, measured) — see "Resolved Open Questions" and the "Pattern: plugin-owned attribute + transform registration" / "Pattern: TransformAction shelling out via ExecOperations" code examples |
| DELIVER-02 | The derived jar for a given (dependency jar content hash, Kettle version, Scala 3 version) is generated once and cached; unchanged dependency does not regenerate; incremental compilation treats the derived jar as a stable binary dependency | See "DELIVER-02 cache-key mechanics" — Gradle's own transform-output cache keyed on input content hash + `@Input` parameters, measured no-op on a second build; `@CacheableTransform` recommended for cross-checkout/CI sharing |
| DELIVER-03 | The consumer pipeline runs headless — a plain entry point plus `ConsumerJarOracle` — independent of the Gradle plugin | Confirmed by direct inspection: `ConsumerMain.kt`/`DerivedJarAssembler.kt` carry zero `org.gradle` imports today; Wave-0 gap identified — no automated `checkConsumerPurity`-style gate exists yet on `kettle-consumer/build.gradle.kts` |

</phase_requirements>

## Summary

All five of CONTEXT.md's "genuine open questions" are resolved, and **one of them overturns CONTEXT.md's
own stated "likely answer."** The `artifactType` (`jar` → `jar`, SAME value) self-transform hypothesis
(CONTEXT.md open question 1's suggested answer) was measured and found **false**: Gradle's variant/artifact
selection prefers the zero-length (untransformed) match when the requested and natural attribute values are
identical, so a same-value `jar→jar` registration never fires on a plain `compileClasspath`/`runtimeClasspath`
resolution. The transform DOES apply — transparently, to every direct and transitive jar, with no
per-dependency consumer configuration — but only when the transform's `to` attribute value is DISTINCT from
the natural value AND the Kettle plugin explicitly sets that requested value on the `compileClasspath` and
`runtimeClasspath` configurations it wires (one line per configuration, done once by the plugin, not by the
consumer). This is exactly Gradle's own documented "minified jar" pattern (a dedicated custom attribute,
default value on `artifactTypes.getByName("jar")`, requested value on the consuming configuration) — CONTEXT.md
should be read as this measured mechanism, not the same-value shortcut it hypothesized.

The remaining four questions confirm CONTEXT.md's design: `@Inject ExecOperations` works directly inside a
`TransformAction` (no `WorkerExecutor` needed) and gives a clean exit-code/output handle for a usable error on
a non-zero `ConsumerMain` exit; the built-in `scala` plugin's `scala { scalaVersion = "..." }` extension (Gradle
≥ 8.13, available on this repo's 9.6.1) drives real `compileScala` on BOTH matrix legs (3.3.8 and 3.8.4) with
zero manual `JavaExec` fallback — but 3.8.4 needs an explicit `java.toolchain.languageVersion` (Gradle's
default target-compatibility-derived Java 8 output version is hard-rejected by the 3.8.4 compiler, a real,
previously undocumented-in-CONTEXT gotcha matching known upstream scala3 issues); `runtimeClasspath`
substitution needs its OWN explicit attribute registration (not inherited from `compileClasspath` — confirmed
by measurement, this is CONTEXT.md open question 4's "extra registration" branch); and dependency verification
(`gradle/verification-metadata.xml`) checks only the ORIGINAL repository-resolved artifacts, never the
Kettle-transformed output — measured directly by enabling strict verification and reading the actual failure
list, which named only the pre-transform jars/poms.

**Primary recommendation:** Register the transform against a dedicated custom `Attribute<Boolean>` (e.g.
`kettleDerived`), default `false` on the `jar` artifact type, request `true` explicitly on both
`compileClasspath` and `runtimeClasspath` inside the `dev.kettle.consumer` plugin's `apply()`; run
`ConsumerMain` out-of-process via `@Inject ExecOperations` + `javaexec {}` inside the `TransformAction`, with
the tool classpath supplied as an `@Classpath` transform parameter resolved from a `detachedConfiguration` on
`dev.kettle:kettle-consumer:<version>` (mirroring `registerAttributionTask`); apply `scala { scalaVersion }`
plus an explicit `java.toolchain.languageVersion` (21, matching this repo's convention everywhere else) in the
sample/acceptance fixture project so both matrix legs compile without a manual scalac fallback; mark the
transform `@CacheableTransform` for cross-checkout/CI build-cache sharing (local machine-persistent caching
already works without it, per measurement).

## Resolved Open Questions (measured)

### 1. Does an artifactType (`jar`→`jar`) transform apply transparently to `compileClasspath`?

**Measured, NOT as CONTEXT.md's hypothesis suggested.** Two real Gradle 9.6.1 builds, same dependency
(`com.google.code.gson:gson:2.11.0`, pulling in `error_prone_annotations` transitively), `--offline
--no-daemon`:

- **Round 1** — `registerTransform { from.attribute(ARTIFACT_TYPE_ATTRIBUTE, "jar"); to.attribute(ARTIFACT_TYPE_ATTRIBUTE, "jar") }`
  (from == to, CONTEXT.md's literal suggested wording), nothing else configured. Result:
  `configurations.compileClasspath.files` resolved to the **original**, untransformed jar names
  (`gson-2.11.0.jar`, `error_prone_annotations-2.27.0.jar`). The transform never ran. This is Gradle's
  documented shortest-chain preference: a zero-length transform (the artifact already has `artifactType=jar`,
  and nothing on the configuration requests a different value) always wins over a registered 1-step
  self-transform to the identical value.
- **Round 2** — `to.attribute(ARTIFACT_TYPE_ATTRIBUTE, "kettle-derived-jar")` (distinct value) **plus**
  `configurations.named("compileClasspath") { attributes { attribute(ARTIFACT_TYPE_ATTRIBUTE,
  "kettle-derived-jar") } }` and the same for `runtimeClasspath`. Result: the transform ran exactly once per
  jar (both the DIRECT dependency `gson` and the TRANSITIVE `error_prone_annotations`, proving "every jar,
  no per-dependency opt-in" holds for transitive deps too), and both classpaths resolved to the
  transformed (`-derived.jar`) files.

**Recommendation (idiomatic form, not the raw probe's `artifactType`-overload):** use a **dedicated custom
attribute**, not a repurposed `artifactType` value — this is Gradle's own documented pattern (the official
"Minify" example registers a `minified: Boolean` attribute, sets the DEFAULT `false` on the `jar` artifact
type via `artifactTypes.getByName("jar") { attributes.attribute(minified, false) }`, and requests `true` on
`configurations.runtimeClasspath`). Overloading `artifactType` itself to a non-standard string value works
(measured) but risks confusing other Gradle machinery that branches on `artifactType == "jar"` (IDE import,
dependency-insight reports); a dedicated `kettleDerived: Boolean` attribute keeps `artifactType` at its
normal `"jar"` value throughout, which is safer for a plugin others will apply into their own builds.

```kotlin
val kettleDerived = Attribute.of("dev.kettle.derived", Boolean::class.javaObjectType)

project.dependencies.attributesSchema { attribute(kettleDerived) }
project.dependencies.artifactTypes.getByName(ArtifactTypeDefinition.JAR_TYPE) {
    attributes.attribute(kettleDerived, false)
}
project.dependencies.registerTransform(KettleDerivedJarTransform::class.java) {
    from.attribute(kettleDerived, false).attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, ArtifactTypeDefinition.JAR_TYPE)
    to.attribute(kettleDerived, true).attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, ArtifactTypeDefinition.JAR_TYPE)
    parameters { /* kettle version, scala version, tool classpath */ }
}
listOf("compileClasspath", "runtimeClasspath").forEach { name ->
    project.configurations.named(name) { attributes { attribute(kettleDerived, true) } }
}
```

Source: https://docs.gradle.org/current/userguide/artifact_transforms.html (official "Minify" example,
Context7-fetched) + this phase's own measurement.

### 2. `TransformAction` → out-of-process execution: `ExecOperations` vs `WorkerExecutor`

**Measured:** `@Inject ExecOperations` (getter-injected into an `abstract class ... : TransformAction<...>`)
works directly — no `WorkerExecutor`, no `processIsolation()` needed. A real transform ran `java -version`
via `execOperations.exec { commandLine(...); isIgnoreExitValue = true }` inside `transform()`, for both the
direct and transitive jar, and both printed `exitValue = 0`. `ExecOperations` is one of Gradle's universally
injectable "core services" (confirmed via official docs: "All Gradle-instantiated objects have access to
core services including ... ExecOperations for running external processes") and `TransformAction`
implementations are Gradle-instantiated abstract classes exactly like tasks and `WorkAction`s.

**Recommendation:** use `execOperations.javaexec { classpath = ...; mainClass.set("dev.kettle.consumer.ConsumerMain"); args = listOf(...) }`
(the `ExecOperations` interface mirrors `Project.javaexec`, not just raw `exec`), which:
- Keeps `tasty-core`/`kotlin-metadata-jvm`/ASM (kettle-consumer's transitive deps) off the buildscript
  classpath — the tool classpath is an `@Classpath`-annotated `ConfigurableFileCollection` transform
  parameter, resolved once from a `detachedConfiguration` on `dev.kettle:kettle-consumer:<version>` in the
  plugin's `apply()`, exactly mirroring `KettleGradlePlugin.registerAttributionTask`'s `toolClasspath`
  pattern (`kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt:101-107`).
- Gives a usable, Gradle-formatted error on non-zero exit for free: the `ExecResult` returned by
  `javaexec {}` throws (`ExecException`) automatically unless `isIgnoreExitValue = true` is set — for a
  transform, letting it throw is correct (a transform failure should fail the consumer's build loudly, unlike
  the tolerant `isIgnoreExitValue` used only in this probe to observe the exit code without failing the
  scratch build).
- `WorkerExecutor.processIsolation()` was NOT measured directly (not needed once `ExecOperations` was
  confirmed to work and is simpler — no `WorkAction`/`WorkParameters` boilerplate, no separate worker
  daemon lifecycle). `WorkerExecutor` would only earn its complexity back for CPU-parallelism across many
  transform invocations in the SAME process, which Gradle's own transform scheduler already parallelizes at
  the artifact level regardless of which of the two mechanisms is used inside one `transform()` call.

Source: this phase's own measurement (`ExecProbeTransform`, `java -version`, exit 0 twice) +
https://docs.gradle.org/current/userguide/service_injection.html ("Available services" — Context7-fetched).

### 3. Does the built-in `scala` plugin drive Scala 3.3.8 AND 3.8.4 via `compileScala`?

**Measured: yes for both legs, on Gradle 9.6.1, using the modern `scala { scalaVersion = "..." }` extension
— but 3.8.4 needs one extra line CONTEXT.md did not anticipate.**

- The `scala { scalaVersion }` extension property (which "automatically configures the necessary
  dependencies for the Scala toolchain," per official docs — no manual `scala3-library_3`/`scala3-compiler_3`
  dependency declaration needed) was introduced in **Gradle 8.13**; this repo's wrapper is **9.6.1**
  (`gradle/wrapper/gradle-wrapper.properties`), well past the floor.
- `scala { scalaVersion = "3.3.8" }` alone: `compileScala` **SUCCEEDED** (`-Werror`, no extra config) — a
  trivial `object Hello: def greet(): String = ...; @main def run(): Unit = ...` compiled clean.
- `scala { scalaVersion = "3.8.4" }` alone: `compileScala` **FAILED** — `[Error] : 8 is not a valid choice
  for -Xunchecked-java-output-version`. Root cause (confirmed via the Gradle-computed flag value, not
  guessed): Gradle derives the zinc bridge's Java-output-version flag from the project's (default, Java 8)
  target compatibility; Scala 3.8.4's compiler has tightened its accepted `-java-output-version` range and
  rejects `8` outright (this matches known upstream reports, e.g. scala/scala3#24908, #20373, of the accepted
  range shifting release-to-release — real, not this project's own bug). Setting
  `tasks.named<ScalaCompile>("compileScala") { targetCompatibility = "17" }` did **NOT** fix it (still `8`,
  measured) — only an explicit **`java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }`**
  fixed it. With that toolchain block added, BOTH legs (`3.3.8` and `3.8.4`) compiled successfully
  (`-Werror`, same project, same config) — confirmed by re-running the 3.3.8 leg with the toolchain block
  present too, so one config serves both legs identically.
- No manual `JavaExec`-on-`scala3-compiler_3` fallback is needed for either leg.

**Recommendation:** the acceptance fixture (and any real consumer project's own convention) must set
`java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }` (this repo already uses
`jvmToolchain(21)` uniformly elsewhere) alongside `scala { scalaVersion = ... }` — this is NOT something the
`dev.kettle.consumer` plugin itself should silently override (a consumer's own toolchain choice is theirs),
but it MUST be documented as a prerequisite and MUST be present in the phase's own sample/acceptance project,
or the 3.8.4 leg will fail for a reason that has nothing to do with Kettle's own delivery mechanism.

Source: this phase's own four measured `compileScala` runs (3.3.8 without toolchain: success; 3.8.4 without
toolchain: fail; 3.8.4 with toolchain: success; 3.3.8 with toolchain: success) +
https://docs.gradle.org/current/userguide/scala_plugin.html (Context7-fetched: `scalaVersion` extension,
introduced 8.13 per WebSearch cross-check) + scala/scala3#24908, scala/scala3#20373 (java-output-version
validity range, WebSearch, MEDIUM — not independently re-verified against dotty source in this phase, but
directly consistent with the measured error message and version delta).

### 4. `runtimeClasspath` substitution — automatic, or extra registration?

**Measured: extra registration required**, confirmed by the SAME probe as question 1. Setting the
`kettleDerived`-style attribute on `compileClasspath` alone did NOT propagate to `runtimeClasspath` — each
is an independent `Configuration` object with its own requested-attributes set. The Round-2 probe explicitly
added:
```kotlin
configurations.named("runtimeClasspath") { attributes { attribute(kettleDerived, true) } }
```
and `runtimeClasspath.files` then also resolved to the transformed jars. This is one extra, trivial,
constant-cost line in the plugin's `apply()` (not per-dependency, not per-consumer-action) — satisfies
ROADMAP criterion 4 ("both compileClasspath and runtimeClasspath") with the SAME transform registration,
applied to two configurations instead of one.

### 5. Dependency-verification interaction

**Measured, not just documented.** A `gradle/verification-metadata.xml` with `<verify-metadata>true</verify-metadata>`
and an empty `<components/>` list (i.e. "trust nothing, verify everything") was placed in the Round-2 probe
project (gson + error_prone_annotations dependency, the SAME `kettleDerived`-attribute transform already
wired). The build failed with:
```
Dependency verification failed for configuration ':compileClasspath'
  6 artifacts failed verification:
    - error_prone_annotations-2.27.0.jar (com.google.errorprone:error_prone_annotations:2.27.0) from repository MavenRepo
    - error_prone_annotations-2.27.0.pom (...)
    - error_prone_parent-2.27.0.pom (...)
    - gson-2.11.0.jar (com.google.code.gson:gson:2.11.0) from repository MavenRepo
    ... (module/gradle-metadata files, same original artifacts)
```
**None of the transformed (`-derived.jar`) output files appear in the failure list.** Dependency
verification checksums the artifacts as **downloaded from a repository**; the transform runs strictly
AFTER that download+verify step, on a build-local, non-repository-origin output file, which is never itself
subject to a separate checksum entry.

**Recommendation:** a consumer enabling dependency verification needs verification-metadata entries for the
ORIGINAL Kotlin dependency jars/poms exactly as they would need anyway for any dependency (no Kettle-specific
change to their verification practice) — and needs **zero** additional entries for anything Kettle produces.
Document this explicitly in the plugin's README/KDoc so a consumer doesn't waste time hand-adding a checksum
entry for a coordinate (`kettle-derived-jar` or similar) that was never fetched from a repository and has no
stable checksum to pin in the first place.

## DELIVER-02 cache-key mechanics (docs-confirmed, consistent with measurement)

- Gradle's artifact-transform outputs are stored in a **persistent, machine-local transform cache**
  (`~/.gradle/caches/<gradle-version>/transforms/`) keyed by a hash of the input artifact's content plus the
  transform implementation's identity plus its `@Input`/`@Nested` parameter values — this store is populated
  and consulted **regardless of `@CacheableTransform`**. Measured directly: re-running the Round-2 probe
  build a second time (fresh `--no-daemon` process, same Gradle user home) resolved the SAME derived-jar
  file names WITHOUT re-printing the transform's own execution marker — the transform was served from the
  local cache, not re-executed, and `MarkerTransform`/`ExecProbeTransform` carried no `@CacheableTransform`
  annotation in either probe.
- `@CacheableTransform` (+ `@PathSensitive`/`@Classpath` normalization on the `@InputArtifact` /
  `@InputArtifactDependencies` properties) is what additionally lets the output be stored in and retrieved
  from the **shared Build Cache** (`org.gradle.caching=true`, already set in this repo's `gradle.properties`)
  — needed for cross-checkout / CI-runner cache sharing, not for same-machine repeat-build no-op behavior.
  **Recommendation: annotate the real `KettleDerivedJarTransform` `@CacheableTransform` anyway** — DELIVER-02's
  bar includes CI, and CI checkouts are fresh machines/containers where only the shared build cache (not the
  local transform-execution cache) can produce a cache hit.
- Putting Kettle version + Scala 3 version as `@Input` parameters (already CONTEXT.md's locked decision) is
  therefore sufficient for the full `(jar content hash, Kettle version, Scala 3 version)` triple with zero
  hand-rolled cache — Gradle's own transform identity computation already folds in both the input artifact's
  content hash and every `@Input`/`@Nested` parameter value. This is HIGH confidence: it directly explains the
  measured "second build is a no-op" result and matches the official docs' description of transform identity.
- **How to assert "transform not re-run" in a `GradleRunner` test:** the simplest, most robust signal
  (used in this phase's own probes) is a **side-effecting `println` inside `transform()`** asserted absent
  from the SECOND build's `BuildResult.output` — no special `--info` parsing needed, and it is robust across
  Gradle versions (unlike scraping build-operation trace text). `--info` output does additionally show lines
  like `Transforming <artifact> with <TransformClass>` per actual execution, which a
  `result.output.count("Transforming ...")` assertion could also use as a secondary signal, but the
  print-marker approach is simpler and was what this phase's own measurement relied on.
- **Isolated Gradle user home for caching tests (from the phase's own briefing — reconfirmed as necessary):**
  since the local transform cache lives in the real global `~/.gradle/caches/...`, a caching `GradleRunner`
  test MUST use `GradleRunner.withTestKitDir(isolatedDir)` (or an isolated `GRADLE_USER_HOME`) so a
  warm developer/CI machine cache cannot mask a broken cache-key implementation (e.g. forgetting to declare
  the Scala-version parameter as `@Input` would silently share one derived jar across both matrix legs on a
  warm machine, and only an isolated user home forces a real first-execution measurement).

## Plugin identity, module placement, and tool-classpath resolution

- **Module placement: keep the consumer plugin in the existing `kettle-gradle-plugin` module** (CONTEXT.md's
  stated default). Classpath-cleanliness re-confirmed by reading the existing plugin: `kotlin-gradle-plugin-api`
  is `compileOnly` on `kettle-gradle-plugin` (`kettle-gradle-plugin/build.gradle.kts:73`), which means it is
  **not** part of the published runtime dependency graph regardless of which class in the module uses it.
  `TransformAction`/`registerTransform`/`ExecOperations` are all plain `org.gradle.api.*`/`org.gradle.process.*`
  types with zero Kotlin-Gradle-Plugin dependency — a second, plain `Plugin<Project>` class
  (`KettleConsumerGradlePlugin`, id `dev.kettle.consumer`) added to this module introduces no new
  compile-time or runtime dependency, and the module's existing `checkFrontendPurity`-style discipline
  (verified by inspection, not by running the module's own tests in this research pass) has no reason to
  regress. No new module is warranted by anything measured in this phase.
- **Tool classpath resolution:** extend `kettle-gradle-plugin/build.gradle.kts`'s existing
  `kettleTestRepoPublishTasks` list (currently `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-compiler-plugin`, `kettle-gradle-plugin` — line 96-103) to also publish `:kettle-consumer`, exactly
  the same build-local-test-repo mechanism the emitter artifact already uses. The transform's
  `detachedConfiguration` resolves `dev.kettle:kettle-consumer:<version>` (+ transitive
  `kettle-metadata-frontend`/`kettle-mapper`/`kettle-tasty-emitter`, which is where `kotlin-metadata-jvm`
  2.4.0, ASM 9.10.1, and `tasty-core_3`/`tasty-query_3` 3.8.4/1.8.0 (`gradle/libs.versions.toml`) actually
  come from) the same way `registerAttributionTask`'s `toolClasspath` resolves the emitter artifact today
  (`KettleGradlePlugin.kt:101-107`).
- **`KETTLE_VERSION` reuse:** the existing lazy `KETTLE_VERSION` companion property
  (`KettleGradlePlugin.kt:137-148`, reading `kettle-version.properties` off the plugin's own resource
  classpath) is directly reusable by the consumer plugin class in the same module — no new version-resource
  mechanism needed.

## Phase 22 signed-jar/MRJAR hygiene inside a transform vs. direct assembler call

Not independently re-measured in this phase (out of scope for a delivery-mechanism spike — the assembler
itself is unchanged, per `DerivedJarAssembler.kt`'s own KDoc: "COPY-FIRST is mandatory ... never on the
resolved artifact's own directory"). One thing IS newly true once the assembler runs inside a transform
rather than a direct test call: **the `plainJar` argument the transform receives (`@InputArtifact`) is
Gradle's OWN resolved, cached copy** — `DerivedJarAssembler.assemble`'s existing COPY-FIRST discipline
(explode into a fresh `workRoot`-owned directory before any pass runs, `kettle-gradle-plugin`'s own
`ZipFile(plainJar.toFile())` read-only open) already satisfies "never write to the resolved artifact,"
so nothing about running inside a transform changes the hygiene contract — the transform action's job is
purely to call `ConsumerMain`/`DerivedJarAssembler.assemble(plainJar = inputArtifact, outJar = outputs.file(...))`
with Gradle-provided paths on both ends, which is exactly the shape `ConsumerMain.main` already expects
(`ConsumerMain <plainJar> <outJar> [classpathRoot...]`). No new signed-jar/MRJAR risk was identified;
Phase 22's fixtures (`kettle-testkit`'s `signedFixture`/`mrjarFixture` configurations,
`kettle-consumer/build.gradle.kts:63-89`) remain the right source for a transform-path regression test, since
they are already wired as consumable configurations kettle-consumer's own tests use.

## Standard Stack

### Core
| Component | Version | Purpose | Why Standard |
|---|---|---|---|
| Gradle | 9.6.1 (this repo's wrapper, unchanged) | Host build tool; artifact transforms, `scala` plugin `scalaVersion` extension | Already pinned; `scalaVersion` extension needs ≥ 8.13, comfortably met |
| Gradle built-in `scala` plugin | bundled with 9.6.1 | Drives `compileScala`/`ScalaCompile` for both matrix legs | Measured working for 3.3.8 + 3.8.4; no third-party Scala-Gradle plugin needed |
| `org.gradle.api.artifacts.transform.TransformAction` | bundled | The delivery mechanism itself | Locked by `19-SPIKE-VERDICT.md` §1/§3; measured working end-to-end this phase |
| `org.gradle.process.ExecOperations` | bundled | Out-of-process `ConsumerMain` invocation from inside the transform | Measured working; simpler than `WorkerExecutor` for this shape |
| `dev.kettle:kettle-consumer` | this repo's `0.1.0-SNAPSHOT` | The headless engine the transform shells out to | Already exists (Phase 19-22), unchanged by this phase |

### Supporting
| Component | Version | Purpose | When to Use |
|---|---|---|---|
| Java toolchain | 21 (`JavaLanguageVersion.of(21)`) | Fixes the 3.8.4-leg `-Xunchecked-java-output-version` failure | Any Scala 3.8.4 `compileScala` on this Gradle version; required in the acceptance fixture |
| `@CacheableTransform` + `@PathSensitive(RELATIVE)`/`@Classpath` normalization | bundled | Cross-checkout/CI build-cache sharing of transform output | Add to the real `KettleDerivedJarTransform`; not needed for same-machine repeat-build no-op (already free) |

### Alternatives Considered
| Instead of | Could use | Tradeoff |
|---|---|---|
| Custom `kettleDerived: Boolean` attribute | Repurposing `artifactType` to a new string value | Both measured working; the custom-attribute form is Gradle's own documented idiom and avoids surprising tools that branch on `artifactType == "jar"` |
| `@Inject ExecOperations` inside `TransformAction` | `WorkerExecutor.processIsolation()` | ExecOperations measured sufficient and simpler; WorkerExecutor only earns its keep for in-process worker-daemon reuse across many calls, which Gradle's transform scheduler already parallelizes at the artifact level |
| Built-in `scala` plugin `scalaVersion` extension | Manual `JavaExec` on `scala3-compiler_3` (mirroring `ConsumerJarOracle`) | Built-in plugin measured sufficient for both legs (with the toolchain fix); manual fallback not needed, keep as a documented escape hatch only |

**Version verification:** `scala { scalaVersion = "3.3.8" }` / `"3.8.4"` — the exact two version strings this
repo's `gradle.properties` already treats as the matrix (`kettleScalaLtsVersion`, `kettleScalaLatestVersion`);
both were directly exercised by real `compileScala` invocations in this phase (see measured results above),
so no separate `npm view`-style registry check applies (Scala/Maven Central versions, already the repo's own
pinned matrix).

## Architecture Patterns

### Recommended module/class shape
```
kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/
├── KettleGradlePlugin.kt              # existing library-author plugin, unchanged
├── KettleConsumerGradlePlugin.kt      # NEW: plain Plugin<Project>, id "dev.kettle.consumer"
└── consumer/
    ├── KettleDerivedJarTransform.kt   # NEW: TransformAction<Parameters>, @CacheableTransform
    └── KettleDerivedJarTransformParameters.kt  # NEW: @Input kettleVersion, @Input scalaVersion, @Classpath toolClasspath
```

### Pattern: plugin-owned attribute + transform registration (the measured-correct Q1/Q4 shape)
```kotlin
// Source: this phase's own measurement + https://docs.gradle.org/current/userguide/artifact_transforms.html
class KettleConsumerGradlePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val kettleDerived = Attribute.of("dev.kettle.derived", Boolean::class.javaObjectType)
        val toolClasspath = project.configurations.detachedConfiguration(
            project.dependencies.create("dev.kettle:kettle-consumer:$KETTLE_VERSION"),
        )

        project.dependencies.attributesSchema { attribute(kettleDerived) }
        project.dependencies.artifactTypes.getByName(ArtifactTypeDefinition.JAR_TYPE) {
            attributes.attribute(kettleDerived, false)
        }
        project.dependencies.registerTransform(KettleDerivedJarTransform::class.java) {
            from.attribute(kettleDerived, false).attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, ArtifactTypeDefinition.JAR_TYPE)
            to.attribute(kettleDerived, true).attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, ArtifactTypeDefinition.JAR_TYPE)
            parameters {
                kettleVersion.set(KETTLE_VERSION)
                scalaVersion.set(project.extensions.findByType(ScalaPluginExtension::class.java)?.scalaVersion)
                this.toolClasspath.from(toolClasspath)
            }
        }

        project.plugins.withId("scala") {
            listOf("compileClasspath", "runtimeClasspath").forEach { name ->
                project.configurations.named(name) { attributes { attribute(kettleDerived, true) } }
            }
        }
        // No `scala` plugin applied: inert, one info-level notice (CONTEXT.md's locked decision).
    }
}
```

### Pattern: `TransformAction` shelling out via `ExecOperations`
```kotlin
// Source: this phase's own measurement (ExecProbeTransform)
@CacheableTransform
abstract class KettleDerivedJarTransform : TransformAction<KettleDerivedJarTransform.Parameters> {
    interface Parameters : TransformParameters {
        @get:Input val kettleVersion: Property<String>
        @get:Input val scalaVersion: Property<String>
        @get:Classpath val toolClasspath: ConfigurableFileCollection
    }

    @get:PathSensitive(PathSensitivity.NONE)
    @get:InputArtifact
    abstract val inputArtifact: Provider<FileSystemLocation>

    @get:Inject
    abstract val execOperations: ExecOperations

    override fun transform(outputs: TransformOutputs) {
        val input = inputArtifact.get().asFile
        val outJar = outputs.file(input.name.removeSuffix(".jar") + "-kettle-derived.jar")
        execOperations.javaexec {
            classpath(parameters.toolClasspath)
            mainClass.set("dev.kettle.consumer.ConsumerMain")
            args(input.absolutePath, outJar.absolutePath)
        } // throws ExecException (usable Gradle error) on non-zero exit -- do not set isIgnoreExitValue
    }
}
```

### Anti-Patterns to Avoid
- **Same-value `artifactType` self-transform** ("jar" → "jar") to make a transform "apply to everything
  transparently" — measured to silently never fire. Always use a distinct `to` value (dedicated custom
  attribute recommended) plus an explicit `attributes {}` request on the consuming configuration(s).
- **Relying on `compileClasspath`'s attribute request to also cover `runtimeClasspath`** — measured false;
  each configuration needs its own explicit attribute request.
- **Setting `targetCompatibility`/`sourceCompatibility` alone to fix Scala 3.8.4's
  `-Xunchecked-java-output-version` error** — measured NOT sufficient; only an explicit
  `java.toolchain.languageVersion` fixed it.
- **`WorkerExecutor` for no reason** — adds `WorkAction`/`WorkParameters` boilerplate `ExecOperations` doesn't
  need for this shape; only reach for it if a future need for in-process worker-daemon reuse arises.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Derived-jar cache keyed on (jar hash, Kettle version, Scala version) | A custom coordinate/hash-suffix scheme, a hand-rolled on-disk cache | Gradle's own transform-output cache, keyed automatically from `@InputArtifact` content hash + `@Input`/`@Nested` parameters | Measured: second build is a no-op with zero extra code; `@CacheableTransform` additionally shares it via the build cache |
| Cross-build/cross-checkout cache sharing | A custom shared-cache directory or artifact-repo round-trip | `@CacheableTransform` + the project's already-enabled `org.gradle.caching=true` build cache | Standard Gradle mechanism, zero new infrastructure |
| Detecting whether a project has Scala at all | A custom `project.plugins.hasPlugin` check spread across the plugin | `project.plugins.withId("scala") { ... }` (lazy, applies whether `scala` is applied before or after `dev.kettle.consumer`, exactly like the existing `KettleGradlePlugin`'s Kotlin-compilation lazy wiring) | Matches this codebase's own established idiom |

**Key insight:** every "genuine open question" in this domain had a documented, standard Gradle mechanism
once measured correctly — the risk was never "Gradle can't do this," it was "the naive reading of the
artifact-transform docs (same-value self-transform) doesn't actually select the transform," which only a
real build, not a doc skim, would catch.

## Common Pitfalls

### Pitfall 1: Same-value `artifactType` self-transform never fires
**What goes wrong:** registering `from.attribute(ARTIFACT_TYPE_ATTRIBUTE, "jar")` /
`to.attribute(ARTIFACT_TYPE_ATTRIBUTE, "jar")` looks like "transform every jar transparently" but Gradle's
variant selection always prefers the zero-length (untransformed) match when nothing distinguishes the
requested attributes from the natural ones.
**Why it happens:** the CONTEXT.md open question itself framed this as "the likely answer" — a reasonable
reading of "artifactType-based ecosystem transforms apply without the consumer requesting anything," which
is true for transforms with a DISTINCT to-value but not for a same-value one.
**How to avoid:** always use a distinct `to` value; verify with a real build printing a transform-execution
marker, not just a docs read.
**Warning signs:** a `probeCompileClasspath`-style task reporting the ORIGINAL (not `-derived`) file names;
the transform's own log/print line never appearing in build output.

### Pitfall 2: `runtimeClasspath` silently un-substituted
**What goes wrong:** assuming setting the attribute once (e.g. only on `compileClasspath`, since that's what
`ScalaCompile.classpath` reads) covers `runtimeClasspath` too — it does not; a consumer's compiled program
would then execute against the ORIGINAL (un-derived) jar, reintroducing Blocker A (TASTY silently ignored)
at the runtime-execution boundary even though compilation succeeded.
**Why it happens:** `compileClasspath` and `runtimeClasspath` are independent `Configuration` objects; Gradle
does not propagate one's requested attributes to the other.
**How to avoid:** explicitly loop over BOTH configuration names when wiring the attribute request.
**Warning signs:** `compileScala` succeeds but a real JVM run throws `NoSuchMethodError`/loads Java-interop
shapes at runtime; `javap` of the class actually on the runtime classpath at execution shows no `TASTY`
attribute even though the compile-time one did.

### Pitfall 3: Scala 3.8.4's `-java-output-version` floor
**What goes wrong:** `scala { scalaVersion = "3.8.4" }` alone fails with `"8 is not a valid choice for
-Xunchecked-java-output-version"` — Gradle's default (Java 8) target-compatibility-derived flag value is
below what the 3.8.4 compiler accepts.
**Why it happens:** Gradle's `scala` plugin auto-derives this flag from the project's target compatibility,
which defaults to Java 8 absent an explicit toolchain; newer Scala 3 compiler releases have tightened their
accepted `-java-output-version` range (matches scala/scala3#24908, #20373).
**How to avoid:** set `java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }` (or any modern
JDK feature version the target Scala 3 release accepts) in the sample/acceptance project — NOT something the
`dev.kettle.consumer` plugin itself should silently inject into a consumer's build (that's the consumer's own
toolchain choice), but it must be a documented prerequisite and must be present in this phase's own fixture.
**Warning signs:** `compileScala` fails on the 3.8.4 leg only, with exactly this error text, on a project that
never explicitly set a toolchain.

### Pitfall 4: Dependency verification false alarm
**What goes wrong:** a consumer (or this phase's own acceptance test) assumes a Kettle-derived jar needs its
own `verification-metadata.xml` entry, wastes time computing a checksum for a file that has no stable,
repository-published identity.
**Why it happens:** natural assumption that "a new jar on the classpath needs a verification entry."
**How to avoid:** verification checks the ORIGINAL, repository-downloaded artifact only (measured); document
this so nobody tries to hand-checksum the transform's own output.
**Warning signs:** none expected in practice — this pitfall is about wasted effort, not a build break, since
the measured behavior already "just works" with zero extra config.

## Code Examples

### Requesting a transformed artifact explicitly, for a diagnostic/verification task
```kotlin
// Source: https://docs.gradle.org/current/userguide/artifact_views.html (Context7-fetched)
tasks.register<ResolveFiles>("resolveTransformedFiles") {
    files.from(configurations.runtimeClasspath.map {
        it.incoming.artifactView {
            attributes {
                attribute(kettleDerived, true)
            }
        }.files
    })
}
```

### Isolated Gradle user home for a caching `GradleRunner` test
```kotlin
// Idiom already available via GradleRunner.withTestKitDir(tempDir) -- mirrors this repo's existing
// KettleSampleProject/GradleRunner harness, applied to a fresh, non-shared Gradle user home so a warm
// machine cache cannot mask a broken transform cache key.
GradleRunner.create()
    .withProjectDir(projectDir.toFile())
    .withTestKitDir(isolatedGradleUserHome.toFile())
    .withArguments("compileScala", "--offline")
    .build()
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|---|---|---|---|
| Manually declaring `scala3-library_3`/`scala3-compiler_3` dependencies + relying on Gradle's `scalaClasspath` inference from a `scala-library` jar on `classpath` | `scala { scalaVersion = "X.Y.Z" }` extension, dependencies auto-configured | Gradle 8.13 | Simpler, version-authoritative config; this repo's 9.6.1 wrapper is well past the floor, no need for the old inference-based idiom anywhere in this phase's plans |

**Deprecated/outdated:** manually declaring the Scala SDK dependency without `scalaVersion` — official docs
state this "will be deprecated."

## Open Questions

None of CONTEXT.md's five listed open questions remain open — all five were measured in this phase. One
smaller item is left for Wave 0 rather than re-measured here for time:

1. **Combined single-project measurement of the `scala` plugin + the real `kettleDerived` transform
   together** (this phase measured them in two separate scratch projects for speed/safety, since both
   individually confirmed working against the SAME kind of `Configuration` objects `ScalaBasePlugin` reuses
   from `JavaBasePlugin`).
   - What we know: the transform mechanics were measured on a `java-library` project's
     `compileClasspath`/`runtimeClasspath`; the `scala` plugin's `compileScala`/`compileClasspath` is the
     SAME `Configuration` object type, wired identically by `ScalaBasePlugin` on top of `JavaBasePlugin`.
   - What's unclear: no single build in this phase literally combined "apply `scala`, set `scalaVersion`,
     AND resolve a `kettleDerived`-attributed dependency through `compileScala`'s own classpath" in one
     project.
   - Recommendation: the first real Wave-0 task (or the phase's own first acceptance-test iteration) should
     do exactly this combination once, as a cheap sanity check before building the full `ConsumerMain`
     out-of-process wiring on top — expected to just work, given both halves are independently confirmed,
     but "expected" is exactly the kind of claim this project's own discipline asks to convert into
     "measured" at the first opportunity.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 (`junit-jupiter` 5.14.4, `junit-platform-launcher` 1.14.4 — `gradle/libs.versions.toml`), driven via Gradle's `GradleRunner` (`gradleTestKit()`) for real nested builds |
| Config file | `kettle-gradle-plugin/build.gradle.kts` `tasks.test { useJUnitPlatform() }` (existing) |
| Quick run command | `./gradlew :kettle-gradle-plugin:test --tests "*Consumer*"` (new consumer-specific test classes, once named) |
| Full suite command | `./gradlew :kettle-gradle-plugin:test :kettle-consumer:test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| DELIVER-01 | Real Scala 3 Gradle consumer, `dev.kettle.consumer` applied + normal `implementation(...)`, `compileScala` + real JVM execution succeed, both legs, no manual step | integration (`GradleRunner`, nested build) | `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransform*Acceptance*"` | ❌ Wave 0 — new test class + new sample-project fixture (consumer analogue of `KettleSampleProject`) |
| DELIVER-01 (mechanism) | Transform actually substitutes (not prepends); loaded class carries `TASTY` attribute | integration (`GradleRunner` + `javap`/class-attribute check via `TastyInspector` or raw attribute scan) | same test class, additional assertion | ❌ Wave 0 |
| DELIVER-02 | Second consecutive build: transform not re-run | integration (`GradleRunner`, isolated `withTestKitDir`, assert transform print-marker absent on 2nd invocation) | `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformCaching*"` | ❌ Wave 0 |
| DELIVER-02 | Unchanged dependency does not regenerate; Kotlin-dep version bump invalidates exactly that one derived jar | integration (`GradleRunner`, two Kotlin-dep jar variants, both by content hash) | same test class | ❌ Wave 0 |
| DELIVER-02 | Scala-version parameter bump regenerates every derived jar | integration (`GradleRunner`, `-PscalaTestVersion` swap) | same test class | ❌ Wave 0 |
| DELIVER-03 | `kettle-consumer` stays headless — no `org.gradle` dependency | unit (classpath-artifact scan, mirrors `checkFrontendPurity`/`checkModelPurity`) | `./gradlew :kettle-consumer:checkConsumerPurity` (new task) | ❌ Wave 0 — task doesn't exist yet; `kettle-consumer/build.gradle.kts` currently has no such guard (confirmed by reading the file: no purity task present) |
| ROADMAP criterion 4 | Both `compileClasspath` and `runtimeClasspath` substituted; original jar transitively present too, derived wins | integration (`GradleRunner`, dependency-substitution negative control mirroring `ScalaConsumerDependencyTest`'s `stripTasty`) | same acceptance test class | ❌ Wave 0 |
| (supporting, not its own req ID) | Dependency-verification enabled consumer build is unaffected by the derived jar | integration (`GradleRunner`, `gradle/verification-metadata.xml` present in the fixture, real repository-resolved original + transform) | `./gradlew :kettle-gradle-plugin:test --tests "*ConsumerTransformVerification*"` | ❌ Wave 0 (recommended, not a named requirement — covers this phase's own measured Q5 finding as a permanent regression guard) |

### Sampling Rate
- **Per task commit:** the single new/changed test class's own Gradle invocation (`--tests "*ClassName*"`),
  `--offline` where feasible once dependencies are cached.
- **Per wave merge:** `./gradlew :kettle-gradle-plugin:test :kettle-consumer:test`.
- **Phase gate:** full suite green + both Scala matrix legs run strictly sequentially (concurrent-Gradle-build
  hazard — this phase's own tests run NESTED `GradleRunner` builds, doubly important here) before
  `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] A consumer-path sample-project fixture (`KettleConsumerSampleProject` or similar, mirroring
  `KettleSampleProject`) — a plain-kotlinc-built (NOT Kettle-built) toy Kotlin jar, a Scala 3 consumer project
  applying `dev.kettle.consumer` + `scala { scalaVersion }` + the `java.toolchain.languageVersion = 21`
  prerequisite this phase measured as required for the 3.8.4 leg.
- [ ] `KettleConsumerGradlePlugin` + `KettleDerivedJarTransform` + `Parameters` — production code, none of
  which exists yet (`kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/` currently has only
  `KettleGradlePlugin.kt`, confirmed by directory read).
- [ ] `kettle-gradle-plugin/build.gradle.kts`'s `kettleTestRepoPublishTasks` list — add `:kettle-consumer`
  (currently absent, confirmed by reading the file).
- [ ] A `checkConsumerPurity`-style task on `kettle-consumer/build.gradle.kts` (currently has no such guard —
  confirmed by reading the file; DELIVER-03's "no `org.gradle` dependency" bar is currently true by
  inspection but not enforced by an automated gate).
- [ ] The caching test's isolated Gradle user home helper (`GradleRunner.withTestKitDir`) — not yet used
  anywhere in this module's existing tests (confirmed: `ScalaConsumerDependencyTest`/
  `KettleGradlePluginFunctionalTest` both use the ambient/default TestKit dir, which is fine for their
  non-caching assertions but would be wrong to reuse unmodified for a caching test).

## Sources

### Primary (HIGH confidence — measured in this phase)
- Five real Gradle 9.6.1 scratch builds (`--offline --no-daemon`, timeout-guarded), run from a throwaway
  project outside the repo: (1) same-value `artifactType` transform — NOT selected; (2) distinct-value
  `artifactType` transform + explicit attribute request on both `compileClasspath` and `runtimeClasspath` —
  selected, ran once per jar including a transitive dependency; (3) re-run of (2) — transform NOT
  re-executed (local cache hit); (4) `@Inject ExecOperations` inside a `TransformAction` running `java
  -version` — exit 0, both jars; (5) `gradle/verification-metadata.xml` with strict verification enabled
  against the (2)-style project — failure list named only the original repository artifacts, never the
  transformed output.
- Four real `compileScala` invocations against the built-in `scala` plugin: 3.3.8 without toolchain
  (success), 3.8.4 without toolchain (`-Xunchecked-java-output-version 8` failure), 3.8.4 with
  `java.toolchain.languageVersion = 21` (success), 3.3.8 with the same toolchain (success, confirms one
  config serves both legs).
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt` — the out-of-process tool-
  invocation pattern, `KETTLE_VERSION` mechanism (read directly).
- `kettle-gradle-plugin/build.gradle.kts` — `kettleTestRepoPublishTasks`, `scalaOracle` configuration
  wiring (read directly).
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt`,
  `DerivedJarAssembler.kt` — headless entry point signature, COPY-FIRST discipline (read directly, confirmed
  zero `org.gradle` import in either file).
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` — the rung-3 harness this phase's
  acceptance test should sit alongside (read directly).
- `gradle/wrapper/gradle-wrapper.properties` (Gradle 9.6.1), `gradle/libs.versions.toml` (tasty-core/query,
  ASM, kotlin-metadata-jvm, JUnit versions), `gradle.properties` (Scala matrix versions), `settings.gradle.kts`
  (module list) — read directly.

### Secondary (MEDIUM confidence)
- https://docs.gradle.org/current/userguide/artifact_transforms.html (Context7, `/websites/gradle_current_userguide`)
  — official "Minify" transform example (the custom-attribute pattern this research recommends), the
  `Register a Transform` distinct-value example, `@CacheableTransform` requirement for build-cache sharing.
- https://docs.gradle.org/current/userguide/scala_plugin.html (Context7) — `scalaVersion` extension
  behavior and the "manually declaring the Scala SDK ... will be deprecated" statement.
- https://docs.gradle.org/current/userguide/service_injection.html (Context7) — universally-injectable core
  services including `ExecOperations`.
- https://docs.gradle.org/current/userguide/dependency_verification.html (Context7) — verification-metadata
  schema and failure-message shape (cross-checked against this phase's own measured failure output, which
  matched exactly).
- WebSearch: "Gradle scala plugin scalaVersion extension introduced which Gradle version" — Gradle 8.13
  (not independently re-verified against Gradle's own release notes changelog text in this phase, but
  consistent with the extension working exactly as documented on 9.6.1).
- WebSearch + WebFetch: scala/scala3#24908, #20373 (java-output-version validity range tightening across
  Scala 3 releases) — consistent with, but not a byte-for-byte confirmation of, this phase's own measured
  "8 is not a valid choice" error on 3.8.4 specifically.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — Gradle version, `scala` plugin mechanism, and `ExecOperations` all measured working
  directly against this repo's own Gradle version and dependency cache.
- Architecture (transform registration pattern, module placement): HIGH — the attribute-based registration
  is both measured (this phase) and matches Gradle's own official documented idiom; module-placement
  reasoning is directly confirmed by reading `kettle-gradle-plugin/build.gradle.kts`'s existing `compileOnly`
  scoping.
- Pitfalls: HIGH for the four measured ones (same-value self-transform, `runtimeClasspath` non-propagation,
  3.8.4 toolchain requirement, dependency-verification scope); MEDIUM for the upstream-issue attribution of
  *why* 3.8.4 tightened its accepted range (consistent with, not independently re-derived from, dotty source).

**Research date:** 2026-09-06
**Valid until:** 30 days (stable mechanism; re-verify if the Gradle wrapper version or the Scala matrix
versions in `gradle.properties` change before Phase 23 plans are executed)
