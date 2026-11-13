#!/usr/bin/env python3
"""Phase 144 census: null-unwrapping and precondition constructs in tracked .kt files outside .planning.

  census.py [--ref REV] [--tsv OUT] [--detail OUT]

Run from a git checkout (main tree or worktree). Comments, backtick identifiers and string literals (including raw strings) are masked before
matching, so Kotlin or Scala source held in a string does not count; `${...}` template bodies are masked too (their sites
are reported by --detail as kind "templ" so they can be read by hand). Constructs per file:
  bang      `x!!` (the `!!` operator; `!!=` does not exist in Kotlin)
  reqnn     requireNotNull( / checkNotNull(
  check     check(  (not checkNotNull)
  require   require(  (not requireNotNull)
  error     error(   (bare call, not member `.error(`)
  elvis_err `?: error(` (counted separately; also part of `error`) and `?: fail(` (elvis_fail, its own site)
  assume    assumeTrue / assumeFalse / assumingThat / Assumptions.assume*
Scope per path: TEST  = <module>/src/test/** or <module>/src/testFixtures/**
                PROD  = <module>/src/main/** (testkit main is a production helper source set, ledger only)
                FIXT  = any other source set (compat*, *Fixture) and any path under a `resources` directory (Kotlin held as
                        test input data, never edited)
                OTHER = buildSrc, examples, anything not under <module>/src/
Writes `path<TAB>scope<TAB>module<TAB>total<TAB>{kind: n}` rows (total = edit sites: all kinds except assume, elvis_err and templ) to --tsv, and one `path:line<TAB>kind<TAB>text` row per
site to --detail. Prints per-scope, per-kind and per-module (files, sites) summaries.
"""
import collections
import re
import subprocess
import sys

KINDS = [
    ("elvis_err", re.compile(r"\?:\s*error\s*\(")),
    ("elvis_fail", re.compile(r"\?:\s*fail\s*\(")),
    ("bang", re.compile(r"!!")),
    ("reqnn", re.compile(r"(?<![\w.])(?:requireNotNull|checkNotNull)\s*\(")),
    ("check", re.compile(r"(?<![\w.])check\s*\(")),
    ("require", re.compile(r"(?<![\w.])require\s*\(")),
    ("error", re.compile(r"(?<![\w.])error\s*\(")),
    ("assume", re.compile(r"(?<![\w])(?:Assumptions\.)?(?:assumeTrue|assumeFalse|assumingThat)\s*\(")),
]


def mask(src):
    """Replace comments and string contents with spaces (keeping newlines); mask templates; return (masked, templ_sites)."""
    out = []
    i, n = 0, len(src)
    templ = []
    while i < n:
        c = src[i]
        if src.startswith("//", i):
            j = src.find("\n", i)
            j = n if j < 0 else j
            out.append(" " * (j - i))
            i = j
        elif src.startswith("/*", i):
            depth, j = 1, i + 2
            while j < n and depth:
                if src.startswith("/*", j):
                    depth += 1
                    j += 2
                elif src.startswith("*/", j):
                    depth -= 1
                    j += 2
                else:
                    j += 1
            out.append("".join(ch if ch == "\n" else " " for ch in src[i:j]))
            i = j
        elif src.startswith('"""', i):
            j = src.find('"""', i + 3)
            while j >= 0 and src.startswith('"', j + 3):
                j += 1
            j = n if j < 0 else j + 3
            body = src[i:j]
            if "${" in body and "!!" in body:
                templ.append(src.count("\n", 0, i) + 1)
            out.append("".join(ch if ch == "\n" else " " for ch in body))
            i = j
        elif c == '"':
            j = i + 1
            while j < n and src[j] != '"' and src[j] != "\n":
                if src[j] == "\\":
                    j += 1
                elif src.startswith("${", j):
                    d, k = 1, j + 2
                    while k < n and d:
                        d += (src[k] == "{") - (src[k] == "}")
                        k += 1
                    if "!!" in src[j:k]:
                        templ.append(src.count("\n", 0, j) + 1)
                    j = k - 1
                j += 1
            out.append("".join(ch if ch == "\n" else " " for ch in src[i:min(j + 1, n)]))
            i = min(j + 1, n)
        elif c == "`":
            j = src.find("`", i + 1)
            j = n if j < 0 else j + 1
            out.append("".join(ch if ch == "\n" else " " for ch in src[i:j]))
            i = j
        elif c == "'":
            j = i + 1
            while j < n and src[j] != "'" and src[j] != "\n":
                j += 2 if src[j] == "\\" else 1
            out.append(" " * (min(j + 1, n) - i))
            i = min(j + 1, n)
        else:
            out.append(c)
            i += 1
    return "".join(out), templ


