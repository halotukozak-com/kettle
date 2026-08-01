plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-gradle-plugin`
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.kotlin.gradle.plugin.api)
    // Deliberately NO in-build project dependency on the kettle-compiler-plugin module — the compiler
    // plugin runs inside kotlinc's classloader and must be referenced by Maven coordinates only
    // (ARCHITECTURE.md Anti-Pattern 3).
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}
