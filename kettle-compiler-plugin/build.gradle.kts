import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
                jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // Experimental since Kotlin 2.4.0 (KEEP-0416) -- lets this module's own source use bracket-literal
        // [...] syntax for List/MutableList construction.
        freeCompilerArgs.add("-Xcollection-literals")
        freeCompilerArgs.add("-Xcompanion-blocks-and-extensions")
        // Experimental since Kotlin 2.3.0 -- warns on ignored results from must-use functions.
        // "full" marks every function in this module as must-use too, not only stdlib's own.
        freeCompilerArgs.add("-Xreturn-value-checker=full")
    }
    // CompilerPluginRegistrar/CommandLineProcessor/IrGenerationExtension are all marked
    // @ExperimentalCompilerApi by the Kotlin compiler itself; this module's whole purpose is to
    // implement them, so the opt-in covers every compilation except testFixtures, whose classpath lacks the marker.
    target.compilations.configureEach {
        if (name != "testFixtures") {
            compileTaskProvider.configure {
                compilerOptions.optIn.add("org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi")
            }
        }
    }
}

// Older Kotlin lines are served from the same jar. Each band is compiled against the compiler of its own line and holds one
// KettleCompat implementation (src/main/.../compat); the jar carries all of them and the loader picks one at run time.
// Bands: K20 serves 2.0 to 2.3, K24 serves 2.4, and the shared code itself (CurrentCompat) serves 2.5 and
// newer: from 2.5 an annotation list holds IrAnnotation, a class older compilers do not have.
val compatBands = mapOf(
    "K20" to "kettleKotlinLine20Version",
    "K24" to "kettleKotlinLine24Version",
)
for ((band, versionProperty) in compatBands) {
    val bandVersion: String = findTypedProperty<String>(versionProperty) ?: error("$versionProperty (gradle.properties) is not set")
    val bandName = "compat$band"
    sourceSets.create(bandName)
    kotlin.sourceSets.named(bandName) { kotlin.setSrcDirs(listOf("src/$bandName/kotlin")) }
    dependencies {
        add("${bandName}CompileOnly", "org.jetbrains.kotlin:kotlin-compiler:$bandVersion")
        // The classes directory, not the jar: the jar contains this band.
        add("${bandName}CompileOnly", sourceSets["main"].output)
    }
    kotlin.target.compilations.named(bandName) {
        compileTaskProvider.configure {
            compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
        }
    }
}
tasks.jar {
    for (band in compatBands.keys) from(sourceSets["compat$band"].output)
}

// The current line's `IrBindableSymbol.getOwner()` opt-in moved off individual declarations (see
// IrModuleExtractor.kt) to a per-compilation opt-in on the default main/test compilations -- the marker
// is absent from the oldest matrix line (kettleKotlinLine19Version), so it cannot live in the shared
// src/main.
val unsafeDuringIrConstructionOptIn = "org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI"
val compilerConfigurationInternalsOptIn = "org.jetbrains.kotlin.config.CompilerConfiguration.Internals"
// compatPre22's IrCompat.kt still reads IrFunction.valueParameters/contextReceiverParametersCount/
// extensionReceiverParameter directly (the pre-parameters-unification shape); the marker annotating those
// members is present but unescalated on the 2.1.x line and an opt-in-required error from the 2.2.x line
// on -- only the lines still on the old accessor shape need it.
val deprecatedForRemovalCompilerApiOptIn = "org.jetbrains.kotlin.DeprecatedForRemovalCompilerApi"

kotlin.target.compilations.named("main") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add(unsafeDuringIrConstructionOptIn)
    }
}
kotlin.target.compilations.named("test") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add(unsafeDuringIrConstructionOptIn)
        // KettleTastyPipelineTest.kt instantiates CompilerConfiguration() directly, whose no-arg
        // constructor is gated by this marker from the 2.4 line on -- CompilerConfiguration.Internals does not
        // exist at all on kettleKotlinLine19Version/kettleKotlinLine20Version (confirmed via jar listing), so
        // it is added per compilation, only on lines whose compiler has the marker.
        compilerOptions.optIn.add(compilerConfigurationInternalsOptIn)
    }
}

