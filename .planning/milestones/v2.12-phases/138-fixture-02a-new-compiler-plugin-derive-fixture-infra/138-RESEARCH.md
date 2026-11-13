# Phase 138: FIXTURE-02a — Build & Prove New Compiler-Plugin-Derive Fixture Infrastructure - Research

**Researched:** 2026-11-08
**Domain:** Kettle test-fixture infrastructure (JUnit 5 `DynamicTest` folder fixtures), Kotlin/Scala compiler-plugin test pipeline
**Confidence:** HIGH (every claim below is backed by a file:line read, not training-data recall)

## Summary

The existing `ConsumerFixture` (`kettle-testkit`) and `TastyDumpFixture`/`ScalaExecFixture`
(`kettle-tasty-emitter`) folder-fixture families share one discipline (`setup.properties` +
`description=` + real source files + `expected.check`, discovered and run by a `@TestFactory`
`DynamicTest` generator) but neither can express Cluster 1's shape: deriving *literal inline Kotlin
source* through the real Kettle compiler-plugin pipeline (`KettleEmittedClasspath.from`/`.fromFiles`,
`ArrowEmittedClasspath`) or through the production `DerivedJarAssembler` metadata path
(`compilePlainFixtureJar` + `DerivedJarAssembler.assemble`). Both of those entry points — and the
`internal fun compilePlainFixtureJar` helper the second mode needs — live in
`kettle-compiler-plugin`'s own `test` source set and are invisible outside that module. The new family
therefore **must live inside `kettle-compiler-plugin`**, not in the shared `kettle-testkit` module,
even though it reuses `kettle-testkit`'s shared main-source helpers (`FixtureDescription`, `ScalaOracle`,
`ConsumerJarOracle`) exactly the way `TastyDumpFixture`/`ScalaExecFixture` already do from a different
module.

All 6 named pilot files were read in full and their tag claims verified against real line numbers (see
`Phase Requirements`/`Pilot File Verification` below) — the shape variety the pilot is supposed to cover
(`fromFiles`, `arrow`, `neg`, shared-helper `also-S3`, mixed-mode `also-S2`, largest-file scale) is
exactly what each file's source shows, with one correction: `JvmStaticObjectMemberAcceptanceTest.kt` has
a THIRD `@Test` method (a raw-bytecode ASM proof) that is **not** a C1 call site and must **never** be
migrated into a fixture folder — it stays a plain Kotlin test under `kettle-test-authoring`'s
"hand-written ASM bytecode stays Kotlin" rule.

**Primary recommendation:** Add a new `dev.kettle.plugin.fixture` package under
`kettle-compiler-plugin/src/test/kotlin/`, backed by `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/<NAME>/`
folders. Each folder's `setup.properties` carries `description=`, `mode=` (`new-plugin-derive` |
`new-plugin-derive(derived-jar-mode)` — the exact strings 137-TRIAGE.md already uses), `entryPoint=`,
`expect=` (reusing `ConsumerFixture`'s 4-way `success`/`compile-error`/`crash`/`runtime-error` vocabulary
verbatim), and an optional `arrowCore=true` escape hatch. The literal Kotlin source is **not** named by
any property — every `*.kt` file physically present in the folder IS the inline source, exactly how
`ConsumerFixture`/`TastyDumpFixture` already glob `*.scala` files. One fixture folder == one original
`@Test` method (not one per call site — several pilot files share one derivation helper across multiple
`@Test`s, and each method already re-derives independently today, so folder-per-method is a cost-neutral,
not cost-increasing, migration).

## User Constraints

