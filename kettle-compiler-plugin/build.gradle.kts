@file:Suppress("UnstableApiUsage")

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
        // Experimental since Kotlin 2.4.0 (KEEP-0416) -- lets this module's own source use bracket-literal
        // [...] syntax for List/MutableList construction.
        freeCompilerArgs.add("-Xcollection-literals")
        freeCompilerArgs.add("-Xcompanion-blocks-and-extensions")
        // Experimental since Kotlin 2.3.0 -- warns on ignored results from must-use functions.
        // "full" marks every function in this module as must-use too, not only stdlib's own.
        freeCompilerArgs.add("-Xreturn-value-checker=full")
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
        // constructor is gated by this marker from the 2.4 line on -- CompilerConfiguration.Internals does not
        // exist at all on kettleKotlinLine19Version/kettleKotlinLine20Version (confirmed via jar listing), so
        // this opt-in is added per compilation (default test and testKt24), never to testKt19/testKt20.
        compilerOptions.optIn.add("org.jetbrains.kotlin.config.CompilerConfiguration.Internals")
    }
}

// The single Kotlin version knob (default kettleKotlinVersion in gradle.properties,
// -PkotlinVersion=<X> to override). Deliberately a hand-built coordinate string rather than a version-catalog
// alias: alias versions are baked in at TOML-parse time and cannot be overridden per invocation.
val kotlinVersion: String = findTypedProperty<String>("kotlinVersion")
    ?: findTypedProperty<String>("kettleKotlinVersion")
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

// The other real-kotlinc lines (gradle.properties) this plugin's own bytecode must also
// run inside, since its compiled classes load into whichever live compiler invokes them. Read exactly
// like kotlinVersion above, but never selected with -PkotlinVersion -- that flag only ever changes
// kotlinVersion's own single build-time pin.
val kettleKotlinLine19Version: String = findTypedProperty<String>("kettleKotlinLine19Version")
    ?: error("kettleKotlinLine19Version (gradle.properties) is not set")
val kettleKotlinLine20Version: String = findTypedProperty<String>("kettleKotlinLine20Version")
    ?: error("kettleKotlinLine20Version (gradle.properties) is not set")
val kettleKotlinLine24Version: String = findTypedProperty<String>("kettleKotlinLine24Version")
    ?: error("kettleKotlinLine24Version (gradle.properties) is not set")

// Which Scala 3 version the acceptance oracle runs with (ScalaOracle, mirrored verbatim from
// kettle-tasty-emitter). The default and both matrix legs live in gradle.properties
// (kettleScalaLatestVersion / kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides per invocation.
val scalaTestVersion: String = findTypedProperty<String>("scalaTestVersion")
    ?: findTypedProperty<String>("kettleScalaLatestVersion")
    ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

val scalaOracle = resolvableProbe("scalaOracle")

// Version-matched kotlin-stdlib/kotlin-reflect for the OLDER-line kctfork fixture compiles
// only (never the default `test` task). kctfork's own `HostEnvironment` scan otherwise always finds this
// repo's own current-pin stdlib (kettleKotlinVersion) on the test JVM's own classpath regardless of which
// `kotlin-compiler` coordinate is forced, because that scan is a host-classpath regex match independent of
// `inheritClassPath` -- resolving the matching stdlib/reflect jars explicitly and feeding them to the
// fixture compile is the only way to force the OLDER line's own stdlib surface. Mirrors
// kettle-testkit's own `kotlin19Stdlib`/`kotlin20Stdlib` detached-configuration pattern exactly
// (non-transitive: only the single jar itself, no transitive stdlib-common/annotations pull-in).
val kctforkFixtureKt19 = detachedJarProbe("kctforkFixtureKt19")
val kctforkFixtureKt20 = detachedJarProbe("kctforkFixtureKt20")
val kctforkFixtureKt24 = detachedJarProbe("kctforkFixtureKt24")

// The consumer-side kotlin-reflect.jar at this build's own Kotlin pin, for tests that run a Scala consumer
// with and without it. kotlin-compiler drags in an unrelated, much older kotlin-reflect transitively.
val kotlinReflectProbe = detachedJarProbe("kotlinReflectProbe")

