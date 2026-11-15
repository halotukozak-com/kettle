"""Counts SKIPPED test cases in JUnit XML and classifies each as by-design or unexplained.

Usage: python3 -I skipped_tests.py <root> [--leg NAME] [--json OUT] [--summary OUT] [--fail-on-unexplained]

A skip is by-design when its message starts with "not applicable on"; every other skip is unexplained.
Each distinct (class, test name) is one record that lists every leg it was skipped on. A leg is --leg when
given, otherwise the Gradle test task directory the XML sits in (test, testKt19, ...).
"""
import argparse
import json
import os
import sys
import xml.etree.ElementTree as ET

BY_DESIGN_PREFIX = "not applicable on"
ASSUMPTION_PREFIX = "org.opentest4j.TestAbortedException: Assumption failed: "
BY_DESIGN = "by-design"
UNEXPLAINED = "unexplained"


def result_files(root):
    for directory, _, names in os.walk(root):
        parts = directory.split(os.sep)
        if "test-results" not in parts:
            continue
        task_index = parts.index("test-results") + 1
        task = parts[task_index] if task_index < len(parts) else ""
        for name in sorted(names):
            if name.endswith(".xml"):
                yield os.path.join(directory, name), task


def collect(root, leg=None):
    records = {}
    malformed = []
    for path, task in sorted(result_files(root)):
        try:
            tree = ET.parse(path)
        except ET.ParseError as e:
            malformed.append(f"{os.path.relpath(path, root)}: {e}")
            continue
        for case in tree.iter("testcase"):
            skip = case.find("skipped")
            if skip is None:
                continue
            key = (case.get("classname", ""), case.get("name", ""))
            reason = skip.get("message") or ""
            kind = BY_DESIGN if reason.removeprefix(ASSUMPTION_PREFIX).startswith(BY_DESIGN_PREFIX) else UNEXPLAINED
            record = records.setdefault(
                key, {"class": key[0], "name": key[1], "reason": reason, "kind": kind, "legs": []})
            label = leg or task
            if label not in record["legs"]:
                record["legs"].append(label)
    tests = sorted(records.values(), key=lambda r: (r["kind"], r["class"], r["name"]))
    for t in tests:
        t["legs"].sort()
    return {
        "total": len(tests),
        "unexplained": sum(t["kind"] == UNEXPLAINED for t in tests),
        "by_design": sum(t["kind"] == BY_DESIGN for t in tests),
        "tests": tests,
        "malformed": malformed,
    }


def cell(text):
    return text.replace("|", "\\|").replace("\n", " ")


def summary(result):
    lines = [
        "### Skipped tests",
        "",
        f"total {result['total']}, unexplained {result['unexplained']}, by design {result['by_design']}",
        "",
    ]
    if result["tests"]:
        lines += ["| Kind | Class | Test | Reason | Legs |", "|---|---|---|---|---|"]
        for t in result["tests"]:
            lines.append(
                f"| {t['kind']} | {cell(t['class'])} | {cell(t['name'])} | {cell(t['reason'])} | {', '.join(t['legs'])} |")
        lines.append("")
    for m in result["malformed"]:
        lines.append(f"Malformed report: {cell(m)}")
    return "\n".join(lines) + "\n"


def main(argv=None):
    parser = argparse.ArgumentParser()
    parser.add_argument("root")
    parser.add_argument("--leg")
    parser.add_argument("--json")
    parser.add_argument("--summary")
    parser.add_argument("--fail-on-unexplained", action="store_true")
    args = parser.parse_args(argv)
    result = collect(args.root, args.leg)
    if args.json:
        with open(args.json, "w", encoding="utf-8") as f:
            json.dump(result, f, indent=2)
    text = summary(result)
    if args.summary:
        with open(args.summary, "a", encoding="utf-8") as f:
            f.write(text)
    print(text)
    return 1 if args.fail_on_unexplained and result["unexplained"] else 0


if __name__ == "__main__":
    sys.exit(main())
