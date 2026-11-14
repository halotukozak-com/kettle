# Phase 172: SITE-CONTENT-01 - Guide Content, Sidebar and Link Gate

**Milestone:** v0.31 Documentation Site

## Goal

Every guide page renders on the site with a sensible title, description, order and sidebar group, all internal links resolve, and the site is usable by a reader who never saw the repository.

## Decisions

- Sidebar groups (hand-ordered, not alphabetical): "Start here" (supported at a glance, how it works), "Using Kettle" (usage, configuration, troubleshooting), "Reference" (feature parity, unsupported constructs, compatibility). Order lives in the sync table from Phase 171.
- Internal links are validated at build time with `starlight-links-validator` (enabled when `CHECK_LINKS=true`, always on in CI). A broken link fails the build.
- Links from guide pages to files outside the site (`../contributing/...`, `../../README.md`, source paths) are listed by the plan and either rewritten to plain text (no link) or dropped; none may point at the private repository.
- Admonitions: legend lines and "what does not exist yet" paragraphs become Starlight asides only where the Markdown source already marks them; no prose is rewritten here beyond link and front-matter fixes (content belongs to Phases 166/167).

## Scope fence

In: sidebar config, sync-table completion, link rewriting rules, validator plugin, a test that fails on identifier leaks.
Out: new prose, landing page, workflow, Lighthouse.

## Inputs

Phase 171 output; `docs/guide/*` after PR #60 merge; `.planning/tools/check_md_links.py` (existing checker, used on `docs/`).

## Blockers

PR #60 merged. Phase 167 page added to the sync table when it exists (one row).
