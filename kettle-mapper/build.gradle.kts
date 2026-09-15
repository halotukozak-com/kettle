plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-library`
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    // `api`, not `implementation`: this module's public surface returns dev.kettle.model.scala3 types.
    api(project(":kettle-model"))
    implementation(project(":kettle-util"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}