No `CONTEXT.md` exists for this phase (`.planning/phases/138-fixture-02a-new-compiler-plugin-derive-fixture-infra/` contains no `*-CONTEXT.md` file at research time) — there are no locked user decisions beyond the ROADMAP/REQUIREMENTS text already quoted in the task prompt. The only binding constraint is the ROADMAP's own corrected text (137-TRIAGE.md's Premise Corrections #4, carried verbatim into REQUIREMENTS.md's FIXTURE-02b note): *"Cluster 2 files with an a-verdict whose target is a new mode (for example derived-jar-mode) use FIXTURE-02a's new family, not an existing folder family."*

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| FIXTURE-02a | A new `ConsumerFixture`-family folder mechanism is built and proven for Cluster 1's shape — deriving a literal inline Kotlin source string through the real compiler-plugin pipeline, with the same `setup.properties` + real-source + `expected.check` contract, proven on a pilot batch (not the full 79/156/154) before the bulk migration wave (Phase 139) commits to the design. | `Architecture Patterns` (folder/property design), `Pilot File Verification` (6-file shape proof), `Don't Hand-Roll` (what to reuse vs. build), `Common Pitfalls` (JvmStaticObjectMemberAcceptanceTest's 3rd-method trap, `Expect` cross-module visibility, derivation-cost parity) |

## Pilot File Verification

The named 6-file pilot set was read in full (not sampled) against the triage's own tag claims. All 6 are
confirmed real and correctly tagged; one scope correction is flagged.

| # | File | Triage tag | Verified shape (file:line) |
|---|------|-----------|------------------------------|
| 1 | `ActualDeclarationKindAcceptanceTest.kt` | `fromFiles,run` | `KettleEmittedClasspath.fromFiles(tmp, [common, jvm])` at L101/L114 (2 real files, one per KMP source set); every `@Test` compiles+invokes a Scala consumer (L122-142 `run()` helper) |
| 2 | `ArrowEitherAcceptanceTest.kt` | `arrow,run` | `ArrowEmittedClasspath.output.classesDir` at L36/L55 (the shared, JVM-lifetime-cached real `arrow-core` derivation); 7 `ScalaOracle.compile` call sites, including a `neg`-shaped exhaustiveness-failure test (L177-212) and a compile-error-then-compile-success variance pair (L214-261) |
| 3 | `DataClassUnapplyAcceptanceTest.kt` | `neg` | `KettleEmittedClasspath.from` (L54-75, two fixtures: `pointFixture`/`shapesFixture`); 2 of its 7 `@Test`s are genuine negative-compile legs (`consumerResultWithoutWerror` + `assertFalse(bad.success)` + `assertTrue(bad.errorCount >= 1)` at L114-135, L144-164) |
| 4 | `ConstructorDefaultAcceptanceTest.kt` | `run,also-S3` | `fixture()`/`run()` private helpers (L105-152) called from 7 of 9 `@Test` methods; the 9th method (`the emitted TASTY contains no DefaultConstructorMarker...`, L296-331) calls `KettleEmittedClasspath.from` but **never** `ScalaOracle.compile` — it is NOT a C1 call site at all (confirms T-013's `count=2`, not `count=9`) |
| 5 | `JvmStaticObjectMemberAcceptanceTest.kt` | `also-S2,run` | IR-plugin-path site at L161 (`KettleEmittedClasspath.from`), metadata-path site at L187-211 (`compilePlainFixtureJar` + `DerivedJarAssembler.assemble` via the `deriveRegistryJar` helper, L66-79); **both sites use the IDENTICAL `FIXTURE`/`CONSUMER`/expected-string**, differing only in derivation mode — the cleanest possible proof the two `mode=` values are the only axis that needs to vary. A 3rd `@Test` (L218-242, the ASM `INVOKESTATIC` proof) calls neither `ScalaOracle.compile` — confirmed NOT a C1 site, must stay a plain Kotlin test forever |
| 6 | `ValueClassAcceptanceTest.kt` | `run,also-S3` | 19 `KettleEmittedClasspath.from` calls / 20 `ScalaOracle.compile` calls across the file; one shared helper (`assertNestedBoxedRoundTrip`, L749-789) is called from 2 `@Test`s (L792-803), confirming the `also-S3` shared-helper convention generalizes to a different file than `ConstructorDefaultAcceptanceTest`; one `@Test` (`the Arrow JvmInline value-class refusal count...`, L819-831) reads a baseline `.md` resource and has **zero** `KettleEmittedClasspath`/`ScalaOracle.compile` calls — also not a C1 site, confirming the "count call sites, not methods" discipline a second time |

**Scope correction for the plan:** when the plan enumerates which `@Test` methods in the 6 pilot files
become fixture folders, it must explicitly exclude 3 confirmed non-C1 methods:
`ConstructorDefaultAcceptanceTest`'s DefaultConstructorMarker test, `JvmStaticObjectMemberAcceptanceTest`'s
ASM/`INVOKESTATIC` test, and `ValueClassAcceptanceTest`'s baseline-count test. None of these three has a
`ScalaOracle.compile` call; migrating them would be out of scope and none should ever be deleted under
success criterion 3.

## Architecture Patterns

### Why the new family cannot live in `kettle-testkit`

`KettleEmittedClasspath` (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt:41`),
`ArrowEmittedClasspath` (`.../support/ArrowEmittedClasspath.kt:20`), and
`compilePlainFixtureJar` (`.../support/PlainFixtureJar.kt:19`, explicitly declared `internal fun`) are all
`kettle-compiler-plugin` **test**-source-set types. Kotlin `internal` visibility is scoped to the
compilation module; a different module's test source set (e.g. `kettle-testkit`'s own `src/test`) cannot
see `internal` declarations here even with a project dependency, and even the two non-`internal` objects
are simply never on `kettle-testkit`'s classpath at all (the dependency direction runs the other way:
`kettle-compiler-plugin/build.gradle.kts:107` already adds `project(":kettle-testkit")` as a **test**
dependency of `kettle-compiler-plugin`, confirmed below — not the reverse). The new family must therefore
be new Kotlin test sources inside `kettle-compiler-plugin` itself, exactly mirroring how
`kettle-tasty-emitter`'s `TastyDumpFixture`/`ScalaExecFixture` already live in *that* module (not
`kettle-testkit`) while still reusing `kettle-testkit`'s shared **main**-source helpers.

