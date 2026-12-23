#!/usr/bin/env bash
# Edits kotlinx.coroutines' build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import re, sys
repo = sys.argv[1]

# Only the core and test modules (and what they build on) are needed. The other modules pull in plugins and SDKs of their own
# (JavaFX, Android, JMH) that are not part of the library.
p = "settings.gradle.kts"
s = open(p).read()
s = re.sub(r'^include\("benchmarks"\)\n', '', s, flags=re.M)
s = re.sub(r'^module\("(integration|reactive|ui)/[^\n]*\n', '', s, flags=re.M)
s = re.sub(r'^if \(JavaVersion.*?^}\n', '', s, flags=re.M | re.S)
open(p, "w").write(s)

# The core module's JVM tests depend on the Android test project, which is one of the modules left out; the tests are not built.
p = "kotlinx-coroutines-core/build.gradle.kts"
s = open(p).read()
s = s.replace('                implementation(project(":android-unit-tests"))\n', '', 1)
open(p, "w").write(s)

# The build applies its Kotlin plugin to the modules from the root script, so Kettle's Gradle plugin goes on the same
# classpath, from the local repository only.
p = "build.gradle.kts"
s = open(p).read()
s = s.replace(
    '    repositories {\n        mavenCentral()\n',
    '    repositories {\n        exclusiveContent {\n            forRepository { maven("%s") }\n            filter { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n        mavenCentral()\n' % repo,
    1,
)
s = s.replace(
    '        classpath("org.jetbrains.kotlinx:atomicfu-gradle-plugin:${version("atomicfu")}")\n',
    '        classpath("org.jetbrains.kotlinx:atomicfu-gradle-plugin:${version("atomicfu")}")\n        classpath("com.halotukozak:kettle-gradle-plugin:0.1.0-SNAPSHOT")\n',
    1,
)
# Kettle's runtime artifacts resolve from the local repository only.
s = s.replace(
    '    repositories {\n        /*\n         * google should be first',
    '    repositories {\n        exclusiveContent {\n            forRepository { maven("%s") }\n            filter { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n        /*\n         * google should be first' % repo,
    1,
)
# Apply Kettle to the test module, after the build has applied the Kotlin plugin to it.
s += '''
project(":kotlinx-coroutines-test") {
    apply(plugin = "com.halotukozak.kettle")
}
'''
open(p, "w").write(s)

# The core module the test module exposes in its API applies the Kotlin plugin itself; Kettle follows it there.
p = "kotlinx-coroutines-core/build.gradle.kts"
s = open(p).read()
s = s.replace('    kotlin("multiplatform")\n', '    kotlin("multiplatform")\n    id("com.halotukozak.kettle")\n', 1)
open(p, "w").write(s)
PY
