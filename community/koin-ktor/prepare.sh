#!/usr/bin/env bash
# Edits Koin's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

# The Gradle build lives in the projects/ directory and the runner builds from the checkout's root, so the build moves there.
cp -R projects/. .

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there, and so do Kettle's runtime
# artifacts. The build declares both kinds of repository in its settings file.
p = "settings.gradle.kts"
s = open(p).read()
s = s.replace(
    "pluginManagement {\n    repositories {\n",
    'pluginManagement {\n    repositories {\n        maven("%s") {\n            content { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n' % repo,
    1,
)
s = s.replace(
    "dependencyResolutionManagement {\n    repositories {\n",
    'dependencyResolutionManagement {\n    repositories {\n        exclusiveContent {\n            forRepository { maven("%s") }\n            filter { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n' % repo,
    1,
)
open(p, "w").write(s)

# Apply Kettle to the two modules the Scala consumer links against.
for p in ("core/koin-core/build.gradle.kts", "ktor/koin-ktor/build.gradle.kts"):
    s = open(p).read()
    s = s.replace(
        "    alias(libs.plugins.kotlinMultiplatform)\n",
        '    alias(libs.plugins.kotlinMultiplatform)\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
        1,
    )
    open(p, "w").write(s)
PY
