# Phase 27: sbt Delivery - Research

**Researched:** 2026-09-07
**Domain:** Production sbt `AutoPlugin` packaging/publishing + classpath-task override, wrapping the
frozen `kettle-consumer` CLI, consuming a Kotlin/JVM support library from Scala/sbt
**Confidence:** MEDIUM-HIGH — the substitution *mechanism* itself is HIGH (26-SPIKE-VERDICT.md measured it
PASS, verbatim code cited below). The *production-packaging* questions this research adds (plugin's own
classpath, publish/consume topology, resolver injection) are MEDIUM — reasoned from the measured mechanism
plus Context7-verified sbt `AutoPlugin`/`Classpaths` semantics, but not themselves re-measured with a
genuinely published-then-`addSbtPlugin`'d artifact in this repo. Flagged explicitly below as the one gap
Phase 27's own Wave 0/1 should close with a real measurement, not just planning-time reasoning.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**SBT-02's rewording (apply during planning, not to REQUIREMENTS.md directly):** 26-SPIKE-VERDICT.md §4
flagged SBT-02's "(via kettle-consumer-support's shared cache, or sbt 2.x's native content-hash task caching
if TSPIKE-01 puts sbt 2.x in scope)" parenthetical as dead text now that sbt 2.x is locked out. Planning
proceeds against the corrected reading: **the derived jar for a given `(jar content hash, Kettle version,
Scala version)` is generated once and cached via `kettle-consumer-support`'s existing `DerivedJarCache`
(Phase 25) — a second consecutive build is a no-op.** No sbt-2.x-specific caching path is built.

**Module structure and build mechanics:**
- New module: `kettle-sbt-plugin/`, `src/main/scala/dev/kettle/sbt/` (per ARCHITECTURE.md's "Recommended
  Project Structure" — `KettlePlugin.scala` the `AutoPlugin`, a classpath-override task file, no on-disk-cache
  file needed since `kettle-consumer-support` already supplies one). It sits alongside `kettle-consumer`/
  `kettle-gradle-plugin` at repo root but is **NOT added to `settings.gradle.kts`'s `include(...)` list** — an
  sbt plugin publishing under sbt's own Ivy cross-version convention (`sbtPlugin := true`, the `_2.12_1.0`-style
  suffix measured in Phase 26) has no Gradle-buildable equivalent; it needs its own `build.sbt` /
  `project/build.properties` pinned to the LOCKED sbt 1.x line, built and published via the real `sbt` launcher
  exactly as the Phase 26 spike's `writePluginShell`/`writeConsumerWithPlugin` fixtures already did for real.
  Not a fork with competing defaults — sbt's own plugin toolchain forces it.
- Depends on `dev.kettle:kettle-consumer` by Maven coordinate only, resolved into the hidden `kettle-tool`
  Ivy config at plugin-apply time — never a Gradle `project(":kettle-consumer")` reference. Mirrors how
  `KettleConsumerGradlePlugin` already resolves it via `detachedConfiguration` rather than a project dependency.
- `kettle-consumer-support`'s `KotlinJarClassifier`/`DerivedJarCache` are JVM-language-agnostic
  (`java.io.File`-based Kotlin, callable from Scala without friction) — the sbt plugin depends on
  `dev.kettle:kettle-consumer-support` the same way it depends on `kettle-consumer`: by Maven coordinate,
  resolved into the isolated tool scope, never compiled against directly. **Confirm the exact dependency
  shape (host-classpath-visible utility vs. tool-classpath-only) during planning research — this needs a
  concrete answer, not an assumption.** *(Resolved by this research below — see "The plugin's own classpath"
  in Architecture Patterns: `kettle-consumer-support` must be a REAL, host-classpath-visible compile
  dependency of the plugin artifact, NOT resolved into the hidden tool config. `kettle-consumer` and its
  heavy transitives (ASM, kotlin-metadata-jvm, kettle-mapper, kettle-tasty-emitter, kettle-model,
  kettle-metadata-frontend) stay tool-scope-only.)*

**Publication / versioning:**
- The sbt plugin's own artifact version tracks Kettle's existing version scheme (currently `0.1.0-SNAPSHOT`)
  — no separate sbt-plugin version line. Publish target for local dev/testing: the same
  `build/kettle-test-repo` local Maven-format repo the Gradle modules already publish to (26-01's
  `SbtScratchProject` fixtures already resolve `dev.kettle:kettle-consumer` from it directly, snapshot
  coordinate and all — `usedFallback=false`, confirmed in Phase 26). The sbt plugin's OWN artifact needs its
  own publish step (sbt `publish` to a `file://` repo, or `publishLocal` to `~/.ivy2` for genuinely local
  dev) — concrete mechanics are a planning decision, not locked here.
- No decision yet on whether `kettle-sbt-plugin` is published to Maven Central / a real sbt plugin registry
  as part of v1.3 — out of scope for this phase's requirements. Flag any real-registry-publish question as
  deferred if it surfaces.

**Validation shape (SBT-04, the Arrow bar):** Mirrors v1.2's CVALID-01/Phase 24 precedent and Phase 26's own
spike-harness conventions: a real `ExternalLauncher.runSbt`-driven scratch sbt project (reuse the Phase 26
harness class directly — it already lives in `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/`,
though whether Phase 27's tests belong in that same test tree or a new one is a planning call) that adds ONLY
the new plugin, resolves real published `io.arrow-kt:arrow-core` (zero Kettle involvement in Arrow's own
build), and executes real `Either`/`Option`/extension-function-using code on a real JVM. Never
`.compile().success` alone — rung-3 evidence, matching every prior milestone's founding discipline.

### Claude's Discretion

- Exact number of plans (likely 3-5: module scaffold + `AutoPlugin` skeleton, classpath-override + cache
  wiring, hostile-neighbor + hidden-config isolation proof (reusing Phase 26's own measured pattern, now as
  PRODUCTION code rather than a probe), Arrow validation, closing/requirement-tick plan — or fewer if waves
  combine cleanly).
- Whether Phase 27's tests live inside `kettle-gradle-plugin/src/test/.../spike/` (reusing `ExternalLauncher`
  etc. as-is) or a new `kettle-sbt-plugin`-local test tree that copies/adapts the harness — the harness
  classes are currently `internal`-ish to the gradle-plugin test source set; decide during planning research
  whether to extract them (a small `kettle-testkit`-style shared test-support move) or duplicate the minimal
  needed surface. *(This research's recommendation: keep tests Gradle-JUnit-driven so they can depend on the
  existing `kettleTestRepoPublishTasks` wiring for freshness — see "Test topology" below — which argues for
  reusing `kettle-gradle-plugin/src/test/.../spike/` in place rather than a from-scratch harness in a
  Gradle-invisible module; extraction into a shared test-support module is a nice-to-have, not required.)*
- Whether `kettle-consumer-support` needs a genuinely new public entry point for sbt's use, or the existing
  `KotlinJarClassifier`/`DerivedJarCache` public API already suffices unmodified. *(Resolved by this research:
  it suffices unmodified — both classes are pure `java.io.File`/byte-array/string APIs with zero Kotlin-only
  idioms that would create Scala-interop friction; see Code Examples.)*
- Whether a Gradle convenience task (e.g., `./gradlew :kettle-sbt-plugin:sbtPublish` shelling out to a real
  `sbt publish`) is worth adding for developer ergonomics — nice-to-have, not required by any SBT-0x
  requirement.

### Deferred Ideas (OUT OF SCOPE)

- sbt 2.x support — locked out this milestone (26-SPIKE-VERDICT.md §2); a v1.4+ candidate at most, and only
  if a future measurement shows it's cheap.
