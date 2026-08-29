// Points at the repo-root build-local Maven repository Kettle's own root build.gradle.kts publishes into
// (`kettleTestRepoDir = layout.buildDirectory.dir("kettle-test-repo")`) -- see
// examples/arrow-showcase/kotlin-lib/settings.gradle.kts for the full rationale this file mirrors verbatim
// (this module lives at the same depth, examples/feature-showcase/kotlin-lib/, three directories below the
// repo root).
pluginManagement {
    repositories {
        maven { url = uri("../../../build/kettle-test-repo") }
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        maven { url = uri("../../../build/kettle-test-repo") }
        mavenCentral()
    }
}

rootProject.name = "feature-showcase-kotlin-lib"