**`kettle-compiler-plugin` test source set already depends on everything the new family needs**
(`kettle-compiler-plugin/build.gradle.kts`, `kettlePluginTestDeps` function, lines ~100-115):
```
add(impl, project(":kettle-testkit"))      // FixtureDescription, ScalaOracle, ConsumerJarOracle (main sources)
add(impl, project(":kettle-consumer"))     // DerivedJarAssembler (main sources)
add(impl, project(":kettle-metadata-frontend"))
```
No new Gradle dependency is needed.

### Recommended file layout

```
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/
├── PluginDeriveFixture.kt            # spec parse + runner (mirrors ConsumerFixture.kt's shape)
└── PluginDeriveFixtureFactoryTest.kt # @TestFactory discovery (mirrors ConsumerFixtureFactoryTest.kt)

kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/
├── README.md                         # folder contract doc, mirrors consumerFixtures/README.md
└── <fixture-name>/
    ├── setup.properties
    ├── *.kt                          # one or more literal Kotlin fixture sources (no property names them)
    ├── *.scala                       # one or more Scala consumer sources (same as ConsumerFixture)
    └── expected.check
```

This is a direct structural copy of `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/fixture/` +
`kettle-tasty-emitter/src/test/resources/` (the `TastyDumpFixture`/`ScalaExecFixture` precedent), proving
the "new family per module, shared runner conventions" pattern already has one real precedent beyond
`ConsumerFixture` itself.

### `setup.properties` key design

| Key | Required | Values | Precedent |
|-----|----------|--------|-----------|
| `description` | yes | free text | `FixtureDescription.parse`, reused as-is (`kettle-testkit/src/main/kotlin/dev/kettle/testkit/FixtureDescription.kt:13`) — already fails the folder when missing/blank, no new helper needed |
| `mode` | yes | `new-plugin-derive` \| `new-plugin-derive(derived-jar-mode)` | literal strings copied from 137-TRIAGE.md's own `target` column — keeps fixture folders grep-traceable back to the triage |
| `entryPoint` | yes unless `expect=compile-error`/`crash` | `fully.qualified.Object.method` | `ConsumerFixtureSpec`/`ScalaExecFixtureSpec`'s existing convention (`ConsumerFixture.kt:91-93`) |
| `expect` | yes | `success` \| `compile-error` \| `crash` \| `runtime-error` | `ConsumerFixture.kt`'s `Expect` enum, reused verbatim (4-way outcome dispatch; see Common Pitfalls on why it must be re-declared, not imported, in the new module) |
| `scalaOptions` | no, default `-Werror` | space-separated | identical to all 3 existing families |
| `arrowCore` | no, default `false` | `true`/`false` | escape hatch for the 4 `arrow`-tagged files — when `true`, the folder's Kotlin-source glob must be empty and the runner sources its classpath from `ArrowEmittedClasspath.output.classesDir` (the JVM-lifetime-cached real vendored-arrow derivation, `ArrowEmittedClasspath.kt:31`) instead of deriving its own |

**Deliberately NOT a property key:** which `.kt` file(s) to derive. Every `*.kt` file physically present in
the fixture folder (sorted by filename for determinism) is the literal source, mirroring exactly how
`ConsumerFixture`/`TastyDumpFixture`/`ScalaExecFixture` already glob `*.scala` files
(`ConsumerFixture.kt:152-157`, `TastyDumpFixture.kt:136-137`). This is the one clean place the new family's
contract genuinely diverges from `ConsumerFixture`'s own `library=` (a Gradle-resolved external jar
property) — not a different philosophy, the same "real files in the folder are the input" philosophy
applied to Kotlin instead of a pre-built jar.

