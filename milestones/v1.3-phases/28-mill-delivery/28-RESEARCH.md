# Phase 28: Mill Delivery — Research

**Researched:** 2026-09-08
**Domain:** Mill 1.0.6 build-tool delivery layer (`kettle-mill-plugin`) — classpath-task override, out-of-process
classloader isolation against Mill's persistent daemon, Mill-native plugin publish/import mechanics
**Confidence:** MEDIUM-HIGH — the classpath-override mechanism and Mill line are already MEASURED (Phase 26,
`26-SPIKE-VERDICT.md` §3, real bootstrapped Mill 1.0.6). The isolation question and the plugin's own
build/publish mechanics are DOCUMENTATION-grounded (Context7, official Mill docs) but NOT yet measured against
a real hostile-neighbor probe in this repo — this is Phase 28's own job, explicitly named as the one genuine
unknown by `28-CONTEXT.md`.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Module structure and build mechanics

- **New module: `kettle-mill-plugin/`**, mirroring `kettle-sbt-plugin/`'s placement pattern: it sits
  alongside the other modules at repo root but is **NOT added to `settings.gradle.kts`'s `include(...)`
  list** — same reasoning as the sbt module (this repo's Gradle build has no Scala-compilation support at
  all, and dogfooding the target build tool for its own plugin module is the established v1.3 pattern).
  **Unlike the sbt module, this is a WEAKER constraint, not a forced one** — per `STACK.md`'s Context7-sourced
  finding, *"Mill plugins are ordinary JVM libraries ... loaded as any other external dependency"* via a
  `//| mvnDeps` header-import (no sbt-style cross-version-suffixed publishing convention exists for Mill).
  This means the concrete build/publish mechanics for `kettle-mill-plugin` itself are a genuine planning
  decision, not a forced default the way sbt's Ivy convention was — **research this concretely during
  planning** rather than assuming a self-hosted `build.mill` is required. The strong precedent-based default
  (mirror `kettle-sbt-plugin`, dogfood Mill 1.0.6 to build its own plugin module) should be the fallback if
  research finds no better option, but do not lock it here.
- **Depends on `dev.kettle:kettle-consumer` and `dev.kettle:kettle-consumer-support` by Maven coordinate
  only**, resolved via Mill's own `mill.scalalib.CoursierModule`/`defaultResolver` task (STACK.md — "the Mill
  analogue of sbt's hidden-configuration trick and Gradle's `detachedConfiguration`") — never a Mill
  intra-repo module dependency (there isn't one to make; `kettle-mill-plugin` lives outside the Mill-unaware
  Gradle build the way `kettle-sbt-plugin` does). Confirm during planning research whether
  `kettle-consumer-support` needs the SAME tool-classpath isolation treatment as `kettle-consumer` (sbt's
  answer was NO — `kettle-consumer-support` is a real compile dependency of `kettle-sbt-plugin`, only
  `kettle-consumer` is coordinate-only tool-scoped data) or whether Mill's model changes that answer.
- **Mill's own idiom is per-module trait mixing, NOT a global auto-trigger** (ARCHITECTURE.md, flagged
  explicitly as a real UX gap vs. Gradle's/sbt's "apply once" story): a user adds `with KettleModule` to
  EVERY Scala module in their `build.mill`, not once project-wide the way sbt's `AutoPlugin` with
  `trigger = allRequirements` auto-covers every subproject. ROADMAP's MILL-01 wording ("one header-import
  line + one trait mixin") already reflects this per-module reality — do not silently reinterpret it as a
  project-wide auto-apply the way SBT-01 was; document the per-module requirement plainly in the module's
  own usage docs and in the eventual gate evidence, it is not a shortcoming to hide.

#### Caching (MILL-02)

- **Prefer Mill's own Target-caching over a hand-rolled cache** (STACK.md, ARCHITECTURE.md) — Mill's
  evaluator caches every `Task`'s result keyed on the hash of its inputs, and `PathRef` already hashes by
  disk content, so overriding `compileClasspath`/`runClasspath` as `T[Seq[PathRef]]` is automatically
  cache-correct with no extra ceremony IF each derived-jar-producing sub-step is itself a Mill `Task`. The
  DERIVATION step still goes through `kettle-consumer-support`'s existing `DerivedJarCache` (Phase 25) the
  same way sbt's does — Mill's task cache answers "does this Mill build need to re-run the override at all",
  `DerivedJarCache` answers "has this exact `(jar content hash, Kettle version, Scala version)` already been
  derived, ever, by any build" — the two are complementary layers, not a choice between them (mirrors SBT-02's
  same DerivedJarCache-is-the-real-cache framing).
- **Per-artifact cache granularity requires decomposing into one Mill `Task` per resolved jar**, not one
  monolithic task mapping over the whole classpath (STACK.md: a single task hashes its ENTIRE returned
  `Seq[PathRef]`, so any one upstream dependency changing re-triggers the WHOLE task body even though
  `DerivedJarCache` would still skip the actual re-derivation work). Decide the concrete decomposition shape
  during planning — `Task.traverse`-style per-jar sub-tasks is the STACK.md-suggested default.
- **MILL-02's wording is already correct as written in REQUIREMENTS.md** — no SBT-02-style dead-parenthetical
  correction is needed here; verify this during planning rather than assuming, since 26-SPIKE-VERDICT.md §4's
  MILL-02 row says "easier" (a measured-working template exists) but does not itself confirm the wording
  needs no edit.

#### The isolation question (MILL-01's new, owned scope)

- Mirror SBT-03's measurement shape as closely as Mill's own architecture allows: (1) a hostile-neighboring
  Mill module/build with a real, provably-loaded conflicting `ASM`/`kotlin-metadata-jvm` version present as
  another module's `mvnDeps`, proving the derivation task's own tool classpath and the host module's
  `compileClasspath`/`runClasspath` never cross-contaminate; (2) a decisive proof derivation runs
  out-of-process (`os.proc`/`Jvm.callProcess`, STACK.md's Mill-idiomatic subprocess API — never an in-process
  call that could share the Mill daemon's own classloader). Mill's own persistent daemon process (unlike
  sbt's per-invocation-or-thin-client model) may make classloader isolation a GENUINELY different problem
  shape than sbt's — do not assume the sbt result transfers; measure it for real.
- If this measurement finds a real isolation gap Mill's `os.proc`/`Jvm.callProcess` model cannot close, that
  is a genuine architectural finding, not a planning failure — surface it plainly (mirroring how 27-02's real
  `managedClasspath`-vs-`dependencyClasspath` gap was surfaced and fixed, not hidden) rather than picking a
  weaker isolation guarantee silently.

#### Validation shape (MILL-03, the Arrow bar)

Mirrors SBT-04/v1.2's CVALID-01 precedent exactly: a real scratch Mill module (reuse or adapt the Phase 26
`MillScratchProject` harness fixture — it already lives in
`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/`, same "which test tree" question 27-CONTEXT.md
left to planning) that adds ONLY the new mixin trait, resolves real published `io.arrow-kt:arrow-core` (zero
Kettle involvement in Arrow's own build), and executes real `Either`/`Option`/extension-function-using code
on a real JVM. Never `.compile().success` alone — rung-3 evidence, matching every prior milestone's founding
discipline and Phase 27's own `SbtPluginArrowValidationTest` precedent (reuse the SAME shared
`ARROW_CONSUMER_SOURCE`/`ARROW_EXPECTED_RUN_OUTPUT` constants Phase 27 already shares with v1.2's Gradle
test, do not re-type them independently).

### Claude's Discretion

- Exact number of plans (likely 4-6, one more than Phase 27's 5 given the isolation question is genuinely
  unmeasured going in: module scaffold + mixin-trait skeleton, classpath-override + cache wiring (MILL-01/02
  core mechanism), isolation-proof measurement (MILL-01's new scope — may need its own plan given it is
  genuinely open, not a productionization of an already-measured pattern), Arrow validation (MILL-03),
  closing/requirement-tick plan — or fewer if waves combine cleanly and the isolation measurement folds
  cheaply into the core-mechanism plan).
- Whether `kettle-mill-plugin`'s own build/publish mechanics dogfood Mill itself (self-hosted `build.mill`)
  or use some other concrete approach — genuinely open per the "Module structure" decision above, resolve
  during planning research, not here.
- Whether Phase 28's tests live inside `kettle-gradle-plugin/src/test/.../spike/` (reusing
  `ExternalLauncher.runMill`/`MillScratchProject` as-is, already present from Phase 26) or a new
  `kettle-mill-plugin`-local test tree — same open question 27-CONTEXT.md left for sbt, decide consistently
  for Mill during planning.
