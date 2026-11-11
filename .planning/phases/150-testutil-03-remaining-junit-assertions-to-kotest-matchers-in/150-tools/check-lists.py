#!/usr/bin/env python3
"""Phase 150 list drift check.

  check-lists.py <census.tsv> <batch-lists.tsv>

census.tsv is census.py --tsv output; batch-lists.tsv is the frozen plan lists (plan, module, path, calls). Prints
MISSING (listed, not in census: file gone or no calls left), CHANGED (call count differs), UNLISTED (census file in no plan list;
the closing plan migrates these) and exits 0 always; the caller records the output.
"""
import sys

census = {}
for line in open(sys.argv[1], encoding="utf-8"):
    p, n, _ = line.rstrip("\n").split("\t", 2)
    census[p] = int(n)
listed = {}
for line in list(open(sys.argv[2], encoding="utf-8"))[1:]:
    plan, module, p, n = line.rstrip("\n").split("\t")
    listed[p] = (plan, int(n))
for p, (plan, n) in sorted(listed.items()):
    if p not in census:
        print(f"MISSING plan {plan} {p} (listed {n})")
    elif census[p] != n:
        print(f"CHANGED plan {plan} {p} listed {n} now {census[p]}")
for p, n in sorted(census.items()):
    if p not in listed:
        print(f"UNLISTED {p} ({n})")
