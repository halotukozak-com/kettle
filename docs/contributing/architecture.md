# Architecture

The internals of the shared pipeline: the stages and their modules, caching, per-build-tool classpath substitution,
scope locks and the version matrix. For what Kettle does and the three generation paths, read
[`../guide/overview.md`](../guide/overview.md) first.

See also: [`modules.md`](modules.md) (module-by-module reference), [`tasty-version-target.md`](tasty-version-target.md),
[`version-configuration.md`](version-configuration.md), [`ci.md`](ci.md).

## The shared pipeline in detail

| Stage | Module | Input | Output |
|---|---|---|---|
| Extraction | `kettle-compiler-plugin` (`IrModuleExtractor`) or `kettle-metadata-frontend` (`MetadataModuleExtractor`) | Kotlin IR, or `.class` + `@Metadata` | `KModule` (`kettle-model`) |
| Mapping | `kettle-mapper` (`KotlinToScala3Mapper`) | `KModule` | Scala 3 tree model (`kettle-model`'s `Scala3Tree.kt`) + `UnsupportedFeature` list |
| Emission | `kettle-tasty-emitter` (`Scala3TastyEmitter`) | Scala 3 tree model | `.tasty` bytes on disk |
| Runtime backing | `kettle-tasty-emitter` (`RuntimeBackingPass` / `TastyAttributionPass`, `classfile/*RuntimeBacking.kt`) | the same `.class` files kotlinc/the derived-jar copy already has | patched `.class` bytes (TASTy attribute attached; synthetic forwarders for case-class accessors, operator aliases, module facades, etc.) |

Two structural facts worth calling out because they explain a lot of the source layout:

- **Method bodies are never translated.** Kettle emits a body-less `DEFDEF` for ordinary methods — TASTy
  drives the caller's *typechecking*, but real execution dispatches to kotlinc's own already-correct
  compiled bytecode at runtime (`kettle-model/src/main/kotlin/halotukozak/kettle/model/scala3/Scala3Tree.kt`'s
  `Scala3DefDef` KDoc). There is no expression/statement IR-to-TASTy translator, and none is planned; this
  is a deliberate scope decision, not a placeholder.
- **"Runtime backing" is a second, separate pass from TASTy emission.** TASTy only affects what `scalac`
  *sees at compile time*. A Scala 3 case-class `copy()`/`unapply`, a module's `MODULE$` field, an operator
  alias (`+` calling through to `plus`) — every one of these needs a real, callable JVM member that kotlinc
  itself never generates, because kotlinc had no reason to produce Scala's shapes. `RuntimeBackingPass`
  patches those in directly, driven by a `RuntimeBackingSpec` computed from the same mapped model.

## Caching (`DerivedJarCache`)

`kettle-consumer-support`'s `DerivedJarCache` is a keyed, content-hash-addressed on-disk cache:

```
(jarContentHash, kettleVersion, scalaVersion) → derivedJarPath
```

- `jarContentHash` is the SHA-256 of the *original* (un-derived) jar's full bytes.
- Entries live at `<cacheRoot>/<hash>-<kettleVersion>-<scalaVersion>.jar`.
- Writes are temp-file-then-`ATOMIC_MOVE`, so a crash mid-write can never leave a file `lookup()` would
  treat as a hit.
- Default root: `<user.home>/.kettle/consumer-cache`, overridable by the caller (each build-tool
  integration exposes its own override — see `usage.md`).

The sbt and Mill delivery layers both use this cache. The Gradle consumer path does **not**: Gradle's own
`@CacheableTransform` + `PathSensitivity.NONE` + `@Input`-annotated `kettleVersion`/`scalaVersion`
parameters already give an equivalent, better-integrated cache keyed on the identical three axes, and there
was no duplicate cache-key logic in the Gradle transform to extract. Mill layers its own task cache on top:
a derived entry is a `.dest`-rooted `PathRef`, so a second consecutive Mill build short-circuits one level
above `DerivedJarCache`'s own per-artifact hit.

`kettle-consumer-support` also holds `KotlinJarClassifier` — the jar-classification logic (below) — shared
by every delivery layer.

## Classpath substitution, per build tool

Every delivery layer is a thin, tool-native adapter in front of the same `kettle-consumer` headless CLI
contract (`ConsumerMain <plainJar> <outJar> [classpathRoot...]`), invoked **out-of-process** in every case —
never in-process — so `kettle-consumer`'s own tool dependencies (ASM, `kotlin-metadata-jvm`) never leak onto
the host build's classpath or a neighboring plugin's classpath.

### Classification (shared, `KotlinJarClassifier`)

Before anything is derived, every jar on a substitution-eligible classpath is classified:

1. **`isKotlinRuntimeJar`** — a three-signal denylist (filename prefix, e.g. `kotlin-stdlib*`; a
   `Kotlin-Runtime-Component:` manifest line; a `META-INF/kotlin-stdlib*.kotlin_module` entry). Kotlin
   runtime jars (stdlib and friends) *do* carry `@Metadata` and *are* multi-release jars, so without this
   check running first they would be wrongly sent through derivation. Matched jars pass through byte-
   unchanged — Scala consumes them as ordinary Java interop (`kotlin.jvm.internal.Intrinsics`, etc.).
2. **`carriesKotlinMetadata`** — a jar with no `@Metadata`-referencing `.class` entry has nothing to derive
   (a plain Java library, or `scala3-library_3`/`scala-library` incidentally on the same classpath); passed
   through unchanged.
3. Anything else is sent to `ConsumerMain` for derivation, and the result substitutes the original entry.

### Gradle (`kettle-gradle-plugin`, `com.halotukozak.kettle.consumer` plugin)

An **artifact transform** (`KettleDerivedJarTransform`, `@CacheableTransform`), registered against a
dedicated `halotukozak.kettle.derived` boolean attribute — deliberately not a same-value `jar`→`jar` `artifactType`
self-transform, which Gradle's variant selection was measured to never fire for (it always prefers the
zero-length untransformed match when requested/natural attribute values are identical). `com.halotukozak.kettle.consumer`
requests `halotukozak.kettle.derived = true` on **both** `compileClasspath` and `runtimeClasspath` independently —
each `Configuration` has its own requested-attribute set; one does not propagate to the other, so both must
be wired explicitly. The transform shells out to `ConsumerMain` via Gradle's `ExecOperations` (`javaexec`),
never in-process.

