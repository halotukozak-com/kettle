# Phase 205: Module Census - Context

**Gathered:** 2026-11-15 (planning only; nothing executed)
**Requirements:** ARROW-01
**Depends on:** None to start; Phase 151 plans already executed are the baseline (measure on `origin/main` at the time, record the SHA).

## Goal

Every `io.arrow-kt` module published at the pinned Arrow release is listed from Maven metadata and measured by the consumer lane, so the starting point is a complete count instead of two modules.

## Decisions already made

- Milestone v0.32 Full Arrow Support is measurement first; the census in `~/gsd-dashboard/arrow-failures.json` (2026-11-15, `origin/main` f62c58ee1) is the starting point and the Arrow dashboard tab becomes the ratchet source.
- Existing Phase 151 plans are referenced, never copied; plans 151-65..69, 189-03 and 200-06 are not edited from this milestone.
- Intended negatives need the user's approval entry by entry.
- DECIDED by the user 2026-11-15: ONE Arrow release for every `io.arrow-kt` module (aligned). Chosen by plan 205-01 from Maven Central metadata: `2.3.0` (`<release>` of `arrow-core` and `arrow-fx-coroutines`, POM `Last-Modified` 2026-10-26, 20 days old on 2026-11-15, curl-verified); property `kettleArrowRelease`. The current split pins (`arrow-core` 2.2.3 in `arrowCoreProbe` and the glue fixture, `arrow-fx-coroutines` 2.3.0) are replaced. The source-test pin of plan 189-03 (`kettleArrowPin`, Arrow source at 2.2.3 for the plugin source lane) stays a separate pin.
- Module list verified at 2.3.0 is in `205-MODULES.md` (31 coordinates: 27 in-scope candidates, 4 excluded: BOM, version catalog, optics compiler plugin, optics KSP plugin). The final scope list stays a USER decision after the census.
- Test-first; no full local test runs, push and read CI; never merge PRs or post GitHub comments unasked.

## Open

Plans 205-01 (pin and module list), 205-02 (consumer-lane wiring), 205-03 (dashboard dump over all modules), 205-04 (JSON lanes, census run, table) are written; 205-03 and 205-04 change files outside the repo (`~/gsd-dashboard`) and are executed by an agent later. Phase 206 sizing waits for 205-04.
