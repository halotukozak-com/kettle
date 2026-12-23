#!/usr/bin/env bash
# Edits Ktor's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

python3 - "$repo" <<'PY'
import pathlib, re, sys
repo = sys.argv[1]

# Kettle's Gradle plugin is built with a newer Kotlin than build-logic compiles its precompiled scripts with, so it cannot go on
# build-logic's classpath (a convention plugin would be the natural place). Each module applies its convention plugin in its own
# plugins block, which accepts the newer metadata, so Kettle is applied there, right after the convention plugin.
for path in pathlib.Path(".").rglob("build.gradle.kts"):
    text = path.read_text()
    patched = re.sub(
        r'^(\s*)(id\("ktorbuild\.project\.(?:library|server-plugin|client-plugin)"\))\n',
        r'\1\2\n\1id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"\n',
        text,
        flags=re.M,
    )
    if patched != text:
        path.write_text(patched)

# Kettle's artifacts resolve from the local repository only. The settings plugin sets the repositories of the main build and of
# build-logic alike, and its plugin repositories forbid an exclusive-content filter, so the repository only serves Kettle's group.
p = "build-settings-logic/src/main/kotlin/ktorsettings.dependency-resolution-management.settings.gradle.kts"
s = open(p).read()
s = s.replace(
    "    google {\n",
    '    maven("%s") {\n        content { includeGroupByRegex("com\\\\.halotukozak.*") }\n    }\n    google {\n' % repo,
    1,
)
# The EAP repository is declared as exclusive content, which Gradle refuses next to the repository the CI mirror adds to every
# project's buildscript. A release depends on no EAP version.
start = s.index('    exclusiveContent {\n        forRepository {\n            maven("https://redirector.kotlinlang.org')
end = s.index("    }\n}\n", start) + len("    }\n")
s = s[:start] + s[end:]
open(p, "w").write(s)
PY
