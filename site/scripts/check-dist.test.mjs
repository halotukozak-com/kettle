import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { afterEach, test } from 'node:test';
import { checkDist } from './check-dist.mjs';

const dirs = [];

function tree(files) {
  const root = mkdtempSync(join(tmpdir(), 'check-dist-'));
  dirs.push(root);
  for (const [path, text] of Object.entries(files)) {
    const full = join(root, path);
    mkdirSync(dirname(full), { recursive: true });
    writeFileSync(full, text);
  }
  return root;
}

const GOOD = {
  'index.html': '<html><body><a href="https://example.org/x">x</a></body></html>',
  'pagefind/pagefind.js': '',
};

afterEach(() => {
  while (dirs.length) rmSync(dirs.pop(), { recursive: true, force: true });
});

test('a complete tree passes and counts its html files', () => {
  const result = checkDist(tree({ ...GOOD, 'usage/index.html': '<p>hi</p>' }));
  assert.deepEqual(result.violations, []);
  assert.equal(result.htmlFiles, 2);
});

test('missing index.html is a violation', () => {
  const { violations } = checkDist(tree({ 'pagefind/pagefind.js': '', 'usage/index.html': '' }));
  assert.equal(violations.length, 1);
  assert.match(violations[0], /index\.html/);
});

test('missing pagefind directory is a violation', () => {
  const { violations } = checkDist(tree({ 'index.html': '<p>hi</p>' }));
  assert.equal(violations.length, 1);
  assert.match(violations[0], /pagefind/);
});

test('a missing dist directory is a violation', () => {
  const { violations } = checkDist(join(tmpdir(), 'check-dist-does-not-exist'));
  assert.equal(violations.length, 1);
});

for (const [name, tag] of [
  ['script src', '<script src="https://cdn.example.net/a.js"></script>'],
  ['stylesheet link', '<link rel="stylesheet" href="https://fonts.example.net/a.css">'],
  ['img src', '<img src="https://img.example.net/a.png">'],
]) {
  test(`${name} to a third-party origin is a violation`, () => {
    const { violations } = checkDist(tree({ ...GOOD, 'usage/index.html': `<html>${tag}</html>` }));
    assert.equal(violations.length, 1);
    assert.match(violations[0], /usage\/index\.html/);
    assert.match(violations[0], /example\.net/);
  });
}

test('the own origin and localhost are allowed', () => {
  const html = '<script src="https://docs.example.org/a.js"></script><img src="http://localhost:4321/a.png">';
  const root = tree({ ...GOOD, 'usage/index.html': html });
  assert.deepEqual(checkDist(root, { siteOrigin: 'https://docs.example.org' }).violations, []);
  assert.equal(checkDist(root).violations.length, 1);
});

test('relative references are allowed', () => {
  const html = '<script src="/a.js"></script><link rel="stylesheet" href="../a.css">';
  assert.deepEqual(checkDist(tree({ ...GOOD, 'usage/index.html': html })).violations, []);
});
