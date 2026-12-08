import { parseCompatibility } from '../src/lib/compatibility.mjs';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { TABLE } from './sync-docs.mjs';

const SITE = join(dirname(fileURLToPath(import.meta.url)), '..');
const REPO = join(SITE, '..');
const read = (path) => readFileSync(join(REPO, path), 'utf8');
const landing = readFileSync(join(SITE, 'src/pages/index.astro'), 'utf8');
const config = readFileSync(join(SITE, 'astro.config.mjs'), 'utf8');

const slugger = (heading) =>
  heading
    .toLowerCase()
    .replace(/[^\w\s-]/g, '')
    .trim()
    .replace(/\s+/g, '-');

const anchors = (markdown) =>
  new Set([...markdown.matchAll(/^#{1,6}\s+(.+?)\s*$/gm)].map((m) => slugger(m[1])));

// The landing page cuts code out of repository files by exact first and last line; a renamed line breaks the build.
test('every excerpt the landing page takes from usage.md starts and ends at a line that exists', () => {
  const usage = read('docs/guide/usage.md').split('\n');
  const calls = [...landing.matchAll(/excerpt\(\s*'docs\/guide\/usage\.md',\s*('(?:[^'\\]|\\.)*'),\s*('(?:[^'\\]|\\.)*')/g)];
  assert.ok(calls.length >= 4, `expected at least four usage.md excerpts, found ${calls.length}`);
  for (const [, first, last] of calls) {
    const a = eval(first);
    const b = eval(last);
    const start = usage.indexOf(a);
    assert.notEqual(start, -1, `usage.md has no line ${first}`);
    assert.notEqual(usage.indexOf(b, start), -1, `usage.md has no line ${last} after ${first}`);
  }
});

test('every internal link of the landing page reaches a page, a redirect or an anchor that exists', () => {
  const slugs = new Map(TABLE.map(({ slug, file }) => [slug, file]));
  const redirects = new Set([...config.matchAll(/'\/([\w-]+)':/g)].map((m) => m[1]));
  const links = [...landing.matchAll(/\$\{base\}\/([\w-]+)\/(#[\w-]+)?/g)];
  assert.ok(links.length > 0);
  for (const [, slug, anchor] of links) {
    assert.ok(slugs.has(slug) || redirects.has(slug), `the landing page links /${slug}/ but no page or redirect has that slug`);
    if (anchor && slugs.has(slug)) {
      const file = slugs.get(slug);
      const source = `docs/${file}`;
      assert.ok(anchors(read(source)).has(anchor.slice(1)), `${source} has no heading for ${anchor}`);
    }
  }
});

test('/supported/ redirects to the features page', () => {
  assert.match(config, /'\/supported':\s*'\/features'/);
});

test('the compatibility page parses against gradle.properties for the landing version matrix', () => {
  const parsed = parseCompatibility(read('docs/COMPATIBILITY.md'), read('gradle.properties'));
  assert.ok(parsed, 'parseCompatibility returned nothing');
});
