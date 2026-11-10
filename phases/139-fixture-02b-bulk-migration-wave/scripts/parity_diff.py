#!/usr/bin/env python3
"""Classify the case-level difference between two cases.py renderings against Phase 139 manifests.

usage: parity_diff.py --before B.cases --after A.cases --manifest M.tsv [--manifest M2.tsv ...] [--classes A,B | --full] [--allow-added-class dev.kettle.plugin.fixture.PluginDeriveEmitChecksTest]

A line is '<classname>#<name> <PASS|FAIL|SKIP>'. Exit 1 when any difference is not explained:
  removed line    -> must match a migrate/split row (by name, or an extra_cases literal)
  status change   -> only FAIL->PASS is allowed (recorded as improvement); everything else is a regression
  added factory   -> must be PASS and its folder (text before ' -- ') must be listed in a migrate/split row
  added elsewhere -> only classes named by --allow-added-class (PASS only)
Every migrate/split folder must appear as a PASS factory line in AFTER.
"""
import argparse, re, sys

FACTORY = 'dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest'
SUFFIX = re.compile(r'\([A-Za-z0-9_.,\s]*\)$')


def load(p):
    d = {}
    for l in open(p, encoding='utf-8').read().split('\n'):
        if not l.strip():
            continue
        key, st = l.rsplit(' ', 1)
        d[key] = st
    return d


def norm(name):
    return SUFFIX.sub('', name)


def rows_of(paths):
    rows = []
    for p in paths:
        lines = [l for l in open(p, encoding='utf-8').read().split('\n') if l.strip() and not l.startswith('#')]
        for l in lines[1:]:
            c = l.split('\t')
            c += ['-'] * (7 - len(c))
            rows.append(dict(old=c[0], disp=c[1], folders=[] if c[2] == '-' else c[2].split(','),
                             extra=[] if c[5] == '-' else c[5].split(';')))
    return rows


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--before', required=True)
    ap.add_argument('--after', required=True)
    ap.add_argument('--manifest', action='append', required=True)
    ap.add_argument('--classes')
    ap.add_argument('--full', action='store_true')
    ap.add_argument('--allow-added-class', action='append', default=[])
    a = ap.parse_args()
    rows = rows_of(a.manifest)
    classes = set(a.classes.split(',')) if a.classes else None
    if not a.full and not classes:
        sys.exit('need --classes or --full')

    plan_folders = {f for r in rows if r['disp'] in ('migrate', 'split') for f in r['folders']}

    def in_scope(key):
        cls, name = key.split('#', 1)
        if a.full:
            return True
        if cls == FACTORY:
            return name.split(' -- ')[0] in plan_folders
        return cls.rsplit('.', 1)[-1] in classes

    B = {k: v for k, v in load(a.before).items() if in_scope(k)}
    A = {k: v for k, v in load(a.after).items() if in_scope(k)}
    migrated = {}
    for r in rows:
        if r['disp'] in ('migrate', 'split'):
            cls, name = r['old'].split('#', 1)
            migrated[(cls, name)] = r
            for e in r['extra']:
                migrated[(cls, e)] = r
    folders = {f for r in rows if r['disp'] in ('migrate', 'split') for f in r['folders']}
    bad, improved, removed, added = [], [], [], []
    for k, st in sorted(B.items()):
        cls, name = k.split('#', 1)
        short = cls.rsplit('.', 1)[-1]
        if k in A:
            if A[k] != st:
                (improved if (st, A[k]) == ('FAIL', 'PASS') else bad).append(f'{k}: {st} -> {A[k]}')
            continue
        if cls == FACTORY:
            bad.append(f'factory case vanished: {k}')
        elif (short, norm(name)) in migrated or (short, name) in migrated:
            removed.append(f'{k} [{st}]')
        else:
            bad.append(f'removed without a manifest row: {k} [{st}]')
    seen = set()
    for k, st in sorted(A.items()):
        if k in B:
            continue
        cls, name = k.split('#', 1)
        if cls == FACTORY:
            fd = name.split(' -- ')[0]
            if st != 'PASS':
                bad.append(f'added factory case not PASS: {k} {st}')
            elif fd not in folders:
                bad.append(f'added factory case for an unmanifested folder: {fd}')
            else:
                seen.add(fd)
                added.append(fd)
        elif cls in a.allow_added_class and st == 'PASS':
            added.append(k)
        else:
            bad.append(f'unexplained added case: {k} {st}')
    for f in sorted(folders - seen):
        if not any(k.startswith(FACTORY + '#' + f + ' -- ') and st == 'PASS' for k, st in A.items()):
            bad.append(f'manifest folder without a PASS factory case: {f}')
    print(f'removed={len(removed)} added={len(added)} fail_to_pass={len(improved)} unexplained={len(bad)}')
    for l in improved:
        print('IMPROVED', l)
    for l in bad:
        print('UNEXPLAINED', l)
    sys.exit(1 if bad else 0)


main()
