#!/usr/bin/env bash
# Prepares protobuf's Kotlin sources in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into
kettle="$(cd "$(dirname "$0")/../.." && pwd)"

# The upstream build is Maven and the repository has no Gradle build, so the Kotlin sources get a small one of their own.
cp -R "$kettle/gradle/wrapper" gradle-wrapper-tmp && mkdir -p gradle && mv gradle-wrapper-tmp gradle/wrapper
cp "$kettle/gradlew" gradlew

# The protobuf-java version is the one the release tag builds: java/pom.xml declares it as the project version.
version="$(sed -n 's#^  <version>\(.*\)</version>$#\1#p' java/pom.xml | head -1)"
[ -n "$version" ] || { echo "no project version in java/pom.xml" >&2; exit 1; }

# kotlin.native.HidesFromObjC is an optional expectation, which only common sources of a multiplatform build may use. It affects
# Kotlin/Native output alone, so the line goes.
sed -i.bak '/@kotlin.native.HidesFromObjC/d; /ExperimentalObjCRefinement/d' java/kotlin/src/main/kotlin/com/google/protobuf/ProtoHiddenFromObjC.kt && rm java/kotlin/src/main/kotlin/com/google/protobuf/ProtoHiddenFromObjC.kt.bak

# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there.
cat > settings.gradle.kts <<KTS
pluginManagement {
  repositories {
    maven("$repo")
    gradlePluginPortal()
    mavenCentral()
  }
}

rootProject.name = "protobuf"
include(":protobuf-kotlin")
project(":protobuf-kotlin").projectDir = file("java/kotlin")
KTS

# Kettle's runtime artifacts resolve from the local repository only.
cat > java/kotlin/build.gradle.kts <<KTS
plugins {
  kotlin("jvm") version "$(sed -n 's/^kotlinVersion=//p' "$(dirname "$0")/library.properties")"
  id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"
}

repositories {
  exclusiveContent {
    forRepository { maven("$repo") }
    filter { includeGroupByRegex("com\\\\.halotukozak.*") }
  }
  mavenCentral()
}

dependencies {
  api("com.google.protobuf:protobuf-java:$version")
}
KTS
