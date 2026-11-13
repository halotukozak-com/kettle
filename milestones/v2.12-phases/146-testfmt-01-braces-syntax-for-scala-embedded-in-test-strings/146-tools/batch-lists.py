#!/usr/bin/env python3
"""Freeze the Phase 146 batch lists from census.py --tsv output.

  batch-lists.py <census.tsv> <foreign-dirty.txt>

Prints TSV `plan module path work compiled pos` for every file with work > 0. Plans: 02 = kettle-testkit files with work >= 10
(heaviest), 03 = remaining kettle-testkit files, 04 = kettle-gradle-plugin + kettle-compiler-plugin, 05 = kettle-tasty-emitter.
Any other module gets plan 05 appended at the end (the closing plan 06 re-checks). A file in foreign-dirty.txt is written with
plan DEFER and is never edited by a batch.
"""
import sys

foreign = {l.strip() for l in open(sys.argv[2], encoding="utf-8") if l.strip() and not l.startswith("#")}
print("plan\tmodule\tpath\twork\tcompiled\tpos")
rows = []
for line in list(open(sys.argv[1], encoding="utf-8"))[1:]:
    f = line.rstrip("\n").split("\t")
    path, module, work = f[0], f[1], int(f[2])
    if work <= 0:
        continue
    compiled, pos = f[5], f[6]
    if path in foreign:
        plan = "DEFER"
    elif module == "kettle-testkit":
        plan = "02" if work >= 10 else "03"
    elif module in ("kettle-gradle-plugin", "kettle-compiler-plugin"):
        plan = "04"
    else:
        plan = "05"
    rows.append((plan, module, path, work, compiled, pos))
for r in sorted(rows, key=lambda r: (r[0], r[1], -r[3], r[2])):
    print("\t".join(str(x) for x in r))
