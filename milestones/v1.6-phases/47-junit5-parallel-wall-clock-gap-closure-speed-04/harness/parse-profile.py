#!/usr/bin/env python3
"""Read the three target Test tasks' OWN durations out of a Gradle profile report.

Usage:  parse-profile.py <build/reports/profile/profile-*.html>

Output: one `<taskpath> <seconds>` line per target Test task, then a final `SUM <seconds>` line.

This is Phase 45's primary metric, re-derived from each run's own profile report. Exits non-zero if
fewer than three target tasks are found -- a silently 2-task sum is exactly the kind of number that
manufactures a false ratio.
"""

import re
import sys

WANT = {':kettle-model:test', ':kettle-mapper:test', ':kettle-metadata-frontend:test'}

ROW = re.compile(
    r'<td[^>]*>(:[A-Za-z0-9:_\-]+)</td>\s*\n?<td class="numeric">([0-9.]+)(m?s)</td>'
)


def main() -> int:
    if len(sys.argv) != 2:
        print('usage: parse-profile.py <profile.html>', file=sys.stderr)
        return 2

    with open(sys.argv[1], encoding='utf-8', errors='replace') as fh:
        s = fh.read()

    found = {}
    total = 0.0
    for m in ROW.finditer(s):
        name, val, unit = m.group(1), float(m.group(2)), m.group(3)
        if unit == 'ms':
            val /= 1000.0
        if name in WANT and name not in found:
            found[name] = val
            print(f'{name} {val:.3f}')
            total += val

    if len(found) < len(WANT):
        missing = sorted(WANT - set(found))
        print(f'ERROR: only {len(found)}/3 target Test tasks found in {sys.argv[1]}; '
              f'missing {missing}', file=sys.stderr)
        return 1

    print(f'SUM {total:.3f}')
    return 0


if __name__ == '__main__':
    sys.exit(main())
