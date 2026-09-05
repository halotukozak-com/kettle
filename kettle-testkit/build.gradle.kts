import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
}

// INFRA-01: which Scala 3 version the acceptance oracle runs with.
// VERSCFG-01: the default and both matrix legs live in gradle.properties
// (kettleScalaLatestVersion / kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides per invocation.
val scalaTestVersion: String =
    (findProperty("scalaTestVersion") as String?)
        ?: (findProperty("kettleScalaLatestVersion") as String?)
        ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

// Resolved independently of the test classpath so the oracle's Scala version is exactly
// scalaTestVersion and is not affected by the scala3-library tasty-query brings transitively.
val scalaOracle =
    configurations.create("scalaOracle") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }

// Phase 19 / CSPIKE-01: the plain-kotlinc toy library the consumer-side spike points Kettle at. Its own
// source set so that "this build has no dev.kettle dependency" is grep-assertable in one place, and so
// it is compiled by the ordinary Kotlin Gradle Plugin — no Kettle compiler plugin is applied anywhere.
val toyFixture: SourceSet = sourceSets.create("toyFixture")

val toyFixtureJar =
    tasks.register<Jar>("toyFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc toy library (kettle.sample.*) the Phase 19 spike consumes."
        archiveClassifier.set("toy-fixture")
        from(toyFixture.output)
    }

val toyFixtureElements =
    configurations.create("toyFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(toyFixtureElements.name, toyFixtureJar)

// Phase 19 / CSPIKE-01 (Blocker B): the same toy sources stamped with an OLDER @Metadata version, so the
// version-skew matrix has a real backward-compat point rather than only a synthetic patch. The Kotlin
// COMPILER is unchanged (kettleKotlinVersion stays the single knob, VERSCFG-02) — only the metadata
// version it stamps is lowered.
val toyFixtureOld: SourceSet =
    sourceSets.create("toyFixtureOld") {
        kotlin.setSrcDirs(listOf("src/toyFixture/kotlin"))
    }

tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileToyFixtureOldKotlin") {
    compilerOptions.freeCompilerArgs.add("-Xmetadata-version=2.0.0")
}

val toyFixtureOldJar =
    tasks.register<Jar>("toyFixtureOldJar") {
        group = "build"
        description = "The toy library stamped with an older @Metadata version (Blocker B skew matrix)."
        archiveClassifier.set("toy-fixture-old")
        from(toyFixtureOld.output)
    }

