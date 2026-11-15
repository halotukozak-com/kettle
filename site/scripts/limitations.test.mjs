import assert from 'node:assert/strict';
import { test } from 'node:test';
import { parseLimitations } from '../src/lib/limitations.mjs';
import { readRepoFile } from '../src/lib/samples.mjs';

const header = '| Construct (`ENUM_NAME`) | Kotlin that is refused | Status today | Why | Could we? | Condition |';

test('rows come from the tables and the header rows are skipped', () => {
  const table = [header, '|---|---|---|---|---|---|', '| Reified type parameter (`REIFIED_TYPE_PARAMETER`) | `inline fun <reified T> f()` | Refused | No type info at the call site. More. | No | n/a |'].join('\n');
  const [only, ...rest] = parseLimitations(table);
  assert.equal(rest.length, 0);
  assert.equal(only.name, 'Reified type parameter');
  assert.equal(only.status, 'Refused');
  assert.equal(only.partial, false);
  assert.equal(only.why, 'No type info at the call site');
  assert.equal(only.could, 'No');
});

test('a row that says there is nothing to lift is left out', () => {
  const table = [header, '| Inner class (`INNER_CLASS`) | `inner data class Row` | Refused only for source kotlinc rejects | Not reachable. | No: nothing to lift | n/a |'].join('\n');
  assert.throws(() => parseLimitations('no table'));
  assert.deepEqual(parseLimitations(`${table}\n| Other (\`OTHER_KIND\`) | x | Partly refused: a | b | Maybe | c |`).map((row) => row.name), ['Other']);
});

test('the real guide yields the reified refusal and only well-formed rows', () => {
  const rows = parseLimitations(readRepoFile('docs/guide/unsupported-constructs.md'));
  assert.ok(rows.some((row) => row.name === 'Reified type parameter'));
  for (const row of rows) assert.ok(row.name && row.status && row.why, JSON.stringify(row));
});