// The single Kotlin version knob (default kettleKotlinVersion in gradle.properties,
// -PkotlinVersion=<X> to override). Deliberately a hand-built coordinate string rather than a version-catalog
// alias: alias versions are baked in at TOML-parse time and cannot be overridden per invocation.
val kotlinVersion: String = findTypedProperty<String>("kotlinVersion")
    ?: findTypedProperty<String>("kettleKotlinVersion")
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

// Which Scala 3 version the acceptance oracle runs with (ScalaOracle, mirrored verbatim from
// kettle-tasty-emitter). The default and both matrix legs live in gradle.properties
// (kettleScalaLatestVersion / kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides per invocation.
val scalaTestVersion: String = findTypedProperty<String>("scalaTestVersion")
    ?: findTypedProperty<String>("kettleScalaLatestVersion")
    ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

val scalaOracle = resolvableProbe("scalaOracle")

// The consumer-side kotlin-reflect.jar at this build's own Kotlin pin, for tests that run a Scala consumer
// with and without it. kotlin-compiler drags in an unrelated, much older kotlin-reflect transitively.
val kotlinReflectProbe = detachedJarProbe("kotlinReflectProbe")

// The kotlinx.serialization compiler plugin at this build's own Kotlin pin, for fixtures whose Kotlin side
// declares @Serializable types (setup.properties: kotlincArgs=@serialization-plugin).
val serializationPluginProbe = detachedJarProbe("serializationPluginProbe")

// The five production-module dependencies every main-shaped source set needs, declared once since
// every main-shaped source set (default main, every per-line mainKt<line>) compiles the identical shared
// src/main/kotlin against them.
fun DependencyHandler.kettlePluginMainDeps(configurationName: String) {
    for (it in listOf(":kettle-util", ":kettle-model", ":kettle-mapper", ":kettle-tasty-emitter", ":kettle-metadata-frontend")) {
        add(configurationName, project(it))
    }
}

// Every test dependency every test-shaped source set (default test, every per-line testKt<line>)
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
    add(impl, project(":kettle-runtime-reflect"))
    // Derives a real kotlin-stdlib class slice through the production metadata-path assembler
    add(impl, project(":kettle-consumer"))
    add(impl, libs.junit.jupiter)
    add(impl, libs.kotest.assertions.core)
    add(impl, testFixtures(project(":kettle-model")))
    add(impl, testFixtures(project(":kettle-util")))
    add(impl, testFixtures(project(":kettle-tasty-emitter")))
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

dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion") // SPI only — must NOT leak transitively
    kettlePluginMainDeps("implementation")

    testImplementation("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion") // tests need the compiler on the runtime classpath
    testImplementation(libs.kctfork.core)
    kettlePluginTestDeps("testImplementation", "testRuntimeOnly")
    // The jar carries every compat band; the loader lists them all, so a test run needs them on its classpath too.
    for (band in compatBands.keys) add("testRuntimeOnly", sourceSets["compat$band"].output)

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")

    "kotlinReflectProbe"("org.jetbrains.kotlin:kotlin-reflect:$kotlinVersion")
    "serializationPluginProbe"("org.jetbrains.kotlin:kotlin-serialization-compiler-plugin:$kotlinVersion")
    testImplementation("org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.13.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json-jvm:1.13.0")

    testFixturesApi(libs.kotest.assertions.core)
}

// Test fixtures stay a build-internal source set: the published artifact carries no test variant.
val javaComponent = components["java"] as AdhocComponentWithVariants
javaComponent.withVariantsFromConfiguration(configurations["testFixturesApiElements"]) { skip() }
javaComponent.withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) { skip() }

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

