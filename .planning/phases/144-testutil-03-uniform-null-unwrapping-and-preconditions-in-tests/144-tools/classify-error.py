#!/usr/bin/env python3
"""Phase 144 first-pass classification of `error(` sites in test sources.

  classify-error.py <detail.tsv> [--context N]   (detail.tsv is census.py --detail output; run from the repo root)

For every `error` row in a TEST path (src/test, src/testFixtures, no resources) prints
`path:line<TAB>class<TAB>text` where class is:
  CONVERT-ELVIS      the call follows `?:` on its own line or the previous non-blank line ends with `?:` (null unwrap, decision 1)
  CONVERT-WHEN-FAIL  the call is the body of a `when` branch (`else -> error(` or `<pattern> -> error(`): becomes `fail(..)`
  CONVERT-TAIL-FAIL  a statement or the tail of a function (lookup helper, `error("unreachable")`): a domain matcher from the
                     catalogue if its shape fits, otherwise `fail(..)` or `x.shouldNotBeNull()` with `withClue`
  REVIEW             anything else (`if (cond) error(..)`, lambda bodies): the executor reads it and converts it to a matcher on
                     the condition or to `fail(..)`
Every class is converted (amendment 2026-11-11); a site stays only when 144-exception-types.md proves a test observes its exception
type (EXCEPTION-TYPE).
This is a heuristic first pass for the census. Plan 144-01 reads every non-elvis row and a sample of the elvis rows by hand and records the shapes
in 144-matcher-shapes.md; 144-keep-ledger.tsv only receives EXCEPTION-TYPE rows.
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
            cls = "CONVERT-WHEN-FAIL"
        elif lines[i].strip().startswith("error(") and not before.endswith(("if", "else")):
            cls = "CONVERT-TAIL-FAIL"
        else:
            cls = "REVIEW"
        out.append(f"{loc}\t{cls}\t{lines[i].strip()}")
    print("\n".join(out))


if __name__ == "__main__":
    main(sys.argv[1:])
