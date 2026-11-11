#!/usr/bin/env python3
"""Phase 150 scoped test selection.

  scope-tests.py <module> <file.kt> [<file.kt> ...]

Run from the repo root of a checkout. Prints one Gradle filter pair per test class, ready to paste after
`./gradlew :<module>:test`:  --tests 'pkg.Outer*'  (the trailing * also selects @Nested / inner classes).
A listed file that contains a JUnit test annotation contributes its own top-level classes. A listed file with no test
annotation (support or fixture source) contributes every OTHER test class of the same module whose source mentions one
of the file's top-level declaration names, so the classes that exercise the support code stay in the parity set.
Also prints, on stderr, the number of test classes selected. Paths are repo-relative.
"""
import re
import subprocess
import sys

TEST_ANN = re.compile(r"@(Test|TestFactory|ParameterizedTest|RepeatedTest|TestTemplate)\b")
PKG = re.compile(r"^package\s+([\w.]+)", re.M)
TOP_CLASS = re.compile(r"^(?:(?:public|internal|private|open|abstract|final|sealed|data|enum)\s+)*(?:class|object)\s+(\w+)", re.M)
TOP_DECL = re.compile(r"^(?:(?:public|internal|private|inline|suspend|open|abstract|data|enum)\s+)*(?:class|object|interface|fun|val)\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?(\w+)", re.M)


def classes_of(path):
    s = open(path, encoding="utf-8").read()
    m = PKG.search(s)
    pkg = m.group(1) if m else ""
    return s, pkg, TOP_CLASS.findall(s)


def main(argv):
    if len(argv) < 2:
        sys.exit(__doc__)
    module, files = argv[0], argv[1:]
    all_kt = [p for p in subprocess.check_output(["git", "ls-files", module], text=True).split("\n") if p.endswith(".kt")]
    selected = []
    for f in files:
        s, pkg, classes = classes_of(f)
        if TEST_ANN.search(s):
            selected += [(pkg, c) for c in classes]
            continue
        names = set(TOP_DECL.findall(s))
        names.discard("")
        for other in all_kt:
            if other == f:
                continue
            os_, opkg, oclasses = classes_of(other)
            if not TEST_ANN.search(os_):
                continue
            if any(re.search(r"\b" + re.escape(n) + r"\b", os_) for n in names):
                selected += [(opkg, c) for c in oclasses]
    seen = []
    for pkg, c in selected:
        fq = f"{pkg}.{c}" if pkg else c
        if fq not in seen:
            seen.append(fq)
    for fq in sorted(seen):
        print(f"--tests '{fq}*'")
    print(f"{len(seen)} test classes selected", file=sys.stderr)


if __name__ == "__main__":
    main(sys.argv[1:])
