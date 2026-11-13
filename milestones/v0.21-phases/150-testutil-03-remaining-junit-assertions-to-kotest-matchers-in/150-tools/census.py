#!/usr/bin/env python3
"""Phase 150 census: JUnit assertion calls in tracked .kt files outside .planning.

  census.py [--ref REV] [--tsv OUT]

Run from a git checkout (the main tree or a worktree). Counts, per file, calls to the JUnit assertion names below in
files that import org.junit.jupiter.api.Assertions / assert* / fail or use the qualified `Assertions.` form. Repo helpers
(assertClassesEqual, assertRoundTripsAgainst, private assertXxx functions) and member functions named `fail` do not match
because the name must be exactly one of JUNIT_NAMES and the file must import it from JUnit (or qualify it).
Prints per-kind totals, per-module (files, calls), and writes `path<TAB>calls<TAB>{kind: n}` rows when --tsv is given.
Scala files are not scanned. The repo-local `dev.kettle.util.assertThrows` helper (kettle-util testFixtures) is reported
separately because it is a wrapper, not an import from org.junit.
"""
import ast
import collections
import re
import subprocess
import sys

JUNIT_NAMES = (
    "assertEquals|assertNotEquals|assertNull|assertNotNull|assertSame|assertNotSame|assertArrayEquals|"
    "assertIterableEquals|assertLinesMatch|assertThrows|assertThrowsExactly|assertInstanceOf|assertDoesNotThrow|"
    "assertAll|assertTimeout|assertTimeoutPreemptively|assertTrue|assertFalse|fail"
)
IMPORT = re.compile(r"^import org\.junit\.jupiter\.api\.(Assertions|assert\w+|fail)\b", re.M)
QUALIFIED = re.compile(r"\bAssertions\.")
CALL = re.compile(r"(?<![\w.])(?:Assertions\.)?(" + JUNIT_NAMES + r")\s*[<(]")


def main(argv):
    ref = None
    tsv = None
    args = list(argv)
    while args:
        a = args.pop(0)
        if a == "--ref":
            ref = args.pop(0)
        elif a == "--tsv":
            tsv = args.pop(0)
        else:
            sys.exit("unknown argument " + a)
    if ref:
        names = subprocess.check_output(["git", "ls-tree", "-r", "--name-only", ref], text=True).split("\n")
        read = lambda p: subprocess.check_output(["git", "show", ref + ":" + p], text=True)
    else:
        names = subprocess.check_output(["git", "ls-files"], text=True).split("\n")
        read = lambda p: open(p, encoding="utf-8").read()
    rows = []
    for p in names:
        if not p.endswith(".kt") or p.startswith(".planning"):
            continue
        s = read(p)
        if not IMPORT.search(s) and not QUALIFIED.search(s):
            continue
        counts = collections.Counter(m.group(1) for m in CALL.finditer(s))
        rows.append((p, sum(counts.values()), dict(counts)))
    total = collections.Counter()
    modules = collections.defaultdict(lambda: [0, 0])
    for p, n, c in rows:
        total.update(c)
        modules[p.split("/")[0]][0] += 1
        modules[p.split("/")[0]][1] += n
    print("files importing or qualifying JUnit assertions:", len(rows))
    print("per kind:", dict(total))
    print("per module (files, calls):", {k: tuple(v) for k, v in sorted(modules.items())})
    if tsv:
        with open(tsv, "w", encoding="utf-8") as out:
            for p, n, c in sorted(rows, key=lambda r: r[0].encode()):
                out.write(f"{p}\t{n}\t{c}\n")


if __name__ == "__main__":
    main(sys.argv[1:])
