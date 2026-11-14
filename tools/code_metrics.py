#!/usr/bin/env python3
"""Measures file and function sizes of the tracked non-test sources.

Files: every tracked .kt, .scala and .kts file outside test, fixture and other
test-like source sets, with its line count.
Functions: every Kotlin `fun` declaration with its length in lines, from the line
holding `fun` to the last line of its body.

The parse is text-level, not a Kotlin parser. Known blind spots:
- Comments, string literals (plain, raw, with templates) and character literals are
  blanked first; an unbalanced quote inside an unusual literal can shift a result.
- A block body ends at the matching brace; an expression body ends before the first
  following line indented no deeper than the `fun` line, except lines starting with
  `.`, `?.`, `?:`, `)`, `]` or `}`. Expression bodies with unusual indentation are
  mis-measured.
- Annotations and doc comments above `fun` are not counted. Nested and local
  functions are reported separately and also counted inside their parent.
- Scala sources are only counted by lines, not by function.
"""

import argparse
import bisect
import os
import re
import subprocess
import sys
from collections import defaultdict
from dataclasses import dataclass

EXTENSIONS = (".kt", ".scala", ".kts")
KOTLIN_EXTENSIONS = (".kt", ".kts")
CHAR_LITERAL = re.compile(r"'(?:\\[^'\n]*|[^\\'\n])'")
FUN_KEYWORD = re.compile(r"(?<![\w`])fun\b(?!\s+interface\b)")
IDENTIFIER = re.compile(r"`[^`\n]+`|[A-Za-z_][A-Za-z0-9_]*")
CONTINUATION_STARTS = (".", "?.", "?:", ")", "]", "}")
SIGNATURE_CONTINUATIONS = ("{", "=", ":", "where")


@dataclass(frozen=True)
class FileMetric:
    path: str
    module: str
    lines: int


@dataclass(frozen=True)
class FunMetric:
    path: str
    module: str
    name: str
    start: int
    length: int


@dataclass(frozen=True)
class Function:
    name: str
    start: int
    length: int


def blank(text):
    return "".join(c if c in "\r\n" else " " for c in text)


def skip_string(text, i):
    """Index just after the string literal opening at `i` (a quote)."""
    if text.startswith('"""', i):
        end = text.find('"""', i + 3)
        if end < 0:
            return len(text)
        while text.startswith('"', end + 3):
            end += 1
        return end + 3
    i += 1
    while i < len(text):
        c = text[i]
        if c == "\\":
            i += 2
        elif c == '"' or c == "\n":
            return i + 1
        elif c == "$" and text.startswith("${", i):
            i = skip_template(text, i + 2)
        else:
            i += 1
    return len(text)


def skip_template(text, i):
    """Index just after the `}` closing a template expression whose body starts at `i`."""
    depth = 1
    while i < len(text) and depth > 0:
        c = text[i]
        if c == '"':
            i = skip_string(text, i)
            continue
        if c == "{":
            depth += 1
        elif c == "}":
            depth -= 1
        i += 1
    return i


def strip(text):
    """Same text with comments and literals blanked; length and newlines preserved."""
    out = []
    i = 0
    n = len(text)
    while i < n:
        if text.startswith("//", i):
            end = text.find("\n", i)
            end = n if end < 0 else end
            out.append(blank(text[i:end]))
            i = end
        elif text.startswith("/*", i):
            depth = 1
            j = i + 2
            while j < n and depth > 0:
                if text.startswith("/*", j):
                    depth += 1
                    j += 2
                elif text.startswith("*/", j):
                    depth -= 1
                    j += 2
                else:
                    j += 1
            out.append(blank(text[i:j]))
            i = j
        elif text[i] == '"':
            j = skip_string(text, i)
            out.append(blank(text[i:j]))
            i = j
        elif text[i] == "'":
            match = CHAR_LITERAL.match(text, i)
            if match:
                out.append(blank(match.group()))
                i = match.end()
            else:
                out.append(text[i])
                i += 1
        else:
            out.append(text[i])
            i += 1
    return "".join(out)


def match_close(text, i, opening, closing):
    """Index of the bracket closing the one at `i`, or the end of the text."""
    depth = 0
    while i < len(text):
        c = text[i]
        if c == opening:
            depth += 1
        elif c == closing:
            depth -= 1
            if depth == 0:
                return i
        i += 1
    return len(text) - 1


def read_name(text, i):
    """Function name and the index of its `(`, or None for anonymous functions."""
    n = len(text)
    while i < n and text[i].isspace():
        i += 1
    if i < n and text[i] == "<":
        i = match_close(text, i, "<", ">") + 1
    name = None
    angle = 0
    while i < n:
        c = text[i]
        if c == "<":
            angle += 1
        elif c == ">" and text[i - 1] != "-":
            angle -= 1
        elif c == "(" and angle == 0:
            return (name, i) if name else None
        elif angle == 0:
            ident = IDENTIFIER.match(text, i)
            if ident:
                name = ident.group()
                i = ident.end()
                continue
        i += 1
    return None


def find_body(text, i):
    """Kind and index of the body after the parameter list: ('block'|'expr'|'none', index)."""
    n = len(text)
    depth = 0
    angle = 0
    while i < n:
        c = text[i]
        if c in "([":
            depth += 1
        elif c in ")]":
            depth -= 1
        elif depth == 0:
            if c == "<":
                angle += 1
            elif c == ">" and text[i - 1] != "-":
                angle -= 1
            elif angle == 0 and c == "{":
                return "block", i
            elif angle == 0 and c == "=":
                return "expr", i
            elif c == "\n" and angle == 0:
                rest = text[i:].lstrip()
                if not rest.startswith(SIGNATURE_CONTINUATIONS):
                    return "none", i
        i += 1
    return "none", n


