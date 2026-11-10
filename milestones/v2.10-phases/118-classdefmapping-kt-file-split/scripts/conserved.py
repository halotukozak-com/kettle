#!/usr/bin/env python3
"""Prove the split neither added, dropped nor edited a single declaration line.

usage: conserved.py <git-ref>

Compares the multiset of non-blank lines (stripped) of ClassDefMapping.kt at <git-ref>, excluding `import`,
`package` and `@file:` header lines, with the same multiset over the working-tree ClassDefMapping.kt,
CompanionSynthesis.kt and NestedClassRouting.kt (whichever exist). Prints
CONSERVED old=<n> new=<m> missing=<a> extra=<b> and exits 0 only when missing == extra == 0.
Run from the repository root.
"""
import collections
import os
import subprocess
import sys

ref = sys.argv[1]
d = 'kettle-mapper/src/main/kotlin/dev/kettle/mapper/'


def body(lines):
    return [l.strip() for l in lines if l.strip() and not l.startswith(('import ', 'package ', '@file:'))]


old = collections.Counter(body(subprocess.run(
    ['git', 'show', f'{ref}:{d}ClassDefMapping.kt'], capture_output=True, text=True, check=True,
).stdout.splitlines()))
new = collections.Counter()
for f in ('ClassDefMapping.kt', 'CompanionSynthesis.kt', 'NestedClassRouting.kt'):
    if os.path.exists(d + f):
        new.update(body(open(d + f, encoding='utf-8').read().splitlines()))
missing, extra = old - new, new - old
print(f'CONSERVED old={sum(old.values())} new={sum(new.values())} missing={sum(missing.values())} extra={sum(extra.values())}')
for line, n in missing.items():
    print('MISSING', n, line)
for line, n in extra.items():
    print('EXTRA', n, line)
sys.exit(1 if missing or extra else 0)
