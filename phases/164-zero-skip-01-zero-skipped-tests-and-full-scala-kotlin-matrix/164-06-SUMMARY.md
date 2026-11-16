---
phase: 164-zero-skip-01-zero-skipped-tests-and-full-scala-kotlin-matrix
plan: 06
completed: 2026-11-16
---

# 164-06 Summary: Kotlin-line jobs on every Scala leg

## Delivered

- `test-kt` (plugin on Kotlin 1.9 to 2.4) runs on every Scala leg on push, schedule and manual runs; pull requests keep the primary leg only, narrowed by the selector.
- It honours `kettleScalaNonBlockingLegs`; that list is now empty, so the `next` leg blocks.
- `test_ci_workflow_parity.py` pins the leg expression and non-blocking handling of every suite job; `docs/contributing/ci.md` states which events get what.
- Cost: about 12 extra jobs per push or nightly run, roughly 40 runner-minutes.
- Merged to `main`.

## Not covered

`docs/COMPATIBILITY.md` stays untouched until the first push-to-main results of the extra legs are read.
