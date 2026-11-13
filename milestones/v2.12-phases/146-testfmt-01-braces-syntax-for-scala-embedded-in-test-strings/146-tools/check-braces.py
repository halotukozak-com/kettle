#!/usr/bin/env python3
"""Phase 146 residual and sanity check for braces syntax in embedded Scala.

  check-braces.py [--root DIR] [--ledger FILE]... [--all] [--balance] [--tokens BEFORE_ROOT] [--selftest] <file.kt> [<file.kt> ...]

Run from the repo root of the AFTER checkout. For every Scala string in the listed files (or in every census file with --all)
it reports each indentation-significant construct that census.py counts (collapsed, colon_open, with_open, eq_block,
ctl_block, lambda_open, end_marker, plus esc_open/esc_eq in escaped one-line strings and appendLine("...:") builders) as `RESIDUAL path:line counter=n`, unless the string's start line is listed in a --ledger file
(`path<TAB>start_line<TAB>reason`, reason GOLDEN-STAYS or COMPILED-NOT or other, reasons recorded in the plan SUMMARY).
  --selftest runs the detector regression files detector-selftest*.txt next to this script; exits 1 if any form is MISSED.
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
RESIDUAL_KEYS = ("collapsed", "colon_open", "with_open", "eq_block", "ctl_block", "lambda_open", "end_marker")
HERE = os.path.dirname(os.path.abspath(__file__))


def raw_strings(src):
    out = []
    for m in census.RAW.finditer(src):
        body = m.group(1)
        kind = census.classify(src[: m.start()], body)
        if kind in ("SCALA-MARKED", "SCALA-HEUR"):
            out.append((src.count("\n", 0, m.start()) + 1, body))
    return out


def strings_of(root, path):
    return raw_strings(open(os.path.join(root, path), encoding="utf-8").read())


def escaped_of(root, path):
    return census.esc_scan(open(os.path.join(root, path), encoding="utf-8").read())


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
        # a lambda-colon header `xs.map: x =>` loses its colon when it becomes `xs.map { x =>`
        code = re.sub(r"(?<=[\w)\]]):(?=\s*(?:\w+|\([^)]*\))\s*=>$)", "", code)
        m = TOKEN.findall(code)
        if m and m[-1] in (":", "with", "then", "do"):
            m.pop()
        for t in m:
            if t not in IGNORED:
                toks[t] += 1
    return toks


def findings_of(raw, esc):
    """(line, kind, n) for every residual construct in raw strings [(line, body)] and escaped literals [(line, text, Counter)]."""
    out = []
    for line, body in raw:
        c = census.measure(body)
        for k in RESIDUAL_KEYS:
            if c[k]:
                out.append((line, k, c[k]))
    for line, _, r in esc:
        for k in ("esc_open", "esc_eq"):
            if r[k]:
                out.append((line, k, r[k]))
    return out


def selftest():
    bad = open(os.path.join(HERE, "detector-selftest.kt.txt"), encoding="utf-8").read()
    ok = open(os.path.join(HERE, "detector-selftest-ok.kt.txt"), encoding="utf-8").read()
    forms = [(int(m.group(1)), bad.count("\n", 0, m.start()) + 1) for m in re.finditer(r"^val s(\d+)\b", bad, re.M)]
    found = findings_of(raw_strings(bad), census.esc_scan(bad))
    missed = []
    for i, (n, line) in enumerate(forms):
        end = forms[i + 1][1] if i + 1 < len(forms) else 10 ** 9
        hit = [f for f in found if line <= f[0] < end]
        print(f"form s{n}: {'FLAGGED ' + ','.join(f'{k}={c}' for _, k, c in hit) if hit else 'MISSED'}")
        if not hit:
            missed.append(n)
    stray = findings_of(raw_strings(ok), census.esc_scan(ok))
    for line, k, c in stray:
        print(f"false positive in ok file line {line}: {k}={c}")
    tb = collections.Counter()
    ta = collections.Counter()
    for blk in re.split(r"^//--\s*$", open(os.path.join(HERE, "detector-selftest-tokens.txt"), encoding="utf-8").read(), flags=re.M):
        if "=====" in blk:
            before, after = blk.split("=====", 1)
            d1, d2 = tokens(before) - tokens(after), tokens(after) - tokens(before)
            if d1 or d2:
                print(f"token false positive: -{dict(d1)} +{dict(d2)}")
                stray.append(0)
    print(f"selftest: {len(forms)} forms, {len(missed)} missed, {len(stray)} false positives")
    sys.exit(1 if missed or stray else 0)


def main(argv):
    if "--selftest" in argv:
        selftest()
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
        after_esc = escaped_of(root, p)
        for line, k, c in findings_of(after, after_esc):
            if (p, line) in kept:
                continue
            print(f"RESIDUAL {p}:{line} {k}={c}"); bad += 1
        if balance:
            for line, body in after:
                if (p, line) in kept:
                    continue
                s = strip_literals(body)
                o, cl = s.count("{"), s.count("}")
                if o != cl:
                    print(f"UNBALANCED {p}:{line} open={o} close={cl}"); bad += 1
        if before:
            prev = strings_of(before, p)
            prev_esc = escaped_of(before, p)
            ea, eb = collections.Counter(), collections.Counter()
            for _, t, _ in prev_esc:
                ea.update(tokens(t.replace("\\n", "\n")))
            for _, t, _ in after_esc:
                eb.update(tokens(t.replace("\\n", "\n")))
            if ea != eb:
                d = " ".join([f"+{t}={n}" for t, n in sorted((eb - ea).items())] + [f"-{t}={n}" for t, n in sorted((ea - eb).items())])
                print(f"TOKENS {p} escaped-literals {d}"); bad += 1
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
