import { existsSync, readdirSync, readFileSync, statSync } from 'node:fs';
import { join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

const TAG = /<([a-zA-Z][\w-]*)\b([^>]*)>/g;
const ATTRIBUTE = /\b(src|href)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))/gi;
const REL = /\brel\s*=\s*["']?([\w\s-]+)/i;
const OUTBOUND = /^https?:\/\//i;
const PASSIVE_RELS = new Set(['canonical', 'alternate', 'sitemap']);

function htmlFiles(dir) {
  return readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
    const path = join(dir, entry.name);
    if (entry.isDirectory()) return htmlFiles(path);
    return entry.name.endsWith('.html') ? [path] : [];
  });
}

function isOwnOrigin(url, siteOrigin) {
  const { origin, hostname } = new URL(url);
  return hostname === 'localhost' || hostname === '127.0.0.1' || origin === siteOrigin;
}

function isPassive(tag, attributes) {
  if (tag === 'a') return true;
  if (tag !== 'link') return false;
  const rel = REL.exec(attributes)?.[1].trim().toLowerCase();
  return rel !== undefined && rel.split(/\s+/).every((value) => PASSIVE_RELS.has(value));
}

function outboundReferences(html, siteOrigin) {
  const found = [];
  for (const [, tag, attributes] of html.matchAll(TAG)) {
    if (isPassive(tag.toLowerCase(), attributes)) continue;
    for (const match of attributes.matchAll(ATTRIBUTE)) {
      const url = match[2] ?? match[3] ?? match[4];
      if (OUTBOUND.test(url) && !isOwnOrigin(url, siteOrigin)) found.push(`<${tag}> ${url}`);
    }
  }
  return found;
}

export function checkDist(dir, { siteOrigin } = {}) {
  if (!existsSync(dir) || !statSync(dir).isDirectory()) return { violations: [`missing directory: ${dir}`], htmlFiles: 0 };
  const violations = [];
  if (!existsSync(join(dir, 'index.html'))) violations.push('missing index.html');
  if (!existsSync(join(dir, 'pagefind'))) violations.push('missing pagefind index');
  const files = htmlFiles(dir);
  for (const file of files) {
    for (const reference of outboundReferences(readFileSync(file, 'utf8'), siteOrigin)) {
      violations.push(`${relative(dir, file)}: outbound request ${reference}`);
    }
  }
  return { violations, htmlFiles: files.length };
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const dir = process.argv[2] ?? fileURLToPath(new URL('../dist', import.meta.url));
  const siteOrigin = process.env.SITE_URL ? new URL(process.env.SITE_URL).origin : undefined;
  const { violations, htmlFiles: count } = checkDist(dir, { siteOrigin });
  if (violations.length > 0) {
    for (const violation of violations) console.error(violation);
    process.exit(1);
  }
  console.log(`ok: ${count} html files`);
}
