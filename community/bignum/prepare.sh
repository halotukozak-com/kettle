#!/usr/bin/env bash
# Edits Kotlin Multiplatform BigNum's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there.
p = "settings.gradle.kts"
s = open(p).read()
s = s.replace(
    "pluginManagement {\n    repositories {\n",
    'pluginManagement {\n    repositories {\n        maven("%s") {\n            content { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n' % repo,
    1,
)
open(p, "w").write(s)

# The module has no toolchain, so the classes would be written for the Gradle JDK; they are written for Java 17 so that the
# Scala consumer can load them on an older JDK.
p = "bignum/build.gradle.kts"
s = open(p).read()
s = s.replace("    jvm()\n", "    jvm { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }\n", 1)

# Apply Kettle to the module, and resolve Kettle's runtime artifacts from the local repository only.
s = s.replace(
    "    kotlin(PluginsDeps.multiplatform)\n",
    '    kotlin(PluginsDeps.multiplatform)\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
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
