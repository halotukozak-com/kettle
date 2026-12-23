#!/usr/bin/env bash
# Edits kotlinx-io's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# The toolchain resolver plugin downloads JDKs; the runner's JDKs are used as they are.
for p in ("settings.gradle.kts", "build-logic/settings.gradle.kts"):
    s = open(p).read()
    s = s.replace('    id("org.gradle.toolchains.foojay-resolver-convention") version ("0.8.0")\n', '')
    open(p, "w").write(s)

# The build-logic build declares no plugin repository, so it would resolve its Kotlin DSL plugin from nothing but a Maven
# Central mirror.
p = "build-logic/settings.gradle.kts"
s = open(p).read()
s = "pluginManagement {\n    repositories {\n        gradlePluginPortal()\n        mavenCentral()\n    }\n}\n\n" + s
open(p, "w").write(s)

# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there.
p = "settings.gradle.kts"
s = open(p).read()
s = s.replace(
    "pluginManagement {\n",
    'pluginManagement {\n    repositories {\n        maven("%s") {\n            content { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n    }\n' % repo,
    1,
)
open(p, "w").write(s)

# Apply Kettle to the two modules the Scala consumer links against, and resolve Kettle's runtime artifacts from the local
# repository only.
for p in ("core/build.gradle.kts", "bytestring/build.gradle.kts"):
    s = open(p).read()
    s = s.replace(
        '    id("kotlinx-io-multiplatform")\n',
        '    id("kotlinx-io-multiplatform")\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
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
