# Kettle

Kettle generates Scala 3 TASTy from Kotlin JVM libraries, so a Scala 3 project can depend on Kotlin code and have
`scalac` typecheck it directly.

## What it is and why

A Scala 3 project that depends on a Kotlin library normally sees it through Java interop. Kettle instead emits the
TASTy (Scala 3's typed-AST format) for the Kotlin declarations, so Scala sees real case classes with
`copy`/`unapply`, exhaustive `match` over sealed hierarchies, extension-method dot-syntax, and named and default
arguments. There are two ways in:

- **Author-side**: you build the Kotlin library and apply Kettle's Kotlin compiler plugin in its Gradle build. The
  TASTy is baked into the jar; consumers need nothing from Kettle.
- **Consumer-side**: you depend on an already-published, plain Kotlin jar. Your Gradle, sbt or Mill build
  substitutes a Kettle-derived jar for it, with no cooperation from the library author.

Both paths share one pipeline: Kotlin extraction, `kettle-model` IR, `kettle-mapper`, Scala 3 tree model,
`kettle-tasty-emitter`, `.tasty` bytes. See [how it works](docs/guide/overview.md).

## 5-minute example

Prerequisites: JDK 21 and [scala-cli](https://scala-cli.virtuslab.org/install). From a checkout of this
repository:

```bash
cd examples/feature-showcase && ./run.sh
```

The script builds Kettle, compiles a small Kotlin library with the Kettle compiler plugin, and runs a Scala 3
program against it. A measured run took about 50 seconds with warm caches (roughly 70 seconds cold, plus
dependency downloads). The start of the output:

```text
=== Core Shapes ===
p1 = Point(3, 4), as case class toString: Point(x=3, y=4)
p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)
  Hello, Ada!
  Good day, Dr. Ada.
  Good day, Mx. Ada.
describePoint(p1) = Point(3, 4)
defaultOrigin = Point(x=0, y=0)
p1.manhattanDistanceTo(defaultOrigin) = 7
Registry.describe(a circle) = registry: circle, Registry.count() = 1
counter.value = 10 [written from Scala], counter.increment() = 11, counter.value = 11
  circle -> circle, area = 12.566370614359172
  rectangle -> rectangle, area = 12.0
  triangle -> triangle, area = 15.0
Direction.values.length = 4
```

The full output has more sections and ends with `Done.`; two lines print object identity hashes that differ on
every run. The Kotlin sources are in [`examples/feature-showcase/kotlin-lib`](examples/feature-showcase/kotlin-lib)
and the Scala program is [`examples/feature-showcase/scala-consumer/Main.scala`](examples/feature-showcase/scala-consumer/Main.scala).

## Install

No Kettle artifact is available from a package repository yet. Build them from a checkout: `run.sh` above runs the
Gradle `publishAllPublicationsToKettleTestRepoRepository` task of each module it needs, which puts them in
`build/kettle-test-repo` inside the checkout. The coordinates used by the build files today:

- Group `com.halotukozak`, version `0.1.0-SNAPSHOT`.
- Gradle plugins: `com.halotukozak.kettle` (author-side) and `com.halotukozak.kettle.consumer` (consumer-side).
- sbt plugin: `addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "1.0.0")`.
- Mill: `kettle-mill-plugin`; the build snippet is in the [usage guide](docs/guide/usage.md).

Per-build-tool setup is in the [usage guide](docs/guide/usage.md).

## Supported versions

Kettle's own build uses one Kotlin version; each older Kotlin line is tested through a fixed representative
patch release.

| Kotlin line | Kind | Scala 3 versions | Consumer-side (derive from a published jar) | Author-side compiler plugin |
|---|---|---|---|---|
| `1.9.25` | representative line (1.9.x) | `3.9.0` | tested: all seven construct categories | tested in this repository via kctfork `0.4.1`: 596 run, 0 failures, 57 not applicable (construct absent on this line), nothing not supported, 2 files not applicable (API absent, not compiled); not yet published, see below |
| `2.0.21` | representative line (2.0.x) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.6.0`: 593 run, 0 failures, 57 not applicable (construct absent on this line), 3 not supported (K1 behavioural), 2 files not applicable (API absent, not compiled); not yet published |
| `2.1.21` | representative line (2.1.x) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.7.1`: 598 run, 65 not applicable (construct absent on this line), 3 not supported (K1 behavioural), 0 files not compiled; not yet published |
| `2.2.21` | representative line (2.2.x) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.9.0`, with `-Xcontext-parameters` passed: 629 run, 1 not applicable (construct absent on this line), 3 not supported (K1 behavioural), 33 not supported (the pinned Arrow source's `holdsIn` contract needs a compiler flag the harness does not thread), 0 files not compiled; not yet published |
| `2.3.21` | representative line (2.3.x) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.12.1` (bundles 2.3.0, forced to the exact `2.3.21` patch), with `-Xcontext-parameters` passed: 665 run, 1 not applicable (construct absent on this line), 0 files not compiled; not yet published |
| `2.4.21` | representative line (2.4.x) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.14.0` (forced to the exact `2.4.21` patch): 666 run, nothing not applicable, nothing not supported, 0 files not compiled; not yet published |
| `2.5.0-Beta2` | current line (Kettle's own build version) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.14.0`: full suite (666), nothing not applicable, nothing not supported; published (see the in-process compiler note below) |

The Scala 3 legs are `3.3.9` (TASTy floor), `3.9.0` (LTS) and `3-next` (newest release above the LTS). The table's
Scala column and the meaning of each cell are in [COMPATIBILITY](docs/COMPATIBILITY.md).

## Status and limits

Kettle is under active development. Both delivery paths are implemented and validated against real published
libraries, including Arrow ([details](docs/COMPATIBILITY.md#real-world-validation)). It does not translate every
Kotlin construct: unsupported ones are refused with a diagnostic. What works is listed in [features](docs/guide/features.md); what does not, and why, is in
[unsupported features](docs/guide/unsupported-constructs.md).

## Documentation

User guide:

- [Features](docs/guide/features.md): what Kettle supports, fully or in part.
- [Unsupported features](docs/guide/unsupported-constructs.md): what Kettle refuses to translate, why, and what it would take to lift each refusal.
- [How it works](docs/guide/overview.md): how Kettle turns a Kotlin JVM library into TASTy a Scala 3 compiler reads natively.
- [Usage](docs/guide/usage.md): adoption guide per build tool, plus configuration and troubleshooting.
- [Runtime](docs/guide/runtime.md): the three small Scala artifacts some Kotlin features need on the classpath.
- [Compatibility](docs/COMPATIBILITY.md): which Kotlin and Scala 3 versions are tested.

For contributors:

- [Architecture](docs/contributing/architecture.md): the pipeline stage by stage, caching and classpath substitution.
- [Modules](docs/contributing/modules.md): every module, its responsibility and its dependency rules.
- [Publishing](docs/contributing/publishing.md): the Maven coordinates of every artifact and plugin.
- [CI](docs/contributing/ci.md): what the workflow runs and when.
- [Test pins](docs/contributing/test-pins.md): tests that lock behaviour which is not the target.
- [TASTy version target](docs/contributing/tasty-version-target.md): the TASTy version Kettle emits.
- [Version configuration](docs/contributing/version-configuration.md): the Kotlin and Scala 3 versions the repository builds against.
- [Showcase examples](examples/feature-showcase/README.md)

Licensed under Apache License 2.0; see [LICENSE](LICENSE) and [NOTICE](NOTICE).
