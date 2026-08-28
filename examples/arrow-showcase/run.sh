#!/usr/bin/env bash
# Builds and runs the arrow-showcase example end-to-end:
#   1. publishes Kettle's own modules to a build-local Maven repo (kettle-test-repo)
#   2. builds kotlin-lib (real kotlinc + the real Kettle compiler plugin -> a jar with .class + .tasty)
#   3. compiles and runs scala-consumer/Main.scala against that jar with a real scalac (via scala-cli)
#
# Requires: a JDK (21 recommended), and scala-cli on PATH (https://scala-cli.virtuslab.org/install).
# No local Scala/Kotlin toolchain installation is otherwise needed -- kotlin-lib carries its own Gradle
# wrapper, and scala-cli resolves the Scala 3 compiler and kotlin-stdlib itself.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

REPO_ROOT="../.."
KOTLIN_VERSION="2.4.0"

echo "== 1/3: publishing Kettle to the build-local test repo =="
( cd "$REPO_ROOT" && ./gradlew \
    :kettle-model:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-mapper:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-tasty-emitter:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-compiler-plugin:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-gradle-plugin:publishAllPublicationsToKettleTestRepoRepository )

echo "== 2/3: building kotlin-lib (real kotlinc + the real Kettle plugin) =="
( cd kotlin-lib && ./gradlew assemble )

JAR="kotlin-lib/build/libs/arrow-showcase-kotlin-lib.jar"
if [[ ! -f "$JAR" ]]; then
  echo "expected jar not found: $JAR" >&2
  exit 1
fi

echo "== 3/3: compiling and running the Scala 3 consumer against that jar =="
if ! command -v scala-cli >/dev/null 2>&1; then
  echo "scala-cli not found on PATH -- install it from https://scala-cli.virtuslab.org/install" >&2
  exit 1
fi
scala-cli run scala-consumer/Main.scala \
  --jar "$JAR" \
  --dep "org.jetbrains.kotlin:kotlin-stdlib:${KOTLIN_VERSION}" \
  --scala 3.3.8
