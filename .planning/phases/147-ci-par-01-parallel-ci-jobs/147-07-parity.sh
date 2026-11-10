#!/usr/bin/env bash
# Case-list parity check between two extracted test-reports-scala-<ver> artifacts.
# Usage: 147-07-parity.sh <old-artifact-dir> <new-artifact-dir>
# Exits non-zero if any case line (module:task, class/case, status) disappeared or the set of
# <module>:<task> report directories differs.
set -euo pipefail

if [ "$#" -ne 2 ]; then
  echo "usage: $0 <old-artifact-dir> <new-artifact-dir>" >&2
  exit 2
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../../.." && pwd)"
HTML_CASES="$REPO_ROOT/.planning/phases/140-fixture-02b-closing-final-re-grep/scripts/html_cases.py"
[ -f "$HTML_CASES" ] || { echo "missing $HTML_CASES" >&2; exit 2; }

# collect <artifact-dir>: writes <dir>.cases (sorted) and <dir>.dirs (sorted module:task names)
collect() {
  local dir="${1%/}"
  local cases="$dir.cases" names="$dir.dirs"
  : > "$cases.tmp"
  : > "$names.tmp"
  local d rel module task
  while IFS= read -r d; do
    rel="${d#"$dir"/}"
    module="${rel%%/*}"
    task="${rel##*/}"
    echo "$module:$task" >> "$names.tmp"
    python3 -I "$HTML_CASES" "$dir/$module" "$task" | sed "s|^|$module:$task |" >> "$cases.tmp"
  done < <(find "$dir" -mindepth 4 -maxdepth 4 -path '*/build/reports/tests/*' -type d)
  LC_ALL=C sort "$cases.tmp" > "$cases"
  LC_ALL=C sort "$names.tmp" > "$names"
  rm -f "$cases.tmp" "$names.tmp"
}

OLD="${1%/}"
NEW="${2%/}"
collect "$OLD"
collect "$NEW"

echo "old cases: $(wc -l < "$OLD.cases" | tr -d ' ') ($OLD.cases)"
echo "new cases: $(wc -l < "$NEW.cases" | tr -d ' ') ($NEW.cases)"

status=0

DISAPPEARED="$(LC_ALL=C comm -23 "$OLD.cases" "$NEW.cases")"
ADDED="$(LC_ALL=C comm -13 "$OLD.cases" "$NEW.cases")"

echo "--- disappeared (must be empty) ---"
if [ -n "$DISAPPEARED" ]; then
  echo "$DISAPPEARED"
  status=1
fi
echo "--- new (allowed) ---"
[ -z "$ADDED" ] || echo "$ADDED"

if ! diff -q "$OLD.dirs" "$NEW.dirs" >/dev/null; then
  echo "--- module:task directory sets differ ---"
  echo "old:"; cat "$OLD.dirs"
  echo "new:"; cat "$NEW.dirs"
  status=1
fi

if [ "$status" -eq 0 ]; then
  echo "PARITY: OK"
else
  echo "PARITY: FAIL"
fi
exit "$status"
