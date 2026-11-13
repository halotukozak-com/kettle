#!/usr/bin/env bash
# Phase 157: split .planning onto its own branch and purge it from master history.
# Usage: rewrite.sh SRC WORK [--remote URL] [--push] [--expect-url URL]
#   SRC   mirror clone or bundle of origin (never the main checkout)
#   WORK  scratch dir (must not be inside the main checkout)
# Without --push nothing leaves WORK. Default remote is a local bare repo in WORK.
set -euo pipefail
SRC=${1:?SRC}; WORK=${2:?WORK}; shift 2
REMOTE=""; PUSH=0; EXPECT=""
while [ $# -gt 0 ]; do
  case "$1" in
    --remote) REMOTE=$2; shift 2;;
    --push) PUSH=1; shift;;
    --expect-url) EXPECT=$2; shift 2;;
    *) echo "unknown arg $1" >&2; exit 2;;
  esac
done
MAIN=/Users/bartlomiejkozak/IdeaProjects/kettle
case "$(cd "$(dirname "$WORK")" && pwd)/$(basename "$WORK")" in
  "$MAIN"|"$MAIN"/*) echo "refusing: WORK inside main checkout" >&2; exit 1;;
esac
mkdir -p "$WORK"; WORK=$(cd "$WORK" && pwd)
[ -n "$REMOTE" ] || { [ -d "$WORK/origin.git" ] || git init -q --bare "$WORK/origin.git"; REMOTE="$WORK/origin.git"; }
if [ "$PUSH" = 1 ]; then
  echo "push target: $REMOTE"
  [ -n "$EXPECT" ] && [ "$REMOTE" = "$EXPECT" ] || { echo "refusing: --push needs --expect-url equal to --remote" >&2; exit 1; }
fi
HERE=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
MAILMAP="$HERE/mailmap"
t() { local s=$(date +%s); "$@"; echo "[timing] $1 ${*:2:2}: $(( $(date +%s)-s ))s"; }

rm -rf "$WORK/work-planning" "$WORK/work-master"

# 1. planning branch: former .planning content at the branch ROOT
git clone -q --no-local "$SRC" "$WORK/work-planning"
cd "$WORK/work-planning"
git checkout -q master
t git filter-repo --force --subdirectory-filter .planning --mailmap "$MAILMAP" --refs refs/heads/master
git branch -m master planning
# keep ONLY the planning branch (drop origin/* and tag refs pointing at old history)
git for-each-ref --format='%(refname)' | grep -v '^refs/heads/planning$' | xargs -n1 git update-ref -d
git reflog expire --expire=now --all; git gc -q --prune=now
git remote remove origin 2>/dev/null || true; git remote add origin "$REMOTE"

# 2. master: drop .planning and every *.class path from all history; unify identities
git clone -q --no-local "$SRC" "$WORK/work-master"
cd "$WORK/work-master"
t git filter-repo --force --path .planning --path-glob '*.class' --invert-paths --mailmap "$MAILMAP"

# 3. ignore .planning (no trailing slash: also matches a symlink)
[ -z "$(tail -c1 .gitignore 2>/dev/null)" ] || echo >> .gitignore
echo ".planning" >> .gitignore
git add .gitignore
git commit -q -m "chore: keep .planning on the planning branch (Phase 157)

Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>" -- .gitignore

# 4. remotes (and push only when asked)
git remote remove origin 2>/dev/null || true; git remote add origin "$REMOTE"
if [ "$PUSH" = 1 ]; then
  git push --force origin master
  git push --force origin --tags
  git -C "$WORK/work-planning" push origin planning
fi
echo "rewrite done: $WORK/work-master  $WORK/work-planning  (remote $REMOTE, push=$PUSH)"
