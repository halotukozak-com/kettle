import { definePlugin } from '@astrojs/starlight/expressive-code';

const withoutCopyButton = (node) => {
  if (node.children === undefined) return;
  node.children = node.children.filter((child) => !(child.type === 'element' && child.properties?.className?.includes('copy')));
  node.children.forEach(withoutCopyButton);
};

// The landing samples are demos, not snippets to paste: a block with the `nocopy` meta word loses its copy button.
const noCopy = definePlugin({
  name: 'no-copy',
  hooks: {
    postprocessRenderedBlock: ({ codeBlock, renderData }) => {
      if (codeBlock.meta.split(/\s+/).includes('nocopy')) withoutCopyButton(renderData.blockAst);
    },
  },
});

const textOf = (node) => (node.type === 'text' ? node.value : (node.children ?? []).map(textOf).join(''));

const isLeaf = (node) => node.type === 'element' && node.children.length > 0 && node.children.every((child) => child.type === 'text');

/** The elements of a line that hold only text, in reading order, with the parent they sit in. */
const leaves = (node, found = []) => {
  for (const child of node.children ?? []) {
    if (isLeaf(child)) found.push({ parent: node, element: child });
    else if (child.type === 'element') leaves(child, found);
  }
  return found;
};

const quiet = (element, text) => ({
  ...element,
  properties: { ...element.properties, className: [...(element.properties?.className ?? []), 'println-dim'] },
  children: [{ type: 'text', value: text }],
});

/** Splits a text-only element at the given dim ranges, so only those characters get the quiet class. */
const segments = (element, from, ranges) => {
  const text = textOf(element);
  const out = [];
  let cursor = 0;
  for (const [start, end] of ranges) {
    const lo = Math.max(start - from, 0);
    const hi = Math.min(end - from, text.length);
    if (lo >= hi) continue;
    if (lo > cursor) out.push({ ...element, children: [{ type: 'text', value: text.slice(cursor, lo) }] });
    out.push(quiet(element, text.slice(lo, hi)));
    cursor = hi;
  }
  if (cursor === 0) return [element];
  if (cursor < text.length) out.push({ ...element, children: [{ type: 'text', value: text.slice(cursor) }] });
  return out;
};

const quietPrintlnCall = (line) => {
  const text = textOf(line);
  const start = text.indexOf('println(');
  const end = text.trimEnd().length - 1;
  if (start === -1 || text.slice(0, start).trim() !== '' || text[end] !== ')') return;
  const ranges = [[start, start + 'println('.length], [end, end + 1]];
  let from = 0;
  for (const { parent, element } of leaves(line)) {
    const replacement = segments(element, from, ranges);
    from += textOf(element).length;
    if (replacement.length === 1 && replacement[0] === element) continue;
    parent.children.splice(parent.children.indexOf(element), 1, ...replacement);
  }
};

const visitLines = (node) => {
  if (node.type !== 'element') return (node.children ?? []).forEach(visitLines);
  if ((node.properties?.className ?? []).includes('ec-line')) return quietPrintlnCall(node);
  node.children.forEach(visitLines);
};

// A println call only reports a value the sample already computed, so on the landing the call itself (`println(` and its
// closing parenthesis) is drawn quieter than the argument, which is the code that does the work. The look is in landing.css.
const quietPrintln = definePlugin({
  name: 'quiet-println',
  hooks: {
    postprocessRenderedBlock: ({ codeBlock, renderData }) => {
      if (codeBlock.meta.split(/\s+/).includes('nocopy')) visitLines(renderData.blockAst);
    },
  },
});

export default { plugins: [noCopy, quietPrintln] };
