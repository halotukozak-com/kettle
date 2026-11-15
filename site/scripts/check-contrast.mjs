import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const HEADER = /^\|\s*name\s*\|\s*fg\s*\|\s*bg\s*\|\s*theme\s*\|\s*text-size\b/i;
const HEX = /^#[0-9a-f]{6}$/i;
const THRESHOLD = { body: 4.5, large: 3 };
const THEMES = new Set(['light', 'dark']);

function channel(value) {
  const c = value / 255;
  return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
}

function luminance(hex) {
  const [r, g, b] = [1, 3, 5].map((i) => channel(parseInt(hex.slice(i, i + 2), 16)));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

export function contrastRatio(fg, bg) {
  const [a, b] = [luminance(fg), luminance(bg)].sort((x, y) => y - x);
  return (a + 0.05) / (b + 0.05);
}

const cells = (line) => line.trim().replace(/^\||\|$/g, '').split('|').map((cell) => cell.trim());

function checkRow(line) {
  const [name, fg, bg, theme, size, ...rest] = cells(line);
  if (rest.length > 0 || size === undefined || !HEX.test(fg) || !HEX.test(bg) || !THEMES.has(theme) || !(size in THRESHOLD)) {
    return `malformed row: ${line}`;
  }
  const ratio = contrastRatio(fg, bg);
  if (ratio < THRESHOLD[size]) {
    return `${name} (${theme}, ${size}): ${fg} on ${bg} is ${ratio.toFixed(2)}:1, needs ${THRESHOLD[size]}:1`;
  }
  return undefined;
}

export function checkContrast(markdown) {
  const lines = markdown.split('\n');
  const start = lines.findIndex((line) => HEADER.test(line));
  if (start === -1) return { rows: 0, failures: ['no contrast table found (| name | fg | bg | theme | text-size |)'] };
  const rows = [];
  for (let i = start + 2; i < lines.length && lines[i].trimStart().startsWith('|'); i++) rows.push(lines[i]);
  return { rows: rows.length, failures: rows.map(checkRow).filter((failure) => failure !== undefined) };
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const path = process.argv[2];
  if (path === undefined) {
    console.error('usage: check-contrast.mjs <design-file.md>');
    process.exit(2);
  }
  const { rows, failures } = checkContrast(readFileSync(path, 'utf8'));
  if (failures.length > 0) {
    for (const failure of failures) console.error(failure);
    process.exit(1);
  }
  console.log(`ok: ${rows} contrast pairs`);
}
