import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { parseCompatibility } from '../src/lib/compatibility.mjs';

const DOC = `# Compatibility

## Kotlin

| Kotlin | Jar derivation | Compiler plugin |
|---|---|---|
| \`1.9.25\` | tested | tested, not published |
| \`2.5.0\` | not tested | tested |

## Scala 3

| Scala | Role | statics |
|---|---|---|
| \`3.3.9\` | oldest supported, LTS | no |
| \`3.9.0\` | current LTS | yes |
| \`3-next\` | newest release | yes |
`;

const GRADLE = `kettleKotlinVersion=2.5.0
kettleScalaPushLegs=3.3.9,3.9.0,next
kettleScalaNonBlockingLegs=next
`;

test('Kotlin lines carry label, patch and what is tested', () => {
  assert.deepEqual(parseCompatibility(DOC, GRADLE).kotlin, [
    { line: '1.9.25', label: '1.9', current: false, consumerTested: true, pluginTested: true },
    { line: '2.5.0', label: '2.5', current: true, consumerTested: false, pluginTested: true },
  ]);
});

test('Scala legs come from the push legs, with roles from the page and blocking from gradle properties', () => {
  assert.deepEqual(parseCompatibility(DOC, GRADLE).legs, [
    { leg: '3.3.9', label: '3.3.9', role: 'oldest supported, LTS', blocking: true },
    { leg: '3.9.0', label: '3.9.0', role: 'current LTS', blocking: true },
    { leg: 'next', label: '3-next', role: 'newest release', blocking: false },
  ]);
});

test('the legs without inherited Java statics are read from the Scala table', () => {
  assert.deepEqual(parseCompatibility(DOC, GRADLE).staticsGapLegs, ['3.3.9']);
});

test('a push leg missing from the page is rejected', () => {
  assert.throws(() => parseCompatibility(DOC, GRADLE.replace('next', 'next,4.0.0')), /4\.0\.0/);
});

test('a page without the Kotlin table is rejected', () => {
  assert.throws(() => parseCompatibility('# nothing', GRADLE), /Kotlin/);
});

test('the Kotlin lines of the committed page are exactly the lines in gradle.properties', () => {
  const repo = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
  const gradle = readFileSync(join(repo, 'gradle.properties'), 'utf8');
  const value = (name) => new RegExp(`^${name}=(.+)$`, 'm').exec(gradle)[1].trim();
  const expected = [19, 20, 21, 22, 23, 24].map((n) => value(`kettleKotlinLine${n}Version`)).concat(value('kettleKotlinVersion'));
  const page = parseCompatibility(readFileSync(join(repo, 'docs/COMPATIBILITY.md'), 'utf8'), gradle);
  assert.deepEqual(page.kotlin.map((row) => row.line), expected);
});
