import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(25)
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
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

// Built on JDK 25, emitting Java 17 bytecode.
tasks.withType<JavaCompile>().configureEach { options.release.set(17) }

// Which Scala 3 version the acceptance oracle runs with. The default and both matrix legs live in
// gradle.properties (kettleScalaLatestVersion / kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides
// per invocation.
val scalaTestVersion: String =
    findTypedProperty<String>("scalaTestVersion")
        ?: findTypedProperty<String>("kettleScalaLatestVersion")
        ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

// Resolved independently of the test classpath so the oracle's Scala version is exactly
// scalaTestVersion and is not affected by the scala3-library tasty-query brings transitively.
val scalaOracle = resolvableProbe("scalaOracle")

// The real published arrow-raise-ktor-server jar and its transitive graph (ktor, arrow-core, kotlin-stdlib): the
// reified-marker rewriter test rewrites a class out of it and runs the result.
val kettleArrowRelease: String =
    findTypedProperty<String>("kettleArrowRelease")
        ?: error("kettleArrowRelease (gradle.properties) is not set")
val arrowRaiseKtorServerProbe = resolvableProbe("arrowRaiseKtorServerProbe")

// kotlin-reflect as a file: the cloner tests load a nullable typeOf with and without it on the class path of
// an isolated class loader, so it must not be on the test class path itself.
val kettleKotlinVersion: String =
    findTypedProperty<String>("kettleKotlinVersion")
        ?: error("kettleKotlinVersion (gradle.properties) is not set")
val kotlinReflectProbe = resolvableProbe("kotlinReflectProbe")

// kotlinc's coroutine transformer runs in an isolated class loader over the user's own compiler jar. The code that
// drives it is compiled here against the 2.1 compiler line, which the 2.1 to 2.3 lines accept, and ships as
// resources only, so the compiler's shaded ASM never reaches this module's class path.
val coroutineBridge: SourceSet = sourceSets.create("coroutineBridge")
val coroutineBridgeResourceDir = "halotukozak/kettle/emitter/coroutines/bridge-classes"
val coroutineBridgeShared = tasks.register<Copy>("coroutineBridgeSharedSources") {
    from(rootProject.file("kettle-util/src/main/kotlin/halotukozak/kettle/util")) {
        include("JvmInternalName.kt", "Descriptor.kt", "NonEmptyString.kt", "JvmTypes.kt", "JvmNames.kt")
    }
    into(layout.buildDirectory.dir("generated/coroutineBridgeShared/halotukozak/kettle/util"))
}
kotlin.sourceSets.named("coroutineBridge") {
    kotlin.srcDir(coroutineBridgeShared.map { layout.buildDirectory.dir("generated/coroutineBridgeShared").get() })
}
val kettleKotlinLine21: String =
    findTypedProperty<String>("kettleKotlinLine21Version")
        ?: error("kettleKotlinLine21Version (gradle.properties) is not set")
tasks.processResources {
    from(coroutineBridge.output.classesDirs) {
        into(coroutineBridgeResourceDir)
        rename { "$it.bin" }
    }
}

// The Kotlin compiler of the line the coroutine bridge is built for, as a file: the transformer tests run kotlinc's own
// coroutine transformer from it, so it must not be on the test class path itself.
val coroutineCompilerProbe = detachedJarProbe("coroutineCompilerProbe")

dependencies {
    implementation(project(":kettle-model"))
    implementation(project(":kettle-util"))
    implementation(project(":kettle-metadata-frontend")) // pairs a reified suspend host with the overload it delegates to
    implementation(libs.tasty.core) // org.scala-lang:tasty-core_3 -- see tastyCore in gradle/libs.versions.toml for the pinned version -- buffer/tag/hash primitives
    implementation(libs.tasty.query) // ch.epfl.scala:tasty-query_3:1.8.0 — stdlib symbol lookup
    implementation(libs.asm) // org.ow2.asm:asm:9.10.1 — ClassFileEditor only (see its file KDoc)

    "coroutineBridgeCompileOnly"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine21")
    "coroutineBridgeCompileOnly"(kotlin("stdlib"))

    testFixturesApi(libs.kotest.assertions.core)
    testFixturesApi(project(":kettle-testkit"))
    // AstDecoder (testFixtures) uses kettle-util recursion helpers and the tasty-core reader.
    testFixturesImplementation(project(":kettle-util"))
    testFixturesImplementation(libs.tasty.core)
    testImplementation(project(":kettle-testkit"))
    // OperatorAliasRuntimeBackingSpecTest: TEST SCOPE ONLY, so
    // `RuntimeBackingSpec.allFor` can be driven from a REAL `MappedModule` (extracted +
    // mapped the SAME way `kettle-consumer`'s `DerivedJarAssembler` does) rather than a hand-built
    // `Scala3DefDef` -- mirrors kettle-consumer's own (production-scope) dependency on both, added
    // here test-only since kettle-tasty-emitter's own MAIN source set must stay decoupled from the
    // mapper/front-end (it is downstream of them in the real pipeline, never upstream).
    testImplementation(project(":kettle-mapper"))
    testImplementation(project(":kettle-metadata-frontend"))
    // DerivedJarAssembler.assemble -- the REAL production derivation entry point, test scope only (mirrors
    // the kettle-mapper/kettle-metadata-frontend test-only dependencies immediately above: this module's own
    // MAIN source set stays decoupled from everything downstream of it in the real pipeline).
    testImplementation(project(":kettle-consumer"))
    // The inline twin of a captured-superclass function names `Boxed` of this module, which the consumer must see.
    testImplementation(project(":kettle-runtime-reflect"))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(testFixtures(project(":kettle-model")))
    testImplementation(testFixtures(project(":kettle-util")))
    testImplementation(libs.asm.util) // CheckClassAdapter -- verifies a vararg forwarder's Seq->Array adapter
    testRuntimeOnly(libs.junit.platform.launcher)

    add("arrowRaiseKtorServerProbe", "io.arrow-kt:arrow-raise-ktor-server-jvm:$kettleArrowRelease")
    add("arrowRaiseKtorServerProbe", kotlin("stdlib"))
    add("kotlinReflectProbe", "org.jetbrains.kotlin:kotlin-reflect:$kettleKotlinVersion")
    add("coroutineCompilerProbe", "org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine21")

    // The real arrow-raise-ktor-server(-resources) routing hosts and an in-memory ktor engine: the suspend-lambda
    // clone rows serve real requests through the rewritten hosts.
    testImplementation("io.arrow-kt:arrow-raise-ktor-server-jvm:$kettleArrowRelease")
    testImplementation("io.arrow-kt:arrow-raise-ktor-server-resources-jvm:$kettleArrowRelease")
    testImplementation("io.ktor:ktor-server-test-host-jvm:3.6.3")
    testImplementation("io.ktor:ktor-server-resources-jvm:3.6.3")
    testImplementation("org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.13.0")
    testImplementation(libs.kotlinx.coroutines.core.jvm)

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")
}