// The pinned Arrow sources the Arrow tests compile: a sparse clone of the pinned commit, then a manifest-driven copy
// into a flat tree. Both outputs live under build/ and are cacheable.
val (arrowTag, arrowCommit) = parseGitPin(providers.gradleProperty("kettleArrowPin").get())
val arrowManifestFile = layout.projectDirectory.file("arrow-sources.manifest")
val fetchArrowSources = tasks.register<FetchGitSources>("fetchArrowSources") {
    description = "Fetches the pinned Arrow sources (sparse clone at kettleArrowPin)."
    url.set("https://github.com/arrow-kt/arrow.git")
    commit.set(arrowCommit)
    tag.set(arrowTag)
    val coreModules = listOf("arrow-core", "arrow-atomic", "arrow-exception-utils")
    sparsePaths.set(
        coreModules.flatMap { module ->
            listOf("commonMain", "androidAndJvmMain").map { "arrow-libs/core/$module/src/$it" }
        },
    )
    outputDir.set(layout.buildDirectory.dir("arrow-clone"))
}
val prepareArrowSources = tasks.register<MergeGitSources>("prepareArrowSources") {
    description = "Merges the pinned Arrow clone into the flat tree the Arrow tests compile."
    checkoutDir.set(fetchArrowSources.flatMap { it.outputDir })
    checkout.from(fetchArrowSources.flatMap { it.outputDir }.map { it.asFileTree.matching { exclude(".git/**") } })
    manifest.set(arrowManifestFile)
    tag.set(arrowTag)
    commit.set(arrowCommit)
    outputDir.set(layout.buildDirectory.dir("generated/arrow"))
}

// Shared by the default `test` task and every per-line `testKt<line>` task: the Scala oracle, fixture
// source dirs, and derived-stdlib classpath reordering are identical across all legs -- only
// testClassesDirs/classpath (set by each caller BEFORE invoking this function, since it reorders
// `classpath`) and the test filter differ.
fun Test.configureKettlePluginTest() {
    useJUnitPlatform()
    maxHeapSize = "4g" // kctfork runs a full kotlinc in-process
    // Narrows the plugin-derive fixture factory to folders whose name contains this text.
    val fixtureFilter = findTypedProperty<String>("kettle.fixtureFilter")
    fixtureFilter?.let { systemProperty("kettle.fixtureFilter", it) }
    findTypedProperty<String>("kettle.fixtureShard")?.let { systemProperty("kettle.fixtureShard", it) }
    // Stops every plugin-derive fixture after its member-existence check instead of compiling and running Scala.
    findTypedProperty<String>("kettle.fixtureMemberCheck")?.let { systemProperty("kettle.fixtureMemberCheck", it) }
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
    // Locations differ per checkout, contents do not: relative and name-only sensitivity keep the cache key
    // identical across the self-hosted runners' workspaces, so an entry stored by one runner serves the others.
    inputs.files(scalaOracle).withPropertyName("scalaOracleClasspath").withPathSensitivity(PathSensitivity.NAME_ONLY)
    inputs.files(kotlinReflectProbe).withPropertyName("kotlinReflectProbeFile")
        .withPathSensitivity(PathSensitivity.NAME_ONLY)
    inputs.files(serializationPluginProbe).withPropertyName("serializationPluginProbeFile")
        .withPathSensitivity(PathSensitivity.NAME_ONLY)
    inputs.dir(coreFixtureSrcDir).withPropertyName("coreFixtureSrcDir").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(dataEnumSealedFixtureSrcDir).withPropertyName("dataEnumSealedFixtureSrcDir")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(nestedClassifierFixtureSrcDir).withPropertyName("nestedClassifierFixtureSrcDir")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(reachFixtureSrcDir).withPropertyName("reachFixtureSrcDir").withPathSensitivity(PathSensitivity.RELATIVE)
    dependsOn(prepareArrowSources)
    inputs.dir(prepareArrowSources.flatMap { it.outputDir }).withPropertyName("arrowSourcesDir")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(arrowManifestFile).withPropertyName("arrowManifest").withPathSensitivity(PathSensitivity.NONE)
    // Captured at configuration time: a CommandLineArgumentProvider is part of the task state the
    // configuration cache serializes, and reading script-level vals from inside it drags the build-script
    // object along. The classpath stays a FileCollection so `.asPath` still resolves at execution time; the
    // four source directories are fixed paths, so they are flattened to Strings here.
    val scalaOracleFiles = files(scalaOracle)
    val kotlinReflectProbeFiles = files(kotlinReflectProbe)
    val serializationPluginProbeFiles = files(serializationPluginProbe)
    val scalaOracleVersion = scalaTestVersion
    val coreFixtureSrcPath = coreFixtureSrcDir.asFile.absolutePath
    val dataEnumSealedFixtureSrcPath = dataEnumSealedFixtureSrcDir.asFile.absolutePath
    val nestedClassifierFixtureSrcPath = nestedClassifierFixtureSrcDir.asFile.absolutePath
    val reachFixtureSrcPath = reachFixtureSrcDir.asFile.absolutePath
    val arrowSourcesPath = layout.buildDirectory.dir("generated/arrow").get().asFile.absolutePath
    val arrowManifestPath = arrowManifestFile.asFile.absolutePath
    val arrowPinValue = "$arrowTag:$arrowCommit"
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracleFiles.asPath}",
                "-Dkettle.scalaOracle.version=$scalaOracleVersion",
                "-Dkettle.coreFixture.srcDir=$coreFixtureSrcPath",
                "-Dkettle.dataEnumSealedFixture.srcDir=$dataEnumSealedFixtureSrcPath",
                "-Dkettle.nestedClassifierFixture.srcDir=$nestedClassifierFixtureSrcPath",
                "-Dkettle.reachFixture.srcDir=$reachFixtureSrcPath",
                "-Dkettle.arrowSources.dir=$arrowSourcesPath",
                "-Dkettle.arrowSources.manifest=$arrowManifestPath",
                "-Dkettle.arrowPin=$arrowPinValue",
                "-Dkettle.runtime.derivedStdlibJar=${derivedStdlibJarFiles.asPath}",
                "-Dkettle.kotlinReflect.jar=${kotlinReflectProbeFiles.asPath}",
                "-Dkettle.serializationPlugin.jar=${serializationPluginProbeFiles.asPath}",
            )
        },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}

