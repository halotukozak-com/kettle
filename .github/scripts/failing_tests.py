"""List failing test cases (JUnit XML) and FAILED Gradle tasks (log) for a CI run.

Usage: python3 -I failing_tests.py <workspace root> <gradle log path>
"""
import glob
import os
import re
import sys
import xml.etree.ElementTree as ET


def module_of(path, root):
    rel = os.path.relpath(path, root)
    return rel.split(os.sep)[0]


def first_line(text, limit=160):
    for line in (text or "").splitlines():
        if line.strip():
            return line.strip()[:limit]
    return ""


def main():
    root, log = sys.argv[1], sys.argv[2]
    totals = {}
    failures = []
    pattern = os.path.join(root, "**", "build", "test-results", "test", "*.xml")
    for path in sorted(glob.glob(pattern, recursive=True)):
        module = module_of(path, root)
        tot = totals.setdefault(module, [0, 0, 0, 0])
        for case in ET.parse(path).getroot().iter("testcase"):
            tot[0] += 1
            problem = None
            for kind in ("failure", "error"):
                node = case.find(kind)
                if node is not None:
                    problem = node
                    tot[1 if kind == "failure" else 2] += 1
                    break
            if case.find("skipped") is not None:
                tot[3] += 1
            if problem is not None:
                kind = problem.get("type") or "unknown"
                msg = first_line(problem.get("message") or problem.text)
                failures.append(f"{module} | {case.get('classname')}#{case.get('name')} | {kind}: {msg}")
    print("FAILING TESTS")
    for line in failures:
        print(line)
    print()
    print("FAILED TASKS")
    if os.path.exists(log):
        with open(log, errors="replace") as fh:
            for line in fh:
                if re.match(r"> Task :\S+ FAILED", line):
                    print(line.rstrip())
    print()
    print("TOTALS (module | tests | failures | errors | skipped)")
    for module, (t, f, e, s) in sorted(totals.items()):
        print(f"{module} | {t} | {f} | {e} | {s}")


main()
