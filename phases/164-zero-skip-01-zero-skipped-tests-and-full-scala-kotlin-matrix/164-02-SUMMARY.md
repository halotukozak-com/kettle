---
phase: 164-zero-skip-01-zero-skipped-tests-and-full-scala-kotlin-matrix
plan: 02
subsystem: ci
tags: [skipped-tests, junit, collect-reports]
---

# 164-02 Summary: skipped-test counter

PR #70 adds `.github/scripts/skipped_tests.py` with 12 unit tests (written first, red until the script existed). The four report uploads in `ci.yml` now also carry the JUnit XML, and `collect-reports` counts skips into the job summary and uploads `skipped-tests-scala-<version>`. The step does not fail the job; `--fail-on-unexplained` is reserved for the gate in 164-07.

Output: JSON with total, unexplained, by_design and per-test class, name, reason, kind and legs, plus a Markdown table.

Measured on the real XML of the first run (Scala 3.9.0): 94 skips, 29 unexplained (25 missing launcher, 3 deep-recursion, 1 wall-clock canary) and 65 by design (Kotlin 1.9 K1 fixtures on the testKt19 leg). The reason in the XML carries a `TestAbortedException: Assumption failed:` prefix, which broke the first classification rule (by_design was 0); the classifier now strips it and a test covers it. Expected after the fix: 29 unexplained and 65 by design, to be confirmed by the rerun of the PR.
