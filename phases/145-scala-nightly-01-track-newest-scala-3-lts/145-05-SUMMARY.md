---
phase: 145-scala-nightly-01-track-newest-scala-3-lts
plan: 05
subsystem: ci
tags: [scala-nightly, workflow_dispatch]
key-files:
  created:
    - .github/workflows/scala-nightly.yml
    - .github/scripts/failing_tests.py
  modified:
    - settings.gradle.kts
    - docs/CI.md
    - docs/version-configuration.md
metrics:
  completed: 2026-11-13
---

# Phase 145 Plan 05: Manual Scala nightly workflow Summary

Tasks 1 and 2 are done; Task 3 (a real dispatch run) is NOT done: it needs the workflow on master, so the plan is not complete and 145-05-NIGHTLY-RUN.md is not written.

- `scala-nightly.yml`: `workflow_dispatch` only (choice input `line`), read-only permissions, `resolve` job builds the leg matrix via `scala_legs.py resolve nightly-3.3|nightly-3.9|nightly-main` (unresolved kinds omitted with a warning, empty list fails), `suite` job (continue-on-error, fail-fast false) runs `./gradlew test --continue -PscalaTestVersion=<v> -PkettleScalaNightlyRepo=true`, summarises failing tests and uploads `nightly-<kind>`. Runner label, mirror action and stagger as in ci.yml. No testKt tasks, no showcase.
- Docs: "Manual Scala nightly run" section in docs/CI.md, pointer in docs/version-configuration.md; both state no support claim may rest on a nightly.

## Deviations

1. [Rule 3] settings.gradle.kts lacked the `kettleScalaNightlyRepo` block (the 145-02 commit was not in this base); applied the saved 145-02 patch.
2. [Rule 3] `.github/scripts/failing_tests.py` was absent on master (it only lived on the measure branch); restored from commit c5ddb7c1 and committed.
3. scala-leg-measure.yml was already absent from the base; nothing to delete.
4. docs/CI.md exists, so the section went there.

## Validation
YAML parses, trigger is only workflow_dispatch, no push/pull_request/schedule/cron text; the resolve step script was run locally and resolved 3.3.10, 3.9.1 and 3.10.2 nightly versions; test_scala_legs.py passes (39 tests). Not run: Gradle, nested plugin tests.
