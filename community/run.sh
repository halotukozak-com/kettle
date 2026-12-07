#!/usr/bin/env bash
# Builds one library from source with Kettle's Gradle plugin applied, and checks the result.
#
#   community/run.sh <library> [workdir]
#
# A library passes when the build succeeds, Kettle prints nothing but its "attributed" summary line (every message
# Kettle prints about a declaration it could not derive starts with "Kettle:"), and the Scala consumer in
# <library>/Use.scala compiles with -Werror and runs.
#
# The library is built at its newest release, not at a pinned commit.
#
# Needs Kettle published to build/kettle-test-repo first (see the community workflow) and scala-cli on the PATH.
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
library="${1:?usage: community/run.sh <library> [workdir]}"
dir="$root/community/$library"
work="${2:-$root/build/community}/$library"
repo="$root/build/kettle-test-repo"

prop() { sed -n "s/^$1=//p" "$dir/library.properties"; }

[ -d "$repo" ] || { echo "Kettle is not published to $repo" >&2; exit 2; }

kotlin="$(sed -n 's/^kettleKotlinVersion=//p' "$root/gradle.properties")"
scala="$(sed -n 's/^kettleScalaLatestVersion=//p' "$root/gradle.properties")"

rm -rf "$work"
mkdir -p "$work"
# The newest release is the newest tag the library's pattern matches, so a new release is built as soon as it exists.
release="$(git ls-remote --tags --refs --sort=-v:refname "$(prop repository)" \
  | sed 's#.*refs/tags/##' | grep -E "$(prop releaseTagPattern)" | head -1)"
[ -n "$release" ] || { echo "== $library: no release tag matches $(prop releaseTagPattern)" >&2; exit 1; }
echo "== $library: building release $release"
git clone --quiet --depth 1 --branch "$release" "$(prop repository)" "$work/src"
"$dir/prepare.sh" "$work/src" "$(printf 'file://%s' "$repo")" "$kotlin"

(
  cd "$work/src"
  versionProperty="$(prop kotlinVersionProperty)"
  ./gradlew --no-scan --no-build-cache --no-configuration-cache --console=plain \
    ${versionProperty:+"-P$versionProperty=$kotlin"} $(prop gradleArgs) "$(prop project):jvmJar"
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
