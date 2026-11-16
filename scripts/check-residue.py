#!/usr/bin/env python3
"""Find planning and workflow residue in tracked files.

Modes:
  --census  print a TSV with one row per hit (allowed hits included)
  --check   exit 1 when any hit remains outside the allow-list

Reads only tracked files and never anything under .planning.
Allowed places live in scripts/residue-allowlist.txt.
"""
import argparse
import fnmatch
import re
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

SCRIPTS_DIR = Path(__file__).resolve().parent
DEFAULT_ALLOWLIST = SCRIPTS_DIR / "residue-allowlist.txt"

SELF_FILES = {
    "scripts/check-residue.py",
    "scripts/test_check_residue.py",
    "scripts/residue-allowlist.txt",
}

PATTERNS = [
    ("phase", re.compile(r"Phase \d+(?:\.\d+)?")),
    ("milestone-old-v1-v2", re.compile(r"\bv[12]\.\d+\b")),
    ("milestone-v0", re.compile(r"\bv0\.\d+\b")),
    ("requirement-id", re.compile(r"\b[A-Z]{3,}(?:-[A-Z]+)?-\d{2}\b")),
    ("rule-id", re.compile(r"\b[Rr]ule [A-Z]{1,3}-?\d+\b")),
    (
        "planning-path",
        re.compile(r"\.planning/\S*|\.planning\b|\b(?:ROADMAP|STATE|REQUIREMENTS|PROJECT|SUMMARY)\.md\b"),
    ),
    ("gsd-word", re.compile(r"\bGSD\b")),
]

URL = re.compile(r"https?://\S+")
CODE_EXT = {".kt", ".java", ".scala", ".sc"}
DOC_EXT = {".md", ".txt", ".adoc", ".rst"}
COMMENT_PREFIX = re.compile(r"^\s*(?:///?|/\*+|\*+/?|#+|--|<!--)\s*")
TEST_NAME = re.compile(r"\bfun\s+`[^`]*`|\b(?:test|it|describe|should)\s*\(\s*\"|@DisplayName")
DOCS_WAIT = "waits-166-167"


@dataclass(frozen=True)
class Allow:
    glob: str
    regex: re.Pattern
    reason: str


@dataclass(frozen=True)
class Exclude:
    glob: str
    regex: re.Pattern
    reason: str


@dataclass(frozen=True)
class AllowList:
    allows: tuple = ()
    excludes: tuple = ()


@dataclass(frozen=True)
class Hit:
    path: str
    line: int
    kind: str
    context: str
    allowed: bool
    wait: str
    text: str
    action: str


def parse_allowlist(text):
    allows, excludes = [], []
    for number, raw in enumerate(text.splitlines(), 1):
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("ALLOW "):
            parts = line.split(None, 3)
            if len(parts) < 4:
                raise ValueError(f"allow-list line {number}: expected ALLOW <glob> <regex> <reason>")
            allows.append(Allow(parts[1], re.compile(parts[2]), parts[3]))
        elif line.startswith("EXCLUDE "):
            parts = line.split(None, 2)
            if len(parts) < 3 or ":" not in parts[1]:
                raise ValueError(f"allow-list line {number}: expected EXCLUDE <glob>:<regex> <reason>")
            glob, regex = parts[1].split(":", 1)
            excludes.append(Exclude(glob, re.compile(regex), parts[2]))
        else:
            raise ValueError(f"allow-list line {number}: unknown rule")
    return AllowList(tuple(allows), tuple(excludes))


def context_of(path):
    name = path.rsplit("/", 1)[-1]
    suffix = Path(name).suffix
    if suffix in CODE_EXT:
        return "in-code"
    if path.startswith(".github/") and suffix in {".yml", ".yaml"}:
        return "in-ci"
    if suffix in DOC_EXT:
        return "in-doc"
    return "in-build"


def overlaps(span, other):
    return span[0] < other[1] and other[0] < span[1]