- Exactly one `*.kt` file → `KettleEmittedClasspath.from(tmp, fileName to text)` (single-file IR-plugin path).
- Two or more `*.kt` files → write each to its own path preserving filename, then
  `KettleEmittedClasspath.fromFiles(tmp, paths)`. **No explicit multiplatform/`actual`-split property is
  needed**: `KettleCompilation.compileFiles`'s own content regex
  (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt:87-95`) already
  auto-detects which files carry a top-level `actual` declaration and adds `-Xmulti-platform`/
  `-Xcommon-sources` automatically — exactly the mechanism `ActualDeclarationKindAcceptanceTest.kt`'s
  `fromFiles` pilot site already relies on with zero extra configuration.
- `mode=new-plugin-derive(derived-jar-mode)` → exactly one `*.kt` file is required (every real corpus
  example — `InterfaceDelegationMetadataPathAcceptanceTest.kt`, `JvmStaticObjectMemberAcceptanceTest.kt`'s
  metadata-path site — is single-file); route through
  `compilePlainFixtureJar(tmp, fileName, source)` → `DerivedJarAssembler.assemble(plainJar=.., classpath=[ConsumerJarOracle.kotlinStdlibJar], workRoot=.., outJar=..)`
  (`PlainFixtureJar.kt:19`, `DerivedJarAssembler.kt:67`).

### `JvmStaticObjectMemberAcceptanceTest.kt`'s mixed shape, exactly

```kotlin
// IR-plugin-path (L161): dev.kettle.plugin.JvmStaticObjectMemberAcceptanceTest.kt
val out = KettleEmittedClasspath.from(tmp, "Registry.kt" to FIXTURE.trimIndent())
// ... compile Consumer.scala against out.classesDir + kotlinStdlibJar, invoke, assertEquals("42|hello|7|companion", result)

// metadata-path (L187-211), via deriveRegistryJar() (L66-79):
val plainJar = compilePlainFixtureJar(tmp, "Registry.kt", FIXTURE, jarName = "jvmstatic-fixture.jar")
val derived = DerivedJarAssembler.assemble(plainJar = plainJar, classpath = [kotlinStdlibJar], workRoot = .., outJar = ..)
// ... compile the SAME Consumer.scala against derived.jar + kotlinStdlibJar, invoke, same assertEquals
```
Both sites share `FIXTURE`, `CONSUMER`, and the expected string byte-for-byte. The ONLY difference is
the derivation step. This means two fixture FOLDERS (one `mode=new-plugin-derive`, one
`mode=new-plugin-derive(derived-jar-mode)`) each carrying an identical `Registry.kt` + `Consumer.scala` +
`expected.check` is the correct, minimal expression of this file's mixed shape — not one folder with an
internal mode branch. The file's 3rd `@Test` (the ASM `INVOKESTATIC`/`GETSTATIC` proof, L218-242) reads
`derived.jar`'s raw class bytes directly and has no Scala consumer at all — it stays a plain Kotlin test
per `kettle-test-authoring`'s ASM rule and is excluded from this migration target entirely.

### Factory test entry point

```kotlin
// mirrors ConsumerFixtureFactoryTest.kt:18-40 and TastyDumpFixtureFactoryTest.kt
class PluginDeriveFixtureFactoryTest {
    @TestFactory
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `plugin derive fixtures`(): List<DynamicTest> {
        val root = javaClass.classLoader.getResource("pluginDeriveFixtures")
            ?.let { Path.of(it.toURI()) }
            ?: error("pluginDeriveFixtures resource directory not found on the test runtime classpath")
        val fixtures = PluginDeriveFixtureRunner.discover(root)
        check(fixtures.isNotEmpty()) { "no fixture folders found under $root" }
        return fixtures.map { dir ->
            val description = PluginDeriveFixtureSpec.parse(dir.resolve("setup.properties")).description
            val displayName = FixtureDescription.displayName(dir.name, description)
            DynamicTest.dynamicTest(displayName) {
                val tmp = Files.createTempDirectory("kettle-plugin-derive-fixture-${dir.name}")
                val result = PluginDeriveFixtureRunner.run(dir, tmp)
                println(result.diagnostics)   // print BEFORE asserting, same discipline every family uses
                check(result.passed) { result.failureMessage }
            }
        }
    }
}
```

This class is placed under `kettle-compiler-plugin/src/test/kotlin/` like every other acceptance test,
so it is automatically compiled and run by both the default `test` task AND every per-line
`testKt19`..`testKt24` task (`kettle-compiler-plugin/build.gradle.kts`'s `registerKotlinLineTestTask`
reuses the identical `src/test/kotlin`/`src/test/resources` source dirs per line) — no extra Gradle
wiring needed, matching the "no Kotlin test code or Gradle wiring is needed" promise the existing
`consumerFixtures/README.md` already makes for its own family.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Parsing/displaying the required `description=` line | a new per-family parse-and-fail helper | `dev.kettle.testkit.FixtureDescription.parse`/`.displayName` (`FixtureDescription.kt:12-17`) | already shared by `ConsumerFixture`/`ScalaExecFixture`/`TastyDumpFixture`; explicitly designed to be reused by every new family, not copied |
| Compiling/running the Scala consumer and comparing `expected.check` | a new compile-oracle | `dev.kettle.testkit.ScalaOracle.compile` + `.invokeObjectMethod` (`ScalaOracle.kt:68`) | the same isolated-classloader dotc driver every existing family already uses; re-implementing it would duplicate the `ConsoleReporter` plumbing workaround documented at `ScalaOracle.kt:95-104` |
| Deriving the plain fixture jar for `derived-jar-mode` | a new kctfork wrapper | `dev.kettle.plugin.support.compilePlainFixtureJar` (internal, same module) | already deterministic (sorted entries, `ZipEntry.time=0L`) and the exact input shape `DerivedJarAssembler.assemble` expects |
| Running the derived-jar metadata pipeline | re-implementing extract→map→emit→attribute | `dev.kettle.consumer.DerivedJarAssembler.assemble` (`DerivedJarAssembler.kt:67`) | production orchestration; this is the whole point of the `derived-jar-mode` — proving the SAME code path a real published-jar consumer uses |
| Caching the real, slow `arrow-core` derivation | re-deriving per fixture folder | `dev.kettle.plugin.support.ArrowEmittedClasspath.output` (JVM-lifetime `lazy`, `ArrowEmittedClasspath.kt:31`) | compiling real arrow-core source is, per that file's own KDoc, "by far the slowest operation in this repository's test suite" — every arrow-tagged fixture folder must share the one cached derivation, never trigger its own |

**Key insight:** every primitive the new family needs already exists and is already proven correct by the
6 pilot files' own current (pre-migration) passing state. This phase's actual engineering work is the
`setup.properties` parsing + folder-discovery + outcome-dispatch glue around those primitives — not any new
compiler-pipeline logic.

## Common Pitfalls

### Pitfall 1: `ConsumerFixture.Expect` is not visible from `kettle-compiler-plugin`

**What goes wrong:** the natural instinct is to import `dev.kettle.testkit.fixture.Expect`
(`ConsumerFixture.kt:23-41`) directly to reuse its 4-way `SUCCESS`/`COMPILE_ERROR`/`CRASH`/`RUNTIME_ERROR`
vocabulary and dispatch logic.
**Why it happens:** `Expect` and the whole `ConsumerFixtureRunner` live in `kettle-testkit`'s **test**
source set (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/fixture/ConsumerFixture.kt`), not its main
source set. A different module's test source set cannot see another module's test source set at all — only
`project(":kettle-testkit")`'s compiled **main** output is on `kettle-compiler-plugin`'s test classpath.
**How to avoid:** declare a small sibling enum/dispatch (4 branches, mirroring `ConsumerFixtureRunner.run`'s
`when (spec.expect)` block at `ConsumerFixture.kt:253-362`) inside the new `dev.kettle.plugin.fixture`
package. The duplication is small (~40 lines) and the existing `kettle-test-authoring` skill explicitly
endorses keeping near-identical small logic flat rather than introducing a shared abstraction prematurely
("Each is a flat, standalone JUnit class ... Do not introduce an abstract base class"). Promoting `Expect`
+ its dispatch logic to `kettle-testkit`'s main sources as a genuinely shared helper is a reasonable later
cleanup (flagged as an open question below) but is not required to get this pilot green.
**Warning signs:** an "unresolved reference: Expect" / "unresolved reference: fixture" compile error when
trying to import across the module boundary.

