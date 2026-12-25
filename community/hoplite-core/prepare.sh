#!/usr/bin/env bash
# Edits Hoplite's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# The toolchain resolver plugin downloads JDKs; the runner's JDKs are used as they are. Kettle's Gradle plugin and compiler
# plugin come from the local repository, and only from there.
p = "settings.gradle.kts"
s = open(p).read()
s = s.replace('   id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"\n', '')
s = s.replace(
    "pluginManagement {\n   repositories {\n",
    'pluginManagement {\n   repositories {\n      maven("%s") {\n         content { includeGroupByRegex("com\\\\.halotukozak.*") }\n      }\n' % repo,
    1,
)
open(p, "w").write(s)

# The build asks for a Java 11 toolchain; the runners offer 8, 21 and 25 and a laptop may offer none of them. The classes stay
# written for Java 8.
p = "buildSrc/src/main/kotlin/kotlin-conventions.gradle.kts"
s = open(p).read()
s = s.replace("jvmToolchain(11)", "jvmToolchain(21)")
open(p, "w").write(s)
open("gradle.properties", "a").write("\nkotlin.jvm.target.validation.mode=warning\n")

# Hoplite's settings forbid repositories in a project, so the local repository is declared there, for the dependencies Kettle's
# runtime artifacts are.
s = open("settings.gradle.kts").read()
s = s.replace(
    "      mavenCentral()\n      mavenLocal()\n   }\n",
    '      exclusiveContent {\n         forRepository { maven("%s") }\n         filter { includeGroupByRegex("com\\\\.halotukozak.*") }\n      }\n      mavenCentral()\n      mavenLocal()\n   }\n' % repo,
    1,
)
open("settings.gradle.kts", "w").write(s)

# Apply Kettle to the module.
p = "hoplite-core/build.gradle.kts"
s = open(p).read()
s = s.replace(
    '   id("kotlin-conventions")\n',
    '   id("kotlin-conventions")\n   id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
    1,
)
open(p, "w").write(s)
PY
