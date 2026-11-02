
plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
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

dependencies {
    implementation(project(":kettle-util"))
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

// kettle-model is the language-neutral seam between "reading Kotlin" and "writing TASTY".
// It must stay resolvable without any Kotlin-compiler or Scala artifact on any of its classpaths.
val forbiddenModelArtifacts = listOf(
        "kotlin-compiler",
        "kotlin-scripting",
        "scala3-",
        "scala-library",
        "scala-reflect",
        "tasty-",
        // Tripwire: kettle-model must never learn to read @Metadata or bytecode itself — that is
        // kettle-metadata-frontend's job. A future accidental collapse of the seam fails loudly here.
        "kotlin-metadata",
        "asm",
        "kctfork",
    )

val checkModelPurity = registerPurityGate(
        taskName = "checkModelPurity",
        moduleName = ":kettle-model",
        kind = "compiler/Scala",
        forbidden = forbiddenModelArtifacts,
    )

tasks.named("check") {
    dependsOn(checkModelPurity)
}
