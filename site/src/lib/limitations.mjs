const cells = (line) => line.replace(/^\||\|\s*$/g, '').split('|').map((cell) => cell.trim());
const ROW = /^\|.*\(`[A-Z][A-Z_]+`\)/;

/** First sentence of a table cell, without a trailing full stop. */
const firstSentence = (text) => text.split(/\.\s/)[0].replace(/\.$/, '');

/**
 * The refusals of docs/guide/unsupported-constructs.md, one entry per table row. Rows whose "Could we?" cell says there is
 * nothing to lift describe source kotlinc itself rejects, which is not a limit of Kettle, and rows whose status says the
 * category is no longer raised describe a fixed limit, so both are left out.
 */
export function parseLimitations(markdown) {
  const rows = markdown.split('\n').filter((line) => ROW.test(line) && !line.includes('Construct (`ENUM_NAME`)')).map(cells);
  if (rows.length === 0) throw new Error('unsupported-constructs.md has no refusal table row');
  return rows
    .filter(([, , status, , could]) => !/^No: nothing to lift/.test(could) && !/^No longer raised/.test(status))
    .map(([construct, kotlin, status, why, could]) => ({
      name: construct.replace(/\s*\(`[A-Z_]+`\)\s*$/, '').replaceAll('`', ''),
      example: kotlin,
      status,
      partial: status.startsWith('Partly'),
      why: firstSentence(why),
      could: could.split(/[:(]/)[0].trim(),
    }));
}
