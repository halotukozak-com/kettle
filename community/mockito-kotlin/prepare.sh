#!/usr/bin/env bash
# Edits mockito-kotlin's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# The toolchain resolver plugin downloads JDKs; the runner's JDKs are used as they are. Kettle's Gradle plugin and compiler
# plugin come from the local repository, and only from there.
p = "settings.gradle"
s = open(p).read()
s = s.replace("    id 'org.gradle.toolchains.foojay-resolver-convention' version '1.0.0'\n", "")
s = s.replace(
    "pluginManagement {\n",
    'pluginManagement {\n    repositories {\n        gradlePluginPortal()\n        mavenCentral()\n        maven { url "%s"\n'
    '            content { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n    }\n' % repo,
    1,
)
open(p, "w").write(s)

# The build asks for a Java 11 toolchain; the runners offer 8, 21 and 25 and a laptop may offer none of them.
p = "mockito-kotlin/build.gradle"
s = open(p).read()
s = s.replace("jvmToolchain(11)", "jvmToolchain(21)")

# Apply Kettle to the module, and resolve Kettle's runtime artifacts from the local repository only.
s = s.replace(
    '    id "org.jetbrains.kotlin.jvm"\n',
    '    id "org.jetbrains.kotlin.jvm"\n    id "com.halotukozak.kettle" version "0.1.0-SNAPSHOT"\n',
    1,
)
s += '''
repositories {
    exclusiveContent {
        forRepository { maven { url "%s" } }
        filter { includeGroupByRegex("com\\\\.halotukozak.*") }
    }
}
''' % repo
open(p, "w").write(s)
PY
