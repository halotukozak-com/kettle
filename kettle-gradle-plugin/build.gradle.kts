import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-gradle-plugin`
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(25)
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    compilerOptions {
        // Experimental since Kotlin 2.4.0 (KEEP-0416) -- lets this module's own source use
        // bracket-literal [...] syntax for List/MutableList construction.
        freeCompilerArgs.add("-Xcollection-literals")
        freeCompilerArgs.add("-Xcompanion-blocks-and-extensions")
        // Experimental since Kotlin 2.3.0 -- warns on ignored results from must-use functions.
        // "full" marks every function in this module as must-use too, not only stdlib's own.
        freeCompilerArgs.add("-Xreturn-value-checker=full")
    }
}

// Built on JDK 25, emitting Java 21 bytecode.
tasks.withType<JavaCompile>().configureEach { options.release.set(21) }

gradlePlugin {
    website = KETTLE_PROJECT_URL
    vcsUrl = KETTLE_PROJECT_URL
    plugins {
        create("kettle") {
            // Must equal KettlePluginCoordinates.GRADLE_PLUGIN_ID — a build script cannot read that
            // constant, so KettleGradlePluginTest asserts the generated descriptor matches it.
            id = "com.halotukozak.kettle"
            implementationClass = "halotukozak.kettle.gradle.KettleGradlePlugin"
            displayName = "Kettle"
            description = "Emits Scala 3 TASTy alongside the normal Kotlin .class output"
            tags = listOf("kotlin", "scala", "scala3", "tasty", "interop")
        }
        create("kettleConsumer") {
            id = "com.halotukozak.kettle.consumer"
            implementationClass = "halotukozak.kettle.gradle.KettleConsumerGradlePlugin"
            displayName = "Kettle Consumer"
            description = "Delivers Kettle-derived TASTy to a Scala 3 project via a Gradle artifact transform"
            tags = listOf("kotlin", "scala", "scala3", "tasty", "interop")
        }
    }
}

// A release build can publish both plugins to the Gradle plugin portal. The portal has no staging and keeps every
// version, so publishPlugins uploads only with the remote flag and the portal key and secret; --validate-only
// uploads nothing and always runs.
if (findTypedProperty<String>("releaseVersion") != null) {
    apply(plugin = "com.gradle.plugin-publish")
    // The plugin reads each credential from a Gradle property or from its environment variable.
    fun credential(property: String, variable: String): String? =
        providers.gradleProperty(property).orElse(providers.environmentVariable(variable)).orNull
    val credentials = mapOf(
        "gradle.publish.key" to credential("gradle.publish.key", "GRADLE_PUBLISH_KEY"),
        "gradle.publish.secret" to credential("gradle.publish.secret", "GRADLE_PUBLISH_SECRET"),
    )
    tasks.named<com.gradle.publish.PublishTask>("publishPlugins") {
        guardRemoteUpload(this, credentials) { (it as com.gradle.publish.PublishTask).validateOnly.getOrElse(false) }
    }
}

// The single Kotlin version knob (default kettleKotlinVersion in gradle.properties,
// -PkotlinVersion=<X> to override). Deliberately a hand-built coordinate string rather than a version-catalog
// alias: alias versions are baked in at TOML-parse time and cannot be overridden per invocation.
val kotlinVersion: String = findTypedProperty<String>("kotlinVersion")
    ?: findTypedProperty<String>("kettleKotlinVersion")
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

// The plugin must name a *version* of com.halotukozak:kettle-compiler-plugin for kotlinc's
// compilerPluginClasspath. Generated from project.version rather than hardcoded so the coordinate can never
// drift from the version this build actually publishes.
val kettleVersionResourceDir = layout.buildDirectory.dir("generated/kettle-version-resources")

val kettleVersionResource = tasks.register<WriteProperties>("kettleVersionResource") {
    destinationFile.set(kettleVersionResourceDir.map { it.file("halotukozak/kettle/gradle/kettle-version.properties") })
    property("version", project.version.toString())
    // KettleConsumerGradlePlugin resolves `kotlin-stdlib:<this>` as an always-on classifier-
    // resolution root for KettleDerivedJarTransform (real Arrow's derived package facades reference
    // kotlin.jvm.functions.FunctionN / kotlin.Unit, which @InputArtifactDependencies alone -- compile
    // scope only -- does not carry). Any recent stdlib serves; pinning to the build's own kotlin
    // version keeps it deterministic and offline-friendly.
    property("kotlinVersion", kotlinVersion)
}

sourceSets.named("main") {
    resources.srcDir(kettleVersionResource.map { kettleVersionResourceDir })
}

// Which Scala 3 version the acceptance oracle runs with (mirrored verbatim from
// kettle-compiler-plugin/kettle-testkit so the matrix property behaves identically in every module).
// The default and both matrix legs live in gradle.properties (kettleScalaLatestVersion /
// kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides per invocation.
val scalaTestVersion: String = findTypedProperty<String>("scalaTestVersion")
    ?: findTypedProperty<String>("kettleScalaLatestVersion")
    ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

val scalaOracle = resolvableProbe("scalaOracle")

// A resolvable, non-consumed, non-transitive configuration pointing at kettle-testkit's
// dataEnumSealedFixtureElements -- the SAME real, plain-kotlinc-built jar (package kettle.dataenum, class
// `data class Money(val amount: Int, val currency: String)`) kettle-metadata-frontend/kettle-consumer
// already consume as a FILE, mirrored here precisely so KettleConsumerSampleProject can copy it into a
// nested GradleRunner build's own flatDir repository.
val consumerFixture = detachedJarProbe("consumerFixture")

// StdlibPassThroughTest: a dedicated resolvable, non-transitive configuration for the EXACT same
// org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion coordinate the nested GradleRunner build resolves (via
// KettleConsumerSampleProject's extraImplementationCoordinates) -- resolving the SAME coordinate here lets
// the test compare SHA-256 against a jar guaranteed to be the identical artifact, rather than relying on
// whatever kotlin-stdlib happens to already be on this module's own ambient classloader (which may be a
// different version pulled in by the Kotlin Gradle Plugin itself).
val kotlinStdlibProbe = detachedJarProbe("kotlinStdlibProbe")

// SbtPluginArrowValidationTest: the sbt consumer pins kotlin-stdlib to the Arrow showcase's own coordinate
// (KettleConsumerSampleProject.ARROW_STDLIB_COORDINATE), which is deliberately older than the Kotlin line this
// build compiles with, so the byte-identity oracle must be that exact version rather than kotlinStdlibProbe.
// The test asserts the resolved file name carries the version of ARROW_STDLIB_COORDINATE, so the two cannot drift.
val arrowStdlibProbe = detachedJarProbe("arrowStdlibProbe")
val arrowFixtureStdlibVersion: String = findTypedProperty<String>("kettleArrowFixtureStdlibVersion")
    ?: error("kettleArrowFixtureStdlibVersion (gradle.properties) is not set")

// ArrowTransformAcceptanceTest: a resolvable, non-transitive configuration pointing at
// kettle-testkit's arrowGlueFixtureElements -- the plain-kotlinc glue library over real Arrow (package
// com.example.arrowglue) copied into the nested GradleRunner build's flatDir repo so the
// end-to-end Arrow consumer imports the SAME helper surface examples/arrow-showcase's Main.scala uses.
val arrowGlueFixture = detachedJarProbe("arrowGlueFixture")

// Two resolvable, non-transitive configurations pointing at
// kettle-testkit's zincBumpFixtureV1Elements/zincBumpFixtureV2Elements -- the two plain-kotlinc jars
// (package kettle.zincbump, differing in exactly one class) the Zinc recompile-set probe publishes as
// com.example:kettle-zincbump-fixture:1.0 and :1.1.
val zincBumpFixtureV1 = detachedJarProbe("zincBumpFixtureV1")
val zincBumpFixtureV2 = detachedJarProbe("zincBumpFixtureV2")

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
    // (docs/contributing/architecture.md Anti-Pattern 3).

    testImplementation(gradleTestKit())
    testImplementation("org.jetbrains.kotlin:kotlin-gradle-plugin-api:$kotlinVersion") // the SPI types the unit test stubs and asserts on
    testImplementation(project(":kettle-testkit"))
    testImplementation(project(":kettle-util"))
    testImplementation(libs.tasty.query) // TastyInspector's ClassSymbol return type is otherwise unresolvable
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(testFixtures(project(":kettle-consumer-support")))
    testRuntimeOnly(libs.junit.platform.launcher)

    testFixturesApi(libs.kotest.assertions.core)
    testFixturesApi(gradleTestKit())

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")

    add(
        "consumerFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "dataEnumSealedFixtureElements")),
    )

    add("kotlinStdlibProbe", "org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")

    add("arrowStdlibProbe", "org.jetbrains.kotlin:kotlin-stdlib:$arrowFixtureStdlibVersion")

    add("arrowGlueFixture", project(mapOf("path" to ":kettle-testkit", "configuration" to "arrowGlueFixtureElements")))

    add(
        "zincBumpFixtureV1",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "zincBumpFixtureV1Elements")),
    )
    add(
        "zincBumpFixtureV2",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "zincBumpFixtureV2Elements")),
    )
}

// Test fixtures stay a build-internal source set: kettle-gradle-plugin's published artifact carries no test variant.
val javaComponent = components["java"] as AdhocComponentWithVariants
javaComponent.withVariantsFromConfiguration(configurations["testFixturesApiElements"]) { skip() }
javaComponent.withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) { skip() }

// The functional test runs a real Gradle build that resolves com.halotukozak artifacts by coordinate, so
// they must already be in the build-local repo (configured in the root build file) when the test starts.
//
// kettle-gradle-plugin publishes itself too: withPluginClasspath() injection made KGP's own
// KotlinCompilerPluginSupportPlugin invisible to the injected com.halotukozak.kettle plugin classloader
// (NoClassDefFoundError), so the functional test resolves id("com.halotukozak.kettle") from this build-local repo by
// Maven coordinate instead, exactly as a real consumer would.
val kettleTestRepoPublishTasks = listOf(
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
    // "com.halotukozak:kettle-consumer:$KETTLE_VERSION" by coordinate — it must be published here too.
    ":kettle-consumer",
    // kettle-consumer's own POM depends on kettle-metadata-frontend, which ConsumerMain
    // resolves transitively from this same test repo. It MUST be (re)published here so the nested
    // build's out-of-process ConsumerMain sees the CURRENT front-end (e.g. a local/anonymous-class
    // skip that real Arrow's arrow/core/SequenceKt$zip$1$1 needs), not a stale earlier jar.
    ":kettle-metadata-frontend",
    // kettle-gradle-plugin's published POM references kettle-consumer-support;
    // the functional tests resolve com.halotukozak artifacts by coordinate, so it must be in this repo too.
    ":kettle-consumer-support",
).map { "$it:publishAllPublicationsToKettleTestRepoRepository" }

tasks.test {
    // The `external-launcher` tagged classes shell out to a real sbt, Mill or scala-cli and take about half
    // an hour in total, so a plain test run leaves them out; -PexternalLaunchers=true runs them with the rest,
    // -PexternalLaunchers=only runs just them, and a launcher that is missing on the machine then fails those
    // tests loudly.
    val externalLaunchers = findTypedProperty<String>("externalLaunchers")
    val runExternalLaunchers = externalLaunchers == "true" || externalLaunchers == "only"
    val runKotlinNativeProbe = findTypedProperty<String>("kmpNativeProbe") == "true"
    useJUnitPlatform {
        if (!runKotlinNativeProbe) excludeTags("kotlin-native")
        if (!runExternalLaunchers) excludeTags("external-launcher")
        if (externalLaunchers == "only") includeTags("external-launcher")
    }
    // Test classes a run leaves out, as a comma-separated list of class name patterns. Only the network-blocked CI run uses
    // it, for the classes that cannot run without the network (named in docs/contributing/ci.md).
    findTypedProperty<String>("excludeTests")?.split(",")?.forEach { filter.excludeTestsMatching(it) }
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
    // The one Arrow release the second-module build-tool tests resolve, derive and run.
    systemProperty(
        "kettle.arrowRelease",
        findTypedProperty<String>("kettleArrowRelease") ?: error("kettleArrowRelease (gradle.properties) is not set"),
    )
    systemProperty("kettle.kotlinVersion", kotlinVersion)
    // Kotlin/Native-target KMP probe: the `kotlin-native` tagged tests run only with true (KGP downloads the
    // toolchain); any other value excludes them.
    systemProperty("kettle.kmpNativeProbe", findTypedProperty<String>("kmpNativeProbe") ?: "auto")
    // The REAL external build-tool launchers the spike probes shell out to.
    // Overridable with -PsbtLauncher / -PmillLauncher; a probe test fails when the binary is absent.
    systemProperty(
        "kettle.sbtLauncher",
        findTypedProperty<String>("sbtLauncher") ?: "/opt/homebrew/bin/sbt",
    )
    systemProperty(
        "kettle.millLauncher",
        findTypedProperty<String>("millLauncher") ?: "/opt/homebrew/bin/mill",
    )
    // Every probe writes its captured tool output here so the verdict's claims are backed by
    // committed evidence, not just an in-memory assertion.
    systemProperty(
        "kettle.spikeEvidence.dir",
        layout.buildDirectory.get()
            .dir("evidence/26-foundation-spikes-sbt-mill-scope-lock")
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
        layout.buildDirectory.get().dir("evidence/27-sbt-delivery").asFile.absolutePath,
    )
    // Edits to the sbt module must invalidate this task -- otherwise a stale published plugin jar would
    // silently pass every test exercising the sbt delivery path.
    inputs.dir(rootProject.layout.projectDirectory.dir("kettle-sbt-plugin/src")).withPropertyName("kettleSbtPluginSrc")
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
        layout.buildDirectory.get().dir("evidence/28-mill-delivery").asFile.absolutePath,
    )
    // Edits to the Mill module must invalidate this task -- otherwise a stale published plugin jar would
    // silently pass every test exercising the Mill delivery path.
    inputs.dir(rootProject.layout.projectDirectory.dir("kettle-mill-plugin/src"))
        .withPropertyName("kettleMillPluginSrc")
    inputs.file(rootProject.layout.projectDirectory.file("kettle-mill-plugin/build.mill"))
        .withPropertyName("kettleMillPluginBuildMill")
    // The REAL scala-cli launcher the export-redirect tests shell out to.
    // Overridable with -PscalaCliLauncher; a test fails when the binary is absent.
    systemProperty(
        "kettle.scalaCliLauncher",
        findTypedProperty<String>("scalaCliLauncher") ?: "/opt/homebrew/bin/scala-cli",
    )
    // This evidence dir is kept SEPARATE from the spike-probe, sbt-delivery and mill-delivery evidence
    // dirs so their committed, verdict-cited evidence files are never overwritten.
    systemProperty(
        "kettle.scalaCliEvidence.dir",
        layout.buildDirectory.get().dir("evidence/29-scala-cli-honest-answer").asFile.absolutePath,
    )
    // Evidence for the BSP-export and Zinc recompile-set probes.
    systemProperty(
        "kettle.ergonomicsEvidence.dir",
        layout.buildDirectory.get().dir("evidence/57-ergonomics-ground-truth-spikes-verdicts").asFile.absolutePath,
    )
    // The spike probes drive external daemons/lock files -- never let JUnit run two at once.
    systemProperty("junit.jupiter.execution.parallel.enabled", "false")
    inputs.files(scalaOracle).withPropertyName("scalaOracleClasspath")
    inputs.files(consumerFixture).withPropertyName("consumerFixtureJar")
    inputs.files(kotlinStdlibProbe).withPropertyName("kotlinStdlibProbeJar")
    inputs.files(arrowStdlibProbe).withPropertyName("arrowStdlibProbeJar")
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
    val arrowStdlibProbeFiles = files(arrowStdlibProbe)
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
        CommandLineArgumentProvider { listOf("-Dkettle.arrowStdlibProbe.jar=${arrowStdlibProbeFiles.asPath}") },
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

// Fingerprinting the inputs downloads every file the test task reads, so a networked step can run this task and the test
// task can then run with --offline.
tasks.register("resolveTestInputs") {
    inputs.files(sourceSets.test.map { it.runtimeClasspath }).withPropertyName("testClasspath")
    inputs
        .files(
            scalaOracle,
            consumerFixture,
            kotlinStdlibProbe,
            arrowStdlibProbe,
            arrowGlueFixture,
            zincBumpFixtureV1,
            zincBumpFixtureV2,
        ).withPropertyName("probeJars")
    doLast {}
}
