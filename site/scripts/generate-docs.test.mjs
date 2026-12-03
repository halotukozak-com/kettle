import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { ENUM_SOURCE, PAGE, END, START, parseConstructs, renderTable, replaceBlock } from './generate-docs.mjs';

const REPO = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const read = (path) => readFileSync(join(REPO, path), 'utf8');

const SAMPLE = `
public enum class UnsupportedConstruct(public val label: String, public val reason: String) {
    /** Doc. */
    FIRST_ONE(
        "first one",
        "A reason with a \\"quote\\", a | pipe and a \`tick\`.",
    ),

    SECOND(
        "second",
        "Another reason.",
    ),
}
`;

test('the parser reads the name, label and reason of every entry', () => {
  assert.deepEqual(parseConstructs(SAMPLE), [
    { name: 'FIRST_ONE', label: 'first one', reason: 'A reason with a "quote", a | pipe and a `tick`.' },
    { name: 'SECOND', label: 'second', reason: 'Another reason.' },
  ]);
});

test('the parser fails when an entry has a shape it cannot read', () => {
  const broken = SAMPLE.replace('"Another reason.",', 'anotherReason(),');
  assert.throws(() => parseConstructs(broken), /SECOND/);
});

test('the table has one row per entry and escapes pipes', () => {
  const table = renderTable(parseConstructs(SAMPLE));
  assert.equal(table.split('\n').length, 4);
  assert.match(table, /\| `FIRST_ONE` \| first one \| A reason with a "quote", a \\\| pipe and a `tick`\. \|/);
});

test('replaceBlock swaps only what sits between the markers', () => {
  const page = `before\n${START}\nold\n${END}\nafter\n`;
  assert.equal(replaceBlock(page, 'new'), `before\n${START}\nnew\n${END}\nafter\n`);
  assert.throws(() => replaceBlock('no markers', 'new'), /marker/);
});

test('the parser reads every entry of the real enum', () => {
  const source = read(ENUM_SOURCE);
  const declared = [...source.matchAll(/^    ([A-Z][A-Z_]*)\(\s*$/gm)].map((m) => m[1]);
  assert.ok(declared.length >= 9);
  assert.deepEqual(parseConstructs(source).map((c) => c.name), declared);
});

test('the committed Unsupported features page carries the table generated from the enum', () => {
  const page = read(PAGE);
  assert.equal(replaceBlock(page, renderTable(parseConstructs(read(ENUM_SOURCE)))), page, 'run npm run docs:generate');
});
