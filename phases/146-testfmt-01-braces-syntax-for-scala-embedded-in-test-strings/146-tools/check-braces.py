#!/usr/bin/env python3
"""Phase 146 residual and sanity check for braces syntax in embedded Scala.

  check-braces.py [--root DIR] [--ledger FILE]... [--all] [--balance] [--tokens BEFORE_ROOT] <file.kt> [<file.kt> ...]

Run from the repo root of the AFTER checkout. For every Scala string in the listed files (or in every census file with --all)
it reports each indentation-significant construct that census.py counts (collapsed, colon_open, with_open, eq_block,
ctl_block, end_marker) as `RESIDUAL path:line counter=n`, unless the string's start line is listed in a --ledger file
(`path<TAB>start_line<TAB>reason`, reason GOLDEN-STAYS or COMPILED-NOT or other, reasons recorded in the plan SUMMARY).
  --balance  also reports `UNBALANCED path:line open=a close=b` for a Scala string whose `{`/`}` counts differ (string and
             char literals and `//` comments are skipped; a string holding a Kotlin template `${'$'}` is reported as is).
  --tokens D compares, per file, the token multiset of every Scala string with the same string in checkout D (the BEFORE
             checkout), ignoring `{`, `}`, `end`, and a trailing `:`/`with`/`then`/`do` of an opener; prints
             `TOKENS path:line +token=n -token=n` for any other difference. The rewrite must only add/remove those.
Exit code is 0 when there is no RESIDUAL/UNBALANCED/TOKENS line, 1 otherwise. Line numbers are 1-based start lines of the
triple-quoted string.
"""
import collections
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import census  # noqa: E402

TOKEN = re.compile(r"\w+|[^\s\w]")
IGNORED = {"{", "}", "end"}


def strings_of(root, path):
    src = open(os.path.join(root, path), encoding="utf-8").read()
    out = []
    for m in census.RAW.finditer(src):
        body = m.group(1)
        kind = census.classify(src[: m.start()], body)
        if kind in ("SCALA-MARKED", "SCALA-HEUR"):
            out.append((src.count("\n", 0, m.start()) + 1, body))
    return out


def strip_literals(body):
    body = re.sub(r'"(?:\\.|[^"\\\n])*"', '""', body)
    body = re.sub(r"'(?:\\.|[^'\\\n])'", "''", body)
    return "\n".join(census.code_part(l) for l in body.split("\n"))


def tokens(body):
    toks = collections.Counter()
    for line in body.split("\n"):
        code = census.code_part(line).strip()
        if re.match(r"^end(\s+\w+)?$", code):
            continue
        m = TOKEN.findall(code)
        while m and m[-1] in (":", "with", "then", "do"):
            m.pop()
            break
        for t in m:
            if t not in IGNORED:
                toks[t] += 1
    return toks


def main(argv):
    root, ledgers, files, balance, before, use_all = ".", [], [], False, None, False
    i = 0
    while i < len(argv):
        a = argv[i]
        if a == "--root":
            root = argv[i + 1]; i += 2
        elif a == "--ledger":
            ledgers.append(argv[i + 1]); i += 2
        elif a == "--tokens":
            before = argv[i + 1]; i += 2
        elif a == "--balance":
            balance = True; i += 1
        elif a == "--all":
            use_all = True; i += 1
        else:
            files.append(a); i += 1
    kept = set()
    for l in ledgers:
        for line in open(l, encoding="utf-8"):
            if line.strip() and not line.startswith("#"):
                p, n, *_ = line.rstrip("\n").split("\t")
                kept.add((p, int(n)))
    if use_all:
        files = sorted({r[0] for r in census.collect(root)})
    bad = 0
    for p in files:
        after = strings_of(root, p)
        for line, body in after:
            if (p, line) in kept:
                continue
            c = census.measure(body)
            for k in ("collapsed", "colon_open", "with_open", "eq_block", "ctl_block", "end_marker"):
                if c[k]:
                    print(f"RESIDUAL {p}:{line} {k}={c[k]}"); bad += 1
            if balance:
                s = strip_literals(body)
                o, cl = s.count("{"), s.count("}")
                if o != cl:
                    print(f"UNBALANCED {p}:{line} open={o} close={cl}"); bad += 1
        if before:
            prev = strings_of(before, p)
            if len(prev) != len(after):
                print(f"TOKENS {p} string count {len(prev)} -> {len(after)}"); bad += 1
                continue
            for (la, ba), (lb, bb) in zip(prev, after):
                ta, tb = tokens(ba), tokens(bb)
                add, rem = tb - ta, ta - tb
                if add or rem:
                    d = " ".join([f"+{t}={n}" for t, n in sorted(add.items())] + [f"-{t}={n}" for t, n in sorted(rem.items())])
                    print(f"TOKENS {p}:{lb} {d}"); bad += 1
    print(f"{len(files)} files checked, {bad} findings", file=sys.stderr)
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main(sys.argv[1:])
