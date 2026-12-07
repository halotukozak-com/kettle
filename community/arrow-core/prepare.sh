#!/usr/bin/env bash
# Edits Arrow's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" "${KETTLE_MAVEN_MIRROR_URL:-}" <<'PY'
import re, sys
repo, mirror = sys.argv[1], sys.argv[2]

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

# Maven Central answers 429 to CI runners, and Arrow's buildSrc and plugin portal lookups go straight to it. The mirror
# is tried first when CI names one.
if mirror:
    # Google Maven first: the Android Gradle plugin lives only there, and a 429 from the portal fails the lookup instead
    # of falling through. The JetBrains mirror serves the plugin portal beside Maven Central; plugin marker artifacts live there.
    portal = mirror.replace("/maven-central", "/plugins.gradle.org/m2")
    mirror_repos = 'google()\n  maven("%s")\n' % mirror + ('  maven("%s")\n' % portal if portal != mirror else '')
    p = "buildSrc/build.gradle.kts"
    s = open(p).read()
    s = s.replace('repositories {\n', 'repositories {\n  ' + mirror_repos, 1)
    open(p, "w").write(s)
    p = "settings.gradle.kts"
    s = open(p).read()
    s = s.replace('pluginManagement {\n  repositories { maven("%s") }\n' % repo,
                  'pluginManagement {\n  repositories { maven("%s") }\n  repositories { %s }\n' % (repo, mirror_repos), 1)
    s = s.replace('dependencyResolutionManagement {\n  repositories {\n', 'dependencyResolutionManagement {\n  repositories {\n    ' + mirror_repos, 1)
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
