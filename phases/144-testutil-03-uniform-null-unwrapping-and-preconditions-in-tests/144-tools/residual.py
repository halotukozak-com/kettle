#!/usr/bin/env python3
"""Phase 144 residual check: construct sites still present in test sources that no ledger explains.

  residual.py [--ledger FILE]... [--all-tests] [--assume-count] [file.kt ...]

Run from the repo root of a checkout (main tree or worktree). Scans the listed files (repo-relative), or with --all-tests
every tracked .kt file in test scope (src/test, src/testFixtures, not under resources). Uses census.py's masking, so
comments, backtick names and string contents never match. Prints one `path:line<TAB>kind<TAB>text` row per site of kind
bang, reqnn, check, require, error, elvis_err or elvis_fail that is NOT covered by a ledger row, then `UNEXPLAINED <n>`.
A ledger is a TSV `path<TAB>kind<TAB>stripped-line-text<TAB>reason`; rows are matched as a multiset on
(path, kind, stripped text), so line shifts do not matter, and two identical lines need two ledger rows.
`elvis_err` rows count as kind `error` for ledger matching (the same call is reported twice by census.py); only the `error`
row is printed. With --assume-count it also prints `ASSUME <n>` (calls to assumeTrue/assumeFalse/assumingThat).
Exit status is always 0; the caller greps the last line.
"""
import collections
import importlib.util
import os
import subprocess
import sys

spec = importlib.util.spec_from_file_location("census144", os.path.join(os.path.dirname(os.path.abspath(__file__)), "census.py"))
census = importlib.util.module_from_spec(spec)
spec.loader.exec_module(census)

EDIT_KINDS = ("bang", "reqnn", "check", "require", "error", "elvis_fail")


def in_test_scope(p):
    return p.endswith(".kt") and not p.startswith(".planning") and census.scope_of(p) == "TEST" and not p.startswith("examples/")


def main(argv):
    ledgers, files, all_tests, assume = [], [], False, False
    args = list(argv)
    while args:
        a = args.pop(0)
        if a == "--ledger":
            ledgers.append(args.pop(0))
        elif a == "--all-tests":
            all_tests = True
        elif a == "--assume-count":
            assume = True
        else:
            files.append(a)
    if all_tests:
        files = [p for p in subprocess.check_output(["git", "ls-files"], text=True).split("\n") if in_test_scope(p)]
    allowed = collections.Counter()
    for led in ledgers:
        for line in open(led, encoding="utf-8"):
            if not line.strip() or line.startswith("#"):
                continue
            parts = line.rstrip("\n").split("\t")
            allowed[(parts[0], parts[1], parts[2])] += 1
    unexplained = 0
    assumes = 0
    for p in files:
        if not os.path.exists(p):
            continue
        src = open(p, encoding="utf-8").read()
        masked, templ = census.mask(src)
        raw = src.split("\n")
        for ln, text in enumerate(masked.split("\n"), 1):
            for kind, rx in census.KINDS:
                for _ in rx.finditer(text):
                    if kind == "assume":
                        assumes += 1
                        continue
                    if kind == "elvis_err":
                        continue
                    key = (p, kind, raw[ln - 1].strip())
                    if allowed[key] > 0:
                        allowed[key] -= 1
                        continue
                    unexplained += 1
                    print(f"{p}:{ln}\t{kind}\t{raw[ln - 1].strip()}")
        for ln in templ:
            unexplained += 1
            print(f"{p}:{ln}\ttempl\t{raw[ln - 1].strip()}")
    if assume:
        print(f"ASSUME {assumes}")
    print(f"UNEXPLAINED {unexplained}")


if __name__ == "__main__":
    main(sys.argv[1:])
