#!/usr/bin/env bash
# Prepares Exposed's build in the checkout, which is a throwaway clone. Each edit says why it is needed.
set -euo pipefail
cd "$1"
repo="$2"   # the build-local Maven repository Kettle was published into

# Kettle's Gradle plugin applies to the three modules that are derived, and resolves from the local repository only.
python3 - "$repo" <<'PY'
import re, sys
repo = sys.argv[1]
modules = ("exposed-core", "exposed-jdbc", "exposed-dao")

# Only the three modules are built. The others (the Gradle and Maven plugins, Spring, the R2DBC and test modules) pull in
# plugins and SDKs of their own that are not part of the library, so they leave the build.
p = "settings.gradle.kts"
s = open(p).read()
s = re.sub(r'^include\("(?!(?:%s)")[^"]*"\)\n' % "|".join(modules), "", s, flags=re.M)
s = s.replace("pluginManagement {\n    repositories {\n", 'pluginManagement {\n    repositories {\n        maven("%s")\n' % repo, 1)
open(p, "w").write(s)

p = "build.gradle.kts"
s = open(p).read()
kept = "|".join(modules)
s = re.sub(r'^    kover\(project\(":(?!(?:%s)")[^"]*"\)\)\n' % kept, "", s, flags=re.M)
# The type-safe accessor of a module is its name in camel case: exposed-core is projects.exposed.exposedCore.
accessors = "|".join(re.sub(r"-(\w)", lambda m: m.group(1).upper(), name) for name in modules)
s = re.sub(r'^    dokka\(projects\.exposed\.(?!(?:%s)\))\w+\)\n' % accessors, "", s, flags=re.M)
# The API validation names the modules it leaves out, and a module that is not in the build cannot be named.
s = re.sub(r'^    ignoredProjects\.addAll\(.*?^    \)\n', "", s, flags=re.M | re.S)
open(p, "w").write(s)

for module in modules:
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
