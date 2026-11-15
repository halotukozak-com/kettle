---
phase: 163-test-enable-01-launcher-tests
plan: 01
status: complete
requirements: [TEST-ENABLE-01]
---

# 163-01 Summary

Verified 2026-11-15 against origin/main (f62c58ee1) and PR #58 (merged, c6c8450ec).

Done:
- The user installed and warmed sbt 1.10.7, Mill 0.12.5 and scala-cli 1.19.0 at `/usr/local/bin` on the shared runner machine (ARM64 Linux, OpenJDK 21); the inventory is in `163-RESULT.md` (`## Launchers`).
- The launchers section exists on main, now at `docs/contributing/ci.md`, `### Build-tool launchers` (the docs moved from `docs/CI.md`): paths, versions, the rule that nothing in CI installs them.

Not done by this plan: the Kotlin/Native probe (decision `p163-native-probe`: off); it is not a deliverable of 163-01.
