---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 20
subsystem: model, docs
tags: [registry, retire]
requirements: [UNSUP-ZERO-01]
status: merged via PR #41; main CI run not yet confirmed green
completed: 2026-11-14
---

# Phase 151 Plan 20: retire OTHER and NON_IDENTIFIER_NAME Summary

The two registry entries with no raise site left are gone; the reference now lists 12 categories (3 refused, 9 partly refused).

## What landed

- `OTHER` and `NON_IDENTIFIER_NAME` deleted from `UnsupportedFeature.kt`; a test pins that neither is registered (written first, failed before the removal).
- `docs/UNSUPPORTED_CONSTRUCTS.md` rewritten (14 -> 12 categories); two zero rows dropped from `ARROW-COVERAGE-BASELINE.md`.
- Local: all-module compile; `kettle-model` and `kettle-mapper` `*UnsupportedFeature*` tests. Fixtures and full suites were left to CI.
- Open: `docs/FEATURE_PARITY.md` still has a stale ktor line (already lifted). The retired-categories test from this plan lacked `@Test` and never ran; fixed in plan 23.
