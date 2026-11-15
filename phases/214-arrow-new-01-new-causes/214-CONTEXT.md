# Phase 214: Causes Found by the Extended Census - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-10
**Depends on:** Phases 205 and 206. The user reviews the NEW rows and approves the split into plans before any is written.

## Goal

Every cause that the Phase 205 and 206 measurement finds beyond the seven known ones is fixed or put on the intended-negatives list. THIS PHASE IS A PLACEHOLDER: its plans and size are unknown until Phases 205 and 206 report.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- Intended negatives need the user's approval entry by entry.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans are written after the discussion of this phase; sizes depend on the Phase 205-206 measurement.

## Input from Phase 205 (2026-11-15)

The Phase 205 census (`.planning/phases/205-arrow-measure-01-module-census/205-CENSUS.md`, Arrow 2.3.0, `origin/main` 152a97f95) found no Kettle construct label beyond the known seven in the 26 measured modules. Its NEW causes are 72 front-end diagnostics (unresolved classifier or supertype classifier on the classpath: arrow-core-retrofit 66, arrow-functions 3, arrow-fx-stm 2, arrow-resilience 1) and 52 runtime-backing skips (arrow-functions 48, arrow-core-high-arity 1 with a signature mismatch; arrow-fx-stm, arrow-optics, arrow-resilience 1 each with a missing host member). The rows are in the ROADMAP Phase 214 section. Whether the classifier cases are a Kettle gap or a measurement-classpath gap (retrofit2 and `kotlin/Function0`, `kotlin/Throwable` reported unresolved) is not yet known and is the first thing to find out.
