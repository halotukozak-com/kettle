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

export default { plugins: [noCopy] };
