"""Sort the import block of files listed in config/ktlint/unparseable.txt the way
ktlint_official's import-ordering does with layout *,java.**,javax.**,kotlin.**,^ .
Only files whose import block contains a `halotukozak.` import are touched."""
import sys
from pathlib import Path


def group(path):
    if " as " in path:
        return 4
    for i, prefix in ((1, "java."), (2, "javax."), (3, "kotlin.")):
        if path.startswith(prefix):
            return i
    return 0


def sort_text(text):
    lines = text.split("\n")
    idx = [i for i, l in enumerate(lines) if l.startswith("import ")]
    if not idx:
        return text
    lo, hi = idx[0], idx[-1]
    block = lines[lo:hi + 1]
    if any(l.strip() and not l.startswith("import ") for l in block):
        return text
    if not any(l.startswith("import halotukozak.") for l in block):
        return text
    imports = sorted({l for l in block if l.strip()}, key=lambda l: (group(l[7:]), l[7:]))
    return "\n".join(lines[:lo] + imports + lines[hi + 1:])


def main(root, listing):
    changed = 0
    for rel in Path(listing).read_text().split():
        p = Path(root) / rel
        old = p.read_text()
        new = sort_text(old)
        if new != old:
            p.write_text(new)
            changed += 1
    print("changed", changed)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
