const ROW = /^\| `\d/;
const LEG = /^- \*\*`(\d[^`]*)`,\s*(?:the\s+)?([^*.(]*?)(?:\s+leg)?[.*(]/;
const unquote = (cell) => cell.replaceAll('`', '');
const cells = (line) => line.replace(/^\||\|\s*$/g, '').split('|').map((cell) => cell.trim());

export function parseCompatibility(markdown) {
  const lines = markdown.split('\n');
  const rows = lines.filter((line) => ROW.test(line)).map(cells);
  if (rows.length === 0) throw new Error('docs/COMPATIBILITY.md has no table row starting with a Kotlin line');

  const legs = new Map(lines.map((line) => LEG.exec(line)).filter(Boolean).map(([, version, role]) => [version, role]));
  const kotlin = rows.map(([line, kind, versions, consumer, author]) => ({
    line: unquote(line),
    kind: kind.replace(/\s*\(.*$/, ''),
    current: kind.startsWith('current'),
    scala: unquote(versions).split(/[,\s]+/).filter(Boolean),
    consumerTested: consumer.startsWith('tested'),
    authorTested: author.startsWith('tested'),
  }));
  const tableVersions = rows.flatMap(([, , versions]) => unquote(versions).split(/[,\s]+/).filter(Boolean));
  const versions = [...new Set([...tableVersions, ...[...legs.keys()].filter((v) => /^\d+\.\d+\.\d+$/.test(v))])];
  const scala = versions.map((version) => (legs.has(version) ? { version, role: legs.get(version) } : { version }));
  return { kotlin, scala };
}
