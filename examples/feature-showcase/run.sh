#!/usr/bin/env bash
# Builds and runs the feature-showcase example end-to-end:
#   1. publishes Kettle's own modules to a build-local Maven repo (kettle-test-repo)
#   2. builds AND PUBLISHES kotlin-lib (real kotlinc + the real Kettle compiler plugin -> a jar with
#      .class + .tasty) to the local Ivy2 repo (~/.ivy2/local), the same layout `sbt publishLocal` uses
#   3. compiles and runs scala-consumer/Main.scala with a real scalac (via scala-cli) -- ALL of its
#      dependencies (Scala version, kotlin-stdlib, and kotlin-lib itself) are `//> using` directives in
#      Main.scala itself, not flags here; Coursier finds kotlin-lib in ~/.ivy2/local automatically, no
#      `--jar`/`--repository` flag needed.
#
# SHOWCASE_MAIN, when set, replaces the Scala file that is run (site/scripts/record-showcase-output.mjs uses it).
#
# Requires: a JDK (21 recommended), and scala-cli on PATH (https://scala-cli.virtuslab.org/install).
# No local Scala/Kotlin toolchain installation is otherwise needed -- kotlin-lib carries its own Gradle
# wrapper, and scala-cli resolves the Scala 3 compiler and kotlin-stdlib itself.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

REPO_ROOT="../.."

echo "== 1/3: publishing Kettle to the build-local test repo =="
( cd "$REPO_ROOT" && ./gradlew \
    :kettle-model:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-util:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-mapper:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-tasty-emitter:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-compiler-plugin:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-gradle-plugin:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-consumer:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-metadata-frontend:publishAllPublicationsToKettleTestRepoRepository \
    :kettle-consumer-support:publishAllPublicationsToKettleTestRepoRepository )

echo "== 2/3: building and publishing kotlin-lib to ~/.ivy2/local (real kotlinc + the real Kettle plugin) =="
( cd kotlin-lib && ./gradlew publishIvyPublicationToIvyLocalRepository )

echo "== 3/3: compiling and running the Scala 3 consumer (dependencies declared as //> using directives) =="
if ! command -v scala-cli >/dev/null 2>&1; then
  echo "scala-cli not found on PATH -- install it from https://scala-cli.virtuslab.org/install" >&2
  exit 1
fi
scala-cli run "${SHOWCASE_MAIN:-scala-consumer/Main.scala}"