### Pitfall 2: assuming the pilot proves `Expect.CRASH`/`RUNTIME_ERROR`

**What goes wrong:** believing the 6-pilot set exercises all 4 `Expect` outcomes.
**Why it happens:** the 6 named pilot files only exercise `SUCCESS` (`run` tag) and `COMPILE_ERROR` (`neg`
tag) — no pilot file's `ScalaOracle.compile` call is followed by an assertion that the compile *itself*
throws (`CRASH`), and no pilot file's post-compile JVM invocation is asserted to throw
(`RUNTIME_ERROR`) via `expected.check`. The `RUNTIME_ERROR`-shaped case **does exist** in the wider corpus
— `InterfaceDelegationMetadataPathAcceptanceTest.kt`'s `IntCellDeleg` generality probe
(L272-288) uses `assertThrows(Throwable::class.java)` and asserts on `NoSuchMethodError`'s exact message —
but that file is not one of the 6 named pilot files, only cited as derived-jar-mode supporting evidence.
**How to avoid:** still implement all 4 `Expect` branches in the new runner (the design cost is identical
whether 2 or 4 branches are written, and Phase 139's bulk migration will need `CRASH`/`RUNTIME_ERROR`
immediately), but do not claim the pilot itself "proves" those two branches — only `SUCCESS`/`COMPILE_ERROR`
are pilot-proven; `CRASH`/`RUNTIME_ERROR` are design-complete but pilot-unproven until Phase 139.
**Warning signs:** a plan claiming "all 4 outcomes proven by the pilot" without a named pilot file backing
`CRASH` or `RUNTIME_ERROR`.

