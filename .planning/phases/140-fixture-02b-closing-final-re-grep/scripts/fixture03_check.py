#!/usr/bin/env python3
"""FIXTURE-03 re-grep: every live 'ScalaOracle.compile(' site must sit in a file named by the exception list.

usage: fixture03_check.py --root WORKTREE --triage 137-TRIAGE.md --extra 140-EXCEPTIONS-EXTRA.tsv [--rev HEAD]

Exception list = (a) every T-row of 137-TRIAGE.md whose verdict is b or c (Cluster 3, b-verdict, Cluster 5, Cluster 6)
                 (b) every row of the extra TSV: path<TAB>group<TAB>expected_sites<TAB>reason   (group: C5-new | C4-reverdict-b | residue | stays-kotlin)
Checks: no live site outside the list; each extra row's expected_sites equals the live count; reports per-group totals.
With --manifest (repeatable), every extra row of group residue/stays-kotlin must be backed by a manifest row (disposition stays-residue, or notes containing KEPT-IN-KOTLIN:) for its class.
Exit 1 on any violation. Live count = git grep -c -F over '*.kt' at --rev, excluding .planning/.
"""
import argparse, re, subprocess, sys

ap = argparse.ArgumentParser()
ap.add_argument('--root', required=True)
ap.add_argument('--triage', required=True)
ap.add_argument('--extra', required=True)
ap.add_argument('--rev', default='HEAD')
ap.add_argument('--manifest', action='append', default=[], help='migration manifests (TSV) used to cross-check residue/stays-kotlin extra rows')
a = ap.parse_args()

out = subprocess.run(['git', '-C', a.root, 'grep', '-c', '-F', 'ScalaOracle.compile(', a.rev, '--', '*.kt'],
                     capture_output=True, text=True).stdout
live = {}
for l in out.splitlines():
    p, n = l.rsplit(':', 1)
    p = p.split(':', 1)[1] if p.startswith(a.rev + ':') else p
    if not p.startswith('.planning/'):
        live[p] = int(n)

triage = {}
for l in open(a.triage, encoding='utf-8'):
    m = re.match(r'^\| T-\d+ \| (\S+) \| \S+ \| (\d+) \| (C\d) \| ([abc]) \|', l)
    if m and m.group(4) in ('b', 'c'):
        triage[m.group(1)] = (m.group(3), int(m.group(2)))

extra = {}
for l in open(a.extra, encoding='utf-8'):
    if not l.strip() or l.startswith('#'):
        continue
    c = l.rstrip('\n').split('\t')
    extra[c[0]] = (c[1], int(c[2]), c[3] if len(c) > 3 else '')

errs = []
groups = {}
import os
justified = set()
for mp in a.manifest:
    for l in open(mp, encoding='utf-8').read().split('\n')[1:]:
        c = l.split('\t')
        if len(c) < 7 or not c[0]:
            continue
        if c[1] == 'stays-residue' or 'KEPT-IN-KOTLIN:' in c[6]:
            justified.add(c[0].split('#')[0])
for p, (g, n, why) in sorted(extra.items()):
    if g in ('residue', 'stays-kotlin') and a.manifest and os.path.basename(p)[:-3] not in justified:
        errs.append(f'{p}: {g} row has no manifest row with disposition stays-residue or a KEPT-IN-KOTLIN note')
for p, n in sorted(live.items()):
    if p in extra:
        g, exp, _ = extra[p]
        if n != exp:
            errs.append(f'{p}: live {n} sites but the extra list says {exp}')
        groups[g] = groups.get(g, 0) + n
    elif p in triage:
        g = triage[p][0]
        if n > triage[p][1]:
            errs.append(f'{p}: live {n} sites exceeds the triage count {triage[p][1]}')
        groups[g] = groups.get(g, 0) + n
    else:
        errs.append(f'{p}: {n} live site(s) outside the exception list')
for p in extra:
    if p not in live:
        errs.append(f'{p}: named in the extra list but has no live site (stale row)')
print('live files=%d sites=%d' % (len(live), sum(live.values())))
for g, n in sorted(groups.items()):
    print(f'  {g}: {n}')
if errs:
    print('FIXTURE-03 CHECK FAILED')
    for e in errs:
        print(' -', e)
    sys.exit(1)
print('FIXTURE-03 CHECK OK')
