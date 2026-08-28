// Points at the repo-root build-local Maven repository Kettle's own root build.gradle.kts publishes
// into (`kettleTestRepoDir = layout.buildDirectory.dir("kettle-test-repo")`), modeled on
// kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleSampleProject.kt — the same
// "resolve id(\"dev.kettle\") and the compiler plugin by Maven coordinate off a build-local repo" route a
// real consumer would use, except here the path is a literal relative path (three `../` segments: this
// project lives at examples/arrow-showcase/kotlin-lib/, three directories below the repo root) rather than
// a system property, since this module is meant to be opened and built standalone rather than launched
// from a JUnit test.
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

rootProject.name = "arrow-showcase-kotlin-lib"
