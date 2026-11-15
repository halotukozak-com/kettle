"""Fails the build on an unjustified suppress and on any growth of the suppress count.

A suppress is `@Suppress(...)`, `@file:Suppress(...)` or `@nowarn(...)` in a tracked .kt/.kts/.scala/.sbt file; a
multi-rule `@Suppress("a", "b")` counts once per rule. Each one needs a comment with text on the same line or on the
nearest non-annotation line above it, saying why the suppress has to stay. Legacy exceptions live in
.github/suppress-allowlist.txt as `path:rule<TAB>reason`. The count may only go down: .github/suppress-budget.txt
holds the ceiling.
"""

import os
import re
import subprocess
import sys

BUDGET_FILE = ".github/suppress-budget.txt"
ALLOW_LIST_FILE = ".github/suppress-allowlist.txt"
SOURCE_SUFFIXES = (".kt", ".kts", ".scala", ".sbt")
SUPPRESS = re.compile(r"@(?:file:)?Suppress\b\s*\(?")
NOWARN = re.compile(r"@nowarn\b")
STRING_LITERAL = re.compile(r'"([^"]*)"')
COMMENT_START = ("//", "/*", "*")
ANNOTATION = re.compile(r"^\s*@")
TRAILING_COMMENT = re.compile(r"(?://|/\*)\s*\S")
COMMENT_ABOVE = re.compile(r"^\s*(?://+\s*\S|/\*+\s*\S|\*+\s*\S|.*\S\s*\*/\s*$)")

# Vendored third-party sources kept byte-identical, and the feature showcase, which is example code mirroring Kotlin
# features rather than Kettle code.
EXCLUDED_PREFIXES = (
    "kettle-compiler-plugin/src/test/resources/arrow/",
    "examples/feature-showcase/",
)


def tracked_files(root):
    result = subprocess.run(["git", "ls-files", "-z"], cwd=root, check=True, capture_output=True, text=True)
    return [path for path in result.stdout.split("\0") if path]


def read_lines(root, path):
    try:
        with open(os.path.join(root, path), encoding="utf-8") as handle:
            return handle.read().splitlines()
    except (OSError, UnicodeDecodeError):
        return []


def is_suppress(line):
    if line.lstrip().startswith(COMMENT_START):
        return False
    return SUPPRESS.search(line) is not None or NOWARN.search(line) is not None


def is_justified(lines, index):
    """True when the suppress at `index` has a comment with text on its line or right above its annotation block."""
    match = SUPPRESS.search(lines[index]) or NOWARN.search(lines[index])
    if TRAILING_COMMENT.search(lines[index][match.end():]):
        return True
    cursor = index - 1
    while cursor >= 0 and ANNOTATION.match(lines[cursor]):
        cursor -= 1
    return cursor >= 0 and COMMENT_ABOVE.match(lines[cursor]) is not None


def rules_of(lines, index):
    """Rule names named by the suppress at `index`; a call that spans lines is read up to its closing paren."""
    if NOWARN.search(lines[index]):
        return ["nowarn"]
    text = lines[index][SUPPRESS.search(lines[index]).start():]
    cursor = index
    while ")" not in text and cursor + 1 < len(lines):
        cursor += 1
        text += " " + lines[cursor]
    return STRING_LITERAL.findall(text.split(")")[0]) or ["Suppress"]


def scan(root):
    """Returns every suppress as (path, line number, rule, justified)."""
    suppresses = []
    for path in tracked_files(root):
        if not path.endswith(SOURCE_SUFFIXES) or path.startswith(EXCLUDED_PREFIXES):
            continue
        lines = read_lines(root, path)
        for index, line in enumerate(lines):
            if is_suppress(line):
                justified = is_justified(lines, index)
                for rule in rules_of(lines, index):
                    suppresses.append((path, index + 1, rule, justified))
    return suppresses


def read_allow_list(root):
    entries = {}
    try:
        with open(os.path.join(root, ALLOW_LIST_FILE), encoding="utf-8") as handle:
            for line in handle.read().splitlines():
                key, _, reason = line.partition("\t")
                if key.strip() and not key.startswith("#"):
                    entries[key.strip()] = reason.strip()
    except OSError:
        pass
    return entries


def read_budget(root):
    try:
        with open(os.path.join(root, BUDGET_FILE), encoding="utf-8") as handle:
            return int(handle.read().strip())
    except (OSError, ValueError):
        return None


def main(root="."):
    suppresses = scan(root)
    allow_list = read_allow_list(root)
    violations = []
    matched = set()
    for path, number, rule, justified in suppresses:
        key = f"{path}:{rule}"
        if key in allow_list:
            matched.add(key)
        elif not justified:
            violations.append(f"{path}:{number}: suppress of {rule} needs a comment saying why it has to stay")
    for key, reason in allow_list.items():
        if key not in matched:
            violations.append(f"allow-list entry {key} ({reason}) matches no suppress; remove it")
    budget = read_budget(root)
    count = len(suppresses)
    if budget is None:
        violations.append(f"{BUDGET_FILE} is missing or does not hold a single integer")
    elif count > budget:
        violations.append(f"{count} suppresses exceed the budget of {budget} in {BUDGET_FILE}; the count may only go down")
    elif count < budget:
        violations.append(f"{count} suppresses, budget is {budget}: lower {BUDGET_FILE} to {count}")
    for violation in violations:
        print(violation, file=sys.stderr)
    return 1 if violations else 0


if __name__ == "__main__":
    sys.exit(main())