### sbt (`kettle-sbt-plugin`, `KettlePlugin`/`KettleClasspathOverride`)

An `AutoPlugin` (`trigger = allRequirements`, so one `addSbtPlugin(...)` line is the entire consumer-side
setup). Isolation uses a **hidden Ivy configuration** — `config("kettle-tool").hide` — that nothing on
`Compile`/`Runtime` extends; `com.halotukozak:kettle-consumer` resolves only into that hidden scope. Derivation
runs via `sbt.Fork.java`, a genuine subprocess invocation of `ConsumerMain`, never sbt's in-process `run`-task
sandbox (which shares the sbt session's own JVM and would leak the tool dependencies right back in).

The measured, load-bearing detail: the *correct* override point is `config / managedClasspath`, not
`config / dependencyClasspath`. The first override attempt (overriding `dependencyClasspath`) loaded without
a cyclic-reference error and correctly fed `compile` — but `sbt run`'s forked-JVM classpath is built from a
*different* task pair (`fullClasspathAsJars` → `dependencyClasspathAsJars`) that reads
`externalDependencyClasspath`/`managedClasspath` directly, bypassing `dependencyClasspath` entirely. A real
`sbt run` failed with `NoClassDefFoundError` against the still-unsubstituted plain jar even though the
preceding `compile` in the same invocation had already substituted correctly. Overriding `managedClasspath`
instead — the common input both task chains are built from — fixed `compile`, `run`, and `test` with one
non-cyclic override point.

sbt 1.x and 2.x are both supported — see "Scope locks" below.

### Mill (`kettle-mill-plugin`, `KettleModule`/`KettleClasspathOverride`)

A `ScalaModule` mixin trait. `KettleModule` overrides both `compileClasspath` and `runClasspath` — Mill
resolves those independently, the same both-scopes lesson the Gradle and sbt layers each learned. Each
resolved entry is classified, looked up in `DerivedJarCache`, and on a miss derived by an out-of-process
fork of `ConsumerMain` — a genuine subprocess, which matters here because Mill runs a persistent daemon that
would otherwise share its JVM. Derived entries are returned as `.dest`-rooted `PathRef`s, so Mill's own task
cache makes a repeat build a no-op. Targets Mill 1.1.10; a Mill plugin carries one cross-suffix per Mill
major line (`_mill1`), notably simpler than sbt's per-minor `_2.12_1.0` and `_sbt2_3` conventions.

### scala-cli — redirect only, by architecture

scala-cli exposes **no post-resolution extension point of any kind**, so there is no place between
dependency resolution and compilation for a delivery layer to hook — the exact point every other layer uses.
Kettle ships no scala-cli plugin and will not. The supported answer is `scala-cli export --sbt` (or
`export --mill`) followed by the corresponding plugin above. Both redirects are exercised end to end on
every test run by real harnesses (`ScalaCliExportSbtTest`, `ScalaCliExportMillTest`), each driving a real
export, a real sbt/Mill compile, and a real forked-JVM run against a TASTy-only Kotlin construct. The exact
per-export edits are in [`usage.md`](../guide/usage.md).

### Anti-patterns measured and avoided

Two mistakes were made once, in the first (Gradle) delivery layer, and are now avoided by construction in
every later delivery layer:

1. **Wiring only one classpath scope.** A Kotlin dependency is typically needed on both `compileClasspath`/
   `Compile` (typechecking) and `runtimeClasspath`/`Runtime` (execution); each build tool tracks these as
   genuinely independent resolution graphs, so a substitution mechanism wired to only one silently leaves
   the other serving the original, un-derived jar.
2. **Deriving via an in-process shortcut.** Any build-tool mechanism that runs `ConsumerMain`'s logic inside
   the host build's own JVM (a same-JVM library call, or a task-runner sandbox that still shares the host
   classloader) reintroduces the exact tool-dependency leak out-of-process invocation exists to prevent.
   Every shipped delivery layer's test suite includes a hostile-neighboring-plugin negative control proving
   this holds even against an adversarial classpath.

