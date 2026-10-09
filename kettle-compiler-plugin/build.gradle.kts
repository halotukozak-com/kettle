import org.gradle.api.artifacts.dsl.DependencyHandler
import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        // CompilerPluginRegistrar/CommandLineProcessor/IrGenerationExtension are all marked
        // @ExperimentalCompilerApi by the Kotlin compiler itself; this module's whole purpose is to
        // implement them, so the opt-in is project-wide rather than repeated per file.
        freeCompilerArgs.add("-opt-in=org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi")
    }
    sourceSets.named("main") {
        kotlin.srcDir("src/compatKt24/kotlin")
    }
}

// The current line's `IrBindableSymbol.getOwner()` opt-in moved off individual declarations (see
// IrModuleExtractor.kt) to a per-compilation opt-in on the default main/test compilations -- the marker
// is absent from the oldest matrix line (kettleKotlinLine19Version), so it cannot live in the shared
// src/main.
kotlin.target.compilations.named("main") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
    }
}
kotlin.target.compilations.named("test") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
        // KettleTastyPipelineTest.kt instantiates CompilerConfiguration() directly, whose no-arg
        // constructor is gated by this marker on kettleKotlinVersion's current line only --
        // CompilerConfiguration.Internals does not exist at all on kettleKotlinLine19Version/
        // kettleKotlinLine20Version (confirmed via jar listing), so this opt-in must stay scoped to the
        // default `test` compilation alone.
        compilerOptions.optIn.add("org.jetbrains.kotlin.config.CompilerConfiguration.Internals")
    }
}

// VERSCFG-02: the single Kotlin version knob (default kettleKotlinVersion in gradle.properties,
// -PkotlinVersion=<X> to override). Deliberately a hand-built coordinate string rather than a version-catalog
// alias: alias versions are baked in at TOML-parse time and cannot be overridden per invocation.
val kotlinVersion: String = (findProperty("kotlinVersion") as String?)
    ?: (findProperty("kettleKotlinVersion") as String?)
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

// KPLUG-02: the two older real-kotlinc lines (gradle.properties) this plugin's own bytecode must also
// run inside, since its compiled classes load into whichever live compiler invokes them. Read exactly
// like kotlinVersion above, but never selected with -PkotlinVersion -- that flag only ever changes
// kotlinVersion's own single build-time pin.
val kettleKotlinLine19Version: String = (findProperty("kettleKotlinLine19Version") as String?)
    ?: error("kettleKotlinLine19Version (gradle.properties) is not set")
val kettleKotlinLine20Version: String = (findProperty("kettleKotlinLine20Version") as String?)
    ?: error("kettleKotlinLine20Version (gradle.properties) is not set")

// INFRA-01 / EMIT-03: which Scala 3 version the acceptance oracle runs with. 03-07's acceptance tests in
// this module need ScalaOracle; wired now (mirrored verbatim from kettle-tasty-emitter) to avoid a second
// edit to this file in a later wave.
// VERSCFG-01: the default and both matrix legs live in gradle.properties
// (kettleScalaLatestVersion / kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides per invocation.
val scalaTestVersion: String = (findProperty("scalaTestVersion") as String?)
    ?: (findProperty("kettleScalaLatestVersion") as String?)
    ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

val scalaOracle =
    configurations.create("scalaOracle") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }

// KPLUG-03: version-matched kotlin-stdlib/kotlin-reflect for the OLDER-line kctfork fixture compiles
// only (never the default `test` task). kctfork's own `HostEnvironment` scan otherwise always finds this
// repo's own current-pin stdlib (kettleKotlinVersion) on the test JVM's own classpath regardless of which
// `kotlin-compiler` coordinate is forced, because that scan is a host-classpath regex match independent of
// `inheritClassPath` (see 76-RESEARCH.md's "Fixing the classpath/stdlib ceiling"). Mirrors
// kettle-testkit's own `kotlin19Stdlib`/`kotlin20Stdlib` detached-configuration pattern exactly
// (`isTransitive = false`: only the single jar itself, no transitive stdlib-common/annotations pull-in).
val kctforkFixtureKt19 =
    configurations.create("kctforkFixtureKt19") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }
val kctforkFixtureKt20 =
    configurations.create("kctforkFixtureKt20") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// The consumer-side kotlin-reflect.jar at this build's own Kotlin pin, for tests that run a Scala consumer
// with and without it. kotlin-compiler drags in an unrelated, much older kotlin-reflect transitively.
val kotlinReflectProbe =
    configurations.create("kotlinReflectProbe") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// KPLUG-02: two extra main source sets compiling the SAME shared src/main/kotlin (plus the per-line
