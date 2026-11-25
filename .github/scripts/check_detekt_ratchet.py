"""Fails the build when the detekt baselines grow or when config/detekt/ratchet.json is stale high.

detekt neither fails on a stale baseline entry nor stops a new entry from being added, so the number of baseline
entries per source set and rule is pinned in config/detekt/ratchet.json as `{"<module>/<sourceSet>": {"<rule>": n}}`.
Counts may only go down: after fixing a baselined finding, delete its baseline entry and lower the ratchet.
"""

import glob
import json
import os
import re
import sys
import xml.etree.ElementTree as ET
from collections import Counter

RATCHET_FILE = "config/detekt/ratchet.json"
BASELINE_NAME = re.compile(r"detekt-baseline-(?P<source_set>.+)\.xml$")


def baseline_key(root, path):
    relative = os.path.relpath(path, root).replace(os.sep, "/")
    module = relative.split("/", 1)[0]
    return f"{module}/{BASELINE_NAME.search(path).group('source_set')}"


def count_rules(path):
    """Baseline entries per rule id, the rule id being the part of each ID before the first colon."""
    counts = Counter()
    for element in ET.parse(path).getroot().iter("ID"):
        counts[(element.text or "").split(":", 1)[0].strip()] += 1
    return counts


def collect(root, errors):
    counts = {}
    for path in sorted(glob.glob(os.path.join(root, "*", "detekt-baseline-*.xml"))):
        try:
            counts[baseline_key(root, path)] = count_rules(path)
        except ET.ParseError as error:
            errors.append(f"{os.path.relpath(path, root)} is not valid XML: {error}")
    return counts


def read_ratchet(root, errors):
    try:
        with open(os.path.join(root, RATCHET_FILE), encoding="utf-8") as handle:
            return json.load(handle)
    except (OSError, ValueError) as error:
        errors.append(f"{RATCHET_FILE} cannot be read: {error}")
        return None


def compare(actual, ratchet, errors):
    for key in sorted(set(actual) | set(ratchet)):
        if key not in actual:
            errors.append(f"{RATCHET_FILE} lists {key} but there is no baseline for it; remove the entry")
            continue
        pinned = ratchet.get(key)
        if pinned is None:
            errors.append(f"{key} has a baseline that {RATCHET_FILE} does not list; new findings must be fixed, not baselined")
            continue
        for rule in sorted(set(actual[key]) | set(pinned)):
            have, allowed = actual[key].get(rule, 0), pinned.get(rule, 0)
            if have > allowed:
                errors.append(f"{key}: {rule} has {have} baseline entries, the ratchet allows {allowed}; fix the finding instead of baselining it")
            elif have < allowed:
                errors.append(f"{key}: {rule} has {have} baseline entries, the ratchet says {allowed}: lower {RATCHET_FILE} and set {rule} to {have}")


def main(root="."):
    errors = []
    actual = collect(root, errors)
    ratchet = read_ratchet(root, errors)
    if ratchet is not None and not errors:
        compare(actual, ratchet, errors)
    for error in errors:
        print(error, file=sys.stderr)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
