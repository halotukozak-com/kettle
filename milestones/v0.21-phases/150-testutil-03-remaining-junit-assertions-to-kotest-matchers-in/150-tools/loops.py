#!/usr/bin/env python3
"""List loops that assert in their body (150-RULES 12.3 candidates).

Usage (run from a repo root or worktree):
  python3 -I loops.py [--rev REV] [--files-from LIST] [--detail]
Scans Kotlin sources under src/test*/ (tracked at REV when given, else on disk), finds `for (...)` loops and `.forEach`
calls whose body contains an assertion token (should*, assert*(, withClue, fail(), and prints per file
`<path> <for-count> <forEach-count>` plus a total line. --detail adds `  line kind` rows. Candidates only: every
loop is still read by hand (a body may branch on the element or arrange state).
"""
import re, subprocess, sys

ASSERT = re.compile(r'\bshould[A-Z]\w*|\bassert[A-Z]\w*\(|\bwithClue\b|\bfail\(')


def read_files(rev, list_file):
    if rev:
        names = subprocess.check_output(['git', 'ls-tree', '-r', '--name-only', rev], text=True).split('\n')
        read = lambda f: subprocess.check_output(['git', 'show', rev + ':' + f], text=True)
    else:
        names = subprocess.check_output(['git', 'ls-files'], text=True).split('\n')
        read = lambda f: open(f).read()
    if list_file:
        wanted = set(l.strip() for l in open(list_file) if l.strip())
        names = [n for n in names if n in wanted]
    names = [n for n in names if n.endswith('.kt') and re.search(r'/src/test[^/]*/', n)]
    for n in sorted(names):
        try:
            yield n, read(n)
        except (OSError, subprocess.CalledProcessError):
            continue


def block_end(t, start):
    depth = 0
    k = start
    while k < len(t):
        if t[k] == '{':
            depth += 1
        elif t[k] == '}':
            depth -= 1
            if depth == 0:
                return k
        k += 1
    return len(t) - 1


def loops_in(t):
    for m in re.finditer(r'(?<![\w.])for \(|\.forEach(?:Indexed)?\b', t):
        if m.group(0) == 'for (':
            j, d = m.end() - 1, 0
            while j < len(t):
                if t[j] == '(':
                    d += 1
                elif t[j] == ')':
                    d -= 1
                    if d == 0:
                        break
                j += 1
            rest = t[j + 1:]
            stripped = rest.lstrip()
            if stripped.startswith('{'):
                st = j + 1 + len(rest) - len(stripped)
                body = t[st:block_end(t, st) + 1]
            else:
                body = rest.split('\n')[0]
            kind = 'for'
        else:
            idx = t.find('{', m.start())
            if idx < 0:
                continue
            body = t[idx:block_end(t, idx) + 1]
            kind = 'forEach'
        if ASSERT.search(body):
            yield t.count('\n', 0, m.start()) + 1, kind


def main(argv):
    rev = list_file = None
    detail = False
    i = 0
    while i < len(argv):
        if argv[i] == '--rev':
            rev = argv[i + 1]; i += 1
        elif argv[i] == '--files-from':
            list_file = argv[i + 1]; i += 1
        elif argv[i] == '--detail':
            detail = True
        i += 1
    tf = te = nf = 0
    for name, text in read_files(rev, list_file):
        found = list(loops_in(text))
        if not found:
            continue
        a = sum(1 for _, k in found if k == 'for')
        b = len(found) - a
        print(name, a, b)
        if detail:
            for line, kind in found:
                print('  ', line, kind)
        tf += a; te += b; nf += 1
    print('TOTAL', nf, 'files', tf, 'for', te, 'forEach')


main(sys.argv[1:])