// Two extra main source sets compiling the SAME shared src/main/kotlin (plus the per-line
// compat seam) against the 1.9/2.0 kotlin-compiler jars, proving the seam -- not a second copy of the
// extractor -- is what makes the plugin's bytecode tolerate all three live-compiler API shapes.
val mainKt19 = sourceSets.create("mainKt19")
val mainKt20 = sourceSets.create("mainKt20")
val mainKt24 = sourceSets.create("mainKt24")

kotlin.sourceSets.named("mainKt19") {
    kotlin.setSrcDirs(listOf("src/main/kotlin", "src/compatPre22/kotlin", "src/compatKt19/kotlin"))
}
kotlin.sourceSets.named("mainKt20") {
    kotlin.setSrcDirs(listOf("src/main/kotlin", "src/compatPre22/kotlin", "src/compatKt20/kotlin"))
}
kotlin.sourceSets.named("mainKt24") {
    kotlin.setSrcDirs(listOf("src/main/kotlin", "src/compatKt24/kotlin"))
}
mainKt19.resources.setSrcDirs(listOf("src/main/resources"))
mainKt20.resources.setSrcDirs(listOf("src/main/resources"))
mainKt24.resources.setSrcDirs(listOf("src/main/resources"))

// mainKt20 (kettleKotlinLine20Version) still has `UnsafeDuringIrConstructionAPI`, unlike mainKt19
// (kettleKotlinLine19Version) -- see IrModuleExtractor.kt's own per-compilation opt-in comment above.
kotlin.target.compilations.named("mainKt20") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
    }
}
kotlin.target.compilations.named("mainKt24") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
    }
}

// Forces each line's own kotlin-compiler/kotlin-annotation-processing coordinate onto ONLY its own
// source set's configurations (main AND test), never touching the default
// compileClasspath/testCompileClasspath/testRuntimeClasspath. kotlin-stdlib is deliberately NEVER forced
// here: Kettle's own modules on the test runtime need their pinned stdlib.
configurations.configureEach {
    if (name.startsWith("mainKt19") || name.startsWith("testKt19")) {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin" && (requested.name.startsWith("kotlin-compiler") || requested.name.startsWith(
                    "kotlin-annotation-processing",
                ))
            ) {
                useVersion(kettleKotlinLine19Version)
                because("kettle-compiler-plugin mainKt19/testKt19 line pin")
            }
        }
    }
    if (name.startsWith("mainKt20") || name.startsWith("testKt20")) {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin" && (requested.name.startsWith("kotlin-compiler") || requested.name.startsWith(
                    "kotlin-annotation-processing",
                ))
            ) {
                useVersion(kettleKotlinLine20Version)
                because("kettle-compiler-plugin mainKt20/testKt20 line pin")
            }
        }
    }
    if (name.startsWith("mainKt24") || name.startsWith("testKt24")) {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin" && (requested.name.startsWith("kotlin-compiler") || requested.name.startsWith(
                    "kotlin-annotation-processing",
                ))
            ) {
                useVersion(kettleKotlinLine24Version)
                because("kettle-compiler-plugin mainKt24/testKt24 line pin")
            }
        }
    }
}

// The four production-module dependencies every main-shaped source set needs, declared once since
// every main-shaped source set (default main, mainKt19, mainKt20, mainKt24) compiles the identical shared
// src/main/kotlin against them.
fun DependencyHandler.kettlePluginMainDeps(configurationName: String) {
    for (it in listOf(":kettle-util", ":kettle-model", ":kettle-mapper", ":kettle-tasty-emitter")) {
        add(configurationName, project(it))
    }
}

