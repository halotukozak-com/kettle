# Phase 171: SITE-SCAFFOLD-01 - Astro Starlight Scaffold and Docs Sync

**Milestone:** v0.31 Documentation Site (scope approved by the user 2026-11-14)

## Goal

A `site/` directory builds a Starlight site from the repository's guide pages without a second copy of the prose: `docs/guide/` stays the single source, a sync step turns it into Starlight content at build time.

## Decisions (user, 2026-11-14, do not reopen)

- Generator: Astro Starlight (built-in Pagefind search, dark mode, accessible defaults).
- The repository is private and Pages is unavailable on the Free plan for private repositories. The site is built and uploaded as a CI artifact only. Deploy to GitHub Pages happens after the repository goes public in v1.0.0. Nothing may be exposed meanwhile.
- Licence of the repository: Apache-2.0 (decision `licence-choice` answered; the site footer and docs name it, the file itself belongs to Phase 168).

## Decisions made while planning (change only with the user)

- Location `site/` at the repository root; own `package.json` and committed `package-lock.json`; npm, Node 22 LTS, exact versions pinned (resolve with `npm view` at execution time, record in the plan summary; never `latest`).
- Single source of truth: `docs/guide/*.md` plus `docs/COMPATIBILITY.md`. `site/scripts/sync-docs.mjs` copies them to `site/src/content/docs/` (git-ignored) and adds Starlight front matter (title from the first `# H1`, description from the first paragraph, sidebar order from a table in the script) and rewrites relative `.md` links to site routes. Rejected: committing copied pages (drift), symlinks (break on Windows checkouts and Astro content collections).
- Content layout (Starlight docs, `StarlightPage`): `site/src/content/docs/` is generated and git-ignored; the hand-written landing page is the tracked `site/src/pages/index.astro` (Phase 173); the sync never writes `index`.
- `site` and `base` come from the environment (`SITE_URL`, `SITE_BASE`), default none and `/`, so the preview artifact opens from any path and the later Pages deploy sets both without a code change.
- Contributor pages (`docs/contributing/`) are NOT on the site in this milestone (open question to the user); the guide links to them on GitHub only after the repository is public, so the site does not link to them at all.
- Site text carries no phase, plan or requirement identifiers and no claim that the repository is public or any artifact is published.

## Scope fence

In: `site/` scaffold, sync script and its tests, `.gitignore` entries, Starlight config skeleton.
Out: page copy for the landing page (173), the workflow (174), Lighthouse and README (175), any deploy.

## Inputs

- PR #60 branch `origin/docs/split-user-guide-and-internals` holds `docs/guide/{overview,usage,supported,configuration,troubleshooting,feature-parity,unsupported-constructs}.md`, `docs/README.md`, `docs/contributing/`.
- Starlight docs via context7 (`/withastro/starlight`): `sidebar` with `autogenerate`, frontmatter `sidebar.order`, `template: splash`, `site`/`base`, `starlight-links-validator` plugin.
- `.github/workflows/ci.yml` (path filters), `.gitignore`.

## Blockers

- PR #60 (docs split) must be merged to main before 171-02 can run against the real guide; 171-01 does not need it.
- Phase 167 (features list) is blocked on Phase 151; the site picks up its page through the sync table when it lands (no change to this phase).
