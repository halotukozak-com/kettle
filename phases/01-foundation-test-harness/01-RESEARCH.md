# Phase 1: Foundation & Test Harness - Research

**Researched:** 2026-08-01 **Domain:** Gradle multi-module build mechanics for a Kotlin compiler-plugin project that
consumes Scala 3 JVM tooling (tasty-query, scala3-compiler) as plain test dependencies, plus a three-tier verification
harness and version-matrix CI **Confidence:** HIGH

## Summary

This phase is pure build/tooling mechanics, not language design. The single biggest simplification this research
surfaces: **there is no mixed-language compilation problem to solve at all.** `tasty-query_3`, `tasty-core_3`, and
`scala3-compiler_3` are ordinary Maven-coordinate JVM jars (the `_3` is just a literal substring in the artifact name —
Scala's cross-version convention — not something Gradle/Maven treat specially). A Kotlin-only Gradle module can declare
`testImplementation("ch.epfl.scala:tasty-query_3:1.8.0")` exactly like any other jar dependency and call its public
Scala API directly from Kotlin/JUnit5 test code. No Gradle Scala plugin, no sbt, no mixed source-set compilation is
needed anywhere in this project — confirmed by inspecting the official `Kotlin/compiler-plugin-template` (which has zero
Scala tooling) and by resolving the actual Maven coordinates directly.

The second key finding: the "hand-built placeholder TASTY" for INFRA-02/INFRA-03 should **not** be produced by a
Gradle-level Scala compile task. Instead, invoke `dotty.tools.dotc.Driver().process(args, reporter)` (part of
`scala3-compiler_3`, already a test dependency) directly inside JUnit `@BeforeAll`/fixture setup to compile a small
hand-written `.scala` file into a temp output directory at test-run time. This is simpler and more reliable than
shelling out to a `scala`/`scalac` CLI script (no PATH dependency, no separate process, same JVM, trivial to capture
`Reporter#hasErrors`). The resulting `.tasty`/`.class` output becomes both (a) the input fixture that `tasty-query`
reads back (INFRA-02) and (b) the classpath dependency a *second* `Driver.process` invocation compiles a hand-written
Scala 3 consumer file against, executing the result via reflection to assert real runtime behavior (INFRA-03).

Third: the CI "two Scala 3 versions" requirement (INFRA-01) is **not** a build-tool-version matrix (Kotlin compilation
is identical either way) — it's a GitHub Actions `strategy.matrix` over a Gradle *project property* that selects which
`tasty-query`/`scala3-compiler`/`scala3-library` **test-scoped dependency version** gets resolved for that CI run.
Kotlin stays pinned to one version (2.4.0) throughout; only the Scala 3 test/oracle dependency coordinate varies per
matrix leg.

**Primary recommendation:** Scaffold six Gradle modules with `kotlin("jvm")` as the only language plugin project-wide;
give `kettle-model` no dependencies beyond the Kotlin stdlib; put all Scala 3 JVM-library dependencies (`tasty-core_3`,
`tasty-query_3`, `scala3-compiler_3`) as `testImplementation`/future `implementation` on `kettle-testkit` and
`kettle-tasty-emitter` only; drive the Scala-3-version CI matrix via a Gradle version-catalog override passed as `-P`
from a GitHub Actions matrix, not via a second build-tool plugin.

## User Constraints

### Locked Decisions

None locked as hard requirements beyond what's in REQUIREMENTS.md (INFRA-01..04) and the project-level research docs
(STACK.md/ARCHITECTURE.md/PITFALLS.md), which this phase's CONTEXT.md explicitly designates as the binding guidance.

### Claude's Discretion

Per `01-CONTEXT.md`: this is a pure infrastructure phase — no user-facing behavior. All implementation choices (exact
module layout details, build tool configuration specifics, CI provider/workflow syntax, exact test framework wiring) are
at Claude's discretion, guided by:

- `.planning/research/STACK.md` (Kotlin 2.4.0 + `kotlin-compiler` not `-embeddable`, `tasty-core_3`,
  `tasty-query_3:1.8.0`, `scala3-compiler_3` for the acceptance oracle, Gradle 9.6.1, JUnit 5, `kctfork`/
  `kotlin-compiler-internal-test-framework`)
- `.planning/research/ARCHITECTURE.md` (five-plus-one module split: `kettle-model`, `kettle-mapper`,
  `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`; compiler plugin and Gradle
  plugin must be separate artifacts)
- `.planning/research/PITFALLS.md` (Pitfall 10: three-tier verification pyramid from day one; Pitfall 2/8:
  version-matrix CI discipline established here)

This RESEARCH.md's findings (concrete Gradle mechanics, version pins, dotc invocation pattern, CI matrix shape) are all
within this discretion band — use them as the concrete plan.

### Deferred Ideas (OUT OF SCOPE)

None — discussion stayed within phase scope (per `01-CONTEXT.md`).

## Phase Requirements

| ID       | Description                                                                             | Research Support                                                                                                                                                                                                                                                    |
|----------|-----------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| INFRA-01 | CI compiles Kettle against pinned Kotlin + pinned min (LTS-floor) and latest Scala 3    | See "CI Pipeline Structure" — GitHub Actions matrix over a Gradle project-property/version-catalog override (`scalaTestVersion`), not a build-tool matrix. Concrete pins: Kotlin 2.4.0 (single), Scala 3 floor 3.3.8 (LTS), Scala 3 latest 3.8.4.                   |
| INFRA-02 | Load emitted (placeholder) TASTY with `tasty-query`, inspect semantic model in a test   | See "Placeholder TASTY Fixture" and "tasty-query Read-Back Pattern" — compile a trivial `.scala` fixture in-process via `dotc.Driver`, point `tasty-query`'s `ClasspathLoaders.read` at the output dir + JRT, assert on the resulting `Symbol`/`ClassSymbol` model. |
| INFRA-03 | Real scalac compile-and-execute round trip against a hand-written Scala 3 consumer file | See "Invoking scalac Programmatically" — `Driver().process(args, reporter)` twice (fixture, then consumer), then load + invoke the compiled consumer class via `java.net.URLClassLoader` + reflection, assert on the actual return value.                           |
| INFRA-04 | Project scaffolded into 6 modules, `kettle-model` has zero compiler dependencies        | See "Module Scaffolding" — `settings.gradle.kts` with six modules; `kettle-model/build.gradle.kts` has only `kotlin("jvm")` + stdlib (no `compileOnly`/`implementation` on `kotlin-compiler` or any Scala artifact); dependency direction table included.           |

## Standard Stack

### Core

| Library                                | Verified Version      | Purpose                                                                  | Why Standard                                                                                                                                                                                                                                       |
|----------------------------------------|-----------------------|--------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Kotlin                                 | **2.4.0**             | Language + compiler plugin SPI target                                    | Confirmed still current: official `Kotlin/compiler-plugin-template` (`gradle/libs.versions.toml`, fetched 2026-08-01) pins `kotlin = "2.4.0"`. No newer stable Kotlin release supersedes it as of this research date.                              |
| `org.jetbrains.kotlin:kotlin-compiler` | 2.4.0, `compileOnly`  | Compiler plugin SPI (`CompilerPluginRegistrar`, `IrGenerationExtension`) | Confirmed in official template's `compiler-plugin/build.gradle.kts` (`compileOnly(libs.kotlin.compiler)`) — not `-embeddable`.                                                                                                                     |
| Gradle                                 | **9.6.1**             | Build tool                                                               | Confirmed current: `docs.gradle.org/current/release-notes.html` resolves to 9.6.1; GitHub `gradle/gradle` tag `v9.6.1` exists (released ~June 26, 2026 per WebSearch, MEDIUM confidence on exact date, HIGH confidence it is the current release). |
| JDK                                    | 21 LTS (Temurin/Zulu) | Runtime for `kotlinc` and embedded `scala3-compiler`                     | Official template's CI (`build.yml`) uses `actions/setup-java@v4` with `distribution: zulu`, `java-version: 21`. Scala 3.8.x requires JDK 17+; 21 LTS is the safe common floor for both toolchains in one CI runner.                               |

### Scala 3 JVM Libraries (consumed as plain test/runtime dependencies — no Scala build plugin)

| Library                            | Verified Version (latest, resolved 2026-08-01 via Maven Central metadata)    | Purpose                                                                                                                         |
|------------------------------------|------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------|
| `ch.epfl.scala:tasty-query_3`      | **1.8.0**                                                                    | Read-only TASTY semantic model; primary test oracle for structural/semantic verification (INFRA-02)                             |
| `org.scala-lang:tasty-core_3`      | **3.8.4** (stable; `3.9.0-RC4` exists but is not yet stable)                 | Low-level TASTY buffer/format primitives — dependency of the future emitter, not needed by the test harness alone in this phase |
| `org.scala-lang:scala3-compiler_3` | **3.8.4** (latest) and **3.3.8** (LTS floor, latest patch on the 3.3.x line) | Embeddable Scala 3 compiler, used both to compile fixtures and as the real-`scalac` acceptance oracle (INFRA-03)                |
| `org.scala-lang:scala3-library_3`  | Matches whichever `scala3-compiler_3` version is active (3.8.4 / 3.3.8)      | Runtime classpath dependency needed alongside `scala3-compiler_3` for any compiled fixture/consumer to actually run             |

**Version-verification note (correction to STACK.md):** `tasty-core_3` and `scala3-compiler_3` latest stable resolved
directly against `repo1.maven.org/maven2/.../maven-metadata.xml` on 2026-08-01 is **3.8.4** (STACK.md's `3.8.4` guess
was correct). The Scala 3 LTS line's latest patch is **3.3.8** (not `3.3.x` generically) — confirmed via the same
metadata endpoint and via `scala-lang.org/news/3.3.8/`. Use these two exact numbers as the CI matrix legs.

### Test Framework

| Library                                                        | Verified Version | Purpose                                                  | Correction vs. STACK.md                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             |
|----------------------------------------------------------------|------------------|----------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `dev.zacsweers.kctfork:core`                                   | **0.13.0**       | Lightweight in-process Kotlin compilation for unit tests | **STACK.md said 0.12.1 — now stale.** `dev/zacsweers/kctfork/core/maven-metadata.xml` shows `0.13.0` is latest (resolved 2026-08-01), and the project's GitHub releases explicitly state 0.13.0 "targets Kotlin 2.4.0" — 0.12.1 targeted the older 2.3.x line. **Use 0.13.0, not 0.12.1.**                                                                                                                                                                                                                                                          |
| `org.jetbrains.kotlin:kotlin-compiler-internal-test-framework` | 2.4.0            | JetBrains' golden-file test harness for compiler plugins | Matches Kotlin version exactly (same artifact group, tracks `kotlin` version).                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |
| JUnit Jupiter (`org.junit.jupiter:junit-jupiter`)              | **5.14.4**       | Test runner                                              | Latest stable **5.x** line resolved via Maven Central metadata (2026-08-01). Note: `junit-jupiter` metadata's overall `<latest>`/`<release>` currently points at **6.1.2** (JUnit 6, a new major line) — **do not** jump to 6.x yet. `kotlin-compiler-internal-test-framework` and `kctfork` are built/tested against the JUnit 5 API; the official `compiler-plugin-template` itself still depends on `kotlin-test-junit5` (JUnit 5 integration), with no evidence of JUnit 6 support anywhere in that template as of this research. Pin `5.14.4`. |

### Alternatives Considered

| Instead of                                                                      | Could Use                                                                                                                                                      | Tradeoff                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       |
|---------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| In-process `dotc.Driver().process(...)` to compile fixtures                     | Shell out to a `scala3-compiler_3`-provided CLI script, or a Gradle Scala plugin (`org.gradle.api.plugins.scala`) compiling a real `src/test/scala` source set | CLI shell-out adds PATH/installed-toolchain dependency and slower process-spawn overhead per test; a Gradle Scala plugin would require Scala IDE/build-tool integration this project otherwise avoids entirely, and mixes "build-time fixture" with "runtime fixture," complicating the placeholder-vs-real-emitter story in later phases. In-process `Driver` invocation keeps the fixture-generation code in the JVM test process, uses the exact same `scala3-compiler_3` jar already resolved as a dependency, and is trivially parameterizable per-test (e.g., different Scala 3 versions in the version matrix) without needing separate Gradle source sets per version. |
| GitHub Actions matrix over a Gradle project-property (`-PscalaTestVersion=...`) | GitHub Actions matrix over the Kotlin/Gradle toolchain itself, or a matrix of separate Gradle modules per Scala 3 version                                      | Kotlin compilation doesn't change based on which Scala 3 test dependency is loaded — matrixing the toolchain would rebuild/reconfigure Gradle needlessly per leg. A property-driven dependency-version override is the minimal mechanism that actually varies (only the test classpath's Scala 3 jars), verified as the idiomatic pattern for "test against N versions of a dependency" in GitHub Actions + Gradle.                                                                                                                                                                                                                                                            |
| Pin JUnit Jupiter 5.14.4                                                        | Pin latest JUnit 6.1.2                                                                                                                                         | JUnit 6 is a new major line (2025+); no evidence `kotlin-compiler-internal-test-framework` 2.4.0 or `kctfork` 0.13.0 have been verified against it. Risk of engine/API incompatibility for zero benefit in this phase — revisit once those two libraries explicitly declare JUnit 6 support.                                                                                                                                                                                                                                                                                                                                                                                   |