// Every test dependency every test-shaped source set (default test, testKt19, testKt20, testKt24)
// needs, EXCEPT the two version-bearing lines (the kotlin-compiler coordinate and the kctfork.core
// alias), which each caller adds itself with its own line-matched coordinate.
fun DependencyHandler.kettlePluginTestDeps(impl: String, runtimeOnly: String) {
    add(impl, libs.tasty.query) // TastyInspector's ClassSymbol return type is otherwise unresolvable
    add(impl, libs.asm) // RuntimeContract's missingFrom() reflection fallback needs Type.getMethodDescriptor
    add(impl, project(":kettle-testkit"))
    // The differential test needs the real metadata front-end alongside the shipped IR-plugin
    // oracle. This module has no purity guard of its own to violate.
    add(impl, project(":kettle-metadata-frontend"))
    // kettle-metadata-frontend's own kotlin-metadata-jvm dep is `implementation`-scoped and does not
    // leak transitively; a direct test dep is needed to read KmConstructor.visibility for the ground-truth
    // probe -- the same dep kettle-testkit already declares for the identical reason.
    add(impl, libs.kotlin.metadata.jvm)
    // SuspendAbiConstructionAcceptanceTest drives a derived suspend facade through kettle-runtime's own
    // real FutureContinuation.callSuspend adapter -- the first kettle-compiler-plugin test needing
    // kettle-runtime on a CONSUMER's classpath (never on the derived facade's own compile classpath).
    add(impl, project(":kettle-runtime"))
    // Derives a real kotlin-stdlib class slice through the production metadata-path assembler
    add(impl, project(":kettle-consumer"))
    add(impl, libs.junit.jupiter)
    add(runtimeOnly, libs.junit.platform.launcher)
}

// Reads kotlin-line-exclusions/<line>.txt (configuration-cache-safe via
// providers.fileContents). API-ABSENT entries exclude the SOURCE file from that line's test source set;
// every other category excludes the compiled test at runtime via the per-line Test task's filter.
data class LedgerEntry(val target: String, val category: String, val reason: String)

val knownLedgerCategories =
    setOf("API-ABSENT", "CONSTRUCT-ABSENT", "K1-BEHAVIOURAL", "FIXTURE-CLASSPATH", "CEILING", "OTHER")

fun readKotlinLineLedger(line: String): List<LedgerEntry> {
    val text = providers.fileContents(layout.projectDirectory.file("kotlin-line-exclusions/$line.txt")).asText.get()
    return text.lines().asSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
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
        }.toList()
}

val ledgerKt19 = readKotlinLineLedger("kt19")
val ledgerKt20 = readKotlinLineLedger("kt20")
val ledgerKt24 = readKotlinLineLedger("kt24")
val apiAbsentKt19 = ledgerKt19.filter { it.category == "API-ABSENT" }.map { it.target }
val apiAbsentKt20 = ledgerKt20.filter { it.category == "API-ABSENT" }.map { it.target }
val apiAbsentKt24 = ledgerKt24.filter { it.category == "API-ABSENT" }.map { it.target }
val runtimeExcludedKt19 = ledgerKt19.filter { it.category != "API-ABSENT" }.map { it.target }
val runtimeExcludedKt20 = ledgerKt20.filter { it.category != "API-ABSENT" }.map { it.target }
val runtimeExcludedKt24 = ledgerKt24.filter { it.category != "API-ABSENT" }.map { it.target }

// Per-line test source sets running the SHARED src/test/kotlin suite against the matching
// mainKtNN variant -- distinct TASK NAMES (testKt19/testKt20/testKt24) are the only selector, never -PkotlinVersion.
val testKt19 = sourceSets.create("testKt19")
val testKt20 = sourceSets.create("testKt20")
val testKt24 = sourceSets.create("testKt24")

kotlin.sourceSets.named("testKt19") {
    kotlin.setSrcDirs(listOf("src/test/kotlin"))
    for (it in apiAbsentKt19) {
        kotlin.exclude("**/$it.kt")
    }
}
kotlin.sourceSets.named("testKt20") {
    kotlin.setSrcDirs(listOf("src/test/kotlin"))
    for (it in apiAbsentKt20) {
        kotlin.exclude("**/$it.kt")
    }
}
kotlin.sourceSets.named("testKt24") {
    kotlin.setSrcDirs(listOf("src/test/kotlin"))
    for (it in apiAbsentKt24) {
        kotlin.exclude("**/$it.kt")
    }
}
testKt19.resources.setSrcDirs(listOf("src/test/resources"))
testKt20.resources.setSrcDirs(listOf("src/test/resources"))
testKt24.resources.setSrcDirs(listOf("src/test/resources"))

