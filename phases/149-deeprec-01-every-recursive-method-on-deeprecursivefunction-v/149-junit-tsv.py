#!/usr/bin/env python3
"""JUnit XML results dir -> sorted TSV (class, method, status); diff mode.

Usage:
  python3 -I -B 149-junit-tsv.py dump <results-dir> <out.tsv>
  python3 -I -B 149-junit-tsv.py diff <before.tsv> <after.tsv> [--allow-new-class <ClassName>...]
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET


def dump(results_dir, out_path):
    rows = []
    totals = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
    for path in sorted(glob.glob(os.path.join(results_dir, "TEST-*.xml"))):
        suite = ET.parse(path).getroot()
        for key in totals:
            totals[key] += int(suite.get(key, "0"))
        for case in suite.iter("testcase"):
            if case.find("failure") is not None or case.find("error") is not None:
                status = "failed"
            elif case.find("skipped") is not None:
                status = "skipped"
            else:
                status = "passed"
            rows.append((case.get("classname", ""), case.get("name", ""), status))
    rows.sort()
    seen = {}
    lines = []
    for cls, name, status in rows:
        count = seen.get((cls, name), 0) + 1
        seen[(cls, name)] = count
        shown = name if count == 1 else "%s#%d" % (name, count)
        lines.append("%s\t%s\t%s" % (cls, shown, status))
    lines.sort()
    with open(out_path, "w") as out:
        for line in lines:
            out.write(line + "\n")
    print("tests=%(tests)d failures=%(failures)d errors=%(errors)d skipped=%(skipped)d" % totals)


def load(path):
    result = {}
    with open(path) as handle:
        for line in handle:
            line = line.rstrip("\n")
            if not line:
                continue
            cls, name, status = line.split("\t")
            result[(cls, name)] = status
    return result


def diff(before_path, after_path, allowed):
    before = load(before_path)
    after = load(after_path)
    missing = sorted(k for k in before if k not in after)
    changed = sorted(k for k in before if k in after and before[k] != after[k])
    new = sorted(k for k in after if k not in before)
    bad_new = [k for k in new if k[0] not in allowed and k[0].split(".")[-1] not in allowed]
    for k in missing:
        print("MISSING\t%s\t%s" % k)
    for k in changed:
        print("CHANGED\t%s\t%s\t%s -> %s" % (k + (before[k], after[k])))
    for k in new:
        print("NEW\t%s\t%s%s" % (k + ("" if k not in bad_new else "\t(not allowed)",)))
    return 0 if not missing and not changed and not bad_new else 1


def main(argv):
    if len(argv) >= 4 and argv[1] == "dump":
        dump(argv[2], argv[3])
        return 0
    if len(argv) >= 4 and argv[1] == "diff":
        allowed = set()
        rest = argv[4:]
        if rest and rest[0] == "--allow-new-class":
            allowed = set(rest[1:])
        return diff(argv[2], argv[3], allowed)
    print(__doc__)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv))
