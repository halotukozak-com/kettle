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

const markPrintlnLines = (node) => {
  if (node.type !== 'element') return (node.children ?? []).forEach(markPrintlnLines);
  const classes = node.properties?.className ?? [];
  if (classes.includes('ec-line') && textOf(node).trimStart().startsWith('println(')) {
    node.properties.className = [...classes, 'println-line'];
    return;
  }
  node.children.forEach(markPrintlnLines);
};

// A println line only reports a value the sample already computed, so on the landing it is drawn quieter than the code
// that does the work. The look lives in landing.css.
const quietPrintln = definePlugin({
  name: 'quiet-println',
  hooks: {
    postprocessRenderedBlock: ({ codeBlock, renderData }) => {
      if (codeBlock.meta.split(/\s+/).includes('nocopy')) markPrintlnLines(renderData.blockAst);
    },
  },
});

export default { plugins: [noCopy, quietPrintln] };
