#!/usr/bin/env python3
"""Nominates superlinear/wasteful-cost candidates over <repo>/*/src/main/kotlin. Heuristic: triage decides."""
import argparse
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kotlin_census import kotlin_files, strip  # noqa: E402

_LOOP_OPENER = re.compile(r"\b(?:for|while|fold|forEach|forEachIndexed|map|flatMap|mapNotNull|callRecursive|DeepRecursiveFunction)\b")
_FUN = re.compile(r"\bfun\s+(?:<[^>]*>\s*)?(?:[\w.<>?, ]+\.)?(\w+)")
_IMPORT_LINE = re.compile(r"^[ \t]*import\b.*$", re.MULTILINE)

_COLLECTION_PLUS = re.compile(r"\b(\w+)\s*=\s*\1\s*\+(?!=)|\b[a-z]\w*\s*\+\s*[a-z(]\w*")
_PLUS = re.compile(r"\+(?![+=])")
_PLUS_ASSIGN = re.compile(r"\+=")
_LINEAR_SCAN = re.compile(r"\.(?:toList|distinct|indexOf|lastIndexOf|contains|first|firstOrNull|find)\b")
_SORT = re.compile(r"\.(?:sorted|sortedBy|sortedWith|sortedDescending|sortedByDescending|sortBy|sortWith)\b")
_IO = re.compile(r"\.(?:readBytes|readAllBytes|openStream)\b|\b(?:ZipFile|JarFile|ZipInputStream)\(|\bgetResourceAsStream\b|\bFiles\.(?:read|walk|list)\w*")
_PARALLEL = re.compile(r"\b(?:launch|async|parallel\w*|Dispatchers|synchronized|ConcurrentHashMap|Executors|ForkJoinPool)\b")
_SHARED_FIELD = re.compile(r"\b(?:val|var)\s+\w+\s*(?::[^=\n]+)?=\s*(?:mutable(?:List|Map|Set)Of|ArrayList|HashMap|LinkedHashMap|HashSet)\b")


def _line_of(text, index):
    return text.count("\n", 0, index) + 1


def _scopes(text):
    """Yields (index, in_loop, function) for each character index lazily via a lookup table."""
    stack = []
    pending_loop = False
    pending_fun = None
    in_loop = [False] * (len(text) + 1)
    fun_at = [None] * (len(text) + 1)
    i = 0
    n = len(text)
    while i < n:
        ch = text[i]
        if ch == "{":
            stack.append(("loop", None) if pending_loop else ("fun", pending_fun) if pending_fun else ("block", None))
            pending_loop = False
            pending_fun = None
        elif ch == "}":
            if stack:
                stack.pop()
            pending_loop = False
        elif ch.isalpha():
            fun = _FUN.match(text, i) if text.startswith("fun", i) else None
            if fun:
                pending_fun = fun.group(1)
                pending_loop = False
            else:
                opener = _LOOP_OPENER.match(text, i)
                if opener and (i == 0 or not (text[i - 1].isalnum() or text[i - 1] == "_")):
                    pending_loop = True
                    i = opener.end() - 1
        in_loop[i] = any(kind == "loop" for kind, _ in stack)
        fun_at[i] = next((name for kind, name in reversed(stack) if kind == "fun"), None)
        i += 1
    return in_loop, fun_at


def _literal_adjacent(original, line_start, line_end, plus_index):
    left = original[line_start:plus_index].rstrip()
    right = original[plus_index + 1:line_end].lstrip()
    return left.endswith('"') or right.startswith('"')


def find_candidates(source, path="", module=""):
    text = strip(source)
    in_loop, fun_at = _scopes(text)
    rows = {}

    def add(area, index, snippet_source):
        line = _line_of(text, index)
        row = {"area": area, "module": module, "file": path, "line": line, "function": fun_at[index],
               "snippet": source.split("\n")[line - 1].strip()[:140]}
        rows.setdefault((area, line), row)

    def line_bounds(index):
        start = source.rfind("\n", 0, index) + 1
        end = source.find("\n", index)
        return start, len(source) if end < 0 else end

    for match in _PLUS.finditer(text):
        i = match.start()
        if not in_loop[i]:
            continue
        start, end = line_bounds(i)
        if _literal_adjacent(source, start, end, i):
            add("string-in-loop", i, source)
    for match in _PLUS_ASSIGN.finditer(text):
        if in_loop[match.start()]:
            add("string-in-loop", match.start(), source)
    for match in _COLLECTION_PLUS.finditer(text):
        i = match.start()
        if not in_loop[i]:
            continue
        plus = text.index("+", i)
        start, end = line_bounds(plus)
        if not _literal_adjacent(source, start, end, plus) and (_line_of(text, plus), ) and \
                ("string-in-loop", _line_of(text, plus)) not in rows:
            add("collection-in-loop", plus, source)
    for pattern, area, needs_loop in ((_LINEAR_SCAN, "linear-scan-in-loop", True), (_SORT, "sort-in-loop", True),
                                      (_IO, "io", False), (_PARALLEL, "parallelism", False)):
        for match in pattern.finditer(text):
            if not needs_loop or in_loop[match.start()]:
                add(area, match.start(), source)
    for match in _SHARED_FIELD.finditer(text):
        if fun_at[match.start()] is None:
            add("parallelism", match.start(), source)
    return sorted(rows.values(), key=lambda r: (r["line"], r["area"]))


def recursion_counts(source):
    text = _IMPORT_LINE.sub(lambda m: "", strip(source))
    return {"deep_recursive_function": len(re.findall(r"\bDeepRecursiveFunction\b", text)),
            "call_recursive": len(re.findall(r"\bcallRecursive\b", text))}


def census(root):
    candidates = []
    counts = {}
    for module in sorted(os.listdir(root)):
        main = os.path.join(root, module, "src", "main", "kotlin")
        if not os.path.isdir(main):
            continue
        for path in kotlin_files(main):
            with open(path, encoding="utf-8") as handle:
                source = handle.read()
            relative = os.path.relpath(path, root)
            candidates.extend(find_candidates(source, relative, module))
            numbers = recursion_counts(source)
            if any(numbers.values()):
                counts[relative] = numbers
    return {"candidates": candidates, "recursion": counts}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", help="clean worktree of origin/main")
    args = parser.parse_args()
    print(json.dumps(census(args.root), indent=1))


if __name__ == "__main__":
    main()
