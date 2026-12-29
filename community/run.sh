#!/usr/bin/env bash
# Builds one library from source with Kettle's Gradle plugin applied, and checks the result.
#
#   community/run.sh <library> [workdir]
#
# A library passes when the build succeeds, Kettle prints nothing but its "attributed" summary line (every message
# Kettle prints about a declaration it could not derive starts with "Kettle:" or, as a compiler warning, "w: Kettle:"), and the Scala consumer in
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
# The Gradle task that builds the jar: a Kotlin Multiplatform module has jvmJar, a plain Kotlin/JVM module has jar.
jarTask="$(prop jarTask)"; jarTask="${jarTask:-jvmJar}"

[ -d "$repo" ] || { echo "Kettle is not published to $repo" >&2; exit 2; }

kotlin="$(prop kotlinVersion)"
scala="$(sed -n 's/^kettleScalaLatestVersion=//p' "$root/gradle.properties")"

rm -rf "$work"
mkdir -p "$work"
# The newest release is the newest tag the library's pattern matches, so a new release is built as soon as it exists.
release="$(git ls-remote --tags --refs --sort=-v:refname "$(prop repository)" \
  | sed 's#.*refs/tags/##' | grep -E "$(prop releaseTagPattern)" | head -1)"
[ -n "$release" ] || { echo "== $library: no release tag matches $(prop releaseTagPattern)" >&2; exit 1; }
echo "== $library: building release $release"
git clone --quiet --depth 1 --branch "$release" "$(prop repository)" "$work/src"
"$dir/prepare.sh" "$work/src" "$(printf 'file://%s' "$repo")"

(
  cd "$work/src"
  # A build that cannot run on the newest JDK names the one it needs (gradleJdk=21); a runner exposes it as JAVA_HOME_21_X64.
  jdkHome="JAVA_HOME_$(prop gradleJdk)_X64"
  [ -z "$(prop gradleJdk)" ] || [ -z "${!jdkHome:-}" ] || export JAVA_HOME="${!jdkHome}"
  ./gradlew -I "$root/community/community.init.gradle" --no-scan --no-build-cache --no-configuration-cache --console=plain \
    "$(prop project):$jarTask"
) 2>&1 | tee "$work/build.log"

# Kotlin prints a compiler warning with a "w: " prefix, so a Kettle warning is counted the same as a plain message.
all_diagnostics="$(sed 's/^w: Kettle:/Kettle:/' "$work/build.log" | grep '^Kettle:' | grep -v '^Kettle: attributed' || true)"
diagnostics="$all_diagnostics"
stale=""
# A diagnostic that is known goes in <library>/known-diagnostics.txt as `<text of the message>|#<issue>`.
# An entry that Kettle no longer reports is stale and fails the library, so it is deleted in the PR that fixes it.
if [ -f "$dir/known-diagnostics.txt" ]; then
  while IFS= read -r known_line; do
    printf '%s\n' "$all_diagnostics" | grep -qxF "Kettle: ${known_line%|#*}" || stale="$stale$known_line"$'\n'
    diagnostics="$(printf '%s\n' "$diagnostics" | grep -vxF "Kettle: ${known_line%|#*}" || true)"
  done < "$dir/known-diagnostics.txt"
fi
if [ -n "$diagnostics" ]; then
  echo "== $library: Kettle reported declarations it could not derive:" >&2
  echo "$diagnostics" >&2
  exit 1
fi
if [ -n "$stale" ]; then
  echo "== $library: community/$library/known-diagnostics.txt lists diagnostics that Kettle no longer reports; delete these entries:" >&2
  printf '%s' "$stale" >&2
  exit 1
fi
grep -q '^Kettle: attributed' "$work/build.log" || { echo "== $library: Kettle never ran" >&2; exit 1; }

jars=()
for pattern in $(prop consumerJars); do
  for jar in "$work/src"/$pattern; do jars+=(--jar "$jar"); done
done
# Maven coordinates of the library's own dependencies that the consumer needs besides the stdlib.
deps=()
for coordinate in $(prop consumerDependencies); do deps+=(--dep "$coordinate"); done
# Derived suspend functions mention types of Kettle's runtime, which a consumer then needs besides the library's jars.
runtime=()
if [ "$(prop consumerKettleRuntime)" = true ]; then
  (cd "$root" && ./gradlew --no-daemon --console=plain :kettle-runtime:jar)
  for jar in "$root"/kettle-runtime/build/libs/kettle-runtime-*.jar; do runtime+=(--jar "$jar"); done
fi
# Every member the derived TASTy declares must have a class file member, whether or not Use.scala calls it. A gap that is
# known goes in <library>/known-missing-members.txt as `<member>|#<issue>`.
classpath="$(scala-cli compile "$dir/Use.scala" --server=false -S "$scala" "${jars[@]}" ${runtime[@]+"${runtime[@]}"} \
  --dep "org.jetbrains.kotlin:kotlin-stdlib:$kotlin" ${deps[@]+"${deps[@]}"} --print-classpath)"
known="-"
[ -f "$dir/known-missing-members.txt" ] && known="$dir/known-missing-members.txt"
for jar in "${jars[@]}"; do
  [ "$jar" = --jar ] && continue
  (cd "$root" && ./gradlew --no-daemon --console=plain :kettle-testkit:checkTastyMembers \
    -Pjar="$jar" -PknownGaps="$known" -Pclasspath="$classpath")
done
scala-cli run "$dir/Use.scala" --server=false -S "$scala" "${jars[@]}" ${runtime[@]+"${runtime[@]}"} \
  --dep "org.jetbrains.kotlin:kotlin-stdlib:$kotlin" ${deps[@]+"${deps[@]}"} -O -Werror
echo "== $library: ok"
