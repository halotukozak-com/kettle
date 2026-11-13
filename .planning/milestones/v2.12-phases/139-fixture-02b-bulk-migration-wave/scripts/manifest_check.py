#!/usr/bin/env python3
"""Verify a Phase 139 migration manifest against a worktree.

usage: manifest_check.py --manifest M.tsv --root WORKTREE [--classes A,B] [--prefix p1,p2] [--floor-rev REV] [--final]

Manifest columns (TSV, header row required):
  old_test | disposition | folders | expects | checks | extra_cases | notes
  old_test     ClassName#original test name (no trailing parens)
  disposition  migrate | split | stays-derive-only | stays-residue
  folders      comma list of fixture folder names, or '-'
  expects      comma list aligned with folders: success|compile-success|compile-error|runtime-error|crash ('?' only in a seed)
  checks       comma list of '+'-joined token groups aligned with folders (or one group applied to every folder), or '-'
               tokens: W S files wm blank xa jt rt ij dj nds
  extra_cases  ';'-separated literal case names (parameterised originals), or '-'
  notes        free text. Waiver grammar: REREAD-NOT-IN-ORIGINAL:<tokens>:<why> or KEPT-IN-KOTLIN:<tokens>:<why> (tokens comma list, may include the pseudo-token expect);
               only the listed tokens are waived. A disposition change needs a note starting DISPOSITION:
  tokens       W S files wm blank xa jt rt ij dj nds scope (scope = runtimeBackingSkipScope present)
"""
import argparse, os, re, subprocess, sys

TEST_DIR = 'kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/'
FIX_DIR = 'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/'
WAIVERS = ('REREAD-NOT-IN-ORIGINAL:', 'KEPT-IN-KOTLIN:')
PERFOLDER = {'W', 'S', 'blank', 'xa', 'jt', 'rt', 'ij', 'nds', 'dj'}


def waived_tokens(note):
    '''Waiver note grammar: <KIND>:<tok,tok|expect>:<free text>; returns the waived token set.'''
    for w in WAIVERS:
        if note.startswith(w):
            parts = note.split(':', 2)
            return {t for t in parts[1].split(',') if t} if len(parts) > 1 else set()
    return set()
EXPECTS = {'success', 'compile-success', 'compile-error', 'runtime-error', 'crash'}


def read_manifest(text):
    rows = []
    lines = [l for l in text.split('\n') if l.strip() and not l.startswith('#')]
    for l in lines[1:]:
        c = l.split('\t')
        c += ['-'] * (7 - len(c))
        rows.append(dict(old=c[0], disp=c[1], folders=[] if c[2] == '-' else c[2].split(','),
                         expects=[] if c[3] == '-' else c[3].split(','),
                         checks=[] if c[4] == '-' else c[4].split(','),
                         extra=[] if c[5] == '-' else c[5].split(';'), notes=c[6]))
    return rows


def toks(group):
    return set() if group in ('-', '') else set(group.split('+'))


def props(path):
    out = {}
    with open(path, encoding='utf-8') as f:
        for l in f:
            l = l.strip()
            if l and not l.startswith('#') and '=' in l:
                k, v = l.split('=', 1)
                out[k.strip()] = v.strip()
    return out