**Installation (per-module, see Module Scaffolding for full layout):**

```kotlin
// kettle-testkit/build.gradle.kts
dependencies {
    testImplementation("org.jetbrains.kotlin:kotlin-compiler:2.4.0")
    testImplementation("ch.epfl.scala:tasty-query_3:1.8.0")
    testImplementation("org.scala-lang:scala3-compiler_3:3.8.4")   // "latest" leg; version overridden per CI matrix leg
    testImplementation("org.scala-lang:scala3-library_3:3.8.4")   // must match scala3-compiler_3's version exactly
    testImplementation("org.junit.jupiter:junit-jupiter:5.14.4")
    testImplementation("dev.zacsweers.kctfork:core:0.13.0")
}
```

**Version verification commands** (run before locking these into build files, since registry state can move):

```bash
curl -s https://repo1.maven.org/maven2/org/scala-lang/scala3-compiler_3/maven-metadata.xml | grep -E '<release>|<latest>'
curl -s https://repo1.maven.org/maven2/ch/epfl/scala/tasty-query_3/maven-metadata.xml | grep -E '<release>|<latest>'
curl -s https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/maven-metadata.xml | grep -E '<release>|<latest>'
```

All three confirmed HIGH confidence on 2026-08-01 via direct Maven Central `maven-metadata.xml` fetch (not
WebSearch-derived).

