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
        val classpaths =
            listOf(
                configurations.getByName("compileClasspath"),
                configurations.getByName("runtimeClasspath"),
                configurations.getByName("testCompileClasspath"),
                configurations.getByName("testRuntimeClasspath"),
            )
        inputs.files(classpaths).withPropertyName("modelClasspaths")
        doLast {
            val offenders =
                classpaths
                    .asSequence()
                    .flatMap { it.files }
                    .map { it.name }
                    .filter { fileName -> forbiddenModelArtifacts.any { fileName.contains(it) } }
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
