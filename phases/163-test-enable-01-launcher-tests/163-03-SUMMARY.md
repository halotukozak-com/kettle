---
phase: 163-test-enable-01-launcher-tests
plan: 03
requirements: [TEST-ENABLE-01]
completed: 2026-11-15
status: complete
---

# 163-03 Summary: external-tools workflow and a recorded green run

## Delivered

- Nightly and manually dispatchable workflow `external-tools.yml` runs `:kettle-gradle-plugin:test -PexternalLaunchers=true` with the sbt, Mill and scala-cli launchers on the long runner; the pull-request and push `test-gradle-plugin` job no longer carries launcher arguments (merged earlier).
- A dispatched run is green: 39 test classes, 91 tests, 0 skipped, 0 failures (run 43729808420, recorded in `163-RESULT.md`).
- The first dispatch on `main` found two real test bugs, fixed in a separate change: a directory read as a file in the BSP probe, and a stdlib probe built from the repo's Kotlin version instead of the fixture's 2.4.0.
- The Kotlin/Native probe stays off (runners are linux-aarch64), as decided earlier.

## Not covered

A dispatch on `main` once the fix merges is still to be recorded as the final confirmation.
