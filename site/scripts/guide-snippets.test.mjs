import test from 'node:test';
import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { join } from 'node:path';

const repo = fileURLToPath(new URL('../..', import.meta.url));
const read = (path) => readFileSync(join(repo, path), 'utf8');

const fixtures = 'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures';
const consumerFixtures = 'kettle-testkit/src/test/resources/consumerFixtures';
const spike = 'kettle-gradle-plugin/src/test/kotlin/halotukozak/kettle/gradle';

// For every Scala and Kotlin block of the guide, in page order, the compiled or executed files it is taken from.
const SOURCES = {
  'features.md': [
    [`${consumerFixtures}/arrow-either-bind-raise-dsl/EitherBindConsumer.scala`],
    [`${fixtures}/kreflecttype-kfunction0-kfunction1-and-kfunction2-typed-2/ReflectFn.kt`],
    [`${fixtures}/kreflecttype-kfunction0-kfunction1-and-kfunction2-typed-2/FunctionConsumer.scala`],
  ],
  'unsupported-constructs.md': [
    [`${fixtures}/anyval-class-properties/Lib.kt`],
    [`${fixtures}/anyval-class-properties/Consumer.scala`],
    [`${fixtures}/secondary-constructor-vararg/Errors.kt`],
    [`${fixtures}/secondary-constructor-vararg/Use.scala`],
    [`${fixtures}/abstractvar-generic-interface-implemented-from-scala-is-rejected/Decl.kt`],
    [`${fixtures}/abstractvar-generic-interface-implemented-from-scala-is-rejected/C.scala`],
    [`${fixtures}/abstractvar-generic-interface-implemented-from-scala/Consumer.scala`],
    [`${fixtures}/stdlib-sumof-result-overloads/Consumer.scala`],
  ],
  'runtime.md': [
    [`${fixtures}/suspendabi-suspend-fun-triple-x-composes-correctly-with-a/NonZeroArity.scala`],
    [`${consumerFixtures}/coroutines-delay-suspend-call/DelayProbe.scala`],
    [`${consumerFixtures}/coroutines-flow-oneach-suspend-extension/OnEachSuspendProbe.scala`],
    [`${fixtures}/duration-from-finite-duration/Consumer.scala`],
    [`${fixtures}/result-abstract-parameter/Consumer.scala`],
    [`${consumerFixtures}/kodein-di-bind-singleton-captured-type/BindProbe.scala`],
    ['examples/coroutines-showcase/build.sbt'],
  ],
  'usage.md': [
    ['examples/feature-showcase/kotlin-lib/build.gradle.kts'],
    [`${spike}/support/KettleConsumerSampleProject.kt`],
    ['examples/consumer-showcase/project/plugins.sbt'],
    ['examples/consumer-showcase/build.sbt'],
    ['examples/consumer-showcase/build.sbt'],
    // The fixture assembles build.mill line by line, with its own module name and coordinates.
    [`${spike}/spike/MillPluginFixture.kt`],
    // The KDoc of the extension carries the same block, kept in step with the guide by this test.
    ['kettle-gradle-plugin/src/main/kotlin/halotukozak/kettle/gradle/KettleExtension.kt'],
  ],
};

// What a block calls its own, by page and block number, spelled as the source spells it.
const RENAMES = {
  'usage.md 6': {
    myConsumer: 'probe',
    '["com.halotukozak:kettle-mill-plugin_mill1_3:1.0.0"]': '["$publishedCoordinate"]',
    'Seq(mvn"io.arrow-kt:arrow-core-jvm:2.2.3")': 'Seq(',
  },
};

// Versions differ between the guide (a released coordinate) and a test (the one under test).
const normalise = (line) => line.trim().replace(/\$\{[^}]*\}|\$[A-Za-z_]\w*|\b\d+\.\d+\.\d+(\.\d+)?(-[A-Za-z0-9.]+)?/g, 'V').replace(/\s+\/\/(?!\|).*$/, '').replace(/,$/, '');
const meaningful = (line) => line !== '' && !/^[)\]}]+,?$/.test(line) && !(line.startsWith('//') && !line.startsWith('//|'));

export const codeBlocks = (markdown) => [...markdown.matchAll(/^```(scala|kotlin)\n([\s\S]*?)^```/gm)].map((match) => match[2]);

// `import a.{b, c}` names a.b and a.c: a source may import more in one line than a block needs, or use a wildcard.
const imported = (line) => {
  const match = /^import\s+([\w.]+?)\.(\{([^}]*)\}|[\w*]+)$/.exec(line);
  if (!match) return [];
  return (match[3] ?? match[2]).split(',').map((name) => `${match[1]}.${name.trim()}`);
};

export function missingLines(block, sources) {
  const haystack = sources.flatMap((source) => source.split('\n')).map(normalise);
  const names = new Set(haystack.flatMap(imported));
  const present = (line) => {
    const wanted = imported(line);
    if (haystack.some((candidate) => candidate.includes(line))) return true;
    return wanted.length > 0 && wanted.every((name) => names.has(name) || names.has(name.replace(/[^.]+$/, '*')));
  };
  return block.split('\n').map(normalise).filter(meaningful).filter((line) => !present(line));
}

const rename = (block, renames = {}) => Object.entries(renames).reduce((text, [from, to]) => text.replace(from, to), block);

test('a line that no source holds is reported, whatever the version', () => {
  assert.deepEqual(missingLines('id("a") version "1.0.0"\nfoo()\n', ['  id("a") version "$version"\n']), ['foo()']);
});

test('an import is satisfied by a wider one, not by another package', () => {
  assert.deepEqual(missingLines('import a.{b, c}\nimport d.e\n', ['import a.{c, b, x}\nimport d.*\n']), []);
  assert.deepEqual(missingLines('import a.b\n', ['import z.b\n']), ['import a.b']);
});

test('every Scala and Kotlin block of the guide is taken from a source file', () => {
  const problems = [];
  for (const page of readdirSync(join(repo, 'docs/guide')).filter((name) => name.endsWith('.md'))) {
    const blocks = codeBlocks(read(`docs/guide/${page}`));
    const sources = SOURCES[page] ?? [];
    if (blocks.length !== sources.length) problems.push(`${page}: ${blocks.length} code blocks, ${sources.length} source entries`);
    blocks.slice(0, sources.length).forEach((block, index) => {
      for (const line of missingLines(rename(block, RENAMES[`${page} ${index + 1}`]), sources[index].map(read))) problems.push(`${page} block ${index + 1}: ${line}`);
    });
  }
  assert.deepEqual(problems, []);
});
