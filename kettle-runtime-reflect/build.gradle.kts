import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    scala
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        freeCompilerArgs.add("-Xcollection-literals")
        freeCompilerArgs.add("-Xcompanion-blocks-and-extensions")
        freeCompilerArgs.add("-Xreturn-value-checker=full")
    }
}

// Production sources are Scala 3; Kotlin is applied only to compile the tests. Defaults to the LTS floor so the
// jar stays usable by every supported Scala 3 consumer; -PscalaTestVersion lets each CI leg compile and test it
// with that leg's compiler. The val must not be named `scalaVersion`: inside `scala {}` that name resolves to the
// extension property itself (circular evaluation).
val runtimeScalaVersion: String = findTypedProperty<String>("scalaTestVersion")
    ?: findTypedProperty<String>("kettleScalaLtsVersion")
    ?: error("Neither -PscalaTestVersion nor kettleScalaLtsVersion (gradle.properties) is set")

scala {
    scalaVersion = runtimeScalaVersion
}

val kotlinVersion: String = findTypedProperty<String>("kotlinVersion")
    ?: findTypedProperty<String>("kettleKotlinVersion")
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.jackson.databind)
    testImplementation(libs.kotlinx.serialization.json.jvm)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Test sources are Kotlin (kotlinc's own typeOf values) and Scala (the macro under test); the two compilers
// don't share ordering/classpath the way java+scala do.
tasks.named<ScalaCompile>("compileTestScala") {
    dependsOn(tasks.named("compileTestKotlin"))
    classpath += files(tasks.named("compileTestKotlin").map { it.outputs.files })
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}

val checkRuntimeReflectPurity = registerPurityGate(
    taskName = "checkRuntimeReflectPurity",
    moduleName = ":kettle-runtime-reflect",
    kind = "kotlinx-coroutines or project",
    forbidden = listOf("kotlinx-coroutines"),
    forbidProjectDependencies = true,
)

tasks.named("check") {
    dependsOn(checkRuntimeReflectPurity)
}
