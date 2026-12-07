#!/usr/bin/env bash
# Edits kotlinx-io's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"     # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import re, sys
repo = sys.argv[1]

# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there.
p = "settings.gradle.kts"
s = open(p).read()
s = s.replace('    repositories {\n', '    repositories {\n        maven("%s")\n' % repo, 1)
open(p, "w").write(s)

# Apply Kettle to the modules the consumer links against, and resolve its artifacts from the local repository.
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
