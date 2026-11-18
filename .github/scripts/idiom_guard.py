#!/usr/bin/env python3
"""Fails when Kotlin main sources use a guarded idiom more often than the allowlist permits.

The allowlist holds one `module:file:lens:count` line per file and lens, where `file` is the path below
`src/main/kotlin`. A count may only shrink: a higher count, or a hit with no allowlist line, fails.
Exit status: 0 clean, 1 regression found, 2 usage error.
"""
import argparse
import importlib.util
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("kotlin_census", os.path.join(HERE, "kotlin_census.py"))
census = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(census)

CENSUS_LENSES = ("bang_bang", "else_error")
EXTRA_PATTERNS = {
    "string_internal_name_param": re.compile(r"\b(?:internalName|descriptor)\s*:\s*String\b(?!\?)"),
}
GUARD_LENSES = (*CENSUS_LENSES, *EXTRA_PATTERNS)


def guard_counts(source):
    counts = census.count_lenses(source)
    result = {lens: counts[lens] for lens in CENSUS_LENSES}
    text = census.strip(source)
    for lens, pattern in EXTRA_PATTERNS.items():
        result[lens] = len(pattern.findall(text))
    return result


def scan(root):
    """Maps (module, file, lens) to the number of hits, omitting zero counts."""
    hits = {}
    for module in sorted(set(census.modules(root))):
        base = os.path.join(root, module, "src", "main", "kotlin")
        for path in census.kotlin_files(base):
            with open(path, encoding="utf-8") as handle:
                source = handle.read()
            relative = os.path.relpath(path, base).replace(os.sep, "/")
            for lens, count in guard_counts(source).items():
                if count:
                    hits[(module, relative, lens)] = count
    return hits


class UsageError(Exception):
    pass


def read_allowlist(path):
    allowed = {}
    with open(path, encoding="utf-8") as handle:
        for number, raw in enumerate(handle, start=1):
            line = raw.strip()
            if not line or line.startswith("#"):
                continue
            parts = line.rsplit(":", 3)
            if len(parts) != 4 or not parts[3].isdigit():
                raise UsageError(f"{path}:{number}: expected module:file:lens:count, got '{line}'")
            module, file, lens, count = parts
            if lens not in GUARD_LENSES:
                raise UsageError(f"{path}:{number}: unknown lens '{lens}' (known: {', '.join(GUARD_LENSES)})")
            allowed[(module, file, lens)] = int(count)
    return allowed


def violations(hits, allowed):
    found = []
    for key in sorted(hits):
        limit = allowed.get(key, 0)
        if hits[key] > limit:
            module, file, lens = key
            found.append(f"{module}:{file}: {lens} {hits[key]} > allowed {limit}")
    return found


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", default=os.getcwd())
    parser.add_argument("--allowlist")
    parser.add_argument("--generate", action="store_true", help="print the current counts as allowlist lines")
    args = parser.parse_args()
    hits = scan(args.root)
    if args.generate:
        for (module, file, lens), count in sorted(hits.items()):
            print(f"{module}:{file}:{lens}:{count}")
        return 0
    if not args.allowlist:
        print("--allowlist is required unless --generate is given", file=sys.stderr)
        return 2
    try:
        allowed = read_allowlist(args.allowlist)
    except UsageError as error:
        print(error, file=sys.stderr)
        return 2
    found = violations(hits, allowed)
    for line in found:
        print(line, file=sys.stderr)
    if found:
        print(
            "Idiom guard failed: use the typed alternative, or (only with review) raise the allowlist entry.",
            file=sys.stderr,
        )
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
