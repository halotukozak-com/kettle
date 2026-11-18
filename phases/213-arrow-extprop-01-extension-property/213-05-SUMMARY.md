---
phase: 213-arrow-extprop-01-extension-property
plan: 05
subsystem: docs-and-census
tags: [extension-property, docs, arrow-census]
requires: [213-04]
provides:
  - docs rows and stale-text sweep for extension properties
  - regenerated Arrow census (arrow-failures.json) from a real run on the pushed branch
key-files:
  modified:
    - docs/guide/supported.md
    - docs/guide/feature-parity.md
    - docs/guide/unsupported-constructs.md
    - ~/gsd-dashboard/arrow-failures.json (outside the repo)
metrics:
  tasks: 2
  completed: 2026-11-18
---

# Phase 213 Plan 05: Docs and census Summary

The guide now states that extension properties derive (`extension` getter `def value`, setter `def value_=`), with the contextual and IR-mode `@JvmName` limits spelled out, and the Arrow census regenerated from the pushed branch shows zero extension-property entries.

## Commits (branch feat/extension-property-extraction, pushed)

- 103b0803a docs: extension properties are derived, with the contextual and IR @JvmName limits stated

## Task 1: docs

- supported.md: the refusal row became a supported row (top-level and member extension of a class or interface; proven on published arrow-atomic `value` incl. assignment and arrow-fx-stm `STM.value`; receiver spelled as expanded `AtomicReference[T]`, not the `Atomic` alias; IR `@JvmName` accessors skipped, jar mode derives them) plus a separate refused row for context parameters with the real diagnostic text.
- feature-parity.md: the current-behaviour sentence (ktor `ProxyConfig.type`) rewritten; the three dated sweep measurements (okio, ktor-server, clikt) stay as history with one clause each saying extension properties derive since and were not re-measured; the arrow-fx-coroutines line keeps its count and states that `errorOrNull` is `@PublishedApi internal`, so it is not public API and is omitted (it does not claim it derives).
- unsupported-constructs.md: known-gaps sentence now names only the context-parameter case.
- Line numbers drifted by 2 from the plan (508/598 etc.); content was re-grepped before editing. No measured number was altered; no GSD identifiers in the diff (grep prints 0).
- `:kettle-model:test --tests '*UnsupportedFeatureTest*'`: BUILD SUCCESSFUL.

## Task 2: census

Measured with `measure-arrow.sh` against ref e1c554105 (pushed branch head at that time; the docs commit does not change code). Backup kept at `~/gsd-dashboard/arrow-failures.json.before-extprop-fix`. Census not hand-edited.

- `grep -c "extension property (has a receiver type)"`: 47 before, 0 after (no deliberately refused shape produces that wording; contextual ones are a different diagnostic and none occurs in the Arrow modules).
- Lane changes (frontend_diagnostics before -> after; emitted in parentheses when it moved):
  - consumer-arrow-atomic: 3 -> 0
  - consumer-arrow-core-serialization: 1 -> 0
  - consumer-arrow-fx: 9 -> 8 (the `errorOrNull` entry is gone; it is internal and now silently omitted)
  - consumer-arrow-fx-stm: 3 -> 2
  - consumer-arrow-optics: 24 -> 4 (emitted 29 -> 32)
  - consumer-arrow-optics-reflect: 7 -> 0
- No other lane changed; `new_causes` identical; `errors` list 367 -> 334 entries; plugin-source and proof-tests lanes unchanged. The `fe-other` cause "pominięta deklaracja (inne)" disappeared from atomic, core-serialization, fx, fx-stm, optics and optics-reflect.
- Criterion 2 (scoped to Arrow modules of the census): every extension property in the Arrow modules is either derived or, for `errorOrNull`, omitted as internal Kotlin API.

## Deviations from Plan

1. Plan expected `errorOrNull` to be derived or listed with a pinned reason; it is neither listed nor derived because it is `@PublishedApi internal` (pinned by the fixture from the previous plan); docs say so.
2. Docs lines were located by content, not the plan's line numbers (offset by about 2).
3. Census ref was the pushed commit sha rather than a branch name; measurement ran about 10 minutes in the background.

## Known Stubs

None.

## Self-Check: PASSED