// compat seam) against the 1.9/2.0 kotlin-compiler jars, proving the seam -- not a second copy of the
// extractor -- is what makes the plugin's bytecode tolerate all three live-compiler API shapes.
val mainKt19 = sourceSets.create("mainKt19")
val mainKt20 = sourceSets.create("mainKt20")

kotlin.sourceSets.named("mainKt19") {
    kotlin.setSrcDirs(listOf("src/main/kotlin", "src/compatPre22/kotlin", "src/compatKt19/kotlin"))
}
kotlin.sourceSets.named("mainKt20") {
    kotlin.setSrcDirs(listOf("src/main/kotlin", "src/compatPre22/kotlin", "src/compatKt20/kotlin"))
}
mainKt19.resources.setSrcDirs(listOf("src/main/resources"))
mainKt20.resources.setSrcDirs(listOf("src/main/resources"))

// mainKt20 (kettleKotlinLine20Version) still has `UnsafeDuringIrConstructionAPI`, unlike mainKt19
// (kettleKotlinLine19Version) -- see IrModuleExtractor.kt's own per-compilation opt-in comment above.
kotlin.target.compilations.named("mainKt20") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
    }
}

// Forces each line's own kotlin-compiler/kotlin-annotation-processing coordinate onto ONLY its own
// source set's configurations (main AND test) -- scoped the same way Phase 74's own
// kspike-force.init.gradle scoped its force, never touching the default
// compileClasspath/testCompileClasspath/testRuntimeClasspath. kotlin-stdlib is deliberately NEVER forced
// here: Kettle's own modules on the test runtime need their pinned stdlib.
configurations.configureEach {
    if (name.startsWith("mainKt19") || name.startsWith("testKt19")) {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin" &&
                (requested.name.startsWith("kotlin-compiler") || requested.name.startsWith("kotlin-annotation-processing"))
            ) {
                useVersion(kettleKotlinLine19Version)
                because("kettle-compiler-plugin mainKt19/testKt19 line pin")
            }
        }
    }
    if (name.startsWith("mainKt20") || name.startsWith("testKt20")) {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin" &&
                (requested.name.startsWith("kotlin-compiler") || requested.name.startsWith("kotlin-annotation-processing"))
            ) {
                useVersion(kettleKotlinLine20Version)
                because("kettle-compiler-plugin mainKt20/testKt20 line pin")
            }
        }
    }
}

// The four production-module dependencies every main-shaped source set needs, declared once since all
// three (default main, mainKt19, mainKt20) compile the identical shared src/main/kotlin against them.
fun DependencyHandler.kettlePluginMainDeps(configurationName: String) {
    listOf(":kettle-util", ":kettle-model", ":kettle-mapper", ":kettle-tasty-emitter").forEach {
        add(configurationName, project(it))
    }
}

// KPLUG-01/03: every test dependency every test-shaped source set (default test, testKt19, testKt20)
// needs, EXCEPT the two version-bearing lines (the kotlin-compiler coordinate and the kctfork.core
// alias), which each caller adds itself with its own line-matched coordinate.
fun DependencyHandler.kettlePluginTestDeps(impl: String, runtimeOnly: String) {
    add(impl, libs.tasty.query) // TastyInspector's ClassSymbol return type is otherwise unresolvable
    add(impl, libs.asm) // RuntimeContract's missingFrom() reflection fallback needs Type.getMethodDescriptor
    add(impl, project(":kettle-testkit"))
    // Phase 20: the differential test needs the real metadata front-end alongside the shipped IR-plugin
    // oracle. This module has no purity guard of its own to violate.
    add(impl, project(":kettle-metadata-frontend"))
    // 62-01: kettle-metadata-frontend's own kotlin-metadata-jvm dep is `implementation`-scoped and does not
    // leak transitively; a direct test dep is needed to read KmConstructor.visibility for the ground-truth
    // probe -- the same dep kettle-testkit already declares for the identical reason.
    add(impl, libs.kotlin.metadata.jvm)
    // 51-04: SuspendAbiConstructionAcceptanceTest drives a derived suspend facade through kettle-runtime's own
    // real FutureContinuation.callSuspend adapter -- the first kettle-compiler-plugin test needing
    // kettle-runtime on a CONSUMER's classpath (never on the derived facade's own compile classpath).
    add(impl, project(":kettle-runtime"))
    // 62.1-03: derives a real kotlin-stdlib class slice through the production metadata-path assembler
    add(impl, project(":kettle-consumer"))
    add(impl, libs.junit.jupiter)
    add(runtimeOnly, libs.junit.platform.launcher)
}

