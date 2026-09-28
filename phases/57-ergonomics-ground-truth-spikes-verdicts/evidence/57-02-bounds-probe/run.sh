#!/usr/bin/env bash
set -euo pipefail

KOTLINC="${KOTLINC:-kotlinc}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT

echo "\$ $KOTLINC -version"
"$KOTLINC" -version
echo

echo "\$ $KOTLINC Bounds.kt -d \"$OUT\""
(cd "$SCRIPT_DIR" && "$KOTLINC" Bounds.kt -d "$OUT")
echo

for CLASS in MethodAB MethodBA ClassAB ClassBA MethodMixedInterfaceFirst MethodMixedClassFirst MethodFBoundPlusInterface ControlUnbounded ControlSingleBound; do
  echo "=== $CLASS ==="
  echo "\$ javap -p -s -classpath $OUT $CLASS"
  javap -p -s -classpath "$OUT" "$CLASS"
  echo
  echo "\$ javap -v -classpath $OUT $CLASS | grep -E \"Signature|descriptor\""
  javap -v -classpath "$OUT" "$CLASS" | grep -E "Signature|descriptor"
  echo
done
