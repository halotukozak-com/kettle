# Phase 173: SITE-LANDING-01 - Landing Page

**Milestone:** v0.31 Documentation Site

## Goal

A distinctive, pretty landing page (Starlight `splash` template with custom components) that tells a first-time visitor in one screen what Kettle does, shows real code, and sends them to the right guide page.

## Decisions

- Design direction is chosen with the `frontend-design:frontend-design` skill and recorded in `173-DESIGN.md` before any CSS. Brief for the direction (the plan may refine, not drop): Kettle turns Kotlin into Scala 3; the visual idea is two languages meeting in one artifact (a Kotlin snippet and the Scala call site side by side, joined by a thin "TASTY" seam). Avoid the templated Starlight hero (centered logo, three cards). One accent pair (Kotlin-side warm, Scala-side cool) on a neutral base, a characterful display face for headings plus a mono face for code, both self-hosted (no third-party font request, so the preview artifact makes no outbound calls).
- Sections in order: hero (headline, one-sentence promise, two buttons: "Get started" -> usage, "What is supported" -> supported), side-by-side Kotlin to Scala example, "three ways in" (Gradle plugin, sbt/Mill consumer, scala-cli) with one line each, supported versions strip (generated from `docs/COMPATIBILITY.md` at build time, never typed), honest status and limits block with a link to the unsupported-constructs page, footer (Apache-2.0 licence, version).
- Every code sample on the page is copied from a tested fixture or from `EXAMPLE-RUN.md` of the README phase (verbatim, source named in a comment in the component); nothing invented.
- Honest status wording: no "production ready", no "published" claim; the install block says how to obtain the artifacts from a checkout until the coordinates are published (same rule as the README).
- Light and dark theme both designed, `prefers-reduced-motion` respected, no animation required to read the page, no JavaScript needed for content.

## Scope fence

In: the tracked `site/src/pages/index.astro` (decided: `StarlightPage` with `template: 'splash'`, outside the generated content folder), `site/src/components/`, `site/src/styles/`, fonts, an Open Graph image, `173-DESIGN.md`.
Out: guide copy, CI, Lighthouse thresholds (175 measures the result).

## Inputs

`frontend-design:frontend-design` skill; `docs/guide/supported.md` (for the claims strip), `.planning/phases/165-readme-01-reader-first-readme/EXAMPLE-RUN.md`, `docs/COMPATIBILITY.md`, Phase 171-172 output.

## Blockers

Phase 171 done. The example block waits for the README example run (165-02 summary exists, so unblocked). Final coordinates wait for Phase 170 (use current names, update after).
