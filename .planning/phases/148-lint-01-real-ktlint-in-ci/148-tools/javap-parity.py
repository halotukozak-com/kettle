#!/usr/bin/env python3
"""Behaviour-unchanged proof for a formatting-only change.

  javap-parity.py <before-module-dir> <after-module-dir> [<before-module-dir> <after-module-dir> ...]

For every .class under <dir>/build/classes/kotlin/{main,test} (and build/classes/java/{main,test} when present) the tool
disassembles the class with `javap -c -p -constants` (no -l, so line-number tables, the only thing a whitespace change moves,
are not compared) and compares the text between the two trees. Exit 0 only when both trees hold the same class set and every
disassembly is identical. Prints each differing or missing class (first 50) and the totals.
"""
import concurrent.futures
import os
import subprocess
import sys

ROOTS = ["build/classes/kotlin/main", "build/classes/kotlin/test", "build/classes/java/main", "build/classes/java/test"]


def classes(module_dir):
    found = {}
    for root in ROOTS:
        base = os.path.join(module_dir, root)
        for dirpath, _, names in os.walk(base):
            for n in names:
                if n.endswith(".class"):
                    full = os.path.join(dirpath, n)
                    found[root + "/" + os.path.relpath(full, base)] = full
    return found


def disassemble(path):
    out = subprocess.run(["javap", "-c", "-p", "-constants", path], capture_output=True, text=True)
    if out.returncode != 0:
        return "JAVAP-FAILED " + out.stderr
    return "\n".join(l for l in out.stdout.splitlines() if not l.startswith("Compiled from"))


def main():
    args = sys.argv[1:]
    if len(args) < 2 or len(args) % 2:
        sys.exit(__doc__)
    bad = total = 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        for b_dir, a_dir in zip(args[0::2], args[1::2]):
            before, after = classes(b_dir), classes(a_dir)
            if not before:
                sys.exit("no classes under " + b_dir + "/build/classes: compile first")
            for key in sorted(set(before) ^ set(after)):
                bad += 1
                print("CLASS-SET-DIFF", b_dir, key)
            keys = sorted(set(before) & set(after))
            texts = list(pool.map(disassemble, [before[k] for k in keys] + [after[k] for k in keys]))
            half = len(keys)
            for i, key in enumerate(keys):
                total += 1
                if texts[i] != texts[half + i]:
                    bad += 1
                    if bad <= 50:
                        print("DISASSEMBLY-DIFF", b_dir, key)
    print(f"classes compared={total} differences={bad}")
    sys.exit(1 if bad else 0)


main()
