#!/usr/bin/env python3
"""Phase 144 batch lists, generated from a census TSV (never typed by hand).

  batch-lists.py <census.tsv> [--first-plan 2] [--max-sites 150] [--max-files 25] [--defer PATH ...] [--defer-file FILE] > batch-lists.tsv

Input rows are census.py --tsv output (path, scope, module, total, {kind: n}). Only scope TEST rows with edit sites
(bang + reqnn + check + require + error + elvis_fail sites; assume is excluded because it stays) enter a batch.
Files are grouped per module, sorted by path (bytewise), sliced greedily so that no batch exceeds --max-sites edit
sites or --max-files files. Modules are emitted in MODULE_ORDER; a finished batch is merged with the next one when both fit the caps
(so a tiny tail module shares a plan with its neighbour, and a plan may name several modules).
--defer paths (foreign-dirty files) are emitted with plan "DEFER" so the closing plan can pick them up.
Output TSV columns: plan, module, path, sites, kinds.
"""
import ast
import sys

MODULE_ORDER = [
    "kettle-gradle-plugin", "kettle-tasty-emitter", "kettle-mapper", "kettle-compiler-plugin", "kettle-testkit",
    "kettle-metadata-frontend", "kettle-model", "kettle-consumer", "kettle-consumer-support", "kettle-util",
]


def edit_sites(counts):
    n = sum(counts.get(k, 0) for k in ("bang", "reqnn", "check", "require", "error"))
    return n + counts.get("elvis_fail", 0)


def main(argv):
    args = list(argv)
    tsv = args.pop(0)
    first, max_sites, max_files, defer = 2, 150, 25, set()
    while args:
        a = args.pop(0)
        if a == "--first-plan":
            first = int(args.pop(0))
        elif a == "--max-sites":
            max_sites = int(args.pop(0))
        elif a == "--max-files":
            max_files = int(args.pop(0))
        elif a == "--defer":
            defer.add(args.pop(0))
        elif a == "--defer-file":
            defer.update(l.strip() for l in open(args.pop(0), encoding="utf-8") if l.strip() and not l.startswith("#"))
        else:
            sys.exit("unknown argument " + a)
    rows = {}
    for line in open(tsv, encoding="utf-8"):
        p, scope, module, total, counts = line.rstrip("\n").split("\t")
        if scope != "TEST":
            continue
        c = ast.literal_eval(counts)
        n = edit_sites(c)
        if n == 0:
            continue
        rows.setdefault(module, []).append((p, n, c))
    modules = [m for m in MODULE_ORDER if m in rows] + sorted(m for m in rows if m not in MODULE_ORDER)
    batches = []
    deferred = []
    for module in modules:
        files = sorted(rows[module], key=lambda r: r[0].encode())
        cur, cur_sites = [], 0
        for p, n, c in files:
            if p in defer:
                deferred.append((module, p, n, c))
                continue
            if cur and (cur_sites + n > max_sites or len(cur) >= max_files):
                batches.append(cur)
                cur, cur_sites = [], 0
            cur.append((module, p, n, c))
            cur_sites += n
        if cur:
            batches.append(cur)
    merged = []
    for b in batches:
        if merged and sum(x[2] for x in merged[-1]) + sum(x[2] for x in b) <= max_sites \
                and len(merged[-1]) + len(b) <= max_files:
            merged[-1] = merged[-1] + b
        else:
            merged.append(b)
    print("plan\tmodule\tpath\tsites\tkinds")
    for i, b in enumerate(merged):
        for module, p, n, c in b:
            print(f"{first + i:02d}\t{module}\t{p}\t{n}\t{c}")
    for module, p, n, c in deferred:
        print(f"DEFER\t{module}\t{p}\t{n}\t{c}")


if __name__ == "__main__":
    main(sys.argv[1:])
