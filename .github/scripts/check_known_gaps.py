"""Fails the build on an unmarked pin or @Disabled test and on any growth of the pin count.

A pin is a `KNOWN-GAP: <reason>; flips when <condition>` comment in a .kt/.scala file or a `knownGapReason=` key in a
fixture setup.properties. The count may only go down: .github/known-gaps-budget.txt holds the ceiling.

A gap that waits on an upstream fix is counted separately: a `KNOWN-GAP-UPSTREAM: <reason>; flips when <condition>; <url>`
comment, or a `knownGapUpstreamReason=` fixture key, must name the upstream issue URL, and its own ceiling lives in
.github/known-gaps-upstream-budget.txt.
"""

import os
import re
import subprocess
import sys

BUDGET_FILE = ".github/known-gaps-budget.txt"
UPSTREAM_BUDGET_FILE = ".github/known-gaps-upstream-budget.txt"
SOURCE_SUFFIXES = (".kt", ".scala")
MARKER = re.compile(r"KNOWN-GAP:(.*)")
UPSTREAM_MARKER = re.compile(r"KNOWN-GAP-UPSTREAM:(.*)")
FIXTURE_KEY = re.compile(r"^knownGapReason=(.*)$")
UPSTREAM_FIXTURE_KEY = re.compile(r"^knownGapUpstreamReason=(.*)$")
UPSTREAM_URL = re.compile(r"https://github\.com/[\w.-]+/[\w.-]+/(issues|pull)/\d+")
DISABLED = re.compile(r"^\s*@(Disabled|Ignore)\b")
ANNOTATION = re.compile(r"^\s*@")
MARKER_COMMENT = re.compile(r"^\s*//\s*KNOWN-GAP(-UPSTREAM)?:")
FLIPS_WHEN = "; flips when "

# Files whose @Disabled/@Ignore tests are exempt from the marker rule, mapped to the reason. Empty today.
ALLOW_LIST = {}


def tracked_files(root):
    result = subprocess.run(
        ["git", "ls-files", "-z"], cwd=root, check=True, capture_output=True, text=True
    )
    return [path for path in result.stdout.split("\0") if path]


def read_lines(root, path):
    try:
        with open(os.path.join(root, path), encoding="utf-8") as handle:
            return handle.read().splitlines()
    except (OSError, UnicodeDecodeError):
        return []


def has_marker_above(lines, index):
    """True when the nearest line above the annotation block at `index` is a KNOWN-GAP comment."""
    cursor = index - 1
    while cursor >= 0 and ANNOTATION.match(lines[cursor]):
        cursor -= 1
    return cursor >= 0 and MARKER_COMMENT.match(lines[cursor]) is not None


def find_reasons(line, is_source, is_fixture):
    """Returns (reason, upstream_reason) found on `line`; at most one is not None."""
    if is_source and (match := UPSTREAM_MARKER.search(line)):
        return None, match.group(1).strip()
    if is_source and (match := MARKER.search(line)):
        return match.group(1).strip(), None
    if is_fixture and (match := UPSTREAM_FIXTURE_KEY.match(line)):
        return None, match.group(1).strip()
    if is_fixture and (match := FIXTURE_KEY.match(line)):
        return match.group(1).strip(), None
    return None, None


def scan(root, allow_list):
    """Returns (pins, upstream_pins, violations, disabled_paths); every pin is (path, line, reason)."""
    pins, upstream_pins, violations, disabled_paths = [], [], [], set()
    for path in tracked_files(root):
        is_source = path.endswith(SOURCE_SUFFIXES)
        is_fixture = os.path.basename(path) == "setup.properties"
        if not (is_source or is_fixture):
            continue
        lines = read_lines(root, path)
        for index, line in enumerate(lines):
            number = index + 1
            reason, upstream_reason = find_reasons(line, is_source, is_fixture)
            if reason is not None:
                pins.append((path, number, reason))
                if FLIPS_WHEN not in reason:
                    violations.append(f"{path}:{number}: pin must read '<reason>{FLIPS_WHEN}<condition>'")
            if upstream_reason is not None:
                upstream_pins.append((path, number, upstream_reason))
                if FLIPS_WHEN not in upstream_reason:
                    violations.append(f"{path}:{number}: upstream pin must read '<reason>{FLIPS_WHEN}<condition>; <url>'")
                if not UPSTREAM_URL.search(upstream_reason):
                    violations.append(
                        f"{path}:{number}: upstream pin must name an upstream issue URL (https://github.com/<org>/<repo>/issues/<n>)"
                    )
            if is_source and DISABLED.match(line):
                disabled_paths.add(path)
            if is_source and DISABLED.match(line) and path not in allow_list and not has_marker_above(lines, index):
                violations.append(
                    f"{path}:{number}: @Disabled/@Ignore needs a '// KNOWN-GAP: <reason>{FLIPS_WHEN}<condition>' comment above it"
                )
    return pins, upstream_pins, violations, disabled_paths


def read_budget(root, budget_file):
    try:
        with open(os.path.join(root, budget_file), encoding="utf-8") as handle:
            return int(handle.read().strip())
    except (OSError, ValueError):
        return None


def check_budget(violations, label, count, budget, budget_file):
    if budget is None:
        violations.append(f"{budget_file} is missing or does not hold a single integer")
    elif count > budget:
        violations.append(f"{count} {label} exceed the budget of {budget} in {budget_file}; the count may only go down")
    elif count < budget:
        violations.append(f"{count} {label}, budget is {budget}: lower {budget_file} to {count}")


def main(root=".", allow_list=None):
    if allow_list is None:
        allow_list = ALLOW_LIST
    pins, upstream_pins, violations, disabled_paths = scan(root, allow_list)
    tracked = set(tracked_files(root))
    for path, reason in allow_list.items():
        if path not in tracked:
            violations.append(f"allow-list entry {path} ({reason}) no longer exists; remove it")
        elif path not in disabled_paths:
            violations.append(f"allow-list entry {path} ({reason}) has no @Disabled/@Ignore left; remove it")
    check_budget(violations, "known gaps", len(pins), read_budget(root, BUDGET_FILE), BUDGET_FILE)
    check_budget(
        violations,
        "upstream known gaps",
        len(upstream_pins),
        read_budget(root, UPSTREAM_BUDGET_FILE),
        UPSTREAM_BUDGET_FILE,
    )
    for violation in violations:
        print(violation, file=sys.stderr)
    return 1 if violations else 0


if __name__ == "__main__":
    sys.exit(main())
