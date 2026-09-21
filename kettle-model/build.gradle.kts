plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    // Class-level JUnit5 parallelism: different test classes run concurrently, methods within one class
    // stay on that class's own thread. kettle-gradle-plugin, kettle-testkit and kettle-compiler-plugin are
    // deliberately excluded and stay sequential.
    systemProperty("junit.jupiter.execution.parallel.enabled", "true")
    systemProperty("junit.jupiter.execution.parallel.mode.default", "same_thread")
    systemProperty("junit.jupiter.execution.parallel.mode.classes.default", "concurrent")
    systemProperty("junit.jupiter.execution.parallel.config.strategy", "dynamic")
}

// INFRA-04: kettle-model is the language-neutral seam between "reading Kotlin" and "writing TASTY".
// It must stay resolvable without any Kotlin-compiler or Scala artifact on any of its classpaths.
val forbiddenModelArtifacts =
    listOf(
        "kotlin-compiler",
        "kotlin-scripting",
        "scala3-",
        "scala-library",
        "scala-reflect",
        "tasty-",
        // v1.2 tripwire: kettle-model must never learn to read @Metadata or bytecode itself — that is
        // kettle-metadata-frontend's job. A future accidental collapse of the seam fails loudly here.
        "kotlin-metadata",
        "asm",
        "kctfork",
    )

val checkModelPurity =
    tasks.register("checkModelPurity") {
        group = "verification"
        description = "Fails if :kettle-model resolves any Kotlin-compiler or Scala artifact (INFRA-04)."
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
        inputs.files(classpaths).withPropertyName("modelClasspaths")
        // Captured at configuration time for the same reason `classpaths` is: forbiddenModelArtifacts is a
        // script-level val, which the Kotlin DSL compiles to a property of the build-script class -- reading
        // it from inside doLast drags a reference to that script object into the cached task state, which
        // the configuration cache cannot serialize.
        val forbidden = forbiddenModelArtifacts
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
                    "INFRA-04 violation: :kettle-model must have zero compiler/Scala dependencies, but resolved: $offenders",
                )
            }
        }
    }

tasks.named("check") {
    dependsOn(checkModelPurity)
}
