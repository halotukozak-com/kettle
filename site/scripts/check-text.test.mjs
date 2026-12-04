import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { afterEach, test } from 'node:test';
import { checkMarkdownSources, checkText, checkTextDir } from './check-text.mjs';

const dirs = [];

afterEach(() => {
  while (dirs.length) rmSync(dirs.pop(), { recursive: true, force: true });
});

const page = (body) => `<html><head><title>T</title></head><body><main>${body}</main></body></html>`;
const rules = (body) => checkText(page(body)).map(({ rule }) => rule);

test('a clean page passes', () => {
  assert.deepEqual(rules('<p>Kettle derives <code>TASTy</code> from a Kotlin jar.</p>'), []);
});

test('UTF-8, SHA-256 and similar hyphenated names are not identifiers', () => {
  assert.deepEqual(rules('<p>UTF-8 text, a SHA-256 digest, JDK-21, and X-11.</p>'), []);
});

test('a phase reference is a violation', () => {
  assert.deepEqual(rules('<p>Shipped in Phase 42.</p>'), ['phase-reference']);
});

test('a requirement identifier from the allow-list is a violation', () => {
  assert.deepEqual(rules('<p>Covered by DOCS-01 and SITE-12.</p>'), ['requirement-id', 'requirement-id']);
});

test('an identifier is a violation everywhere, including after "tracked as"', () => {
  assert.deepEqual(rules('<code>[inner class; tracked as INNER-01]</code>'), ['requirement-id']);
  assert.deepEqual(rules('<p>The gap INNER-01 is open.</p>'), ['requirement-id']);
});

test('identifiers inside code blocks are scanned too', () => {
  assert.deepEqual(rules('<pre><code><span>// see </span><span>PINS-03</span></code></pre>'), ['requirement-id']);
});

test('an absolute home path is a violation', () => {
  assert.deepEqual(rules('<p>Edit /Users/someone/project/build.gradle.kts.</p>'), ['absolute-path']);
});

test('the self-hosted wording is a violation', () => {
  assert.deepEqual(rules('<p>A self-hosted runner.</p>'), ['self-hosted']);
});

test('publication and openness claims are violations', () => {
  assert.deepEqual(rules('<p>Kettle is now available on Maven Central.</p>'), ['maven-central-claim']);
  assert.deepEqual(rules('<p>Kettle is open source.</p>'), ['openness-claim']);
  assert.deepEqual(rules('<p>See the public repository.</p>'), ['openness-claim']);
});

test('script and style contents are not scanned, tag attributes are not text', () => {
  const html =
    '<html><head><style>.a{content:"Phase 1"}</style><script>var s="DOCS-01"</script></head><body><a title="Phase 9" href="/x/">ok</a></body></html>';
  assert.deepEqual(checkText(html), []);
});

test('checkTextDir reports the page of each violation and ignores clean pages', () => {
  const dir = mkdtempSync(join(tmpdir(), 'check-text-'));
  dirs.push(dir);
  mkdirSync(join(dir, 'usage'));
  writeFileSync(join(dir, 'index.html'), page('<p>Fine.</p>'));
  writeFileSync(join(dir, 'usage', 'index.html'), page('<p>Phase 7 and self-hosted.</p>'));
  const { violations, htmlFiles } = checkTextDir(dir);
  assert.equal(htmlFiles, 2);
  assert.equal(violations.length, 2);
  assert.ok(violations.every((violation) => violation.startsWith('usage/index.html:')));
});

test('a missing directory is a violation', () => {
  assert.equal(checkTextDir(join(tmpdir(), 'no-such-dir-for-check-text')).violations.length, 1);
});

test('checkMarkdownSources reads the front-page files and the docs and examples trees', () => {
  const repo = mkdtempSync(join(tmpdir(), 'check-text-md-'));
  mkdirSync(join(repo, 'docs', 'guide'), { recursive: true });
  mkdirSync(join(repo, 'examples', 'demo', 'build'), { recursive: true });
  writeFileSync(join(repo, 'README.md'), '# Kettle\n');
  writeFileSync(join(repo, 'docs', 'guide', 'usage.md'), 'Added in Phase 12.\n');
  writeFileSync(join(repo, 'examples', 'demo', 'README.md'), 'Runs on a self-hosted runner.\n');
  writeFileSync(join(repo, 'examples', 'demo', 'build', 'notes.md'), 'Phase 3\n');
  mkdirSync(join(repo, 'docs', 'contributing'));
  writeFileSync(join(repo, 'docs', 'contributing', 'release.md'), 'Builds 0.1.0-SNAPSHOT locally.\n');
  writeFileSync(join(repo, 'docs', 'guide', 'runtime.md'), 'Use 0.1.0-SNAPSHOT, see unsup151 and the GSD plan.\n');
  const { violations, markdownFiles } = checkMarkdownSources(repo);
  assert.equal(markdownFiles, 5);
  assert.deepEqual(violations.sort(), [
    'docs/guide/runtime.md: fixture-id "unsup151"',
    'docs/guide/runtime.md: planning-tool "GSD"',
    'docs/guide/runtime.md: snapshot-version "0.1.0-SNAPSHOT"',
    'docs/guide/usage.md: phase-reference "Phase 12"',
    'examples/demo/README.md: self-hosted "self-hosted"',
  ]);
  rmSync(repo, { recursive: true, force: true });
});

test('the repository markdown sources pass', () => {
  const { violations } = checkMarkdownSources(fileURLToPath(new URL('../..', import.meta.url)));
  assert.deepEqual(violations, []);
});
