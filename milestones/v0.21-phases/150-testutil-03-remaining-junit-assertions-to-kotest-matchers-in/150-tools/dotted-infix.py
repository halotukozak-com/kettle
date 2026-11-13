#!/usr/bin/env python3
"""Phase 150 dotted-infix finder.

  dotted-infix.py [--ref REV]

Lists `path:line: <call text>` for every `.shouldXxx(<one argument>)` or `?.shouldXxx(<one argument>)` call in tracked
.kt files outside .planning, where the call has exactly one top-level argument (parenthesis/brace/bracket/string aware).
Zero-argument calls (`.shouldBeEmpty()`), two-argument calls (`.shouldHaveMethod(name, descriptor)`) and generic
zero-argument calls (`.shouldBeInstanceOf<T>()`) are never listed. Declarations (`fun Recv.shouldXxx(arg: T)`) are skipped. A listed call is a candidate for infix form
(`a shouldContain b`); the reviewer decides per site (vararg matchers such as shouldContainAll with several values are
not listed because they carry several arguments; a single-element vararg call is listed and may stay dotted when the
matcher has no infix overload). Lines inside multi-line Scala/Kotlin source strings that compile Kotest as input are
listed too and are excluded by the reviewer, not by this tool.
"""
import re
import subprocess
import sys

START = re.compile(r"(\?)?\.(should\w+)\(")
DECL = re.compile(r"\bfun\b[^=]*$")


def split_top_level(text, open_idx):
    depth = 0
    i = open_idx
    args = 0
    saw = False
    in_str = None
    triple = False
    while i < len(text):
        ch = text[i]
        if in_str:
            if triple:
                if text.startswith('"""', i):
                    in_str = None
                    i += 3
                    continue
            elif ch == "\\":
                i += 2
                continue
            elif ch == in_str:
                in_str = None
            i += 1
            continue
        if text.startswith('"""', i):
            in_str, triple = '"', True
            i += 3
            saw = True
            continue
        if ch in "\"'":
            in_str, triple = ch, False
            saw = True
            i += 1
            continue
        if ch in "([{":
            depth += 1
            if depth > 1:
                saw = True
        elif ch in ")]}":
            depth -= 1
            if depth == 0:
                return (args + 1 if saw else 0), i
        elif ch == "," and depth == 1:
            args += 1
        elif depth >= 1 and not ch.isspace():
            saw = True
        i += 1
    return -1, i


def main(argv):
    ref = argv[1] if len(argv) == 2 and argv[0] == "--ref" else None
    if ref:
        names = subprocess.check_output(["git", "ls-tree", "-r", "--name-only", ref], text=True).split("\n")
        read = lambda p: subprocess.check_output(["git", "show", ref + ":" + p], text=True)
    else:
        names = subprocess.check_output(["git", "ls-files"], text=True).split("\n")
        read = lambda p: open(p, encoding="utf-8").read()
    for p in names:
        if not p.endswith(".kt") or p.startswith(".planning"):
            continue
        s = read(p)
        for m in START.finditer(s):
            line_start = s.rfind("\n", 0, m.start()) + 1
            if DECL.search(s[line_start:m.start()]):
                continue
            n, end = split_top_level(s, m.end() - 1)
            if n == 1:
                line = s.count("\n", 0, m.start()) + 1
                snippet = " ".join(s[m.start():end + 1].split())
                print(f"{p}:{line}: {snippet[:160]}")


if __name__ == "__main__":
    main(sys.argv[1:])
