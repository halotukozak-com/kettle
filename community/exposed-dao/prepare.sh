#!/usr/bin/env bash
# Prepares Exposed's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

# Kettle's Gradle plugin applies to the three modules that are derived, and resolves from the local repository only.
python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

p = "settings.gradle.kts"
s = open(p).read()
s = s.replace("pluginManagement {\n    repositories {\n", 'pluginManagement {\n    repositories {\n        maven("%s")\n' % repo, 1)
open(p, "w").write(s)

for module in ("exposed-core", "exposed-jdbc", "exposed-dao"):
    p = module + "/build.gradle.kts"
    s = open(p).read()
    s = s.replace('    kotlin("jvm")\n', '    kotlin("jvm")\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n', 1)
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
