const ROW = /^\| `\d/;
const BULLET = /^- \*\*`([^`]+)`([^*]*)\*\*\s*(.*)$/;
/** Sum of every "N <label>" figure in a cell; a missing figure counts as zero. */
const total = (text, label) =>
  [...text.matchAll(new RegExp(`(\\d+) ${label}`, 'g'))].reduce((sum, match) => sum + Number(match[1]), 0);
const unquote = (cell) => cell.replaceAll('`', '');
const cells = (line) => line.replace(/^\||\|\s*$/g, '').split('|').map((cell) => cell.trim());

function property(properties, name) {
  const line = properties.split('\n').find((candidate) => candidate.startsWith(`${name}=`));
  if (line === undefined) throw new Error(`gradle.properties has no ${name}`);
  return line.slice(name.length + 1).split(',').map((value) => value.trim()).filter(Boolean);
}

/** Bullets of the Scala 3 legs section, each joined with its continuation lines, keyed by the gradle leg name. */
function documentedLegs(lines) {
  const bullets = [];
  for (const line of lines) {
    if (line.startsWith('- **`')) bullets.push(line);
    else if (bullets.length > 0 && line.startsWith('  ')) bullets[bullets.length - 1] += ` ${line.trim()}`;
  }
  return new Map(
    bullets.flatMap((bullet) => {
      const match = BULLET.exec(bullet);
      if (match === null) return [];
      const [, name, boldRest, rest] = match;
      const bold = boldRest.replace(/^[,.]\s*/, '').replace(/^the\s+/, '').replace(/\s+leg\.?$/, '').replace(/[.\s]+$/, '');
      const sentence = rest.split(/\.\s/)[0].replace(/\.$/, '');
      return [[name.replace(/^\d+-/, ''), { label: name, role: bold || sentence }]];
    }),
  );
}

export function parseCompatibility(markdown, gradleProperties) {
  const lines = markdown.split('\n');
  const rows = lines.filter((line) => ROW.test(line)).map(cells);
  if (rows.length === 0) throw new Error('docs/COMPATIBILITY.md has no table row starting with a Kotlin line');

  const kotlin = rows.map(([line, kind, , consumer, plugin]) => {
    const version = unquote(line);
    const runs = /(\d+) run/.exec(plugin) ?? /full suite \((\d+)\)/.exec(plugin);
    return {
      line: version,
      label: /^\d+\.\d+/.exec(version)[0],
      current: kind.startsWith('current'),
      consumerTested: consumer.startsWith('tested'),
      pluginTested: plugin.startsWith('tested'),
      pluginRuns: runs === null ? null : Number(runs[1]),
      knownFailures: total(plugin, '(?:known )?failures?'),
      notApplicable: total(plugin, 'not applicable'),
      notSupported: total(plugin, 'not supported'),
    };
  });
  const measuredOn = [...new Set(rows.flatMap(([, , versions]) => unquote(versions).split(/[,\s]+/).filter(Boolean)))];

  const documented = documentedLegs(lines);
  const nonBlocking = new Set(property(gradleProperties, 'kettleScalaNonBlockingLegs'));
  const legs = property(gradleProperties, 'kettleScalaPushLegs').map((leg) => {
    const found = documented.get(leg);
    if (found === undefined) throw new Error(`docs/COMPATIBILITY.md does not describe the Scala leg ${leg}`);
    return { leg, label: found.label, role: found.role, blocking: !nonBlocking.has(leg) };
  });
  const nightly = lines.find((line) => line.startsWith('Manually triggered nightly builds')) ?? '';
  // The legs where the fixture for inherited Java statics is not applicable, read from the gating table.
  const staticsRow = lines.find((line) => line.startsWith('| Multi-file facade statics reachable')) ?? '';
  const staticsGapLegs = [...(staticsRow.split('|')[3] ?? '').matchAll(/`([^`]+)`/g)].map((match) => match[1]);
  return { kotlin, measuredOn, staticsGapLegs, legs, nightly };
}