// A resolvable/non-consumable/non-transitive configuration pointing at
// kettle-testkit's extContextFixtureElements -- the SAME fixture-jar-as-FILE pattern
// kettle-consumer's own identically-named configuration already uses.
val extContextFixture = detachedJarProbe("extContextFixture")

// kettle-runtime's jar alone, as a FILE: it names scala-library, which must stay off the test classpath.
val kettleRuntimeJar = detachedJarProbe("kettleRuntimeJar")

dependencies {
    add("kettleRuntimeJar", project(":kettle-runtime"))
    add(
        "extContextFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "extContextFixtureElements")),
    )
}

tasks.test {
    useJUnitPlatform()
    maxHeapSize = "3g"
    inputs.files(scalaOracle).withPropertyName("scalaOracleClasspath")
    inputs.files(extContextFixture).withPropertyName("extContextFixtureJar")
    inputs.files(arrowRaiseKtorServerProbe).withPropertyName("arrowRaiseKtorServerClasspath")
    inputs.files(kotlinReflectProbe).withPropertyName("kotlinReflectJar")
    inputs.files(coroutineCompilerProbe).withPropertyName("coroutineCompilerJar")
    inputs.files(kettleRuntimeJar).withPropertyName("kettleRuntimeJarFile")
    // Captured at configuration time as FileCollections, not as resolved paths: a
    // CommandLineArgumentProvider is part of the task state the configuration cache serializes, and reading
    // script-level vals from inside it drags the build-script object along. A raw Configuration is itself
    // unserializable (measured), so each one is wrapped with files(...). Every `.asPath` below still
    // resolves at execution time, exactly as before.
    val scalaOracleFiles = files(scalaOracle)
    val scalaOracleVersion = scalaTestVersion
    val extContextFixtureFiles = files(extContextFixture)
    val arrowRaiseKtorServerFiles = files(arrowRaiseKtorServerProbe)
    val kotlinReflectFiles = files(kotlinReflectProbe)
    val coroutineCompilerFiles = files(coroutineCompilerProbe)
    val kettleRuntimeFiles = files(kettleRuntimeJar)
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracleFiles.asPath}",
                "-Dkettle.scalaOracle.version=$scalaOracleVersion",
                "-Dkettle.extContextFixture.jar=${extContextFixtureFiles.asPath}",
                "-Dkettle.arrowRaiseKtorServer.classpath=${arrowRaiseKtorServerFiles.asPath}",
                "-Dkettle.kotlinReflect.jar=${kotlinReflectFiles.asPath}",
                "-Dkettle.coroutineCompiler.jar=${coroutineCompilerFiles.asPath}",
                "-Dkettle.kettleRuntime.jar=${kettleRuntimeFiles.asPath}",
            )
        },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}

// A plain-kotlinc fixture compiled by this module itself (kettle.mutableobj.*): objects whose own mutable
// `var` member(s) must pickle a sibling setter DEFDEF the same way a class-body `var` already does -- a
// regression fixture generalizing the scalac compiler-crash fix beyond kotlin-logging's own exercised
// KotlinLoggingConfiguration shape. Its classpath is not among any checkFrontendPurity scan, and the jar is
// read as a FILE in tests.
val mutableObjectFixture: SourceSet = sourceSets.create("mutableObjectFixture")

dependencies {
    "mutableObjectFixtureImplementation"(kotlin("stdlib"))
}

val mutableObjectFixtureJar = tasks.register<Jar>("mutableObjectFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc mutable-object fixture (kettle.mutableobj.*)."
    archiveClassifier.set("mutable-object-fixture")
    from(mutableObjectFixture.output)
}

tasks.test {
    inputs.files(mutableObjectFixtureJar).withPropertyName("mutableObjectFixtureJar")
    val mutableObjectFixtureJarFile = mutableObjectFixtureJar.flatMap { it.archiveFile }
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.mutableObjectFixture.jar=" +
                    "${mutableObjectFixtureJarFile.get().asFile.absolutePath}",
            )
        },
    )
}

// Test fixtures stay a build-internal source set: kettle-tasty-emitter's published artifact carries no test variant.
val javaComponent = components["java"] as AdhocComponentWithVariants
javaComponent.withVariantsFromConfiguration(configurations["testFixturesApiElements"]) { skip() }
javaComponent.withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) { skip() }
