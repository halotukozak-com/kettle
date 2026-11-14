# Phase 175: SITE-QUALITY-01 - Quality Gates, README Hook-up and Exposure Guard

**Milestone:** v0.31 Documentation Site

## Goal

The site meets accessibility and performance thresholds that a script enforces, the README is short and points at the site, and a check proves nothing is exposed before v1.0.0.

## Decisions

- Quality gate: Lighthouse CI (`@lhci/cli`, pinned) against the built `site/dist` served locally, assertions: accessibility >= 0.95, best-practices >= 0.95, SEO >= 0.9, performance >= 0.85 on the landing page and on one guide page; thresholds are measured first, then set to the measured floor minus a margin, and recorded.
- Exposure guard: a script `site/scripts/check-exposure.mjs` fails if the workflow has an enabled deploy job, if `site/dist` contains absolute URLs to the private repository, personal paths (`/Users/`), runner names, or `.planning`; the config (switch added in 175-01 so Lighthouse measures the real build, with `is-crawlable` off until v1.0.0) sets `<meta name="robots" content="noindex">` for artifact builds (`SITE_INDEXABLE` unset) so a leaked preview is not indexed; the flag flips in the Pages deploy plan of v1.0.0.
- README: the short README (Phase 165 plan 03, held) is finished here, not duplicated: what and why in 3 lines, the verified example, install, a "Documentation" line linking to the site URL placeholder and to `docs/`. Until the site is public the README links to `docs/README.md` in the repository, and the plan lists the single line to swap in v1.0.0. This phase does not rewrite the README independently of Phase 165; it depends on 165-03.
- v1.0.0 hand-off page `site/DEPLOY.md`: exact steps (set `SITE_URL`/`SITE_BASE`, flip `if: false`, enable Pages, drop noindex, swap the README line), written now so the public release is mechanical.

## Scope fence

In: Lighthouse config and gate, exposure script and test, README hook-up, `site/DEPLOY.md`.
Out: actually deploying, buying a domain, analytics (none; no tracking scripts).

## Inputs

Phases 171-174; README plan 165-03; `docs/contributing/ci.md`.

## Blockers

PR #60 merged (docs/README.md). 165-03 (README, 190 lines vs limit 80) must be executed or merged with this phase; Phase 170 for the final coordinates in the README; the v1.0.0 milestone for the actual deploy.
