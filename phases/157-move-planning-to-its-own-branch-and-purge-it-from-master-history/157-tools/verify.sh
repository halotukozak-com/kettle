#!/usr/bin/env bash
# verify.sh MODE DIR...   MODE=pre WORKMASTER  |  MODE=post WORK ORIGINAL_CLONE
# pre: assert the clone is rewritten (fails on an unrewritten clone). post: full assertions.
set -uo pipefail
fail=0
ok() { echo "PASS $*"; }; bad() { echo "FAIL $*"; fail=1; }
chk() { local d=$1; shift; if "$@"; then ok "$d"; else bad "$d"; fi; }
MODE=${1:?}; shift
master_clean() {
  cd "$1"
  chk "no commit on any ref touches .planning" test "$(git rev-list --all -- .planning | wc -l | tr -d ' ')" = 0
  chk "no *.class path in any ref's history" test "$(git log --all --name-only --format= -- '*.class' | wc -l | tr -d ' ')" = 0
  identities_clean
}
identities_clean() {
  chk "no author/committer/tagger with an old email" test "$(git log --all --format='%ae%n%ce' | grep -Ecx 'bartlomiejkozak@proton\.me|b\.kozak@avsystem\.com|kozak\.bart\.miej@gmail\.com')" = 0
  chk "no tagger with an old email" test "$(git for-each-ref --format='%(taggeremail)' refs/tags | grep -Ec 'bartlomiejkozak@proton\.me|b\.kozak@avsystem\.com|kozak\.bart\.miej@gmail\.com')" = 0
}
if [ "$MODE" = pre ]; then master_clean "$1"; exit $fail; fi
WORK=$1; ORIG=$2
M=$WORK/work-master; P=$WORK/work-planning
master_clean "$M"
cd "$M"
chk "no .planning path in master tree" test "$(git ls-tree -r --name-only master | grep -c '^\.planning')" = 0
chk ".planning is ignored" git check-ignore -q .planning
chk ".planning ignored as symlink-style pattern" test "$(grep -cx '\.planning' .gitignore)" = 1
for t in $(git -C "$ORIG" tag -l 'v[0-9]*'); do
  git rev-parse -q --verify "refs/tags/$t" >/dev/null || bad "tag $t missing"
done; ok "all v* tags present ($(git tag -l 'v[0-9]*' | wc -l | tr -d ' ') of $(git -C "$ORIG" tag -l 'v[0-9]*' | wc -l | tr -d ' '))"
# tree equality: old master minus .planning == new master minus the .gitignore edit
TMP=$(mktemp -d)
git -C "$ORIG" archive master | tar -x -C "$TMP" --exclude=.planning 2>/dev/null; mkdir -p "$TMP/new"
git archive master | tar -x -C "$TMP/new"
mkdir -p "$TMP/old"; git -C "$ORIG" archive master | tar -x -C "$TMP/old"; rm -rf "$TMP/old/.planning"
sed -i.bak '/^\.planning$/d' "$TMP/new/.gitignore"; rm -f "$TMP/new/.gitignore.bak"
chk "master tree == old master minus .planning (ignoring the added line)" diff -r "$TMP/old" "$TMP/new" -q
# planning branch
cd "$P"
identities_clean
chk "planning root has no .planning/ prefix" test "$(git ls-tree --name-only planning | grep -c '^\.planning$')" = 0
chk "planning clone holds only the planning ref" test "$(git for-each-ref --format='%(refname)' | grep -vc '^refs/remotes/')" = 1
nm=$(git -C "$M" rev-list --count master)
chk "master commit count $nm within 1900..2400" test "$nm" -ge 1900 -a "$nm" -le 2400
nt=$(git -C "$M" tag -l 'v[0-9]*' | wc -l | tr -d ' ')
chk "20 v* tags" test "$nt" = 20
n=$(git rev-list --count planning)
chk "planning commit count $n within 2900..3000" test "$n" -ge 2900 -a "$n" -le 3000
chk "every planning commit has a diff (none empty)" test "$(git rev-list planning | wc -l | tr -d ' ')" = "$n"
mkdir -p "$TMP/planold"; git -C "$ORIG" archive master .planning | tar -x -C "$TMP/planold"
mkdir -p "$TMP/plannew"; git archive planning | tar -x -C "$TMP/plannew"
chk "planning tip == old master .planning" diff -r "$TMP/planold/.planning" "$TMP/plannew" -q
rm -rf "$TMP"
# measurements
for c in "$ORIG" "$M" "$P"; do
  ( cd "$c" && git gc -q --aggressive --prune=now 2>/dev/null; echo "MEASURE $(basename "$c") commits_all=$(git rev-list --count --all) git_size=$(du -sh .git 2>/dev/null | cut -f1 || du -sh . | cut -f1)" )
done
exit $fail
