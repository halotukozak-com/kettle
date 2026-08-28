import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
}

// INFRA-01 / EMIT-03: which Scala 3 version the acceptance oracle runs with.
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

dependencies {
    implementation(project(":kettle-model"))
    implementation(libs.tasty.core) // org.scala-lang:tasty-core_3 -- see tastyCore in gradle/libs.versions.toml for the pinned version -- buffer/tag/hash primitives
    implementation(libs.tasty.query) // ch.epfl.scala:tasty-query_3:1.8.0 — EMIT-02 stdlib symbol lookup
    implementation(libs.asm) // org.ow2.asm:asm:9.10.1 — ClassFileEditor only (see its file KDoc)

    testImplementation(project(":kettle-testkit"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")
}

tasks.test {
    useJUnitPlatform()
    maxHeapSize = "3g"
    inputs.files(scalaOracle).withPropertyName("scalaOracleClasspath")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracle.asPath}",
                "-Dkettle.scalaOracle.version=$scalaTestVersion",
            )
        },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