## Scope locks

Two build-tool-specific facts shape every delivery layer:

- **sbt 1.x and sbt 2.x plugin artifacts are mutually incompatible** — a real published sbt-1.x plugin
  (cross-suffixed `_2.12_1.0`) fails to resolve under a real sbt 2.x consumer, which requests a different
  cross-suffix (`_sbt2_3`) entirely. Kettle supports **both lines** from one source tree: sbt 1.x builds
  against Scala 2.12 (`_2.12_1.0`), sbt 2.x against Scala 3 (`_sbt2_3`), each published with its own launcher.
  The few APIs that differ (classpath entries are virtual file refs in sbt 2.x, `managedJars` takes a
  `FileConverter`, tasks that fork or return files must opt out of sbt 2's task caching) sit behind
  `SbtCompat` in `src/main/scala-2.12` and `src/main/scala-3`; `KettlePlugin` and `KettleClasspathOverride` are shared.
- **A single "GAV-identical shadow Maven repository" substitution mechanism — publishing the derived jar
  under the exact same `group:artifact:version` as the original, so one mechanism could in principle serve
  sbt/Mill/scala-cli identically — is a NO-GO.** A real scratch probe against sbt showed it wins on
  a clean, cold cache, but coursier's per-coordinate caching means a warm cache (the realistic case for any
  repeat build) keeps resolving the *original* jar even after the shadow repo is added, and coursier's
  checksum verification hard-fails outright if the shadow jar's checksum doesn't match the original's
  published one. Every delivery layer therefore implements its own classpath-task/target override
  (Gradle's artifact transform, sbt's `managedClasspath` override, Mill's `PathRef`-returning task
  override) rather than sharing one substitution mechanism.

## Version matrix

Kettle's own toolchain and Scala 3 test-matrix versions are configurable Gradle properties, not hardcoded —
see [`version-configuration.md`](version-configuration.md) for the full mechanism and override flags, and
[`tasty-version-target.md`](tasty-version-target.md) for which TASTy version is emitted and why (28.3-0, the
version stamped by Scala 3.3.8, chosen to maximize downstream `scalac` compatibility via TASTy's
backward-compatible minor-version scheme).