## Architecture Patterns

### Recommended Project Structure

```
kettle/
├── settings.gradle.kts          # includes all 6 modules
├── build.gradle.kts             # root: common repo config only, no cross-module deps declared here
├── gradle/
│   └── libs.versions.toml       # version catalog: kotlin=2.4.0, scala3Latest=3.8.4, scala3Lts=3.3.8, tastyQuery=1.8.0, junit=5.14.4, kctfork=0.13.0
├── kettle-model/                 # kotlin("jvm") ONLY — zero compiler deps, zero Scala deps
│   └── build.gradle.kts
├── kettle-mapper/                 # kotlin("jvm") + depends on kettle-model only
│   └── build.gradle.kts
├── kettle-tasty-emitter/          # kotlin("jvm") + depends on kettle-model; testImplementation tasty-core_3, tasty-query_3
│   └── build.gradle.kts
├── kettle-compiler-plugin/        # kotlin("jvm") + compileOnly kotlin-compiler; depends on kettle-model
│   └── build.gradle.kts
├── kettle-gradle-plugin/          # kotlin("jvm") + implementation kotlin-gradle-plugin-api; NO dependency on kettle-compiler-plugin classes
│   └── build.gradle.kts
└── kettle-testkit/                 # kotlin("jvm") + testImplementation scala3-compiler_3, scala3-library_3, tasty-query_3, junit-jupiter, kctfork
    └── build.gradle.kts
```

