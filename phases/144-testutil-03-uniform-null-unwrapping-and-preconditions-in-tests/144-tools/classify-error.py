#!/usr/bin/env python3
"""Phase 144 first-pass classification of `error(` sites in test sources.

  classify-error.py <detail.tsv> [--context N]   (detail.tsv is census.py --detail output; run from the repo root)

For every `error` row in a TEST path (src/test, src/testFixtures, no resources) prints
`path:line<TAB>class<TAB>text` where class is:
  CONVERT-ELVIS   the call follows `?:` on its own line or the previous non-blank line ends with `?:` (null unwrap, decision 1)
  KEEP-WHEN       the call is the body of a `when` branch (`else -> error(` or `<pattern> -> error(`), unreachable by construction
  KEEP-BARE       the call is a statement or the tail of a function with no null/boolean test on the line (reviewed by hand)
  REVIEW          anything else; the executor of the owning batch reads it and decides CONVERT or KEEP, recording the decision
This is a heuristic first pass for the census. Plan 144-01 reads a sample of every class by hand and writes the verdicts to
144-keep-ledger.tsv; the batch plans edit CONVERT-ELVIS and REVIEW-converted sites only.
"""
import re
import sys

ELVIS = re.compile(r"\?:\s*error\s*\(")
WHEN = re.compile(r"(?:^|\s)(?:else|[^\s].*?)\s*->\s*error\s*\(")


def main(argv):
    detail = argv[0]
    prev = {}
    out = []
    cache = {}
    for line in open(detail, encoding="utf-8"):
        loc, kind, text = line.rstrip("\n").split("\t", 2)
        if kind != "error":
            continue
        path, ln = loc.rsplit(":", 1)
        if "/src/test/" not in path and "/src/testFixtures/" not in path or "/resources/" in path:
            continue
        if path not in cache:
            cache[path] = open(path, encoding="utf-8").read().split("\n")
        lines = cache[path]
        i = int(ln) - 1
        before = ""
        for k in range(i - 1, -1, -1):
            if lines[k].strip():
                before = lines[k].rstrip()
                break
        if ELVIS.search(lines[i]) or lines[i].lstrip().startswith("error(") and before.endswith("?:"):
            cls = "CONVERT-ELVIS"
        elif re.search(r"->\s*error\s*\(", lines[i]):
            cls = "KEEP-WHEN"
        elif lines[i].strip().startswith("error(") and not before.endswith(("if", "else")):
            cls = "KEEP-BARE"
        else:
            cls = "REVIEW"
        out.append(f"{loc}\t{cls}\t{lines[i].strip()}")
    print("\n".join(out))


if __name__ == "__main__":
    main(sys.argv[1:])
