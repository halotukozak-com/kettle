#!/usr/bin/env bash
# Edits sure's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there. The settings file has no
# pluginManagement block, so one is added; it has to be the first statement.
p = "settings.gradle.kts"
s = open(p).read()
s = 'pluginManagement {\n  repositories {\n    maven("%s")\n    gradlePluginPortal()\n    mavenCentral()\n  }\n}\n\n' % repo + s
# Kettle's runtime artifacts resolve from the local repository only. The build declares its repositories in the settings file,
# so adding a repository to the module instead would replace mavenCentral() for the whole build.
s = s.replace(
    '        mavenCentral()\n',
    '        exclusiveContent {\n            forRepository { maven("%s") }\n            filter { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n        mavenCentral()\n' % repo,
    1,
)
open(p, "w").write(s)

# Apply Kettle to the library module, which is the one the Scala consumer links against.
p = "sure/build.gradle.kts"
s = open(p).read()
s = s.replace(
    '    alias(libs.plugins.dokka)\n',
    '    alias(libs.plugins.dokka)\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
    1,
)
open(p, "w").write(s)
PY