### Pattern 1: `kettle-model` with genuinely zero compiler dependencies

**What:** A Gradle module using only `kotlin("jvm")` and (optionally) `kotlin-stdlib`, with no `compileOnly`/
`implementation`/`testImplementation` on `kotlin-compiler`, `kotlin-compiler-internal-test-framework`, or any
`org.scala-lang`/`ch.epfl.scala` artifact. **When to use:** `kettle-model` specifically — it must be usable/testable
without ever invoking `kotlinc`'s plugin SPI or any Scala tooling, since it's the shared contract a future Scala 2
extractor would also target. **Example:**

```kotlin
// kettle-model/build.gradle.kts
plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    testImplementation(libs.junit.jupiter)  // plain JUnit, no compiler/Scala deps
}

tasks.test {
    useJUnitPlatform()
}
```

```kotlin
// kettle-model/src/main/kotlin/.../intermediate/KClass.kt — plain data classes, no imports outside kotlin.* and this module
data class KClass(
    val name: String,
    val typeParams: List<KTypeParam>,
    val supertypes: List<KTypeRef>,
    val members: List<KMember>,
)
```

**Verification command to run during planning/execution** (belt-and-suspenders check that the constraint holds):

```bash
./gradlew :kettle-model:dependencies --configuration compileClasspath
# Expect: only kotlin-stdlib (and transitive kotlin-stdlib-common); grep -i scala and grep -i kotlin-compiler must both return nothing.
```

### Pattern 2: In-process Scala 3 compilation as a JUnit fixture, not a Gradle build task

**What:** Use `dotty.tools.dotc.Driver` (part of `scala3-compiler_3`, already a `testImplementation`) directly from
Kotlin/JUnit test code to compile a small hand-written `.scala` file into a temp directory, at test-run time — not via a
Gradle `ScalaCompile` task or separate source set. **When to use:** Whenever a phase-1 test needs "some valid TASTY to
work with" but the real Kotlin→TASTY emitter doesn't exist yet (INFRA-02, INFRA-03), and later, whenever
`kettle-testkit`'s acceptance harness needs to compile a hand-written Scala 3 *consumer* file against Kettle's real
emitted classpath. **Example (shape confirmed against `scala/scala3` `Driver.scala` source, 2026-08-01 fetch):**

```kotlin
// kettle-testkit/src/test/kotlin/.../DotcFixture.kt
import dotty.tools.dotc.Driver
import dotty.tools.dotc.reporting.StoreReporter
import java.nio.file.Path

fun compileWithDotc(sourceFile: Path, outDir: Path, classpath: String): StoreReporter {
    val reporter = StoreReporter(null)
    val args = arrayOf(
        sourceFile.toString(),
        "-d", outDir.toString(),
        "-classpath", classpath,
    )
    Driver().process(args, reporter)
    return reporter // reporter.hasErrors / reporter.allErrors for assertions
}
```

**Trade-offs:** Requires wiring the JRE's own module classpath (`jrt:/`) plus a `scala3-library_3` jar onto `-classpath`
for a self-contained compile (dotc needs `scala.Any`/`Predef` etc. resolvable). No Gradle Scala plugin, no separate
`.scala` source set, no CLI/process-spawn flakiness. This is the mechanism for both the placeholder-fixture (INFRA-02)
and the consumer-file round trip (INFRA-03) — reuse one helper for both.

### Pattern 3: `tasty-query` read-back against the fixture output

