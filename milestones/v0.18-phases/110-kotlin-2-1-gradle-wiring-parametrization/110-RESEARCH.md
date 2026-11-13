# Phase 110: Kotlin 2.1.x Line + Gradle-Wiring Parametrization - Research

**Researched:** 2026-11-04

> Planner note (2026-11-04): this research covers the author side (`testKt21`) only. KTMATRIX-02's consumer side
> (the seven construct categories via kettle-testkit's real-kotlinc skew fixture) is planned in 110-03-PLAN.md;
> the plan objectives, not this file, are what executors follow. Open Question 1 was resolved in planning:
> reuse `src/compatKt20/kotlin`.
**Domain:** Gradle multi-version test-matrix refactor (de-duplicating four hand-written per-line blocks into
one parametrized mechanism) + adding Kotlin 2.1.x as a new representative test-matrix line
**Confidence:** HIGH — every claim below is either read directly from this repository's own files, fetched
live from Maven Central, or verified by direct byte-level jar-entry/`javap` inspection of the real
`kotlin-compiler-2.1.21.jar` (not training data, not carried over unverified from milestone-level research).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| KTMATRIX-02 | Kettle tests Kotlin 2.1.x as a new representative line (final patch `2.1.21`, kctfork `0.7.0`), producing a real, measured consumer-side (all seven fixture construct categories) and author-side (`testKt21`) pass/exclude count, with a named exclusion ledger (`kt21.txt`) for any genuine incompatibility | Pairing re-verified live against Maven Central (`2.1.21` confirmed the real final 2.1.x patch) and kctfork `0.7.0`'s own POM (confirmed bundles `kotlin-compiler-embeddable:2.1.0`). The two open risks the milestone-level research flagged — which opt-in set `testKt21` needs, and which compat-seam directories `mainKt21` needs — are both resolved below by direct jar/`javap` inspection of the real `2.1.21` compiler jar, not assumption. |
| KTMATRIX-05 | The per-line Gradle wiring in `kettle-compiler-plugin/build.gradle.kts` (source sets, `resolutionStrategy.eachDependency` version override, test task, exclusion-ledger read) is refactored into one parametrized mechanism before or while the four new lines are added, replacing hand-duplicated copy-paste blocks | The exact current hand-duplicated shape (all four blocks: default, `Kt19`, `Kt20`, `Kt24`) was read in full from the real `build.gradle.kts`. Roadmap success criterion 1 explicitly requires the refactor to cover the pre-existing `Kt19`/`Kt20` blocks AND the just-added `Kt24` block, not only the new `Kt21` one — see Architecture Patterns below for the concrete function-shape recommendation and the one real design choice (where the helper lives, and how it reads the version-catalog alias dynamically). |

</phase_requirements>

## Summary

This phase has two genuinely separable jobs that must both land together: (1) collapse the four existing
hand-duplicated per-line Gradle blocks (default `test`, `testKt19`, `testKt20`, `testKt24` — the last one just
added by Phase 109) into one parametrized mechanism with zero behavior change, and (2) add a fifth, genuinely
new line (`testKt21`) through that same mechanism. The milestone-level research already flagged the refactor's
exact shape and the compat-seam-directory question as unresolved "requires real compilation experiments, not
just file inspection" gaps. This phase's own research closes both gaps with direct evidence, not assumption:

1. **The opt-in question is resolved: `testKt21` needs `testKt20`'s exact (narrower) opt-in set, not `testKt24`'s
   wider one.** Direct jar-entry listing of the real `kotlin-compiler-2.1.21.jar` (downloaded live from Maven
   Central) shows `org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI` present (776 bytes,
   byte-identical to the `2.0.21` jar's own copy) and `org.jetbrains.kotlin.config.CompilerConfiguration$Internals`
   **absent** (zero matches, same as `1.9.25`/`2.0.21`, unlike `2.4.20`/`2.4.21`/`2.5.0-Beta2` where it is
   present). `mainKt21` needs `UnsafeDuringIrConstructionAPI` only; `testKt21` needs `UnsafeDuringIrConstructionAPI`
   only — mirror `mainKt20`/`testKt20` exactly, not `mainKt24`/`testKt24`.

2. **The compat-seam-directory question is resolved for two of the three seam files, by direct `javap`
   inspection of the real `2.1.21` compiler classes — and one surprising, previously-unknown finding emerged.**
   - `CompilerPluginRegistrar.getPluginId()` is **completely absent** from the class at `2.1.21` (confirmed via
     `javap -p`, identical to `1.9.25`/`2.0.21`; first appears, abstract, only at `2.4.21`). `mainKt21` needs
     the `compatPre22/kotlin/.../RegistrarCompat.kt` shape (no `override`), exactly like `mainKt19`/`mainKt20`.
   - `CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY` **exists** at `2.1.21` (confirmed via `javap`), and
     `org.jetbrains.kotlin.config.MessageCollectorAccess` (the gated `2.4.20+` shape) is **absent** from the
     `2.1.21` jar (zero matches in the jar listing, present only from `2.4.21` on). This is byte-for-byte the
     same API surface `compatKt20/kotlin/.../MessageCollectorCompat.kt` already encodes — `mainKt21` needs that
     exact shape, not `compatKt19`'s (`CLIConfigurationKeys`) or `compatKt24`'s (`MessageCollectorAccess`-gated)
     shape.
   - **New finding, not predicted by milestone-level research:** `IrFunction` at `2.1.21` already carries
     **both** the old per-field parameter accessors (`getValueParameters()`, `getExtensionReceiverParameter()`,
     `getContextReceiverParametersCount()` — all still present and abstract, identical to `2.0.21`) **and** a
     new `getParameters()`/`IrParameterKind`-shaped property (absent from both `1.9.25` and `2.0.21`). This
     dual-API window opens somewhere in the `2.1.x` line, a full minor line earlier than the milestone-level
     research's "parameters unification happened in 2.2" assumption (which was about the *context-parameter
     language syntax*, not this IR-shape property's mere existence). See Pitfall 1 below — this is a real,
     verified discovery, but **not** a reason to change what `mainKt21`'s `IrCompat.kt` seam does in this phase;
     the recommendation is still to mirror `compatPre22`'s proven old-shape functions, not the new unified one.

3. **`kt21.txt` is predicted — not assumed — to need the exact same two CONSTRUCT-ABSENT feature-exclusion
   categories as `kt20.txt`** (Arrow's vendored `Either.kt` `ExperimentalExtendedContracts` and `context(...)`
   parameter syntax, both introduced at Kotlin 2.2), since `2.1.x` genuinely predates `2.2`. It should **not**
   need `kt19.txt`'s three extra `K1-BEHAVIOURAL` multiplatform-merge entries (2.1.x is K2-default, like 2.0.21).
   This must still be confirmed by a real `./gradlew testKt21 --rerun` run, never copied forward as a starting
   file.

**Primary recommendation:** Write one parametrized Gradle function living directly inside
`kettle-compiler-plugin/build.gradle.kts` (not `buildSrc` — see Architecture Patterns for why), call it once
for each of the four lines (`Kt19`, `Kt20`, `Kt21`, `Kt24`) with each line's own parameters (version property
name, catalog alias name, compat-seam directory list, opt-in list), confirm the refactor produces byte-identical
`Test`-task behavior for the three pre-existing lines (same resolved classpaths, same pass/exclude counts), then
run the new `testKt21` task for real against the predicted `compatPre22` + `UnsafeDuringIrConstructionAPI`-only
configuration and populate `kt21.txt` from the actual observed result.

## User Constraints

No `CONTEXT.md` exists for this phase (verified: `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/`
contains no `*-CONTEXT.md` file). Scope is governed entirely by `ROADMAP.md`'s Phase 110 section and
`REQUIREMENTS.md`'s KTMATRIX-02/KTMATRIX-05 wording, both reproduced in context above.

## Standard Stack

### Core

| Component | Version | Purpose | Why Standard |
|-----------|---------|---------|---------------|
| `org.jetbrains.kotlin:kotlin-compiler` (forced via `resolutionStrategy`) | `2.1.21` | The real `kotlinc` forced onto `mainKt21`/`testKt21` | Verified live against Maven Central `maven-metadata.xml` (fetched 2026-11-04): `2.1.21` is the last entry in the `2.1.x` line (after `2.1.0`, `2.1.10`, `2.1.20`, `2.1.21` — Kotlin's `2.1.x` patch train increments by 10, not 1; this is the real numbering scheme, not a research error), all are full releases, no `-RC`/`-Beta` after `2.1.21`. Matches the milestone-level `STACK.md` and roadmap wording exactly. |
| `dev.zacsweers.kctfork:core` | `0.7.0` | In-process kctfork driver for `testKt21` | Fetched the real `core-0.7.0.pom` directly from `repo1.maven.org`: confirms the ONE bundled compiler dependency is `org.jetbrains.kotlin:kotlin-compiler-embeddable:2.1.0` (compile scope) — not `2.1.21`, not plain `kotlin-compiler`. Same override shape as every existing pairing (forcing `kotlin-compiler`/`kotlin-compiler-embeddable`/`kotlin-annotation-processing*` via the existing name-prefix predicate, unchanged). |

**Installation (exact values to add, verified):**
```properties
# gradle.properties — alongside kettleKotlinLine19Version/kettleKotlinLine20Version/kettleKotlinLine24Version
kettleKotlinLine21Version=2.1.21
```
```kotlin
// gradle/libs.versions.toml [libraries] — alongside kctfork-core-kt19/kt20/kt24
kctfork-core-kt21 = { module = "dev.zacsweers.kctfork:core", version = "0.7.0" }
```

**Version verification performed live, 2026-11-04 (re-confirming milestone-level STACK.md, not merely trusting
it):**
- `curl https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/maven-metadata.xml` — confirms
  `2.1.21` is the last published `2.1.x` version (after `2.1.0-Beta1/Beta2/RC/RC2`, `2.1.0`, `2.1.10-RC/RC2`,
  `2.1.10`, `2.1.20-Beta1/Beta2/RC/RC2/RC3`, `2.1.20`, `2.1.21-RC/RC2`, `2.1.21`); `2.2.0-Beta1` is the next
  entry, confirming no later non-prerelease `2.1.x` patch exists.
- `curl https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/0.7.0/core-0.7.0.pom` — confirms the bundled
  `kotlin-compiler-embeddable`/`kotlin-annotation-processing-embeddable`/`kotlin-annotation-processing-compiler`/
  `kotlin-stdlib` dependency is `2.1.0` across the board.
- Direct jar-entry listing of `kotlin-compiler-2.1.21.jar` (downloaded live) — see Architecture Patterns below
  for the full opt-in/compat-seam findings.

### Alternatives Considered

| Instead of | Could use | Tradeoff |
|------------|-----------|----------|
| Pin `testKt21` at `2.1.21` | Pin at `2.1.0` exactly (byte-identical to kctfork `0.7.0`'s own bundled version, a 0-patch override) | Rejected: `2.1.0` is stale the moment `2.1.10`/`2.1.20`/`2.1.21` exist as later, final, non-prerelease patches — same staleness class Phase 108 already fixed once for `2.4.20`→`2.4.21`. The override gap (`2.1.0`→`2.1.21`) is nominally a larger version-string jump than `1.9.23`→`1.9.25`, but Kotlin's own patch-train numbering (increments of 10, not 1) means this is really "3 patch releases forward," a comparable distance in kind, not an unprecedented one. |

## Architecture Patterns

### Pattern 1: Where the parametrized helper function should live — inside `kettle-compiler-plugin/build.gradle.kts`, NOT `buildSrc`

**What:** `buildSrc/src/main/kotlin/KettleGradleHelpers.kt` already exists and hosts genuinely cross-module
Gradle extension functions (`findTypedProperty`, `detachedJarProbe`, `resolvableProbe`, `registerPurityGate`) —
every one of these is consumed by multiple modules' own `build.gradle.kts` files. The per-line Kotlin test-matrix
mechanism (KTMATRIX-05's own scope) is consumed by exactly one module, `kettle-compiler-plugin`, and no other
module in this repo has (or is expected to gain) a Kotlin-line test matrix of its own.

**When to use:** Define the parametrized function as a plain top-level `fun` (or a private extension function
on `Project`) directly inside `kettle-compiler-plugin/build.gradle.kts`, in the same file, not promoted to
`buildSrc`. This keeps the refactor's diff scoped to exactly the one file ROADMAP's success criterion 1 names,
avoids inventing a premature cross-module abstraction for a single consumer, and avoids the two-file
indirection cost (a `buildSrc` change plus a call-site change) for a mechanism nothing else needs.

**Trade-off:** If a future module ever needs its own Kotlin-line matrix, the function would need to be promoted
to `buildSrc` at that point — acceptable, since that is a real second-consumer trigger, not a hypothetical one.

### Pattern 2: Parametrized function signature — one call per line, not one loop over a list

**What:** The simplest faithful parametrization is a single function taking every axis that currently varies
between the four hand-written blocks, called once per line (four calls total: `Kt19`, `Kt20`, `Kt21`, `Kt24`).
A `for (line in listOf(...))` loop over a shared data structure is tempting but adds an extra layer of
indirection (a `data class`/list just to drive the loop) for only four call sites — a plain repeated function
call, one per line, is more readable and is what the existing `kettlePluginMainDeps`/`kettlePluginTestDeps`
helper-function precedent in this same file already does (small reusable functions, not a loop-driven table).

**Axes that currently vary per line (read directly from the real file, all four blocks):**

| Axis | `Kt19` | `Kt20` | `Kt21` (new, this phase) | `Kt24` |
|------|--------|--------|--------------------------|--------|
| `gradle.properties` version key | `kettleKotlinLine19Version` | `kettleKotlinLine20Version` | `kettleKotlinLine21Version` (new) | `kettleKotlinLine24Version` |
| `libs.versions.toml` catalog alias | `kctfork-core-kt19` | `kctfork-core-kt20` | `kctfork-core-kt21` (new) | `kctfork-core-kt24` |
| `main` compat-seam dirs | `compatPre22`, `compatKt19` | `compatPre22`, `compatKt20` | `compatPre22`, **`compatKt21`?** (see Open Questions) | `compatKt24` only |
| `main` compilation opt-ins | none | `UnsafeDuringIrConstructionAPI` | `UnsafeDuringIrConstructionAPI` (verified) | `UnsafeDuringIrConstructionAPI` |
| `test` compilation opt-ins | none | `UnsafeDuringIrConstructionAPI` | `UnsafeDuringIrConstructionAPI` (verified) | `UnsafeDuringIrConstructionAPI` + `CompilerConfiguration.Internals` |
| ledger file | `kt19.txt` | `kt20.txt` | `kt21.txt` (new, header-only until run) | `kt24.txt` |

**Function shape (illustrative, not final — the plan should adapt exact parameter types to what compiles):**
```kotlin
fun Project.registerKotlinLineTestTask(
    line: String,                     // "19", "20", "21", "24" -- drives every derived name/path below
    versionPropertyName: String,      // e.g. "kettleKotlinLine21Version"
    compatSeamDirs: List<String>,     // e.g. listOf("compatPre22") -- NO per-line compat dir if reusing an
                                       // existing one, see Open Questions
    mainOptIns: List<String>,
    testOptIns: List<String>,
): TaskProvider<Test> {
    val version = findTypedProperty<String>(versionPropertyName)
        ?: error("$versionPropertyName (gradle.properties) is not set")

    // Dynamic version-catalog lookup -- the alias name is DERIVED from `line`, not passed as a typed
    // accessor, since a generic function cannot reference libs.kctfork.core.kt19/kt20/kt21/kt24 by name
    // without a per-line `when`. This is the one genuinely new Gradle-API pattern this refactor needs.
    val catalogs = project.extensions.getByType<org.gradle.api.artifacts.VersionCatalogsExtension>()
    val libs = catalogs.named("libs")
    val kctforkDependency = libs.findLibrary("kctfork-core-kt$line").orElseThrow {
        error("kctfork-core-kt$line not found in gradle/libs.versions.toml")
    }

    val mainName = "mainKt$line"
    val testName = "testKt$line"

    sourceSets.create(mainName)
    kotlin.sourceSets.named(mainName) {
        kotlin.setSrcDirs(listOf("src/main/kotlin") + compatSeamDirs.map { "src/$it/kotlin" })
    }
    sourceSets[mainName].resources.setSrcDirs(listOf("src/main/resources"))

    for (optIn in mainOptIns) {
        kotlin.target.compilations.named(mainName) {
            compileTaskProvider.configure { compilerOptions.optIn.add(optIn) }
        }
    }

    configurations.configureEach {
        if (name.startsWith(mainName) || name.startsWith(testName)) {
            resolutionStrategy.eachDependency {
                if (requested.group == "org.jetbrains.kotlin" &&
                    (requested.name.startsWith("kotlin-compiler") ||
                        requested.name.startsWith("kotlin-annotation-processing"))
                ) {
                    useVersion(version)
                    because("kettle-compiler-plugin $mainName/$testName line pin")
                }
            }
        }
    }

    val ledger = readKotlinLineLedger("kt$line") // UNCHANGED, already generic (see below)
    val apiAbsent = ledger.filter { it.category == "API-ABSENT" }.map { it.target }
    val runtimeExcluded = ledger.filter { it.category != "API-ABSENT" }.map { it.target }

    sourceSets.create(testName)
    kotlin.sourceSets.named(testName) {
        kotlin.setSrcDirs(listOf("src/test/kotlin"))
        for (it in apiAbsent) kotlin.exclude("**/$it.kt")
    }
    sourceSets[testName].resources.setSrcDirs(listOf("src/test/resources"))
    kotlin.target.compilations.named(testName) { associateWith(kotlin.target.compilations.getByName(mainName)) }
    for (optIn in testOptIns) {
        kotlin.target.compilations.named(testName) {
            compileTaskProvider.configure { compilerOptions.optIn.add(optIn) }
        }
    }

    dependencies {
        add("${mainName}CompileOnly", "org.jetbrains.kotlin:kotlin-compiler:$version")
        kettlePluginMainDeps("${mainName}Implementation")
        add("${testName}Implementation", "org.jetbrains.kotlin:kotlin-compiler:$version")
        add("${testName}Implementation", kctforkDependency)
        kettlePluginTestDeps("${testName}Implementation", "${testName}RuntimeOnly")
    }

    val fixtureProbe = detachedJarProbe("kctforkFixtureKt$line")
    dependencies {
        add("kctforkFixtureKt$line", "org.jetbrains.kotlin:kotlin-stdlib:$version")
        add("kctforkFixtureKt$line", "org.jetbrains.kotlin:kotlin-reflect:$version")
    }

    return tasks.register<Test>(testName) {
        description = "Runs the compiler-plugin test suite against $versionPropertyName (gradle.properties)."
        testClassesDirs = sourceSets[testName].output.classesDirs
        classpath = sourceSets[testName].runtimeClasspath
        configureKettlePluginTest()
        filter { for (it in runtimeExcluded) excludeTestsMatching("dev.kettle.plugin." + it.replace('#', '.')) }
        val fixtureFiles = files(fixtureProbe)
        inputs.files(fixtureProbe).withPropertyName("kctforkFixtureKt${line}Classpath")
        jvmArgumentProviders.add(
            CommandLineArgumentProvider {
                val stdlibJar = fixtureFiles.single { it.name.startsWith("kotlin-stdlib-") }
                val reflectJar = fixtureFiles.single { it.name.startsWith("kotlin-reflect-") }
                listOf(
                    "-Dkettle.kctfork.stdlibJar=${stdlibJar.absolutePath}",
                    "-Dkettle.kctfork.reflectJar=${reflectJar.absolutePath}",
                )
            },
        )
    }
}
```

Four call sites replace the four hand-written blocks:
```kotlin
registerKotlinLineTestTask("19", "kettleKotlinLine19Version", listOf("compatPre22", "compatKt19"), emptyList(), emptyList())
registerKotlinLineTestTask("20", "kettleKotlinLine20Version", listOf("compatPre22", "compatKt20"),
    listOf("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI"),
    listOf("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI"))
registerKotlinLineTestTask("21", "kettleKotlinLine21Version", listOf("compatPre22", /* see Open Questions */),
    listOf("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI"),
    listOf("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI"))
registerKotlinLineTestTask("24", "kettleKotlinLine24Version", listOf("compatKt24"),
    listOf("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI"),
    listOf("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI",
        "org.jetbrains.kotlin.config.CompilerConfiguration.Internals"))
```

**Configuration-cache safety (per `kettle-gradle-build-hygiene` skill):** everything the returned `Test` task's
`CommandLineArgumentProvider` reads must be captured into a local `val` *inside the function body, before the
`tasks.register<Test>(...)` lambda* — exactly as today's four hand-written blocks already do (`fixtureFiles`
above mirrors the existing `kctforkFixtureKt19Files` pattern). Because the function is a plain `fun`, not a
closure over outer script state, this is naturally satisfied as long as the function itself never reads a
script-level `val` from inside the `CommandLineArgumentProvider` lambda — verify with
`./gradlew :kettle-compiler-plugin:testKt21 --continue --console=plain 2>&1 | grep -i "configuration cache"`
after the refactor, on **every** line's task, not only the new one.

### Pattern 3: `readKotlinLineLedger`, `kettlePluginMainDeps`, `kettlePluginTestDeps` are already generic — do not touch them

**What:** `readKotlinLineLedger(line: String)` (lines 206-223 of the current file) already takes the line as a
plain string parameter and is called four times today (`readKotlinLineLedger("kt19")`, `"kt20"`, `"kt24"`, plus
the implicit default). `kettlePluginMainDeps(configurationName: String)` and
`kettlePluginTestDeps(impl: String, runtimeOnly: String)` are likewise already parametrized by configuration
name. These three functions need **zero changes** — the refactor's only real work is collapsing the
*source-set/opt-in/resolutionStrategy/Test-task* blocks that are NOT yet generic. Do not rewrite functions that
are already correctly parametrized.

### Pattern 4: `testKt21`'s predicted compat-seam shape — mirror `compatPre22` + a `compatKt20`-shaped `MessageCollectorCompat.kt`

Directly comparing the three seam files across Kotlin lines, verified by `javap`/jar-entry inspection of the
real `2.1.21` compiler jar against `1.9.25`/`2.0.21`/`2.4.21`:

| Seam file | `1.9.25`/`2.0.21` shape (`compatPre22` + per-line) | `2.1.21` (this phase, verified) | `2.4.21`+ shape (`compatKt24`) |
|-----------|-----------------------------------------------------|----------------------------------|-------------------------------|
| `RegistrarCompat.kt` (`pluginId`) | `CompilerPluginRegistrar.getPluginId()` **absent entirely** → declare a plain (non-`override`) property | **absent entirely**, confirmed via `javap -p` (identical bytecode shape to `1.9.25`/`2.0.21`) | present, `abstract` → must `override` |
| `IrCompat.kt` (parameter accessors) | only `getValueParameters()`/`getExtensionReceiverParameter()`/`getContextReceiverParametersCount()`, no `getParameters()` | **both** old accessors (identical to `2.0.21`) **and** a new `getParameters()`/`IrParameterKind` property (new, see Pitfall 1) | only the new unified `getParameters()`/`IrParameterKind` shape |
| `MessageCollectorCompat.kt` | `1.9.25`: `CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY`; `2.0.21`: `CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY` (ungated) | `CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY` present, ungated — **byte-identical surface to `2.0.21`**, confirmed via `javap` | `CompilerConfiguration.messageCollector`, gated by `@MessageCollectorAccess` (class confirmed absent from `2.1.21`'s jar) |

**Recommendation:** `mainKt21` should compile `src/main/kotlin` + `src/compatPre22/kotlin` (proven-safe
`RegistrarCompat.kt`/`IrCompat.kt` shapes, both confirmed to still match at `2.1.21`) + ONE more seam file
providing `kettleMessageCollector` via the `CommonConfigurationKeys` shape — byte-identical to what
`compatKt20/kotlin/.../MessageCollectorCompat.kt` already contains. This raises one real, open design
decision for the plan (not resolved by file-inspection alone — see Open Questions): whether to point
`mainKt21`'s source-set directly at the EXISTING `src/compatKt20/kotlin` directory (reuse, zero duplication,
but a name now serving two lines) or create a new `src/compatKt21/kotlin/.../MessageCollectorCompat.kt` with
identical content (preserves the established "one directory per line" naming convention, at the cost of a
byte-for-byte duplicate file). Both options compile against the verified API surface; this is a maintainability
call for the plan, not an open compilation risk.

## Don't Hand-Roll

| Problem | Don't build | Use instead | Why |
|---------|-------------|--------------|-----|
| Looking up `libs.kctfork.core.kt21`-style catalog accessors generically inside a shared function | A `when (line) { "19" -> libs.kctfork.core.kt19; ... }` dispatch, defeating the whole point of parametrizing | `project.extensions.getByType<VersionCatalogsExtension>().named("libs").findLibrary("kctfork-core-kt$line")` | Gradle's type-safe accessors (`libs.kctfork.core.kt19`) are generated per TOML entry and cannot be referenced by a computed string; the `VersionCatalogsExtension` API is the documented, supported way to look up a catalog entry dynamically by name — real Gradle API, not invented |
| Selecting which line a build/test targets | A `-PkotlinVersion`-style flag for `testKt21` | Task name only (`testKt21`), exactly like `testKt19`/`testKt20`/`testKt24` | Unchanged repo convention — `-PkotlinVersion` is reserved exclusively for the current/default line |
| Populating `kt21.txt` | Copying `kt19.txt`/`kt20.txt` entries forward (both share the same two CONSTRUCT-ABSENT categories, tempting to reuse wholesale) | Start header-only; run `./gradlew :kettle-compiler-plugin:testKt21 --rerun`; add only real, observed failures | Same `readKotlinLineLedger` hard, unconditional, configuration-time read as every prior line; content must come from a real run even when the prediction (mirror `kt20.txt`) is very likely correct |
| Verifying the refactor changed nothing for `Kt19`/`Kt20`/`Kt24` | Trusting "the code looks equivalent" | Re-run `./gradlew :kettle-compiler-plugin:testKt19 --rerun`, `testKt20 --rerun`, `testKt24 --rerun` post-refactor and diff JUnit XML pass/exclude counts against each line's own pre-refactor baseline (666/0/0/0 for `Kt24`, per Phase 109's own measured SUMMARY) | Roadmap's own success criterion 1 requires the refactor to be used by all three pre-existing lines with no behavior change — this is an empirical claim, not a code-review one |

**Key insight:** The only genuinely new Gradle mechanism this phase introduces is the dynamic version-catalog
lookup (`VersionCatalogsExtension.findLibrary`). Every other piece (`resolutionStrategy.eachDependency`,
per-compilation opt-ins, `readKotlinLineLedger`, `detachedJarProbe`, the `Test`-task shape) is a straight
parametrization of code that already exists and already works, four times over.

## Common Pitfalls

### Pitfall 1: The newly-discovered dual IR-parameter-API window at `2.1.21` is a real finding — but acting on it in THIS phase would be scope creep

**What goes wrong:** Seeing that `IrFunction.getParameters()`/`IrParameterKind` already exist at `2.1.21`
(confirmed, absent from `2.0.21`) could tempt a planner/executor into writing a NEW `compatKt21/IrCompat.kt`
using the unified-parameters shape (matching `compatKt24`'s code) instead of the proven old-accessor shape
(`compatPre22`'s code) — on the theory that "the new API is already there, so use it."

**Why it happens:** The jar evidence genuinely shows the new property exists; it is tempting to treat "exists"
as "safe and correct to use."

**How to avoid:** Do not use the new API in this phase. The real Kotlin *language* construct this unified shape
exists to serve — `context(...)` parameter syntax — is still genuinely absent at `2.1.x` (confirmed separately:
`kt19.txt`/`kt20.txt` both document this is a `2.2`-introduced *language* feature, which this phase's own line
predates). Whether `getParameters()` is even correctly/fully populated for ordinary functions at `2.1.21` (vs.
being a half-wired transitional property ahead of the real feature landing) is unverified and would require a
real compile-and-run experiment this phase does not need to perform, since the proven `compatPre22` shape is
known-safe (byte-identical old accessors, confirmed present and abstract at `2.1.21`) and `2.1.x` is explicitly
the "lowest risk" line this milestone chose specifically to host the Gradle-wiring refactor — introducing a new,
unproven IR-extraction code path in the same phase as a structural refactor stacks two risks unnecessarily.

**Warning signs:** Any ledger entry or code comment in this phase's own diff referencing `IrParameterKind` or
`getParameters()` outside of a comment explaining why it is *not* used yet.

### Pitfall 2: Refactoring and adding the new line in the wrong order hides which behavior change (if any) came from which step

**What goes wrong:** Doing the refactor and adding `testKt21` in one undifferentiated pass makes it impossible
to tell, if `testKt19`/`testKt20`/`testKt24` show a changed pass/exclude count afterward, whether the refactor
itself broke something or the new line's wiring did.

**Why it happens:** Both changes touch the same file in overlapping regions, and it is tempting to write the
parametrized function and all four call sites as a single commit for efficiency.

**How to avoid:** Sequence the work in two groups: (1) refactor the three *existing* lines (`Kt19`/`Kt20`/`Kt24`)
through the new shared function with zero parameter changes, run all three `--rerun`, and diff each one's
pass/exclude counts against its own pre-refactor baseline (`Kt24`'s is `666`/`0`/`0`/`0` from Phase 109's own
measured SUMMARY; `Kt19`/`Kt20`'s baselines should be read fresh from their own last-measured JUnit XML, not
assumed); only once all three are confirmed byte-identical, (2) add the fourth call site for `Kt21` and run
`testKt21` for the first time. This isolates "did the refactor change anything" from "what does the genuinely
new line show."

**Warning signs:** A `kt19.txt`/`kt20.txt`/`kt24.txt` content diff, or a changed pass/exclude count, appearing
in the same commit that also introduces `testKt21`.

### Pitfall 3: `mainKt21`'s compat-seam MessageCollectorCompat.kt naming choice affects whether `kt20`'s own compat directory is misleadingly shared

**What goes wrong:** If the plan chooses to point `mainKt21` directly at the existing `src/compatKt20/kotlin`
directory (the "reuse, no duplication" option from Pattern 4) without renaming or re-commenting that directory,
a future reader will see `compatKt20` compiled into `mainKt21`'s own source set and reasonably assume it is a
copy-paste mistake, not a deliberate shared seam.

**How to avoid:** If reuse is chosen, update `compatKt20/kotlin/.../MessageCollectorCompat.kt`'s own header
comment to say it covers "`2.0.x`–`2.1.x`" (or similar), not just "2.0.x", and note the reuse explicitly at both
the `mainKt20` and `mainKt21` source-set wiring call sites. If a fresh `compatKt21` copy is chosen instead, no
such risk exists, at the cost of one duplicate ~6-line file to keep in sync if the API surface is ever
re-verified to diverge between the two lines later.

**Warning signs:** A `grep -rn "compatKt20"` showing it referenced from two different `mainKtNN` source-set
blocks with no comment explaining why.

### Pitfall 4: Forgetting `kotlin-line-exclusions/kt21.txt` and the `kctfork-core-kt21` catalog alias must both exist on disk before the refactored function can be called for `"21"`

**What goes wrong:** Gradle configuration fails outright (not a test failure) the moment the fourth call site
(`registerKotlinLineTestTask("21", ...)`) is added, if either `kotlin-line-exclusions/kt21.txt` or the
`kctfork-core-kt21` TOML alias does not yet exist — both are unconditional, configuration-time reads/lookups
(`readKotlinLineLedger` via `providers.fileContents`, and `findLibrary` via the parsed catalog).

**How to avoid:** Same ordering discipline as every prior line (Phase 109's own Pitfall 2): create
`kotlin-line-exclusions/kt21.txt` (header-only) and add `kctfork-core-kt21` to `gradle/libs.versions.toml` in
the SAME step as the `gradle.properties` key, strictly before the fourth call site is added to
`build.gradle.kts`.

**Warning signs:** A Gradle configuration-phase error (not a test-execution error) the first time the fourth
call site is added.

## Code Examples

### Jar-entry evidence this research's findings rest on (reproducible)

```bash
# Confirm 2.1.21 is the real final 2.1.x patch
curl -s https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/maven-metadata.xml | grep "2\.1\."

# Confirm kctfork 0.7.0's real bundled compiler version
curl -s https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/0.7.0/core-0.7.0.pom | grep -A2 kotlin-compiler-embeddable

# Download the real jar and check opt-in markers
curl -s -o kotlin-compiler-2.1.21.jar \
  https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/2.1.21/kotlin-compiler-2.1.21.jar
unzip -l kotlin-compiler-2.1.21.jar | grep -i "CompilerConfiguration\$Internals\|UnsafeDuringIrConstructionAPI"
# -> UnsafeDuringIrConstructionAPI present (776 bytes); CompilerConfiguration$Internals absent

# Check pluginId / message collector / parameter-accessor shapes via javap
unzip -o -q kotlin-compiler-2.1.21.jar \
  org/jetbrains/kotlin/compiler/plugin/CompilerPluginRegistrar.class \
  org/jetbrains/kotlin/config/CommonConfigurationKeys.class \
  org/jetbrains/kotlin/ir/declarations/IrFunction.class
javap -p org/jetbrains/kotlin/compiler/plugin/CompilerPluginRegistrar.class   # no pluginId member at all
javap -p org/jetbrains/kotlin/config/CommonConfigurationKeys.class | grep -i message  # MESSAGE_COLLECTOR_KEY present
javap -p org/jetbrains/kotlin/ir/declarations/IrFunction.class | grep -i parameter    # BOTH old + new getParameters()
```

### `kt21.txt` initial (header-only) content, identical header format to every existing ledger
```
# One entry per line: <TestClassSimpleName or TestClassSimpleName#method> | <CATEGORY> | <reason>
# CATEGORY: API-ABSENT (excluded from the source set, Kotlin file never compiled on this line),
# CONSTRUCT-ABSENT, K1-BEHAVIOURAL, FIXTURE-CLASSPATH, CEILING, OTHER (excluded via test filter).
# Every entry must carry a reason -- no silent exclusions.
```
(No entries below the header until the real `testKt21` run names a genuine failure. Prediction, to be
confirmed empirically: the same ~57 `CONSTRUCT-ABSENT` Arrow/`context(...)` entries as `kt20.txt`, the same two
shared ground-truth `K1-BEHAVIOURAL` entries, and the same two `API-ABSENT` IR-probe-test entries — but NOT
`kt19.txt`'s three multiplatform-merge `K1-BEHAVIOURAL` entries, since `2.1.x` is K2-default like `2.0.21`.)

## State of the Art

| Old approach | Current approach | When changed | Impact |
|---------------|-------------------|---------------|--------|
| Four hand-duplicated ~60-line Gradle blocks, one per line (`Kt19`/`Kt20`/`Kt24` already exist; a fifth would have been added by copy-paste) | One parametrized function, called once per line | This phase (KTMATRIX-05) | Any future fix (e.g. the Phase 76-04 ceiling fix) now needs to be made once, not re-applied to N copies; adding a fifth/sixth line (Phase 111/112's `Kt22`/`Kt23`) becomes "one more function call with new parameters" |
| Milestone-level assumption: "parameters unification ... introduced in Kotlin 2.2" treated as a single hard cliff | This phase's own jar evidence shows a dual-API transitional window already open at `2.1.21` (old accessors AND new `getParameters()` both present) | Discovered this session (2026-11-04), via direct `javap` inspection — not previously documented anywhere in this repo | Does not change this phase's own recommendation (still use the proven old-accessor `compatPre22` shape), but is a real fact worth recording for whoever researches `2.2.x`/`2.3.x` (Phases 111/112), since it means the "cliff" is gradual, not a single version boundary |

## Open Questions

1. **Does `mainKt21` need its own `compatKt21/kotlin/.../MessageCollectorCompat.kt`, or should it reuse
   `src/compatKt20/kotlin` directly?**
   - What we know: the verified Kotlin API surface for the message-collector property is byte-identical between
     `2.0.21` and `2.1.21` (`CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY`, ungated, confirmed via `javap` on
     both jars).
   - What's unclear: whether this repo's own "one compat directory per line" convention should be preserved
     even when two lines' real needs are identical (as `kt19`/`kt20` do NOT share — their message-collector
     shapes genuinely differ), or whether sharing is preferable here specifically because the shapes are
     verified identical.
   - Recommendation: either is architecturally safe; prefer reuse (point `mainKt21` at `src/compatKt20/kotlin`
     directly, with an updated header comment per Pitfall 3) to avoid a byte-for-byte duplicate file, since this
     phase's broader goal (KTMATRIX-05) is explicitly to reduce duplication, not add a new instance of it. Flag
     for the plan checker to confirm this doesn't conflict with any unstated repo convention.

2. **Should the parametrized function's `compatSeamDirs` parameter be a `List<String>` of bare directory names
   (as shown above) or something more structured (e.g. distinguishing "shared across lines" vs. "this line
   only")?**
   - What we know: today's four blocks pass 1-2 directory names each, always as a flat list fed to
     `kotlin.setSrcDirs(listOf("src/main/kotlin", ...))`.
   - What's unclear: whether a future line (`Kt22`/`Kt23`, Phases 111/112) will need a THIRD compat seam layer
     (e.g. something between `compatPre22` and `compatKt24`'s fully-unified shape) that this phase's chosen
     parameter shape should anticipate.
   - Recommendation: keep it a flat `List<String>` for now (YAGNI — this phase has concrete evidence for
     exactly one new line's needs); Phase 111/112's own research should revisit if a third seam layer turns out
     to be needed.

3. **Exact wall-clock cost of the real `testKt21` run, and whether the three-line re-verification
   (`Kt19`/`Kt20`/`Kt24` all `--rerun` after the refactor) should run sequentially or can be parallelized.**
   - What we know: Phase 109's own measured `testKt24 --rerun` took `11m 30s` for one line alone; running
     four lines' worth of `--rerun` verification (three re-verify + one new) sequentially could plausibly
     approach 45+ minutes total.
   - What's unclear: no historical per-line timing exists for `testKt19`/`testKt20` specifically in this
     session's own research.
   - Recommendation: per `kettle-gradle-build-hygiene`, run each `--rerun` invocation in the background with
     bounded polling (`grep -n '^BUILD' LOG` at 15s+ intervals), one module-task at a time (parallel `--rerun`
     invocations in one tree risk the documented `build/` contention/race pitfall), budgeting real time for all
     four.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter:junit-jupiter`), driven through Gradle's own `Test` task type |
| Config file | `kettle-compiler-plugin/build.gradle.kts` (no separate JUnit config file; `useJUnitPlatform()` set per `configureKettlePluginTest()`, unchanged by this phase) |
| Quick run command | `./gradlew :kettle-compiler-plugin:testKt21 --tests 'SomeSpecificTest' --rerun` (once the task exists) |
| Full suite command | `./gradlew :kettle-compiler-plugin:testKt21 --rerun` (background + bounded poll, per `kettle-gradle-build-hygiene`) |

### Phase Requirements -> Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| KTMATRIX-05 | `testKt19`/`testKt20`/`testKt24` are byte-identical in behavior (same resolved classpaths, same pass/exclude counts) after being re-wired through the new shared parametrized function | integration (whole-suite Gradle `Test` tasks, re-run fresh, JUnit XML diffed against each line's own pre-refactor baseline) | `./gradlew :kettle-compiler-plugin:testKt19 --rerun`, `:testKt20 --rerun`, `:testKt24 --rerun` (each, compared against pre-refactor counts) | ✅ tasks already exist (Phase 76/109); this phase re-verifies, does not create |
| KTMATRIX-02 | `testKt21` compiles and runs the full shared `src/test/kotlin` suite against Kotlin `2.1.21` paired with kctfork `0.7.0`, via the new shared function, with a real measured pass/exclude count | integration (whole-suite Gradle `Test` task, in-process kctfork compiler, real JVM) | `./gradlew :kettle-compiler-plugin:testKt21 --rerun` | ❌ Wave 0 — the task itself does not exist yet; this phase's own deliverable |
| KTMATRIX-05 | Adding a further line after this phase requires only one new function call, not a new ~60-line block | structural/code-review (grep-based) | `grep -c "registerKotlinLineTestTask(" kettle-compiler-plugin/build.gradle.kts` should show exactly 4 calls (`19`/`20`/`21`/`24`), and `grep -c "resolutionStrategy.eachDependency"` should show exactly 1 definition site (inside the shared function), not 4+ | ❌ Wave 0 — true only once the refactor lands |

### Sampling Rate

- **Per task commit (refactor step):** After re-wiring each pre-existing line through the shared function,
  `./gradlew :kettle-compiler-plugin:test<Line> --rerun` once per line, diffing JUnit XML pass/exclude counts
  against that line's own last-known-good baseline (from the most recent SUMMARY.md or test-results archive
  that measured it).
- **Per task commit (new line step):** After wiring `testKt21` via the same function, `./gradlew
  :kettle-compiler-plugin:testKt21 --rerun` once to get the FIRST real signal.
- **Per wave merge / phase gate:** Re-run all four `--rerun`, fresh, citing JUnit XML counts for all four in
  the closing summary (per `kettle-gradle-build-hygiene`'s standing rule to confirm counts from
  `build/test-results`, not console output alone). Also re-run the configuration-cache check
  (`--continue --console=plain 2>&1 | grep -i "configuration cache"`) on at least `testKt21` and one
  re-wired line, since the refactor itself is the kind of change that rule singles out.
- **Phase gate:** All four lines green (or every exclusion in their respective ledgers carrying a real,
  reviewed, non-Kettle-bug reason), and the three pre-existing lines' counts unchanged from pre-refactor,
  before `/gsd:verify-work`.

### Wave 0 Gaps

- [ ] `gradle.properties` — add `kettleKotlinLine21Version=2.1.21`
- [ ] `gradle/libs.versions.toml` — add `kctfork-core-kt21 = { module = "dev.zacsweers.kctfork:core", version = "0.7.0" }`
- [ ] `kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt` — create, header-only, zero entries (must exist
      before the shared function's fourth call site can reference it)
- [ ] `kettle-compiler-plugin/build.gradle.kts` — write the shared parametrized function (Pattern 2), re-wire
      the three existing lines through it with zero parameter changes, verify byte-identical behavior, THEN add
      the fourth call site for `Kt21` (sequenced per Pitfall 2)
- [ ] Decide (plan-level, see Open Question 1): new `compatKt21/kotlin/.../MessageCollectorCompat.kt` vs. reuse
      of `src/compatKt20/kotlin`
- [ ] Framework install: none — JUnit 5 / Gradle `Test` task infrastructure is already fully in place and
      proven by all three existing legs

## Sources

### Primary (HIGH confidence)

- `kettle-compiler-plugin/build.gradle.kts` (read in full, this session) — the real, current `testKt19`/
  `testKt20`/`testKt24`/default-`test` wiring this phase refactors, including every per-compilation opt-in
  block, the `resolutionStrategy.eachDependency` predicate, `readKotlinLineLedger`, `kettlePluginMainDeps`,
  `kettlePluginTestDeps`, and all four `Test`-task registrations
- `gradle.properties`, `gradle/libs.versions.toml` (read in full) — real existing keys/aliases and their
  rationale comments, including the `kettleKotlinLine24Version=2.4.21`/`kctfork-core-kt24` entries Phase 109
  just added
- `kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt`, `kt20.txt`, `kt24.txt` (read in full) — real ledger
  format, categories, and the exact set of entries that differ between `kt19.txt` and `kt20.txt` (confirmed:
  identical except `kt19.txt`'s three extra `K1-BEHAVIOURAL` multiplatform-merge entries)
- `kettle-compiler-plugin/src/compatPre22/`, `compatKt19/`, `compatKt20/`, `compatKt24/` (every `.kt` file read
  in full) — the real content and version-boundary comments of every existing compat-seam file
- `buildSrc/src/main/kotlin/KettleGradleHelpers.kt` (read in full) — confirms `findTypedProperty`,
  `detachedJarProbe`, `resolvableProbe` are genuinely cross-module helpers, the basis for Pattern 1's
  recommendation to keep the new per-line function local to `kettle-compiler-plugin/build.gradle.kts`
- `.planning/phases/109-kotlin-2-4-freeze/109-RESEARCH.md`, `109-01-SUMMARY.md` (read in full) — the just-closed
  prior phase's own measured `testKt24` result (`666`/`0`/`0`/`0`, `BUILD SUCCESSFUL in 11m 30s`), its own
  jar-inspection methodology (replicated here for `2.1.21`), and its explicit hand-off note that "Phase 110's
  planner can use [the 4th hand-duplicated block] to design the shared parametrized mechanism against"
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 110 section, read directly) — exact success
  criteria and requirement-to-phase traceability used to bound this phase's scope
- `.planning/research/SUMMARY.md`, `STACK.md`, `ARCHITECTURE.md`, `PITFALLS.md` (milestone-level, read in full)
  — the kctfork↔Kotlin pairing table, generic per-line build order, and the explicitly-flagged
  compat-seam-directory gap this phase's own research closes
- `https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/maven-metadata.xml` (fetched live,
  2026-11-04) — confirms `2.1.21` is the real final `2.1.x` patch
- `https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/0.7.0/core-0.7.0.pom` (fetched live, 2026-11-04) —
  confirms the exact bundled `kotlin-compiler-embeddable:2.1.0` dependency
- Direct jar-entry listings and `javap -p` disassembly of `kotlin-compiler-1.9.25.jar`, `-2.0.21.jar`,
  `-2.1.21.jar`, `-2.4.21.jar` (all four downloaded live from Maven Central, 2026-11-04) — the basis for every
  opt-in-marker and compat-seam-shape finding in this document, including the previously-undocumented dual
  IR-parameter-API finding (Pitfall 1)
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md`, `.claude/skills/kettle-gsd-phase-workflow/SKILL.md`
  (read in full) — configuration-cache verification discipline, background-gate polling discipline, phase-scope
  discipline
- `.claude/skills/.archive/kettle-per-version-test-source-sets/SKILL.md`,
  `.claude/skills/.archive/kettle-kctfork-version-pairing/SKILL.md` (read in full) — this repo's own prior-art
  record of the per-version source-set pattern and kctfork pairing decisions

### Secondary (MEDIUM confidence)

- None — every load-bearing claim in this document traces to a primary source (live Maven Central fetch, live
  jar/`javap` inspection, or a direct read of this repository's own files).

### Tertiary (LOW confidence)

- None used.

**Note on a skill named in this phase's dispatch context:** the orchestrating prompt referenced a
`kotlin-no-indirection-wrappers` skill ("relevant if the refactor is tempted to introduce an unnecessary
wrapper class instead of a plain function"). No skill by that name exists under `.claude/skills/` or its
`.archive/` subdirectory in this repository as of 2026-11-04 (verified by directory listing and a repo-wide
`find`/`grep` for "indirection" and "wrapper"). The closest existing, actually-present guidance is
`kettle-kotlin-idiom-helpers` (plain-idiom preferences, not specifically about Gradle wrapper classes) and this
project's own general "idiomatic Kotlin, no clever/convoluted constructs" standing preference. This research's
own Pattern 1/Pattern 2 recommendations (a plain function, not a wrapper class or data-driven loop) already
satisfy that spirit; flagging the missing skill name here so the planner does not spend time searching for a
file that is not present.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — version numbers and the kctfork↔Kotlin pairing re-verified live against Maven Central,
  not merely carried over from milestone-level research
- Architecture: HIGH for the refactor shape (every pattern mirrors this repo's own existing, working code,
  plus one newly-verified Gradle API — `VersionCatalogsExtension.findLibrary` — needed for the dynamic catalog
  lookup); HIGH for the opt-in and `RegistrarCompat`/`MessageCollectorCompat` compat-seam findings (direct
  `javap`/jar-entry verification, not inferred); MEDIUM for the exact ledger-content prediction (`kt21.txt`
  mirroring `kt20.txt`), since only a real `testKt21` run can confirm it
- Pitfalls: HIGH for the configuration-cache, ledger-ordering, and refactor-sequencing pitfalls (all either
  directly verified or mechanically certain given `readKotlinLineLedger`'s known unconditional-read behavior);
  MEDIUM for the dual-IR-parameter-API finding's full implications (confirmed to exist at the bytecode level,
  but whether `getParameters()` is fully/correctly populated for ordinary functions at `2.1.21` was not itself
  tested by compiling real code against it — only its structural presence was confirmed)

**Research date:** 2026-11-04
**Valid until:** Treat Kotlin/kctfork version facts as valid for this phase's own execution window only — Kotlin
ships continuously and Maven Central's `2.1.x` line could in principle gain a later patch before this phase
executes; re-run the `maven-metadata.xml` check at implementation time if more than a few days elapse.

---
*Research completed: 2026-11-04*
*Ready for planning: yes*
