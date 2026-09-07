plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
}

// Phase 25 / SHARE-01/02: the tool-agnostic support library shared by every consumer-side delivery
// layer (Gradle today; sbt/Mill in v1.3 Phases 27/28). Pure java.util.zip + java.nio.file + java.security
// code -- ZERO project-internal dependencies and, critically, ZERO build-tool API dependencies, so it
// stays usable from a non-Gradle build. checkConsumerSupportPurity below is the tripwire.
dependencies {
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

// Phase 25 / SHARE-01: mirrors :kettle-consumer's checkConsumerPurity exactly -- the same
// four-classpath artifact-filename scan. This module MUST stay resolvable from sbt/Mill/scala-cli in
// later phases, so it must never accidentally pick up a Gradle (or any build-tool) API jar.
val forbiddenConsumerSupportArtifacts =
    listOf(
        "gradle-api-",
        "gradle-test-kit-",
        "gradle-installation-beacon-",
        "gradle-core-api-",
        "gradle-base-services-",
    )

val checkConsumerSupportPurity =
    tasks.register("checkConsumerSupportPurity") {
        group = "verification"
        description = "Fails if :kettle-consumer-support resolves any build-tool (Gradle) API artifact (SHARE-01)."
        val classpaths =
            listOf(
                configurations.getByName("compileClasspath"),
                configurations.getByName("runtimeClasspath"),
                configurations.getByName("testCompileClasspath"),
                configurations.getByName("testRuntimeClasspath"),
            )
        inputs.files(classpaths).withPropertyName("consumerSupportClasspaths")
        doLast {
            val offenders =
                classpaths
                    .asSequence()
                    .flatMap { it.files }
                    .map { it.name }
                    .filter { fileName -> forbiddenConsumerSupportArtifacts.any { fileName.contains(it) } }
                    .distinct()
                    .sorted()
                    .toList()
            if (offenders.isNotEmpty()) {
                throw GradleException(
                    "SHARE-01 violation: :kettle-consumer-support must have zero build-tool API dependencies, but resolved: $offenders",
                )
            }
        }
    }

tasks.named("check") {
    dependsOn(checkConsumerSupportPurity)
}
