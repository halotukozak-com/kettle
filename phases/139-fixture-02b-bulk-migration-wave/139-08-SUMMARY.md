---
phase: 139-fixture-02b-bulk-migration-wave
plan: 08
subsystem: kettle-compiler-plugin tests
tags: [gate, parity, reconciliation, FIXTURE-02b]
requirements: [FIXTURE-02b]
key-files:
  created: [139-AFTER-plugin.cases, 139-GATE-EVIDENCE.md, 139-RECONCILIATION.md, 139-CLOSE-NOTES.md]
---

# Phase 139 Plan 08: Closing gate and reconciliation

Phase 139 closes its evidence from CI run 42809423453 (head 4bd8fafb): parity unexplained=0, and `ScalaOracle.compile(` sites 266 -> 186 reconcile exactly (266 - 81 migrated + 1 runner site). FIXTURE-02b stays Pending.

## Result

- Gate verdict: PASS. `parity_diff.py --full` with the six manifests: `removed=181 added=230 fail_to_pass=92 unexplained=0`. BEFORE 683 = 537 PASS / 146 FAIL; AFTER 732 = 732 PASS.
- Evidence: `139-GATE-EVIDENCE.md` (commands, arithmetic, classification, FAIL->PASS list), `139-RECONCILIATION.md` (per-class sites, residue, waivers, Phase 140 inputs), `139-CLOSE-NOTES.md` (proposed tracker text; no tracker file edited).
- Manifests re-verified at HEAD: six `manifest_check.py --final --floor-rev 7248aca7` runs OK. `kettle-compiler-plugin/src/main` diff against the plan 01 base is empty.

## Deviations from Plan

1. [Standing user rule] No local Gradle run. The AFTER cases come from the CI artifact `test-reports-scala-3.9.0` of run 42809423453, rendered from Gradle HTML reports with `html_cases.py` (the plan's local `--rerun-tasks` run and wall clock do not exist). The artifact was downloaded into a fresh directory and treated as untrusted.
2. No dedicated worktree: the work added only new planning files and ran no build, so it was done in the main tree (clean at start) and committed with explicit-path `git commit -- <paths>`.
3. Mechanism difference between BEFORE (local JUnit XML) and AFTER (CI HTML) is recorded and quantified in the gate evidence: no non-migrated name differs.
4. The 87 FAIL->PASS in non-migrated classes are caused by non-139 commit `1ffadfa5` (after BEFORE's base), not by the migration; only 5 of the 92 are in-place recoveries of migrated classes. The script treats any FAIL->PASS as an improvement, so this is disclosed here rather than left to the script.
5. Per-plan SUMMARY E018 removal counts sum to 53 against the parity run's 54 (plan 04 bookkeeping); the parity run is the authority (see reconciliation).
6. The CI run's overall conclusion is `failure` because the `arrow-showcase` step failed (example removed; fixed by `f4725a92`); `Build and test` itself was green.

## Foreign dirty files

None: `git status --short` at start was clean.

## Self-Check: PASSED