### Pitfall 3: treating "file has N `@Test` methods" as "file has N C1 call sites"

**What goes wrong:** assuming every `@Test` method in a pilot file becomes exactly one fixture folder.
**Why it happens:** 3 of the 6 pilot files (`ConstructorDefaultAcceptanceTest`, `JvmStaticObjectMemberAcceptanceTest`,
`ValueClassAcceptanceTest`) each have at least one `@Test` method that calls `KettleEmittedClasspath.from`/
derives a jar but never calls `ScalaOracle.compile` — confirmed by direct read (see Pilot File Verification
table). 137-TRIAGE.md's own `count` column already excludes these; a plan that globs "every `@Test` in
these 6 files" rather than "every `@Test` with a real `ScalaOracle.compile` call" will over-count and
attempt to migrate tests (an ASM proof, a `TastyInspector` structural check, a baseline-`.md` count check)
that have no Scala-consumer shape at all and cannot be expressed as a fixture folder.
**How to avoid:** for each pilot file, grep `ScalaOracle.compile(` inside the method body (or the private
helper it calls) before deciding a method is in scope.
**Warning signs:** a fixture folder with no real Scala consumer assertion, or a plan proposing to migrate a
pure-bytecode or pure-resource-reading test into `pluginDeriveFixtures/`.

### Pitfall 4: re-deriving the real arrow-core source per fixture folder

**What goes wrong:** a naive runner implementation calls `KettleEmittedClasspath.fromFiles` fresh for every
`arrowCore=true` fixture folder, re-running the slowest compile in the whole test suite once per folder.
**Why it happens:** the natural "derive, then compile the consumer" flow the IR-plugin-path mode uses
doesn't obviously special-case the arrow variant.
**How to avoid:** when `arrowCore=true`, skip derivation entirely and read `ArrowEmittedClasspath.output`
(a `by lazy` JVM-lifetime singleton, `ArrowEmittedClasspath.kt:22-33`) — the existing pilot file
(`ArrowEitherAcceptanceTest.kt:36,55`) already does exactly this.
**Warning signs:** the arrow-tagged fixture folders' combined wall-clock time scales linearly with folder
count instead of staying roughly constant after the first one.

## Code Examples

### Minimal `PluginDeriveFixtureSpec` shape (new file, design sketch)

```kotlin
// Source: pattern mirrors ConsumerFixtureSpec (kettle-testkit/src/test/kotlin/.../ConsumerFixture.kt:43-131)
// and TastyDumpFixtureSpec (kettle-tasty-emitter/src/test/kotlin/.../TastyDumpFixture.kt:37-100)
enum class PluginDeriveMode { IR_PLUGIN, DERIVED_JAR }
enum class PluginDeriveExpect { SUCCESS, COMPILE_ERROR, CRASH, RUNTIME_ERROR }

data class PluginDeriveFixtureSpec(
    val mode: PluginDeriveMode,
    val arrowCore: Boolean,
    val entryPointFqn: String?,
    val entryPointMethod: String?,
    val expect: PluginDeriveExpect,
    val scalaOptions: List<String>,
    val description: String,
) {
    companion object {
        fun parse(setupFile: Path): PluginDeriveFixtureSpec {
            val props = Properties().apply { Files.newBufferedReader(setupFile).use(::load) }
            fun require(key: String) = props.getProperty(key)?.trim()?.ifBlank { null }
                ?: error("$setupFile is missing required key '$key'")
            val mode = when (require("mode")) {
                "new-plugin-derive" -> PluginDeriveMode.IR_PLUGIN
                "new-plugin-derive(derived-jar-mode)" -> PluginDeriveMode.DERIVED_JAR
                else -> error("$setupFile's mode must be new-plugin-derive|new-plugin-derive(derived-jar-mode)")
            }
            // entryPoint / expect parsing identical in shape to ConsumerFixtureSpec.parse, ConsumerFixture.kt:84-129
            // ...
        }
    }
}
```

### Deriving by mode (design sketch, the one real branch point)

