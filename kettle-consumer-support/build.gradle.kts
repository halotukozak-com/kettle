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

// The tool-agnostic support library shared by every consumer-side delivery
// layer (Gradle, sbt, Mill). java.util.zip + java.nio.file + java.security code whose only
// project-internal dependency is the published, build-tool-free :kettle-util -- and, critically, ZERO
// build-tool API dependencies, so it stays usable from a non-Gradle build. checkConsumerSupportPurity
// below is the tripwire.
dependencies {
    implementation(project(":kettle-util"))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions.core)
    testRuntimeOnly(libs.junit.platform.launcher)

    testFixturesApi(libs.kotest.assertions.core)
}

// Test fixtures stay a build-internal source set: kettle-consumer-support's published artifact carries no test variant.
val javaComponent = components["java"] as AdhocComponentWithVariants
javaComponent.withVariantsFromConfiguration(configurations["testFixturesApiElements"]) { skip() }
javaComponent.withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) { skip() }

tasks.test {
    useJUnitPlatform()
}

// Mirrors :kettle-consumer's checkConsumerPurity exactly -- the same
// four-classpath artifact-filename scan. This module MUST stay resolvable from sbt/Mill/scala-cli in
// later phases, so it must never accidentally pick up a Gradle (or any build-tool) API jar.
val forbiddenConsumerSupportArtifacts = listOf(
    "gradle-api-",
    "gradle-test-kit-",
    "gradle-installation-beacon-",
    "gradle-core-api-",
    "gradle-base-services-",
)

val checkConsumerSupportPurity = registerPurityGate(
    taskName = "checkConsumerSupportPurity",
    moduleName = ":kettle-consumer-support",
    kind = "build-tool API",
    forbidden = forbiddenConsumerSupportArtifacts,
)

tasks.named("check") {
    dependsOn(checkConsumerSupportPurity)
}
