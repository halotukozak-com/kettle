---
phase: 226-ktlint-02-bump-to-2-0
plan: 01
subsystem: tooling
tags: [ktlint, measurement]
requirements-completed: [KTLINT-02]
key-files:
  created:
    - .planning/phases/226-ktlint-02-bump-to-2-0/226-01-MEASUREMENTS.md
    - .planning/phases/226-ktlint-02-bump-to-2-0/226-01-findings.tsv
metrics:
  completed: 2026-11-18
---

# Phase 226 Plan 01: ktlint 2.0.0-ALPHA-4 measurement Summary

ALPHA-4 parses all 198 listed files (the list has 198 entries, not 195), reports 1830 violations before format and
leaves 648 after one format pass, and its `when-entry-bracing` autofix corrupts guarded `when` entries.

## Results

- Parse: 198 of 198 listed files parse, 0 crashes, regenerated unparseable list is empty.
- Control: ktlint 1.8.0 on main, 0 violations (1392 files checked, 198 excluded).
- Census before format: 1830 violations in 151 of 1590 files (top rules: property-naming 386,
  chain-method-continuation 341, argument-list-wrapping 242, indent 159, when-entry-bracing 129).
- After one `ktlintFormat`: 648 findings in 100 files (381 property-naming, 109 chain-method-continuation,
  40 max-line-length, 37 when-entry-bracing); diff 107 `.kt` files, +1483/-982; no `src/test/resources` file touched.
- Full numbers and the per-rule tables: `226-01-MEASUREMENTS.md`; per-finding rows: `226-01-findings.tsv`
  (before format), `226-01-findings-after-format.tsv`.

## Decisions surfaced for the user

1. `when-entry-bracing` autofix drops the type condition of guarded entries (`is X if cond ->` becomes `if cond ->`),
   producing an unparseable file (3 entries, `IrModuleExtractor.kt`). Plan 02 needs the rule off during format, hand
   fixes, or an `.editorconfig` change.
2. `property-naming` flags 381 SCREAMING_CASE vals inside `companion { }` blocks: suppress, rename, or disable.

## Deviations from Plan

- The scratch branch was created inside the executor worktree (a linked worktree of main) rather than as a second
  worktree; it was deleted at the end and the worktree returned to its own branch.
- The Write tool could not reach `.planning` from the isolated worktree, so the phase-directory files were copied with
  the shell. Nothing was committed in `.planning`; nothing was pushed.
- A second `ktlintFormat` pass was run beyond the plan to test convergence (total 648 to 628).

## Self-Check: PASSED
