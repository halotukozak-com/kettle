#!/usr/bin/env bash
# Edits Arrow's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import re, sys
repo = sys.argv[1]

# Arrow publishes a Build Scan from every build and accepts the terms of use for the runner. Nothing from this build
# should leave the machine.
p = "settings.gradle.kts"
s = open(p).read()
s = s.replace('  id("com.gradle.develocity") version "4.4.2"\n', '')
s = re.sub(r'\ndevelocity \{.*?\n\}\n', '\n', s, flags=re.S)
# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there.
s = s.replace('pluginManagement {\n', 'pluginManagement {\n  repositories { maven("%s") }\n' % repo, 1)
open(p, "w").write(s)

# Kotlin 2.5 removed this Kotlin/Native target. Only the JVM target is compiled.
p = "buildSrc/src/main/kotlin/arrow.kotlin.gradle.kts"
s = open(p).read()
s = "\n".join(l for l in s.split("\n") if "watchosArm32()" not in l)
open(p, "w").write(s)

# Apply Kettle to the module, and resolve its artifacts from the local repository only.
p = "arrow-libs/core/arrow-core/build.gradle.kts"
s = open(p).read()
s = s.replace(
    '  alias(libs.plugins.kotlin.jsPlainObjects)\n',
    '  alias(libs.plugins.kotlin.jsPlainObjects)\n  id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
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