def present(token, p, d):
    ec = [t.strip() for t in p.get('emitChecks', '').split(',')]
    has_ew = os.path.exists(os.path.join(d, 'expected.warnings'))
    return {
        'W': 'no-kettle-warnings' in ec or has_ew,
        'S': 'no-runtime-backing-skips' in ec,
        'nds': 'no-derived-skips' in ec,
        'files': any(k in p for k in ('expectFiles', 'expectNoFiles', 'expectClassWithoutTasty')),
        'wm': has_ew or any(k in p for k in ('noWarningsMentioning', 'expectWarningCount')),
        'blank': p.get('expectConsumerOutputBlank', '').lower() == 'true',
        'xa': 'kotlincArgs' in p, 'jt': 'jvmTarget' in p,
        'scope': 'runtimeBackingSkipScope' in p,
        'rt': 'consumerClasspath' in p, 'ij': 'invokeClasspath' in p,
        'dj': p.get('mode', '') == 'new-plugin-derive(derived-jar-mode)',
    }.get(token, None)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--manifest', required=True)
    ap.add_argument('--root', required=True)
    ap.add_argument('--classes')
    ap.add_argument('--prefix')
    ap.add_argument('--floor-rev')
    ap.add_argument('--final', action='store_true')
    a = ap.parse_args()
    errs = []
    rows = read_manifest(open(a.manifest, encoding='utf-8').read())
    only = set(a.classes.split(',')) if a.classes else None
    claimed = set()
    for r in rows:
        cls = r['old'].split('#')[0]
        name = r['old'].split('#', 1)[1]
        if only and cls not in only:
            continue
        src_path = os.path.join(a.root, TEST_DIR, cls + '.kt')
        src = open(src_path, encoding='utf-8').read() if os.path.exists(src_path) else ''
        defined = ('fun `' + name + '`') in src
        if r['disp'] == 'migrate':
            if defined:
                errs.append(f'{r["old"]}: migrate row but the original @Test still exists')
        elif not defined:
            errs.append(f'{r["old"]}: {r["disp"]} row but the Kotlin test is gone')
        if r['disp'] in ('migrate', 'split'):
            if not r['folders'] and r['disp'] == 'migrate':
                errs.append(f'{r["old"]}: migrate row without folders')
            for i, fd in enumerate(r['folders']):
                claimed.add(fd)
                d = os.path.join(a.root, FIX_DIR, fd)
                sp = os.path.join(d, 'setup.properties')
                if not os.path.exists(sp):
                    errs.append(f'{r["old"]}: folder {fd} missing setup.properties')
                    continue
                p = props(sp)
                exp = r['expects'][i] if i < len(r['expects']) else '?'
                if exp == '?' and a.final:
                    errs.append(f'{r["old"]}: expect still "?" for {fd}')
                elif exp != '?' and exp not in EXPECTS:
                    errs.append(f'{r["old"]}: bad expect {exp}')
                elif exp != '?' and p.get('expect', '').lower() != exp:
                    errs.append(f'{fd}: setup expect={p.get("expect")} but manifest says {exp}')
                if len(r['checks']) == 1:
                    grp = toks(r['checks'][0])
                elif i < len(r['checks']):
                    grp = toks(r['checks'][i])
                else:
                    grp = set()
                for t in grp:
                    ok = present(t, p, d)
                    if ok is None:
                        errs.append(f'{fd}: unknown token {t}')
                    elif not ok:
                        errs.append(f'{fd}: manifest claims {t} but setup.properties/expected.warnings lacks it')
    # orphan check
    if a.prefix:
        fx = os.path.join(a.root, FIX_DIR)
        for d in sorted(os.listdir(fx)):
            if any(d.startswith(p + '-') for p in a.prefix.split(',')) and d not in claimed and not only:
                errs.append(f'orphan fixture folder not in manifest: {d}')
    # floor check
    waived = 0
    if a.floor_rev:
        rel = os.path.relpath(os.path.abspath(a.manifest), subprocess.check_output(['git', '-C', a.root, 'rev-parse', '--show-toplevel'], text=True).strip())
        floor_txt = subprocess.run(['git', '-C', a.root, 'show', f'{a.floor_rev}:{rel}'], capture_output=True, text=True)
        if floor_txt.returncode != 0:
            errs.append(f'cannot read floor manifest {a.floor_rev}:{rel}')
        else:
            floor = {r['old']: r for r in read_manifest(floor_txt.stdout)}
            now = {r['old']: r for r in rows}
            for k, fr in floor.items():
                if only and k.split('#')[0] not in only:
                    continue
                if k not in now:
                    errs.append(f'floor row removed: {k}')
                    continue
                nr = now[k]
                waive = waived_tokens(nr['notes'])
                ftoks = set().union(*[toks(g) for g in fr['checks']]) if fr['checks'] else set()
                need_pf = (ftoks & PERFOLDER) - waive
                need_row = (ftoks - PERFOLDER) - waive
                ngroups = []
                for i in range(max(len(nr['folders']), 1)):
                    if len(nr['checks']) == 1:
                        ngroups.append(toks(nr['checks'][0]))
                    elif i < len(nr['checks']):
                        ngroups.append(toks(nr['checks'][i]))
                    else:
                        ngroups.append(set())
                if nr['folders']:
                    for i, g in enumerate(ngroups):
                        miss = need_pf - g
                        if miss:
                            errs.append(f'{k}: folder {nr["folders"][i]} lacks per-folder tokens {sorted(miss)} from the floor')
                union = set().union(*ngroups) if ngroups else set()
                if need_row - union:
                    errs.append(f'{k}: row-level tokens {sorted(need_row - union)} dropped below the floor')
                if waive:
                    waived += 1
                fe = [e for e in fr['expects'] if e != '?']
                ne = nr['expects']
                if 'success' in fe and 'success' not in ne and 'expect' not in waive:
                    errs.append(f'{k}: expect downgraded from success (floor) to {ne}')
                if 'runtime-error' in fe and 'runtime-error' not in ne and 'expect' not in waive:
                    errs.append(f'{k}: expect downgraded from runtime-error (floor) to {ne}')
                if fr['disp'] != nr['disp'] and not nr['notes'].startswith('DISPOSITION:'):
                    errs.append(f'{k}: disposition {fr["disp"]} -> {nr["disp"]} without a DISPOSITION: note')
    if errs:
        print('MANIFEST CHECK FAILED')
        for e in errs:
            print(' -', e)
        sys.exit(1)
    print(f'MANIFEST CHECK OK rows={len(rows)} waivers={waived}')


main()
