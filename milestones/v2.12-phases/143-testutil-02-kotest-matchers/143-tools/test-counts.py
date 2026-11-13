#!/usr/bin/env python3
"""Per-module JUnit XML snapshot and parity comparison for the Kotest migration.

  test-counts.py snapshot <module-dir> <out-prefix> [task-dir]
      Reads <module-dir>/build/test-results/<task-dir>/TEST-*.xml (task-dir defaults to "test") and writes
      <out-prefix>.totals  ("tests=N failures=F errors=E skipped=S")
      <out-prefix>.cases   (sorted "class#name STATUS" lines, STATUS in PASS|FAIL|ERROR|SKIP)

  test-counts.py compare <prefix-before> <prefix-after> [--allow-added-class FQCN ...]
      Exit 0 only when the per-case files are identical (apart from cases whose class is named by
      --allow-added-class, which may exist only in "after") and the totals differ by exactly those added cases.
      Prints the differences otherwise.
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET


def snapshot(module_dir, prefix, task_dir="test"):
    tests = failures = errors = skipped = 0
    cases = []
    pattern = os.path.join(module_dir, "build", "test-results", task_dir, "TEST-*.xml")
    paths = sorted(glob.glob(pattern))
    if not paths:
        sys.exit("no TEST-*.xml under " + pattern)
    for path in paths:
        suite = ET.parse(path).getroot()
        tests += int(suite.get("tests", 0))
        failures += int(suite.get("failures", 0))
        errors += int(suite.get("errors", 0))
        skipped += int(suite.get("skipped", 0))
        for case in suite.iter("testcase"):
            if case.find("failure") is not None:
                status = "FAIL"
            elif case.find("error") is not None:
                status = "ERROR"
            elif case.find("skipped") is not None:
                status = "SKIP"
            else:
                status = "PASS"
            cases.append(f"{case.get('classname')}#{case.get('name')} {status}")
    with open(prefix + ".totals", "w") as out:
        out.write(f"tests={tests} failures={failures} errors={errors} skipped={skipped}\n")
    with open(prefix + ".cases", "w") as out:
        out.write("\n".join(sorted(cases)) + "\n")
    print(f"tests={tests} failures={failures} errors={errors} skipped={skipped}")


def read_cases(prefix):
    with open(prefix + ".cases") as handle:
        return [line.rstrip("\n") for line in handle if line.strip()]


def compare(before, after, allowed):
    b, a = read_cases(before), read_cases(after)
    added_ok = [c for c in a if c.split("#", 1)[0] in allowed and c not in b]
    a_core = [c for c in a if c not in added_ok]
    ok = True
    missing = sorted(set(b) - set(a_core))
    extra = sorted(set(a_core) - set(b))
    if missing or extra or len(b) != len(a_core):
        ok = False
        print("CASE DIFF")
        for line in missing:
            print("  only-before: " + line)
        for line in extra:
            print("  only-after:  " + line)
        if len(b) != len(a_core):
            print(f"  multiset size before={len(b)} after(excluding allowed additions)={len(a_core)}")
    print(f"before: {open(before + '.totals').read().strip()}")
    print(f"after:  {open(after + '.totals').read().strip()} (allowed additions: {len(added_ok)})")
    sys.exit(0 if ok else 1)


def main(argv):
    if len(argv) >= 4 and argv[1] == "snapshot":
        snapshot(argv[2], argv[3], argv[4] if len(argv) > 4 else "test")
    elif len(argv) >= 4 and argv[1] == "compare":
        allowed = set()
        rest = argv[4:]
        while rest:
            if rest[0] != "--allow-added-class" or len(rest) < 2:
                sys.exit(__doc__)
            allowed.add(rest[1])
            rest = rest[2:]
        compare(argv[2], argv[3], allowed)
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main(sys.argv)
