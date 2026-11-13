"""Near-duplicate scan for Phase 142 (DEDUP-11).

Usage: python3 -I -B 142-near-duplicate-scan.py <repo-root> <out.json> [threshold=0.75]

Uses the same function extractor as 142-duplicate-scan.py, then reports:
  - exact groups (same normalized body, 2+ files), each occurrence flagged in_raw_string when the declaration
    sits inside a Kotlin triple-quoted literal (fixture source text, not a real helper);
  - near groups: same function NAME in 2+ files, bodies NOT all byte-identical, token similarity >= threshold
    (single-linkage clusters). Kind LIT = identical once string/number literals are masked (pure parameterizable
    variation); kind SIM = similar but structurally different.
Identifier-level matching is deliberately by name: a different-name copy is out of scope for this scan.
"""
import os, re, sys, json, hashlib, collections, difflib

root = sys.argv[1]
threshold = float(sys.argv[3]) if len(sys.argv) > 3 else 0.75
sig = re.compile(r'^(\s*)((?:private|internal|public)\s+)?(?:inline\s+)?fun\s+(?:<[^>]*>\s+)?([\w.<>?, ]+\.)?(\w+)\s*\(', re.M)
tok = re.compile(r'"(?:\\.|[^"\\])*"|\d[\w.]*|\w+|[^\s\w]')

funcs = []
for dp, dn, fn in os.walk(root):
    dn[:] = [d for d in dn if d not in ('build', '.git', '.gradle', 'node_modules', '.planning', 'out', 'target')]
    for f in fn:
        if not f.endswith('.kt'):
            continue
        p = os.path.join(dp, f)
        s = open(p, encoding='utf-8', errors='ignore').read()
        for m in sig.finditer(s):
            i = m.end(); depth = 1
            while i < len(s) and depth:
                depth += {'(': 1, ')': -1}.get(s[i], 0); i += 1
            k = i
            while k < len(s) and s[k] not in '{=':
                k += 1
            if k >= len(s):
                continue
            if s[k] == '{':
                d = 0; e = k
                while e < len(s):
                    if s[e] == '{': d += 1
                    elif s[e] == '}':
                        d -= 1
                        if d == 0:
                            e += 1; break
                    e += 1
            else:
                e = s.find('\n\n', k); e = len(s) if e < 0 else e
                nl = s.find('\n' + m.group(1) + 'fun', k); e = min(e, nl) if nl > 0 else e
            body = s[m.start():e]
            norm = re.sub(r'\s+', ' ', re.sub(r'//[^\n]*', '', body)).strip()
            norm = re.sub(r'^(private|internal|public) ', '', norm)
            if norm.count(' ') < 6:
                continue
            raw = s.count('"""', 0, m.start()) % 2 == 1
            line = s.count('\n', 0, m.start()) + 1
            name = (m.group(3) or '') + m.group(4)
            lit = re.sub(r'"(?:\\.|[^"\\])*"', '"S"', norm)
            lit = re.sub(r'\b\d[\w.]*', 'N', lit)
            funcs.append(dict(path=p.replace(root + '/', ''), line=line, name=name, size=len(norm), raw=raw,
                              norm=norm, lit=lit, tokens=tok.findall(norm)))

exact = collections.defaultdict(list)
for fn in funcs:
    exact[hashlib.sha1(fn['norm'].encode()).hexdigest()].append(fn)
exact_out = []
for h, occ in exact.items():
    if len({o['path'] for o in occ}) >= 2:
        exact_out.append(dict(name=occ[0]['name'], size=occ[0]['size'],
                              occ=[dict(path=o['path'], line=o['line'], raw=o['raw']) for o in occ]))

by_name = collections.defaultdict(list)
for fn in funcs:
    by_name[fn['name']].append(fn)

near_out = []
for name, occ in by_name.items():
    if len({o['path'] for o in occ}) < 2 or len(occ) > 40:
        continue
    parent = list(range(len(occ)))
    def find(x):
        while parent[x] != x:
            parent[x] = parent[parent[x]]; x = parent[x]
        return x
    for a in range(len(occ)):
        for b in range(a + 1, len(occ)):
            if occ[a]['path'] == occ[b]['path']:
                continue
            if occ[a]['norm'] == occ[b]['norm'] or occ[a]['lit'] == occ[b]['lit']:
                parent[find(a)] = find(b); continue
            ta, tb = occ[a]['tokens'], occ[b]['tokens']
            if min(len(ta), len(tb)) / max(len(ta), len(tb)) < threshold:
                continue
            if difflib.SequenceMatcher(None, ta, tb, autojunk=False).ratio() >= threshold:
                parent[find(a)] = find(b)
    clusters = collections.defaultdict(list)
    for i in range(len(occ)):
        clusters[find(i)].append(occ[i])
    for members in clusters.values():
        if len({m['path'] for m in members}) < 2:
            continue
        if len({m['norm'] for m in members}) < 2:
            continue  # fully exact -> already an exact group
        kind = 'LIT' if len({m['lit'] for m in members}) == 1 else 'SIM'
        variants = collections.Counter(m['norm'] for m in members)
        near_out.append(dict(name=name, kind=kind, files=len({m['path'] for m in members}),
                             variants=len(variants), raw_all=all(m['raw'] for m in members),
                             occ=[dict(path=m['path'], line=m['line'], size=m['size'], raw=m['raw']) for m in members]))
near_out.sort(key=lambda g: (-g['files'], g['name']))
json.dump(dict(exact=exact_out, near=near_out, threshold=threshold), open(sys.argv[2], 'w'), indent=1)
real_near = [g for g in near_out if not g['raw_all']]
print(f'functions scanned: {len(funcs)}')
print(f'exact groups: {len(exact_out)}; in-raw-string-only groups: {sum(1 for g in exact_out if all(o["raw"] for o in g["occ"]))}')
print(f'near groups (threshold {threshold}): {len(near_out)}; excluding raw-string-only: {len(real_near)}')
print(f'  LIT={sum(1 for g in real_near if g["kind"] == "LIT")} SIM={sum(1 for g in real_near if g["kind"] == "SIM")}')