**What:** After compiling the placeholder fixture with the pattern above, point `tasty-query` at the resulting output
directory (plus JRT for the JDK's own classes) to build a `Context`, then walk `Symbol`s to assert structural/semantic
facts. **When to use:** INFRA-02 — "load an emitted (placeholder) TASTY file with tasty-query and inspect its semantic
model."
**Example (shape per `tasty-query` README, confirmed via GitHub 2026-08-01 fetch):**

```kotlin
// pseudocode shape — exact Kotlin-callable API confirmed generically callable since tasty-query is plain JVM bytecode
val jrtPath = FileSystems.getFileSystem(URI.create("jrt:/")).getPath("modules", "java.base")
val classpath = ClasspathLoaders.read(listOf(outDir, jrtPath, scala3LibraryJar))
val ctx = Contexts.init(classpath)
val cls: ClassSymbol = ctx.findClass("placeholder.MyClass") // exact accessor name to confirm against current 1.8.0 API during task execution
assert(cls.declarations.exists { it.name == "myField" })
```

**Trade-offs:** `tasty-query`'s public API surface should be spot-checked against the actual `1.8.0` javadoc/source at
task-execution time (this research confirms the *existence and shape* of `ClasspathLoaders.read` + `Context.initialize`,
not every exact method name on `1.8.0` specifically — flagged as an Open Question below).

### Anti-Patterns to Avoid

- **Adding a Gradle Scala plugin (`scala`) or sbt anywhere in this build:** Not needed. Every Scala-side artifact used
  in this phase is consumed as a plain JVM library dependency from Kotlin/JUnit test code; there is no `.scala` source
  that Gradle itself needs to compile as part of the build graph (fixture/consumer `.scala` files are compiled *inside*
  test code via the embedded `Driver`, not by a Gradle task).
- **Making `kettle-gradle-plugin` depend on `kettle-compiler-plugin` as a project dependency (
  `implementation(project(":kettle-compiler-plugin"))`):** Confirmed anti-pattern by ARCHITECTURE.md and independently
  confirmed by the official template's own `gradle-plugin/build.gradle.kts`, which references the compiler-plugin module
  only via generated `BuildConfig` string constants (group/name/version), never a class/project dependency.
- **Testing only "parses as TASTY" (tier 1/2) without ever invoking `Driver.process` end-to-end (tier 3) in this
  phase:** This is Pitfall 10 verbatim — INFRA-03 exists specifically to force the tier-3 harness to exist from day one,
  not be deferred.
- **CI matrix on the Kotlin/Gradle toolchain dimension:** Wrong axis. Kotlin compilation is identical regardless of
  which Scala 3 test dependency loads; matrix only the Scala-3-version-selecting Gradle property.

## Don't Hand-Roll

| Problem                                                  | Don't Build                                                                              | Use Instead                                                                                          | Why                                                                                                                                                                |
|----------------------------------------------------------|------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Compiling a Scala 3 fixture file to get real TASTY bytes | A custom process-launcher that shells out to a `scala`/`scalac` binary and parses stdout | `dotty.tools.dotc.Driver().process(args, reporter)` in-process                                       | Same JVM, same classpath already resolved by Gradle, structured `Reporter` result instead of stdout-scraping, no PATH/installed-toolchain assumption in CI runners |
| Verifying TASTY structural/semantic shape                | A hand-rolled `.tasty` byte parser                                                       | `tasty-query_3`                                                                                      | It's the purpose-built, actively maintained library for exactly this (see PITFALLS.md Pitfall 1)                                                                   |
| Cross-Scala-version CI testing                           | A bespoke multi-invocation shell script outside Gradle/CI-native constructs              | GitHub Actions `strategy.matrix` + Gradle project property (`-P`) overriding a version-catalog entry | Idiomatic, minimal, and keeps the "what varies" (one dependency coordinate) explicit and diffable in the workflow YAML                                             |

**Key insight:** Nothing in this phase requires new build-tool integration research (no Scala Gradle plugin, no
sbt-Gradle bridge) — the entire "Kotlin + Scala 3" story in this phase is "one Kotlin-only Gradle build where some test
dependencies happen to be published by the Scala ecosystem."

## Common Pitfalls

### Pitfall 1: Assuming Scala artifacts need a Scala build-tool plugin

**What goes wrong:** Time gets spent evaluating `gradle-crossbuild-scala`, sbt, or a mixed-language build setup before
realizing none of it is needed. **Why it happens:** The `_3` suffix and Scala-ecosystem publishing conventions look like
they imply "you need Scala tooling to consume this," but that's a naming convention only — Maven/Gradle dependency
resolution treats `tasty-query_3` as an opaque coordinate string, identical mechanically to consuming
`retrofit2:retrofit` or anything else. **How to avoid:** Confirm during Wave 0 that
`./gradlew :kettle-testkit:dependencies` resolves `ch.epfl.scala:tasty-query_3:1.8.0` and
`org.scala-lang:scala3-compiler_3:3.8.4` cleanly with a plain `kotlin("jvm")` module and no additional plugins.
**Warning signs:** Any task planning that mentions "add Scala plugin" or "configure sbt" for this phase.

### Pitfall 2: `scala3-compiler_3` and `scala3-library_3` version drift

**What goes wrong:** Pinning `scala3-compiler_3:3.8.4` but leaving `scala3-library_3` on a different/default-resolved
version (e.g. via a transitive dependency) causes fixture compilation to fail or, worse, compile with a mismatched
stdlib shape. **Why it happens:** They're independently versioned artifacts; nothing forces them to match unless
explicitly pinned together. **How to avoid:** Always pin both to the identical version string in the version catalog
(`scala3Latest = "3.8.4"`, one property referenced by both dependency declarations), same for the LTS floor pair
(`3.3.8`/`3.3.8`). **Warning signs:** `NoClassDefFoundError`/`ClassNotFoundException` for `scala.*` classes during
fixture compilation, or `dotc` reporting the stdlib's own TASTY as unreadable.

### Pitfall 3: JUnit 6 auto-resolution via loose version ranges

**What goes wrong:** If the version catalog or a dependency declaration uses `5.+`/`latest.release` for JUnit instead of
an explicit `5.14.4`, a future Maven Central sync could silently pull in `6.x` and break
`kotlin-compiler-internal-test-framework`/`kctfork` compatibility (unverified against JUnit 6 as of this research).
**Why it happens:** `junit-jupiter`'s Maven metadata currently reports its overall `<latest>` as `6.1.2`, so any
dynamic-version resolution strategy would pick that up. **How to avoid:** Pin `5.14.4` explicitly (exact string, not a
range) in the version catalog. **Warning signs:** Build resolves an unexpected `junit-jupiter:6.x` in
`./gradlew :kettle-testkit:dependencies`.

## Code Examples

### CI GitHub Actions workflow (Scala-3-version matrix via Gradle property)

```yaml
# .github/workflows/ci.yml
name: CI
on:
  pull_request: {}
  push:
    branches: [main]

env:
  GRADLE_OPTS: "-Dorg.gradle.jvmargs=-Xmx4g -Dorg.gradle.daemon=false"

jobs:
  build:
    runs-on: ubuntu-latest
    strategy:
      fail-fast: false
      matrix:
        scala3-version: ["3.3.8", "3.8.4"]   # LTS floor, latest — INFRA-01
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '21'
      - uses: gradle/actions/setup-gradle@v4
      - name: Build and test against Scala 3 ${{ matrix.scala3-version }}
        run: ./gradlew build --continue -PscalaTestVersion=${{ matrix.scala3-version }}
```

```kotlin
// kettle-testkit/build.gradle.kts — reads the -P override, falls back to the "latest" pin for local dev
val scalaTestVersion = (findProperty("scalaTestVersion") as String?) ?: libs.versions.scala3Latest.get()

dependencies {
    testImplementation("org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    testImplementation("org.scala-lang:scala3-library_3:$scalaTestVersion")
    testImplementation(libs.tasty.query) // tasty-query pinned independently — see Version Compatibility
}
```

**Source basis:** `-P` project-property override pattern is Gradle's standard mechanism for CLI-supplied build
parameters (official Gradle docs); the matrix/property combination itself is a direct application of the general "test N
dependency versions via GH Actions matrix + parameterized build" pattern (WebSearch-verified against multiple
independent write-ups, MEDIUM confidence on the general pattern, HIGH confidence on the underlying Gradle `-P`/
`findProperty` mechanism which is core, stable Gradle API).

