import assert from 'node:assert/strict';
import { test } from 'node:test';
import { checkContrast, contrastRatio } from './check-contrast.mjs';

const HEADER = '| name | fg | bg | theme | text-size |\n|---|---|---|---|---|\n';
const table = (...rows) => `Intro text\n\n${HEADER}${rows.join('\n')}\n\nTrailing prose.\n`;

test('black on white is 21:1 and identical colours are 1:1', () => {
  assert.equal(contrastRatio('#000000', '#ffffff').toFixed(2), '21.00');
  assert.equal(contrastRatio('#336699', '#336699').toFixed(2), '1.00');
});

test('a table of passing pairs yields no failures', () => {
  const result = checkContrast(table('| body | #000000 | #ffffff | light | body |', '| big | #767676 | #ffffff | light | large |'));
  assert.deepEqual(result.failures, []);
  assert.equal(result.rows, 2);
});

test('body text just under 4.5:1 fails and the row is named', () => {
  const { failures } = checkContrast(table('| muted | #777777 | #ffffff | light | body |'));
  assert.equal(failures.length, 1);
  assert.match(failures[0], /muted/);
});

test('large text under 3:1 fails while a pair at 3:1 or more passes', () => {
  const { failures } = checkContrast(table('| faint | #959595 | #ffffff | dark | large |'));
  assert.equal(failures.length, 1);
  assert.match(failures[0], /faint/);
  assert.deepEqual(checkContrast(table('| ok | #858585 | #ffffff | dark | large |')).failures, []);
});

test('a malformed row is reported', () => {
  const { failures } = checkContrast(table('| broken | #00000 | #ffffff | light | body |', '| short | #000000 | #ffffff |'));
  assert.equal(failures.length, 2);
});

test('a document without a contrast table fails', () => {
  assert.equal(checkContrast('# nothing here').failures.length, 1);
});
