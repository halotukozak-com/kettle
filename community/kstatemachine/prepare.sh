#!/usr/bin/env bash
# Edits KStateMachine's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there. The settings file has no
# pluginManagement block, and it must be the first statement.
p = "settings.gradle.kts"
s = open(p).read()
s = (
    'pluginManagement {\n    repositories {\n        gradlePluginPortal()\n        mavenCentral()\n        maven("%s") {\n'
    '            content { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n    }\n}\n\n' % repo
) + s
open(p, "w").write(s)

# The build asks for a Java 17 toolchain; the runners offer 8, 21 and 25 and a laptop may offer none of them. 25 runs Gradle,
# and the classes are still written for Java 17 so that the Scala consumer can load them on an older JDK.
p = "kstatemachine/build.gradle.kts"
s = open(p).read()
s = s.replace("jvmToolchain(libs.versions.jdk.get().toInt())", "jvmToolchain(25)")
s = s.replace("    jvm {}\n", "    jvm { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }\n", 1)

# Apply Kettle to the module, and resolve Kettle's runtime artifacts from the local repository only.
s = s.replace(
    "    alias(libs.plugins.kotlin.multiplatform)\n",
    '    alias(libs.plugins.kotlin.multiplatform)\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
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
