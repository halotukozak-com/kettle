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

dependencies {
    implementation(project(":kettle-model"))
    implementation(libs.tasty.query)
    implementation(libs.asm)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    // Phase 19 / CSPIKE-01 (TEST SCOPE ONLY): the throwaway derived-jar assembler composes the shipped
    // mapper + emitter + TastyAttributionPass. kettle-testkit's MAIN source set deliberately still
    // depends on neither — ConsumerJarOracle stays decoupled from whatever produced the derived jar.
    testImplementation(project(":kettle-mapper"))
    testImplementation(project(":kettle-tasty-emitter"))

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")

    // The toy fixture is a plain Kotlin library: stdlib and nothing else. NO dev.kettle here, ever.
    "toyFixtureImplementation"(kotlin("stdlib"))
}

tasks.test {
    useJUnitPlatform()
    inputs.files(scalaOracle).withPropertyName("scalaOracleClasspath")
    inputs.files(toyFixtureJar).withPropertyName("toyFixtureJar")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracle.asPath}",
                "-Dkettle.scalaOracle.version=$scalaTestVersion",
                "-Dkettle.toyFixture.jar=${toyFixtureJar.get().archiveFile.get().asFile.absolutePath}",
            )
        },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
