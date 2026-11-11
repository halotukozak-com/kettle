#!/usr/bin/env python3
"""Phase 146 list drift check.

  check-lists.py <census.tsv> <batch-lists.tsv>

census.tsv is census.py --tsv output (path, module, work, ...); batch-lists.tsv is the frozen plan lists (plan, module, path,
work, compiled, pos). Prints MISSING (listed, no work left or file gone), CHANGED (work differs), UNLISTED (census file with
work > 0 in no plan list; the closing plan migrates these) and PLAN <plan> files=<n> work=<n> for the live numbers. Exits 0.
"""
import collections
import sys

census = {}
for line in list(open(sys.argv[1], encoding="utf-8"))[1:]:
    f = line.rstrip("\n").split("\t")
    census[f[0]] = int(f[2])
listed = {}
for line in list(open(sys.argv[2], encoding="utf-8"))[1:]:
    plan, module, p, n, *_ = line.rstrip("\n").split("\t")
    listed[p] = (plan, int(n))
for p, (plan, n) in sorted(listed.items()):
    if census.get(p, 0) == 0:
        print(f"MISSING plan {plan} {p} (listed {n})")
    elif census[p] != n:
        print(f"CHANGED plan {plan} {p} listed {n} now {census[p]}")
for p, n in sorted(census.items()):
    if n > 0 and p not in listed:
        print(f"UNLISTED {p} ({n})")
per = collections.defaultdict(lambda: [0, 0])
for p, (plan, n) in listed.items():
    per[plan][0] += 1
    per[plan][1] += census.get(p, 0)
for plan, (files, work) in sorted(per.items()):
    print(f"PLAN {plan} files={files} work={work}")