### Settings + root build files

```kotlin
// settings.gradle.kts
rootProject.name = "kettle"
include(
    "kettle-model",
    "kettle-mapper",
    "kettle-tasty-emitter",
    "kettle-compiler-plugin",
    "kettle-gradle-plugin",
    "kettle-testkit",
)
```

```kotlin
// kettle-compiler-plugin/build.gradle.kts
plugins { alias(libs.plugins.kotlin.jvm) }
dependencies {
    compileOnly(libs.kotlin.compiler)          // SPI only, not shipped transitively
    implementation(project(":kettle-model"))
    testImplementation(libs.kctfork.core)
    testImplementation(libs.junit.jupiter)
}
```

```kotlin
// kettle-gradle-plugin/build.gradle.kts
plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-gradle-plugin`
}
dependencies {
    implementation(libs.kotlin.gradle.plugin.api)
    // Deliberately NO dependency on :kettle-compiler-plugin — referenced only by Maven coordinates
    // once KotlinCompilerPluginSupportPlugin wiring is implemented (Phase 3+)
}
```

## State of the Art

| Old Approach                                              | Current Approach                             | When Changed                                                      | Impact                                                                            |
|-----------------------------------------------------------|----------------------------------------------|-------------------------------------------------------------------|-----------------------------------------------------------------------------------|
| `kotlin-compiler-embeddable` as the plugin SPI dependency | Plain `kotlin-compiler`                      | Already the case as of Kotlin 2.x per official template           | Confirmed still correct for 2.4.0 — no change needed from STACK.md's finding      |
| `kctfork:core:0.12.1` (targets Kotlin 2.3.x)              | `kctfork:core:0.13.0` (targets Kotlin 2.4.0) | kctfork release corresponding to Kotlin 2.4.0's June 2026 release | Must use 0.13.0 — 0.12.1 would be a version mismatch against the Kotlin 2.4.0 pin |

**Deprecated/outdated:** None else newly discovered beyond the `kctfork` version bump above; STACK.md's other pins
(Kotlin 2.4.0, Gradle 9.6.1, tasty-query_3 1.8.0) all independently re-verified as still current on 2026-08-01.

## Open Questions

1. **Exact `tasty-query_3:1.8.0` Kotlin-callable method names for classpath/context construction**
    - What we know: The library exposes `ClasspathLoaders.read`, a `Context`/`Contexts.initialize`-style entry point,
      and symbol/tree traversal per its README and general architecture (confirmed via GitHub README fetch and Scaladex
      listing).
    - What's unclear: The precise current method signatures on the `1.8.0` release specifically (vs. the `0.8.3` javadoc
      snapshot surfaced in search, which is several major versions behind) were not directly fetched/confirmed
      line-by-line in this research pass.
    - Recommendation: During task execution for INFRA-02, resolve `ch.epfl.scala:tasty-query_3:1.8.0` locally and
      inspect its actual public API (via `javap`/IDE, or fetching `javadoc.io/doc/ch.epfl.scala/tasty-query_3/1.8.0/`)
      before writing the read-back test, rather than trusting the pseudocode shape above verbatim.

2. **Exact GitHub Actions runner choice (ubuntu vs macos)**
    - What we know: The official Kotlin template's own CI runs on `macos-latest` (likely historical, for
      multiplatform/Wasm/D8 reasons irrelevant to Kettle, which is JVM-only).
    - What's unclear: Whether Kettle has any macOS-specific need (it shouldn't, being JVM-only).
    - Recommendation: Use `ubuntu-latest` for cost/speed — nothing in this phase's toolchain (Kotlin JVM target,
      `scala3-compiler_3`, `tasty-query_3`) is platform-specific.

3. **Whether `tasty-core_3` needs to be a dependency in this phase at all**
    - What we know: `tasty-core_3` is needed by the future emitter (Phase 2), not by the read-back/round-trip test
      harness itself (which only needs `tasty-query_3` for reading and `scala3-compiler_3` for the oracle).
    - What's unclear: Whether the planner wants to pre-wire `kettle-tasty-emitter`'s dependency on `tasty-core_3` now
      (as a scaffolding placeholder) or defer it to Phase 2.
    - Recommendation: Add `tasty-core_3:3.8.4` as an `implementation` dependency of the (otherwise empty)
      `kettle-tasty-emitter` module now, satisfying INFRA-04's "scaffolded module" bar without requiring any actual
      emitter logic in this phase.

## Validation Architecture

### Test Framework

| Property           | Value                                                                                                            |
|--------------------|------------------------------------------------------------------------------------------------------------------|
| Framework          | JUnit 5 (Jupiter) 5.14.4, run via Gradle's built-in JUnit Platform support (`useJUnitPlatform()`)                |
| Config file        | none yet — Wave 0 creates `build.gradle.kts` per module with `tasks.test { useJUnitPlatform() }`                 |
| Quick run command  | `./gradlew :kettle-testkit:test --tests "*RoundTripTest*"` (or module-scoped equivalent once test classes exist) |
| Full suite command | `./gradlew build --continue`                                                                                     |

### Phase Requirements → Test Map

| Req ID   | Behavior                                                                   | Test Type                    | Automated Command                                                                                                                                              | File Exists?                              |
|----------|----------------------------------------------------------------------------|------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------|
| INFRA-01 | CI compiles/tests against pinned Kotlin + 2 pinned Scala 3 versions        | CI config + smoke            | `.github/workflows/ci.yml` matrix job; locally: `./gradlew build -PscalaTestVersion=3.3.8` and `... -PscalaTestVersion=3.8.4`                                  | ❌ Wave 0 (workflow file + module wiring) |
| INFRA-02 | Load placeholder `.tasty` via `tasty-query`, inspect semantic model        | unit/integration             | `./gradlew :kettle-testkit:test --tests "*TastyQueryReadBackTest*"`                                                                                            | ❌ Wave 0                                 |
| INFRA-03 | Real `scalac` compile-and-execute round trip against hand-written consumer | integration                  | `./gradlew :kettle-testkit:test --tests "*RealCompilerRoundTripTest*"`                                                                                         | ❌ Wave 0                                 |
| INFRA-04 | 6-module scaffold, `kettle-model` zero compiler deps                       | structural/build-graph check | `./gradlew :kettle-model:dependencies --configuration compileClasspath` (assert no `kotlin-compiler`/`scala` entries); `./gradlew projects` (assert 6 modules) | ❌ Wave 0                                 |

### Sampling Rate

- **Per task commit:** `./gradlew :kettle-testkit:test` (fast leg, uses local default Scala 3 version — the "latest"
  pin)
- **Per wave merge:** `./gradlew build --continue` (full suite, all modules)
- **Phase gate:** Full suite green on **both** matrix legs (LTS floor 3.3.8 and latest 3.8.4) before
  `/gsd:verify-work` — run both locally via `-PscalaTestVersion=...` or rely on CI matrix results.

### Wave 0 Gaps

- [ ] `settings.gradle.kts`, root `build.gradle.kts`, `gradle/libs.versions.toml` — none exist yet (confirmed via
  filesystem scan: no `build.gradle*`/`settings.gradle*` anywhere in the repo as of 2026-08-01)
- [ ] Six module directories + their `build.gradle.kts` files — none exist yet
- [ ] `.github/workflows/ci.yml` — no CI config exists yet
- [ ] `kettle-testkit` fixture helper (`DotcFixture`-equivalent, wrapping `Driver().process(...)`) — no test infra
  exists yet
- [ ] Gradle wrapper (`gradlew`, `gradle-wrapper.properties` pinned to 9.6.1) — needs generating

*(No existing test infrastructure to build on — this is a from-zero Wave 0 for the entire repo, consistent with the
greenfield status recorded in STATE.md/01-CONTEXT.md.)*

## Sources

### Primary (HIGH confidence)

- Maven Central `maven-metadata.xml`, fetched directly 2026-08-01: `org/scala-lang/tasty-core_3`,
  `org/scala-lang/scala3-compiler_3`, `ch/epfl/scala/tasty-query_3`, `dev/zacsweers/kctfork/core`,
  `org/junit/jupiter/junit-jupiter` — confirmed exact latest/current version numbers used throughout this document
- `github.com/Kotlin/compiler-plugin-template` (fetched directly via `gh api`, 2026-08-01): `gradle/libs.versions.toml`,
  `compiler-plugin/build.gradle.kts`, `gradle-plugin/build.gradle.kts`, `settings.gradle.kts`,
  `.github/workflows/build.yml` — confirmed current Kotlin 2.4.0 pin, `kotlin-compiler` (not embeddable) SPI dependency,
  coordinate-only (not class-dependency) Gradle-plugin/compiler-plugin separation pattern, and the official CI shape
  (`actions/setup-java`, `gradle/actions/setup-gradle`)
- `github.com/scala/scala3` — `Driver.scala` API shape fetched directly, confirming `process(args, reporter)` overloads
  for in-process compiler invocation

### Secondary (MEDIUM confidence)

- WebFetch of `github.com/zacsweers/kotlin-compile-testing/releases` — confirms `kctfork` 0.13.0 targets Kotlin 2.4.0
  (version-compatibility claim corroborated by the pinned-Kotlin-version pattern seen elsewhere; exact release date in
  the fetch summary is inconsistent with other date evidence and should not be trusted, only the version-targeting
  claim)
- WebSearch: Scala 3.8.4 latest / Scala 3.3.8 LTS latest patch — cross-verified against Maven Central metadata directly
  (see Primary), so elevated from WebSearch-only to effectively HIGH via corroboration
- WebSearch: GitHub Actions matrix + Gradle project-property pattern for testing multiple dependency versions — general
  pattern corroborated across multiple independent community sources, no single authoritative source found, but the
  underlying Gradle `-P`/`findProperty` mechanism itself is core stable Gradle API (HIGH)
- `github.com/scalacenter/tasty-query` README (via WebSearch summary + javadoc.io listing) — confirms
  `ClasspathLoaders.read`/`Context.initialize` entry-point shape; exact `1.8.0`-specific method signatures not
  independently re-verified (see Open Questions)

### Tertiary (LOW confidence)

- None used as load-bearing claims in this document; all findings above were cross-verified against at least one Primary
  or Secondary source before inclusion.

## Metadata

**Confidence breakdown:**

- Standard stack (versions): HIGH — every version number directly resolved against Maven Central `maven-metadata.xml` or
  the official Kotlin template repo on 2026-08-01
- Architecture (module wiring, zero-dependency `kettle-model`, coordinate-only plugin separation): HIGH — directly
  confirmed against official template source
- Build mechanics (no Scala plugin needed, in-process `Driver` invocation): HIGH — confirmed by direct
  dependency-coordinate reasoning (Maven/Gradle resolve `_3`-suffixed artifacts identically to any other jar) and by
  direct inspection of `Driver.scala`'s public API
- `tasty-query` exact API surface on 1.8.0: MEDIUM — shape confirmed, exact method names need a quick local spot-check
  during task execution (see Open Questions)
- CI matrix pattern: MEDIUM-HIGH — mechanism (Gradle `-P` + GH Actions matrix) is HIGH confidence (core Gradle API); the
  specific "this is the idiomatic pattern for Scala-version testing" framing is reasoned from general
  dependency-version-matrix practice, not a Kettle-specific documented precedent

**Research date:** 2026-08-01 **Valid until:** 30 days for the Gradle/Kotlin/JUnit mechanics (stable ecosystem);
re-verify Scala 3 "latest" version (currently 3.8.4, with 3.9.0 in RC as of this research) closer to task execution if
significant time has passed, since Scala 3 Next-line releases land faster than LTS.

---
*Phase research for: Phase 1 — Foundation & Test Harness (Kettle)*
*Researched: 2026-08-01*