def scope_of(p):
    parts = p.split("/")
    if "resources" in parts:
        return "FIXT"
    if len(parts) > 3 and parts[1] == "src":
        ss = parts[2]
        if ss in ("test", "testFixtures"):
            return "TEST"
        if ss == "main":
            return "PROD"
        return "FIXT"
    return "OTHER"


def main(argv):
    ref = tsv = detail = None
    args = list(argv)
    while args:
        a = args.pop(0)
        if a == "--ref":
            ref = args.pop(0)
        elif a == "--tsv":
            tsv = args.pop(0)
        elif a == "--detail":
            detail = args.pop(0)
        else:
            sys.exit("unknown argument " + a)
    if ref:
        names = subprocess.check_output(["git", "ls-tree", "-r", "--name-only", ref], text=True).split("\n")
        read = lambda p: subprocess.check_output(["git", "show", ref + ":" + p], text=True)
    else:
        names = subprocess.check_output(["git", "ls-files"], text=True).split("\n")
        read = lambda p: open(p, encoding="utf-8").read()
    rows, sites = [], []
    for p in names:
        if not p.endswith(".kt") or p.startswith(".planning"):
            continue
        # a path is "<module>/src/<set>/..." only for the module layout; examples/ are OTHER
        module = p.split("/")[0]
        sc = scope_of(p) if not p.startswith("examples/") else "OTHER"
        src = read(p)
        masked, templ = mask(src)
        lines = masked.split("\n")
        raw = src.split("\n")
        counts = collections.Counter()
        for ln, text in enumerate(lines, 1):
            for kind, rx in KINDS:
                for _ in rx.finditer(text):
                    counts[kind] += 1
                    sites.append(f"{p}:{ln}\t{kind}\t{raw[ln - 1].strip()}")
        for ln in templ:
            counts["templ"] += 1
            sites.append(f"{p}:{ln}\ttempl\t{raw[ln - 1].strip()}")
        total = sum(counts[k] for k in ("bang", "reqnn", "check", "require", "error", "elvis_fail"))
        if counts:
            rows.append((p, sc, module, total, dict(counts)))
    by_scope = collections.defaultdict(collections.Counter)
    by_mod = collections.defaultdict(lambda: [0, 0])
    for p, sc, module, total, c in rows:
        by_scope[sc].update(c)
        by_scope[sc]["files"] += 1
        if sc == "TEST":
            by_mod[module][0] += 1
            by_mod[module][1] += total
    for sc in ("TEST", "PROD", "FIXT", "OTHER"):
        print(sc, dict(by_scope[sc]))
    print("TEST per module (files, edit sites = bang+reqnn+check+require+error+elvis_fail):", {k: tuple(v) for k, v in sorted(by_mod.items())})
    if tsv:
        with open(tsv, "w", encoding="utf-8") as out:
            for p, sc, module, total, c in sorted(rows, key=lambda r: r[0].encode()):
                out.write(f"{p}\t{sc}\t{module}\t{total}\t{c}\n")
    if detail:
        with open(detail, "w", encoding="utf-8") as out:
            out.write("\n".join(sorted(sites, key=lambda s: s.encode())) + "\n")


if __name__ == "__main__":
    main(sys.argv[1:])