// KPLUG-01/03: reads kotlin-line-exclusions/<line>.txt (configuration-cache-safe via
// providers.fileContents). API-ABSENT entries exclude the SOURCE file from that line's test source set;
// every other category excludes the compiled test at runtime via the per-line Test task's filter --
// added by a later plan (76-05), not populated here.
data class LedgerEntry(val target: String, val category: String, val reason: String)

val knownLedgerCategories =
    setOf("API-ABSENT", "CONSTRUCT-ABSENT", "K1-BEHAVIOURAL", "FIXTURE-CLASSPATH", "CEILING", "OTHER")

fun readKotlinLineLedger(line: String): List<LedgerEntry> {
    val text = providers.fileContents(layout.projectDirectory.file("kotlin-line-exclusions/$line.txt")).asText.get()
    return text.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { entryLine ->
            val fields = entryLine.split("|").map { it.trim() }
            if (fields.size != 3) {
                error("kotlin-line-exclusions/$line.txt: malformed entry (expected exactly 3 '|'-separated fields): $entryLine")
            }
            val (target, category, reason) = fields
            if (category !in knownLedgerCategories) {
                error("kotlin-line-exclusions/$line.txt: unknown category '$category' in entry: $entryLine")
            }
            if (reason.isEmpty()) {
                error("kotlin-line-exclusions/$line.txt: entry carries no reason: $entryLine")
            }
            LedgerEntry(target, category, reason)
        }
}

val ledgerKt19 = readKotlinLineLedger("kt19")
val ledgerKt20 = readKotlinLineLedger("kt20")
val apiAbsentKt19 = ledgerKt19.filter { it.category == "API-ABSENT" }.map { it.target }
val apiAbsentKt20 = ledgerKt20.filter { it.category == "API-ABSENT" }.map { it.target }
val runtimeExcludedKt19 = ledgerKt19.filter { it.category != "API-ABSENT" }.map { it.target }
val runtimeExcludedKt20 = ledgerKt20.filter { it.category != "API-ABSENT" }.map { it.target }

// KPLUG-01/03: per-line test source sets running the SHARED src/test/kotlin suite against the matching
// mainKtNN variant -- distinct TASK NAMES (testKt19/testKt20) are the only selector, never -PkotlinVersion.
val testKt19 = sourceSets.create("testKt19")
val testKt20 = sourceSets.create("testKt20")

kotlin.sourceSets.named("testKt19") {
    kotlin.setSrcDirs(listOf("src/test/kotlin"))
    apiAbsentKt19.forEach { kotlin.exclude("**/$it.kt") }
}
kotlin.sourceSets.named("testKt20") {
    kotlin.setSrcDirs(listOf("src/test/kotlin"))
    apiAbsentKt20.forEach { kotlin.exclude("**/$it.kt") }
}
testKt19.resources.setSrcDirs(listOf("src/test/resources"))
testKt20.resources.setSrcDirs(listOf("src/test/resources"))

// The shared src/test/kotlin suite uses `internal` members of main (the compat seam, resolveOutputDir())
// through associateWith, exactly like mainKt19/mainKt20 use the shared src/main/kotlin.
kotlin.target.compilations.named("testKt19") {
    associateWith(kotlin.target.compilations.getByName("mainKt19"))
}
kotlin.target.compilations.named("testKt20") {
    associateWith(kotlin.target.compilations.getByName("mainKt20"))
}

// testKt20 (kettleKotlinLine20Version) still has `UnsafeDuringIrConstructionAPI`, unlike testKt19
// (kettleKotlinLine19Version) -- mirrors the main/mainKt20 per-compilation opt-in above.
kotlin.target.compilations.named("testKt20") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
    }
}

dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion") // SPI only — must NOT leak transitively (INFRA-04)
    kettlePluginMainDeps("implementation")

    "mainKt19CompileOnly"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine19Version")
    kettlePluginMainDeps("mainKt19Implementation")

    "mainKt20CompileOnly"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine20Version")
    kettlePluginMainDeps("mainKt20Implementation")

    testImplementation("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion") // tests need the compiler on the runtime classpath
    testImplementation(libs.kctfork.core)
    kettlePluginTestDeps("testImplementation", "testRuntimeOnly")

    "testKt19Implementation"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine19Version")
    "testKt19Implementation"(libs.kctfork.core.kt19)
    kettlePluginTestDeps("testKt19Implementation", "testKt19RuntimeOnly")

    "testKt20Implementation"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine20Version")
    "testKt20Implementation"(libs.kctfork.core.kt20)
    kettlePluginTestDeps("testKt20Implementation", "testKt20RuntimeOnly")

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")

    "kctforkFixtureKt19"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine19Version")
    "kctforkFixtureKt19"("org.jetbrains.kotlin:kotlin-reflect:$kettleKotlinLine19Version")
    "kctforkFixtureKt20"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine20Version")
    "kctforkFixtureKt20"("org.jetbrains.kotlin:kotlin-reflect:$kettleKotlinLine20Version")

    "kotlinReflectProbe"("org.jetbrains.kotlin:kotlin-reflect:$kotlinVersion")
}

