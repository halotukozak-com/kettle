import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { excerpt } from '../src/lib/samples.mjs';
import { printlns, scalaRanges, scalaSourcePath, showcaseSourceHash, staticFragments } from '../src/lib/showcase.mjs';
import { instrument, split } from './record-showcase-output.mjs';

const SITE = join(dirname(fileURLToPath(import.meta.url)), '..');
const recorded = JSON.parse(readFileSync(join(SITE, 'src/data/showcase-output.json'), 'utf8'));

test('the recording covers exactly the examples the landing page shows', () => {
  assert.deepEqual(Object.keys(recorded.examples).sort(), Object.keys(scalaRanges).sort());
});

test('the recording is not stale: the showcase sources are the ones it was recorded from', () => {
  assert.equal(
    showcaseSourceHash(),
    recorded.sourceHash,
    'examples/feature-showcase changed after the output was recorded; run: node scripts/record-showcase-output.mjs',
  );
});

for (const [name, [first, last]] of Object.entries(scalaRanges)) {
  const code = () => excerpt(scalaSourcePath, first, last);

  test(`${name}: the number of printlns in the sample matches the recording`, () => {
    const { printlns: count, lines } = recorded.examples[name];
    assert.equal(printlns(code()).length, count, 'the sample gained or lost a println since it was recorded');
    assert.ok(lines.length >= count, `${count} printlns cannot have produced only ${lines.length} lines`);
  });

  test(`${name}: every println of the sample is visible in the recorded lines`, () => {
    const { lines } = recorded.examples[name];
    for (const statement of printlns(code())) {
      const [longest] = staticFragments(statement);
      if (longest === undefined) continue;
      assert.ok(
        lines.some((line) => line.includes(longest)),
        `no recorded line contains ${JSON.stringify(longest)} from: ${statement.trim()}`,
      );
    }
  });
}

test('the recorder brackets each sampled range with a start and an end marker, and nothing else changes', () => {
  const source = readFileSync(join(SITE, '..', scalaSourcePath), 'utf8');
  const out = instrument(source).split('\n');
  const original = source.split('\n');
  const markers = out.filter((line) => line.includes('@@KETTLE-SAMPLE'));
  assert.equal(markers.length, Object.keys(scalaRanges).length * 2);
  assert.deepEqual(
    out.filter((line) => !line.includes('@@KETTLE-SAMPLE')),
    original,
  );
});

test('the recorder splits captured output by marker', () => {
  const stdout = ['before', '@@KETTLE-SAMPLE start a', 'one', 'two', '@@KETTLE-SAMPLE end a', 'between', '@@KETTLE-SAMPLE start b', 'three', '@@KETTLE-SAMPLE end b'].join('\n');
  assert.deepEqual(split(stdout), { a: ['one', 'two'], b: ['three'] });
});

test('static fragments of a println are the literal text between interpolations', () => {
  assert.deepEqual(staticFragments('  println(s"describePoint(p1) = ${describePoint(p1)}")'), ['describePoint(p1) = ']);
  assert.deepEqual(staticFragments('    println(s"  ${describeShape(shape)} -> $description")'), [' -> ']);
});
