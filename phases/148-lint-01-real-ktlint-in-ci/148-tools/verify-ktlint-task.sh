#!/usr/bin/env bash
# Behavioural and cache verification of ktlintCheck / ktlintUnparseableList in a worktree.
#   verify-ktlint-task.sh <worktree-path>
# Optional env: GRADLE_EXTRA_ARGS (for example "-I .github/actions/maven-mirror/mirror.init.gradle").
set -u

WT=${1:?usage: verify-ktlint-task.sh <worktree-path>}
cd "$WT" || exit 2

UTIL_DIR=kettle-util/src/main/kotlin/dev/kettle/util
FIXTURE_DIR=kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/ZzKtlintProbe
UNPARSEABLE=config/ktlint/unparseable.txt
PROBE=$UTIL_DIR/KtlintProbe.kt
CLEAN=$UTIL_DIR/KtlintCleanProbe.kt
CLEAN_TWO=$UTIL_DIR/KtlintCleanTwoProbe.kt
COMPANION=$UTIL_DIR/KtlintCompanionProbe.kt
FIXTURE=$FIXTURE_DIR/Probe.kt
OUT=$(mktemp -d)
UNPARSEABLE_BACKUP=$OUT/unparseable.txt.orig
FAILED=0

cleanup() {
  rm -f "$PROBE" "$CLEAN" "$CLEAN_TWO" "$COMPANION" "$FIXTURE"
  rmdir "$FIXTURE_DIR" 2>/dev/null
  [ -f "$UNPARSEABLE_BACKUP" ] && cp "$UNPARSEABLE_BACKUP" "$UNPARSEABLE"
  rm -rf "$OUT"
}
trap cleanup EXIT

[ -f "$UNPARSEABLE" ] && cp "$UNPARSEABLE" "$UNPARSEABLE_BACKUP"

gradle() {
  # shellcheck disable=SC2086
  ./gradlew --console=plain ${GRADLE_EXTRA_ARGS:-} "$@"
}

report() {
  if [ "$2" = ok ]; then
    echo "PASS $1"
  else
    echo "FAIL $1${3:+ -- $3}"
    FAILED=1
  fi
}

write_probes() {
  mkdir -p "$FIXTURE_DIR"
  printf 'package dev.kettle.util\nfun probeLongLine() = listOf("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb", "cccccccccccccccccccccccccccccccc", "dddddddddddddddd")\nval probeValue = 1\nfun probeOther() = 2\n' > "$PROBE"
  printf 'package dev.kettle.util\n\ninternal object KtlintCleanProbe\n' > "$CLEAN"
  printf 'package dev.kettle.util\n\ninternal object KtlintCleanTwoProbe\n' > "$CLEAN_TWO"
  printf 'package dev.kettle.util\n\nclass KtlintCompanionProbe {\n    companion {\n        fun make() = KtlintCompanionProbe()\n    }\n}\n' > "$COMPANION"
  printf 'package fixture\nfun badlyFormatted( a:Int,b:Int )=a+b\nval x=1\n' > "$FIXTURE"
}
write_probes

# 1: a violating file fails the task and is named with its rule
gradle ktlintCheck -Pkettle.ktlintPaths="$PROBE" > "$OUT/1.log" 2>&1
RC=$?
if [ $RC -ne 0 ] && grep -q "KtlintProbe.kt" "$OUT/1.log" && grep -q "standard:" "$OUT/1.log"; then
  report "1 violation fails and names file and rule" ok
else
  report "1 violation fails and names file and rule" no "rc=$RC"
fi

# 2: a clean checked set passes
gradle ktlintCheck -Pkettle.ktlintPaths="$CLEAN" > "$OUT/2.log" 2>&1
RC=$?
if [ $RC -eq 0 ] && grep -q "ktlint: checked 1 files" build/reports/ktlint/ktlint.txt; then
  report "2 clean set passes with count in the report" ok
else
  report "2 clean set passes with count in the report" no "rc=$RC"
fi

# 3: a listed file that parses fails the task as stale
printf '%s\n' "$CLEAN" >> "$UNPARSEABLE"
gradle ktlintCheck -Pkettle.ktlintPaths="$CLEAN_TWO" > "$OUT/3.log" 2>&1
RC=$?
if [ $RC -ne 0 ] && grep -q "now parses: $CLEAN" "$OUT/3.log"; then
  report "3 stale unparseable entry fails" ok
