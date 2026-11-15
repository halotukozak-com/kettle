import assert from 'node:assert/strict';
import { test } from 'node:test';
import { parseCompatibility } from '../src/lib/compatibility.mjs';

const DOC = `# Compatibility

## Tested combinations

| Kotlin line | Kind | Scala 3 versions | Consumer-side | Author-side |
|---|---|---|---|---|
| \`1.9.25\` | representative line (1.9.x) | \`3.9.0\` | tested: all seven categories | tested via kctfork |
| \`2.5.0-Beta2\` | current line (Kettle's own build version) | \`3.9.0\` | not tested (no fixture) | tested |

## Scala 3 legs

- **\`3.3.9\`, the TASTY floor leg** (the newest 3.3.x patch).
- **\`3.9.0\`, the LTS leg.** The full suite.
- **\`3-next\`.** Non-blocking.
`;

test('Kotlin lines come from the table with their kind and consumer-side status', () => {
  const { kotlin } = parseCompatibility(DOC);
  assert.deepEqual(kotlin, [
    { line: '1.9.25', kind: 'representative line', current: false, scala: ['3.9.0'], consumerTested: true, authorTested: true },
    { line: '2.5.0-Beta2', kind: 'current line', current: true, scala: ['3.9.0'], consumerTested: false, authorTested: true },
  ]);
});

test('Scala versions are the table values plus the named legs, without duplicates', () => {
  const { scala } = parseCompatibility(DOC);
  assert.deepEqual(scala, [
    { version: '3.9.0', role: 'LTS' },
    { version: '3.3.9', role: 'TASTY floor' },
  ]);
});

test('changing the table changes the result', () => {
  const changed = DOC.replace('`1.9.25`', '`1.9.99`').replace('`3.9.0` | tested: all', '`3.10.0` | tested: all');
  const result = parseCompatibility(changed);
  assert.equal(result.kotlin[0].line, '1.9.99');
  assert.ok(result.scala.some(({ version }) => version === '3.10.0'));
});

test('a document without the table is rejected', () => {
  assert.throws(() => parseCompatibility('# nothing'), /Kotlin line/);
});
