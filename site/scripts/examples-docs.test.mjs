import assert from 'node:assert/strict';
import { accessSync, constants, existsSync, readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

const EXAMPLES = fileURLToPath(new URL('../../examples', import.meta.url));
const read = (...path) => readFileSync(join(EXAMPLES, ...path), 'utf8');
const exampleDirs = readdirSync(EXAMPLES, { withFileTypes: true })
  .filter((entry) => entry.isDirectory())
  .map((entry) => entry.name);

test('the examples index links every example and nothing else', () => {
  const linked = [...read('README.md').matchAll(/\]\(([\w-]+)\/README\.md\)/g)].map((match) => match[1]);
  assert.deepEqual([...linked].sort(), [...exampleDirs].sort());
});

test('every script an example README tells you to run exists and is executable', () => {
  for (const dir of exampleDirs) {
    const scripts = new Set([...read(dir, 'README.md').matchAll(/\.\/([\w-]+\.sh)\b/g)].map((match) => match[1]));
    assert.ok(scripts.size > 0, `${dir}/README.md names no script`);
    for (const script of scripts) accessSync(join(EXAMPLES, dir, script), constants.X_OK);
  }
});

test('the consumer-showcase library table matches build.sbt', () => {
  const fromBuild = [...read('consumer-showcase', 'build.sbt').matchAll(/"([\w.-]+)"\s*%\s*"([\w.-]+)"\s*%\s*"([\w.-]+)"/g)]
    .map(([, group, artifact, version]) => `${group}:${artifact}:${version}`);
  const fromReadme = [...read('consumer-showcase', 'README.md').matchAll(/^\|[^|]+\|\s*`([\w.-]+:[\w.-]+:[\w.-]+)`\s*\|/gm)]
    .map((match) => match[1]);
  assert.ok(fromBuild.length > 0);
  assert.deepEqual([...fromReadme].sort(), [...fromBuild].sort());
});

test('the feature-showcase layout table lists exactly the Kotlin files of the library', () => {
  const featuresDir = join(EXAMPLES, 'feature-showcase', 'kotlin-lib', 'src', 'main', 'kotlin', 'com', 'example', 'features');
  const onDisk = readdirSync(featuresDir).filter((name) => name.endsWith('.kt')).map((name) => name.slice(0, -3));
  const row = read('feature-showcase', 'README.md').split('\n').find((line) => line.includes('com/example/features/*.kt'));
  assert.ok(row, 'feature-showcase/README.md has no row for the Kotlin sources');
  const listed = [...row.split('|')[2].matchAll(/`(\w+)`/g)].map((match) => match[1]);
  assert.deepEqual([...listed].sort(), [...onDisk].sort());
  assert.ok(existsSync(join(EXAMPLES, 'feature-showcase', 'scala-consumer', 'Main.scala')));
});
