import { existsSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { parseCompatibility } from './compatibility.mjs';
import { readRepoFile } from './samples.mjs';

const fixturesDir = 'kettle-testkit/src/test/resources/consumerFixtures';

/** The ceiling of open known gaps, as the CI guard keeps it. */
export function knownGapBudget(budgetFile) {
  const value = Number(budgetFile.trim());
  if (!Number.isInteger(value) || value < 0) throw new Error('.github/known-gaps-budget.txt is not a count');
  return value;
}

/** The number of refusal categories the unsupported-constructs guide states in its summary. */
export function refusalCategories(guide) {
  const match = /The enum has (\d+) categories/.exec(guide);
  if (match === null) throw new Error('unsupported-constructs.md no longer states how many categories the enum has');
  return Number(match[1]);
}

/** Consumer fixtures: folders of the testkit that hold a Scala consumer compiled against a derived jar. */
export function consumerFixtureCount(root = join(process.cwd(), '..')) {
  const dir = join(root, fixturesDir);
  return readdirSync(dir, { withFileTypes: true }).filter((entry) => entry.isDirectory() && existsSync(join(dir, entry.name, 'setup.properties'))).length;
}

/**
 * Every number shown on the landing page, read from the repository at build time. A number whose source cannot be read
 * makes the build fail instead of falling back to a typed value.
 */
export function landingStats() {
  const { kotlin, legs } = parseCompatibility(readRepoFile('docs/COMPATIBILITY.md'), readRepoFile('gradle.properties'));
  const current = kotlin.find((line) => line.current);
  if (current?.pluginRuns == null) throw new Error('docs/COMPATIBILITY.md gives no test count for the current Kotlin line');
  return [
    { value: current.pluginRuns, label: 'compiler-plugin test cases run on the current Kotlin line', source: 'docs/COMPATIBILITY.md' },
    { value: consumerFixtureCount(), label: 'consumer fixtures: Scala code compiled against a jar Kettle derived', source: fixturesDir },
    { value: kotlin.length, label: 'Kotlin compiler lines under test', source: 'docs/COMPATIBILITY.md' },
    { value: legs.length, label: 'Scala 3 CI legs: the 3.3 floor, the LTS and the newest release', source: 'gradle.properties' },
    { value: knownGapBudget(readRepoFile('.github/known-gaps-budget.txt')), label: 'known gaps, each marked in a test or fixture; CI fails if the count grows', source: '.github/known-gaps-budget.txt' },
    { value: refusalCategories(readRepoFile('docs/guide/unsupported-constructs.md')), label: 'refusal categories in the unsupported-constructs guide', source: 'docs/guide/unsupported-constructs.md' },
  ];
}
