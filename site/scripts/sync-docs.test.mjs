import assert from 'node:assert/strict';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { afterEach, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { GROUPS, TABLE as REAL_TABLE, syncDocs, transform } from './sync-docs.mjs';

const dirs = [];

function tempDir() {
  const dir = mkdtempSync(join(tmpdir(), 'sync-docs-'));
  dirs.push(dir);
  return dir;
}

function write(root, files) {
  for (const [path, text] of Object.entries(files)) {
    const full = join(root, path);
    mkdirSync(dirname(full), { recursive: true });
    writeFileSync(full, text);
  }
}

const keep = (href) => href;

afterEach(() => {
  while (dirs.length) rmSync(dirs.pop(), { recursive: true, force: true });
});

test('front matter takes the title from the first H1 and removes it from the body', () => {
  const { frontmatter, body } = transform('# Usage\n\nIntro text.\n\n## Part\n\nMore.\n', { order: 3, resolveLink: keep });
  assert.equal(frontmatter.title, 'Usage');
  assert.deepEqual(frontmatter.sidebar, { order: 3 });
  assert.ok(!body.includes('# Usage\n'));
  assert.ok(body.includes('## Part'));
});

test('description is the first paragraph as plain text, at most 160 characters', () => {
  const short = transform('# T\n\nA `code` and a [link](x.md) and **bold**\nsecond line.\n', { order: 1, resolveLink: keep });
  assert.equal(short.frontmatter.description, 'A code and a link and bold second line.');
  const long = transform(`# T\n\n${'word '.repeat(80)}\n`, { order: 1, resolveLink: keep });
  assert.ok(long.frontmatter.description.length <= 160);
  assert.ok(long.frontmatter.description.endsWith('…'));
});

test('description skips blank lines, a legend line is still a paragraph, and a missing paragraph gives none', () => {
  const legend = transform('# T\n\n\n**Legend:** ✅ supported · ⚠️ partial\n', { order: 1, resolveLink: keep });
  assert.equal(legend.frontmatter.description, 'Legend: ✅ supported · ⚠️ partial');
  const none = transform('# T\n\n## Only a heading\n', { order: 1, resolveLink: keep });
  assert.equal(none.frontmatter.description, undefined);
});

test('a comment line inside a code fence is not an H1', () => {
  const markdown = '# Real\n\nText.\n\n```bash\n# not a heading\necho hi\n```\n';
  const { frontmatter, body } = transform(markdown, { order: 1, resolveLink: keep });
  assert.equal(frontmatter.title, 'Real');
  assert.ok(body.includes('# not a heading'));
});

test('a fenced block before the H1 does not supply the title', () => {
  const { frontmatter } = transform('```\n# fake\n```\n\n# Real\n\nText.\n', { order: 1, resolveLink: keep });
  assert.equal(frontmatter.title, 'Real');
});

test('a document without an H1 is rejected', () => {
  assert.throws(() => transform('Just text.\n', { order: 1, resolveLink: keep }), /H1/);
});

test('emoji legends pass through untouched', () => {
  const { body } = transform('# T\n\nIntro.\n\n| a |\n|---|\n| ✅ |\n| ⚠️ |\n| 🔭 |\n| ❌ |\n', { order: 1, resolveLink: keep });
  for (const mark of ['✅', '⚠️', '🔭', '❌']) assert.ok(body.includes(mark));
});

test('relative links are rewritten through resolveLink, anchors included', () => {
  const resolveLink = (href) => (href === 'usage.md#setup' ? '../usage/#setup' : href === 'usage.md' ? '../usage/' : null);
  const { body, leaving } = transform('# T\n\nSee [a](usage.md#setup) and [b](usage.md).\n', { order: 1, resolveLink });
  assert.ok(body.includes('[a](../usage/#setup)'));
  assert.ok(body.includes('[b](../usage/)'));
  assert.deepEqual(leaving, []);
});

test('links that leave the site become plain text and are reported', () => {
  const { body, leaving } = transform('# T\n\nSee [x](../contributing/architecture.md) and [`y`](other.md).\n', {
    order: 1,
    resolveLink: () => null,
  });
  assert.ok(body.includes('See x and `y`.'));
  assert.ok(!body.includes('architecture.md'));
  assert.deepEqual(leaving, ['../contributing/architecture.md', 'other.md']);
});

test('absolute urls and in-page anchors are left alone and not reported', () => {
  const calls = [];
  const resolveLink = (href) => {
    calls.push(href);
    return null;
  };
  const { leaving } = transform('# T\n\n[a](https://example.org/x) [b](#here) [c](mailto:a@b.c)\n', { order: 1, resolveLink });
  assert.deepEqual(calls, []);
  assert.deepEqual(leaving, []);
});

test('link syntax inside code fences and inline code is not rewritten', () => {
  const resolveLink = () => '../x/';
  const markdown = '# T\n\nUse `a](b.md)` here.\n\n```\n[c](d.md)\n```\n';
  const { body, leaving } = transform(markdown, { order: 1, resolveLink });
  assert.ok(body.includes('`a](b.md)`'));
  assert.ok(body.includes('[c](d.md)'));
  assert.deepEqual(leaving, []);
});

function fixture(files) {
  const srcDir = tempDir();
  write(srcDir, files);
  return { srcDir, outDir: join(tempDir(), 'out') };
}

const TABLE = [
  { file: 'guide/usage.md', slug: 'usage', order: 1, group: 'Guide', label: 'Usage' },
  { file: 'guide/overview.md', slug: 'overview', order: 2, group: 'Guide', label: 'Overview' },
  { file: 'COMPATIBILITY.md', slug: 'compatibility', order: 3, group: 'Reference', label: 'Compatibility', description: 'Tested versions.' },
];

const SOURCES = {
  'guide/usage.md': '# Usage\n\nHow to use it. See [overview](overview.md#how) and [compat](../COMPATIBILITY.md).\n',
  'guide/overview.md': '# Overview\n\nHow it works. See [usage](usage.md) and [architecture](../contributing/architecture.md).\n',
  'COMPATIBILITY.md': '# Compatibility\n\nWhat works. See [guide](guide/usage.md).\n',
};

test('syncDocs writes each page with front matter and rewritten links', () => {
  const { srcDir, outDir } = fixture(SOURCES);
  const { leaving } = syncDocs({ srcDir, outDir, table: TABLE });
  assert.deepEqual(readdirSync(outDir).sort(), ['compatibility.md', 'overview.md', 'usage.md']);
  const usage = readFileSync(join(outDir, 'usage.md'), 'utf8');
  assert.match(usage, /^---\ntitle: "Usage"\ndescription: "How to use it\. See overview and compat\."\nsidebar:\n {2}order: 1\n {2}label: "Usage"\n---\n/);
  assert.ok(usage.includes('[overview](/overview/#how)'));
  assert.ok(usage.includes('[compat](/compatibility/)'));
  assert.ok(readFileSync(join(outDir, 'compatibility.md'), 'utf8').includes('[guide](/usage/)'));
  assert.deepEqual(leaving, [{ file: 'guide/overview.md', href: '../contributing/architecture.md' }]);
  const overview = readFileSync(join(outDir, 'overview.md'), 'utf8');
  assert.ok(overview.includes('and architecture.'));
  assert.ok(!overview.includes('contributing'));
});

test('page links carry the site base so the link validator can check them', () => {
  const { srcDir, outDir } = fixture(SOURCES);
  syncDocs({ srcDir, outDir, table: TABLE, base: '/kettle/' });
  const usage = readFileSync(join(outDir, 'usage.md'), 'utf8');
  assert.ok(usage.includes('[overview](/kettle/overview/#how)'));
  assert.ok(usage.includes('[compat](/kettle/compatibility/)'));
});

test('a table description overrides the first paragraph', () => {
  const { srcDir, outDir } = fixture(SOURCES);
  syncDocs({ srcDir, outDir, table: TABLE });
  assert.match(readFileSync(join(outDir, 'compatibility.md'), 'utf8'), /description: "Tested versions\."/);
});

test('syncDocs removes stale generated files from the output folder', () => {
  const { srcDir, outDir } = fixture(SOURCES);
  write(outDir, { 'stale.md': 'old' });
  syncDocs({ srcDir, outDir, table: TABLE });
  assert.ok(!existsSync(join(outDir, 'stale.md')));
});

test('a guide page missing from the table fails the sync', () => {
  const { srcDir, outDir } = fixture({ ...SOURCES, 'guide/extra.md': '# Extra\n\nText.\n' });
  assert.throws(() => syncDocs({ srcDir, outDir, table: TABLE }), /guide\/extra\.md/);
});

test('a table row without a page fails the sync', () => {
  const sources = { ...SOURCES };
  delete sources['guide/overview.md'];
  const { srcDir, outDir } = fixture(sources);
  assert.throws(() => syncDocs({ srcDir, outDir, table: TABLE }), /guide\/overview\.md/);
});

test('a table row with the slug index is rejected', () => {
  const { srcDir, outDir } = fixture(SOURCES);
  const table = [...TABLE.slice(1), { file: 'guide/usage.md', slug: 'index', order: 1, group: 'Guide' }];
  assert.throws(() => syncDocs({ srcDir, outDir, table }), /index/);
});

test('duplicate slugs and unsafe slugs are rejected', () => {
  const { srcDir, outDir } = fixture(SOURCES);
  const duplicate = TABLE.map((row) => ({ ...row, slug: 'usage' }));
  assert.throws(() => syncDocs({ srcDir, outDir, table: duplicate }), /slug/);
  const unsafe = TABLE.map((row, i) => (i === 0 ? { ...row, slug: '../escape' } : row));
  assert.throws(() => syncDocs({ srcDir, outDir, table: unsafe }), /slug/);
});

const GUIDE_DIR = fileURLToPath(new URL('../../docs/guide/', import.meta.url));

test('the real table covers every guide page plus the compatibility page, and nothing else', () => {
  const pages = readdirSync(GUIDE_DIR).filter((name) => name.endsWith('.md')).map((name) => `guide/${name}`);
  const files = REAL_TABLE.map(({ file }) => file).sort();
  assert.deepEqual(files, [...pages, 'COMPATIBILITY.md'].sort());
});

test('every row has a group from the sidebar, a label of at most three words, and unique order', () => {
  const orders = new Set();
  for (const { file, group, label, order } of REAL_TABLE) {
    assert.ok(GROUPS.includes(group), `${file}: unknown group ${group}`);
    assert.ok(label && label.trim().split(/\s+/).length <= 3, `${file}: label needs at most 3 words`);
    assert.ok(!orders.has(order), `${file}: duplicate order ${order}`);
    orders.add(order);
  }
});

test('the groups are in the documented order and each is used', () => {
  assert.deepEqual(GROUPS, ['Start here', 'Using Kettle', 'Reference']);
  for (const group of GROUPS) assert.ok(REAL_TABLE.some((row) => row.group === group), `unused group ${group}`);
});

test('every real page gets a description of at most 160 characters', () => {
  const outDir = join(tempDir(), 'out');
  syncDocs({ srcDir: fileURLToPath(new URL('../../docs/', import.meta.url)), outDir });
  for (const { slug } of REAL_TABLE) {
    const text = readFileSync(join(outDir, `${slug}.md`), 'utf8');
    const description = /^description: (.*)$/m.exec(text)?.[1];
    assert.ok(description, `${slug}: no description`);
    assert.ok(JSON.parse(description).length <= 160, `${slug}: description too long`);
  }
});
