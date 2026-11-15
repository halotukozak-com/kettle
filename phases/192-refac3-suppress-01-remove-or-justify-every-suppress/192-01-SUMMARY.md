---
phase: 192-refac3-suppress-01-remove-or-justify-every-suppress
plan: 01
completed: 2026-11-15
---

# 192-01 Summary: suppress justification guard

## Delivered

- `.github/scripts/check_suppress_justification.py`, unit-tested and written test-first. Every `@Suppress`, `@file:Suppress` and `@nowarn` needs a comment with text on its line or directly above it.
- `.github/suppress-allowlist.txt` holds the legacy exceptions (four fixture inputs). `.github/suppress-budget.txt` is a ratchet: a count above or below the budget fails.
- Vendored Arrow sources and `examples/feature-showcase/` are excluded explicitly, with unit tests.
- The guard runs in the lint job next to the known-gaps guard.
- The same change cut the count from 36 to 23 (budget 23) by removing or renaming ktlint, max-line-length, wildcard-import, `UnstableApiUsage` and filename suppresses, and kept the rest with a one-line reason. Later cleanups lowered the budget to 21.
- Merged to `main` with green CI.

## Not covered

- 192-02 to 192-05 (module-by-module max-line-length, the remaining main-code suppresses, closing) are only partly done by this change; they stay open.
