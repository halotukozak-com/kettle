import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

const REPO = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const SELF = 'site/scripts/deleted-docs.test.mjs';

// Pages that were merged or removed. Nothing in the repository, code and comments included, may name them again.
const DELETED = [
  'version-configuration',
  'tasty-version-target',
  'contributing/modules.md',
  'contributing/publishing.md',
  'guide/feature-parity',
  'guide/supported.md',
  'guide/configuration.md',
  'guide/troubleshooting.md',
  'docs/README.md',
];

// The list of tracked files outgrew execFileSync's default 1 MiB output limit.
const MAX_LISTING_BYTES = 64 * 1024 * 1024;

const tracked = () =>
  execFileSync('git', ['ls-files', '-z'], { cwd: REPO, encoding: 'utf8', maxBuffer: MAX_LISTING_BYTES })
    .split('\0')
    .filter((file) => file && file !== SELF && !/\.(png|jpg|jar|ico|woff2?|svg)$/.test(file));

test('no tracked file names a documentation page that no longer exists', () => {
  const hits = [];
  for (const file of tracked()) {
    let text;
    try {
      text = readFileSync(join(REPO, file), 'utf8');
    } catch {
      continue;
    }
    for (const name of DELETED) if (text.includes(name)) hits.push(`${file} mentions ${name}`);
  }
  assert.deepEqual(hits, []);
});
