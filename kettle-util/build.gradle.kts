import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.power-assert")
    `java-library`
    `java-test-fixtures`
}

// Rewrites plain assert()/require()/check() calls in test code to report the actual sub-expression
// values on failure, so call sites stop hand-writing "expected X but got Y" messages.
@OptIn(ExperimentalKotlinGradlePluginApi::class)
powerAssert {
    functions = setOf("kotlin.assert", "kotlin.require", "kotlin.check")
    includedSourceSets = setOf("test", "testFixtures")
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
    // The helper is inline, so its JUnit calls compile into each consumer's own bytecode.
    testFixturesApi(libs.junit.jupiter)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Test fixtures stay a build-internal source set: kettle-util's published artifact carries no test variant.
val javaComponent = components["java"] as AdhocComponentWithVariants
javaComponent.withVariantsFromConfiguration(configurations["testFixturesApiElements"]) { skip() }
javaComponent.withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) { skip() }

tasks.test {
    useJUnitPlatform()
}
