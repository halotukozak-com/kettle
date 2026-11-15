import { existsSync, mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join, posix } from 'node:path';
import { fileURLToPath } from 'node:url';

export const GROUPS = ['Start here', 'Using Kettle', 'Reference'];

export const TABLE = [
  { file: 'guide/supported.md', slug: 'supported', order: 1, group: 'Start here', label: 'At a glance' },
  { file: 'guide/overview.md', slug: 'overview', order: 2, group: 'Start here', label: 'How it works' },
  { file: 'guide/usage.md', slug: 'usage', order: 3, group: 'Using Kettle', label: 'Usage' },
  { file: 'guide/configuration.md', slug: 'configuration', order: 4, group: 'Using Kettle', label: 'Configuration' },
  { file: 'guide/troubleshooting.md', slug: 'troubleshooting', order: 5, group: 'Using Kettle', label: 'Troubleshooting' },
  { file: 'guide/feature-parity.md', slug: 'feature-parity', order: 6, group: 'Reference', label: 'Feature parity' },
  { file: 'guide/unsupported-constructs.md', slug: 'unsupported-constructs', order: 7, group: 'Reference', label: 'Unsupported constructs' },
  {
    file: 'COMPATIBILITY.md',
    slug: 'compatibility',
    order: 8,
    group: 'Reference',
    label: 'Compatibility',
    description: 'Which Kotlin and Scala 3 versions Kettle is tested against, on the consumer side and the author side.',
  },
];

