#!/usr/bin/env bash
# Edits kotlin-result's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# The toolchain resolver plugin downloads JDKs; the runner's JDKs are used as they are.
p = "settings.gradle.kts"
s = open(p).read()
s = s.replace('    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"\n', '')

# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there.
s = s.replace(
    "pluginManagement {\n    repositories {\n",
    'pluginManagement {\n    repositories {\n        maven("%s") {\n            content { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n' % repo,
    1,
)
open(p, "w").write(s)

# The build asks for a Java 8 toolchain; the runners offer 8, 21 and 25 and a laptop may offer none of them. 25 runs Gradle,
# and the classes are still written for Java 17 so that the Scala consumer can load them on an older JDK.
p = "buildSrc/src/main/kotlin/kotlin-conventions.gradle.kts"
s = open(p).read()
s = s.replace("jvmToolchain(8)", "jvmToolchain(25)\n    jvm { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }")
open(p, "w").write(s)
open("gradle.properties", "a").write("\nkotlin.jvm.target.validation.mode=warning\n")

# Apply Kettle to the module, and resolve Kettle's runtime artifacts from the local repository only.
p = "kotlin-result/build.gradle.kts"
s = open(p).read()
s = s.replace(
    '    id("kotlin-conventions")\n',
    '    id("kotlin-conventions")\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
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
