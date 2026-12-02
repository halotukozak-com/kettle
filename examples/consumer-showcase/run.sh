#!/usr/bin/env bash
# Builds and runs consumer-showcase end-to-end:
#   1. publishes Kettle's own modules to a build-local Maven repo (build/kettle-test-repo) -- the same
#      mechanism kettle-gradle-plugin's own tests use, and arrow-showcase/run.sh's own step 1.
#   2. publishes kettle-sbt-plugin itself (a real `sbt publish`) into the SAME repo, so this project's
#      project/plugins.sbt can resolve `addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % ...)`.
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

echo "== 2/3: publishing kettle-sbt-plugin itself for both sbt lines (real sbt publish) =="
( cd "$REPO_ROOT/kettle-sbt-plugin" && sbt publish )
# sbt 2 publishes the _sbt2_3 artifacts next to the sbt 1 ones. Its server socket path must stay short.
SBT2_VERSION="2.0.4"
export SBT_GLOBAL_SERVER_DIR="${SBT_GLOBAL_SERVER_DIR:-$(mktemp -d /tmp/kettle-sbt2-XXXXXX)}"
( cd "$REPO_ROOT/kettle-sbt-plugin" && sbt "-Dsbt.version=$SBT2_VERSION" publish )

# SBT_VERSION=2.0.4 ./run.sh runs the showcase under sbt 2; unset keeps the sbt version pinned in
# project/build.properties. sbt 2 gets --server, since its default thin client does not show a forked run's output.
SBT_ARGS=()
if [ -n "${SBT_VERSION:-}" ]; then
  SBT_ARGS+=("-Dsbt.version=$SBT_VERSION")
  case "$SBT_VERSION" in 2.*) SBT_ARGS=(--server ${SBT_ARGS[@]+"${SBT_ARGS[@]}"}) ;; esac
  echo "   (sbt $SBT_VERSION)"
fi

echo "== 3/3: resolving real Arrow / kotlinx-datetime / http4k / OkHttp, substituting, compiling, running =="
# Optional matrix leg: SCALA_VERSION=3.9.0 ./run.sh switches the Scala version for this invocation only,
# via sbt's own `++`, leaving build.sbt byte-unchanged. Kettle's sbt classpath override already keys its
# derived-jar cache on the Scala version, so each leg derives its own jars. Unset -> build.sbt's pinned LTS
# leg (3.3.8).
if [ -n "${SCALA_VERSION:-}" ]; then
  echo "   (Scala matrix leg: $SCALA_VERSION)"
  sbt ${SBT_ARGS[@]+"${SBT_ARGS[@]}"} "++$SCALA_VERSION" run
else
  sbt ${SBT_ARGS[@]+"${SBT_ARGS[@]}"} run
fi
