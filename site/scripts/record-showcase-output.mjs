// Records what examples/feature-showcase prints, per landing example, into src/data/showcase-output.json.
//
//   node scripts/record-showcase-output.mjs            run the showcase and rewrite the data file (about a minute)
//   node scripts/record-showcase-output.mjs --check    run it again and fail when the data file differs
//
// The showcase is the example CI builds and runs. To tell which output lines belong to which landing sample, the script
// copies Main.scala, inserts one marker println before and after each sampled range (the ranges in src/lib/showcase.mjs)
// and points run.sh at the copy through SHOWCASE_MAIN. The markers add output lines only; no statement changes.
// --check is for a manual or nightly run. It is deliberately not part of pull request CI, because it takes a minute and
// publishes Kettle to a local repository first.
import { spawnSync } from 'node:child_process';
import { mkdirSync, mkdtempSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { printlns, scalaRanges, scalaSourcePath, showcaseDir, showcaseSourceHash } from '../src/lib/showcase.mjs';

const SITE = join(dirname(fileURLToPath(import.meta.url)), '..');
const REPO = join(SITE, '..');
const DATA = join(SITE, 'src/data/showcase-output.json');
const MARK = '@@KETTLE-SAMPLE';

/** Main.scala with a start and an end marker around every sampled range. */
export function instrument(source) {
  const lines = source.split('\n');
  const edits = Object.entries(scalaRanges).map(([name, [first, last]]) => {
    const start = lines.indexOf(first);
    const end = lines.indexOf(last, start);
    if (start === -1 || end === -1) throw new Error(`${scalaSourcePath} no longer contains the range of "${name}"`);
    return { name, start, end };
  });
  // Insert from the bottom so earlier indices stay valid.
  const inserts = edits.flatMap(({ name, start, end }) => [
    { at: end + 1, line: `  println("${MARK} end ${name}")` },
    { at: start, line: `  println("${MARK} start ${name}")` },
  ]);
  for (const { at, line } of inserts.sort((a, b) => b.at - a.at)) lines.splice(at, 0, line);
  return lines.join('\n');
}

/** The output lines between each pair of markers, keyed by example name. */
export function split(stdout) {
  const byName = {};
  let current = null;
  for (const line of stdout.split('\n')) {
    const mark = new RegExp(`^${MARK} (start|end) (\\w+)$`).exec(line);
    if (mark) {
      current = mark[1] === 'start' ? mark[2] : null;
      if (current) byName[current] = [];
    } else if (current) {
      byName[current].push(line);
    }
  }
  return byName;
}

function runShowcase() {
  const dir = mkdtempSync(join(tmpdir(), 'kettle-showcase-'));
  const main = join(dir, 'Main.scala');
  writeFileSync(main, instrument(readFileSync(join(REPO, scalaSourcePath), 'utf8')));
  const run = spawnSync('./run.sh', [], {
    cwd: join(REPO, showcaseDir),
    env: { ...process.env, SHOWCASE_MAIN: main },
    encoding: 'utf8',
    maxBuffer: 256 * 1024 * 1024,
  });
  if (run.status !== 0) {
    process.stderr.write(run.stdout + run.stderr);
    throw new Error(`run.sh exited with ${run.status}`);
  }
  const afterBuild = run.stdout.split(/^== 3\/3.*$/m)[1];
  if (afterBuild === undefined) throw new Error('run.sh printed no "== 3/3" step; its output format changed');
  return split(afterBuild);
}

function record() {
  const outputs = runShowcase();
  const source = readFileSync(join(REPO, scalaSourcePath), 'utf8').split('\n');
  const examples = {};
  for (const [name, [first, last]] of Object.entries(scalaRanges)) {
    const lines = outputs[name];
    if (!lines?.length) throw new Error(`no output was captured for "${name}"`);
    const code = source.slice(source.indexOf(first), source.indexOf(last, source.indexOf(first)) + 1).join('\n');
    examples[name] = { printlns: printlns(code).length, lines };
  }
  const commit = spawnSync('git', ['-C', REPO, 'rev-parse', '--short', 'HEAD'], { encoding: 'utf8' }).stdout.trim();
  return { sourceHash: showcaseSourceHash(), commit, recordedOn: new Date().toISOString().slice(0, 10), examples };
}

function main() {
  const fresh = record();
  if (process.argv.includes('--check')) {
    const stored = JSON.parse(readFileSync(DATA, 'utf8'));
    const same = JSON.stringify(fresh.examples) === JSON.stringify(stored.examples) && fresh.sourceHash === stored.sourceHash;
    if (!same) {
      console.error('src/data/showcase-output.json is stale. Run: node scripts/record-showcase-output.mjs');
      console.error(JSON.stringify({ recorded: stored.examples, now: fresh.examples }, null, 2));
      process.exit(1);
    }
    console.log('showcase output matches the recording');
  } else {
    mkdirSync(dirname(DATA), { recursive: true });
    writeFileSync(DATA, JSON.stringify(fresh, null, 2) + '\n');
    console.log(`recorded ${Object.keys(fresh.examples).length} examples at ${fresh.commit}`);
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) main();
