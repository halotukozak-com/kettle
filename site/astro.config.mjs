import starlight from '@astrojs/starlight';
import { defineConfig } from 'astro/config';

const plugins = [];
if (process.env.CHECK_LINKS) {
  const { default: starlightLinksValidator } = await import('starlight-links-validator');
  plugins.push(starlightLinksValidator());
}

export default defineConfig({
  site: process.env.SITE_URL,
  base: process.env.SITE_BASE ?? '/',
  integrations: [
    starlight({
      title: 'Kettle',
      customCss: [],
      plugins,
    }),
  ],
});