val toyFixtureOldElements =
    configurations.create("toyFixtureOldElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(toyFixtureOldElements.name, toyFixtureOldJar)

// Phase 20 / EXTRACT-01..03 + CPARITY-01: the CORE-SURFACE fixture. A second, PARALLEL plain-kotlinc
// library (package kettle.core, deliberately distinct from Phase 19's kettle.sample so both jars can sit
// on one classpath). Phase 19's toyFixture/toyFixtureOld are frozen evidence and are NOT edited.
val coreFixture: SourceSet = sourceSets.create("coreFixture")

val coreFixtureJar =
    tasks.register<Jar>("coreFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc core-surface fixture (kettle.core.*) Phase 20 consumes."
        archiveClassifier.set("core-fixture")
        from(coreFixture.output)
    }

val coreFixtureElements =
    configurations.create("coreFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(coreFixtureElements.name, coreFixtureJar)

// Phase 21 / CPARITY-02/03: the DATA/ENUM/SEALED fixture. A third, PARALLEL plain-kotlinc library
// (package kettle.dataenum, deliberately distinct from Phase 19's kettle.sample and Phase 20's
// kettle.core so all three fixture jars can coexist on one classpath). Phase 19/20's toyFixture/
// toyFixtureOld/coreFixture are frozen evidence and are NOT edited.
val dataEnumSealedFixture: SourceSet = sourceSets.create("dataEnumSealedFixture")

val dataEnumSealedFixtureJar =
    tasks.register<Jar>("dataEnumSealedFixtureJar") {
        group = "build"
        description =
            "Packages the plain-kotlinc data/enum/sealed fixture (kettle.dataenum.*) Phase 21 consumes."
        archiveClassifier.set("data-enum-sealed-fixture")
        from(dataEnumSealedFixture.output)
    }

val dataEnumSealedFixtureElements =
    configurations.create("dataEnumSealedFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(dataEnumSealedFixtureElements.name, dataEnumSealedFixtureJar)

// Phase 22 / CPARITY-04: the EXTENSION-FUNCTION / CONTEXT-PARAMETER fixture. A fourth, PARALLEL
// plain-kotlinc library (package kettle.extctx, deliberately distinct from every prior fixture's package
// so all four fixture jars can coexist on one classpath). Phase 19/20/21's toyFixture/toyFixtureOld/
// coreFixture/dataEnumSealedFixture are frozen evidence and are NOT edited.
val extContextFixture: SourceSet = sourceSets.create("extContextFixture")

val extContextFixtureJar =
    tasks.register<Jar>("extContextFixtureJar") {
        group = "build"
        description =
            "Packages the plain-kotlinc extension-function/context-parameter fixture (kettle.extctx.*) " +
                "Phase 22 consumes."
        archiveClassifier.set("ext-context-fixture")
        from(extContextFixture.output)
    }

val extContextFixtureElements =
    configurations.create("extContextFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(extContextFixtureElements.name, extContextFixtureJar)

dependencies {
    implementation(project(":kettle-model"))
    implementation(libs.tasty.query)
    implementation(libs.asm)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    // Phase 21 / DataEnumSealedFixtureHygieneTest: ClassNode-level InnerClasses/SourceFile reads
    // (same asm-tree recipe kettle-metadata-frontend/src/main already uses).
    testImplementation(libs.asm.tree)
    // Phase 22 / ContextReceiverTypesMeasurementTest: reads the real compiled @Metadata off the
    // extContextFixture jar directly (kotlin-metadata-jvm, already the project's pinned reader elsewhere).
    testImplementation(libs.kotlin.metadata.jvm)

    // Phase 19 / CSPIKE-01 (TEST SCOPE ONLY): the throwaway derived-jar assembler composes the shipped
    // mapper + emitter + TastyAttributionPass. kettle-testkit's MAIN source set deliberately still
    // depends on neither — ConsumerJarOracle stays decoupled from whatever produced the derived jar.
    testImplementation(project(":kettle-mapper"))
    testImplementation(project(":kettle-tasty-emitter"))

    // Phase 20 rung-3 proof (plan 20-06): drives the REAL front-end from kettle-testkit/src/test.
    testImplementation(project(":kettle-metadata-frontend"))

    // Phase 21 rung-3 proof (plan 21-04): drives the REAL production derived-jar assembler (21-03),
    // never a hand-built stand-in. No cycle: kettle-consumer/src/main never depends on kettle-testkit.
    testImplementation(project(":kettle-consumer"))

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")

    // The toy fixture is a plain Kotlin library: stdlib and nothing else. NO dev.kettle here, ever.
    "toyFixtureImplementation"(kotlin("stdlib"))
    "toyFixtureOldImplementation"(kotlin("stdlib"))
    "coreFixtureImplementation"(kotlin("stdlib"))
    "dataEnumSealedFixtureImplementation"(kotlin("stdlib"))
    "extContextFixtureImplementation"(kotlin("stdlib"))
}

tasks.test {
    useJUnitPlatform()
    inputs.files(scalaOracle).withPropertyName("scalaOracleClasspath")
    inputs.files(toyFixtureJar).withPropertyName("toyFixtureJar")
    inputs.files(coreFixtureJar).withPropertyName("coreFixtureJar")
    inputs.files(dataEnumSealedFixtureJar).withPropertyName("dataEnumSealedFixtureJar")
    inputs.files(extContextFixtureJar).withPropertyName("extContextFixtureJar")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracle.asPath}",
                "-Dkettle.scalaOracle.version=$scalaTestVersion",
                "-Dkettle.toyFixture.jar=${toyFixtureJar.get().archiveFile.get().asFile.absolutePath}",
                "-Dkettle.coreFixture.jar=${coreFixtureJar.get().archiveFile.get().asFile.absolutePath}",
                "-Dkettle.dataEnumSealedFixture.jar=" +
                    dataEnumSealedFixtureJar.get().archiveFile.get().asFile.absolutePath,
                "-Dkettle.extContextFixture.jar=" +
                    extContextFixtureJar.get().archiveFile.get().asFile.absolutePath,
            )
        },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
