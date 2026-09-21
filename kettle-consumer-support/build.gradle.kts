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
        // A single FileCollection, not a List<Configuration>: a captured Configuration list stores into the
        // configuration cache without any reported problem and then fails to LOAD back out of it
        // ("Could not load the value of field `a` of `java.util.Arrays$ArrayList`", measured). The scan
        // below already flattened and de-duplicated the four classpaths, so the union is the same set.
        val classpaths =
            files(
                configurations.getByName("compileClasspath"),
                configurations.getByName("runtimeClasspath"),
                configurations.getByName("testCompileClasspath"),
                configurations.getByName("testRuntimeClasspath"),
            )
        inputs.files(classpaths).withPropertyName("consumerSupportClasspaths")
        // Captured at configuration time for the same reason `classpaths` is: a script-level val read from
        // inside doLast drags the build-script object into the cached task state, which the configuration
        // cache cannot serialize.
        val forbidden = forbiddenConsumerSupportArtifacts
        doLast {
            val offenders =
                classpaths.files
                    .asSequence()
                    .map { it.name }
                    .filter { fileName -> forbidden.any { fileName.contains(it) } }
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
