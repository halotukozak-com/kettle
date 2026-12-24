#!/usr/bin/env bash
# Edits cache4k's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

# The build asks Gradle for a daemon JVM that is downloaded; the runner's JDKs are used as they are.
rm -f gradle/gradle-daemon-jvm.properties build-logic/gradle/gradle-daemon-jvm.properties

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# The build logic asks for a Java 23 toolchain from Azul, which no runner has; the JDK that runs Gradle compiles it.
p = "build-logic/build.gradle.kts"
s = open(p).read()
s = s.replace(
    "kotlin {\n    jvmToolchain {\n        languageVersion.set(JavaLanguageVersion.of(23))\n        vendor.set(JvmVendorSpec.AZUL)\n    }\n}\n\n",
    "",
    1,
)
open(p, "w").write(s)

# The convention plugin asks for the same toolchain.
p = "build-logic/src/main/kotlin/io/github/reactivecircus/cache4k/buildlogic/convention/ConventionPlugin.kt"
s = open(p).read()
s = s.replace(
    "    jvmToolchain {\n        languageVersion.set(JavaLanguageVersion.of(23))\n        vendor.set(JvmVendorSpec.AZUL)\n    }\n",
    "",
    1,
)
open(p, "w").write(s)

# The toolchain resolver plugin downloads JDKs, and its version is read from the version catalog; neither is needed.
p = "build-logic/settings.gradle.kts"
open(p, "w").write('''pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}
''')

# The same, and Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there.
p = "settings.gradle.kts"
open(p, "w").write('''pluginManagement {
    includeBuild("build-logic")

    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("%s") {
            content { includeGroupByRegex("com\\\\.halotukozak.*") }
        }
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "cache4k"
include(":cache4k")
''' % repo)

# Apply Kettle to the module, and resolve Kettle's runtime artifacts from the local repository only.
p = "cache4k/build.gradle.kts"
s = open(p).read()
s = s.replace(
    '    id("cache4k.convention")\n',
    '    id("cache4k.convention")\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
    1,
)
s += '''
repositories {
    exclusiveContent {
        forRepository { maven("%s") }
        filter { includeGroupByRegex("com\\\\.halotukozak.*") }
    }
}
''' % repo
open(p, "w").write(s)
PY
