import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

const REPO = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const read = (path) => readFileSync(join(REPO, path), 'utf8');
const pin = /^kettleDocsReleaseVersion=(.+)$/m.exec(read('gradle.properties'))?.[1].trim();

const PAGES = ['README.md', 'docs/guide/usage.md', 'docs/guide/runtime.md', 'docs/guide/features.md'];
// A line that names a Kettle coordinate: an artifact id, the group, or the Gradle plugin id.
const COORDINATE = /kettle-[a-z-]+"|com\.halotukozak|halotukozak\.kettle/;
const VERSION = /(?<![\w.-])\d+\.\d+\.\d+(?:-[\w.]+)?(?![\w.-])/g;

test('gradle.properties defines the docs release version', () => {
  assert.match(pin ?? '', /^\d+\.\d+\.\d+$/);
});

test('every Kettle coordinate in the user docs carries the docs release version', () => {
  const wrong = [];
  for (const page of PAGES) {
    read(page)
      .split('\n')
      .forEach((line, i) => {
        if (!COORDINATE.test(line)) return;
        for (const [version] of line.matchAll(VERSION)) {
          if (version !== pin) wrong.push(`${page}:${i + 1} shows ${version}, expected ${pin}`);
        }
      });
  }
  assert.deepEqual(wrong, []);
});
