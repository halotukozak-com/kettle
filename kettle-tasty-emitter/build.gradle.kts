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
    implementation(project(":kettle-util"))
    implementation(libs.tasty.core) // org.scala-lang:tasty-core_3 -- see tastyCore in gradle/libs.versions.toml for the pinned version -- buffer/tag/hash primitives
    implementation(libs.tasty.query) // ch.epfl.scala:tasty-query_3:1.8.0 — EMIT-02 stdlib symbol lookup
    implementation(libs.asm) // org.ow2.asm:asm:9.10.1 — ClassFileEditor only (see its file KDoc)

    testImplementation(project(":kettle-testkit"))
    // 22-02 (CPARITY-04, OperatorAliasRuntimeBackingSpecTest): TEST SCOPE ONLY, so
    // `RuntimeBackingSpec.allFor` can be driven from a REAL `MappedModule` (extracted +
    // mapped the SAME way `kettle-consumer`'s `DerivedJarAssembler` does) rather than a hand-built
    // `Scala3DefDef` -- mirrors kettle-consumer's own (production-scope) dependency on both, added
    // here test-only since kettle-tasty-emitter's own MAIN source set must stay decoupled from the
    // mapper/front-end (it is downstream of them in the real pipeline, never upstream).
    testImplementation(project(":kettle-mapper"))
    testImplementation(project(":kettle-metadata-frontend"))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.asm.util) // CheckClassAdapter -- verifies a vararg forwarder's Seq->Array adapter
    testRuntimeOnly(libs.junit.platform.launcher)

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")
}

// 22-02 (CPARITY-04): a resolvable/non-consumable/non-transitive configuration pointing at
// kettle-testkit's extContextFixtureElements -- the SAME fixture-jar-as-FILE pattern
// kettle-consumer's own identically-named configuration already uses (build.gradle.kts, Phase 22).
val extContextFixture =
    configurations.create("extContextFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

dependencies {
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
    // Captured at configuration time as FileCollections, not as resolved paths: a
    // CommandLineArgumentProvider is part of the task state the configuration cache serializes, and reading
    // script-level vals from inside it drags the build-script object along. A raw Configuration is itself
    // unserializable (measured), so each one is wrapped with files(...). Every `.asPath` below still
    // resolves at execution time, exactly as before.
    val scalaOracleFiles = files(scalaOracle)
    val scalaOracleVersion = scalaTestVersion
    val extContextFixtureFiles = files(extContextFixture)
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracleFiles.asPath}",
                "-Dkettle.scalaOracle.version=$scalaOracleVersion",
                "-Dkettle.extContextFixture.jar=${extContextFixtureFiles.asPath}",
            )
        },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
