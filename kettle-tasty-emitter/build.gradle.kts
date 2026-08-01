plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":kettle-model"))
    implementation(libs.tasty.core)          // org.scala-lang:tasty-core_3:3.8.4 — format primitives for Phase 2
    testImplementation(libs.tasty.query)     // ch.epfl.scala:tasty-query_3:1.8.0 — read-only verification
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}
