#!/usr/bin/env bash
set -u
cd "$(git rev-parse --show-toplevel)"
PD=.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage
DOC=$PD/137-TRIAGE.md; SNAP=$PD/137-SNAPSHOT-counts.txt; QUEUE=$PD/137-HANDREAD-QUEUE.txt
[ -s "$DOC" ] || { echo "FAIL no triage doc"; exit 1; }
N_FILES=$(wc -l < "$SNAP" | tr -d ' '); N_SITES=$(awk -F: '{s+=$NF} END{print s}' "$SNAP")
fail=0
T='/^\| T-[0-9][0-9][0-9] \|/'
read rows sum bad <<<"$(awk -F' \\| ' "$T"'{n++; s+=$4; if ($5 !~ /^C[1-6]$/ || $6 !~ /^[abc]$/ || $7 == "" || $8 == "" || $8 == "-") b++} END{print n+0, s+0, b+0}' "$DOC")"
echo "T-rows=$rows sites=$sum bad=$bad (expect $N_FILES $N_SITES 0)"
[ "$rows" = "$N_FILES" ] && [ "$sum" = "$N_SITES" ] && [ "$bad" = 0 ] || fail=1
if diff <(awk -F' \\| ' "$T"'{print $2":"$4}' "$DOC" | LC_ALL=C sort) <(LC_ALL=C sort "$SNAP") >/dev/null; then echo "path:count set == snapshot"; else echo "FAIL path:count set differs from snapshot"; fail=1; fi
dups=$(awk -F' \\| ' "$T"'{print $2}' "$DOC" | sort | uniq -d | wc -l | tr -d ' '); echo "duplicate paths=$dups"; [ "$dups" = 0 ] || fail=1
read sf ss sl mm <<<"$(awk -F' \\| ' "$T"'{f[$5]++; s[$5]+=$4} /^\| S-C[1-6] \|/{c=substr($1,5); sf[c]=$2; ss[c]=$3; tf+=$2; ts+=$3; tl+=$4} END{m=0; for(k in f) if (f[k]!=sf[k] || s[k]!=ss[k]) m++; for(k in sf) if (!(k in f) && sf[k]!=0) m++; print tf+0, ts+0, tl+0, m}' "$DOC")"
echo "S-rows files=$sf sites=$ss site-level=$sl mismatches=$mm (expect $N_FILES $N_SITES $N_SITES 0)"
[ "$sf" = "$N_FILES" ] && [ "$ss" = "$N_SITES" ] && [ "$sl" = "$N_SITES" ] && [ "$mm" = 0 ] || fail=1
read vf vs <<<"$(awk -F' \\| ' '/^\| V-[abc] \|/{f+=$2; s+=$3} END{print f+0, s+0}' "$DOC")"
echo "V-rows files=$vf sites=$vs (expect $N_FILES $N_SITES)"; [ "$vf" = "$N_FILES" ] && [ "$vs" = "$N_SITES" ] || fail=1
read mrows mbad <<<"$(awk -F' \\| ' "$T"'{cnt[$2]=$4} /^\| M-[0-9][0-9][0-9] \|/{m++; n=split($3,p,","); t=0; for(i=1;i<=n;i++){split(p[i],kv,"="); t+=kv[2]}; if (!($2 in cnt) || t!=cnt[$2]) b++} END{print m+0, b+0}' "$DOC")"
echo "M-rows=$mrows split-mismatches=$mbad (expect any 0)"; [ "$mbad" = 0 ] || fail=1
if diff <(awk -F' \\| ' '/^\| H-[0-9][0-9][0-9] \|/{print $2}' "$DOC" | LC_ALL=C sort) <(cut -f1 "$QUEUE" | LC_ALL=C sort) >/dev/null; then echo "H-rows == hand-read queue"; else echo "FAIL hand-read log differs from queue"; fail=1; fi
live=$(grep -rcF 'ScalaOracle.compile(' --include='*.kt' . | grep -v '/build/' | grep -v ':0$' | sed 's|^\./||' | LC_ALL=C sort | diff - <(LC_ALL=C sort "$SNAP") >/dev/null && echo no || echo yes)
echo "live_drift_vs_snapshot=$live"
[ "$fail" = 0 ] && echo "TRIAGE COMPLETE" || { echo "TRIAGE INCOMPLETE"; exit 1; }
