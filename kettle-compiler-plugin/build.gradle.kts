plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    compileOnly(libs.kotlin.compiler)        // SPI only — must NOT leak transitively
    implementation(project(":kettle-model"))
    testImplementation(libs.kotlin.compiler) // tests need the compiler on the runtime classpath
    testImplementation(libs.kctfork.core)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}
