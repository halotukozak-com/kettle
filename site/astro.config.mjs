import starlight from '@astrojs/starlight';
import { defineConfig } from 'astro/config';
import { GROUPS, TABLE } from './scripts/sync-docs.mjs';

const plugins = [];
if (process.env.CHECK_LINKS) {
  const { default: starlightLinksValidator } = await import('starlight-links-validator');
  plugins.push(starlightLinksValidator());
}

const sidebar = GROUPS.map((group) => ({
  label: group,
  items: TABLE.filter((row) => row.group === group)
    .sort((a, b) => a.order - b.order)
    .map(({ slug, label }) => ({ slug, label })),
}));

export default defineConfig({
  site: process.env.SITE_URL,
  base: process.env.SITE_BASE ?? '/',
  redirects: { '/supported': '/features' },
  integrations: [
    starlight({
      title: 'Kettle',
      customCss: ['./src/styles/theme.css'],
      components: { PageTitle: './src/components/PageTitle.astro', Footer: './src/components/Footer.astro', ThemeProvider: './src/components/ThemeProvider.astro', ThemeSelect: './src/components/ThemeSelect.astro', Search: './src/components/Search.astro', Header: './src/components/Header.astro', SiteTitle: './src/components/SiteTitle.astro' },
      sidebar,
      plugins,
    }),
  ],
});
