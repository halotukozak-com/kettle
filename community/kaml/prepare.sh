#!/usr/bin/env bash
# Edits kaml's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there. The settings file has a
# pluginManagement block without repositories, which would leave the Gradle plugin portal as the default.
p = "settings.gradle.kts"
s = open(p).read()
s = s.replace(
    "pluginManagement {\n",
    'pluginManagement {\n    repositories {\n        gradlePluginPortal()\n        mavenCentral()\n        maven("%s") {\n'
    '            content { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n    }\n\n' % repo,
    1,
)
open(p, "w").write(s)

# Apply Kettle to the library, and resolve Kettle's runtime artifacts from the local repository only.
p = "build.gradle.kts"
s = open(p).read()
s = s.replace(
    '    kotlin("plugin.serialization")\n',
    '    kotlin("plugin.serialization")\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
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
