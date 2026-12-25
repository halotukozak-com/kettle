#!/usr/bin/env bash
# Edits Ktorm's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# The Gradle Enterprise plugin publishes Build Scans to a third party; nothing is published from the runner. Kettle's Gradle
# plugin and compiler plugin come from the local repository, and only from there. The settings file has no pluginManagement
# block, and it must be the first statement.
p = "settings.gradle.kts"
s = open(p).read()
s = s.replace('plugins {\n    id("com.gradle.enterprise") version "3.14.1"\n}\n\n', '')
i = s.index("gradleEnterprise {")
s = s[:i]
s = (
    'pluginManagement {\n    repositories {\n        gradlePluginPortal()\n        mavenCentral()\n        maven("%s") {\n'
    '            content { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n    }\n}\n\n' % repo
) + s
open(p, "w").write(s)

# Apply Kettle to the module, and resolve Kettle's runtime artifacts from the local repository only.
p = "ktorm-core/ktorm-core.gradle.kts"
s = open(p).read()
s = s.replace(
    '    id("ktorm.base")\n',
    '    id("ktorm.base")\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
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
