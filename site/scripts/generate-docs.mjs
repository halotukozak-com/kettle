// Fills the generated block of the Unsupported features page from the UnsupportedConstruct enum.
//
//   node scripts/generate-docs.mjs            rewrite the block
//   node scripts/generate-docs.mjs --check    fail when the committed block differs from the enum
import { readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

export const ENUM_SOURCE = 'kettle-model/src/main/kotlin/halotukozak/kettle/model/intermediate/UnsupportedFeature.kt';
export const PAGE = 'docs/guide/unsupported-constructs.md';
export const START = '<!-- kettle-docs:constructs:start -->';
export const END = '<!-- kettle-docs:constructs:end -->';

const ENTRY_HEAD = /^    ([A-Z][A-Z_]*)\(\s*$/gm;
const ENTRY = /^    ([A-Z][A-Z_]*)\(\s*\n\s*"((?:[^"\\]|\\.)*)",\s*\n\s*"((?:[^"\\]|\\.)*)",\s*\n\s*\),/gm;
const unescape = (text) => text.replace(/\\(["\\$])/g, '$1');

/** Name, label and reason of every enum entry; throws on an entry whose shape is not name, label, reason. */
export function parseConstructs(source) {
  const heads = [...source.matchAll(ENTRY_HEAD)].map((m) => m[1]);
  const entries = [...source.matchAll(ENTRY)].map(([, name, label, reason]) => ({ name, label: unescape(label), reason: unescape(reason) }));
  for (const head of heads) {
    if (!entries.some((entry) => entry.name === head)) throw new Error(`cannot read the enum entry ${head}: expected a label and a reason string`);
  }
  return entries;
}

export function renderTable(constructs) {
  const rows = constructs.map(({ name, label, reason }) => `| \`${name}\` | ${label} | ${reason.replaceAll('|', '\\|')} |`);
  return ['| Category | Label | Reason |', '|---|---|---|', ...rows].join('\n');
}

export function replaceBlock(page, block) {
  const start = page.indexOf(START);
  const end = page.indexOf(END);
  if (start === -1 || end === -1 || end < start) throw new Error(`${PAGE} needs the markers ${START} and ${END}`);
  return `${page.slice(0, start + START.length)}\n${block}\n${page.slice(end)}`;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const repo = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
  const page = readFileSync(join(repo, PAGE), 'utf8');
  const next = replaceBlock(page, renderTable(parseConstructs(readFileSync(join(repo, ENUM_SOURCE), 'utf8'))));
  if (process.argv.includes('--check')) {
    if (next !== page) {
      console.error(`${PAGE} is out of date with ${ENUM_SOURCE}; run npm run docs:generate`);
      process.exit(1);
    }
  } else writeFileSync(join(repo, PAGE), next);
}
