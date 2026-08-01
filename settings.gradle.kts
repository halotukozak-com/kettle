pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "kettle"

include(
    "kettle-model",
    "kettle-mapper",
    "kettle-tasty-emitter",
    "kettle-compiler-plugin",
    "kettle-gradle-plugin",
    "kettle-testkit",
)
