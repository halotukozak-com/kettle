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

// VERSCFG-02: the single Kotlin version knob (default kettleKotlinVersion in gradle.properties,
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
        // 24-03: KettleConsumerGradlePlugin resolves `kotlin-stdlib:<this>` as an always-on classifier-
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

// INFRA-01 / the two-leg CI matrix: which Scala 3 version the acceptance oracle runs with (mirrored
// verbatim from kettle-compiler-plugin/kettle-testkit so the matrix property behaves identically in
// every module).
// VERSCFG-01: the default and both matrix legs live in gradle.properties
// (kettleScalaLatestVersion / kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides per invocation.
val scalaTestVersion: String =
    (findProperty("scalaTestVersion") as String?)
        ?: (findProperty("kettleScalaLatestVersion") as String?)
        ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

val scalaOracle =
    configurations.create("scalaOracle") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }

// Phase 23 / Task 2: a resolvable, non-consumed, non-transitive configuration pointing at kettle-testkit's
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

// 24-03 / StdlibPassThroughTest: a dedicated resolvable, non-transitive configuration for the EXACT same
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

// 24-03 / ArrowTransformAcceptanceTest: a resolvable, non-transitive configuration pointing at
// kettle-testkit's arrowGlueFixtureElements -- the plain-kotlinc glue library over real Arrow (package
// com.example.arrowglue, added in 24-02) copied into the nested GradleRunner build's flatDir repo so the
// end-to-end Arrow consumer imports the SAME helper surface examples/arrow-showcase's Main.scala uses.
val arrowGlueFixture =
    configurations.create("arrowGlueFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

dependencies {
    // compileOnly, NOT implementation: the Kotlin Gradle Plugin supplies these classes in any project that
    // applies it. Keeping them off this plugin's own runtime classpath is also what makes GradleRunner's
    // withPluginClasspath() injection safe in 03-10 — a second copy of KotlinCompilerPluginSupportPlugin in
    // the injected classloader would make KGP's plugins.withType() lookup silently skip this plugin.
    compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin-api:$kotlinVersion")
    implementation(project(":kettle-model"))
    // Phase 25 / SHARE-01: the shared, tool-agnostic Kotlin-jar classifier + on-disk derived-jar cache.
    implementation(project(":kettle-consumer-support"))
    // Deliberately NO in-build project dependency on the kettle-compiler-plugin module — the compiler
    // plugin runs inside kotlinc's classloader and must be referenced by Maven coordinates only
    // (ARCHITECTURE.md Anti-Pattern 3).

    testImplementation(gradleTestKit())
    testImplementation("org.jetbrains.kotlin:kotlin-gradle-plugin-api:$kotlinVersion") // the SPI types the unit test stubs and asserts on
    testImplementation(project(":kettle-testkit"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")

    add("consumerFixture", project(mapOf("path" to ":kettle-testkit", "configuration" to "dataEnumSealedFixtureElements")))

    add("kotlinStdlibProbe", "org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")

    add("arrowGlueFixture", project(mapOf("path" to ":kettle-testkit", "configuration" to "arrowGlueFixtureElements")))
}

// 03-10's functional test runs a real Gradle build that resolves dev.kettle artifacts by coordinate, so
// they must already be in the build-local repo (configured in the root build file) when the test starts.
//
// kettle-gradle-plugin publishes itself too: withPluginClasspath() injection made KGP's own
// KotlinCompilerPluginSupportPlugin invisible to the injected dev.kettle plugin classloader
// (NoClassDefFoundError), so the functional test resolves id("dev.kettle") from this build-local repo by
// Maven coordinate instead, exactly as a real consumer would.
val kettleTestRepoPublishTasks =
    listOf(
        ":kettle-model",
        ":kettle-mapper",
        ":kettle-tasty-emitter",
        ":kettle-compiler-plugin",
        ":kettle-gradle-plugin",
        // Phase 23 / DELIVER-01: KettleDerivedJarTransform's tool classpath resolves
        // "dev.kettle:kettle-consumer:$KETTLE_VERSION" by coordinate — it must be published here too.
        ":kettle-consumer",
        // 24-03: kettle-consumer's own POM depends on kettle-metadata-frontend, which ConsumerMain
        // resolves transitively from this same test repo. It MUST be (re)published here so the nested
        // build's out-of-process ConsumerMain sees the CURRENT front-end (e.g. 24-02's local/anonymous-
        // class skip that real Arrow's arrow/core/SequenceKt$zip$1$1 needs), not a stale earlier jar.
        ":kettle-metadata-frontend",
        // Phase 25 / SHARE-01: kettle-gradle-plugin's published POM now references kettle-consumer-support;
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
    inputs.files(scalaOracle).withPropertyName("scalaOracleClasspath")
    inputs.files(consumerFixture).withPropertyName("consumerFixtureJar")
    inputs.files(kotlinStdlibProbe).withPropertyName("kotlinStdlibProbeJar")
    inputs.files(arrowGlueFixture).withPropertyName("arrowGlueFixtureJar")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracle.asPath}",
                "-Dkettle.scalaOracle.version=$scalaTestVersion",
            )
        },
    )
    jvmArgumentProviders.add(
        CommandLineArgumentProvider { listOf("-Dkettle.dataEnumSealedFixture.jar=${consumerFixture.asPath}") },
    )
    jvmArgumentProviders.add(
        CommandLineArgumentProvider { listOf("-Dkettle.kotlinStdlibProbe.jar=${kotlinStdlibProbe.asPath}") },
    )
    jvmArgumentProviders.add(
        CommandLineArgumentProvider { listOf("-Dkettle.arrowGlueFixture.jar=${arrowGlueFixture.asPath}") },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
