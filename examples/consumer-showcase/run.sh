#!/usr/bin/env bash
# Builds and runs consumer-showcase end-to-end:
#   1. publishes Kettle's own modules to a build-local Maven repo (build/kettle-test-repo) -- the same
#      mechanism kettle-gradle-plugin's own tests use, and arrow-showcase/run.sh's own step 1.
#   2. publishes kettle-sbt-plugin itself (a real `sbt publish`) into the SAME repo, so this project's
#      project/plugins.sbt can resolve `addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % ...)`.
#   3. `sbt run` -- resolves the four real published Kotlin/Java-interop libraries from Maven Central,
#      substitutes Kettle-derived jars on BOTH classpaths via the one plugin line, compiles Main.scala
#      with a real scalac, and executes it on a real forked JVM.
#
# Requires: a JDK (21 recommended) and `sbt` on PATH. No Kotlin toolchain is invoked anywhere -- unlike
# arrow-showcase/feature-showcase, this example has NO kotlin-lib module: every Kotlin dependency here is
# an ordinary, already-published jar Kettle has never seen before.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

REPO_ROOT="../.."

echo "== 1/3: publishing Kettle to the build-local test repo =="
( cd "$REPO_ROOT" && ./gradlew publishAllPublicationsToKettleTestRepoRepository )

echo "== 2/3: publishing kettle-sbt-plugin itself (real sbt publish) =="
( cd "$REPO_ROOT/kettle-sbt-plugin" && sbt publish )

echo "== 3/3: resolving real Arrow / kotlinx-datetime / http4k / OkHttp, substituting, compiling, running =="
sbt run
