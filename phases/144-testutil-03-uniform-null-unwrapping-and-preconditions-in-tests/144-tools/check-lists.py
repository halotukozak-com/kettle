#!/usr/bin/env python3
"""Phase 144 list drift check.

  check-lists.py <census.tsv> <batch-lists.tsv>

census.tsv is census.py --tsv output; batch-lists.tsv is the frozen plan lists (plan, module, path, sites, kinds). Only scope
TEST census rows with edit sites count. Prints MISSING (listed, not in census: file gone or no sites left), CHANGED (site count
differs), UNLISTED (census file with edit sites in no plan list; the closing plan migrates these, DEFER rows excluded) and the
per-plan live site totals. Exits 0 always; the caller records the output.
"""
import ast
import collections
import sys

census = {}
for line in open(sys.argv[1], encoding="utf-8"):
    p, scope, module, total, kinds = line.rstrip("\n").split("\t")
    if scope == "TEST" and int(total) > 0:
        census[p] = int(total)
listed = {}
for line in list(open(sys.argv[2], encoding="utf-8"))[1:]:
    plan, module, p, n, kinds = line.rstrip("\n").split("\t")
    listed[p] = (plan, int(n))
live = collections.Counter()
for p, (plan, n) in sorted(listed.items()):
    if p not in census:
        print(f"MISSING plan {plan} {p} (listed {n})")
    else:
        live[plan] += census[p]
        if census[p] != n:
            print(f"CHANGED plan {plan} {p} listed {n} now {census[p]}")
for p, n in sorted(census.items()):
    if p not in listed:
        print(f"UNLISTED {p} ({n})")
for plan in sorted(live):
    print(f"PLAN {plan} live sites {live[plan]}")
print(f"TOTAL live sites in listed files {sum(live.values())}; census total {sum(census.values())}")
