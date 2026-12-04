import { existsSync, readFileSync, readdirSync, statSync } from 'node:fs';
import { join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

// An explicit list of requirement prefixes: a generic `[A-Z]+-\d+` also matches UTF-8 and SHA-256.
const REQUIREMENT_PREFIXES = [
  'ALPHA', 'ANNOT', 'ARROW', 'ARROWFACADE', 'AUDIT', 'BOUNDS', 'BUILD', 'CALLBACK', 'CENSUS', 'CLEAN', 'CLOSE', 'COLL',
  'COMMENT', 'COMMUNITY', 'COMPANION', 'CONTENT', 'COORDS', 'COROUTINES', 'COST', 'CPARITY', 'CTOR', 'CVALID', 'DATETIME',
  'DECISIONS', 'DECOMP', 'DEDUP', 'DEEP', 'DEFARG', 'DELIVER', 'DOCS', 'DOCTOR', 'ENABLE', 'ERASURE', 'EXPOSED', 'EXTPROP',
  'EXTRACT', 'FEATURES', 'FIDELITY', 'FILES', 'GATE', 'HELPER', 'HTMLDSL', 'IDIOM', 'IFACE', 'INNER', 'INVARIANT',
  'JSONCOMPLETION', 'KDOC', 'KGATE', 'KMP', 'KOTVER', 'KPLUG', 'KREFLECT', 'KSKEW', 'KSPIKE', 'KTMATRIX', 'LANDING', 'LINT',
  'LOGCRASH', 'MEASURE', 'METALS', 'NEGATIVES', 'NIGHTLY', 'PARITY', 'PATHOF', 'PINS', 'PROOF', 'PUBLISH', 'QUALITY', 'QUEUE',
  'RAISE', 'README', 'REFAC\\d*', 'REFACTOR', 'REFLECT', 'REIFIED', 'RESIDUE', 'RUNTIME', 'SCAFFOLD', 'SCALACLI', 'SEALED',
  'SELECT', 'SERFIX', 'SITE', 'SKIP', 'SPEED', 'SPLIT', 'STDLIB', 'SUPPRESS', 'SUSPEND', 'TESTINFRA', 'UNSIGNED', 'UNSUP',
  'VALCLASS', 'VALUE', 'VARARG', 'VERSCFG', 'WHEELS', 'ZERO',
];

const RULES = [
  { rule: 'phase-reference', pattern: /\bPhase \d+\b/g },
  { rule: 'requirement-id', pattern: new RegExp(`\\b(?:${REQUIREMENT_PREFIXES.join('|')})-\\d+\\b`, 'g') },
  { rule: 'absolute-path', pattern: /\/Users\//g },
  { rule: 'self-hosted', pattern: /self-hosted/gi },
  { rule: 'maven-central-claim', pattern: /now available on Maven Central/gi },
  { rule: 'openness-claim', pattern: /\bis open source\b|\bpublic repository\b/gi },
];

const NON_TEXT = /<(script|style)\b[^>]*>[\s\S]*?<\/\1>/gi;
const BLOCK_TAG = /<\/?(?:html|head|title|body|main|nav|header|footer|section|article|aside|div|p|pre|ul|ol|li|h[1-6]|table|thead|tbody|tr|th|td|br|button|summary|details)\b[^>]*>/gi;
const TAG = /<[^>]*>/g;

function visibleText(html) {
  return html.replace(NON_TEXT, ' ').replace(BLOCK_TAG, ' ').replace(TAG, '').replace(/&nbsp;/g, ' ');
}

export function checkText(html) {
  const text = visibleText(html);
  return RULES.flatMap(({ rule, pattern }) => [...text.matchAll(pattern)].map((match) => ({ rule, match: match[0] })));
}

function htmlFiles(dir) {
  return readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
    const path = join(dir, entry.name);
    if (entry.isDirectory()) return htmlFiles(path);
    return entry.name.endsWith('.html') ? [path] : [];
  });
}

export function checkTextDir(dir) {
  if (!existsSync(dir) || !statSync(dir).isDirectory()) return { violations: [`missing directory: ${dir}`], htmlFiles: 0 };
  const files = htmlFiles(dir);
  const violations = files.flatMap((file) =>
    checkText(readFileSync(file, 'utf8')).map(({ rule, match }) => `${relative(dir, file)}: ${rule} "${match}"`),
  );
  return { violations, htmlFiles: files.length };
}

const SOURCE_DIRS = ['docs', 'examples'];
const MARKDOWN_RULES = [
  { rule: 'planning-tool', pattern: /\bGSD\b/g },
  { rule: 'fixture-id', pattern: /\bunsup\d+/g },
  // Only the release guide may name the development version; user docs name the release.
  { rule: 'snapshot-version', pattern: /0\.1\.0-SNAPSHOT/g, allowedIn: 'docs/contributing/release.md' },
];

function checkMarkdown(path, text) {
  const extra = MARKDOWN_RULES.filter(({ allowedIn }) => allowedIn !== path).flatMap(({ rule, pattern }) =>
    [...text.matchAll(pattern)].map((match) => ({ rule, match: match[0] })),
  );
  return [...checkText(text), ...extra];
}
const SOURCE_FILES = ['README.md', 'CONTRIBUTING.md'];

function markdownFiles(dir) {
  return readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
    const path = join(dir, entry.name);
    if (entry.isDirectory()) return ['node_modules', 'build', '.gradle'].includes(entry.name) ? [] : markdownFiles(path);
    return entry.name.endsWith('.md') ? [path] : [];
  });
}

// The markdown the site and the repository front page are built from, so a violation fails before any build.
export function checkMarkdownSources(repo) {
  const files = [
    ...SOURCE_FILES.map((name) => join(repo, name)).filter((path) => existsSync(path)),
    ...SOURCE_DIRS.map((name) => join(repo, name)).filter((path) => existsSync(path)).flatMap(markdownFiles),
  ];
  const violations = files.flatMap((file) =>
    checkMarkdown(relative(repo, file), readFileSync(file, 'utf8')).map(
      ({ rule, match }) => `${relative(repo, file)}: ${rule} "${match}"`,
    ),
  );
  return { violations, markdownFiles: files.length };
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const dir = process.argv[2] ?? fileURLToPath(new URL('../dist', import.meta.url));
  const html = checkTextDir(dir);
  const markdown = checkMarkdownSources(fileURLToPath(new URL('../..', import.meta.url)));
  const violations = [...html.violations, ...markdown.violations];
  if (violations.length > 0) {
    for (const violation of violations) console.error(violation);
    process.exit(1);
  }
  console.log(`ok: ${html.htmlFiles} html files and ${markdown.markdownFiles} markdown sources, no identifiers or exposure claims`);
}