def is_allowed(path, line, span, allowlist):
    if any(overlaps(span, m.span()) for m in URL.finditer(line)):
        return True
    for allow in allowlist.allows:
        if fnmatch.fnmatchcase(path, allow.glob):
            if any(overlaps(span, m.span()) for m in allow.regex.finditer(line)):
                return True
    return False


def is_excluded(path, line, span, allowlist):
    for exclude in allowlist.excludes:
        if fnmatch.fnmatchcase(path, exclude.glob):
            if any(overlaps(span, m.span()) for m in exclude.regex.finditer(line)):
                return True
    return False


def choose_action(context, line, spans):
    if context == "in-code" and TEST_NAME.search(line):
        return "rename-test"
    rest = line
    for start, end in sorted(spans, reverse=True):
        rest = rest[:start] + rest[end:]
    rest = COMMENT_PREFIX.sub("", rest)
    words = re.findall(r"[A-Za-z]{2,}", rest)
    if COMMENT_PREFIX.match(line) and len(words) <= 2:
        return "delete"
    return "reword"


def scan_text(path, lines, allowlist):
    context = context_of(path)
    wait = DOCS_WAIT if path.startswith("docs/") else ""
    hits = []
    for number, line in enumerate(lines, 1):
        found = []
        for kind, pattern in PATTERNS:
            for match in pattern.finditer(line):
                if not is_excluded(path, line, match.span(), allowlist):
                    found.append((kind, match.span()))
        spans = [span for _, span in found]
        text = line.strip().replace("\t", " ")[:200]
        for kind, span in found:
            allowed = is_allowed(path, line, span, allowlist)
            action = "keep-allowed" if allowed else choose_action(context, line, spans)
            hits.append(Hit(path, number, kind, context, allowed, wait, text, action))
    return hits


def tracked_files(root):
    out = subprocess.run(
        ["git", "ls-files", "-z"], cwd=root, check=True, capture_output=True
    ).stdout
    return [p for p in out.decode("utf-8", "replace").split("\0") if p]


def scan_repo(root, allowlist):
    hits = []
    for path in tracked_files(root):
        if path.startswith(".planning/") or path in SELF_FILES:
            continue
        file = Path(root) / path
        if not file.is_file() or file.is_symlink():
            continue
        data = file.read_bytes()
        if b"\0" in data[:8000]:
            continue
        hits.extend(scan_text(path, data.decode("utf-8", "replace").splitlines(), allowlist))
    return hits


def load_allowlist(root, explicit):
    candidates = [Path(explicit)] if explicit else [Path(root) / "scripts/residue-allowlist.txt", DEFAULT_ALLOWLIST]
    for candidate in candidates:
        if candidate.is_file():
            return parse_allowlist(candidate.read_text())
    return AllowList()


def print_census(hits, out):
    header = ["path", "line", "kind", "context", "allowed", "wait", "text", "action"]
    print("\t".join(header), file=out)
    for h in hits:
        row = [h.path, str(h.line), h.kind, h.context, "yes" if h.allowed else "no", h.wait, h.text, h.action]
        print("\t".join(row), file=out)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--census", action="store_true", help="print the TSV of all hits")
    mode.add_argument("--check", action="store_true", help="exit 1 on any hit outside the allow-list")
    parser.add_argument("--root", default=str(SCRIPTS_DIR.parent), help="repository root")
    parser.add_argument("--allowlist", help="allow-list file (default: scripts/residue-allowlist.txt)")
    args = parser.parse_args(argv)

    hits = scan_repo(args.root, load_allowlist(args.root, args.allowlist))
    if args.census:
        print_census(hits, sys.stdout)
        return 0
    bad = [h for h in hits if not h.allowed]
    for h in bad:
        print(f"{h.path}:{h.line}: {h.kind}: {h.text}", file=sys.stderr)
    if bad:
        print(f"{len(bad)} residue hit(s) outside the allow-list", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
