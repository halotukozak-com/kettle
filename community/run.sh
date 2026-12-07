#!/usr/bin/env bash
# Builds one library from source with Kettle's Gradle plugin applied, and checks the result.
#
#   community/run.sh <library> [workdir]
#
# A library passes when the build succeeds, Kettle prints nothing but its "attributed" summary line (every message
# Kettle prints about a declaration it could not derive starts with "Kettle:"), and the Scala consumer in
# <library>/Use.scala compiles with -Werror and runs.
#
# Needs Kettle published to build/kettle-test-repo first (see the community workflow) and scala-cli on the PATH.
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
library="${1:?usage: community/run.sh <library> [workdir]}"
dir="$root/community/$library"
work="${2:-$root/build/community}/$library"
repo="$root/build/kettle-test-repo"

# scala-cli resolves the Scala compiler and the consumer's dependencies itself, and Maven Central answers 429 to CI runners;
# it goes through the mirror CI names, like the Gradle build does.
if [ -n "${KETTLE_MAVEN_MIRROR_URL:-}" ] && [ "${KETTLE_MAVEN_MIRROR_URL}" != off ] && [ -z "${COURSIER_REPOSITORIES:-}" ]; then
  export COURSIER_REPOSITORIES="ivy2Local|${KETTLE_MAVEN_MIRROR_URL}"
fi

prop() { sed -n "s/^$1=//p" "$dir/library.properties"; }

[ -d "$repo" ] || { echo "Kettle is not published to $repo" >&2; exit 2; }

kotlin="$(sed -n 's/^kettleKotlinVersion=//p' "$root/gradle.properties")"
scala="$(sed -n 's/^kettleScalaLatestVersion=//p' "$root/gradle.properties")"

rm -rf "$work"
mkdir -p "$work"
git clone --quiet --filter=blob:none "$(prop repository)" "$work/src"
git -C "$work/src" checkout --quiet "$(prop commit)"
"$dir/prepare.sh" "$work/src" "$(printf 'file://%s' "$repo")"

(
  cd "$work/src"
  ./gradlew --no-scan --no-build-cache --no-configuration-cache --console=plain \
    "-P$(prop kotlinVersionProperty)=$kotlin" "$(prop project):jvmJar"
) 2>&1 | tee "$work/build.log"

diagnostics="$(grep '^Kettle:' "$work/build.log" | grep -v '^Kettle: attributed' || true)"
if [ -n "$diagnostics" ]; then
  echo "== $library: Kettle reported declarations it could not derive:" >&2
  echo "$diagnostics" >&2
  exit 1
fi
grep -q '^Kettle: attributed' "$work/build.log" || { echo "== $library: Kettle never ran" >&2; exit 1; }

jars=()
for pattern in $(prop consumerJars); do
  for jar in "$work/src"/$pattern; do jars+=(--jar "$jar"); done
done
scala-cli run "$dir/Use.scala" --server=false -S "$scala" "${jars[@]}" \
  --dep "org.jetbrains.kotlin:kotlin-stdlib:$kotlin" -O -Werror
echo "== $library: ok"