```kotlin
// Source: pattern composed from KettleEmittedClasspath.kt:42-47 and the deriveRegistryJar() helper in
// JvmStaticObjectMemberAcceptanceTest.kt:66-79
data class DerivedSource(val classesDir: Path, val extraSiblings: List<Path>, val warnings: List<String>)

fun deriveFor(dir: Path, spec: PluginDeriveFixtureSpec, tmp: Path): DerivedSource {
    if (spec.arrowCore) {
        val out = ArrowEmittedClasspath.output
        return DerivedSource(out.classesDir, [kotlinStdlibJar], out.kettleWarnings)
    }
    val ktFiles = Files.list(dir).use { s -> s.filter { it.extension == "kt" }.sorted(compareBy { it.name }).toList() }
    check(ktFiles.isNotEmpty()) { "$dir has no .kt source files" }
    return when (spec.mode) {
        PluginDeriveMode.IR_PLUGIN -> {
            val out = if (ktFiles.size == 1) {
                KettleEmittedClasspath.from(tmp, ktFiles.single().name to ktFiles.single().readText())
            } else {
                val written = ktFiles.map { tmp.resolve(it.name).also { dest -> Files.writeString(dest, it.readText()) } }
                KettleEmittedClasspath.fromFiles(tmp, written)
            }
            DerivedSource(out.classesDir, [kotlinStdlibJar], out.kettleWarnings)
        }
        PluginDeriveMode.DERIVED_JAR -> {
            check(ktFiles.size == 1) { "$dir: derived-jar-mode requires exactly one .kt file" }
            val plainJar = compilePlainFixtureJar(tmp, ktFiles.single().name, ktFiles.single().readText())
            val derived = DerivedJarAssembler.assemble(
                plainJar = plainJar,
                classpath = [ConsumerJarOracle.kotlinStdlibJar],
                workRoot = tmp.resolve("derive"),
                outJar = tmp.resolve("derived.jar"),
            )
            DerivedSource(derived.jar, [ConsumerJarOracle.kotlinStdlibJar], emptyList())
        }
    }
}
```

The rest of the runner (compile the folder's `*.scala` files against `classesDir + extraSiblings`,
dispatch on `expect`, compare `expected.check`) is a straight copy of `ConsumerFixtureRunner.run`'s own
tail (`ConsumerFixture.kt:253-362`), parameterized on the same 4 outcomes.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|---------------|--------|
| Scala consumer source embedded as a Kotlin triple-quoted string inside a hand-written `@Test` | a real `.scala` file inside a fixture folder, discovered by a `@TestFactory` | established for `ConsumerFixture`, not yet for compiler-plugin-derived Kotlin sources | this phase extends the same discipline to the Kotlin-source side, closing the one shape (56% of sites) `kettle-test-authoring`'s "Choose the fixture family by the input's shape" rule had no family for |
| Kotlin fixture derived once per `@Test` method, independently | same — folder-per-test does not change the derivation-cost profile | n/a, confirmed by this research | each pilot `@Test` already derives independently today; migrating to folder-per-test is cost-neutral, not a regression |

No deprecated/outdated finding applies — this is new infrastructure, not a replacement for something broken.

## Open Questions

1. **Should `ConsumerFixture.Expect` + its dispatch logic be promoted to a shared `kettle-testkit` main-source helper now, or duplicated into the new family and extracted later?**
   - What we know: the 4-way outcome dispatch (`ConsumerFixture.kt:253-362`) is real, non-trivial logic (cause-chain rendering for `CRASH`/`RUNTIME_ERROR`) that two families will now need identically.
   - What's unclear: whether this phase's pilot scope should absorb that refactor, or defer it.
   - Recommendation: duplicate for this phase (small, ~40 lines, matches the project's own "near-identical suites kept flat on purpose" precedent for 3 real-library consumer-proof classes); flag the extraction as a candidate for Phase 139's bulk-migration cleanup or a later production-readiness pass, not a blocker here.

2. **`jvmTarget`/`extraArgs` passthrough for `KettleEmittedClasspath.from`.**
   - What we know: `.from()` exposes `jvmTarget`/`extraArgs` parameters (`KettleEmittedClasspath.kt:42-47`) that none of the 6 pilot files use.
   - What's unclear: whether any of the remaining 73 non-pilot C1 files (Phase 139's scope) need either knob — this research did not re-scan the full 79-file set for `jvmTarget=`/`-Xcontext-parameters` usage, since that is explicitly out of this phase's scope per the task's own scope guard.
   - Recommendation: leave both knobs out of `setup.properties` for this pilot; Phase 139 should grep the full 79-file set for `jvmTarget` or `-Xcontext-parameters` usage before finalizing whether the contract needs an optional `jvmTarget=`/`extraArgs=` key, and add it then if any real file needs it.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 Jupiter (`@TestFactory`/`DynamicTest`), already used by every existing fixture family |
