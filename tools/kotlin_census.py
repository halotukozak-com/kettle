#!/usr/bin/env python3
"""Counts Kotlin idiom lenses per Gradle module over src/main, ignoring comments and string literals."""
import argparse
import json
import os
import re

LENS_PATTERNS = {
    "bang_bang": r"!!(?!=)",
    "require_not_null": r"\b(?:requireNotNull|checkNotNull)\b",
    "safe_cast": r"\bas\?",
    "unsafe_cast": r"\bas\s+[A-Za-z_]",
    "mutable_collection": r"\bmutable(?:List|Map|Set)Of\b",
    "builder_collection": r"\bbuild(?:List|Map|Set)\b",
    "let": r"\.let\s*\{",
    "for_each": r"\.forEach\b",
    "else_null": r"\belse\s+null\b",
    "pair_triple": r"\b(?:Pair|Triple)<",
    "else_error": r"\belse\s*->\s*(?:error|throw)\b",
    "anonymous_object": r"\bobject\s*:",
    "companion_object": r"\bcompanion\s+object\b",
    "inline_fun": r"\binline\s+(?:(?:operator|infix|suspend|tailrec|external)\s+)*fun\b",
    "value_class": r"\bvalue\s+class\b",
    "string_name_param": r"(?<!val )(?<!var )\b\w*(?:[Nn]ame|[Oo]wner|[Dd]escriptor|[Dd]esc)\w*\s*:\s*String\b(?!\?)",
    "string_name_field": r"\b(?:val|var)\s+\w*(?:[Nn]ame|[Oo]wner|[Dd]escriptor|[Dd]esc)\w*\s*:\s*String\b(?!\?)",
}
LENSES = (*LENS_PATTERNS, "let_chain")
_COMPILED = {lens: re.compile(pattern) for lens, pattern in LENS_PATTERNS.items()}
_IMPORT_LINE = re.compile(r"^[ \t]*import\b.*$", re.MULTILINE)


def _blank(text):
    return "".join(ch if ch == "\n" else " " for ch in text)


def strip(source):
    """Replaces comments and string/char literals with spaces, keeping line structure."""
    out = []
    i = 0
    n = len(source)
    while i < n:
        two = source[i:i + 2]
        if two == "//":
            end = source.find("\n", i)
            end = n if end < 0 else end
            out.append(_blank(source[i:end]))
            i = end
        elif two == "/*":
            depth = 1
            j = i + 2
            while j < n and depth:
                if source.startswith("/*", j):
                    depth += 1
                    j += 2
                elif source.startswith("*/", j):
                    depth -= 1
                    j += 2
                else:
                    j += 1
            out.append(_blank(source[i:j]))
            i = j
        elif source.startswith('"""', i):
            end = source.find('"""', i + 3)
            end = n if end < 0 else end + 3
            while end < n and source[end] == '"':
                end += 1
            out.append(_blank(source[i:end]))
            i = end
        elif source[i] in "\"'":
            quote = source[i]
            j = i + 1
            while j < n and source[j] != quote and source[j] != "\n":
                j += 2 if source[j] == "\\" else 1
            j = min(j + 1, n)
            out.append(_blank(source[i:j]))
            i = j
        else:
            out.append(source[i])
            i += 1
    return "".join(out)


_LET_OPEN = re.compile(r"\.let\s*\{")
_LET_LINK = re.compile(r"\s*\??\.let\s*\{")


def _closing_brace(text, open_index):
    depth = 0
    for i in range(open_index, len(text)):
        if text[i] == "{":
            depth += 1
        elif text[i] == "}":
            depth -= 1
            if depth == 0:
                return i
    return len(text) - 1


def let_chain_sites(text):
    """Counts `.let {` chains of three or more links plus `.let {` sites nested inside another `.let {` body."""
    spans = [(m.end() - 1, _closing_brace(text, m.end() - 1)) for m in _LET_OPEN.finditer(text)]
    nested = sum(1 for i, (start, _) in enumerate(spans) if any(o < start < c for o, c in spans[:i]))
    starts = {start for start, _ in spans}
    chains = 0
    for start, end in spans:
        # Count a chain only from its first link: skip links that follow another `.let { }` directly.
        preceded = any(c < start and _LET_LINK.fullmatch(text[c + 1:start + 1]) for _, c in spans)
        if preceded:
            continue
        length = 1
        while True:
            link = _LET_LINK.match(text, end + 1)
            if link is None or link.end() - 1 not in starts:
                break
            end = _closing_brace(text, link.end() - 1)
            length += 1
        chains += length >= 3
    return nested + chains


def count_lenses(source):
    text = _IMPORT_LINE.sub(lambda m: _blank(m.group(0)), strip(source))
    counts = {lens: len(pattern.findall(text)) for lens, pattern in _COMPILED.items()}
    counts["let_chain"] = let_chain_sites(text)
    return counts


def modules(root):
    with open(os.path.join(root, "settings.gradle.kts")) as handle:
        settings = handle.read()
    names = re.findall(r'"(kettle-[\w-]+|[\w-]+)"', settings[settings.find("include("):])
    return [name for name in names if os.path.isdir(os.path.join(root, name, "src", "main", "kotlin"))]


def kotlin_files(directory):
    for base, _, files in os.walk(directory):
        for name in sorted(files):
            if name.endswith(".kt"):
                yield os.path.join(base, name)


def census(root):
    result = {"modules": {}, "total": {"files": 0, "lines": 0, "lenses": dict.fromkeys(LENSES, 0)}}
    for module in sorted(set(modules(root))):
        entry = {"files": 0, "lines": 0, "lenses": dict.fromkeys(LENSES, 0)}
        for path in kotlin_files(os.path.join(root, module, "src", "main", "kotlin")):
            with open(path, encoding="utf-8") as handle:
                source = handle.read()
            entry["files"] += 1
            entry["lines"] += source.count("\n")
            for lens, value in count_lenses(source).items():
                entry["lenses"][lens] += value
        result["modules"][module] = entry
        result["total"]["files"] += entry["files"]
        result["total"]["lines"] += entry["lines"]
        for lens in LENSES:
            result["total"]["lenses"][lens] += entry["lenses"][lens]
    return result


def markdown(result):
    header = "| module | files | lines | " + " | ".join(LENSES) + " |"
    divider = "|" + "---|" * (3 + len(LENSES))
    rows = [header, divider]
    for name, entry in [*result["modules"].items(), ("total", result["total"])]:
        cells = [name, entry["files"], entry["lines"], *(entry["lenses"][lens] for lens in LENSES)]
        rows.append("| " + " | ".join(str(cell) for cell in cells) + " |")
    return "\n".join(rows)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", default=os.getcwd())
    parser.add_argument("--json", action="store_true")
    args = parser.parse_args()
    result = census(args.root)
    print(json.dumps(result, indent=2) if args.json else markdown(result))


if __name__ == "__main__":
    main()
