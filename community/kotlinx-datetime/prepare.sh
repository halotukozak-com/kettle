#!/usr/bin/env bash
# Edits kotlinx-datetime's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

# The build asks for a Java 8 toolchain (and 11 for the module descriptor), which a runner does not have; the JDK that runs Gradle
# compiles both.
sed -i.bak -e 's/^java.mainToolchainVersion=.*/java.mainToolchainVersion=21/' -e 's/^java.modularToolchainVersion=.*/java.modularToolchainVersion=21/' gradle.properties
rm gradle.properties.bak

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

# Apply Kettle to the module, and resolve Kettle's runtime artifacts from the local repository only.
p = "core/build.gradle.kts"
s = open(p).read()
s = s.replace(
    '    kotlin("multiplatform")\n',
    '    kotlin("multiplatform")\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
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
