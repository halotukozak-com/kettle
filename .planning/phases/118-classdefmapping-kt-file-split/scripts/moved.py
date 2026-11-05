#!/usr/bin/env python3
"""Check that lines <first>..<last> of ClassDefMapping.kt at <git-ref> appear verbatim, as one contiguous
run, exactly once in <new-path> (working tree).

usage: moved.py <git-ref> <first-line> <last-line> <new-path>

Blank lines are ignored on both sides; every other line must match exactly, indentation included (this
phase moves top-level declarations to top level, so no re-indentation is expected). Prints
MOVED <first>-<last> -> <new-path>: <n> lines hits=<k> and exits 0 only when hits == 1.
Run from the repository root.
"""
import subprocess
import sys

OLD = 'kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt'


def main() -> int:
    if len(sys.argv) != 5:
        print(__doc__)
        return 2
    ref, first, last, new_path = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), sys.argv[4]
    old = subprocess.run(['git', 'show', f'{ref}:{OLD}'], capture_output=True, text=True, check=True).stdout.split('\n')
    block = [line for line in old[first - 1:last] if line.strip()]
    with open(new_path, encoding='utf-8') as handle:
        current = [line.rstrip('\n') for line in handle if line.strip()]
    n = len(block)
    hits = sum(1 for k in range(len(current) - n + 1) if current[k:k + n] == block)
    print(f'MOVED {first}-{last} -> {new_path}: {n} lines hits={hits}')
    return 0 if hits == 1 else 1


if __name__ == '__main__':
    sys.exit(main())
