"""Gate for Phase 142 (DEDUP-11): lists real helper duplicate groups still present in a scan JSON.

Usage:
  python3 -I -B 142-group-check.py <scan.json> [--names a,b,c] [--module kettle-x] [--keep 142-KEEP.tsv]

<scan.json> is the output of 142-near-duplicate-scan.py. A "real" group has an exact (byte-identical body) group whose
occurrences, restricted to non-raw-string sites under src/test/kotlin or src/main/kotlin, span 2+ distinct files.
Fixture resources (src/test/resources) and examples/ are excluded: they are fixture source text, not helpers.

--names   only report groups whose function name is in the list
--module  only count occurrences whose path starts with '<module>/'
--keep    TSV (name<TAB>size<TAB>reason<TAB>justification<TAB>files) of groups allowed to remain; a group is covered when a
          row has the same name and size. Rows without a non-empty reason and justification are rejected.
Exit status 0 when no unexplained group remains, 1 otherwise.
"""
import json
import sys


def real(path):
    return '/resources/' not in path and not path.startswith('examples/') and (
        'src/test/kotlin' in path or 'src/main/kotlin' in path
    )


def main(argv):
    scan = json.load(open(argv[1]))
    names = None
    module = None
    keep = {}
    i = 2
    while i < len(argv):
        if argv[i] == '--names':
            names = set(argv[i + 1].split(','))
        elif argv[i] == '--module':
            module = argv[i + 1]
        elif argv[i] == '--keep':
            for n, line in enumerate(open(argv[i + 1], encoding='utf-8'), 1):
                if not line.strip() or line.startswith('#') or line.startswith('name\t'):
                    continue
                cols = line.rstrip('\n').split('\t')
                if len(cols) < 5 or not cols[2].strip() or not cols[3].strip():
                    print('invalid KEEP row %d: %r' % (n, line))
                    return 1
                keep[(cols[0], cols[1])] = cols[2]
        else:
            print('unknown argument ' + argv[i])
            return 2
        i += 2
    bad = 0
    for g in scan['exact']:
        if names is not None and g['name'] not in names:
            continue
        occ = [o for o in g['occ'] if real(o['path']) and not o['raw']]
        if module:
            occ = [o for o in occ if o['path'].startswith(module + '/')]
        if len({o['path'] for o in occ}) < 2:
            continue
        if (g['name'], str(g['size'])) in keep:
            continue
        bad += 1
        print('%d x %s (%dch): %s' % (len(occ), g['name'], g['size'], '; '.join('%s:%d' % (o['path'], o['line']) for o in occ)))
    print('unexplained groups: %d' % bad)
    return 1 if bad else 0


sys.exit(main(sys.argv))