// Phase 20: the core fixture's ORIGINAL SOURCES, so the differential test's IR oracle
// (KettleCompilation.compileFiles(...)) can compile the exact same .kt files the fixture jar was built from.
val coreFixtureSrcDir = rootProject.layout.projectDirectory.dir("kettle-testkit/src/coreFixture/kotlin")

// Phase 21 / CPARITY-02/03: the data/enum/sealed fixture's ORIGINAL SOURCES, for 21-02's differential
// IR oracle over the same kettle.dataenum.* .kt files the fixture jar was built from.
val dataEnumSealedFixtureSrcDir =
    rootProject.layout.projectDirectory.dir("kettle-testkit/src/dataEnumSealedFixture/kotlin")

// Phase 24 / 24-01: the nested-classifier fixture's ORIGINAL SOURCES, for NestedClassifierDifferentialTest's
// IR oracle over the same kettle.nested.* .kt files the fixture jar was built from.
val nestedClassifierFixtureSrcDir =
    rootProject.layout.projectDirectory.dir("kettle-testkit/src/nestedClassifierFixture/kotlin")

// Phase 24 / 24-05: the v1.1 fidelity-reach fixture's ORIGINAL SOURCES, for FidelityReachDifferentialTest's
// IR oracle over the same kettle.reach.* .kt files the fixture jar was built from.
val reachFixtureSrcDir =
    rootProject.layout.projectDirectory.dir("kettle-testkit/src/reachFixture/kotlin")

// Shared by the default `test` task and the per-line `testKt19`/`testKt20` tasks (KPLUG-01/03): the
// Scala oracle, fixture source dirs, and derived-stdlib classpath reordering are identical across all
// three legs -- only testClassesDirs/classpath (set by each caller BEFORE invoking this function, since
// it reorders `classpath`) and the test filter differ.
fun Test.configureKettlePluginTest() {
    useJUnitPlatform()
    maxHeapSize = "4g" // kctfork runs a full kotlinc in-process
    // kettle-runtime publishes its Kettle-derived kotlin-stdlib jar as an EXTRA runtimeElements artifact
    // (classifier "derived-stdlib"); kctfork needs the plain jar first, FutureContinuation needs the
    // derived-only synthetic facades still reachable (BISECT probe: reorder, not exclude).
    val plainClasspathEntries = classpath.filter { !it.name.startsWith("kotlin-stdlib-derived") }
    val derivedStdlibEntries = classpath.filter { it.name.startsWith("kotlin-stdlib-derived") }
    classpath = plainClasspathEntries + derivedStdlibEntries
    // SuspendAbiConstructionAcceptanceTest et al. run the derived suspend facade through ScalaOracle, whose
    // own execution classloader (invokeObjectMethod) is isolated from this task's own classpath above -- it
    // only sees whatever its caller explicitly lists, so the derived-stdlib jar's path is exposed below too.
    val derivedStdlibJarFiles = derivedStdlibEntries
    inputs.files(scalaOracle).withPropertyName("scalaOracleClasspath")
    inputs.files(kotlinReflectProbe).withPropertyName("kotlinReflectProbeFile")
    inputs.dir(coreFixtureSrcDir).withPropertyName("coreFixtureSrcDir")
    inputs.dir(dataEnumSealedFixtureSrcDir).withPropertyName("dataEnumSealedFixtureSrcDir")
    inputs.dir(nestedClassifierFixtureSrcDir).withPropertyName("nestedClassifierFixtureSrcDir")
    inputs.dir(reachFixtureSrcDir).withPropertyName("reachFixtureSrcDir")
    // Captured at configuration time: a CommandLineArgumentProvider is part of the task state the
    // configuration cache serializes, and reading script-level vals from inside it drags the build-script
    // object along. The classpath stays a FileCollection so `.asPath` still resolves at execution time; the
    // four source directories are fixed paths, so they are flattened to Strings here.
    val scalaOracleFiles = files(scalaOracle)
    val kotlinReflectProbeFiles = files(kotlinReflectProbe)
    val scalaOracleVersion = scalaTestVersion
    val coreFixtureSrcPath = coreFixtureSrcDir.asFile.absolutePath
    val dataEnumSealedFixtureSrcPath = dataEnumSealedFixtureSrcDir.asFile.absolutePath
    val nestedClassifierFixtureSrcPath = nestedClassifierFixtureSrcDir.asFile.absolutePath
    val reachFixtureSrcPath = reachFixtureSrcDir.asFile.absolutePath
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracleFiles.asPath}",
                "-Dkettle.scalaOracle.version=$scalaOracleVersion",
                "-Dkettle.coreFixture.srcDir=$coreFixtureSrcPath",
                "-Dkettle.dataEnumSealedFixture.srcDir=$dataEnumSealedFixtureSrcPath",
                "-Dkettle.nestedClassifierFixture.srcDir=$nestedClassifierFixtureSrcPath",
                "-Dkettle.reachFixture.srcDir=$reachFixtureSrcPath",
                "-Dkettle.runtime.derivedStdlibJar=${derivedStdlibJarFiles.asPath}",
                "-Dkettle.kotlinReflect.jar=${kotlinReflectProbeFiles.asPath}",
            )
        },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}