def indent_of(line):
    return len(line) - len(line.lstrip())


def functions(source):
    text = strip(source)
    line_starts = [0] + [m.end() for m in re.finditer("\n", text)]
    lines = text.split("\n")

    def line_of(index):
        return bisect.bisect_right(line_starts, index)

    found = []
    for keyword in FUN_KEYWORD.finditer(text):
        header = read_name(text, keyword.end())
        if header is None:
            continue
        name, open_paren = header
        start = line_of(keyword.start())
        params_end = match_close(text, open_paren, "(", ")")
        kind, at = find_body(text, params_end + 1)
        if kind == "block":
            end = line_of(match_close(text, at, "{", "}"))
        elif kind == "expr":
            end = expression_end(lines, line_of(at), indent_of(lines[start - 1]))
        else:
            end = line_of(at) if text[at:at + 1] == "\n" else line_of(min(at, len(text) - 1))
        found.append(Function(name.strip("`"), start, max(end, start) - start + 1))
    return found


def expression_end(lines, first, fun_indent):
    """Last 1-based line of an expression body whose `=` sits on line `first`."""
    last = first
    for number in range(first + 1, len(lines) + 1):
        line = lines[number - 1]
        if not line.strip():
            continue
        indent = indent_of(line)
        if indent < fun_indent or (indent == fun_indent and not line.lstrip().startswith(CONTINUATION_STARTS)):
            break
        last = number
    return last


def is_non_test(path):
    parts = path.split("/")
    for index, part in enumerate(parts[:-1]):
        if part == "src" and index + 1 < len(parts) - 1:
            source_set = parts[index + 1].lower()
            if "test" in source_set or "fixture" in source_set:
                return False
    return True


def module_of(path):
    return path.split("/", 1)[0] if "/" in path else "(root)"


def tracked_files(root):
    result = subprocess.run(["git", "ls-files", "-z"], cwd=root, check=True, capture_output=True)
    return [p for p in result.stdout.decode().split("\0") if p]


def collect(root):
    files = []
    funs = []
    for path in tracked_files(root):
        if not path.endswith(EXTENSIONS) or not is_non_test(path):
            continue
        with open(os.path.join(root, path), encoding="utf-8", errors="replace") as handle:
            text = handle.read()
        module = module_of(path)
        files.append(FileMetric(path, module, len(text.splitlines())))
        if path.endswith(KOTLIN_EXTENSIONS):
            funs.extend(FunMetric(path, module, f.name, f.start, f.length) for f in functions(text))
    return files, funs


def cell(value):
    return str(value).replace("|", "\\|")


def table(header, rows):
    lines = ["| " + " | ".join(header) + " |", "|" + "|".join("---" for _ in header) + "|"]
    lines.extend("| " + " | ".join(cell(c) for c in row) + " |" for row in rows)
    return lines


def render(files, funs, file_threshold=500, fun_threshold=40, fun_rows=20):
    big_files = sorted((f for f in files if f.lines > file_threshold), key=lambda f: -f.lines)
    long_funs = sorted((f for f in funs if f.length > fun_threshold), key=lambda f: -f.length)
    per_module = defaultdict(lambda: [0, 0, 0, 0])
    for f in files:
        per_module[f.module][0] += 1
        per_module[f.module][1] += f.lines
    for f in big_files:
        per_module[f.module][2] += 1
    for f in long_funs:
        per_module[f.module][3] += 1
    out = ["## Totals per module", ""]
    module_rows = [(m, *v) for m, v in sorted(per_module.items())]
    module_rows.append(("total", len(files), sum(f.lines for f in files), len(big_files), len(long_funs)))
    out += table(["module", "files", "lines", f"files > {file_threshold}", f"functions > {fun_threshold}"], module_rows)
    out += ["", f"## Files above {file_threshold} lines ({len(big_files)})", ""]
    out += table(["file", "module", "lines"], [(f.path, f.module, f.lines) for f in big_files])
    shown = long_funs if fun_rows == 0 else long_funs[:fun_rows]
    out += ["", f"## Functions above {fun_threshold} lines ({len(long_funs)}; showing {len(shown)})", ""]
    out += table(["function", "file", "line", "length"], [(f.name, f.path, f.start, f.length) for f in shown])
    return "\n".join(out) + "\n"


def write_tsv(directory, files, funs, file_threshold, fun_threshold):
    os.makedirs(directory, exist_ok=True)
    with open(os.path.join(directory, "files.tsv"), "w") as handle:
        handle.write("path\tmodule\tlines\n")
        for f in sorted(files, key=lambda f: (-f.lines, f.path)):
            if f.lines > file_threshold:
                handle.write(f"{f.path}\t{f.module}\t{f.lines}\n")
    with open(os.path.join(directory, "functions.tsv"), "w") as handle:
        handle.write("path\tmodule\tname\tline\tlength\n")
        for f in sorted(funs, key=lambda f: (-f.length, f.path, f.start)):
            if f.length > fun_threshold:
                handle.write(f"{f.path}\t{f.module}\t{f.name}\t{f.start}\t{f.length}\n")


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--root", default=".")
    parser.add_argument("--file-threshold", type=int, default=500)
    parser.add_argument("--fun-threshold", type=int, default=40)
    parser.add_argument("--fun-rows", type=int, default=20, help="rows of the function table, 0 for all")
    parser.add_argument("--tsv-dir", help="also write files.tsv and functions.tsv (rows above the thresholds) here")
    args = parser.parse_args(argv)
    files, funs = collect(args.root)
    sys.stdout.write(render(files, funs, args.file_threshold, args.fun_threshold, args.fun_rows))
    if args.tsv_dir:
        write_tsv(args.tsv_dir, files, funs, args.file_threshold, args.fun_threshold)


if __name__ == "__main__":
    main()
