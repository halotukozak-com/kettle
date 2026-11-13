"""Sum tests/failures/skipped per module+task from Gradle HTML test reports.

Usage: python3 -I test-counts.py <reports-root> [header-comment ...]
Walks <reports-root>/<module>/build/reports/tests/<task>/index.html and prints TSV
(module, task, tests, failures, skipped) so before/after runs can be diffed.
"""
import re
import sys
from pathlib import Path

COUNTER = re.compile(r'<div class="counter">([0-9]+)</div>\s*<p>(tests|failures|skipped)</p>')


def main(root: Path, headers: list[str]) -> None:
    for h in headers:
        print(f"# {h}")
    print("# module\ttask\ttests\tfailures\tskipped")
    for index in sorted(root.glob("*/build/reports/tests/*/index.html")):
        found = {name: int(n) for n, name in COUNTER.findall(index.read_text())}
        module = index.relative_to(root).parts[0]
        task = index.parent.name
        print(f"{module}\t{task}\t{found['tests']}\t{found['failures']}\t{found['skipped']}")


if __name__ == "__main__":
    main(Path(sys.argv[1]), sys.argv[2:])
