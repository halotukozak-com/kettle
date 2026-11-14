"""Fails the build on an unmarked pin or @Disabled test and on any growth of the pin count.

A pin is a `KNOWN-GAP: <reason>; flips when <condition>` comment in a .kt/.scala file or a `knownGapReason=` key in a
fixture setup.properties. The count may only go down: .github/known-gaps-budget.txt holds the ceiling.
"""

import os
import re
import subprocess
import sys

BUDGET_FILE = ".github/known-gaps-budget.txt"
SOURCE_SUFFIXES = (".kt", ".scala")
MARKER = re.compile(r"KNOWN-GAP:(.*)")
FIXTURE_KEY = re.compile(r"^knownGapReason=(.*)$")
DISABLED = re.compile(r"^\s*@(Disabled|Ignore)\b")
ANNOTATION = re.compile(r"^\s*@")
MARKER_COMMENT = re.compile(r"^\s*//\s*KNOWN-GAP:")
FLIPS_WHEN = "; flips when "

# Disabled spike tests that belong to a tracked backlog item, with the reason they are exempt.
SPIKE_DIR = "kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle/spike/"
SPIKE_REASON = "backlog 999.4 (spike tests, v0.29)"
SPIKE_TESTS = [
    "KettleDoctorCrossToolTest",
    "MillClasspathOverrideProbeTest",
    "SbtBspExportProbeTest",
    "SbtHostileNeighborProbeTest",
    "SbtMajorVersionSplitProbeTest",
    "SbtPluginArrowValidationTest",
    "SbtPluginCacheNoOpTest",
    "SbtPluginHostileNeighborTest",
    "SbtPluginPurityTest",
    "SbtPluginSubstitutionTest",
    "SbtToolClasspathIsolationProbeTest",
    "SbtZincRecompileSetProbeTest",
    "ScalaCliExportMillTest",
    "ScalaCliExportSbtTest",
    "ShadowMavenRepoProbeTest",
    "SpikeHarnessSmokeTest",
]
SPIKE_ALLOW_LIST = {f"{SPIKE_DIR}{name}.kt": SPIKE_REASON for name in SPIKE_TESTS}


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


def scan(root, allow_list):
    """Returns (pins, violations); every pin is (path, line, reason)."""
    pins, violations = [], []
    for path in tracked_files(root):
        is_source = path.endswith(SOURCE_SUFFIXES)
        is_fixture = os.path.basename(path) == "setup.properties"
        if not (is_source or is_fixture):
            continue
        lines = read_lines(root, path)
        for index, line in enumerate(lines):
            number = index + 1
            reason = None
            if is_source and (match := MARKER.search(line)):
                reason = match.group(1).strip()
            elif is_fixture and (match := FIXTURE_KEY.match(line)):
                reason = match.group(1).strip()
            if reason is not None:
                pins.append((path, number, reason))
                if FLIPS_WHEN not in reason:
                    violations.append(f"{path}:{number}: pin must read '<reason>{FLIPS_WHEN}<condition>'")
            if is_source and DISABLED.match(line) and path not in allow_list and not has_marker_above(lines, index):
                violations.append(
                    f"{path}:{number}: @Disabled/@Ignore needs a '// KNOWN-GAP: <reason>{FLIPS_WHEN}<condition>' comment above it"
                )
    return pins, violations


def read_budget(root):
    try:
        with open(os.path.join(root, BUDGET_FILE), encoding="utf-8") as handle:
            return int(handle.read().strip())
    except (OSError, ValueError):
        return None


def main(root=".", allow_list=None):
    if allow_list is None:
        allow_list = SPIKE_ALLOW_LIST
    pins, violations = scan(root, allow_list)
    tracked = set(tracked_files(root))
    for path, reason in allow_list.items():
        if path not in tracked:
            violations.append(f"allow-list entry {path} ({reason}) no longer exists; remove it")
    budget = read_budget(root)
    if budget is None:
        violations.append(f"{BUDGET_FILE} is missing or does not hold a single integer")
    elif len(pins) > budget:
        violations.append(f"{len(pins)} known gaps exceed the budget of {budget} in {BUDGET_FILE}; the count may only go down")
    elif len(pins) < budget:
        print(f"{len(pins)} known gaps, budget is {budget}: lower {BUDGET_FILE} to {len(pins)}")
    for violation in violations:
        print(violation, file=sys.stderr)
    return 1 if violations else 0


if __name__ == "__main__":
    sys.exit(main())