- Whether a Gradle convenience task for developer ergonomics (shelling out to a real `mill` invocation) is
  worth adding, given the rest of the repo's tooling is Gradle-driven — nice-to-have, not required by any
  MILL-0x requirement.

### Deferred Ideas (OUT OF SCOPE)

- scala-cli (Phase 29) — separate phase, no extension point exists (STACK.md: exhaustively checked, no
  hook of any kind); expected to be a documentation-only "honest answer" phase.
- Real Mill-plugin-registry / Maven Central publication of `kettle-mill-plugin` itself — not required by any
  MILL-0x requirement; a distribution concern, not a delivery-correctness one (mirrors the same deferral
  Phase 27 recorded for `kettle-sbt-plugin`).
- Mill's remote/persistent caching (1.2.0-RC1 territory) — out of scope; MILL-02 only requires correct
  LOCAL task-caching behavior (a second consecutive build is a no-op), not remote-cache correctness.
- Metals/BSP-visible-derived-symbols behaviour — `.planning/REQUIREMENTS.md` v2 section (`METALS-01`),
  carried forward unchanged from Phase 27's own deferral.
- `ExternalLauncher.launch()`'s missing-timeout-on-hung-child-stream bug (found during Phase 27's close,
  `27-GATE-EVIDENCE.md` §5/§6) — Phase 26 test-harness code, not owned by Phase 28 either; fix it if it
  actually blocks Phase 28's own gate run, otherwise leave it deferred and re-flag for whoever picks it up.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| MILL-01 | A Scala 3 Mill module mixes in a `KettleConsumerModule`-style trait (one header-import line + one trait mixin) and its plain Kotlin `mvnDeps` are automatically substituted with Kettle-derived jars on BOTH `compileClasspath` and `runClasspath` targets before `scalac` runs — no other manual step. | §Architecture Patterns Pattern 1 (measured-working `PathRef`/`Task.dest` override, 26-SPIKE-VERDICT.md §3); §Common Pitfalls (per-module mixing, not auto-trigger); §Open Questions Q1 (the isolation measurement this requirement's own scope now owns) + §Architecture Patterns Pattern 3 (isolation mechanism design, `Jvm.callProcess` vs `Jvm.withClassLoader` documented isolation contrast) |
