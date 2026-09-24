import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    scala
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
}

// Production sources are Scala 3; Kotlin is applied only to compile the tests.
// Defaults to the LTS floor so the jar stays usable by every supported Scala 3 consumer; -PscalaTestVersion
// lets each CI leg compile and test it with that leg's compiler. The val must not be named `scalaVersion`:
// inside `scala {}` that name resolves to the extension property itself (circular evaluation).
val runtimeScalaVersion: String = (findProperty("scalaTestVersion") as String?)
    ?: (findProperty("kettleScalaLtsVersion") as String?)
    ?: error("Neither -PscalaTestVersion nor kettleScalaLtsVersion (gradle.properties) is set")

scala {
    scalaVersion = runtimeScalaVersion
}

val kotlinVersion: String = (findProperty("kotlinVersion") as String?)
    ?: (findProperty("kettleKotlinVersion") as String?)
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}

// Scans only the module's own four classpaths: the Kotlin plugin's compiler tooling configurations carry
// kotlinx-coroutines legitimately and are not part of what this module ships or tests against.
val forbiddenRuntimeArtifacts = listOf("kotlinx-coroutines")

val checkRuntimePurity =
    tasks.register("checkRuntimePurity") {
        group = "verification"
        description = "Fails if :kettle-runtime resolves kotlinx-coroutines or depends on another project."
        val classpathNames = listOf("compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath")
        val classpaths =
            files(
                configurations.getByName("compileClasspath"),
                configurations.getByName("runtimeClasspath"),
                configurations.getByName("testCompileClasspath"),
                configurations.getByName("testRuntimeClasspath"),
            )
        inputs.files(classpaths).withPropertyName("runtimeClasspaths")
        val projectDependencies =
            classpathNames
                .asSequence()
                .map { configurations.getByName(it) }
                .flatMap { it.allDependencies.withType<ProjectDependency>().asSequence() }
                .map { it.path }
                .distinct()
                .sorted()
                .toList()
        val forbidden = forbiddenRuntimeArtifacts
        doLast {
            val offenders =
                classpaths.files
                    .asSequence()
                    .map { it.name }
                    .filter { fileName -> forbidden.any { fileName.contains(it) } }
                    .distinct()
                    .sorted()
                    .toList()
            if (offenders.isNotEmpty() || projectDependencies.isNotEmpty()) {
                throw GradleException(
                    ":kettle-runtime must depend only on kotlin-stdlib and the Scala 3 library. " +
                        "Forbidden artifacts: $offenders; project dependencies: $projectDependencies",
                )
            }
        }
    }

tasks.named("check") {
    dependsOn(checkRuntimePurity)
}