tasks.test {
    configureKettlePluginTest()
}

// KPLUG-01/03: runs the shared src/test/kotlin suite against kettleKotlinLine19Version
// (gradle.properties). No -PkotlinVersion selector is involved -- the task NAME is the only selector.
tasks.register<Test>("testKt19") {
    description = "Runs the compiler-plugin test suite against kettleKotlinLine19Version (gradle.properties)."
    testClassesDirs = sourceSets["testKt19"].output.classesDirs
    classpath = sourceSets["testKt19"].runtimeClasspath
    configureKettlePluginTest()
    filter {
        runtimeExcludedKt19.forEach { excludeTestsMatching("dev.kettle.plugin." + it.replace('#', '.')) }
    }
    // KPLUG-03: captured at configuration time (configuration-cache-safe, mirrors the scalaOracleFiles
    // capture in configureKettlePluginTest()) -- selects the two jars by file-name prefix at execution
    // time, since the resolved FileCollection's own iteration order is not contractually stable.
    val kctforkFixtureKt19Files = files(kctforkFixtureKt19)
    inputs.files(kctforkFixtureKt19).withPropertyName("kctforkFixtureKt19Classpath")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            val stdlibJar = kctforkFixtureKt19Files.single { it.name.startsWith("kotlin-stdlib-") }
            val reflectJar = kctforkFixtureKt19Files.single { it.name.startsWith("kotlin-reflect-") }
            listOf(
                "-Dkettle.kctfork.stdlibJar=${stdlibJar.absolutePath}",
                "-Dkettle.kctfork.reflectJar=${reflectJar.absolutePath}",
            )
        },
    )
}

// KPLUG-01/03: runs the shared src/test/kotlin suite against kettleKotlinLine20Version
// (gradle.properties). No -PkotlinVersion selector is involved -- the task NAME is the only selector.
tasks.register<Test>("testKt20") {
    description = "Runs the compiler-plugin test suite against kettleKotlinLine20Version (gradle.properties)."
    testClassesDirs = sourceSets["testKt20"].output.classesDirs
    classpath = sourceSets["testKt20"].runtimeClasspath
    configureKettlePluginTest()
    filter {
        runtimeExcludedKt20.forEach { excludeTestsMatching("dev.kettle.plugin." + it.replace('#', '.')) }
    }
    // KPLUG-03: same mechanism as testKt19 above, scoped to kettleKotlinLine20Version's own jars.
    val kctforkFixtureKt20Files = files(kctforkFixtureKt20)
    inputs.files(kctforkFixtureKt20).withPropertyName("kctforkFixtureKt20Classpath")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            val stdlibJar = kctforkFixtureKt20Files.single { it.name.startsWith("kotlin-stdlib-") }
            val reflectJar = kctforkFixtureKt20Files.single { it.name.startsWith("kotlin-reflect-") }
            listOf(
                "-Dkettle.kctfork.stdlibJar=${stdlibJar.absolutePath}",
                "-Dkettle.kctfork.reflectJar=${reflectJar.absolutePath}",
            )
        },
    )
}

// 76-05: a convenience aggregate for running the compiler-plugin suite on every Kotlin line in
// gradle.properties in one invocation. Not wired into `check` -- CI placement is Phase 77's own scope.
tasks.register("testAllKotlinLines") {
    group = "verification"
    description = "Runs the compiler-plugin suite on every Kotlin line in gradle.properties"
    dependsOn("test", "testKt19", "testKt20")
}
