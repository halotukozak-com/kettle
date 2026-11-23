pluginManagement {
    // A Gradle `plugins {}` block requires constant literal versions and cannot read
    // findProperty(), so the Kotlin Gradle Plugin's version is declared here instead -- Gradle's own
    // documented "manage plugin versions via properties" mechanism. The default lives in gradle.properties
    // rather than gradle/libs.versions.toml because version catalogs are explicitly unreachable from
    // settings scope ("plugins declared in a version catalog cannot be used within settings files or
    // settings plugins"). `providers` here resolves against the outer Settings object.
    val kotlinVersion: String =
        providers.gradleProperty("kotlinVersion")
            .orElse(providers.gradleProperty("kettleKotlinVersion"))
            .get()

    plugins {
        id("org.jetbrains.kotlin.jvm") version kotlinVersion
        id("org.jetbrains.kotlin.plugin.power-assert") version kotlinVersion
    }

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
        // Property-gated so default builds never see a third-party repository; only org.scala-lang NIGHTLY versions
        // can come from it. It is declared before Maven Central, and Central is told it has no NIGHTLY versions:
        // Gradle stops at the first non-404 answer, so a Central rate limit (429) would otherwise fail the lookup
        // before the nightly repository is asked. Nested fixture builds with their own repositories are not covered.
        val nightlyRepo = providers.gradleProperty("kettleScalaNightlyRepo").orNull == "true"
        if (nightlyRepo) {
            maven {
                name = "scalaNightlies"
                url = uri("https://repo.scala-lang.org/artifactory/maven-nightlies")
                content {
                    includeVersionByRegex("org\\.scala-lang", ".*", ".*-NIGHTLY")
                }
            }
        }
        mavenCentral {
            if (nightlyRepo) {
                content {
                    excludeVersionByRegex("org\\.scala-lang", ".*", ".*-NIGHTLY")
                }
            }
        }
    }
}

rootProject.name = "kettle"

include(
    "kettle-util",
    "kettle-model",
    "kettle-mapper",
    "kettle-tasty-emitter",
    "kettle-metadata-frontend",
    "kettle-compiler-plugin",
    "kettle-consumer",
    "kettle-consumer-support",
    "kettle-gradle-plugin",
    "kettle-testkit",
    "kettle-runtime",
    "kettle-runtime-reflect",
    "kettle-coroutines-runtime",
)
