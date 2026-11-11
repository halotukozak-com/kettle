#!/usr/bin/env python3
"""Turn a ktlint --reporter=plain log into censuses.

  ktlint-census.py summary <log>        per module and scope: files, violations; per rule counts; unparseable count
  ktlint-census.py tsv <log>            rows: module<TAB>scope<TAB>kind<TAB>rule<TAB>path<TAB>count  (kind: STYLE|UNPARSEABLE)
  ktlint-census.py unparseable <log>    sorted unique paths of files ktlint could not parse, one per line
  ktlint-census.py files <log> <rule>   sorted unique paths with at least one violation of <rule> (e.g. standard:filename)

scope is main (src/main), test (src/test/kotlin or other src/test), resource (src/test/resources), other.
A log line looks like  path:line:col: message (standard:rule)  and a parse failure like
path:line:col: Not a valid Kotlin file (...).  Paths must be relative to the repo root (run ktlint with --relative).
"""
import collections
import re
import sys

LINE = re.compile(r"^(?P<path>[^:\s][^:]*\.kts?):(?P<line>\d+):(?P<col>\d+): (?P<msg>.*)$")
RULE = re.compile(r"\((?P<rule>[a-z0-9_-]+:[a-z0-9_-]+)\)\s*$")


def scope(path):
    if "/src/test/resources/" in path:
        return "resource"
    if "/src/main/" in path:
        return "main"
    if "/src/test/" in path:
        return "test"
    return "other"


def parse(log):
    rows = []
    for raw in open(log, encoding="utf-8", errors="replace"):
        m = LINE.match(raw.rstrip("\n"))
        if not m:
            continue
        path = m.group("path")
        module = path.split("/")[0]
        if m.group("msg").startswith("Not a valid Kotlin file"):
            rows.append((module, scope(path), "UNPARSEABLE", "parse-error", path))
            continue
        r = RULE.search(m.group("msg"))
        rows.append((module, scope(path), "STYLE", r.group("rule") if r else "unknown", path))
    return rows


def main():
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    cmd, log = sys.argv[1], sys.argv[2]
    rows = parse(log)
    if cmd == "tsv":
        counts = collections.Counter(rows)
        for key in sorted(counts):
            print("\t".join(key) + "\t" + str(counts[key]))
    elif cmd == "unparseable":
        for p in sorted({r[4] for r in rows if r[2] == "UNPARSEABLE"}):
            print(p)
    elif cmd == "files":
        for p in sorted({r[4] for r in rows if r[3] == sys.argv[3]}):
            print(p)
    elif cmd == "summary":
        style = [r for r in rows if r[2] == "STYLE"]
        print("module\tscope\tstyle_violations\tfiles_with_violations\tunparseable_files")
        keys = sorted({(r[0], r[1]) for r in rows})
        for mod, sc in keys:
            v = [r for r in style if r[0] == mod and r[1] == sc]
            u = {r[4] for r in rows if r[2] == "UNPARSEABLE" and r[0] == mod and r[1] == sc}
            print(f"{mod}\t{sc}\t{len(v)}\t{len({r[4] for r in v})}\t{len(u)}")
        print("TOTAL\t-\t%d\t%d\t%d" % (len(style), len({r[4] for r in style}),
                                         len({r[4] for r in rows if r[2] == "UNPARSEABLE"})))
        print()
        print("rule\tcount")
        for rule, n in collections.Counter(r[3] for r in style).most_common():
            print(f"{rule}\t{n}")
    else:
        sys.exit(__doc__)


main()
