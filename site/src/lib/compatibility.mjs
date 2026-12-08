const ROW = /^\| `\d/;
const unquote = (cell) => cell.replaceAll('`', '');
const cells = (line) => line.replace(/^\||\|\s*$/g, '').split('|').map((cell) => cell.trim());

function property(properties, name) {
  const line = properties.split('\n').find((candidate) => candidate.startsWith(`${name}=`));
  if (line === undefined) throw new Error(`gradle.properties has no ${name}`);
  return line.slice(name.length + 1).split(',').map((value) => value.trim()).filter(Boolean);
}

/** Cells of the version rows of one `##` section. */
function table(markdown, heading) {
  const section = markdown.split(/^## /m).find((part) => part.startsWith(`${heading}\n`)) ?? '';
  const rows = section.split('\n').filter((line) => ROW.test(line)).map(cells);
  if (rows.length === 0) throw new Error(`docs/COMPATIBILITY.md has no version rows under "## ${heading}"`);
  return rows;
}

export function parseCompatibility(markdown, gradleProperties) {
  const [currentKotlin] = property(gradleProperties, 'kettleKotlinVersion');
  const kotlin = table(markdown, 'Kotlin').map(([line, consumer, plugin]) => {
    const version = unquote(line);
    return {
      line: version,
      label: /^\d+\.\d+/.exec(version)[0],
      current: version === currentKotlin,
      consumerTested: consumer.startsWith('tested'),
      pluginTested: plugin.startsWith('tested'),
    };
  });

  const scala = table(markdown, 'Scala 3');
  // A `3-next` row documents the `next` leg, which CI resolves when a run starts.
  const documented = new Map(scala.map(([version, role]) => [unquote(version).replace(/^\d+-/, ''), { label: unquote(version), role }]));
  const nonBlocking = new Set(property(gradleProperties, 'kettleScalaNonBlockingLegs'));
  const legs = property(gradleProperties, 'kettleScalaPushLegs').map((leg) => {
    const found = documented.get(leg);
    if (found === undefined) throw new Error(`docs/COMPATIBILITY.md does not describe the Scala leg ${leg}`);
    return { leg, label: found.label, role: found.role, blocking: !nonBlocking.has(leg) };
  });
  // The legs that cannot reach Java statics inherited from a superclass.
  const staticsGapLegs = scala.filter(([, , statics]) => statics.startsWith('no')).map(([version]) => unquote(version));
  return { kotlin, staticsGapLegs, legs };
}