| Config file | none dedicated — `kettle-compiler-plugin/build.gradle.kts`'s `configureKettlePluginTest()` already sets `useJUnitPlatform()` project-wide for this module |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.fixture.*" --rerun` |
| Full suite command | `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test --continue` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|-------------|
| FIXTURE-02a | New fixture family discovers and runs folder fixtures (mechanism exists) | integration | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest" --rerun` | ❌ Wave 0 — class does not exist yet |
| FIXTURE-02a | 6-pilot shapes (fromFiles, arrow, neg, shared-helper, mixed-mode, largest-file) each pass through the new mechanism | integration | same command above, once pilot folders exist | ❌ Wave 0 — fixture folders do not exist yet |
| FIXTURE-02a | Pilot migration leaves no other test's outcome changed (ROADMAP SC4) | smoke | `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test --continue` (diff JUnit XML test-name lists before/after) | ❌ Wave 0 — no baseline capture exists yet |

### Sampling Rate

- **Per task commit:** `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.fixture.*" --rerun`
- **Per wave merge:** `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test --continue`
- **Phase gate:** full suite green, plus the before/after JUnit-XML name-list diff described above, before `/gsd:verify-work`

### Wave 0 Gaps

- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt` — spec parse + runner, does not exist
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixtureFactoryTest.kt` — `@TestFactory` entry point, does not exist
- [ ] `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/README.md` — folder contract doc, does not exist
- [ ] Baseline JUnit XML capture (`./gradlew :kettle-compiler-plugin:test :kettle-testkit:test --continue`, saved test-name list) taken BEFORE any pilot `@Test` method is touched — needed to satisfy ROADMAP SC4's before/after parity check; no such baseline exists yet

## Sources

### Primary (HIGH confidence — direct file reads this session)
- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-TRIAGE.md` (full read: taxonomy, per-file triage rows T-003/T-013/T-019/T-040/T-043/T-046 region, shape-variety table, Implications for Phase 138, Premise Corrections) — the authoritative Cluster-1 count/shape source
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/fixture/ConsumerFixture.kt` (full) — `Expect`, `ConsumerFixtureSpec`, `ConsumerFixtureRunner`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/fixture/ConsumerFixtureFactoryTest.kt` (full)
- `kettle-testkit/src/test/resources/consumerFixtures/README.md` (full) — folder contract doc
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/FixtureDescription.kt` (full)
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` (L1-120)
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` (L1-60)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/fixture/TastyDumpFixture.kt` (full)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/fixture/ScalaExecFixture.kt` (full)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt` (full)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/ArrowEmittedClasspath.kt` (full)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/PlainFixtureJar.kt` (full)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt` (full)
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (L1-95, `DerivedJar`/`assemble` signatures)
- `kettle-compiler-plugin/build.gradle.kts` (full) — confirmed test-source-set dependencies, per-Kotlin-line task structure
- All 6 named pilot files, read in full: `ActualDeclarationKindAcceptanceTest.kt`, `ArrowEitherAcceptanceTest.kt`, `DataClassUnapplyAcceptanceTest.kt`, `ConstructorDefaultAcceptanceTest.kt`, `JvmStaticObjectMemberAcceptanceTest.kt`, `ValueClassAcceptanceTest.kt`
- `InterfaceDelegationMetadataPathAcceptanceTest.kt` (full) — derived-jar-mode supporting evidence (not a named pilot file)
- `.claude/skills/kettle-test-authoring/SKILL.md` (full) — project fixture-authoring conventions
- `.planning/REQUIREMENTS.md` (FIXTURE-02a/02b/03 section, L205-220, L257-260)
- `node gsd-tools.cjs roadmap get-phase 138` output — ROADMAP section text
- `.planning/config.json` — confirmed `workflow.nyquist_validation: true`

No secondary/tertiary (WebSearch) sources were needed — this is entirely an internal-codebase design task.

## Metadata

**Confidence breakdown:**
- Standard stack / architecture: HIGH — every file-layout and API-signature claim is a direct file read, not inference
- Pitfalls: HIGH — all 4 pitfalls are backed by a specific file:line showing the exact trap (cross-module visibility, undercounted outcome coverage, over-counted `@Test`-to-site mapping, re-derivation cost)
- Validation architecture: HIGH for the framework/commands (directly observed in `build.gradle.kts`); the Wave-0 gap list is necessarily "does not exist yet" since this is net-new infrastructure

**Research date:** 2026-11-08
**Valid until:** until Phase 139 begins (this research's shape claims are tied to 137-TRIAGE.md's frozen snapshot at `PHASE_BASE=025f811ea47da900fb9b08034cf1ea7ecfc6655a`; a later drift re-check belongs to Phase 139, not here)
