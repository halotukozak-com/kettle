import os, re, sys, hashlib, collections, json
root = sys.argv[1]
sig = re.compile(r'^(\s*)((?:private|internal|public)\s+)?(?:inline\s+)?fun\s+(?:<[^>]*>\s+)?([\w.<>?, ]+\.)?(\w+)\s*\(', re.M)
groups = collections.defaultdict(list)
for dp, dn, fn in os.walk(root):
    dn[:] = [d for d in dn if d not in ('build', '.git', '.gradle', 'node_modules', '.planning')]
    for f in fn:
        if not f.endswith('.kt'): continue
        p = os.path.join(dp, f); s = open(p, encoding='utf-8', errors='ignore').read()
        for m in sig.finditer(s):
            i = m.end(); depth = 1
            while i < len(s) and depth:
                depth += {'(':1, ')':-1}.get(s[i], 0); i += 1
            j = i
            while j < len(s) and s[j] not in '{=\n': j += 1
            # skip return type up to body start
            k = i
            while k < len(s) and s[k] not in '{=': 
                if s[k] == '\n' and s[k+1:k+2].strip() == '' and False: break
                k += 1
            if k >= len(s): continue
            if s[k] == '{':
                d = 0; e = k
                while e < len(s):
                    if s[e] == '{': d += 1
                    elif s[e] == '}':
                        d -= 1
                        if d == 0: e += 1; break
                    e += 1
            else:
                e = s.find('\n\n', k); e = len(s) if e < 0 else e
                nl = s.find('\n' + m.group(1) + 'fun', k); e = min(e, nl) if nl > 0 else e
            body = s[m.start():e]
            norm = re.sub(r'\s+', ' ', re.sub(r'//[^\n]*', '', body)).strip()
            norm = re.sub(r'^(private|internal|public) ', '', norm)
            if norm.count(' ') < 6: continue
            line = s.count('\n', 0, m.start()) + 1
            groups[hashlib.sha1(norm.encode()).hexdigest()].append((p.replace(root + '/', ''), line, (m.group(3) or '') + m.group(4), len(norm)))
out = []
for h, occ in groups.items():
    files = {o[0] for o in occ}
    if len(files) >= 2:
        out.append((len(files), occ[0][2], occ[0][3], sorted(occ)))
out.sort(key=lambda x: (-x[0] * x[2]))
print(len(out), 'duplicate groups;', sum(o[0] - 1 for o in out), 'redundant copies')
for n, name, size, occ in out[:60]:
    mods = sorted({o[0].split('/')[0] for o in occ})
    print(f'{n:3d}x {size:5d}ch {name:45s} {",".join(mods)}')
json.dump(out, open(sys.argv[2], 'w'), indent=1)