const MAX_DESCRIPTION = 160;
const SLUG = /^[a-z0-9]+(-[a-z0-9]+)*$/;
const FENCE = /^\s*(`{3,}|~{3,})/;
const H1 = /^# +(.+?)\s*$/;
const NOT_PARAGRAPH = /^\s*(#|\||>|<|[-*+] |\d+[.)] |---)/;
const LINK = /(!?)\[[^\]]*\]\(([^)\s]+)(?:\s+"[^"]*")?\)/g;
const HAS_SCHEME = /^[a-z][a-z0-9+.-]*:/i;
const INLINE_CODE = /(`+)[^`]*?\1/g;

function fenceStates(lines) {
  let open = null;
  return lines.map((line) => {
    const marker = FENCE.exec(line)?.[1];
    if (open === null) {
      if (marker === undefined) return false;
      open = marker;
      return true;
    }
    if (marker !== undefined && marker[0] === open[0] && marker.length >= open.length) open = null;
    return true;
  });
}

function plainText(text) {
  return text
    .replace(/!?\[([^\]]*)\]\([^)]*\)/g, '$1')
    .replace(INLINE_CODE, (code) => code.replace(/^`+|`+$/g, ''))
    .replace(/(\*\*|__)(.+?)\1/g, '$2')
    .replace(/\s+/g, ' ')
    .trim();
}

function truncate(text) {
  if (text.length <= MAX_DESCRIPTION) return text;
  const cut = text.slice(0, MAX_DESCRIPTION - 1);
  return `${cut.slice(0, cut.lastIndexOf(' ')).trimEnd()}…`;
}

function description(lines, inFence) {
  const start = lines.findIndex((line, i) => !inFence[i] && line.trim() !== '' && !NOT_PARAGRAPH.test(line));
  if (start === -1) return undefined;
  const paragraph = [];
  for (let i = start; i < lines.length && !inFence[i] && lines[i].trim() !== '' && !NOT_PARAGRAPH.test(lines[i]); i++) {
    paragraph.push(lines[i]);
  }
  return truncate(plainText(paragraph.join(' ')));
}

function rewriteLinks(line, resolveLink, leaving) {
  const masked = line.replace(INLINE_CODE, (code) => '\0'.repeat(code.length));
  let result = '';
  let last = 0;
  for (const match of masked.matchAll(LINK)) {
    const href = match[2];
    if (match[1] === '!' || href.startsWith('#') || HAS_SCHEME.test(href)) continue;
    const resolved = resolveLink(href);
    if (resolved === null) {
      leaving.push(href);
      result += line.slice(last, match.index) + line.slice(match.index + 1, match.index + match[0].indexOf(']('));
      last = match.index + match[0].length;
      continue;
    }
    const hrefStart = match.index + match[0].indexOf('](') + 2;
    result += line.slice(last, hrefStart) + resolved;
    last = hrefStart + href.length;
  }
  return result + line.slice(last);
}

export function transform(markdown, { order, label, description: override, resolveLink }) {
  const lines = markdown.split('\n');
  const inFence = fenceStates(lines);
  const titleIndex = lines.findIndex((line, i) => !inFence[i] && H1.test(line));
  if (titleIndex === -1) throw new Error('no H1 title found');
  const title = H1.exec(lines[titleIndex])[1];
  const rest = lines.filter((_, i) => i !== titleIndex);
  const restFence = inFence.filter((_, i) => i !== titleIndex);
  const leading = rest.findIndex((line) => line.trim() !== '');
  const bodyLines = rest.slice(leading === -1 ? rest.length : leading);
  const bodyFence = restFence.slice(leading === -1 ? rest.length : leading);
  const leaving = [];
  const body = bodyLines.map((line, i) => (bodyFence[i] ? line : rewriteLinks(line, resolveLink, leaving))).join('\n');
  const frontmatter = { title, description: override ?? description(bodyLines, bodyFence), sidebar: label === undefined ? { order } : { order, label } };
  return { frontmatter, body, leaving };
}

function render({ title, description, sidebar }, body) {
  const head = [`title: ${JSON.stringify(title)}`];
  if (description !== undefined) head.push(`description: ${JSON.stringify(description)}`);
  head.push('sidebar:', `  order: ${sidebar.order}`);
  if (sidebar.label !== undefined) head.push(`  label: ${JSON.stringify(sidebar.label)}`);
  return `---\n${head.join('\n')}\n---\n\n${body}`;
}

function markdownFiles(dir, prefix) {
  if (!existsSync(dir)) return [];
  return readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
    const path = `${prefix}/${entry.name}`;
    if (entry.isDirectory()) return markdownFiles(join(dir, entry.name), path);
    return entry.name.endsWith('.md') ? [path] : [];
  });
}

function tableErrors(srcDir, table) {
  const errors = [];
  const slugs = new Set();
  const files = new Set();
  for (const { file, slug } of table) {
    if (slug === 'index') errors.push(`slug "index" is reserved for the landing page (${file})`);
    else if (!SLUG.test(slug)) errors.push(`invalid slug "${slug}" (${file})`);
    if (slugs.has(slug)) errors.push(`duplicate slug "${slug}"`);
    if (files.has(file)) errors.push(`duplicate file "${file}"`);
    slugs.add(slug);
    files.add(file);
    if (!existsSync(join(srcDir, file))) errors.push(`table row has no page: ${file}`);
  }
  for (const file of markdownFiles(join(srcDir, 'guide'), 'guide')) {
    if (!files.has(file)) errors.push(`page is not in the table: ${file}`);
  }
  return errors;
}

export function syncDocs({ srcDir, outDir, table = TABLE, base = '/' }) {
  const errors = tableErrors(srcDir, table);
  if (errors.length > 0) throw new Error(errors.join('\n'));
  const slugByFile = new Map(table.map(({ file, slug }) => [file, slug]));
  rmSync(outDir, { recursive: true, force: true });
  mkdirSync(outDir, { recursive: true });
  const leaving = [];
  for (const { file, slug, order, label, description } of table) {
    const resolveLink = (href) => {
      const [path, anchor] = href.split('#');
      const target = slugByFile.get(posix.normalize(posix.join(posix.dirname(file), path)));
      return target === undefined ? null : `${base}${target}/${anchor === undefined ? '' : `#${anchor}`}`;
    };
    const page = transform(readFileSync(join(srcDir, file), 'utf8'), { order, label, description, resolveLink });
    writeFileSync(join(outDir, `${slug}.md`), render(page.frontmatter, page.body));
    leaving.push(...page.leaving.map((href) => ({ file, href })));
  }
  return { pages: table.length, leaving };
}

function siteBase() {
  const base = process.env.SITE_BASE ?? '/';
  return `${base.startsWith('/') ? '' : '/'}${base}${base.endsWith('/') ? '' : '/'}`;
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const root = join(dirname(fileURLToPath(import.meta.url)), '..');
  try {
    const { pages, leaving } = syncDocs({
      srcDir: join(root, '..', 'docs'),
      outDir: join(root, 'src', 'content', 'docs'),
      base: siteBase(),
    });
    for (const { file, href } of leaving) console.warn(`leaves the site: ${file} -> ${href}`);
    console.log(`synced ${pages} pages`);
  } catch (error) {
    console.error(error.message);
    process.exit(1);
  }
}