| MILL-02 | The derived-jar-producing Mill target returns a `PathRef` and participates correctly in Mill's own content-hash task caching — a second consecutive build is a no-op, and Mill's remote/persistent caching does not silently drop the derived jar (a bare `os.Path`/non-`PathRef` return is a located bug). | §Common Pitfalls Pitfall 1 (PITFALLS #7, `Task.dest`-rooted `PathRef`, already measured in Phase 26); §Architecture Patterns Pattern 2 (per-jar `Task` decomposition for cache granularity); §Don't Hand-Roll (DerivedJarCache as the complementary content-hash layer) |
| MILL-03 | Real published `io.arrow-kt:arrow-core`, consumed via the new Mill plugin, compiles and executes on a real JVM — the Mill-delivery analogue of CVALID-01, scoped to delivery correctness only. | §Architecture Patterns Pattern 1 (the override mechanism Arrow's real dependency graph flows through); §Code Examples (Mill scratch-project + real-Arrow harness shape, mirroring `SbtPluginArrowValidationTest`); §Validation Architecture |
</phase_requirements>

## Summary

Phase 28 productionizes a mechanism Phase 26 already measured working end-to-end (Mill 1.0.6,
`override def runClasspath: T[Seq[PathRef]]` returning `PathRef`s rooted in `Task.dest`) behind a real
`KettleModule` mixin trait, and closes ONE genuinely open question that mechanism-proving did not touch:
whether a forked `os.proc`/`Jvm.callProcess` invocation of `ConsumerMain` keeps ASM/`kotlin-metadata-jvm`
out of Mill's own persistent daemon classloader. Mill's own official documentation (Context7-verified,
`mill-build.org/mill/extending/running-jvm-code.html`) draws this exact distinction explicitly:
`Jvm.callProcess` "isolates the execution from the main build, effectively preventing classpath collisions,"
contrasted directly against `Jvm.withClassLoader`/`Jvm.createClassLoader`, which the same docs page describes
as offering "significantly lower overhead ... However, it provides less isolation because the code executes
within the same JVM process." This is strong documentation-level (MEDIUM-HIGH, not yet measured) evidence the
isolation SHOULD hold by the same "genuine subprocess, own JVM" reasoning that made sbt's `Fork.java` PASS in
26-SPIKE-VERDICT.md §1 — but Mill's persistent daemon (one long-lived JVM handling every task across the whole
build graph, confirmed by Mill's own docs: "The Mill daemon is a long-lived process that handles build
execution ... uses file locking to ensure only one daemon runs per codebase") means a hostile neighboring
module's OWN task bodies execute inside that SAME daemon JVM, unlike sbt's more per-invocation-shaped model —
this is the concrete, real difference `28-CONTEXT.md` flags as needing its own measurement, not an assumption
carried over from sbt.

The second genuinely open design question — `kettle-mill-plugin`'s own build/publish mechanics — now has a
concrete, documentation-grounded answer: Mill's official plugin-authoring guide
(`mill-build.org/mill/extending/writing-plugins.html`) shows a real, minimal pattern —
`object myplugin extends ScalaModule, PublishModule` with `platformSuffix = s"_mill1"` (Mill's OWN
cross-version convention, ONE suffix per Mill major line, notably simpler than sbt's per-minor `_2.12_1.0`
suffix), `mvnDeps = Seq(mvn"com.lihaoyi::mill-libs:$millVersion")` to compile against Mill's own APIs, and
either `publishLocal` (to `~/.ivy2/local`, Ivy layout) or `mill.javalib.MavenPublishModule`'s explicit
`--releaseUri`/`--snapshotUri` (Maven layout, reusable against the SAME `build/kettle-test-repo` every other
`dev.kettle` module already publishes to). This confirms the fallback default `28-CONTEXT.md` names — a
self-hosted `build.mill` dogfooding Mill 1.0.6 — is not just a fallback but the Mill-idiomatic, officially
documented way to author and ship a plugin; the remaining open item is which of the two publish paths (local
Ivy vs. the shared Maven-layout test repo) to use, addressed in Open Questions below.

**Primary recommendation:** Build `kettle-mill-plugin` as a self-hosted `build.mill` module (Mill 1.0.6,
`ScalaModule with PublishModule`, `platformSuffix = "_mill1"`) exposing a `KettleModule` trait that overrides
`compileClasspath`/`runClasspath` as decomposed per-jar `Task`s delegating to `kettle-consumer-support`'s
`KotlinJarClassifier`/`DerivedJarCache` and invoking `ConsumerMain` via `Jvm.callProcess` against a
`CoursierModule`/`defaultResolver`-resolved tool classpath — then spend real, budgeted measurement time
(mirroring `SbtPluginHostileNeighborTest`'s two-test shape) proving that isolation holds against Mill's
persistent daemon before considering MILL-01 done the way SBT-03 already is.

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|---------------|
| Mill | 1.0.6 (`-jvm` distribution) | Target build-tool line for `kettle-mill-plugin` and every consumer/test fixture | Already DECIDED and MEASURED, not a fresh choice — `26-SPIKE-VERDICT.md` §3: the 1.x `repositoriesTask`/`Task{}`/`PathRef(Task.dest)` override idiom compiled and ran unmodified on a real bootstrapped 1.0.6. The installed Homebrew `mill` (0.12.5) does NOT self-bootstrap other pinned versions; Phase 28 must fetch `com.lihaoyi:mill-dist:1.0.6` itself, same as the Phase 26 probe did. `.mill-version` must read `1.0.6-jvm`, not bare `1.0.6` (Rosetta/AVX2 native-launcher abort, measured). |
| Scala | 3.3.8 (consumer/scratch-project code) | Language version Mill scratch projects and `kettle-mill-plugin`'s own consumer-facing test fixtures compile against | Matches the Phase 26 spike's measured-working `build.mill` (`def scalaVersion = "3.3.8"`) and this project's Scala 3 LTS target elsewhere; `kettle-mill-plugin` itself compiles on Scala 3.7.4-class versions per Mill's own plugin-authoring doc example — the plugin's OWN Scala version is an independent axis from the CONSUMER project's Scala version, same "two independent axes" fact 26-SPIKE-VERDICT.md §2 already established for sbt |
| `dev.kettle:kettle-consumer-support` | this repo's `0.1.0-SNAPSHOT` | `KotlinJarClassifier`/`DerivedJarCache`, called IN-PROCESS from the classpath-override `Task` body | Already shipped (Phase 25), already reused unchanged by sbt (27-02) — same shared module, same call pattern; a genuine compile dependency of `kettle-mill-plugin`, resolved via `repositoriesTask` pointing at `build/kettle-test-repo` (mirrors the Phase 26 spike's `repositoriesTask` override and sbt's real compile-dependency treatment) |
| `dev.kettle:kettle-consumer` | this repo's `0.1.0-SNAPSHOT` | The OUT-OF-PROCESS tool classpath `ConsumerMain` runs on | NEVER a compile dependency of `kettle-mill-plugin` itself — resolved on demand via `CoursierModule`/`defaultResolver().classpath(Seq(mvn"dev.kettle:kettle-consumer:0.1.0-SNAPSHOT"))`, mirroring sbt's hidden `kettle-tool` Ivy config (SBT-03's PASS mechanism) and Mill's own documented `groovyClasspath`/`Jvm.callProcess` pattern almost verbatim |
| `com.lihaoyi::mill-libs` | matches `millVersion` (1.0.6) | Compile-time API surface `kettle-mill-plugin`'s own `build.mill` code needs (`ScalaModule`, `PublishModule`, `Task`, `PathRef`, `CoursierModule`) | The only Mill-provided dependency a plugin author declares (Mill's own writing-plugins doc: `def mvnDeps = Seq(mvn"com.lihaoyi::mill-libs:$millVersion")`) |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|---------------|
| `os-lib` (`os.proc`) / `mill.util.Jvm.callProcess` | bundled with Mill 1.0.6 | Out-of-process `ConsumerMain` invocation | The Mill-idiomatic subprocess API, directly parallel to sbt's `Fork.java` and Gradle's `ExecOperations.javaexec` — Mill's OWN docs recommend it specifically for isolation ("effectively preventing classpath collisions") over the in-process `Jvm.withClassLoader` alternative |
| `mill.scalalib.CoursierModule` / `defaultResolver` | bundled | Resolves `dev.kettle:kettle-consumer` + transitives (ASM, `kotlin-metadata-jvm`) as a classpath value, isolated from the host module's own `mvnDeps` | The Mill analogue of sbt's hidden Ivy config and Gradle's `detachedConfiguration` — `object kettleTool extends CoursierModule` + `kettleTool.defaultResolver().classpath(Seq(mvn"dev.kettle:kettle-consumer:$kettleVersion"))` |
| `mill.javalib.MavenPublishModule` (or `PublishModule.publishLocal`) | bundled | Publishing `kettle-mill-plugin` itself | See Open Questions — `MavenPublishModule`'s explicit `--releaseUri`/`--snapshotUri` reuses the SAME `build/kettle-test-repo` Maven-layout repo every other `dev.kettle` module already publishes to, keeping one repo/one resolution story instead of introducing `~/.ivy2/local` as a second concept |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Decomposed per-jar `Task`s for `compileClasspath`/`runClasspath` override | One monolithic `Task` mapping the whole `Seq[PathRef]` | Simpler to write, but STACK.md: Mill hashes the ENTIRE returned sequence, so any single upstream dependency change re-triggers derivation-checking of the WHOLE task body — `DerivedJarCache` still prevents wasted CLASSIFY work, but Mill's own task-level skip becomes coarse-grained. Acceptable ONLY if MILL-02's "second consecutive build is a no-op" bar is measured to hold anyway (worth checking before committing to the more complex per-jar decomposition) |
| `Jvm.callProcess` (genuine subprocess) for derivation | `Jvm.withClassLoader`/`Jvm.createClassLoader` (in-process, Mill's own "Worker" pattern) | Mill's own docs explicitly warn `withClassLoader` "provides less isolation because the code executes within the same JVM process" — directly the isolation guarantee MILL-01 needs; `withClassLoader` is faster/lower-overhead but architecturally wrong for this requirement, same reasoning SBT-03 already established ("never sbt's in-process `run`-task classloader-sandbox shortcut") |
| `MavenPublishModule` to the shared `kettle-test-repo` | `PublishModule.publishLocal` to `~/.ivy2/local` | `publishLocal` is one command with zero extra config, and coursier (which both sbt and Mill use) typically includes `ivy2Local` as a default resolution repo — MEDIUM confidence this "just works" for consumer test fixtures without any `mill-repositories` header directive. Tradeoff: introduces a SECOND local-repo concept (Ivy-local vs. the existing Maven-layout `kettle-test-repo`) this project's harness does not otherwise have, and diverges from the "one shared repo" pattern the Gradle/sbt modules already use — recommend verifying both paths empirically early in planning/Wave 0 rather than assuming either works from documentation alone |

**Installation:** No new JVM package-manager installation — Mill 1.0.6 is fetched by its own self-bootstrapping
launcher (`com.lihaoyi:mill-dist:1.0.6`) exactly as the Phase 26 spike already proved; the installed Homebrew
`mill` binary stays at 0.12.5 and is not the launcher Phase 28's own module or tests should invoke directly
(mirrors `MillScratchProject`'s existing `.mill-version` = `1.0.6-jvm` handling).

**Version verification:** `com.lihaoyi:mill-dist:1.0.6` and `mill-libs_3:1.0.6` were both directly, freshly
resolved from Maven Central by the Phase 26 spike (`evidence/26-04-mill-line-decision.txt`, real download log)
— no further verification needed, this is first-hand measured evidence, not a documentation citation. Mill's
own current stable per STACK.md's 2026-09-06 WebSearch pass is 1.1.8 (1.2.0-RC1 pre-release only); 1.0.6 remains
the LOCKED target per 26-SPIKE-VERDICT.md §3 and should not be silently bumped during Phase 28 planning.

## Architecture Patterns

### Recommended Project Structure

```
kettle-mill-plugin/                              # NEW module, self-hosted (own build.mill, Mill 1.0.6)
├── .mill-version                                 # "1.0.6-jvm" (measured-required suffix, Rosetta/AVX2)
├── build.mill                                    # ScalaModule with PublishModule; platformSuffix = "_mill1"
└── src/dev/kettle/mill/
    ├── KettleModule.scala                        # the ScalaModule/JavaModule mixin trait users add
    │                                                (`with KettleModule`) -- overrides compileClasspath/
    │                                                runClasspath as T[Seq[PathRef]]
    ├── KettleClasspathOverride.scala              # substitute(): classify -> cache-lookup-or-derive ->
    │                                                substitute, mirroring KettleClasspathOverride.scala's
    │                                                SHAPE (sbt), never its code (different language/API)
    └── KettleBuildInfo.scala (or generated)        # kettleVersion / defaultToolRepo constants, mirrors
                                                       sbt's build.sbt-generated KettleBuildInfo.scala
```

### Pattern 1: `T[Seq[PathRef]]` classpath-target override (MEASURED, Phase 26)

**What:** A `ScalaModule`/`JavaModule` mixin trait overrides `compileClasspath` and `runClasspath`, each
delegating to `super.compileClasspath()`/`super.runClasspath()` then mapping every resolved `PathRef` through
classify → cache-lookup-or-derive → substitute. The substituted `PathRef` MUST point into that override
Task's OWN `Task.dest`, never a bare `os.Path` and never the coursier cache path directly (PITFALLS #7).

**When to use:** This IS the substitution mechanism for MILL-01/02 — already measured working end-to-end on
real Mill 1.0.6 (`26-SPIKE-VERDICT.md` §3, `evidence/26-04-mill-line-decision.txt`'s `show probe.runClasspath`
JSON output confirms a well-formed `PathRef` rooted in `runClasspath.dest`).

**Example (the ACTUAL measured-working template from Phase 26 — productionize this, do not re-derive it):**
```scala
// Source: MillScratchProject.writeRunClasspathOverride's 1.x branch (Kotlin harness code that WRITES this
// exact Scala text), confirmed compiling and running on real Mill 1.0.6 via
// evidence/26-04-mill-line-decision.txt's `show probe.runClasspath` output.
package build
import mill._
import mill.scalalib._

object probe extends ScalaModule {
  def scalaVersion = "3.3.8"
  def repositoriesTask = Task.Anon {
    super.repositoriesTask() ++ Seq(coursier.maven.MavenRepository("file:///<original-repo>/"))
  }
  def mvnDeps = Seq(mvn"com.example:foo:1.0")

  // PITFALLS #7: the override MUST return PathRefs pointing into Task.dest, or Mill's cache silently
  // drops the derived file.
  override def runClasspath: T[Seq[PathRef]] = Task {
    val dest = Task.dest
    super.runClasspath().map { pr =>
      if (pr.path.last.startsWith("foo-1.0")) {
        val copied = dest / pr.path.last
        os.copy.over(pr.path, copied)
        PathRef(copied)
      } else pr
    }
  }
}
```
For MILL-01's real form, replace the identity-copy body with the classify → `DerivedJarCache` lookup-or-derive
→ substitute pipeline (Pattern 3 below), and apply the SAME override shape to BOTH `compileClasspath` AND
`runClasspath` (ARCHITECTURE.md Anti-Pattern 2 — "compile and runtime are independent resolution scopes in
every JVM build tool" — the same bar SBT-01/23-RESEARCH Q4 already established, not a Gradle-specific quirk).

### Pattern 2: Per-jar `Task` decomposition for cache granularity

**What:** Rather than one monolithic `override def runClasspath: T[Seq[PathRef]] = Task { ... map ... }`
whose ENTIRE returned sequence is Mill's cache key, decompose into one `Task` per resolved jar (e.g. via
`Task.traverse` over the upstream `PathRef`s, or a keyed sub-task per artifact), so that ONE dependency
changing does not force Mill's own cache to consider re-checking every other already-derived entry.

**When to use:** Needed for MILL-02's "per-artifact cache granularity" framing in `28-CONTEXT.md`'s own
Decisions section — STACK.md names this explicitly as Mill's one caching weak spot relative to Gradle's
transform cache (which is per-artifact-granular by construction). Decide the concrete decomposition shape
during planning; `Task.traverse`-style is the STACK.md-suggested default. This is a REAL implementation
decision, not yet reduced to a single measured code shape — Phase 26's spike used one monolithic task
(sufficient to prove `PathRef`/`Task.dest` mechanics, not sufficient to prove per-artifact granularity).

**Trade-offs:** More Mill API surface to get right (per-task `Task.dest` isolation, avoiding accidental
shared mutable state across sub-tasks) versus a real, measurable caching benefit that matters once a
real multi-dependency consumer (e.g. Arrow, which pulls in `arrow-atomic-jvm`/`arrow-annotations-jvm`/
`arrow-exception-utils-jvm` as siblings per the sbt precedent's measured derive-vs-passthrough map) changes
just one of several derived dependencies.

### Pattern 3: Out-of-process derivation via `Jvm.callProcess`

**What:** Resolve `kettle-consumer`'s tool classpath via a dedicated `CoursierModule`, then invoke
`ConsumerMain` as a genuine subprocess.

**When to use:** Every derivation, mirroring `KettleClasspathOverride.scala`'s (sbt) SHAPE — classify via
`KotlinJarClassifier.INSTANCE.isKotlinRuntimeJar`/`.carriesKotlinMetadata`, cache via
`DerivedJarCache.Companion.contentHash` + `.lookup`/`.store` (note the SAME Scala-from-Kotlin call-form
gotchas sbt hit — see Common Pitfalls), then on a miss, invoke `ConsumerMain` out-of-process.

**Example (Mill's own documented pattern, Context7-verified, directly analogous to what MILL-01 needs):**
```scala
// Source: https://mill-build.org/mill/extending/running-jvm-code.html (Context7 /websites/mill-build_mill)
object kettleTool extends CoursierModule

def kettleToolClasspath: Task[Seq[PathRef]] = Task {
  kettleTool.defaultResolver().classpath(Seq(mvn"dev.kettle:kettle-consumer:0.1.0-SNAPSHOT"))
}

def deriveOne(inputJar: os.Path, outputJar: os.Path, classpathRoots: Seq[os.Path]) = Task.Anon {
  mill.util.Jvm.callProcess(
    mainClass = "dev.kettle.consumer.ConsumerMain", // a STRING -- never an imported type, mirrors
                                                       // KettlePlugin.scala's Pitfall-B discipline (sbt)
    classPath = kettleToolClasspath().map(_.path),
    mainArgs = Seq(inputJar.toString, outputJar.toString) ++ classpathRoots.map(_.toString)
  )
}
```
Mill's own docs (`running-jvm-code.html`) describe this exact `defaultResolver().classpath(...)` +
`Jvm.callProcess` combination as isolating "the execution from the main build, effectively preventing
classpath collisions" — the documentation-level basis for MILL-01's isolation claim, still requiring the
real hostile-neighbor measurement per `28-CONTEXT.md`'s own scoping (see Open Questions).

### Pattern 4: Self-hosted plugin authoring + publish (the concretely-resolved "genuinely open" question)

**What:** `kettle-mill-plugin`'s own `build.mill` is itself a `ScalaModule with PublishModule`, compiled and
published by dogfooding Mill 1.0.6 — the SAME shape `kettle-sbt-plugin` uses for sbt, but via Mill's own
(simpler) plugin-authoring convention rather than sbt's forced per-minor Ivy cross-suffix.

**Example (Mill's own official plugin-authoring template, Context7-verified):**
```scala
// Source: https://mill-build.org/mill/extending/writing-plugins.html (Context7 /websites/mill-build_mill)
package build
import mill.*, scalalib.*, publish.*

object kettleMillPlugin extends ScalaModule, PublishModule {
  def millVersion = "1.0.6"
  def scalaVersion = "3.3.8"          // or whatever this repo's Scala 3 LTS pin resolves to
  def jvmVersion = "11"
  // Set platformSuffix so the artifact name indicates which Mill major line it targets -- Mill's OWN
  // cross-version convention, ONE suffix per Mill MAJOR line (simpler than sbt's per-MINOR _2.12_1.0).
  def platformSuffix = s"_mill1"
  def mvnDeps = Seq(mvn"com.lihaoyi::mill-libs:$millVersion")

  def publishVersion = "0.1.0-SNAPSHOT"
  def pomSettings = PomSettings(
    description = "Kettle Kotlin-jar substitution for Mill",
    organization = "dev.kettle",
    url = "https://example.invalid/kettle",
    licenses = Seq(),                  // fill from this repo's existing license metadata
    versionControl = VersionControl(),
    developers = Seq()
  )
}
```
A consumer then adds, in their OWN `build.mill`:
```scala
//| mvnDeps: ["dev.kettle:kettle-mill-plugin_mill1:0.1.0-SNAPSHOT"]
package build
import mill._, mill.scalalib._
import dev.kettle.mill.KettleModule

object myApp extends ScalaModule with KettleModule {
  def scalaVersion = "3.3.8"
  def mvnDeps = Seq(mvn"some.kotlin:library:1.0")
}
```
— matching MILL-01's own wording ("one header-import line + one trait mixin"), and matching ARCHITECTURE.md's
already-flagged "per-module, not project-wide" UX reality (a consumer must repeat `with KettleModule` on
EVERY Scala module, not apply it once).

**When to use:** This is the recommended default per `28-CONTEXT.md`'s own fallback framing, now
CONCRETELY documented (not just precedent-based) via Mill's official plugin-authoring guide. The remaining
open item is PUBLISH TARGET (`publishLocal` vs. the shared `kettle-test-repo`), not the overall shape — see
Open Questions.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| "Is this jar a plain Kotlin jar, a Kotlin-runtime jar, or neither?" | A second denylist/constant-pool scanner inside `kettle-mill-plugin` | `dev.kettle.consumer.support.KotlinJarClassifier.INSTANCE.carriesKotlinMetadata`/`.isKotlinRuntimeJar` (Phase 25, already reused unchanged by sbt) | Already shipped, already measured against real Arrow/kotlin-stdlib in v1.2 and again in Phase 27; a second copy is exactly the drift risk ARCHITECTURE.md's Pattern 1 rationale warns about ("three copies to keep in sync is a real, not hypothetical, maintenance cost given this project's own history of iterating that list") |
| "Has this exact (jar content hash, Kettle version, Scala version) already been derived?" | A hand-rolled on-disk cache keyed some other way | `dev.kettle.consumer.support.DerivedJarCache` (Phase 25) — SHA-256 content hash + temp-then-`ATOMIC_MOVE` writes | Already shipped and proven (8 real `@TempDir` round-trip tests); Mill's OWN task-level caching answers a DIFFERENT question ("does this Mill build need to re-run the override Task at all") — the two are complementary layers, not substitutes for each other (mirrors ARCHITECTURE.md Anti-Pattern 1's "Coursier's download cache ≠ Kettle's derived-artifact cache" finding, generalized to "Mill's task cache ≠ Kettle's derived-artifact cache" too) |
| "Does the second consecutive build skip re-deriving?" | A hand-rolled mtime/hash-comparison layer bolted onto the override Task | Mill's own automatic Target-caching (content-hash-addressed by construction, per `PathRef`'s disk-content hashing) | STACK.md: "architecturally the closest of the three [tools] to Gradle's transform-cache experience" — Mill gives this for free as long as the override returns real, `Task.dest`-rooted `PathRef`s; hand-rolling it would duplicate a mechanism Mill's evaluator already provides |
| "How do I shell out to `ConsumerMain`?" | A hand-rolled `ProcessBuilder` wrapper | `mill.util.Jvm.callProcess` | Mill's own bundled, idiomatic subprocess-execution API — same tier as sbt's `Fork.java`/Gradle's `ExecOperations.javaexec`; using a hand-rolled `ProcessBuilder` would also fail SBT-03-style purity checks that look for tool-idiomatic subprocess APIs, not arbitrary process-spawning code |

**Key insight:** every substitution/caching/subprocess primitive MILL-01/02 needs already exists either in
`kettle-consumer-support` (shared, Phase 25) or in Mill's own bundled API surface (`Task`, `PathRef`,
`CoursierModule`, `Jvm.callProcess`) — Phase 28's actual NEW work is wiring these together inside a
`KettleModule` trait and, critically, MEASURING (not assuming) that the wiring's isolation guarantee holds
against Mill's persistent daemon.

## Common Pitfalls

### Pitfall 1: A non-`Task.dest` `PathRef` silently drops the derived file from Mill's cache

**What goes wrong:** The override returns a `PathRef` pointing somewhere OTHER than its own Task's
`Task.dest` (e.g. a bare `os.Path` string, or a path into the coursier cache, or a shared/reused directory).
**Why it happens:** Mill's Target-caching model assumes each Task "owns" its `Task.dest` for the lifetime of
its cached result; a `PathRef` outside that boundary can be silently garbage-collected or considered stale
by Mill's own caching machinery.
**How to avoid:** Always `os.copy.over(originalOrDerivedPath, Task.dest / fileName)` then
`PathRef(Task.dest / fileName)` — exactly the pattern the Phase 26 spike template already uses and
`26-SPIKE-VERDICT.md` §3 measured working (`show probe.runClasspath`'s JSON confirms the derived entry's
`PathRef` "correctly scoped" into `runClasspath.dest`).
**Warning signs:** A derived jar present on the FIRST build's classpath output but missing (or reverted to
the original) on a subsequent build/cache-hit — this is exactly PITFALLS #7's failure signature.

### Pitfall 2: Per-module trait mixing mistaken for a project-wide auto-apply

**What goes wrong:** Documentation or gate evidence implies "add one line and every Scala module in the
build is covered" the way sbt's `AutoPlugin`/`allRequirements` and Gradle's plugin `apply` both genuinely do.
**Why it happens:** Muscle memory from the sbt/Gradle precedent this same milestone just shipped.
**How to avoid:** Mill has no project-wide auto-trigger concept for module mixins (ARCHITECTURE.md, explicit,
Context7/WebSearch-verified against Mill's own community-plugin idiom, e.g. `mill-scalafmt`) — a consumer
adds `with KettleModule` to EVERY Scala module in their `build.mill`. Document this plainly, matching
MILL-01's own wording ("one header-import line + one trait mixin," singular MODULE scope, not project scope).
**Warning signs:** An acceptance test or doc claim implying "the whole build is covered" after only one
module was ever given the mixin.

### Pitfall 3: Rosetta/AVX2 native-image launcher abort on Apple Silicon

**What goes wrong:** `.mill-version` pinned to bare `1.0.6` instead of `1.0.6-jvm` aborts with "The current
machine does not support all of the following CPU features that are required by the image: [CX8, CMOV, ...
AVX2 ...]" on this Apple-Silicon dev machine's x86_64 test JVM under Rosetta.
**Why it happens:** Mill's default 1.x bootstrap selects a GraalVM native-image `mac-amd64` launcher; Rosetta
2 does not emulate the CPU features that launcher's native image requires.
**How to avoid:** Always pin `.mill-version` as `<version>-jvm` (the `-jvm` suffix selects Mill's plain-JVM
distribution, same Mill, same API) — already measured and applied by `MillScratchProject.writeRunClasspathOverride`.
**Warning signs:** A bootstrap failure mentioning specific CPU feature names (AVX2, CX8, CMOV, etc.), not a
resolution/network/compile error.

### Pitfall 4: Assuming sbt's isolation PASS transfers to Mill unmeasured

**What goes wrong:** Treating MILL-01's isolation bar as already satisfied because `Jvm.callProcess` is
"the Mill equivalent of `Fork.java`," without running a real hostile-neighbor probe.
**Why it happens:** Section 1 of `26-SPIKE-VERDICT.md` already proved this exact shape (hidden config +
genuine subprocess fork) for sbt; it is tempting to assume architectural symmetry means the same result.
**How to avoid:** Mill's persistent daemon (one long-lived JVM executing every module's task bodies across
the WHOLE build graph, confirmed by Mill's own docs) is a genuinely different process-lifetime model than
sbt's more per-invocation-shaped `-batch` mode used in the Phase 26/27 probes — a hostile module's own task
bodies execute inside the SAME daemon JVM the derivation `Task` also runs in, which is not the same threat
model sbt's isolation proof covered. Budget and run a real `MillPluginHostileNeighborTest`-shaped probe
(mirroring `SbtPluginHostileNeighborTest`'s two-test shape: a provably-loaded conflicting `mvnDeps` version
on a hostile neighboring module, plus a `Class.forName`-based fork-proof task run from inside the Mill daemon
itself) before considering MILL-01 proven.
**Warning signs:** A plan or gate-evidence draft that cites `26-SPIKE-VERDICT.md` §1 (sbt's PASS) as if it
covers Mill, without a separately-run, separately-evidenced Mill probe.

### Pitfall 5: Scala-from-Kotlin call-form gotchas on `kettle-consumer-support`

**What goes wrong:** `KotlinJarClassifier.x`/`DerivedJarCache.x` called as bare static-looking references
fail to resolve, or `DerivedJarCache.Companion.contentHash(f)` is flagged as an AMBIGUOUS reference.
**Why it happens:** Kotlin's `object`/companion-object mirroring into Scala exposes both an `INSTANCE` value
and, for companions, a same-named nested class — a Scala 2.12-class compiler (sbt's plugin DSL) hit this
exact issue; Mill's plugin authoring uses Scala 3, so the exact failure mode should be RE-VERIFIED (Scala 3's
name resolution differs from 2.12's) rather than assumed identical.
**How to avoid:** Use `KotlinJarClassifier.INSTANCE.carriesKotlinMetadata(f)`/`.isKotlinRuntimeJar(f)`
(measured-correct call form, `kettle-sbt-plugin`'s `KettleClasspathOverride.scala`); for
`DerivedJarCache.Companion`, bind it to an explicitly-typed local first if Scala 3 exhibits the same
ambiguity sbt's Scala 2.12 did (verify this early — it may simply not reproduce under Scala 3, in which case
document the difference rather than defensively over-guarding).
**Warning signs:** A compile error naming `Companion` as ambiguous, or a `NoSuchMethodError`/unresolved
reference on a bare `KotlinJarClassifier.carriesKotlinMetadata` call.

### Pitfall 6: Monolithic classpath-task caching masking real per-artifact staleness

**What goes wrong:** A single `override def runClasspath: T[Seq[PathRef]]` mapping the WHOLE classpath in
one task body appears to satisfy MILL-02's "second consecutive build is a no-op" bar in simple tests, but
under-delivers on per-artifact cache granularity once a real multi-dependency library (Arrow, per MILL-03) is
involved.
**Why it happens:** STACK.md: Mill hashes the ENTIRE returned `Seq[PathRef]`; any one upstream dependency
changing re-triggers the WHOLE task body's re-evaluation (though `DerivedJarCache` still prevents wasted
re-derivation work underneath it).
**How to avoid:** Decompose into per-jar `Task`s (Pattern 2) if MILL-02's own acceptance bar requires
per-artifact-level no-op proof, not just whole-classpath-level; verify which granularity MILL-02's wording
actually demands during planning (per `28-CONTEXT.md`'s own instruction to "verify this during planning
rather than assuming").
**Warning signs:** A cache no-op test that only checks the overall classpath output is unchanged, without a
byte-identical-mtime check on the INDIVIDUAL derived-jar file the way `SbtPluginCacheNoOpTest`'s
log/timestamp table proved for sbt.

### Pitfall 7: Environmental orphaned-subprocess hygiene (carried forward from Phase 27's close)

**What goes wrong:** Long test sessions running many real `mill`/`sbt` subprocess invocations back-to-back
leak orphaned child processes whenever a test JVM is killed or dies uncleanly, exhausting host memory and
causing unrelated tests to hang or flake.
**Why it happens:** `ExternalLauncher.launch()` (Phase 26 harness code) reads a child process's combined
stdout/stderr stream to EOF BEFORE calling `waitFor(timeoutMinutes)` — a genuinely-hung child defeats the
intended timeout; this bug is real, documented, and still unfixed (deferred, not owned by Phase 28 unless it
actually blocks the gate run).
**How to avoid:** Watch for accumulated `mill`/`sbt` orphan processes during any long Phase 28 session
(`ps aux | grep -i 'mill\|sbt-launch'`); do a periodic sweep rather than assuming a slow/hung test is a code
defect first.
**Warning signs:** A test that has been running far longer than its historical wall-clock time, combined with
low host free memory — exactly `27-GATE-EVIDENCE.md` §5's diagnosed pattern.

## Code Examples

### Isolated tool-classpath resolution (Context7-verified, Mill's own documented pattern)
```scala
// Source: https://mill-build.org/mill/extending/running-jvm-code.html
object kettleTool extends CoursierModule

def kettleToolClasspath: Task[Seq[PathRef]] = Task {
  kettleTool.defaultResolver().classpath(Seq(mvn"dev.kettle:kettle-consumer:0.1.0-SNAPSHOT"))
}
```

### Genuine out-of-process invocation (Context7-verified)
```scala
// Source: https://mill-build.org/mill/extending/running-jvm-code.html ("Subprocesses" section)
Jvm.callProcess(
  mainClass = "dev.kettle.consumer.ConsumerMain",
  classPath = kettleToolClasspath().map(_.path),
  mainArgs = Seq(inputJar.toString, outputJar.toString) ++ classpathRoots
)
```

### The measured-working classpath override (Phase 26, real Mill 1.0.6 run — reuse, don't re-derive)
See Architecture Patterns Pattern 1 above for the full listing; source is
`evidence/26-04-mill-line-decision.txt`'s `show probe.runClasspath` output, confirming:
```
"ref:v0:9d8d8197:/.../out/probe/runClasspath.dest/foo-1.0.jar"
```
— a `PathRef` correctly rooted in the override Task's own `.dest`, exactly PITFALLS #7's bar.

### Mill's own plugin-authoring skeleton (Context7-verified)
See Architecture Patterns Pattern 4 above for the full `ScalaModule with PublishModule` listing; source is
`https://mill-build.org/mill/extending/writing-plugins.html`.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| Mill 0.12 line (`build.sc`, `ivyDeps`/`ivy"..."`, `Agg[PathRef]`, `T{}`/`T.dest`) | Mill 1.x line (`build.mill`, `mvnDeps`/`mvn"..."`, `Seq[PathRef]`, `Task{}`/`Task.dest`) | Locked for Phase 28 by `26-SPIKE-VERDICT.md` §3 — 1.0.6 chosen over the installed 0.12.5 | The 0.12→1.x authoring-delta table in 26-RESEARCH stays informational only; Phase 28 authors DIRECTLY against the 1.x idiom, no dual-line support needed |
| Assuming Mill has no daemon (like a hypothetical stateless per-invocation model) | Mill's persistent daemon (Context7-confirmed: "a long-lived process that handles build execution ... uses file locking to ensure only one daemon runs per codebase") | N/A — this is Mill's standing architecture, not a recent change; newly RELEVANT to this project because MILL-01's isolation question specifically depends on it | The isolation-measurement design (hostile-neighbor probe) must account for daemon persistence across invocations within a test — may need explicit `--no-daemon` or a fresh daemon per isolation-critical assertion, unlike sbt's `-batch` per-invocation shape the Phase 26/27 probes already used |

**Deprecated/outdated:** None specific to this phase — Mill 1.0.6 is the actively-recommended, currently
measured-working line; nothing in this research surfaced a superseded API within that line.

## Open Questions

1. **Does Mill's persistent daemon defeat `Jvm.callProcess`'s documented isolation for a hostile-neighbor
   scenario?**
   - What we know: Mill's own docs distinguish `Jvm.callProcess` (isolating, genuine subprocess) from
     `Jvm.withClassLoader` (in-process, explicitly less isolated) — architecturally the SAME distinction
     that made sbt's `Fork.java` PASS. Mill's daemon is confirmed persistent and shared across all modules'
     task executions within a build.
   - What's unclear: whether a hostile module's OWN `mvnDeps`-declared conflicting ASM/`kotlin-metadata-jvm`
     version ever becomes loadable INTO the daemon's own JVM classloader as a side effect of Mill evaluating
     that module's tasks (e.g., via a `Task.Worker`/`Jvm.createClassLoader` some other module or plugin
     uses) in a way that could theoretically interfere with `ConsumerMain`'s subprocess even though the
     subprocess itself has its own isolated classpath argument — most likely NOT an issue (the subprocess's
     classpath is explicit and does not inherit the daemon's), but this is exactly the "do not assume it
     transfers" gap `28-CONTEXT.md` names.
   - Recommendation: run a real `MillPluginHostileNeighborTest`-shaped probe (mirroring
     `SbtPluginHostileNeighborTest`'s Test A/Test B split) as budgeted, owned work inside MILL-01's scope,
     not a documentation citation — a `Class.forName`-based fork-proof `Task` run from inside a Mill build
     (probing the DAEMON's own classloader, the direct Mill analogue of sbt's `kettleForkProof` task) is the
     decisive shape.

2. **Which publish path for `kettle-mill-plugin` itself: `publishLocal` (`~/.ivy2/local`) or
   `MavenPublishModule` against the shared `build/kettle-test-repo`?**
   - What we know: both are real, Context7-documented Mill mechanisms. `publishLocal` is one command with
     zero extra config; `MavenPublishModule` needs explicit `--releaseUri`/`--snapshotUri` but reuses the
     SAME Maven-layout repo every other `dev.kettle` module (including `kettle-consumer-support`, which
     `kettle-mill-plugin` itself needs to resolve as a real compile dependency) already publishes to.
   - What's unclear: whether Mill's default header-import resolver (the one that services a consumer's
     `//| mvnDeps: ["dev.kettle:kettle-mill-plugin_mill1:..."]` line) includes `ivy2Local` by default the
     way coursier commonly does for both sbt and Mill — if yes, `publishLocal` needs zero extra consumer
     config; if no, every consumer scratch project needs an explicit `mill-repositories` header directive
     pointing at `~/.ivy2/local`, which is a real, if minor, extra step vs. reusing the SAME `file://` URL
     the existing `kettle.testRepo` system property and `repositoriesTask` overrides already point at.
   - Recommendation: verify empirically, early (Wave 0-shaped), which resolver default applies before
     committing the module's own `build.mill` publish target — the shared-`kettle-test-repo` path is the
     SAFER default (one repo, one resolution story, already wired into `ExternalLauncher`/the Gradle test
     task's `kettle.testRepo` property) if the `ivy2Local` default-inclusion assumption does not hold.

3. **Does `kettle-consumer-support` need the SAME tool-classpath isolation treatment as `kettle-consumer`
   under Mill, or does sbt's answer (NO — it's a real compile dependency) transfer unchanged?**
   - What we know: sbt's answer was measured NO (`27-GATE-EVIDENCE.md` §3: `consumerSupport=present` in the
     `KETTLE-FORK-PROOF` line, confirmed by design, not a leak). `kettle-consumer-support`'s own transitive
     footprint is just `kotlin-stdlib` (not on the tool-leak denylist).
   - What's unclear: whether Mill's own dependency-graph/classloader model for a plugin's OWN `mvnDeps`
     (used to build `kettle-mill-plugin` itself, resolved via the SAME `repositoriesTask`/header-import
     mechanism a consumer's own build uses) changes this reasoning in any way — no evidence found suggesting
     it would, but `28-CONTEXT.md` explicitly asks this be confirmed, not assumed, during planning.
   - Recommendation: treat as very likely NO (same answer as sbt) but verify with a real
     `kettle-mill-plugin`'s-own-classpath dump (mirroring `27-01-plugin-own-classpath.txt`'s approach) as
     part of Wave 0/scaffold work, cheap to check alongside other scaffold verification.

4. **Exact per-jar `Task` decomposition shape for MILL-02's cache granularity (Pattern 2).**
   - What we know: STACK.md names `Task.traverse`-style decomposition as the suggested default; no concrete
     Mill-idiomatic code example for THIS specific "map a `Seq[PathRef]` through a per-item Task" shape was
     found in the Context7 docs queried this pass (the closest found pattern, the "file compression cache"
     example, iterates over files within a SINGLE task body using a hand-rolled hash-keyed sub-cache, not
     genuinely separate Mill `Task`s per item).
   - What's unclear: whether Mill's `Task.traverse`/dynamic-task-per-item pattern is ergonomic for a
     classpath whose SIZE varies per consumer build (unlike a fixed, statically-known set of sub-modules) —
     Mill's Task graph is typically defined statically at `build.mill` authoring time, so a genuinely
     variable-length per-jar Task decomposition may need a different mechanism (e.g., persistent Task +
     internal hash-keyed sub-cache, the "file compression cache" example's actual shape) rather than N
     independent static `Task`s.
   - Recommendation: prototype this specific question early — it directly affects MILL-02's own acceptance
     bar and may reveal the monolithic-task-plus-`DerivedJarCache` combination (Alternatives Considered
     table above) is sufficient without needing true Mill-level per-task decomposition, since
     `DerivedJarCache` already provides genuine per-artifact content-hash correctness regardless of how
     the surrounding Mill `Task` is shaped.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (JUnit Jupiter), run via Gradle's `useJUnitPlatform()` — the SAME harness Phase 26/27 already use |
| Config file | `kettle-gradle-plugin/build.gradle.kts`'s `tasks.test { ... }` block (system properties: `kettle.millLauncher`, `kettle.spikeEvidence.dir`/a new Phase-28 evidence dir mirroring `kettle.deliveryEvidence.dir`, `kettle.consumerTool.classpath`) |
| Quick run command | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.MillPlugin*"` (once Phase 28's test classes exist; mirrors `--tests "dev.kettle.gradle.spike.*"` used for the Phase 26/27 targeted rerun) |
| Full suite command | `./gradlew :kettle-gradle-plugin:test --rerun` (the same full-module-suite gate command Phase 27's close used) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| MILL-01 | One header-import + trait mixin substitutes BOTH `compileClasspath` and `runClasspath` on a real Mill 1.0.6 build; hostile-neighbor isolation holds against a real conflicting `mvnDeps` version | integration (real Mill subprocess) | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.MillPluginSubstitutionTest"` + `...MillPluginHostileNeighborTest` | ❌ Wave 0 — new test classes, mirroring `SbtPluginSubstitutionTest`/`SbtPluginHostileNeighborTest` |
| MILL-02 | A second consecutive real Mill build is a no-op (byte-identical mtime on the derived jar); `PathRef` genuinely rooted in `Task.dest` | integration (real Mill subprocess, log/timestamp assertion) | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.MillPluginCacheNoOpTest"` | ❌ Wave 0 — new test class, mirroring `SbtPluginCacheNoOpTest`'s cold/warm/re-derive three-run shape |
| MILL-03 | Real published `io.arrow-kt:arrow-core`, consumed via `with KettleModule` only, compiles and executes on a real (forked) JVM producing the shared `ARROW_EXPECTED_RUN_OUTPUT` string | integration (real Mill subprocess + real forked JVM run) | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.MillPluginArrowValidationTest"` | ❌ Wave 0 — new test class, mirroring `SbtPluginArrowValidationTest`, reusing the SAME `ARROW_CONSUMER_SOURCE`/`ARROW_EXPECTED_RUN_OUTPUT` constants (do not re-type) |

### Sampling Rate
- **Per task commit:** targeted `--tests "dev.kettle.gradle.spike.MillPlugin*"` run (or the equivalent
  `kettle-mill-plugin`-local test command if planning decides on a new test tree — see Claude's Discretion)
- **Per wave merge:** full `./gradlew :kettle-gradle-plugin:test --rerun` (mirrors Phase 27's close-gate
  command)
- **Phase gate:** Full suite green before `/gsd:verify-work`, STRICTLY SEQUENTIALLY (never backgrounded
  concurrently with another Gradle build, per Phase 27's own documented gate discipline)

### Wave 0 Gaps
- [ ] `MillPluginSubstitutionTest.kt` (or `.scala`, depending on final test-tree decision) — covers MILL-01's
      both-target substitution bar
- [ ] `MillPluginHostileNeighborTest.kt` — covers MILL-01's isolation bar (the phase's one genuine unknown)
- [ ] `MillPluginCacheNoOpTest.kt` — covers MILL-02
- [ ] `MillPluginArrowValidationTest.kt` — covers MILL-03, reusing shared Arrow constants from the sbt/Gradle
      precedent
- [ ] A `kettle-mill-plugin/` module scaffold itself (`build.mill`, `.mill-version` = `1.0.6-jvm`,
      `src/dev/kettle/mill/KettleModule.scala`) — the module does not exist yet at all
- [ ] Decide (per Claude's Discretion) whether these tests live in the existing
      `kettle-gradle-plugin/src/test/.../spike/` tree (reusing `ExternalLauncher.runMill`/`MillScratchProject`
      as-is) or a new `kettle-mill-plugin`-local test tree, before Wave 0 work begins

## Sources

### Primary (HIGH confidence)
- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` (§1, §3, §4) — the
  measured Mill-line decision, working `runClasspath` override, and MILL-01/02/03 scoping re-check; read
  directly, first-hand measured evidence, not a citation
- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-04-mill-line-decision.txt` — the
  real `show probe.runClasspath` JSON output and the two Mill-bootstrap corrections (Rosetta/AVX2, self-
  bootstrap)
- `.planning/phases/27-sbt-delivery/27-GATE-EVIDENCE.md` (§1-6) — the sister delivery layer's real,
  measured, shipped shape (structural precedent for MILL-01/02/03's own gate evidence), and the two
  environmental findings (subprocess-leak hygiene, `ExternalLauncher.launch()`'s missing-timeout gap) that
  may resurface during Phase 28's own test runs
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillScratchProject.kt`,
  `ExternalLauncher.kt` — the Phase 26 harness, read directly; `writeRunClasspathOverride`'s 1.x branch is
  the measured-working template Phase 28 productionizes
- `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/{KettlePlugin,KettleClasspathOverride}.scala` — the real
  shipped sbt analogue, read directly; mirrored in SHAPE only (classify → cache → fork → substitute, BOTH
  scopes wired from the start, main-class as a plain String)
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/{KotlinJarClassifier,
  DerivedJarCache}.kt` — the shared classifier/cache MILL-02 relies on, read directly
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt` — the frozen CLI contract, read
  directly (`ConsumerMain <plainJar> <outJar> [classpathRoot...]`)
- Context7 `/websites/mill-build_mill` — `mill-build.org/mill/extending/running-jvm-code.html` (subprocess
  vs. in-process isolation, `CoursierModule`/`defaultResolver`, `Jvm.callProcess`/`Jvm.withClassLoader`),
  `mill-build.org/mill/depth/process-architecture.html` (persistent daemon architecture),
  `mill-build.org/mill/fundamentals/tasks.html` (Worker/persistent-task caching model),
  `mill-build.org/mill/extending/writing-plugins.html` (plugin-authoring `ScalaModule with PublishModule`,
  `platformSuffix`, `publishLocal`), `mill-build.org/mill/extending/import-mvn-plugins.html` (`//| mvnDeps`
  header-import mechanism), `mill-build.org/mill/javalib/publishing.html` (`MavenPublishModule`,
  `publishLocal` to `~/.ivy2`), `mill-build.org/mill/cli/build-header.html` (`mill-repositories` header
  directive)

### Secondary (MEDIUM confidence)
- `.planning/research/STACK.md`, `.planning/research/ARCHITECTURE.md` (v1.3 domain research, 2026-09-06) —
  documentation-grounded, not measured with a live Mill build at the time of that research pass; superseded
  where `26-SPIKE-VERDICT.md` has since measured a claim directly (the Mill line, the `PathRef`/`Task.dest`
  mechanism)

### Tertiary (LOW confidence)
- None — every claim in this document traces to either a first-hand measured Phase 26/27 artifact or a
  Context7-fetched official Mill doc page; no unverified WebSearch-only claims were relied upon

## Metadata

**Confidence breakdown:**
- Standard stack (Mill 1.0.6, `kettle-consumer-support` reuse): HIGH — measured (Phase 26) or already
  shipped (Phase 25/27)
- Architecture (classpath-override mechanism, per-jar decomposition, subprocess isolation pattern):
  MEDIUM-HIGH — the override mechanism itself is measured; the isolation guarantee and decomposition shape
  are Context7-documented but not yet measured against a real hostile-neighbor probe in this repo
- Pitfalls: MEDIUM-HIGH — six of seven are measured/documented facts (PITFALLS #7, Rosetta/AVX2, per-module
  mixing, orphaned-subprocess hygiene, Scala-from-Kotlin call forms); the daemon-isolation pitfall (#4) is
  the phase's own genuinely open, not-yet-measured question by design

**Research date:** 2026-09-08
**Valid until:** ~30 days (stable domain — Mill 1.0.6 is LOCKED, not a moving target; re-verify if Mill's own
1.x line ships a breaking change to `Jvm.callProcess`/`CoursierModule` APIs before Phase 28 completes)

---
*Phase: 28-mill-delivery*
*Research completed: 2026-09-08*