- Mill (Phase 28) and scala-cli (Phase 29) — separate phases, separate modules.
- Real sbt-plugin-registry / Maven Central publication of `kettle-sbt-plugin` itself — not required by any
  SBT-0x requirement; a distribution concern, not a delivery-correctness one.
- Metals/BSP-visible-derived-symbols behaviour — `.planning/REQUIREMENTS.md` v2 section (`METALS-01`).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SBT-01 | Single `addSbtPlugin(...)` line, auto-triggers (`allRequirements`), substitutes plain Kotlin deps on BOTH `Compile`- and `Runtime`-scoped classpaths before `scalac` runs — no other manual step | Architecture Patterns § "Pattern 2 (productionized)" gives the exact `externalDependencyClasspath` override shape, confirmed via Context7 that `dependencyClasspath`/`fullClasspath` derive from it (so an override propagates downstream automatically). Common Pitfalls § "Pitfall A" (resolver injection) is the concrete, previously-undocumented blocker to a genuinely bare `addSbtPlugin(...)` line — the plugin must inject its own resolver or the bar is silently violated. |
| SBT-02 | Derived jar cached on `(jar content hash, Kettle version, Scala version)` via `kettle-consumer-support`'s `DerivedJarCache` — second consecutive build is a no-op | Code Examples § "Cache-gated classpath override" wires `DerivedJarCache.lookup`/`.store` directly into the override task; Validation Architecture maps SBT-02 to a real two-subprocess-invocation test extending `ExternalLauncher.runSbt`. |
| SBT-03 | `kettle-consumer`'s own tool deps never leak onto host/neighboring-plugin classpath; genuine forked subprocess only, never `run`-task sandbox | Architecture Patterns § "The plugin's own classpath" is this requirement's production-packaging analogue of 26-SPIKE-VERDICT.md §1 (already PASS for the mechanism itself). Common Pitfalls § "Pitfall B" (published-vs-inline settings scoping) is the reasoning that the measured mechanism generalizes to a published artifact. Don't Hand-Roll table points at `sbt.Fork.java`, the exact API 26-02 measured working — not `scala.sys.process`. |
| SBT-04 | Real published `io.arrow-kt:arrow-core`, zero Kettle in Arrow's own build, compiles + executes on a real JVM via the new plugin | Validation Architecture maps SBT-04 to a rung-3 (real JVM execution) test; Code Examples § "Arrow validation shape" mirrors `ArrowTransformAcceptanceTest`'s v1.2 precedent, adapted to the sbt harness. |
</phase_requirements>

## Summary

Phase 26 already measured and locked the hard part: a hidden Ivy configuration
(`config("kettle-tool").hide`) plus a genuine `sbt.Fork.java` subprocess resolves and derives cleanly,
isolated from `Compile`/`Runtime`, survives a hostile neighboring plugin, and targets sbt 1.x only
(floor ~1.10.x, head 1.12.0). None of that is re-derived here. What Phase 26's spike could NOT answer,
because it never published anything, is what happens when that exact code moves from "inline text in a
scratch project's own `build.sbt`" (what `SbtScratchProject.writeIsolationProbe` wrote) into "a genuinely
published, cross-versioned sbt plugin artifact a consumer adds via `addSbtPlugin(...)`." Three concrete gaps
follow from that move, and this research closes all three by reasoning from sbt's own `AutoPlugin`/Settings
architecture (Context7-verified) plus this repo's own measured evidence, rather than by re-guessing:

1. **The plugin's own classpath.** `AutoPlugin.projectSettings` is a `Seq[Setting[_]]` — pure data,
   evaluated by whichever project the plugin auto-triggers on (the *consumer's* root project), not by the
   plugin's own meta-build. Because `writeIsolationProbe`'s `kettleDerive` task passes
   `"dev.kettle.consumer.ConsumerMain"` to `Fork.java` as a **string**, never a static import, the compiled
   `KettlePlugin.scala` class has zero bytecode reference to any `dev.kettle.consumer.*`/`dev.kettle.mapper.*`
   class. That means the published `kettle-sbt-plugin` POM never needs `dev.kettle:kettle-consumer` (or its
   heavy ASM/`kotlin-metadata-jvm`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-model` transitives) as a
   real dependency at all — the coordinate is carried purely as a `ModuleID` value inside a `Setting`,
   resolved by the *consumer's own* `update` task into the *consumer's own* hidden config. `kettle-consumer`
   never lands on the sbt plugin's own meta-build classpath, so it can never leak into a neighboring plugin's
   classpath either — SBT-03's bar is met by construction, not by extra isolation ceremony.
   `kettle-consumer-support` is different: `KotlinJarClassifier`/`DerivedJarCache` genuinely ARE called
   in-process (no fork needed for a zip scan or a file-hash cache lookup), so THAT dependency must be a real
   compile dependency of the plugin artifact — landing on the plugin's own meta-build classpath is
   acceptable here because its only transitive is `kotlin-stdlib` (small, non-conflicting with the ASM/
   `kotlin-metadata-jvm`/`tasty-core` denylist SBT-03 actually cares about).
2. **Resolver injection.** SBT-01's "single `addSbtPlugin(...)` line, no other Kettle-specific setting" bar
   is stricter than it looks: `dev.kettle:kettle-consumer` isn't on Maven Central yet, so the *consumer's*
   own `update` task (which resolves the hidden `kettle-tool` config) needs a resolver pointing at wherever
   it's actually published. If that resolver isn't already on the consumer's default resolver chain, the
   plugin's own `projectSettings` must inject it — otherwise a bare `addSbtPlugin(...)` fails to resolve the
   tool jars, silently reintroducing a second manual step.
3. **Real-directory vs. scratch-directory test topology.** Every Phase 26 probe wrote FAKE projects into a
   JUnit `@TempDir` and ran `sbt` against them. Phase 27's plugin is a real, checked-in module
   (`kettle-sbt-plugin/`) that must itself be `sbt publish`ed before any scratch consumer project can
   `addSbtPlugin` it — a new two-phase test shape (`sbt publish` the real module, THEN drive a scratch
   consumer against the resulting artifact) that no existing harness method covers yet.

**Primary recommendation:** Build `kettle-sbt-plugin` as a real sbt-plugin module whose `AutoPlugin`
carries `dev.kettle:kettle-consumer`'s coordinate as pure setting-data (never a compile dependency of the
plugin itself), depends on `kettle-consumer-support` as a genuine compile dependency, publishes to the SAME
`build/kettle-test-repo` the Gradle modules already use (one resolver to configure everywhere, both for the
plugin's own `addSbtPlugin` resolution and for its tool-classpath resolution), and bakes that resolver into
`projectSettings` so a bare `addSbtPlugin(...)` line is genuinely sufficient. Extend, don't replace, the
Phase 26 `ExternalLauncher`/`SbtScratchProject` harness with one new capability: running `sbt publish`
against a REAL directory (`kettle-sbt-plugin/`), not just a scratch one.

## Standard Stack

### Core

| Component | Version | Purpose | Why Standard |
|---|---|---|---|
| sbt | 1.x, floor ~1.10.x (measured 1.10.7), head 1.12.0 | Target build tool | LOCKED by 26-SPIKE-VERDICT.md §2, measured not cited — sbt 2.x mutually incompatible, explicitly out of scope. |
| Scala (plugin's own build-definition language) | 2.12.20 (matches sbt 1.x's own bootstrap) | Language `KettlePlugin.scala` is written in | sbt 1.x plugins compile against Scala 2.12 regardless of the CONSUMER project's own Scala version (26-SPIKE-VERDICT.md §2, measured `scalaVersion=2.12.20` under `sbt.version=1.10.7`). Consumer projects target Scala 3 (3.3.8/3.8.4 per this repo's matrix) — unrelated axis. |
| `dev.kettle:kettle-consumer` | `0.1.0-SNAPSHOT` (this repo's current version, unchanged) | Headless derivation CLI, invoked out-of-process | Frozen CLI contract (`ConsumerMain <plainJar> <outJar> [classpathRoot...]`), unchanged since v1.2 — never a compile dependency of `kettle-sbt-plugin` itself (see Architecture Patterns). |
| `dev.kettle:kettle-consumer-support` | `0.1.0-SNAPSHOT` (same version line) | Jar classifier + on-disk cache | A REAL compile dependency of the plugin (called in-process); zero build-tool-API deps of its own (SHARE-01 purity gate), only `kotlin-stdlib` as a transitive. |

### Supporting

| Component | Version | Purpose | When to Use |
|---|---|---|---|
| `sbt.Fork` / `ForkOptions` (built into sbt's own API, no extra dependency) | n/a (sbt-provided) | Genuine subprocess invocation of `ConsumerMain` | Always — this is the measured-working mechanism (26-02), not `scala.sys.process.Process` (which STACK.md's earlier documentation-only pass suggested but which 26-02's real measurement superseded; both achieve a genuine fork, but `Fork.java` is what's proven in this repo's own evidence — prefer it for consistency with the cited working code). |
| `config("kettle-tool").hide` (a hidden Ivy `Configuration`, sbt built-in) | n/a | Isolated tool-classpath resolution scope | Always — the measured-PASS mechanism (26-SPIKE-VERDICT.md §1); the sbt analogue of Gradle's `detachedConfiguration`. |
| `Classpaths.managedJars(KettleTool, classpathTypes.value, update.value)` | n/a (sbt built-in) | Reads the resolved jars out of the hidden config | Always — exact API used by `SbtScratchProject.writeIsolationProbe`, already measured. |
| ASM | 9.10.1 | Transitive of `kettle-consumer`, tool-scope only | Never a direct dependency of `kettle-sbt-plugin`; must appear ONLY inside the hidden `kettle-tool` config's resolved classpath, never on `Compile`/`Runtime`/the plugin's own meta-build classpath (SBT-03's denylist target). |
| `kotlin-metadata-jvm` | 2.4.0 | Transitive of `kettle-metadata-frontend` (via `kettle-consumer`), tool-scope only | Same discipline as ASM above. |
| `tasty-core_3` | 3.8.4 | Transitive of `kettle-tasty-emitter`, tool-scope only | Same discipline as ASM above — also appears in the derived jar's own contents (expected, that's the point), never on the host build's own classpath. |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|---|---|---|
| `sbt.Fork.java` | `scala.sys.process.Process` (STACK.md's pre-spike suggestion) | Both are genuine forks (neither risks the `run`-task-sandbox `sys.exit` hazard, PITFALLS.md #9). `Fork.java` is what 26-02 actually measured working end-to-end with real evidence files; using it keeps Phase 27's code a direct productionization of cited, working text rather than an untested variant. No reason to switch. |
| Depending on `kettle-consumer-support` directly (compile dep) | Resolving it into the SAME hidden `kettle-tool` config as `kettle-consumer` | Would force every classify/cache-lookup call to go through a resolved-`File`-list indirection with no real benefit — `KotlinJarClassifier`/`DerivedJarCache` are in-process, lightweight, and non-conflicting; a real compile dependency is simpler and is what the classes' own design intent (SHARE-01: "reused unchanged by every new delivery layer") anticipates. |
| Baking the `build/kettle-test-repo` resolver into `projectSettings` unconditionally | Requiring consumers to add the resolver themselves in `project/plugins.sbt` | The latter reintroduces a manual step, violating SBT-01's "no other Kettle-specific setting" bar for local dev/testing. For a hypothetical eventual Maven-Central-published `kettle-sbt-plugin`, this whole concern disappears (Central is a default resolver) — but for THIS phase's dev-loop and CI, baking it in (with an override hook) is correct. |

**Installation (for the plugin module itself):**
```
kettle-sbt-plugin/
├── build.sbt
├── project/
│   ├── build.properties      # sbt.version=1.10.7 (pinned to the measured LOCKED floor)
│   └── plugins.sbt           # empty — no meta-plugin dependencies needed
└── src/main/scala/dev/kettle/sbt/
    ├── KettlePlugin.scala
    └── KettleClasspathOverride.scala
```

**Version verification:** `dev.kettle:*` coordinates are this repo's own `0.1.0-SNAPSHOT` (root
`build.gradle.kts`'s `allprojects { version = "0.1.0-SNAPSHOT" }`) — not an external registry lookup.
sbt/Scala/tool-dependency versions above are transcribed directly from 26-SPIKE-VERDICT.md's measured
evidence and this repo's own `gradle.properties`/`gradle/libs.versions.toml` (both read directly, 2026-09-07)
— no `npm view`-equivalent step applies to this JVM/sbt-Ivy stack.

## Architecture Patterns

### Recommended Project Structure

```
kettle-sbt-plugin/                              # NEW, outside settings.gradle.kts's include(...) list
├── build.sbt                                    # sbtPlugin := true; organization/name/version; publishTo
├── project/
│   ├── build.properties                         # sbt.version=1.10.7 (pinned to the LOCKED floor)
│   └── plugins.sbt                               # empty
└── src/main/scala/dev/kettle/sbt/
    ├── KettlePlugin.scala                        # AutoPlugin, trigger = allRequirements, wires everything
    └── KettleClasspathOverride.scala              # the classify -> cache -> fork -> substitute task body,
                                                      shared by BOTH Compile and Runtime scoped overrides
```

No separate `KettleOnDiskCache.scala` is needed (unlike ARCHITECTURE.md's earlier, pre-Phase-25 sketch) —
`kettle-consumer-support`'s `DerivedJarCache` already supplies this, per SBT-02's reworded text.

### Pattern 1 (productionized): Hidden Ivy config + `Fork.java`, exactly as 26-02 measured

**What:** `lazy val KettleTool = config("kettle-tool").hide` plus
`Classpaths.managedJars(KettleTool, classpathTypes.value, update.value)` resolves `dev.kettle:kettle-consumer`
(and transitively ASM/`kotlin-metadata-jvm`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-model`/
`kettle-metadata-frontend`) into a scope nothing on `Compile`/`Runtime` extends. Derivation runs via
`Fork.java(ForkOptions(), args)`, a genuine subprocess.

**When to use:** Always, for every jar the classifier flags as a plain Kotlin jar needing derivation.

**Trade-offs:** None beyond what 26-SPIKE-VERDICT.md §1 already recorded (PASS, `extraProjects` not needed).
The only NEW work is moving this from "text written by a JUnit test into a scratch `build.sbt`" to "code
compiled once into a published `AutoPlugin`'s `projectSettings`" — see "The plugin's own classpath" below for
why that move is safe.

**Example (measured-working source, from `evidence/26-02-*` and `SbtScratchProject.writeIsolationProbe`,
`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtScratchProject.kt` lines 76-114):**
```scala
// Source: kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtScratchProject.kt
// (Kotlin string template emitting this exact Scala text — measured PASS, 26-SPIKE-VERDICT.md §1)
lazy val KettleTool = config("kettle-tool").hide

lazy val kettleToolClasspath = taskKey[Seq[File]]("resolved kettle-consumer tool jars, isolated")
lazy val kettleDerive = taskKey[File]("fork ConsumerMain over the fixture jar, out-of-process")

libraryDependencies += "dev.kettle" % "kettle-consumer" % kettleVersion % KettleTool.name,
kettleToolClasspath := Classpaths.managedJars(KettleTool, classpathTypes.value, update.value).map(_.data),

kettleDerive := {
  val tool = kettleToolClasspath.value
  val cp = (Compile / externalDependencyClasspath).value.map(_.data)
  val fixture = cp.find(_.getName.startsWith(fixtureName))
    .getOrElse(sys.error("fixture jar not found: " + cp.mkString(",")))
  val out = target.value / "kettle-derived" / s"$fixtureName-kettle-derived.jar"
  IO.createDirectory(out.getParentFile)
  val args = Seq("-cp", tool.map(_.getAbsolutePath).mkString(java.io.File.pathSeparator),
    "dev.kettle.consumer.ConsumerMain", fixture.getAbsolutePath, out.getAbsolutePath) ++
    cp.map(_.getAbsolutePath)
  val exit = Fork.java(ForkOptions(), args)
  if (exit != 0) sys.error("ConsumerMain exited " + exit)
  out
}
```

### Pattern 2 (productionized): `Compile`/`Runtime` `externalDependencyClasspath` override, wired into an
`AutoPlugin`

**What:** ARCHITECTURE.md's illustrative sketch, now made concrete against sbt's real `Classpaths` task
graph (Context7-verified: `dependencyClasspath`'s default body concatenates
`externalDependencyClasspath.value ++ internalDependencyClasspath.value`, and `fullClasspath` further
concatenates `exportedProducts.value` — both read `externalDependencyClasspath.value`, so overriding the key
propagates automatically to every downstream consumer, including `compile`/`run`/`test`, with zero extra
wiring). This is the SAME "override the key, every `.value` reader downstream sees the new value" mechanic
sbt uses everywhere — not a Kettle-specific trick.

**When to use:** For SBT-01's substitution itself — this is the actual NEW production code Phase 27 writes
(26-02 only ever *read* `externalDependencyClasspath`, to find the fixture jar to derive from; it never
*overrode* it to substitute the result back).

**Trade-offs:** Must be wired for BOTH `Compile` and `Runtime` independently (ARCHITECTURE.md Anti-Pattern 2,
generalizing 23-RESEARCH.md's Gradle finding that compile-scope wiring does not propagate to runtime-scope
— true here for the same "compile and runtime are independent Ivy/Coursier resolution scopes" reason, not a
Gradle-specific quirk). A per-jar classify step must run inside the override (unlike Gradle's automatic
attribute-based matching, sbt has no "run this transform on every classpath entry automatically" concept —
the override function must itself iterate every `Attributed[File]` entry and decide, mirroring
`KettleDerivedJarTransform.transform()`'s own per-jar branching).

**Example (illustrative production shape — NOT yet measured with a real `addSbtPlugin`'d artifact, the one
genuine gap this research leaves for Phase 27's own Wave 0/1 to close):**
```scala
// kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala
import sbt._
import sbt.Keys._
import dev.kettle.consumer.support.{KotlinJarClassifier, DerivedJarCache}

object KettlePlugin extends AutoPlugin {
  override def trigger = allRequirements

  lazy val KettleTool = config("kettle-tool").hide
  lazy val kettleToolClasspath = taskKey[Seq[File]]("isolated kettle-consumer tool jars")

  private def substitute(
    entries: Seq[Attributed[File]],
    tool: Seq[File],
    scalaVer: String,
    kettleVer: String,
    cache: DerivedJarCache,
  ): Seq[Attributed[File]] =
    entries.map { entry =>
      val f = entry.data
      if (KotlinJarClassifier.isKotlinRuntimeJar(f) || !KotlinJarClassifier.carriesKotlinMetadata(f)) {
        entry // pass through unchanged -- mirrors KettleDerivedJarTransform's own two early-return guards
      } else {
        val hash = DerivedJarCache.contentHash(f)
        val cached = cache.lookup(hash, kettleVer, scalaVer)
        val derived = cached.getOrElse {
          val out = File.createTempFile("kettle-derived-", ".jar")
          val args = Seq("-cp", tool.map(_.getAbsolutePath).mkString(java.io.File.pathSeparator),
            "dev.kettle.consumer.ConsumerMain", f.getAbsolutePath, out.getAbsolutePath) ++
            entries.map(_.data.getAbsolutePath)
          val exit = Fork.java(ForkOptions(), args)
          if (exit != 0) sys.error(s"ConsumerMain exited $exit deriving ${f.getName}")
          cache.store(hash, kettleVer, scalaVer, java.nio.file.Files.readAllBytes(out.toPath))
        }
        entry.put(sbt.Keys.moduleID.key, entry.get(sbt.Keys.moduleID.key).orNull) // preserve attrs if present
        Attributed.blank(derived) // the substituted classpath entry
      }
    }

  override lazy val projectSettings: Seq[Setting[_]] = Seq(
    ivyConfigurations += KettleTool,
    libraryDependencies += "dev.kettle" % "kettle-consumer" % kettleVersionConst % KettleTool.name,
    kettleToolClasspath := Classpaths.managedJars(KettleTool, classpathTypes.value, update.value).map(_.data),
    Compile / externalDependencyClasspath := substitute(
      (Compile / externalDependencyClasspath).value, kettleToolClasspath.value,
      scalaVersion.value, kettleVersionConst, kettleCache),
    Runtime / externalDependencyClasspath := substitute(
      (Runtime / externalDependencyClasspath).value, kettleToolClasspath.value,
      scalaVersion.value, kettleVersionConst, kettleCache),
  )
}
```
This is a *reasoned synthesis*, not a citation — it combines 26-02's measured `Fork.java`/hidden-config
code verbatim with Context7-verified `Classpaths`/`Attributed` API shapes and `kettle-consumer-support`'s
real public API. Treat the override's exact signature/error-handling as a planning-time draft to refine
during implementation, not a locked contract.

### The plugin's own classpath (closes ARCHITECTURE.md Open Question 2)

**What was open:** "sbt plugin's own classpath, for resolving `dev.kettle:kettle-consumer:<version>` as the
OUT-OF-PROCESS tool classpath — not measured in this pass... sbt plugins run on the build's OWN classpath
(unlike Gradle's clean `detachedConfiguration` separation)."

**Resolution, reasoned from measured evidence + sbt Settings architecture:**
`AutoPlugin.projectSettings` returns `Seq[Setting[_]]` — these are DATA (key/value pairs), evaluated when
sbt builds the Settings graph for whichever project(s) the plugin auto-triggers on (the *consumer's* root
project, since `trigger = allRequirements`). They are NOT settings of the plugin's own meta-build project
(`project/`, which resolves `addSbtPlugin(...)` coordinates via its own, separate `libraryDependencies`).
`kettleDerive`'s body (26-02, quoted above) passes `"dev.kettle.consumer.ConsumerMain"` to `Fork.java` as a
**String**, never `import dev.kettle.consumer.ConsumerMain`. Therefore `KettlePlugin.scala`'s own compiled
bytecode has ZERO static reference to any `dev.kettle.consumer.*`/`dev.kettle.mapper.*`/
`dev.kettle.tasty.emitter.*` class — the published `kettle-sbt-plugin` artifact's own POM never needs
`dev.kettle:kettle-consumer` as a real Maven `<dependency>` at all. The coordinate
(`"dev.kettle" % "kettle-consumer" % kettleVersionConst`) is carried purely as a `ModuleID` value inside a
`libraryDependencies` Setting scoped to the hidden `KettleTool` config — resolved by the CONSUMER's own
`update` task, using the CONSUMER's own resolvers/Ivy home, entirely independent of what's on the sbt
plugin's own meta-build classpath. This means:
- `kettle-consumer` (and ASM/`kotlin-metadata-jvm`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-model`/
  `kettle-metadata-frontend`) NEVER needs to be resolved at `addSbtPlugin(...)` time at all — it is resolved
  lazily, only when the CONSUMER project's own `update`/classpath tasks run, and only into the hidden config.
  It structurally cannot leak onto a neighboring plugin's meta-build classpath, because it was never there
  to begin with — a stronger guarantee than "isolated once resolved," closer to "never even fetched into
  that classloader's resolution scope."
- `kettle-consumer-support` is different and DOES need to be a real compile dependency of the plugin
  artifact, because `KotlinJarClassifier.carriesKotlinMetadata`/`.isKotlinRuntimeJar` and
  `DerivedJarCache.lookup`/`.store`/`.contentHash` are called DIRECTLY from inside the classpath-override
  task body (in-process — no fork needed for a zip-entry scan or a SHA-256 file hash, and forking those
  would add subprocess-startup latency to every single classpath resolution for no isolation benefit, since
  neither class touches ASM/`kotlin-metadata-jvm`/`tasty-core`). This DOES land `kettle-consumer-support` +
  its sole transitive (`kotlin-stdlib`) on the sbt plugin's own meta-build classpath, shared parent-first
  with other plugins (PITFALLS.md #2/#10) — an acceptable, deliberate exception, since `kotlin-stdlib` is not
  on SBT-03's denylist (`asm-`, `kotlin-metadata`, `kettle-consumer`, `kettle-metadata-frontend`,
  `kettle-tasty-emitter`, `kettle-mapper`, `kettle-model` — 26-SPIKE-VERDICT.md §1's FC-1.1 denylist) and
  carries no ASM/TASTY/kotlin-metadata code of its own.

**Confidence:** MEDIUM-HIGH. The reasoning is sound and Context7-verified for the `AutoPlugin`/`Settings`
mechanics, and directly grounded in 26-02's own measured, string-based `Fork.java` invocation style — but it
has NOT been re-measured with a genuinely `sbt publish`'d-then-`addSbtPlugin`'d artifact (every Phase 26
probe wrote settings inline into a scratch project's own `build.sbt`, never inside a separately compiled and
published plugin jar). **Recommend Phase 27's first or second plan include a real measurement**: publish
`kettle-sbt-plugin` for real, `addSbtPlugin` it from a separate scratch consumer, and re-run 26-02's own
FC-1.1/FC-1.2 denylist-scan checks (0 hits on `Compile`/`Runtime` fullClasspath) — cheap to add given the
harness already exists, and it is the one genuinely new architectural surface this phase introduces beyond
what 26-SPIKE-VERDICT.md already settled.

### Resolver injection (a new, previously undocumented requirement)

**What:** `dev.kettle:kettle-consumer`/`kettle-consumer-support` are not on Maven Central. For a bare
`addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % "0.1.0-SNAPSHOT")` line to work with NO other manual step
(SBT-01's explicit bar), TWO separate resolutions need a resolver pointing at wherever these are published:
(1) the plugin's OWN artifact (resolved by the meta-build from `project/plugins.sbt`'s own resolver chain —
this one is unavoidably a *second* line the consumer must add, `resolvers += ... at ...`, in
`project/plugins.sbt`, UNLESS `kettle-sbt-plugin` is on Central/a default resolver); (2) `kettle-consumer`
itself (resolved by the CONSUMER project's own `update` task into the hidden `KettleTool` config) — THIS one
the plugin CAN and SHOULD auto-inject via its own `projectSettings`
(`externalResolvers += "kettle-test-repo" at "<file-uri>"`, or better, `resolvers +=` appended non-destructively
rather than replacing the default chain — 26-01's own measured Gradle-analogue lesson, "a project-level
`repositories {}` block replaces rather than appends," likely has an sbt/Ivy analogue worth a quick check:
`externalResolvers :=` REPLACES, `resolvers +=` APPENDS — prefer `+=` for exactly this reason).

**Consequence for planning:** (1) is unavoidable for local dev/testing (`resolvers += "kettle-test-repo" at
file:///...` in the consumer's `project/plugins.sbt`) since `kettle-sbt-plugin` itself isn't on Central — this
is fine, matches Gradle's own `pluginManagement { repositories { maven(...) } }` precedent and is a one-time
CI/test-fixture concern, not a violation of SBT-01's bar (SBT-01's bar is about the CONSUMER's own build.sbt
having no extra Kettle-specific *setting*, not about test-fixture plumbing). (2) is the one Phase 27 MUST get
right in the plugin's own `projectSettings` — bake in `resolvers += "kettle-test-repo" at
"<path-to-build/kettle-test-repo>"` (or an env-var-overridable equivalent) so a real from-scratch consumer
project genuinely needs only the one `addSbtPlugin` line for SBT-01's own resolution needs.

### Real-directory vs. scratch-directory test topology (new harness capability needed)

**What's different from every Phase 26 probe:** `SbtScratchProject`'s four writers ALL emit source into a
JUnit `@TempDir` — throwaway, never a real checked-in module. Phase 27's plugin is different: it is a real,
committed `kettle-sbt-plugin/` directory that must be `sbt publish`ed for real before ANY scratch consumer
project can meaningfully `addSbtPlugin` it. This needs one new harness capability:
`ExternalLauncher.runSbt(projectDir = <repo-root>/kettle-sbt-plugin, ...)` — pointed at the REAL module
directory, not a `@TempDir` — running `publish` (or `publishLocal`) against `build/kettle-test-repo`, BEFORE
any of Phase 26's existing scratch-consumer machinery runs. `ExternalLauncher.runSbt`'s signature already
takes an arbitrary `projectDir: Path`, so this requires zero changes to `ExternalLauncher` itself — only a
new call site pointed at a real, not-a-`@TempDir` path. `SbtScratchProject.writeConsumerWithPlugin` (already
measured working in 26-03, currently used for the sbt-major cross-suffix negative control) is the closest
existing template for the CONSUMER half of this flow and should be reused/extended, not re-authored, for
SBT-01's own real acceptance test.

### Anti-Patterns to Avoid

- **Assuming `kettle-consumer`'s heavy transitives must be "isolated" on the plugin's own classpath the way
  Gradle isolates via `detachedConfiguration`:** they never need to be resolved into that classpath's
  resolution scope at all (see "The plugin's own classpath" above) — don't spend implementation effort
  trying to `compileOnly`/shade them away from a dependency declaration that should simply not exist.
- **Wiring only `Compile / externalDependencyClasspath`:** ARCHITECTURE.md Anti-Pattern 2, restated for sbt
  specifically — `Runtime` is an independent scope; SC1's explicit "BOTH" bar exists because of exactly this
  historical Gradle mistake (23-RESEARCH.md Q4), and the underlying cause (independent Ivy/Coursier
  resolution scopes) is general, not Gradle-specific.
- **Invoking `ConsumerMain` via sbt's `run` task instead of `Fork.java`:** PITFALLS.md #9 — the `run`-task
  classloader-sandbox trick is NOT process isolation; a `sys.exit` anywhere in `ConsumerMain`'s call graph
  would kill the whole sbt session. Already correctly avoided by the measured Phase 26 mechanism; just don't
  regress to the "faster, in-process" shortcut for speed later without re-auditing every code path first.
- **Publishing the derived jar back to the SAME stable file path on every regeneration:** PITFALLS.md #5
  (Zinc staleness false-negative) — always suffix the derived jar's output path/cache-slot with the input
  jar's own content hash (`DerivedJarCache` already does this by construction — use it, don't hand-roll a
  simpler path scheme that reintroduces the hazard).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Deciding whether a jar carries Kotlin `@Metadata` / is a Kotlin runtime jar | A second copy-pasted denylist/constant-pool scan in Scala | `dev.kettle.consumer.support.KotlinJarClassifier.carriesKotlinMetadata`/`.isKotlinRuntimeJar` | Verbatim-hoisted, tested (11 real hand-built-jar unit tests), and SHARE-01's whole reason to exist — a second copy WILL drift the moment the denylist needs a new entry (it already has once, 24-03). |
| Content-hash-keyed derived-jar caching | A hand-rolled `sbt.util.Tracked.inputChanged`/`FileInfo.hash`-based cache (STACK.md's pre-Phase-25 recommendation) | `dev.kettle.consumer.support.DerivedJarCache` | SBT-02's reworded text locks this in explicitly — sbt 2.x's native caching (which would have made a hand-rolled cache unnecessary) is out of scope; `DerivedJarCache` already exists, is tested (8 real `@TempDir` round-trip tests), and matches Gradle's exact `(jarContentHash, kettleVersion, scalaVersion)` key axes for cross-tool consistency. |
| Genuine subprocess isolation for `ConsumerMain` | A custom `ProcessBuilder`/`Runtime.exec` wrapper | `sbt.Fork.java(ForkOptions(), args)` | Already measured working (26-02); sbt's own built-in forking API, no extra dependency, exact exit-code-checking shape Gradle's `ExecOperations.javaexec` already established as this project's precedent. |
| Tool-classpath isolation from the consumer's own `Compile`/`Runtime` | A synthetic sub-project (`extraProjects`, the eed3si9n pattern PITFALLS.md #2 describes) | `config("kettle-tool").hide` + `Classpaths.managedJars(...)` | 26-SPIKE-VERDICT.md §1: `extraProjects needed: no` — Pattern 1 sufficed on the very first real measurement; building the heavier synthetic-subproject escalation would be solving an already-closed problem. |

**Key insight:** every one of these has ALREADY been built and measured by an earlier phase (25 or 26) —
Phase 27's actual new work is almost entirely wiring/packaging (AutoPlugin skeleton, override task,
publish/consume topology), not new algorithmic work. Resist the temptation to re-derive any of the above from
first principles inside `kettle-sbt-plugin`'s own source.

## Common Pitfalls

### Pitfall A: A bare `addSbtPlugin(...)` line silently fails to resolve `kettle-consumer` (resolver gap)
**What goes wrong:** SBT-01 requires "no other manual step," but `dev.kettle:kettle-consumer` isn't on
Central. If `KettlePlugin`'s `projectSettings` doesn't inject a resolver, the consumer's `update` task fails
to resolve the hidden `KettleTool` config the FIRST time it runs — a real, not hypothetical, gap this
research surfaces (not called out in CONTEXT.md or ARCHITECTURE.md).
**Why it happens:** sbt's default resolver chain (Central + whatever the project's own `resolvers` lists)
has no reason to know about `build/kettle-test-repo` unless something adds it.
**How to avoid:** `projectSettings` must include `resolvers += "kettle-test-repo" at "<file-uri>"` (or an
env-var/system-property-overridable equivalent so CI/tests can point it elsewhere without editing source),
using `+=` (append) not `:=` (replace) — mirrors 26-01's own measured Gradle-analogue lesson about
project-level `repositories {}` blocks silently dropping the default chain.
**Warning signs:** `sbt.librarymanagement.ResolveException` on the FIRST real `addSbtPlugin`-driven build of
a from-scratch consumer project that has no other Kettle-specific configuration.

### Pitfall B: Assuming the "inline `build.sbt` text" isolation measurement transfers unchanged to a published plugin, without checking WHY it transfers
**What goes wrong:** It IS expected to transfer (see "The plugin's own classpath" above) — but assuming this
without checking the underlying `AutoPlugin.projectSettings`-is-pure-data mechanism risks accidentally
introducing a real static reference to `dev.kettle.consumer.*` somewhere in `KettlePlugin.scala` (e.g. a
tempting refactor toward strongly-typed constants instead of a bare string for the main-class name), which
WOULD force `kettle-consumer` onto the plugin's own compile classpath and reintroduce the exact leak SBT-03
exists to prevent.
**Why it happens:** The measured-safe pattern (string-based `Fork.java` invocation) looks like an
implementation detail worth "cleaning up," but it is load-bearing for classpath isolation.
**How to avoid:** Keep the `ConsumerMain` main-class name and any `dev.kettle.consumer.*`/
`dev.kettle.mapper.*`/etc. references as plain strings passed to `Fork.java`'s `args`, never as Scala
imports/type references, anywhere in `kettle-sbt-plugin/src/main`.
**Warning signs:** A `checkConsumerSupportPurity`-style Gradle-side gate doesn't exist for the sbt module
(it can't — it's outside Gradle); the closest available check is inspecting the plugin's own resolved
compile classpath (`sbt show Compile / dependencyClasspath` inside `kettle-sbt-plugin/`'s own build) for
absence of `kettle-consumer`/ASM/`kotlin-metadata-jvm`/`tasty-core` — worth adding as an explicit assertion
in Phase 27's own test suite, the sbt-module analogue of `checkConsumerPurity`.

### Pitfall C: Version drift between the Gradle-built modules' version and the sbt plugin's own hardcoded version
**What goes wrong:** `kettle-sbt-plugin` lives outside the Gradle build (`settings.gradle.kts` doesn't
include it), so it cannot read `allprojects { version = "0.1.0-SNAPSHOT" }` automatically the way every
other module does — its `build.sbt`'s `version := "..."` and the `kettleVersionConst` string used to build
the `dev.kettle:kettle-consumer:$kettleVersionConst` dependency `ModuleID` must be kept in sync BY HAND (or
via a small generated-file mechanism) with the Gradle modules' own version.
**Why it happens:** No shared single source of truth crosses the Gradle/sbt build-tool boundary automatically
(unlike `KettleConsumerGradlePlugin`'s `kettle-version.properties` resource trick, which only works within
one Gradle-built jar).
**How to avoid:** Either hardcode the version string in exactly one place in `kettle-sbt-plugin`'s own
`build.sbt` with an explicit comment pointing back at root `build.gradle.kts`'s `allprojects` block as the
thing to keep it in sync with, or (nicer, optional) have `kettle-sbt-plugin`'s `build.sbt` read the version
from a small shared text file the root Gradle build also writes — not required by any SBT-0x requirement,
flag as a "Claude's Discretion"-shaped nice-to-have if time allows.
**Warning signs:** A stale `kettle-sbt-plugin` resolving a `kettle-consumer` coordinate that no longer exists
in `build/kettle-test-repo` after an unrelated Gradle-side version bump — would fail loudly
(`ResolveException`), not silently, so this is a low-severity but real annoyance pitfall, not a correctness
one.

### Pitfall D: Pinning the plugin's own `sbt.version` too low or too high
**What goes wrong:** sbt's own built-in `sbt.plugins.SbtPlugin` convenience AutoPlugin (Context7-verified,
`SbtPlugin.scala`) defaults real plugin authors toward `pluginCrossBuild / sbtVersion := "1.5.8"` for maximal
binary-compatibility reach across the whole 1.x line — but 26-SPIKE-VERDICT.md's own measured LOCK is
"floor ~1.10.x" (i.e., 1.10.7 was the actual version measured working, not 1.5.8). Blindly copying sbt's own
convention-plugin default without checking whether `Fork`/`ForkOptions`/`externalDependencyClasspath`'s exact
API shape used in the measured code is stable back to 1.5.8 risks either (a) a compile failure against an
older sbt API, or (b) a false sense of "wider compatibility" than was ever actually tested.
**Why it happens:** Two different, both-plausible-looking "the right floor" numbers exist — sbt's own
ecosystem convention (1.5.8) vs. this project's own measured-working version (1.10.7).
**How to avoid:** Pin `kettle-sbt-plugin`'s own `project/build.properties` to `sbt.version=1.10.7` (matching
what 26-SPIKE-VERDICT.md actually measured working), not sbt's own generic convention default — widen the
floor later, deliberately, only if a real compatibility need surfaces and can be re-measured.
**Warning signs:** N/A at write time — this is a scoping decision to get right up front, not a bug to detect
later.

## Code Examples

### `kettle-consumer-support` API surface the plugin calls directly (unmodified, verified callable from Scala)

```kotlin
// Source: kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt
object KotlinJarClassifier {
    fun carriesKotlinMetadata(jar: File): Boolean
    fun isKotlinRuntimeJar(jar: File): Boolean
}

// Source: kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/DerivedJarCache.kt
class DerivedJarCache(private val cacheRoot: File) {
    fun lookup(jarContentHash: String, kettleVersion: String, scalaVersion: String): File?
    fun store(jarContentHash: String, kettleVersion: String, scalaVersion: String, derivedJarBytes: ByteArray): File
    companion object {
        fun contentHash(jar: File): String
        fun defaultCacheRoot(): File // <user.home>/.kettle/consumer-cache
    }
}
```
Both are `object`/`class` with plain-JVM-type signatures (`java.io.File`, `String`, `ByteArray`) — zero
Kotlin-only idioms (no default-parameter-heavy overloads requiring `@JvmOverloads`, no `suspend`, no
extension-function-only entry points) that would create Scala-interop friction. Callable from
`KettleClasspathOverride.scala` exactly as shown in Architecture Patterns' Pattern 2 example above, with
ordinary Scala `new DerivedJarCache(cacheRootFile)` / `KotlinJarClassifier.carriesKotlinMetadata(file)` calls.
Recommend `DerivedJarCache.defaultCacheRoot()` (`~/.kettle/consumer-cache`) as the plugin's own default cache
root — consistent with the shared, cross-tool-reusable design SHARE-02 intended — with tests overriding it
via a system property to a per-test-run isolation directory (mirroring `ExternalLauncher`'s existing
per-run-isolation discipline, PITFALLS.md #11).

### Arrow validation shape (SBT-04, mirrors 26-03's `writeConsumerWithPlugin` + v1.2's `ArrowTransformAcceptanceTest`)

```scala
// project/plugins.sbt (scratch consumer, real published io.arrow-kt:arrow-core resolved from Central,
// zero Kettle involvement in Arrow's own build)
resolvers += "kettle-test-repo" at "<file-uri-to-build/kettle-test-repo>"
addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % "0.1.0-SNAPSHOT")

// build.sbt
ThisBuild / scalaVersion := "3.8.4"
libraryDependencies += "io.arrow-kt" % "arrow-core-jvm" % "<current Arrow version>"

// src/main/scala/probe/ArrowProbe.scala -- real Either/Option/extension-function usage, executed on a
// real JVM (never .compile().success alone -- rung-3 evidence, matching CVALID-01's own bar)
```
The exact Arrow coordinate/version and the precise Either/Option-using assertion body should mirror
`ArrowTransformAcceptanceTest`'s own v1.2 Gradle precedent (`kettle-gradle-plugin/src/test/...`) — read that
file directly during implementation planning for the exact API surface already proven to exercise Arrow's
derived TASTY meaningfully; not re-derived here since it's out of this research's scope (delivery
correctness only, per SBT-04's own text, not re-validating Kotlin-fidelity).

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|---|---|---|---|
| STACK.md's pre-spike suggestion: `scala.sys.process.Process` for out-of-process invocation | `sbt.Fork.java(ForkOptions(), args)` | 26-02 (2026-09-07), measured | Both are genuine forks; use `Fork.java` since it's what's actually cited/working in this repo's own evidence — avoids an untested variant. |
| ARCHITECTURE.md's pre-spike sketch: a dedicated `KettleOnDiskCache.scala` inside the sbt module | `DerivedJarCache` (Phase 25, `kettle-consumer-support`) | Phase 25 (2026-09-07) | No new cache code needed in `kettle-sbt-plugin` at all — SBT-02's reworded text already reflects this. |
| STACK.md's pre-spike guess: sbt-2.x-requested cross-suffix `_3_2.0` | Measured: `_sbt2_3` | 26-03 (2026-09-07) | Irrelevant to Phase 27 directly (sbt 2.x is out of scope) but a reminder that documentation-stage research in this milestone's own earlier files has already been superseded once by real measurement — treat STACK.md/ARCHITECTURE.md as secondary to 26-SPIKE-VERDICT.md wherever the two conflict. |

**Deprecated/outdated:** ARCHITECTURE.md's `extraProjects` (Pattern 2, the eed3si9n synthetic-subproject
escalation) — explicitly NOT needed per 26-SPIKE-VERDICT.md §1 (`extraProjects needed: no`). Do not build it.

## Open Questions

1. **Does the "plugin's own classpath is safe by construction" reasoning (this research's central finding)
   actually hold once genuinely measured?**
   - What we know: sbt's `AutoPlugin.projectSettings`/`Settings` architecture (Context7-verified) and 26-02's
     own string-based `Fork.java` invocation together strongly imply it does.
   - What's unclear: no Phase 26 probe ever published-then-`addSbtPlugin`'d anything — this exact code path
     (settings loaded from a separately compiled, cross-versioned, published jar rather than inline
     `build.sbt` text) has never been run for real in this repo.
   - Recommendation: budget one plan (or one task within an early plan) to do exactly this — publish
     `kettle-sbt-plugin` for real, consume it via `addSbtPlugin` from a fresh scratch project, re-run
     26-02's own FC-1.1-style denylist scan. Cheap given the harness mostly already exists; closes the one
     real gap this research leaves open.

2. **Exact resolver-injection mechanics — `resolvers +=` vs. baking a repo INTO the published POM's own
   `<repositories>` section vs. an env-var override hook.**
   - What we know: `resolvers +=` (append) is safer than `externalResolvers :=` (replace, per 26-01's
     analogous Gradle lesson about project-level `repositories {}` blocks).
   - What's unclear: whether sbt's own dependency-resolution honors a POM's `<repositories>` block for a
     `libraryDependencies`-declared coordinate the way Maven itself would (Ivy/Coursier support for
     POM-embedded repositories is inconsistent across tools and versions) — if it does, that might be an
     even cleaner mechanism than an explicit `resolvers +=` setting.
   - Recommendation: default to the explicit `resolvers +=` setting (known-safe, matches the measured Phase
     26 pattern for `writeConsumerWithPlugin`'s own `project/plugins.sbt` resolver addition) unless
     implementation time allows testing the POM-repositories alternative.

3. **Whether the hostile-neighbor negative control (SBT-03) needs its own hostile-plugin fixture at the
   PLUGIN level (a second real global plugin declared alongside a published `kettle-sbt-plugin`) or can
   reuse 26-02's `SbtHostileNeighborProbeTest` fixture verbatim.**
   - What we know: 26-02's fixture already proves a real, provably-loaded conflicting `asm-7.0` global
     plugin dependency doesn't affect the isolation mechanism when the code is inline.
   - What's unclear: whether the SAME fixture, run against a published-and-`addSbtPlugin`'d
     `kettle-sbt-plugin` instead of inline `build.sbt` text, needs any adaptation.
   - Recommendation: extend `SbtHostileNeighborProbeTest`'s existing shape rather than writing a new one from
     scratch — the hostile-plugin-installation half of the fixture is orthogonal to whether the Kettle side
     is inline text or a published plugin.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 (Jupiter), same as every Phase 26 spike test — real subprocess `sbt`/`Fork.java` invocations, no mocking |
| Config file | `kettle-gradle-plugin/build.gradle.kts`'s existing `tasks.test` block (already wires `kettle.sbtLauncher`, `kettle.spikeEvidence.dir`, `kettle.consumerTool.classpath` system properties) — extend, don't replace |
| Quick run command | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.KettleSbtPlugin*"` (new test classes, naming TBD at plan time) |
| Full suite command | `./gradlew :kettle-gradle-plugin:test --rerun` (matches Phase 26's own phase-gate discipline: forced-fresh, sequential, never parallel with another Gradle build) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| SBT-01 | Bare `addSbtPlugin(...)` line substitutes BOTH `Compile`/`Runtime` classpaths, inspecting actual resolved contents | integration (real sbt subprocess) | `./gradlew :kettle-gradle-plugin:test --tests "*SbtPluginSubstitutionTest*"` | ❌ Wave 0/1 — new test class, extends `SbtScratchProject`/`ExternalLauncher` |
| SBT-02 | Second consecutive real `sbt` invocation is a cache no-op (log/timestamp-based proof, not wall-clock alone) | integration (two real subprocess sbt invocations) | `./gradlew :kettle-gradle-plugin:test --tests "*SbtPluginCacheNoOpTest*"` | ❌ Wave 0/1 — new; extends `ExternalLauncher.runSbt` called twice against the same scratch dir |
| SBT-03 | Hostile-neighbor classpath purity + genuine-fork proof, against a PUBLISHED plugin | integration (real subprocess, real hostile global plugin) | `./gradlew :kettle-gradle-plugin:test --tests "*SbtPluginHostileNeighborTest*"` | ❌ Wave 0/1 — extends `SbtHostileNeighborProbeTest`'s pattern |
| SBT-04 | Real published Arrow, real JVM execution, via ONLY the new plugin | integration (real subprocess, real Central resolution) | `./gradlew :kettle-gradle-plugin:test --tests "*SbtPluginArrowValidationTest*"` | ❌ Wave 0/1 — mirrors `ArrowTransformAcceptanceTest`'s v1.2 shape |

### Sampling Rate
- **Per task commit:** targeted `--tests` run for the class(es) touched by that task
- **Per wave merge:** `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"` (the full
  spike/production sbt-delivery test set), matching Phase 26's own phase-gate pattern
- **Phase gate:** `./gradlew :kettle-gradle-plugin:test --rerun` (full module suite, forced fresh) before
  `/gsd:verify-work`, run STRICTLY SEQUENTIALLY per Phase 26's own established discipline (never concurrent
  with another Gradle/sbt build — coursier/Ivy cache and sbt boot-directory contention, PITFALLS.md #8/#11)

### Wave 0 Gaps
- [ ] `kettle-sbt-plugin/build.sbt` + `project/build.properties` + `project/plugins.sbt` +
      `src/main/scala/dev/kettle/sbt/KettlePlugin.scala` — the real module itself; nothing exists yet
- [ ] A new `ExternalLauncher`/`SbtScratchProject` call-site capability: running `sbt publish` against the
      REAL `kettle-sbt-plugin/` directory (not a `@TempDir`) — no code change needed to `ExternalLauncher`
      itself (its `runSbt(projectDir: Path, ...)` signature already accepts any path), just a new test
      fixture using it against a real path
- [ ] New JUnit test classes (`SbtPluginSubstitutionTest`, `SbtPluginCacheNoOpTest`,
      `SbtPluginHostileNeighborTest`, `SbtPluginArrowValidationTest` — exact naming a planning-time call) —
      none exist yet
- [ ] A `kettle-sbt-plugin`-local `checkPluginClasspathPurity`-equivalent assertion (Pitfall B) — no
      Gradle-side gate can cover a non-Gradle module; needs a dedicated `sbt show Compile / dependencyClasspath`-based
      check inside the new test suite

## Sources

### Primary (HIGH confidence)
- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` — sections 1, 2, 4 (measured PASS on isolation, CONFIRMED sbt 1.x lock, requirement-scoping re-check); read directly, cited verbatim throughout.
- `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-02-*.txt`, `26-03-*.txt` — real measured classpath dumps, cross-suffix resolution, hostile-neighbor outcome; read directly.
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/{ExternalLauncher,SbtScratchProject,LocalMavenRepoFixture}.kt` — the Phase 26 harness, read directly; `writeIsolationProbe`'s emitted `build.sbt` text quoted verbatim in this document's Architecture Patterns section.
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/ConsumerMain.kt`, `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/{KotlinJarClassifier,DerivedJarCache}.kt` — read directly; the frozen CLI contract and the shared support API this phase wraps/calls.
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/{KettleConsumerGradlePlugin,consumer/KettleDerivedJarTransform}.kt` — the shipped Gradle reference, read directly, used for structural (not code) comparison.
- `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `kettle-consumer-support/build.gradle.kts`, `kettle-consumer/build.gradle.kts` — read directly for exact current versions (Kotlin 2.4.0, ASM 9.10.1, kotlin-metadata-jvm 2.4.0, tasty-core 3.8.4, Scala matrix 3.3.8/3.8.4, Kettle version 0.1.0-SNAPSHOT) and the `kettleTestRepoDir`/`publishableModules` publishing topology this phase's own dev-loop must interoperate with.
- Context7 `/sbt/sbt` — `sbt.plugins.SbtPlugin`'s own `pluginCrossBuild`/`sbtVersion` convention (informs Pitfall D), `sbtPluginExtra`'s exact cross-suffix logic (`_2.12_1.0` for 1.x, `sbt<N>_` prefix for 2.x — corroborates 26-SPIKE-VERDICT.md's measured finding independently), `AutoPlugin`/`projectSettings` selection semantics, `Act.scala`'s scope-delegation notes (informs the `externalDependencyClasspath`-override-propagates-downstream reasoning).

### Secondary (MEDIUM confidence)
- `.planning/research/ARCHITECTURE.md`, `STACK.md`, `PITFALLS.md` (v1.3 domain research, 2026-09-06) — read directly; secondary to 26-SPIKE-VERDICT.md wherever the two conflict (noted explicitly in "State of the Art" above), still authoritative for anything the verdict didn't itself measure (e.g. `Classpaths.concat`'s general propagation behavior, PITFALLS.md's `sys.exit`/`run`-task hazard).

### Tertiary (LOW confidence)
- None used directly as a load-bearing claim in this document — every claim traces to either a measured Phase 25/26 artifact, a directly-read repo file, or a Context7-verified sbt API shape.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — every version transcribed directly from this repo's own `gradle.properties`/
  `gradle/libs.versions.toml`/26-SPIKE-VERDICT.md, no external lookup needed.
- Architecture (substitution mechanism itself): HIGH — 26-SPIKE-VERDICT.md §1, measured PASS.
- Architecture (plugin's-own-classpath / publish-consume topology): MEDIUM — reasoned from measured evidence
  + Context7-verified sbt semantics, explicitly flagged as the one gap needing a real measurement early in
  Phase 27's own execution (Open Question 1).
- Pitfalls: MEDIUM-HIGH — Pitfalls A/C/D are this research's own new findings (not previously documented
  anywhere in CONTEXT.md/ARCHITECTURE.md/PITFALLS.md), reasoned carefully but not yet measured; Pitfall B is
  a direct corollary of the HIGH-confidence "plugin's own classpath" finding.

**Research date:** 2026-09-07
**Valid until:** No fixed expiry — this phase builds directly on a LOCKED, measured verdict (26-SPIKE-VERDICT.md)
that does not go stale on its own terms. Re-verify only if sbt 1.x's own patch-level API shape changes
materially before implementation begins (unlikely within a normal planning-to-implementation window).

---
*Research for: Phase 27 - sbt Delivery*
*Researched: 2026-09-07*
