---
phase: 156-pkg-rename
plan: 04
subsystem: build-tooling
tags: [rename, ci, parity]
requires: [156-03]
provides:
  - PR https://github.com/halotukozak-com/kettle/pull/33 with green CI, not merged
requirements: [PKG-RENAME-01]
metrics:
  completed: 2026-11-13
---

# Phase 156 Plan 04: PR, CI and parity (stopped before the merge checkpoint)

Pushed `rename/halotukozak`, opened PR #33, CI run 43437939123 green on first try (22m54s): all jobs SUCCESS including test-gradle-plugin (3.3.9, 3.9.0, 3.10.1), showcase (same three) and the 3.10.1 leg. Test counts identical to baseline (18 rows), grep gate empty, javap parity documented in 156-PARITY.md.

## Deviations

- [Rule 3] `javap-parity.py` got `--normalize-rename` (rename mapping plus value-class mangling-hash blanking, both required: Kotlin derives mangled names and `$dev_kettle_kettle_<module>` suffixes from the FQN/group), with a test. Tool lives in Phase 148 tools.
- javap parity was run for 5 modules (main classes) only, compiled locally one module at a time.
- No CI fixes were needed.

## Pending (user)

Merge checkpoint: the main tree no longer shows SuspendClassMemberRuntimeRoundTripTest.kt as modified (check whether it was committed at the old path; if so migrate it), `gradle/libs.versions.toml` still dirty. Master CI after merge and marking PKG-RENAME-01 complete remain open.

## Self-Check: PASSED
