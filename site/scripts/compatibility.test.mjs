import assert from 'node:assert/strict';
import { test } from 'node:test';
import { parseCompatibility } from '../src/lib/compatibility.mjs';

const DOC = `# Compatibility

## Tested combinations

| Kotlin line | Kind | Scala 3 versions | Consumer-side | Author-side |
|---|---|---|---|---|
| \`1.9.25\` | representative line (1.9.x) | \`3.9.0\` | tested: all seven categories | tested via kctfork \`0.4.1\`: 579 run, 0 failures, 57 not applicable (construct absent), 17 not supported (K1), 3 not supported (flag), 2 files not applicable (API absent) |
| \`2.4.21\` | representative line (2.4.x) | \`3.9.0\` | not tested (no real-kotlinc fixture for this line) | tested via kctfork \`0.14.0\`: 666 run, nothing not applicable, nothing not supported |
| \`2.5.0-Beta2\` | current line (Kettle's own build version) | \`3.9.0\` | tested: all seven categories | tested via kctfork: full suite (666), nothing excluded |

## Scala 3 legs

CI runs three Scala 3 legs.

- **\`3.3.9\`, the TASTy floor leg** (the newest 3.3.x patch). It is the only
  CI check of the floor.
- **\`3.9.0\`, the LTS leg.** The full suite.
- **\`3-next\`.** The newest Scala 3 release on Maven Central, resolved when the run starts. It is
  non-blocking.

Manually triggered nightly builds (3.3, 3.9, main) make no claim either.
`;

const GRADLE = `kettleScalaLtsVersion=3.9.0
kettleScalaPushLegs=3.3.9,3.9.0,next
kettleScalaNonBlockingLegs=next
`;

test('Kotlin lines carry label, patch, consumer status and plugin run count', () => {
  const { kotlin } = parseCompatibility(DOC, GRADLE);
  assert.deepEqual(kotlin, [
    { line: '1.9.25', label: '1.9', current: false, consumerTested: true, pluginTested: true, pluginRuns: 579, knownFailures: 0, notApplicable: 57, notSupported: 20 },
    { line: '2.4.21', label: '2.4', current: false, consumerTested: false, pluginTested: true, pluginRuns: 666, knownFailures: 0, notApplicable: 0, notSupported: 0 },
    { line: '2.5.0-Beta2', label: '2.5', current: true, consumerTested: true, pluginTested: true, pluginRuns: 666, knownFailures: 0, notApplicable: 0, notSupported: 0 },
  ]);
});

test('the table measurement version is read from the table', () => {
  assert.deepEqual(parseCompatibility(DOC, GRADLE).measuredOn, ['3.9.0']);
});

test('the legs without inherited Java statics are read from the fixture gating table', () => {
  const doc = `${DOC}\n| Fixture group | Behaviour | Not applicable on |\n|---|---|---|\n| Multi-file facade statics reachable (1 fixture) | x | \`3.3.9\` and \`3.9.0\` |\n`;
  assert.deepEqual(parseCompatibility(doc, GRADLE).staticsGapLegs, ['3.3.9', '3.9.0']);
});

test('Scala legs come from the push legs, with roles from the document and blocking from gradle properties', () => {
  const { legs } = parseCompatibility(DOC, GRADLE);
  assert.deepEqual(
    legs.map(({ leg, label, role, blocking }) => ({ leg, label, role, blocking })),
    [
      { leg: '3.3.9', label: '3.3.9', role: 'TASTy floor', blocking: true },
      { leg: '3.9.0', label: '3.9.0', role: 'LTS', blocking: true },
      { leg: 'next', label: '3-next', role: 'The newest Scala 3 release on Maven Central, resolved when the run starts', blocking: false },
    ],
  );
});

test('a leg that disappears from the properties disappears from the result', () => {
  const { legs } = parseCompatibility(DOC, GRADLE.replace('3.3.9,', ''));
  assert.deepEqual(legs.map(({ leg }) => leg), ['3.9.0', 'next']);
});

test('a push leg without a documented role is rejected', () => {
  assert.throws(() => parseCompatibility(DOC, GRADLE.replace('next', 'next,4.0.0')), /4\.0\.0/);
});

test('the nightly sentence is read from the document', () => {
  assert.match(parseCompatibility(DOC, GRADLE).nightly, /nightly builds \(3\.3, 3\.9, main\) make no claim/);
});

test('changing the table changes the result', () => {
  const changed = DOC.replace('`1.9.25`', '`1.9.99`').replace('579 run', '580 run');
  const { kotlin } = parseCompatibility(changed, GRADLE);
  assert.equal(kotlin[0].line, '1.9.99');
  assert.equal(kotlin[0].pluginRuns, 580);
});

test('a document without the table is rejected', () => {
  assert.throws(() => parseCompatibility('# nothing', GRADLE), /Kotlin line/);
});

test('the Kotlin lines of the committed page are exactly the lines in gradle.properties', async () => {
  const { readFileSync } = await import('node:fs');
  const { dirname, join } = await import('node:path');
  const { fileURLToPath } = await import('node:url');
  const repo = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
  const gradle = readFileSync(join(repo, 'gradle.properties'), 'utf8');
  const value = (name) => new RegExp(`^${name}=(.+)$`, 'm').exec(gradle)[1].trim();
  const expected = [19, 20, 21, 22, 23, 24].map((n) => value(`kettleKotlinLine${n}Version`)).concat(value('kettleKotlinVersion'));
  const page = parseCompatibility(readFileSync(join(repo, 'docs/COMPATIBILITY.md'), 'utf8'), gradle);
  assert.deepEqual(page.kotlin.map((row) => row.line), expected);
});
