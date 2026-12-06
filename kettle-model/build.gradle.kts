plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-library`
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(25)
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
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

// Built on JDK 25, emitting Java 21 bytecode.
tasks.withType<JavaCompile>().configureEach { options.release.set(21) }

dependencies {
    implementation(project(":kettle-util"))
    testFixturesApi(project(":kettle-util"))
    testFixturesApi(libs.kotest.assertions.core)
    testImplementation(testFixtures(project(":kettle-util")))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}

enableJUnit5ClassLevelParallelism()

// Test fixtures stay a build-internal source set: kettle-model's published artifact carries no test variant.
val javaComponent = components["java"] as AdhocComponentWithVariants
javaComponent.withVariantsFromConfiguration(configurations["testFixturesApiElements"]) { skip() }
javaComponent.withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) { skip() }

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