tasks.withType<JavaCompile>().configureEach { options.release.set(17) }

tasks.test {
    configureKettlePluginTest()
}

// Wires one frozen Kotlin line: mainKt<line> compiles the shared src/main/kotlin plus the line's compat-seam
// directories against that line's kotlin-compiler, and testKt<line> runs the shared src/test/kotlin suite
// against it. The task name is the only selector -- -PkotlinVersion never reaches these source sets.
// Requires kettleKotlinLine<line>Version (gradle.properties), the kctfork-core-kt<line> catalog alias and
// kotlin-line-exclusions/kt<line>.txt.
//
// contextParametersNeedFlag: context parameters are Preview on 2.1.x to 2.3.x (they compile only with
// -Xcontext-parameters) and Stable from 2.4.0. A line passing true runs its tests with
// kettle.kctfork.contextParametersFlag=true, and the context-parameter fixture helpers then add
// -Xcontext-parameters to their kctfork compiles, so those tests run on that line instead of being
// ledger-excluded. This module already builds with other preview flags (-Xcollection-literals,
// -Xreturn-value-checker=full), so the flag is threaded rather than the tests excluded.
//
// holdsInContractNeedsFlag: on 2.2.x the contracts DSL gates `holdsIn` (used by the vendored Arrow sources)
// behind -Xallow-holdsin-contract; KettleCompilation.compileFiles then adds it. 2.3.x accepts it unflagged.
fun registerKotlinLineTestTask(
    line: String,
    testOptIns: List<String>,
    compatSeamDirs: List<String> = emptyList(),
    mainOptIns: List<String> = emptyList(),
    embeddableCompilerOnlyAtTestRuntime: Boolean = false,
    contextParametersNeedFlag: Boolean = false,
    holdsInContractNeedsFlag: Boolean = false,
    runsOnJdk21: Boolean = false,
) {
    val versionProperty = "kettleKotlinLine${line}Version"
    val lineVersion: String = findTypedProperty<String>(versionProperty)
        ?: error("$versionProperty (gradle.properties) is not set")
    // Type-safe catalog accessors cannot be built from a computed name; the catalog extension can.
    val kctforkCore = extensions.getByType<VersionCatalogsExtension>().named("libs")
        .findLibrary("kctfork-core-kt$line")
        .orElseThrow { IllegalStateException("kctfork-core-kt$line is missing from gradle/libs.versions.toml") }
    // Without seam directories the line is served by the default main and the compat bands in the jar. Only a line
    // whose compiler the shared code cannot run on at all keeps a main source set of its own.
    val ownMain = compatSeamDirs.isNotEmpty()
    val mainName = "mainKt$line"
    val testName = "testKt$line"

    // Forces this line's kotlin-compiler/kotlin-annotation-processing onto ONLY its own main/test
    // configurations. kotlin-stdlib is never forced: Kettle's own modules on the test runtime need their
    // pinned stdlib.
    configurations.configureEach {
        if (name.startsWith(mainName) || name.startsWith(testName)) {
            resolutionStrategy.eachDependency {
                if (requested.group == "org.jetbrains.kotlin" &&
                    (requested.name.startsWith("kotlin-compiler") ||
                        requested.name.startsWith("kotlin-annotation-processing"))
                ) {
                    useVersion(lineVersion)
                    because("kettle-compiler-plugin $mainName/$testName line pin")
                }
            }
        }
    }

    if (ownMain) {
        val mainSourceSet = sourceSets.create(mainName)
        kotlin.sourceSets.named(mainName) {
            kotlin.setSrcDirs(listOf("src/main/kotlin") + compatSeamDirs.map { "src/$it/kotlin" })
            // The seam directories stand in for the compat package of the shared code.
            kotlin.exclude("**/compat/**")
        }
        mainSourceSet.resources.setSrcDirs(listOf("src/main/resources"))
        kotlin.target.compilations.named(mainName) {
            compileTaskProvider.configure { compilerOptions.optIn.addAll(mainOptIns) }
        }
    }

    // API-ABSENT entries drop the source file from this line's test source set; every other category is
    // filtered out of the Test task at runtime.
    val ledger = readKotlinLineLedger("kt$line")
    val apiAbsent = ledger.filter { it.category == "API-ABSENT" }.map { it.target }
    val runtimeExcluded = ledger.filter { it.category != "API-ABSENT" }.map { it.target }

    val testSourceSet = sourceSets.create(testName)
    kotlin.sourceSets.named(testName) {
        kotlin.setSrcDirs(listOf("src/test/kotlin"))
        for (target in apiAbsent) {
            kotlin.exclude("**/$target.kt")
        }
    }
    testSourceSet.resources.setSrcDirs(listOf("src/test/resources"))
    // kctfork's ComponentRegistrar bridge is compiled against kotlin-compiler-embeddable's relocated intellij
    // types. When Gradle orders the plain kotlin-compiler jar first, its same-named but unshaded
    // ComponentRegistrar wins and kctfork fails with AbstractMethodError; compilation still sees the plain jar.
    if (embeddableCompilerOnlyAtTestRuntime) {
        configurations.named("${testName}RuntimeClasspath") {
            exclude(mapOf("group" to "org.jetbrains.kotlin", "module" to "kotlin-compiler"))
        }
    }
    // The shared test suite uses `internal` members of main (the compat seam, resolveOutputDir()).
    kotlin.target.compilations.named(testName) {
        associateWith(kotlin.target.compilations.getByName(if (ownMain) mainName else "main"))
        compileTaskProvider.configure { compilerOptions.optIn.addAll(testOptIns) }
    }

    // This line's own kotlin-stdlib/kotlin-reflect for kctfork's fixture compiles: kctfork's host-classpath
    // scan would otherwise pick up the current-pin stdlib regardless of the forced kotlin-compiler.
    val kctforkFixture = detachedJarProbe("kctforkFixtureKt$line")

    dependencies {
        if (ownMain) {
            add("${mainName}CompileOnly", "org.jetbrains.kotlin:kotlin-compiler:$lineVersion")
            kettlePluginMainDeps("${mainName}Implementation")
        } else {
            add("${testName}Implementation", sourceSets["main"].output)
            for (band in compatBands.keys) add("${testName}Implementation", sourceSets["compat$band"].output)
            kettlePluginMainDeps("${testName}Implementation")
        }
        add("${testName}Implementation", "org.jetbrains.kotlin:kotlin-compiler:$lineVersion")
        addProvider("${testName}Implementation", kctforkCore)
        kettlePluginTestDeps("${testName}Implementation", "${testName}RuntimeOnly")
        // The default `test` set sees its own testFixtures through java-test-fixtures. A per-line set cannot take
        // the project's testFixtures variant: it carries the default main jar, which would sit on this line's
        // classpath next to its own mainKt<line>. The fixtures source set output carries no main classes.
        add("${testName}Implementation", sourceSets["testFixtures"].output)
        add(kctforkFixture.name, "org.jetbrains.kotlin:kotlin-stdlib:$lineVersion")
        add(kctforkFixture.name, "org.jetbrains.kotlin:kotlin-reflect:$lineVersion")
    }

    tasks.register<Test>(testName) {
        description = "Runs the compiler-plugin test suite against $versionProperty (gradle.properties)."
        testClassesDirs = testSourceSet.output.classesDirs
        classpath = testSourceSet.runtimeClasspath
        configureKettlePluginTest()
        // The Kotlin 1.9 and 2.0 compilers cannot parse a JDK 25 version string.
        if (runsOnJdk21) javaLauncher.set(jdk21Launcher())
        filter {
            for (target in runtimeExcluded) {
                excludeTestsMatching("halotukozak.kettle.plugin." + target.replace('#', '.'))
            }
        }
        systemProperty("kettle.kotlinLine", line)
        if (contextParametersNeedFlag) {
            systemProperty("kettle.kctfork.contextParametersFlag", "true")
        }
        if (holdsInContractNeedsFlag) {
            systemProperty("kettle.kctfork.holdsInContractFlag", "true")
        }
        // Captured at configuration time: the provider below is serialized by the configuration cache.
        // The two jars are picked by file-name prefix since the FileCollection's order is not guaranteed.
        val kctforkFixtureFiles = files(kctforkFixture)
        inputs.files(kctforkFixture).withPropertyName("kctforkFixtureKt${line}Classpath")
            .withPathSensitivity(PathSensitivity.NAME_ONLY)
        jvmArgumentProviders.add(
            CommandLineArgumentProvider {
                val stdlibJar = kctforkFixtureFiles.single { it.name.startsWith("kotlin-stdlib-") }
                val reflectJar = kctforkFixtureFiles.single { it.name.startsWith("kotlin-reflect-") }
                listOf(
                    "-Dkettle.kctfork.stdlibJar=${stdlibJar.absolutePath}",
                    "-Dkettle.kctfork.reflectJar=${reflectJar.absolutePath}",
                )
            },
        )
    }
}