else
  report "3 stale unparseable entry fails" no "rc=$RC"
fi
cp "$UNPARSEABLE_BACKUP" "$UNPARSEABLE"

# 4: an unlisted file that does not parse fails the task and is named
gradle ktlintCheck -Pkettle.ktlintPaths="$COMPANION" > "$OUT/4.log" 2>&1
RC=$?
if [ $RC -ne 0 ] && grep -qi "not a valid kotlin file" "$OUT/4.log" && grep -q "KtlintCompanionProbe.kt" "$OUT/4.log"; then
  report "4 unlisted unparseable file fails" ok
else
  report "4 unlisted unparseable file fails" no "rc=$RC"
fi

# 5: resource fixtures are excluded through .editorconfig
gradle ktlintCheck -Pkettle.ktlintPaths="$FIXTURE" > "$OUT/5.log" 2>&1
RC=$?
if [ $RC -eq 0 ] && ! grep -q "Probe.kt:" "$OUT/5.log"; then
  report "5 resource fixture is not linted" ok
else
  report "5 resource fixture is not linted" no "rc=$RC"
fi

# 6: configuration cache stored then reused, UP-TO-DATE, then FROM-CACHE once the report is removed.
# A unique path value makes the first run a build-cache miss; removing the configuration-cache directory makes it cold.
PATHS_SIX="$CLEAN,$CLEAN_TWO,$UTIL_DIR/NoSuchProbe$$.kt"
rm -rf .gradle/configuration-cache
gradle ktlintCheck -Pkettle.ktlintPaths="$PATHS_SIX" > "$OUT/6a.log" 2>&1
gradle ktlintCheck -Pkettle.ktlintPaths="$PATHS_SIX" > "$OUT/6b.log" 2>&1
rm -rf build/reports/ktlint
gradle ktlintCheck -Pkettle.ktlintPaths="$PATHS_SIX" > "$OUT/6c.log" 2>&1
if grep -q "Configuration cache entry stored" "$OUT/6a.log" \
  && grep -q "Configuration cache entry reused" "$OUT/6b.log" \
  && ! grep -i "configuration cache" "$OUT/6a.log" "$OUT/6b.log" | grep -qi "problem" \
  && grep -q ":ktlintCheck UP-TO-DATE" "$OUT/6b.log" \
  && grep -q ":ktlintCheck FROM-CACHE" "$OUT/6c.log"; then
  report "6 configuration cache and build cache behaviour" ok
else
  report "6 configuration cache and build cache behaviour" no
  grep -i "configuration cache\|:ktlintCheck" "$OUT"/6a.log "$OUT"/6b.log "$OUT"/6c.log
fi

# 7: not part of check
gradle check --dry-run > "$OUT/7.log" 2>&1
if [ "$(grep -c "ktlint" "$OUT/7.log")" = 0 ] && grep -q "BUILD SUCCESSFUL" "$OUT/7.log"; then
  report "7 ktlintCheck is not part of check" ok
else
  report "7 ktlintCheck is not part of check" no
fi

# 8: ktlintUnparseableList regenerates the committed list and picks up a new unparseable file
rm -f "$PROBE" "$CLEAN" "$CLEAN_TWO" "$FIXTURE"
mv "$COMPANION" "$OUT/companion.kt.hold"
gradle ktlintUnparseableList > "$OUT/8a.log" 2>&1
RC_A=$?
cp "$UNPARSEABLE" "$OUT/regenerated.txt"
mv "$OUT/companion.kt.hold" "$COMPANION"
gradle ktlintUnparseableList > "$OUT/8b.log" 2>&1
RC_B=$?
if [ $RC_A -eq 0 ] && [ $RC_B -eq 0 ] \
  && cmp -s "$OUT/regenerated.txt" "$UNPARSEABLE_BACKUP" \
  && grep -qx "$COMPANION" "$UNPARSEABLE"; then
  report "8 unparseable list regenerates byte-identical and picks up a probe" ok
else
  report "8 unparseable list regenerates byte-identical and picks up a probe" no "rcA=$RC_A rcB=$RC_B"
fi

exit $FAILED
