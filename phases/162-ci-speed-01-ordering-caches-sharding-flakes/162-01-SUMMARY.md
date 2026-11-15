---
phase: 162-ci-speed-01-ordering-caches-sharding-flakes
plan: 01
requirements: [CI-SPEED-01]
completed: 2026-11-14
---

# 162-01 Summary: lint gates the suites, pull-request fail-fast

CI-SPEED-01 stays unticked; plans 03 and 04 are open.

## Delivered

- Option A: lint (ktlint, version-literal and compatibility-table guards, under a minute) now gates the suites. `test-kt`, `test-plugin`, `test-rest`, `test-gradle-plugin` and `showcase` need `[ matrix, build, lint ]`, so a red lint starts no long suite.
- The matrices of those five jobs use fail-fast only on pull requests; pushes to main, the nightly and manual runs keep every leg. Selector, paths filter and `runs-on` are unchanged.
- `docs/CI.md` describes the gate and the exemption.
- Verified locally per the pull request: actionlint, helper unit tests, ktlintCheck. Merged to `main`.

## Not covered

- The measured effect: `## 162-01 fail-fast` in `162-RESULT.md` is still CI-PENDING (green-path cost, a post-merge red run, the nothing-hidden check).
