#!/usr/bin/env bash
# Edits kotlin-faker's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import sys
repo = sys.argv[1]

# The toolchain resolver plugin downloads JDKs; the runner's JDKs are used as they are.
p = "settings.gradle.kts"
s = open(p).read()
s = s.replace('    id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"\n', '')
# The semantic versioning plugin of the settings is on the Gradle plugin portal, which has to be searched next to the mirror.
s = s.replace(
    "import io.github.serpro69.semverkt.gradle.plugin.SemverPluginExtension\n",
    "import io.github.serpro69.semverkt.gradle.plugin.SemverPluginExtension\n\n"
    "pluginManagement {\n    repositories {\n        gradlePluginPortal()\n        mavenCentral()\n    }\n}\n",
    1,
)
open(p, "w").write(s)

# Kettle's Gradle plugin and compiler plugin come from the local repository, and only from there. The repositories are
# declared once, in a script that both the main build and buildSrc apply to their settings.
p = "buildSrc/repositories.settings.gradle.kts"
s = open(p).read()
s = s.replace(
    "    repositories {\n        mavenCentral()\n        gradlePluginPortal()\n    }\n",
    '    repositories {\n        exclusiveContent {\n            forRepository { maven("%s") }\n            filter { includeGroupByRegex("com\\\\.halotukozak.*") }\n        }\n        mavenCentral()\n        gradlePluginPortal()\n    }\n' % repo,
    1,
)
s = s.replace(
    "        repositories {\n            mavenCentral()\n            gradlePluginPortal()\n        }\n",
    '        repositories {\n            maven("%s") {\n                content { includeGroupByRegex("com\\\\.halotukozak.*") }\n            }\n            mavenCentral()\n            gradlePluginPortal()\n        }\n' % repo,
    1,
)
open(p, "w").write(s)

# Apply Kettle to the module.
p = "core/build.gradle.kts"
s = open(p).read()
s = s.replace(
    "    `faker-lib-conventions`\n",
    '    `faker-lib-conventions`\n    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
    1,
)
open(p, "w").write(s)
PY