// The shared src/test/kotlin suite uses `internal` members of main (the compat seam, resolveOutputDir())
// through associateWith, exactly like mainKt19/mainKt20 use the shared src/main/kotlin.
kotlin.target.compilations.named("testKt19") {
    associateWith(kotlin.target.compilations.getByName("mainKt19"))
}
kotlin.target.compilations.named("testKt20") {
    associateWith(kotlin.target.compilations.getByName("mainKt20"))
}
kotlin.target.compilations.named("testKt24") {
    associateWith(kotlin.target.compilations.getByName("mainKt24"))
}

// testKt20 (kettleKotlinLine20Version) still has `UnsafeDuringIrConstructionAPI`, unlike testKt19
// (kettleKotlinLine19Version) -- mirrors the main/mainKt20 per-compilation opt-in above.
kotlin.target.compilations.named("testKt20") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
    }
}

// testKt24 (kettleKotlinLine24Version) carries both markers, like the default test compilation.
kotlin.target.compilations.named("testKt24") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
        compilerOptions.optIn.add("org.jetbrains.kotlin.config.CompilerConfiguration.Internals")
    }
}

dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion") // SPI only — must NOT leak transitively
    kettlePluginMainDeps("implementation")

    "mainKt19CompileOnly"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine19Version")
    kettlePluginMainDeps("mainKt19Implementation")

    "mainKt20CompileOnly"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine20Version")
    kettlePluginMainDeps("mainKt20Implementation")

    "mainKt24CompileOnly"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine24Version")
    kettlePluginMainDeps("mainKt24Implementation")

    testImplementation("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion") // tests need the compiler on the runtime classpath
    testImplementation(libs.kctfork.core)
    kettlePluginTestDeps("testImplementation", "testRuntimeOnly")

    "testKt19Implementation"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine19Version")
    "testKt19Implementation"(libs.kctfork.core.kt19)
    kettlePluginTestDeps("testKt19Implementation", "testKt19RuntimeOnly")

    "testKt20Implementation"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine20Version")
    "testKt20Implementation"(libs.kctfork.core.kt20)
    kettlePluginTestDeps("testKt20Implementation", "testKt20RuntimeOnly")

    "testKt24Implementation"("org.jetbrains.kotlin:kotlin-compiler:$kettleKotlinLine24Version")
    "testKt24Implementation"(libs.kctfork.core.kt24)
    kettlePluginTestDeps("testKt24Implementation", "testKt24RuntimeOnly")

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")

    "kctforkFixtureKt19"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine19Version")
    "kctforkFixtureKt19"("org.jetbrains.kotlin:kotlin-reflect:$kettleKotlinLine19Version")
    "kctforkFixtureKt20"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine20Version")
    "kctforkFixtureKt20"("org.jetbrains.kotlin:kotlin-reflect:$kettleKotlinLine20Version")
    "kctforkFixtureKt24"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine24Version")
    "kctforkFixtureKt24"("org.jetbrains.kotlin:kotlin-reflect:$kettleKotlinLine24Version")

    "kotlinReflectProbe"("org.jetbrains.kotlin:kotlin-reflect:$kotlinVersion")
}

// The core fixture's ORIGINAL SOURCES, so the differential test's IR oracle
// (KettleCompilation.compileFiles(...)) can compile the exact same .kt files the fixture jar was built from.
val coreFixtureSrcDir = rootProject.layout.projectDirectory.dir("kettle-testkit/src/coreFixture/kotlin")

// The data/enum/sealed fixture's ORIGINAL SOURCES, for the differential
// IR oracle over the same kettle.dataenum.* .kt files the fixture jar was built from.
val dataEnumSealedFixtureSrcDir =
    rootProject.layout.projectDirectory.dir("kettle-testkit/src/dataEnumSealedFixture/kotlin")

// The nested-classifier fixture's ORIGINAL SOURCES, for NestedClassifierDifferentialTest's
// IR oracle over the same kettle.nested.* .kt files the fixture jar was built from.
val nestedClassifierFixtureSrcDir =
    rootProject.layout.projectDirectory.dir("kettle-testkit/src/nestedClassifierFixture/kotlin")

