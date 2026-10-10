import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-gradle-plugin`
}

kotlin {
    jvmToolchain(21)
}

gradlePlugin {
    plugins {
        create("kettle") {
            // Must equal KettlePluginCoordinates.GRADLE_PLUGIN_ID — a build script cannot read that
            // constant, so KettleGradlePluginTest asserts the generated descriptor matches it.
            id = "dev.kettle"
            implementationClass = "dev.kettle.gradle.KettleGradlePlugin"
            displayName = "Kettle"
            description = "Emits Scala 3 TASTY alongside the normal Kotlin .class output"
        }
        create("kettleConsumer") {
            id = "dev.kettle.consumer"
            implementationClass = "dev.kettle.gradle.KettleConsumerGradlePlugin"
            displayName = "Kettle Consumer"
            description = "Delivers Kettle-derived TASTY to a Scala 3 project via a Gradle artifact transform"
        }
    }
}

// The single Kotlin version knob (default kettleKotlinVersion in gradle.properties,
// -PkotlinVersion=<X> to override). Deliberately a hand-built coordinate string rather than a version-catalog
// alias: alias versions are baked in at TOML-parse time and cannot be overridden per invocation.
val kotlinVersion: String =
    (findProperty("kotlinVersion") as String?)
        ?: (findProperty("kettleKotlinVersion") as String?)
        ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

// The plugin must name a *version* of dev.kettle:kettle-compiler-plugin for kotlinc's
// compilerPluginClasspath. Generated from project.version rather than hardcoded so the coordinate can never
// drift from the version this build actually publishes.
val kettleVersionResourceDir = layout.buildDirectory.dir("generated/kettle-version-resources")

val kettleVersionResource =
    tasks.register<WriteProperties>("kettleVersionResource") {
        destinationFile.set(kettleVersionResourceDir.map { it.file("dev/kettle/gradle/kettle-version.properties") })
        property("version", project.version.toString())
        // KettleConsumerGradlePlugin resolves `kotlin-stdlib:<this>` as an always-on classifier-
        // resolution root for KettleDerivedJarTransform (real Arrow's derived package facades reference
        // kotlin.jvm.functions.FunctionN / kotlin.Unit, which @InputArtifactDependencies alone -- compile
        // scope only -- does not carry). Any recent stdlib serves; pinning to the build's own kotlin
        // version keeps it deterministic and offline-friendly.
        property("kotlinVersion", kotlinVersion)
    }

sourceSets.named("main") {
    resources.srcDir(kettleVersionResourceDir)
}

tasks.named<ProcessResources>("processResources") {
    dependsOn(kettleVersionResource)
}

// Which Scala 3 version the acceptance oracle runs with (mirrored verbatim from
// kettle-compiler-plugin/kettle-testkit so the matrix property behaves identically in every module).
// The default and both matrix legs live in gradle.properties (kettleScalaLatestVersion /
// kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides per invocation.
val scalaTestVersion: String =
    (findProperty("scalaTestVersion") as String?)
        ?: (findProperty("kettleScalaLatestVersion") as String?)
        ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

val scalaOracle =
    configurations.create("scalaOracle") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }

// A resolvable, non-consumed, non-transitive configuration pointing at kettle-testkit's
// dataEnumSealedFixtureElements -- the SAME real, plain-kotlinc-built jar (package kettle.dataenum, class
// `data class Money(val amount: Int, val currency: String)`) kettle-metadata-frontend/kettle-consumer
// already consume as a FILE, mirrored here precisely so KettleConsumerSampleProject can copy it into a
// nested GradleRunner build's own flatDir repository.
val consumerFixture =
    configurations.create("consumerFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// StdlibPassThroughTest: a dedicated resolvable, non-transitive configuration for the EXACT same
// org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion coordinate the nested GradleRunner build resolves (via
// KettleConsumerSampleProject's extraImplementationCoordinates) -- resolving the SAME coordinate here lets
// the test compare SHA-256 against a jar guaranteed to be the identical artifact, rather than relying on
// whatever kotlin-stdlib happens to already be on this module's own ambient classloader (which may be a
// different version pulled in by the Kotlin Gradle Plugin itself).
val kotlinStdlibProbe =
    configurations.create("kotlinStdlibProbe") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// ArrowTransformAcceptanceTest: a resolvable, non-transitive configuration pointing at
// kettle-testkit's arrowGlueFixtureElements -- the plain-kotlinc glue library over real Arrow (package
// com.example.arrowglue) copied into the nested GradleRunner build's flatDir repo so the
// end-to-end Arrow consumer imports the SAME helper surface examples/arrow-showcase's Main.scala uses.
val arrowGlueFixture =
    configurations.create("arrowGlueFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// Two resolvable, non-transitive configurations pointing at
// kettle-testkit's zincBumpFixtureV1Elements/zincBumpFixtureV2Elements -- the two plain-kotlinc jars
// (package kettle.zincbump, differing in exactly one class) the Zinc recompile-set probe publishes as
// com.example:kettle-zincbump-fixture:1.0 and :1.1.
val zincBumpFixtureV1 =
    configurations.create("zincBumpFixtureV1") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }
val zincBumpFixtureV2 =
    configurations.create("zincBumpFixtureV2") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

dependencies {
    // compileOnly, NOT implementation: the Kotlin Gradle Plugin supplies these classes in any project that
    // applies it. Keeping them off this plugin's own runtime classpath is also what makes GradleRunner's
    // withPluginClasspath() injection safe — a second copy of KotlinCompilerPluginSupportPlugin in
    // the injected classloader would make KGP's plugins.withType() lookup silently skip this plugin.
    compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin-api:$kotlinVersion")
    implementation(project(":kettle-model"))
    // The shared, tool-agnostic Kotlin-jar classifier + on-disk derived-jar cache.
    implementation(project(":kettle-consumer-support"))
    // Deliberately NO in-build project dependency on the kettle-compiler-plugin module — the compiler
    // plugin runs inside kotlinc's classloader and must be referenced by Maven coordinates only
    // (ARCHITECTURE.md Anti-Pattern 3).

    testImplementation(gradleTestKit())
    testImplementation("org.jetbrains.kotlin:kotlin-gradle-plugin-api:$kotlinVersion") // the SPI types the unit test stubs and asserts on
    testImplementation(project(":kettle-testkit"))
    testImplementation(libs.tasty.query) // TastyInspector's ClassSymbol return type is otherwise unresolvable
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")

    add("consumerFixture", project(mapOf("path" to ":kettle-testkit", "configuration" to "dataEnumSealedFixtureElements")))

    add("kotlinStdlibProbe", "org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")

    add("arrowGlueFixture", project(mapOf("path" to ":kettle-testkit", "configuration" to "arrowGlueFixtureElements")))

    add("zincBumpFixtureV1", project(mapOf("path" to ":kettle-testkit", "configuration" to "zincBumpFixtureV1Elements")))
    add("zincBumpFixtureV2", project(mapOf("path" to ":kettle-testkit", "configuration" to "zincBumpFixtureV2Elements")))
}

// The functional test runs a real Gradle build that resolves dev.kettle artifacts by coordinate, so
// they must already be in the build-local repo (configured in the root build file) when the test starts.
//
// kettle-gradle-plugin publishes itself too: withPluginClasspath() injection made KGP's own
// KotlinCompilerPluginSupportPlugin invisible to the injected dev.kettle plugin classloader
// (NoClassDefFoundError), so the functional test resolves id("dev.kettle") from this build-local repo by
// Maven coordinate instead, exactly as a real consumer would.
val kettleTestRepoPublishTasks =
    listOf(
        ":kettle-model",
        // Load-bearing transitive dependency: kettle-mapper/kettle-metadata-frontend/kettle-tasty-emitter
        // each have implementation(project(":kettle-util")), a real Maven <dependency> in their published
        // POMs -- must be (re)published here too, or resolving them from this repo fails.
        ":kettle-util",
        ":kettle-mapper",
        ":kettle-tasty-emitter",
        ":kettle-compiler-plugin",
        ":kettle-gradle-plugin",
        // KettleDerivedJarTransform's tool classpath resolves
        // "dev.kettle:kettle-consumer:$KETTLE_VERSION" by coordinate — it must be published here too.
        ":kettle-consumer",
        // kettle-consumer's own POM depends on kettle-metadata-frontend, which ConsumerMain
        // resolves transitively from this same test repo. It MUST be (re)published here so the nested
        // build's out-of-process ConsumerMain sees the CURRENT front-end (e.g. a local/anonymous-class
        // skip that real Arrow's arrow/core/SequenceKt$zip$1$1 needs), not a stale earlier jar.
        ":kettle-metadata-frontend",
        // kettle-gradle-plugin's published POM references kettle-consumer-support;
        // the functional tests resolve dev.kettle artifacts by coordinate, so it must be in this repo too.
        ":kettle-consumer-support",
    ).map { "$it:publishAllPublicationsToKettleTestRepoRepository" }

tasks.test {
    useJUnitPlatform()
    // A real Gradle build (GradleRunner) AND an in-process scalac both run inside this task now
    // (ScalaConsumerDependencyTest) — matches kettle-compiler-plugin's own maxHeapSize for the same reason.
    maxHeapSize = "4g"
    dependsOn(kettleTestRepoPublishTasks)
    systemProperty(
        "kettle.testRepo",
        rootProject.layout.buildDirectory
            .dir("kettle-test-repo")
            .get()
            .asFile.absolutePath,
    )
    systemProperty("kettle.version", project.version.toString())
    systemProperty("kettle.kotlinVersion", kotlinVersion)
    // Kotlin/Native-target KMP probe: auto (run if the toolchain is already present) | true | false.
    systemProperty("kettle.kmpNativeProbe", (findProperty("kmpNativeProbe") as String?) ?: "auto")
    // The REAL external build-tool launchers the spike probes shell out to.
    // Overridable with -PsbtLauncher / -PmillLauncher; the probe tests `assumeTrue` (skip) only when the
    // binary is genuinely absent -- a launcher that RUNS and fails is a loud failure, never a skip.
    systemProperty(
        "kettle.sbtLauncher",
        (findProperty("sbtLauncher") as String?) ?: "/opt/homebrew/bin/sbt",
    )
    systemProperty(
        "kettle.millLauncher",
        (findProperty("millLauncher") as String?) ?: "/opt/homebrew/bin/mill",
    )
    // Every probe writes its captured tool output here so the verdict's claims are backed by
    // committed evidence, not just an in-memory assertion.
    systemProperty(
        "kettle.spikeEvidence.dir",
        rootProject.layout.projectDirectory
            .dir(".planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence")
            .asFile.absolutePath,
    )
    // The REAL kettle-sbt-plugin module directory (outside the Gradle build --
    // settings.gradle.kts deliberately does not include it). SbtPluginFixture runs a real `sbt publish`
    // against this path, not a @TempDir.
    systemProperty(
        "kettle.sbtPluginDir",
        rootProject.layout.projectDirectory.dir("kettle-sbt-plugin").asFile.absolutePath,
    )
    // This evidence dir is kept SEPARATE from kettle.spikeEvidence.dir so the spike probes' committed,
    // verdict-cited evidence files are never overwritten.
    systemProperty(
        "kettle.deliveryEvidence.dir",
        rootProject.layout.projectDirectory.dir(".planning/phases/27-sbt-delivery/evidence").asFile.absolutePath,
    )
    // Edits to the sbt module must invalidate this task -- otherwise a stale published plugin jar would
    // silently pass every test exercising the sbt delivery path.
    inputs.dir(rootProject.layout.projectDirectory.dir("kettle-sbt-plugin/src"))
        .withPropertyName("kettleSbtPluginSrc")
    inputs.file(rootProject.layout.projectDirectory.file("kettle-sbt-plugin/build.sbt"))
        .withPropertyName("kettleSbtPluginBuildSbt")
    // The REAL kettle-mill-plugin module directory (outside the Gradle build --
    // settings.gradle.kts deliberately does not include it). MillPluginFixture runs a real Mill publish
    // against this path, not a @TempDir.
    systemProperty(
        "kettle.millPluginDir",
        rootProject.layout.projectDirectory.dir("kettle-mill-plugin").asFile.absolutePath,
    )
    // This evidence dir is kept SEPARATE from the spike-probe and sbt-delivery evidence dirs so their
    // committed, verdict-cited evidence files are never overwritten.
    systemProperty(
        "kettle.millEvidence.dir",
        rootProject.layout.projectDirectory.dir(".planning/phases/28-mill-delivery/evidence").asFile.absolutePath,
    )
    // Edits to the Mill module must invalidate this task -- otherwise a stale published plugin jar would
    // silently pass every test exercising the Mill delivery path.
    inputs.dir(rootProject.layout.projectDirectory.dir("kettle-mill-plugin/src"))
        .withPropertyName("kettleMillPluginSrc")
    inputs.file(rootProject.layout.projectDirectory.file("kettle-mill-plugin/build.mill"))
        .withPropertyName("kettleMillPluginBuildMill")
    // The REAL scala-cli launcher the export-redirect tests shell out to.
    // Overridable with -PscalaCliLauncher; the tests `assumeTrue` (skip) ONLY when the binary is
    // genuinely absent -- a launcher that RUNS and fails is a loud failure, never a skip.
    systemProperty(
        "kettle.scalaCliLauncher",
        (findProperty("scalaCliLauncher") as String?) ?: "/opt/homebrew/bin/scala-cli",
    )
    // This evidence dir is kept SEPARATE from the spike-probe, sbt-delivery and mill-delivery evidence
    // dirs so their committed, verdict-cited evidence files are never overwritten.
    systemProperty(
        "kettle.scalaCliEvidence.dir",
        rootProject.layout.projectDirectory.dir(".planning/phases/29-scala-cli-honest-answer/evidence").asFile.absolutePath,
    )
    // Evidence for the BSP-export and Zinc recompile-set probes.
    systemProperty(
        "kettle.ergonomicsEvidence.dir",
        rootProject.layout.projectDirectory.dir(".planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence").asFile.absolutePath,
    )
    // The spike probes drive external daemons/lock files -- never let JUnit run two at once.
    systemProperty("junit.jupiter.execution.parallel.enabled", "false")
    inputs.files(scalaOracle).withPropertyName("scalaOracleClasspath")
    inputs.files(consumerFixture).withPropertyName("consumerFixtureJar")
    inputs.files(kotlinStdlibProbe).withPropertyName("kotlinStdlibProbeJar")
    inputs.files(arrowGlueFixture).withPropertyName("arrowGlueFixtureJar")
    inputs.files(zincBumpFixtureV1).withPropertyName("zincBumpFixtureV1Jar")
    inputs.files(zincBumpFixtureV2).withPropertyName("zincBumpFixtureV2Jar")
    // Captured at configuration time as FileCollections: a CommandLineArgumentProvider is part of the task
    // state the configuration cache serializes, and reading script-level vals from inside it drags the
    // build-script object along (and a raw Configuration is itself unserializable). Every `.asPath` below
    // still resolves at execution time, exactly as before.
    val scalaOracleFiles = files(scalaOracle)
    val scalaOracleVersion = scalaTestVersion
    val consumerFixtureFiles = files(consumerFixture)
    val kotlinStdlibProbeFiles = files(kotlinStdlibProbe)
    val arrowGlueFixtureFiles = files(arrowGlueFixture)
    val zincBumpFixtureV1Files = files(zincBumpFixtureV1)
    val zincBumpFixtureV2Files = files(zincBumpFixtureV2)
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracleFiles.asPath}",
                "-Dkettle.scalaOracle.version=$scalaOracleVersion",
            )
        },
    )
    jvmArgumentProviders.add(
        CommandLineArgumentProvider { listOf("-Dkettle.dataEnumSealedFixture.jar=${consumerFixtureFiles.asPath}") },
    )
    jvmArgumentProviders.add(
        CommandLineArgumentProvider { listOf("-Dkettle.kotlinStdlibProbe.jar=${kotlinStdlibProbeFiles.asPath}") },
    )
    jvmArgumentProviders.add(
        CommandLineArgumentProvider { listOf("-Dkettle.arrowGlueFixture.jar=${arrowGlueFixtureFiles.asPath}") },
    )
    jvmArgumentProviders.add(
        CommandLineArgumentProvider { listOf("-Dkettle.zincBumpFixtureV1.jar=${zincBumpFixtureV1Files.asPath}") },
    )
    jvmArgumentProviders.add(
        CommandLineArgumentProvider { listOf("-Dkettle.zincBumpFixtureV2.jar=${zincBumpFixtureV2Files.asPath}") },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
