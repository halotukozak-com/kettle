# Phase 45: Test Execution Speedups (Flake Fix, JUnit5 Parallel, Configuration Cache) - Research

**Researched:** 2026-09-18
**Domain:** Gradle build-tooling / JUnit5 test infrastructure (Kotlin/Scala multi-module build)
**Confidence:** HIGH (root-cause + JUnit5 config), MEDIUM (configuration-cache — genuinely requires a real run to enumerate every problem; static analysis narrows candidates but Gradle's own CC report is the ground truth)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None — no `<decisions>` locked choices beyond the phase-boundary description itself (this is a pure
infrastructure phase; the "decision" recorded is that grey-area discussion was skipped).

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure phase. No user-facing behavior
is being built; every ROADMAP success criterion is a technical, mechanically-verifiable outcome (a specific
test passing N consecutive times, a real `build.gradle.kts` config change, a real configuration-cache report
line). Grey-area discussion is skipped per this project's own infra-phase convention — see Phase 44's
CONTEXT.md for the same treatment of an equivalent build-tooling phase.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope (infra phase, no discussion held).

### Existing Code Insights (carried forward verbatim from CONTEXT.md)
- `scripts/blanket-gate.sh` (Phase 44) is the real, committed way to run the blanket gate this phase's own
  wall-clock/flake-repeat measurements should be run through or alongside.
- `.planning/milestones/v1.5-phases/40.1-query-facade-supertype-fix/deferred-items.md` already root-caused
  the flake direction: `TargetNameSpikeTest`'s `DerivedTastyLoadSweep`-backed test fails intermittently even
  within a STANDALONE `:kettle-testkit:test` invocation. Suggested root-cause fix (not yet actioned): make
  `DerivedTastyLoadSweep`'s reader non-lazy-singleton (resolve fresh per call, or scope it per-test-class)
  rather than sharing cross-test state via a lazy singleton.
- `kettle-gradle-plugin/build.gradle.kts:301` already has `systemProperty("junit.jupiter.execution.parallel.enabled",
  "false")` — an existing, deliberate, documented exception that SC2 explicitly requires stays sequential; do
  not remove or override it.
- `gradle.properties` currently has `org.gradle.parallel=true`/`org.gradle.caching=true` but no
  `org.gradle.configuration-cache` setting either way — untried.
- Per-construct evidence-dir Gradle properties across the codebase are already
  `rootProject.layout.projectDirectory`-relative — any configuration-cache compatibility check should
  specifically verify the `jvmArgumentProviders`/`systemProperty` blocks that reference `rootProject.layout`.
- Phase 44's own `44-GATE-EVIDENCE.md` names a concrete, unresolved risk worth carrying into this phase:
  concurrent legs can trigger external Maven/Gradle-Plugin-Portal HTTP 429 rate-limiting on
  `kettle-gradle-plugin`'s network-dependent sbt/mill/scala-cli fixture-probe tests.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SPEED-03 | The `TargetNameSpikeTest`/`DerivedTastyLoadSweep` flake is fixed at its root cause (lazy-singleton reader scoped per test class, not per JVM) | Root cause confirmed against current source (see "The flake's real root cause" below); concrete fix pattern (per-test-class-scoped instance, not `object`-level `by lazy`) documented with code example |
| SPEED-04 | JUnit5 parallel test execution is enabled for `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`, with `kettle-gradle-plugin` and `kettle-testkit`/`kettle-compiler-plugin` excluded per their own documented reasons | Verified current `tasks.test` config in all six modules (three "safe" modules have only `useJUnitPlatform()`, nothing else); documented exact `systemProperty` keys/values and per-module scoping mechanism (Gradle `tasks.test` block is already per-module, so "scoping" is just: only add the properties to the three files) |
| SPEED-05 | Gradle `configuration-cache` is enabled and verified compatible with the project's custom purity-check tasks and `jvmArgumentProviders`/`systemProperty` blocks | Located ONE confirmed-pattern CC violation (root `build.gradle.kts`'s `project.configurations.getByName(...)` inside `doLast`) and ONE strong-candidate violation (`kettle-testkit/build.gradle.kts`'s `CommandLineArgumentProvider` lambda capturing `rootProject` at execution time); confirmed the four `checkXxxPurity` tasks already follow the CC-safe capture-before-`doLast` pattern; documented the real fix mechanism (Gradle's own `Provider`/`ConfigurableFileCollection`/local-val-hoisting) with citations to official docs |

</phase_requirements>

## Summary

Phase 45 is pure build-tooling work on a single, well-understood Gradle 9.6.1 / Kotlin-2.4.0 / JUnit-Jupiter-5.14.4
multi-module project. All three requirements are mechanical, and static analysis of the real, current source
gets you most of the way to a plan without needing to explore alternatives — there is exactly one correct
JUnit5-in-Gradle configuration mechanism (`systemProperty` on the `test` task, already used elsewhere in this
same repo), and Gradle's own `--configuration-cache` flag with its problems report is the only way to
definitively enumerate CC violations (static grepping narrows candidates, it cannot replace a real run).

The flake's root cause is now confirmed against the real, current source (not just the prior phase's own
recorded hypothesis): `DerivedTastyLoadSweep` is a Kotlin `object` (JVM/classloader-wide singleton) whose
`readerLoader`/`reader` are `by lazy` — initialized exactly once per test JVM and then reused by every test
that touches it for the rest of that JVM's life. `Http4kConsumerProofTest` calls `DerivedTastyLoadSweep.sweep(...)`
across dozens of `.tasty` entries from real http4k-derived jars; `TargetNameSpikeTest`'s second test calls
`DerivedTastyLoadSweep.readTasty(...)` once, on an unrelated, synthetic `kettle.spike.Lib.tasty`. Because Gradle
runs all test classes within one module's `Test` task inside the same worker JVM by default (no `forkEvery`
configured anywhere in this repo), and dotc's own `TastyPrinter` reflection entry point is loaded exactly once
into a shared, never-closed `URLClassLoader`, dotc's internal, JVM-static compiler state (its interned `Names`
table and related global caches) accumulates across every `.tasty` file the singleton has ever read in that
JVM — a well-documented dotc-testing hazard (dotty's own test suite deliberately creates a fresh compiler
`Context` per test for exactly this reason). This explains why the flake reproduces even with `kettle-testkit:test`
run completely alone: it depends on test-class *execution order within one JVM*, not on cross-module JVM sharing.