// The fidelity-reach fixture's ORIGINAL SOURCES, for FidelityReachDifferentialTest's
// IR oracle over the same kettle.reach.* .kt files the fixture jar was built from.
val reachFixtureSrcDir = rootProject.layout.projectDirectory.dir("kettle-testkit/src/reachFixture/kotlin")

// Shared by the default `test` task and the per-line `testKt19`/`testKt20`/`testKt24` tasks: the
// Scala oracle, fixture source dirs, and derived-stdlib classpath reordering are identical across all
// legs -- only testClassesDirs/classpath (set by each caller BEFORE invoking this function, since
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

// Runs the shared src/test/kotlin suite against kettleKotlinLine19Version
// (gradle.properties). No -PkotlinVersion selector is involved -- the task NAME is the only selector.
tasks.register<Test>("testKt19") {
    description = "Runs the compiler-plugin test suite against kettleKotlinLine19Version (gradle.properties)."
    testClassesDirs = sourceSets["testKt19"].output.classesDirs
    classpath = sourceSets["testKt19"].runtimeClasspath
    configureKettlePluginTest()
    filter {
        for (it in runtimeExcludedKt19) {
            excludeTestsMatching("dev.kettle.plugin." + it.replace('#', '.'))
        }
    }
    // Captured at configuration time (configuration-cache-safe, mirrors the scalaOracleFiles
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

// Runs the shared src/test/kotlin suite against kettleKotlinLine20Version
// (gradle.properties). No -PkotlinVersion selector is involved -- the task NAME is the only selector.
tasks.register<Test>("testKt20") {
    description = "Runs the compiler-plugin test suite against kettleKotlinLine20Version (gradle.properties)."
    testClassesDirs = sourceSets["testKt20"].output.classesDirs
    classpath = sourceSets["testKt20"].runtimeClasspath
    configureKettlePluginTest()
    filter {
        for (it in runtimeExcludedKt20) {
            excludeTestsMatching("dev.kettle.plugin." + it.replace('#', '.'))
        }
    }
    // Same mechanism as testKt19 above, scoped to kettleKotlinLine20Version's own jars.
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

// Runs the shared src/test/kotlin suite against kettleKotlinLine24Version
// (gradle.properties). No -PkotlinVersion selector is involved -- the task NAME is the only selector.
tasks.register<Test>("testKt24") {
    description = "Runs the compiler-plugin test suite against kettleKotlinLine24Version (gradle.properties)."
    testClassesDirs = sourceSets["testKt24"].output.classesDirs
    classpath = sourceSets["testKt24"].runtimeClasspath
    configureKettlePluginTest()
    filter {
        for (it in runtimeExcludedKt24) {
            excludeTestsMatching("dev.kettle.plugin." + it.replace('#', '.'))
        }
    }
    // Same mechanism as testKt19 above, scoped to kettleKotlinLine24Version's own jars.
    val kctforkFixtureKt24Files = files(kctforkFixtureKt24)
    inputs.files(kctforkFixtureKt24).withPropertyName("kctforkFixtureKt24Classpath")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            val stdlibJar = kctforkFixtureKt24Files.single { it.name.startsWith("kotlin-stdlib-") }
            val reflectJar = kctforkFixtureKt24Files.single { it.name.startsWith("kotlin-reflect-") }
            listOf(
                "-Dkettle.kctfork.stdlibJar=${stdlibJar.absolutePath}",
                "-Dkettle.kctfork.reflectJar=${reflectJar.absolutePath}",
            )
        },
    )
}

// A convenience aggregate for running the compiler-plugin suite on every Kotlin line in
// gradle.properties in one invocation. Not wired into `check` -- deliberately left to be invoked
// explicitly by CI or a developer, since running all three lines is slower than the default leg alone.
tasks.register("testAllKotlinLines") {
    group = "verification"
    description = "Runs the compiler-plugin suite on every Kotlin line in gradle.properties"
    dependsOn("test", "testKt19", "testKt20")
}
