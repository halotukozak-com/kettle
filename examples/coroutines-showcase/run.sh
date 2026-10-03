#!/usr/bin/env bash
# Builds and runs coroutines-showcase end-to-end:
#   1. publishes Kettle's own modules (including kettle-runtime) to a build-local Maven repo
#      (build/kettle-test-repo) -- the same mechanism ../consumer-showcase/run.sh's own step 1 uses.
#   2. publishes kettle-sbt-plugin itself (a real `sbt publish`) into the SAME repo.
#   3. `sbt run` -- resolves the real, published kotlinx-coroutines-core-jvm from Maven Central,
#      substitutes a Kettle-derived jar for it via the one plugin line, compiles Main.scala with a real
#      scalac against kettle-runtime's own suspend[T,R]/Future.fromSuspend, and executes it on a real
#      forked JVM.
#
# Requires: a JDK (21 recommended) and `sbt` on PATH. No Kotlin toolchain is invoked anywhere here --
# kotlinx-coroutines-core is an ordinary, already-published jar, exactly like ../consumer-showcase's
# Arrow/http4k/etc.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

REPO_ROOT="../.."

echo "== 1/3: publishing Kettle to the build-local test repo =="
( cd "$REPO_ROOT" && ./gradlew publishAllPublicationsToKettleTestRepoRepository )

echo "== 2/3: publishing kettle-sbt-plugin itself (real sbt publish) =="
( cd "$REPO_ROOT/kettle-sbt-plugin" && sbt publish )

echo "== 3/3: resolving real kotlinx-coroutines-core, substituting, compiling, running =="
if [ -n "${SCALA_VERSION:-}" ]; then
  echo "   (Scala matrix leg: $SCALA_VERSION)"
  sbt "++$SCALA_VERSION" run
else
  sbt run
fi
