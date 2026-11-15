import { readFileSync } from 'node:fs';
import { join } from 'node:path';

// The build runs from the site directory, so the repository root is its parent.
const repoRoot = () => join(process.cwd(), '..');

export function readRepoFile(path) {
  return readFileSync(join(repoRoot(), path), 'utf8');
}

function dedent(lines) {
  const indents = lines.filter((line) => line.trim() !== '').map((line) => /^ */.exec(line)[0].length);
  const common = Math.min(...indents);
  return lines.map((line) => line.slice(common));
}

function withoutDocComments(lines) {
  let inside = false;
  return lines.filter((line) => {
    if (line.trimStart().startsWith('/**')) inside = true;
    const skip = inside;
    if (inside && line.includes('*/')) inside = false;
    return !skip;
  });
}

function collapseBlankRuns(lines) {
  return lines.filter((line, i) => line.trim() !== '' || (i > 0 && lines[i - 1].trim() !== ''));
}

/** Lines of a repository file from the first line equal to `first` through the first later line equal to `last`, verbatim. */
export function excerpt(path, first, last, { dropDocComments = false } = {}) {
  const lines = readRepoFile(path).split('\n');
  const start = lines.indexOf(first);
  if (start === -1) throw new Error(`${path} has no line ${JSON.stringify(first)}`);
  const end = lines.indexOf(last, start);
  if (end === -1) throw new Error(`${path} has no line ${JSON.stringify(last)} after line ${start + 1}`);
  const slice = lines.slice(start, end + 1);
  return dedent(collapseBlankRuns(dropDocComments ? withoutDocComments(slice) : slice)).join('\n');
}
