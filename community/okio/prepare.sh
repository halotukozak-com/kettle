#!/usr/bin/env bash
# Edits Okio's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# The toolchain resolver plugin downloads JDKs; the runner's JDKs are used as they are.
p = "settings.gradle.kts"
s = open(p).read()
s = s.replace('  id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"\n', '')

# The build-support build declares no plugin repository, so it would resolve its Kotlin DSL plugin from nothing but a Maven
# Central mirror.
p = "build-support/settings.gradle.kts"
t = open(p).read()
t = "pluginManagement {\n    repositories {\n        gradlePluginPortal()\n        mavenCentral()\n    }\n}\n\n" + t
open(p, "w").write(t)

# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there. The settings file has no
# pluginManagement block, and it must be the first statement.
s = (
    'pluginManagement {\n    repositories {\n        gradlePluginPortal()\n        mavenCentral()\n        maven("%s") {\n'
    '            content { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n    }\n}\n\n' % repo
) + s
open("settings.gradle.kts", "w").write(s)

# Apply Kettle to the module the Scala consumer links against, and resolve Kettle's runtime artifacts from the local
# repository only.
p = "okio/build.gradle.kts"
s = open(p).read()
s = s.replace(
    '  kotlin("multiplatform")\n',
    '  kotlin("multiplatform")\n  id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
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
