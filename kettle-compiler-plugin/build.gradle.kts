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
// is absent from the 1.9.25 line, so it cannot live in the shared src/main.
kotlin.target.compilations.named("main") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
    }
}
kotlin.target.compilations.named("test") {
    compileTaskProvider.configure {
        compilerOptions.optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
    }
}

// VERSCFG-02: the single Kotlin version knob (default kettleKotlinVersion in gradle.properties,
// -PkotlinVersion=<X> to override). Deliberately a hand-built coordinate string rather than a version-catalog
// alias: alias versions are baked in at TOML-parse time and cannot be overridden per invocation.
val kotlinVersion: String = (findProperty("kotlinVersion") as String?)
    ?: (findProperty("kettleKotlinVersion") as String?)
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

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

dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion") // SPI only — must NOT leak transitively (INFRA-04)
    implementation(project(":kettle-util"))
    implementation(project(":kettle-model"))
    implementation(project(":kettle-mapper"))
    implementation(project(":kettle-tasty-emitter"))

    testImplementation("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion") // tests need the compiler on the runtime classpath
    testImplementation(libs.kctfork.core)
    testImplementation(libs.tasty.query) // TastyInspector's ClassSymbol return type is otherwise unresolvable
    testImplementation(libs.asm) // RuntimeContract's missingFrom() reflection fallback needs Type.getMethodDescriptor
    testImplementation(project(":kettle-testkit"))
    // Phase 20: the differential test needs the real metadata front-end alongside the shipped IR-plugin
    // oracle. This module has no purity guard of its own to violate.
    testImplementation(project(":kettle-metadata-frontend"))
    // 62-01: kettle-metadata-frontend's own kotlin-metadata-jvm dep is `implementation`-scoped and does not
    // leak transitively; a direct test dep is needed to read KmConstructor.visibility for the ground-truth
    // probe -- the same dep kettle-testkit already declares for the identical reason.
    testImplementation(libs.kotlin.metadata.jvm)
    // 51-04: SuspendAbiConstructionAcceptanceTest drives a derived suspend facade through kettle-runtime's own
    // real FutureContinuation.callSuspend adapter -- the first kettle-compiler-plugin test needing
    // kettle-runtime on a CONSUMER's classpath (never on the derived facade's own compile classpath).
    testImplementation(project(":kettle-runtime"))
    // 62.1-03: derives a real kotlin-stdlib class slice through the production metadata-path assembler
    testImplementation(project(":kettle-consumer"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")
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

tasks.test {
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
    inputs.dir(coreFixtureSrcDir).withPropertyName("coreFixtureSrcDir")
    inputs.dir(dataEnumSealedFixtureSrcDir).withPropertyName("dataEnumSealedFixtureSrcDir")
    inputs.dir(nestedClassifierFixtureSrcDir).withPropertyName("nestedClassifierFixtureSrcDir")
    inputs.dir(reachFixtureSrcDir).withPropertyName("reachFixtureSrcDir")
    // Captured at configuration time: a CommandLineArgumentProvider is part of the task state the
    // configuration cache serializes, and reading script-level vals from inside it drags the build-script
    // object along. The classpath stays a FileCollection so `.asPath` still resolves at execution time; the
    // four source directories are fixed paths, so they are flattened to Strings here.
    val scalaOracleFiles = files(scalaOracle)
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
            )
        },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
