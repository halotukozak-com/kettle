#!/usr/bin/env python3
"""Read class/test counts, suite_sum, span and the sequential-validity ratio out of JUnit XML.

Usage:  parse-xml.py <module> [<module> ...]

Output: one line per module

    <module> classes=<n> tests=<n> suite_sum=<s> span=<s> ratio=<suite_sum/span>

then a final

    TOTAL classes=<n> tests=<n> span_max=<s> ratio_max=<r>

`span` = (max suite end) - (min suite start), which is the real in-JVM wall clock of test execution
and is valid under BOTH sequential and concurrent execution. Summed `time=` (`suite_sum`) is NOT a
wall-clock metric -- it double-counts concurrent seconds -- and is used here only inside the ratio.

The invariant for any leg claiming to be sequential is `ratio <= 1.15`; a parallel leg that is really
parallel has `ratio > 1.15` (classes overlapping in time).

Exits non-zero if any module has zero XML files.
"""

import glob
import sys
import xml.etree.ElementTree as ET
from datetime import datetime, timezone

TS_FORMATS = ('%Y-%m-%dT%H:%M:%S.%f', '%Y-%m-%dT%H:%M:%S')


def parse_timestamp(raw: str) -> float:
    """Gradle writes `2026-09-22T14:49:41.477Z`, but a fractionless form is legal too."""
    text = raw.strip()
    if text.endswith('Z'):
        text = text[:-1]
    for fmt in TS_FORMATS:
        try:
            return datetime.strptime(text, fmt).replace(tzinfo=timezone.utc).timestamp()
        except ValueError:
            continue
    raise ValueError(f'unparseable testsuite timestamp: {raw!r}')


def main() -> int:
    if len(sys.argv) < 2:
        print('usage: parse-xml.py <module> [<module> ...]', file=sys.stderr)
        return 2

    tot_classes = tot_tests = 0
    span_max = 0.0
    ratio_max = 0.0

    for module in sys.argv[1:]:
        files = sorted(glob.glob(f'{module}/build/test-results/test/TEST-*.xml'))
        if not files:
            print(f'ERROR: no TEST-*.xml under {module}/build/test-results/test/', file=sys.stderr)
            return 1

        starts, ends = [], []
        suite_sum = 0.0
        classes = tests = 0
        for f in files:
            root = ET.parse(f).getroot()
            t = float(root.get('time'))
            classes += 1
            tests += int(root.get('tests'))
            start = parse_timestamp(root.get('timestamp'))
            starts.append(start)
            ends.append(start + t)
            suite_sum += t

        span = max(ends) - min(starts)
        # A zero span is itself a finding, not a crash.
        ratio = float('inf') if span <= 0.0 else suite_sum / span

        print(f'{module} classes={classes} tests={tests} '
              f'suite_sum={suite_sum:.3f} span={span:.3f} '
              f'ratio={"inf" if ratio == float("inf") else f"{ratio:.3f}"}')

        tot_classes += classes
        tot_tests += tests
        span_max = max(span_max, span)
        if ratio != float('inf'):
            ratio_max = max(ratio_max, ratio)
        else:
            ratio_max = float('inf')

    print(f'TOTAL classes={tot_classes} tests={tot_tests} span_max={span_max:.3f} '
          f'ratio_max={"inf" if ratio_max == float("inf") else f"{ratio_max:.3f}"}')
    return 0


if __name__ == '__main__':
    sys.exit(main())
