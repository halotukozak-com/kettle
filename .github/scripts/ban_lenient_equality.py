"""Fails the build on a Kotlin file that imports kotest's lenient `shouldBe` or `shouldNotBe`.

`shouldBe` infers its type parameter as `Any?`, so comparing a value class with a raw String compiles and fails only at
runtime. `io.kotest.matchers.equals.shouldEqual` and `shouldNotEqual` carry @OnlyInputTypes and reject the mismatch at
compile time. A file that has to keep the lenient form is listed in .github/lenient-equality-allowlist.txt as
`path<TAB>reason`; an entry whose file no longer imports it must be removed.
"""

import os
import re
import subprocess
import sys

ALLOW_LIST_FILE = ".github/lenient-equality-allowlist.txt"
BANNED_IMPORT = re.compile(r"^import\s+io\.kotest\.matchers\.(shouldBe|shouldNotBe|\*)(?:\s+as\s+\w+)?\s*$")
REPLACEMENT = {"shouldBe": "shouldEqual", "shouldNotBe": "shouldNotEqual", "*": "shouldEqual/shouldNotEqual"}


def tracked_files(root):
    result = subprocess.run(["git", "ls-files", "-z"], cwd=root, check=True, capture_output=True, text=True)
    return [path for path in result.stdout.split("\0") if path.endswith(".kt")]


def read_lines(root, path):
    try:
        with open(os.path.join(root, path), encoding="utf-8") as handle:
            return handle.read().splitlines()
    except (OSError, UnicodeDecodeError):
        return []


def scan(root):
    """Returns every banned import as (path, line number, name imported)."""
    found = []
    for path in tracked_files(root):
        for index, line in enumerate(read_lines(root, path)):
            match = BANNED_IMPORT.match(line)
            if match:
                found.append((path, index + 1, match.group(1)))
    return found


def read_allow_list(root):
    """Returns {path: reason}; an entry with no reason is kept with an empty reason so main() can reject it."""
    entries = {}
    try:
        with open(os.path.join(root, ALLOW_LIST_FILE), encoding="utf-8") as handle:
            for line in handle.read().splitlines():
                path, _, reason = line.partition("\t")
                if path.strip() and not path.startswith("#"):
                    entries[path.strip()] = reason.strip()
    except OSError:
        pass
    return entries


def main(root="."):
    allow_list = read_allow_list(root)
    violations = []
    used = set()
    for path, number, name in scan(root):
        if path in allow_list:
            used.add(path)
        else:
            violations.append(
                f"{path}:{number}: imports the lenient {name}; use {REPLACEMENT[name]} from io.kotest.matchers.equals"
            )
    for path, reason in allow_list.items():
        if path not in used:
            violations.append(f"allow-list entry {path} matches no lenient import; remove it")
        elif not reason:
            violations.append(f"allow-list entry {path} needs a reason after a tab")
    for violation in violations:
        print(violation, file=sys.stderr)
    return 1 if violations else 0


if __name__ == "__main__":
    sys.exit(main())
