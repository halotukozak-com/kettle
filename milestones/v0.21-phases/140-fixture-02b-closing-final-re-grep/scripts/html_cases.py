#!/usr/bin/env python3
"""Render '<classname>#<name> PASS|FAIL|SKIP' lines from a Gradle HTML test report (the CI artifact
'test-reports-scala-<ver>' carries '**/build/reports/tests/**' only, no JUnit XML), in the same line format as cases.py.

usage: html_cases.py <module-dir-of-the-extracted-artifact> [<report-task-dir>=test]
e.g.   html_cases.py ci-art/kettle-compiler-plugin | LC_ALL=C sort > 140-AFTER-plugin.cases

Layout read: <module>/build/reports/tests/<task>/<fully.qualified.Class>/index.html lists the class's tests (rows
'<td class="success|failed|skipped">name</td>' or with an <a> link); a row whose link targets '<sub>/index.html' is a
dynamic-test container and is expanded recursively (its rows are reported under the parent class, matching cases.py).
"""
import html, os, re, sys

mod = sys.argv[1]
task = sys.argv[2] if len(sys.argv) > 2 else 'test'
root = os.path.join(mod, 'build', 'reports', 'tests', task)
ROW = re.compile(r'<td class="(success|failed|skipped|ignored)">\s*(?:<a href="([^"]*)">(.*?)</a>|(.*?))\s*</td>', re.S)
ST = {'success': 'PASS', 'failed': 'FAIL', 'skipped': 'SKIP', 'ignored': 'SKIP'}


def rows(path):
    text = open(path, encoding='utf-8').read()
    body = text.split('<table class="test-results', 1)
    body = body[1] if len(body) > 1 else text
    for m in ROW.finditer(body):
        cls, href, linked, plain = m.groups()
        yield ST[cls], href, html.unescape((linked if linked is not None else plain).strip())


def walk(cls, path, out):
    for st, href, name in rows(path):
        if href and href.endswith('/index.html') or (href and href.lower().endswith('index.html')):
            sub = os.path.join(os.path.dirname(path), requote(href))
            if os.path.exists(sub):
                walk(cls, sub, out)
                continue
        out.append(f'{cls}#{name} {st}')


def requote(h):
    from urllib.parse import unquote
    return unquote(h)


out = []
for d in sorted(os.listdir(root)):
    idx = os.path.join(root, d, 'index.html')
    if os.path.isdir(os.path.join(root, d)) and os.path.exists(idx) and d not in ('css', 'js'):
        walk(d, idx, out)
print('\n'.join(out))