// The 1.9 line has neither opt-in marker; only the 2.4 line's compiler has CompilerConfiguration.Internals. It keeps its
// own main source set: the shared code does not load on 1.9 (IrDeclarationOrigin is shaped differently there).
registerKotlinLineTestTask(
    line = "19",
    compatSeamDirs = listOf("compatPre22", "compatIrTypeLegacy", "compatKt19", "compatPluginIdDirect"),
    testOptIns = emptyList(),
    runsOnJdk21 = true,
)
// 2.0 to 2.4 run the one jar: K20 serves 2.0 to 2.3, K24 serves 2.4, the shared code serves 2.5 and newer.
registerKotlinLineTestTask(
    line = "20",
    testOptIns = listOf(unsafeDuringIrConstructionOptIn),
    runsOnJdk21 = true,
)
registerKotlinLineTestTask(
    line = "21",
    testOptIns = listOf(unsafeDuringIrConstructionOptIn),
    embeddableCompilerOnlyAtTestRuntime = true,
    contextParametersNeedFlag = true,
)
registerKotlinLineTestTask(
    line = "22",
    testOptIns = listOf(unsafeDuringIrConstructionOptIn),
    embeddableCompilerOnlyAtTestRuntime = true,
    contextParametersNeedFlag = true,
    holdsInContractNeedsFlag = true,
)
registerKotlinLineTestTask(
    line = "23",
    testOptIns = listOf(unsafeDuringIrConstructionOptIn),
    contextParametersNeedFlag = true,
)
registerKotlinLineTestTask(
    line = "24",
    testOptIns = listOf(unsafeDuringIrConstructionOptIn, compilerConfigurationInternalsOptIn),
)

// Runs the default suite and every frozen older line's suite in one invocation. Not wired into `check`:
// the per-line suites each start a full in-process kotlinc, so the default leg alone stays fast.
tasks.register("testAllKotlinLines") {
    group = "verification"
    description = "Runs the compiler-plugin suite on every Kotlin line in gradle.properties"
    dependsOn("test", "testKt19", "testKt20", "testKt21", "testKt22", "testKt23", "testKt24")
}
