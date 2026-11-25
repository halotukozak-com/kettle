"""Fails the build on a malformed upstream pin.

A gap that waits on an upstream fix is a `KNOWN-GAP-UPSTREAM: <reason>; flips when <condition>; <url>` comment in a
.kt/.scala file, or a `knownGapUpstreamReason=` key in a fixture setup.properties. It must say when it flips and name the
upstream issue or pull request URL.
"""

import os
import re
import subprocess
import sys

SOURCE_SUFFIXES = (".kt", ".scala")
UPSTREAM_MARKER = re.compile(r"KNOWN-GAP-UPSTREAM:(.*)")
UPSTREAM_FIXTURE_KEY = re.compile(r"^knownGapUpstreamReason=(.*)$")
UPSTREAM_URL = re.compile(r"https://github\.com/[\w.-]+/[\w.-]+/(issues|pull)/\d+")
FLIPS_WHEN = "; flips when "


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


def find_reason(line, is_source, is_fixture):
    if is_source and (match := UPSTREAM_MARKER.search(line)):
        return match.group(1).strip()
    if is_fixture and (match := UPSTREAM_FIXTURE_KEY.match(line)):
        return match.group(1).strip()
    return None


def scan(root):
    violations = []
    for path in tracked_files(root):
        is_source = path.endswith(SOURCE_SUFFIXES)
        is_fixture = os.path.basename(path) == "setup.properties"
        if not (is_source or is_fixture):
            continue
        for index, line in enumerate(read_lines(root, path)):
            reason = find_reason(line, is_source, is_fixture)
            if reason is None:
                continue
            number = index + 1
            if FLIPS_WHEN not in reason:
                violations.append(f"{path}:{number}: upstream pin must read '<reason>{FLIPS_WHEN}<condition>; <url>'")
            if not UPSTREAM_URL.search(reason):
                violations.append(
                    f"{path}:{number}: upstream pin must name an upstream issue URL (https://github.com/<org>/<repo>/issues/<n>)"
                )
    return violations


def main(root="."):
    violations = scan(root)
    for violation in violations:
        print(violation, file=sys.stderr)
    return 1 if violations else 0


if __name__ == "__main__":
    sys.exit(main())