For JUnit5 parallel execution, the fix is entirely additive and already has a proven-working precedent in this
same repo: `kettle-gradle-plugin/build.gradle.kts:301` already sets
`systemProperty("junit.jupiter.execution.parallel.enabled", "false")` to force sequential execution for
external-daemon-driving spike probes. The three "safe" modules (`kettle-model`, `kettle-mapper`,
`kettle-metadata-frontend`) currently have the bare minimum `tasks.test { useJUnitPlatform() }` with **no**
parallel-related configuration at all, and — confirmed by direct grep of their test sources — no shared
mutable object/companion state that would make concurrent execution unsafe (only read-only `@JvmStatic`
parameterized-test data sources). Gradle's `systemProperty(...)` on `tasks.test` is the officially-documented,
already-proven mechanism (JUnit's own docs show this exact pattern); no `junit-platform.properties` file is
needed or recommended here since the existing per-module `systemProperty("junit.jupiter.execution.parallel.enabled", ...)`
convention is already established and the CONTEXT.md's own inherited pattern already uses it.

For configuration-cache, Gradle 9.6.1 (this repo's pinned wrapper version, released ~June 2026) has mature,
default-preferred-but-opt-in configuration-cache support; the Kotlin Gradle Plugin is officially listed as
supported, but Maven Publish is officially listed as only **partially** supported ("certain features may
disable the configuration cache") — directly relevant because this repo publishes to a build-local
`kettleTestRepo` via `maven-publish` and `kettle-gradle-plugin:test` depends on those publish tasks. Static
analysis of every `build.gradle.kts` file found one **confirmed** violation pattern (a bare `project.configurations.getByName(...)`
call inside a `doLast` block in the root `build.gradle.kts`, feeding the CI-invoked `printResolvedVersions`
task) and one **strong-candidate** violation (a `CommandLineArgumentProvider` lambda in `kettle-testkit/build.gradle.kts`
that dereferences `rootProject.layout.projectDirectory...` — a live `Project` reference — inside the lambda body,
which executes at task-input-snapshot/execution time, not configuration time). The four existing
`checkXxxPurity` tasks (`kettle-model`, `kettle-metadata-frontend`, `kettle-consumer`, `kettle-consumer-support`)
already follow the CC-safe pattern (capturing `Configuration` references into a local `val` **before** `doLast`,
never touching `project`/`rootProject` inside the action) and are unlikely to need changes — but this must
still be confirmed by a real `--configuration-cache` run, since Gradle's own CC report is the only authoritative
source of "zero unresolved problems."

**Primary recommendation:** (1) convert `DerivedTastyLoadSweep` from a JVM-singleton `object` with `by lazy`
fields to a per-test-class-scoped instance (a plain `class` instantiated fresh in each consuming test class,
or a JUnit5 extension that resets it around each test class) so no dotc-internal state survives across test
classes; (2) add `systemProperty("junit.jupiter.execution.parallel.enabled", "true")` plus mode/strategy
properties to exactly the three safe modules' existing `tasks.test { }` blocks, mirroring the sequential
exception already proven at `kettle-gradle-plugin/build.gradle.kts:301`; (3) add
`org.gradle.configuration-cache=true` to `gradle.properties`, run `./gradlew --configuration-cache check`,
read the real `configuration-cache-report.html`, and fix the confirmed `project.configurations.getByName(...)`-in-`doLast`
violation plus whatever else the report actually names (do not assume the `CommandLineArgumentProvider`
suspicion is the only remaining issue — verify against the real report).

## Standard Stack

No new libraries are needed — this phase configures the project's existing, already-pinned toolchain.

| Component | Version (verified) | Source |
|-----------|---------------------|--------|
| Gradle | 9.6.1 | `gradle/wrapper/gradle-wrapper.properties` |
| JUnit Jupiter | 5.14.4 | `gradle/libs.versions.toml:40` |
| JUnit Platform | 1.14.4 | `gradle/libs.versions.toml:41` |
| Kotlin (JVM plugin + stdlib) | 2.4.0 (`kettleKotlinVersion`) | `gradle.properties:35` |

**Version verification:** all four read directly from the repo's own committed version-source-of-truth files
(no `npm view`-equivalent needed; this is not an npm project). Gradle 9.6.1 was confirmed current (~June 2026
release cadence) via WebSearch; JUnit 5.14.4/1.14.4 and Kotlin 2.4.0 are read directly off disk, HIGH confidence
by construction (no staleness possible — these ARE the versions this build will use).

**No installation needed** — this phase only edits `build.gradle.kts`/`gradle.properties` and one test-infra
Kotlin file; zero new dependencies.

## Architecture Patterns

### Pattern 1: Per-test-class-scoped shared test infrastructure (the flake fix)

**What:** Replace a Kotlin `object` (JVM-singleton) `by lazy` field that wraps expensive-but-stateful
resources (here: a `URLClassLoader` over dotc's own compiler classes, plus dotc's own internal global caches
reachable through that loader) with an instance that is created fresh once per test class and discarded after.

**When to use:** Any time a "shared reflection/compiler harness" singleton is reused across JUnit test
classes within one JVM, AND the underlying reflected-into library maintains its own global/static mutable
state (symbol tables, name interning, caches) that is not reset between invocations.

**The current (root-caused) shape**, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt`:
```kotlin
internal object DerivedTastyLoadSweep {
    private val readerLoader: URLClassLoader by lazy {
        URLClassLoader(
            ScalaOracle.classpathEntries.map { it.toUri().toURL() }.toTypedArray(),
            ClassLoader.getPlatformClassLoader(),
        )
    }
    private val reader: Reader by lazy { resolveReader() }
    // ...
    internal fun readTasty(file: Path): String = reader.read(file)
    fun sweep(jar: Path, tmp: Path): List<TastyLoadFailure> { /* uses `reader` many times */ }
}
```
Both `readerLoader` and `reader` initialize **once per JVM** (Kotlin `object` + `by lazy` = classloader-scoped
singleton, thread-safe but never re-created). `readerLoader` is also never closed (`URLClassLoader` implements
`Closeable`) — a related, secondary resource-leak finding worth fixing in the same pass.

Three call sites share this one instance within a single `kettle-testkit:test` JVM:
- `Http4kConsumerProofTest.kt:405` — `DerivedTastyLoadSweep.sweep(d.jar, ...)`, sweeping every `.tasty` entry
  of real http4k-derived jars (potentially dozens of entries, many classes/packages).
- `TargetNameSpikeTest.kt:222` — `DerivedTastyLoadSweep.readTasty(tastyFile)`, once, on a small synthetic
  `kettle.spike.Lib.tasty` fixture.
- `DerivedTastyLoadSweep.kt` itself (the `sweep` function, used by both call sites above).

**Recommended fix shape** (per SPEED-03's own literal wording — "scoped per test class, not per JVM"):
```kotlin
// Converted from `object` (JVM singleton) to a class instantiated once per consuming test class.
internal class DerivedTastyLoadSweep : AutoCloseable {
    private val readerLoader: URLClassLoader by lazy { /* unchanged construction */ }
    private val reader: Reader by lazy { resolveReader() }

    internal fun readTasty(file: Path): String = reader.read(file)
    fun sweep(jar: Path, tmp: Path): List<TastyLoadFailure> { /* unchanged body */ }

    override fun close() = readerLoader.close()
}
```
Each test class that currently calls the object directly instead owns one instance, created in `@BeforeAll`
(with `@TestInstance(Lifecycle.PER_CLASS)`, so it is naturally one-per-class) or via a small JUnit5
`Extension` (`BeforeAllCallback`/`AfterAllCallback`) shared by both `TargetNameSpikeTest` and
`Http4kConsumerProofTest`, so the two test classes never share the same dotc-loaded classloader/reader
instance even when Gradle runs them back-to-back in the same worker JVM. A JUnit5 extension is the better
fit here (avoids duplicating lifecycle boilerplate across two files and any future third consumer) — see
Code Examples below for a concrete sketch.

**Why this is the right scope (not JVM-per-test-class via Gradle `forkEvery`):** Gradle's own
`Test.forkEvery` forcing a new worker JVM per test class would also "fix" this, but at a severe throughput
cost (JVM startup overhead for every single test class in `kettle-testkit`, which is this project's largest,
slowest test module) — directly contrary to this whole phase's own "speedups" goal. A code-level, per-test-class
JUnit5 lifecycle fix costs nothing at runtime beyond one extra classloader/reader construction per test class
that actually uses `DerivedTastyLoadSweep` (two classes today).

### Pattern 2: JUnit5 parallel execution via Gradle `systemProperty`, scoped per module

**What:** Gradle's `Test` task exposes `systemProperty(name, value)`; JUnit Platform's `ConfigurationParameters`
resolution order is: values passed directly to the `Launcher` API > custom config file > **JVM system
properties** > default `junit-platform.properties` file (official JUnit docs, HIGH confidence, Context7
`/junit-team/junit-framework`). Since this project does not use Gradle's JVM Test Suites plugin (only plain
`tasks.test { }` blocks), the known Gradle-Test-Suites-plugin-specific bug
(github.com/junit-team/junit5/issues/2835, where `systemProperty` inside a `testing.suites` DSL block silently
does not apply) does not apply here — this repo's `tasks.test { systemProperty(...) }` pattern is exactly the
one JUnit's own official docs demonstrate as correct, and it already works in this repo today (the
`kettle-gradle-plugin` sequential-exception line is live, proven code).

**Current state of the three target modules** (verified by direct read, 2026-09-18):
- `kettle-model/build.gradle.kts:14-16` — `tasks.test { useJUnitPlatform() }`, nothing else.
- `kettle-mapper/build.gradle.kts:18-20` — `tasks.test { useJUnitPlatform() }`, nothing else.
- `kettle-metadata-frontend/build.gradle.kts` — **two** separate `tasks.test { }` blocks exist in the same
  file (line 25 with just `useJUnitPlatform()`, and a second one at line 179 that adds `inputs.files(...)`
  and `jvmArgumentProviders` for fixture jar paths). Both blocks configure the SAME task (Gradle's `tasks.test { }`
  is additive across multiple calls in one file — this is pre-existing, working code, not a defect to fix).
  The new parallel-execution properties can go in either block; adding them to the first (simpler) block
  keeps the diff smallest.

None of the three currently sets any `junit.jupiter.execution.parallel.*` property, confirming SC criterion 2's
premise ("safe modules... need one added from scratch").

**Recommended config** (add to each of the three modules' `tasks.test { }`):
```kotlin
tasks.test {
    useJUnitPlatform()
    systemProperty("junit.jupiter.execution.parallel.enabled", "true")
    systemProperty("junit.jupiter.execution.parallel.mode.default", "same_thread")
    systemProperty("junit.jupiter.execution.parallel.mode.classes.default", "concurrent")
    systemProperty("junit.jupiter.execution.parallel.config.strategy", "dynamic")
}
```
`mode.classes.default = concurrent` parallelizes ACROSS test classes (the safer, coarser-grained unit — no
single test class's own fields are ever touched by two threads at once, since JUnit's default instance
lifecycle is `PER_METHOD` and even under `mode.classes.default=concurrent`, methods within one class still
run on the class's own single thread unless `mode.default` is also `concurrent`). Leaving `mode.default` at
`same_thread` (JUnit's own default) is the conservative, lower-risk starting point matching the "safe modules"
framing — parallelizing at the class level alone is very likely to capture the bulk of the wall-clock win
(all three modules have double-digit test-class counts: 7/23/17 test files respectively) without the higher
risk of intra-class method-level races. `config.strategy = dynamic` sizes the thread pool to
`availableProcessors()` (factor 1.0 by default), a reasonable default needing no extra tuning. (Confidence:
MEDIUM on the specific `mode.default`/`mode.classes.default` choice — this is a defensible, standard starting
point per JUnit's own official parallel-execution docs, not a value verified empirically against this
project's own test suite; the plan should measure wall-clock + a real N-run flake-repeat check, per SC2's own
literal wording, and only escalate to `mode.default=concurrent` if the coarser class-level win alone is
insufficient.)

**Do NOT touch** `kettle-gradle-plugin/build.gradle.kts:301`'s existing
`systemProperty("junit.jupiter.execution.parallel.enabled", "false")` line, `kettle-testkit`, or
`kettle-compiler-plugin` — all three correctly have no parallel-execution systemProperty additions in this
phase's scope (`kettle-testkit`/`kettle-compiler-plugin` simply never had one; leaving them absent is
equivalent to leaving JUnit's own default, which is sequential/`same_thread`, satisfying "stay sequential"
without needing an explicit `"false"` line).

### Pattern 3: Configuration-cache-safe task-execution-time value capture

**What:** Gradle's configuration cache serializes a task graph once at configuration time and replays cached
task *inputs/actions* on later builds without re-running build scripts. Anything a task action (`doLast`/
`doFirst`/a `CommandLineArgumentProvider`/`Provider` lambda) touches must be either (a) a plain, already-resolved
value captured into a local `val` **before** the action closure, or (b) a Gradle-provided lazy type
(`Provider<T>`, `ConfigurableFileCollection`, `DirectoryProperty`, injected build service) that Gradle itself
knows how to serialize/re-resolve. Touching `project`/`rootProject`/`Task.project`/a raw `SourceSet` *inside*
an action closure is the single most common violation (official Gradle docs, HIGH confidence, Context7
`/websites/gradle_current_userguide`).

**Confirmed-safe existing pattern already used four times in this repo** (`checkModelPurity`/`checkFrontendPurity`/
`checkConsumerPurity`/`checkConsumerSupportPurity`, in `kettle-model`/`kettle-metadata-frontend`/`kettle-consumer`/
`kettle-consumer-support` respectively):
```kotlin
val classpaths = listOf(                       // captured BEFORE doLast, at configuration time
    configurations.getByName("compileClasspath"),
    configurations.getByName("runtimeClasspath"),
    configurations.getByName("testCompileClasspath"),
    configurations.getByName("testRuntimeClasspath"),
)
inputs.files(classpaths).withPropertyName("...")
doLast {
    val offenders = classpaths.asSequence().flatMap { it.files }/* ... */   // uses the captured val, never `project`
    if (offenders.isNotEmpty()) throw GradleException(/* ... */)
}
```
This is very likely already configuration-cache-compatible as written (no `project`/`rootProject` reference
anywhere inside any of the four `doLast` blocks) — but this is a MEDIUM-confidence claim, not HIGH: whether a
captured `Configuration` object (as opposed to a plain `FileCollection`/`Set<File>`) survives CC serialization
cleanly can only be confirmed by a real `--configuration-cache` run and reading the generated problems report.

**Confirmed CC-incompatible pattern found in this repo**, root `build.gradle.kts:119-145`
(`resolveKotlinStdlibVersionForVersionCfg`, feeding the CI-invoked `printResolvedVersions` task):
```kotlin
doLast {
    // `project` here is :kettle-model (this task's OWNING project) ...
    val version = project.configurations             // <-- Task.project accessed AT EXECUTION TIME
        .getByName("compileClasspath")
        .incoming.resolutionResult.allComponents
        /* ... */
}
```
This is the textbook `invocation of 'Task.project' at execution time is unsupported` violation (matches
Gradle's own configuration-cache debugging docs example almost verbatim — see the "Refactor Task for
Configuration Cache Compatibility" pattern below). The in-source comment shows the author was already aware
this reads `project` inside `doLast` and reasoned about project-lock safety (a DIFFERENT Gradle-9-parallel-build
concern, addressed by registering the task via `project(":kettle-model").tasks.register(...)`), not about
configuration-cache compatibility — the project-lock reasoning is correct and must be preserved, but it does
not make the `project.configurations.getByName(...)` call inside `doLast` configuration-cache-safe.

**The fix** (hoist the `Configuration` lookup to configuration time, mirroring the four purity-check tasks'
own already-working pattern):
```kotlin
val resolveKettleModelKotlinStdlibVersion =
    project(":kettle-model").tasks.register("resolveKotlinStdlibVersionForVersionCfg") {
        group = "help"
        val compileClasspath = project(":kettle-model").configurations.getByName("compileClasspath") // hoisted
        val outputFile = kettleModelStdlibVersionFile
        outputs.file(outputFile)
        doLast {
            val version = compileClasspath.incoming.resolutionResult.allComponents   // no `project` reference
                .mapNotNull { it.moduleVersion }
                .firstOrNull { it.group == "org.jetbrains.kotlin" && it.name == "kotlin-stdlib" }
                ?.version ?: "NOT-FOUND"
            /* unchanged */
        }
    }
```

**Strong-candidate CC-incompatible pattern**, `kettle-testkit/build.gradle.kts:776-861` (the `jvmArgumentProviders.add(CommandLineArgumentProvider { ... })`
block feeding fixture-jar/evidence-dir paths to `kettle-testkit:test`):
```kotlin
jvmArgumentProviders.add(
    CommandLineArgumentProvider {
        listOf(
            /* ... */
            "-Dkettle.corruptEvidence.dir=" +
                rootProject.layout.projectDirectory          // <-- `rootProject` dereferenced INSIDE the
                    .dir(".planning/phases/30-corrupted-classfile-root-cause-fix/evidence")   //     provider lambda,
                    .asFile.absolutePath,                      //     which Gradle invokes at execution/
            /* six more rootProject.layout.projectDirectory sites in the same lambda */         //     input-snapshot time
        )
    },
)
```
This differs structurally from the (safe) pattern used elsewhere in the SAME file and in `kettle-gradle-plugin/build.gradle.kts`,
where `rootProject.layout.projectDirectory.dir(...).asFile.absolutePath` is passed directly as the VALUE
argument to `systemProperty(name, VALUE)` — that expression evaluates immediately, at configuration time,
producing a plain `String` before `rootProject` is ever touched again. Here, the same expression sits inside
a `CommandLineArgumentProvider { }` lambda body, which Gradle stores and invokes LATER (Gradle explicitly
recommends implementing `CommandLineArgumentProvider` so its state is deferred/lazy — that is the type's whole
purpose), making this a plausible real violation. **This needs to be confirmed against the real CC report**,
not assumed — `CommandLineArgumentProvider` lambdas in Kotlin capture their enclosing scope by reference, and
whether Gradle's object-graph serializer specifically flags a `Project` reference reached this way (vs.
resolving it eagerly during the lambda's *first* invocation, which happens to occur during the same
build that populated the cache) is exactly the kind of subtlety only a real `--configuration-cache` run
answers definitively. The safe fix, if the report confirms it: hoist every `rootProject.layout.projectDirectory.dir(...).asFile.absolutePath`
computation to a local `val` immediately above the `jvmArgumentProviders.add(...)` call (configuration time),
then reference only those captured `String` vals inside the lambda — an entirely mechanical, low-risk change
matching the working pattern already used for every `systemProperty(...)` call in the same file.

### Recommended approach for SPEED-05 overall

1. Set `org.gradle.configuration-cache=true` in `gradle.properties` (the officially documented, persistent
   opt-in — `--configuration-cache` as a one-off flag is equivalent but the phase's SC4 wants a *second
   consecutive build* to reuse the cache, which is easiest to prove with the persistent property plus two
   plain `./gradlew check` invocations).
2. Run `./gradlew check --configuration-cache` (or whatever real, representative task set SC3 will measure)
   once; this generates `build/reports/configuration-cache/<hash>/configuration-cache-report.html` naming
   every real problem, with file/line attribution.
3. Fix problems in the order the report surfaces them — expect at minimum the root `build.gradle.kts`
   `printResolvedVersions`/`resolveKotlinStdlibVersionForVersionCfg` violation (HIGH confidence this is real)
   and possibly the `kettle-testkit` `CommandLineArgumentProvider` block (MEDIUM confidence).
4. Re-run; SC4 requires a **second** consecutive `--configuration-cache` build to print
   `Reusing configuration cache.` (exact log line, confirmed via Context7/official docs' own TestKit example
   above) — a single green run only proves SC3, not SC4.
5. Watch specifically for `maven-publish`-attributed problems (officially "partially supported" per Gradle's
   own compatibility page) given `kettle-gradle-plugin:test`'s `dependsOn(kettleTestRepoPublishTasks)` and the
   root `build.gradle.kts`'s `publications.create<MavenPublication>("maven") { from(components["java"]) }`
   block across seven publishable modules — if maven-publish itself forces CC off for some code path, that is
   a real, load-bearing constraint the plan needs to surface honestly (possibly scoping SC3's "project's real
   Gradle invocations" to exclude a specific publish-heavy task, if the report shows no other way through).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Detecting configuration-cache violations | A custom grep/lint script over `build.gradle.kts` files | `./gradlew <task> --configuration-cache` + the real `configuration-cache-report.html` | Gradle's own serializer is the only authoritative source of "compatible or not" — static grepping (as this research document itself does) can only produce candidates/hypotheses, never a final verdict; false negatives (missed violations) and false positives (flagged-but-actually-fine patterns) are both likely from text search alone |
| JUnit5 parallelism thread-safety review | A custom "is this test class thread-safe" heuristic/checklist tool | Direct code read of the target module's own test sources (already done in this research — zero shared mutable `object`/companion `var` state found in `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`) plus JUnit5's own real execution as the final proof (an N-run repeat-execution check, per SC2's own wording) | The three target modules are small enough (7/23/17 test files) that direct inspection is faster and more reliable than building tooling for a one-time check |
| Cross-test dotc state isolation | A custom classloader-per-test-method wrapper reused across all of `kettle-testkit` | JUnit5's own `Extension`/`@TestInstance(Lifecycle.PER_CLASS)` lifecycle hooks (already the framework's own mechanism for "run this once per test class") | JUnit5 already has first-class per-class lifecycle scoping; a bespoke mechanism would duplicate what `BeforeAllCallback`/`AfterAllCallback` or `TestInstance.Lifecycle.PER_CLASS` already do correctly |

**Key insight:** every problem this phase solves has an existing, already-proven-in-this-repo mechanism
(JUnit5's own lifecycle/config-parameter system, Gradle's own CC report, the purity-check tasks' own
already-correct capture pattern) — the work is applying/extending established patterns, not designing new
ones.

## Common Pitfalls

### Pitfall 1: Assuming "no `systemProperty` for parallel = sequential is guaranteed forever"
**What goes wrong:** Someone adds a NEW `Test` task or test-suite target to `kettle-gradle-plugin`/`kettle-testkit`/
`kettle-compiler-plugin` in a future phase without realizing the sequential behavior for the *existing* `test`
task depends on the explicit `systemProperty("junit.jupiter.execution.parallel.enabled", "false")` line staying
present and applying to that specific task.
**Why it happens:** Gradle's `tasks.test { }` configures exactly the `test` task; a differently-named `Test`
task (or a task added by a plugin) does not automatically inherit it.
**How to avoid:** Only touch the three named "safe" modules' `tasks.test { }` blocks in this phase; leave the
`kettle-gradle-plugin:301` line and the absence of any parallel config in `kettle-testkit`/`kettle-compiler-plugin`
completely untouched, and verify via `git diff` that no other file changed.
**Warning signs:** A `git diff` touching `kettle-gradle-plugin/build.gradle.kts`, `kettle-testkit/build.gradle.kts`,
or `kettle-compiler-plugin/build.gradle.kts` at all in this phase should be treated as a scope violation.

### Pitfall 2: Declaring the flake "fixed" from a single green run
**What goes wrong:** `TargetNameSpikeTest`'s own flake is, by definition, non-deterministic — Phase 40.1's own
measurement found it green on a subsequent clean rerun after failing. A single post-fix green run is not
evidence of a genuine fix.
**Why it happens:** The temptation to declare victory after the first passing run, especially since the
flake's own trigger condition (test execution ORDER within a shared JVM) is itself non-deterministic across
Gradle invocations (JUnit5's default test-class ordering is not strictly declaration-order for most engines
unless explicitly configured).
**How to avoid:** SC1's own literal wording already requires "N consecutive real green runs... when
`kettle-tasty-emitter:test` and `kettle-testkit:test` run in the SAME Gradle invocation" — the plan must
include a real repeat-execution loop (e.g., `for i in 1..N; do ./gradlew :kettle-tasty-emitter:test :kettle-testkit:test --rerun-tasks; done`)
as its own verification step, not just one run.
**Warning signs:** A plan or gate-evidence document that cites only one transcript for SC1.

### Pitfall 3: Trusting `--configuration-cache`'s FIRST-build success as proof of SC3/SC4
**What goes wrong:** The first build after enabling `--configuration-cache` can succeed while silently
falling back to a partial/degraded mode, or can succeed on write but fail to reuse the cache on the very next
build (a `Calculating task graph as no cached configuration is available` message on the SECOND run means
reuse never happened, even though both runs individually reported `BUILD SUCCESSFUL`).
**Why it happens:** Gradle treats a first-time CC write and a cache HIT differently; only the specific
`Reusing configuration cache.` log line (confirmed via Context7/official Gradle docs' own TestKit-testing
example) proves reuse. A build can also print a "N problems were found storing/loading the configuration
cache" WARNING (not an error) and still report `BUILD SUCCESSFUL` if `--configuration-cache-problems=warn`
is in effect anywhere — silently masking real incompatibilities.
**How to avoid:** SC3 and SC4 are two DIFFERENT, separately-gated claims per the phase's own ROADMAP wording
— require the real "Reusing configuration cache" log line from a SECOND consecutive build for SC4, and
grep the configuration-cache-report.html/console output for "problems were found" to gate SC3, not just the
exit code.
**Warning signs:** Any gate-evidence document that cites `BUILD SUCCESSFUL` alone as proof of either SC3 or
SC4, without a "problems: 0" count or the literal reuse log line.

### Pitfall 4: Treating `maven-publish`'s "partially supported" CC status as necessarily blocking
**What goes wrong:** Assuming any use of `maven-publish` automatically disables configuration-cache for the
whole build, and scoping the whole SPEED-05 requirement down defensively before even running the real
command.
**Why it happens:** Gradle's own compatibility page phrasing ("certain features may disable the configuration
cache") is deliberately non-specific about WHICH features.
**How to avoid:** Run the real command first; only scope down (e.g., document a specific publish-task
exclusion) if the real CC report actually names a maven-publish-attributed problem that cannot be worked
around. This repo's own publish usage (`publications.create<MavenPublication>("maven") { from(components["java"]) }`
plus a single flat `maven { url = ... }` repository, no signing/multi-repo complexity) is close to
maven-publish's simplest, most-likely-compatible usage shape.
**Warning signs:** A plan that pre-emptively disables CC for any publish-dependent task without first trying
it for real.

## Code Examples

### JUnit5 official pattern for configuring parallel execution parameters via Gradle systemProperty
```kotlin
// Source: https://github.com/junit-team/junit-framework/blob/main/documentation/modules/ROOT/pages/running-tests/build-support.adoc
// (JUnit's own official docs — this is the SAME mechanism, same syntax, this repo already uses at
// kettle-gradle-plugin/build.gradle.kts:301 for the sequential exception)
test {
    systemProperty("junit.jupiter.execution.parallel.enabled", true)
}
```

### Gradle's own official configuration-cache-safe task refactor (before/after)
```kotlin
// Source: https://docs.gradle.org/current/userguide/configuration_cache_debugging.html
// BEFORE — accesses `project` inside doLast, the exact defect shape found in this repo's root
// build.gradle.kts (`resolveKotlinStdlibVersionForVersionCfg`):
tasks.register("someTask") {
    val destination = System.getProperty("someDestination")
    inputs.dir("source")
    outputs.dir(destination)
    doLast {
        project.copy {                 // <-- disallowed at execution time under configuration cache
            from("source")
            into(destination)
        }
    }
}

// AFTER — captures a DirectoryProperty at configuration time, injects FileSystemOperations
// (Gradle's own execution-time-safe service) instead of touching `project`:
abstract class MyCopyTask : DefaultTask() {
    @get:InputDirectory abstract val source: DirectoryProperty
    @get:OutputDirectory abstract val destination: DirectoryProperty
    @get:Inject abstract val fs: FileSystemOperations
    @TaskAction
    fun action() {
        fs.copy {
            from(source)
            into(destination)
        }
    }
}
```

### Verifying configuration-cache reuse (the SC4 proof mechanism)
```kotlin
// Source: https://docs.gradle.org/current/userguide/configuration_cache_debugging.html
// (Gradle's own recommended TestKit pattern for asserting reuse — the literal log-line check the
// phase's own SC4 wording is built around)
runner().withArguments("--configuration-cache", "myTask").build()          // first build: writes the cache
val result = runner().withArguments("--configuration-cache", "myTask").build()  // second: should reuse
require(result.output.contains("Reusing configuration cache."))
```
For a real (non-TestKit) verification in this repo, the equivalent is two plain, consecutive
`./gradlew --configuration-cache <task>` invocations from the shell, grepping the second run's console
output for the same literal string.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| `DerivedTastyLoadSweep` as a JVM-singleton `object` with `by lazy` reader/classloader | A per-test-class-scoped instance (plain `class` + JUnit5 lifecycle hook) | This phase (not yet actioned; recommended by Phase 40/40.1's own deferred-items.md, confirmed by this research) | Removes the cross-test dotc-state-leakage flake at its root, without paying Gradle-level `forkEvery` JVM-startup cost |
| Sequential-only JUnit5 execution across all six Kotlin test modules | Class-level concurrent execution for the three modules with no shared mutable test state | This phase | Real, measured wall-clock reduction for `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`'s own test tasks |
| No configuration-cache use anywhere in this build | `org.gradle.configuration-cache=true`, verified compatible | This phase | Second-and-later local/CI builds skip re-evaluating every `build.gradle.kts` from scratch — a build-time win independent of and additive to Phase 44's own worktree-parallelism win |

**Deprecated/outdated:** nothing in this domain is deprecated — all three mechanisms (JUnit5 parallel config,
Gradle CC, per-test-class JUnit5 lifecycle scoping) are current, stable, first-class features of the pinned
toolchain versions.

## Open Questions

1. **Which JUnit5 lifecycle mechanism should own `DerivedTastyLoadSweep`'s per-test-class scoping — `@TestInstance(PER_CLASS)` + a lazy instance property, or a shared `Extension`?**
   - What we know: both `TargetNameSpikeTest` and `Http4kConsumerProofTest` call into `DerivedTastyLoadSweep`;
     an `Extension` (registered via `@ExtendWith` on both classes, or a `@Testable`-adjacent shared base) avoids
     duplicating the "create in `@BeforeAll`, close in `@AfterAll`" boilerplate twice.
   - What's unclear: whether `Http4kConsumerProofTest` already uses `@TestInstance` for unrelated reasons
     (worth checking before choosing) — not read as part of this research pass beyond the `sweep()` call site.
   - Recommendation: the planner/executor should read `Http4kConsumerProofTest.kt`'s class-level annotations
     before choosing; either mechanism satisfies SPEED-03's own literal wording ("scoped per test class").

2. **Will `--configuration-cache` surface problems beyond the two candidates this research found?**
   - What we know: two concrete candidate locations are identified (one HIGH-confidence confirmed pattern,
     one MEDIUM-confidence candidate), and the four purity-check tasks look CC-safe on static inspection.
   - What's unclear: static analysis cannot see every CC rule (e.g., Provider-chain serialization edge cases,
     `maven-publish`'s own internal task implementations, `java-gradle-plugin`'s generated tasks) — only a
     real run's report is authoritative.
   - Recommendation: treat this research's CC findings as a prioritized starting list, not an exhaustive one;
     the plan's own verification step must be a real `--configuration-cache` run against the report, not a
     checklist derived solely from this document.

3. **Does enabling `--configuration-cache` interact with Phase 44's own `scripts/blanket-gate.sh` worktree-parallelism mechanism (separate `GRADLE_USER_HOME` per leg)?**
   - What we know: configuration-cache state is stored under each project's own `.gradle/configuration-cache/`
     directory (project-local, not `GRADLE_USER_HOME`-scoped), and Phase 44's worktrees are already
     full, separate checkouts (separate `.gradle/` directories by construction).
   - What's unclear: whether a stale configuration-cache entry inside an ephemeral worktree could ever leak
     between blanket-gate runs (unlikely, since each worktree is created fresh, but not verified here).
   - Recommendation: not a blocking question for this phase's own three SPEED requirements (none of which
     depend on `blanket-gate.sh`'s own worktree mechanism); worth a one-line sanity check during
     implementation, not upfront research.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 5.14.4 / JUnit Platform 1.14.4 (Gradle's `useJUnitPlatform()`) |
| Config file | None — all JUnit config lives in per-module `tasks.test { systemProperty(...) }` blocks (no `junit-platform.properties` file exists or is being introduced) |
| Quick run command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test` (JUnit5-parallel scope) / `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test --rerun-tasks` (flake-repro scope) |
| Full suite command | `./gradlew check --rerun-tasks` (per Phase 44's own `scripts/blanket-gate.sh`, one command per Scala leg) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| SPEED-03 | `TargetNameSpikeTest`/`DerivedTastyLoadSweep` pass N consecutive times, combined-module invocation | integration (real Gradle + real dotc reflection) | `for i in $(seq 1 N); do ./gradlew :kettle-tasty-emitter:test :kettle-testkit:test --rerun-tasks \|\| break; done` | ✅ — tests already exist (`TargetNameSpikeTest.kt`); the repeat-loop itself is a Wave-0/plan-level shell mechanism, not a new test file |
| SPEED-04 | JUnit5 parallel execution enabled for the three safe modules, sequential confirmed for the other three, zero new flakes across N runs, measured wall-clock reduction | mechanical config-diff check + real timed runs | `git diff --stat -- '*/build.gradle.kts'` (confirms exactly 3 files touched) + `time ./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test --rerun-tasks` (before/after) + an N-run repeat loop | ✅ — no new test files needed, only `build.gradle.kts` edits + a timed/repeated real run |
| SPEED-05 | `--configuration-cache` succeeds with zero unresolved problems; second consecutive build reuses the cache | smoke / real Gradle invocation | `./gradlew --configuration-cache check` then `./gradlew --configuration-cache check` again, grepping for `Reusing configuration cache.` and a `0 problems` count in the configuration-cache report | ✅ — no new test files; the configuration-cache-report.html Gradle itself generates IS the evidence artifact |

### Sampling Rate
- **Per task commit:** the specific module/scope command above for whichever requirement that task addresses
  (e.g., after the `DerivedTastyLoadSweep` refactor, run `:kettle-tasty-emitter:test :kettle-testkit:test`
  at least twice before moving on).
- **Per wave merge:** the N-run repeat-execution checks for SPEED-03/SPEED-04, plus a real
  `--configuration-cache` round-trip for SPEED-05.
- **Phase gate:** `scripts/blanket-gate.sh` (both Scala legs) with `--configuration-cache` added to
  `KETTLE_GATE_GRADLE_ARGS` for at least one of the phase-gate runs, since SC3's own wording ("the project's
  real Gradle invocations") is most convincingly proven by the SAME command the project actually uses for its
  real gate, not a synthetic single-task smoke test alone.

### Wave 0 Gaps
None — every SC-required behavior is proven by real Gradle invocations against existing test files and
existing build scripts; no new test source files or fixtures are needed for this phase. The only "test
infrastructure" work IS the phase's own implementation (the `DerivedTastyLoadSweep` refactor, the
`systemProperty` additions, and the `gradle.properties`/`build.gradle.kts` configuration-cache fixes).

## Sources

### Primary (HIGH confidence)
- Direct repository read (2026-09-18): `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt`,
  `TargetNameSpikeTest.kt`, `Http4kConsumerProofTest.kt` (grep for call sites) — the flake root-cause analysis.
- Direct repository read: every `build.gradle.kts` in the repo (root + 10 modules) via targeted `grep`/`Read`
  for `tasks.test`, `useJUnitPlatform`, `systemProperty`, `jvmArgumentProviders`, `doLast`/`doFirst`,
  `project.`/`rootProject.` — the configuration-cache candidate analysis and the JUnit5-parallel current-state
  analysis.
- Direct repository read: `gradle/wrapper/gradle-wrapper.properties` (Gradle 9.6.1), `gradle/libs.versions.toml`
  (JUnit 5.14.4/1.14.4), `gradle.properties` (Kotlin 2.4.0, existing `org.gradle.parallel`/`org.gradle.caching`).
- Context7 `/websites/gradle_current_userguide` — configuration cache enabling/status/requirements/debugging
  pages (opt-in status, disallowed `Task.project`-at-execution-time pattern, `ConfigurableFileCollection`/
  `Provider` fix pattern, TestKit reuse-verification pattern, Kotlin-Gradle-Plugin-supported /
  Maven-Publish-partially-supported compatibility statuses).
- Context7 `/junit-team/junit-framework` — official parallel-execution config properties and configuration-parameter
  resolution precedence (Launcher API > custom config file > system properties > default `junit-platform.properties`).
- `.planning/milestones/v1.5-phases/40.1-query-facade-supertype-fix/deferred-items.md` and
  `.planning/milestones/v1.5-phases/40-generic-array-vararg-support/deferred-items.md` — the prior phases' own
  recorded flake measurements (both directly cited and re-verified against current source, not taken on
  faith).

### Secondary (MEDIUM confidence)
- WebSearch, "Gradle 9.6 configuration cache stable GA release notes 2026" — Gradle 9.6.1 release timing
  (~June 2026) and the "configuration cache is the preferred mode as of 9.0, still opt-in" characterization
  (cross-checked against and consistent with the Context7 official-docs finding that CC is disabled by
  default).
- WebFetch of github.com/junit-team/junit5/issues/2835 — confirms the known `systemProperty`-not-applying
  failure mode is specific to Gradle's JVM Test Suites plugin DSL, which this repo does not use (its own
  `tasks.test { }` blocks are the plain, unaffected mechanism).

### Tertiary (LOW confidence)
- WebSearch summary claiming "Gradle 9 configuration cache is enabled by default" — directly CONTRADICTED by
  the Context7 official-docs finding (CC remains opt-in even in current Gradle) and therefore explicitly
  NOT used in this document's recommendations; flagged here only to record that it was checked and rejected,
  not silently dropped.

## Metadata

**Confidence breakdown:**
- Flake root cause (SPEED-03): HIGH — confirmed against real, current source across all three call sites,
  consistent with both prior phases' own independently-measured symptoms (fails standalone AND combined,
  order-sensitive, non-deterministic).
- JUnit5 parallel config (SPEED-04): HIGH on mechanism/syntax (official docs, already proven working in this
  same repo); MEDIUM on the specific `mode.default`/`mode.classes.default` starting values (a defensible
  default, not empirically tuned against this project's own suite yet).
- Configuration-cache (SPEED-05): MEDIUM — one confirmed violation pattern, one strong candidate, both
  well-grounded in official docs, but genuinely incomplete without a real `--configuration-cache` run; this
  is stated plainly rather than overclaiming completeness.

**Research date:** 2026-09-18
**Valid until:** 30 days (stable toolchain, no fast-moving dependencies; the only staleness risk is a Gradle
patch release changing configuration-cache diagnostics, unlikely to invalidate the architectural findings here)
