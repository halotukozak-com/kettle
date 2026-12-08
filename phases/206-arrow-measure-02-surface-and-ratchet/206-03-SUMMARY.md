---
phase: 206-arrow-measure-02-surface-and-ratchet
plan: 03
subsystem: build-tools
tags: [gradle, sbt, mill, arrow, measurement]
requirements: [ARROW-02]
status: pr-open
---

# Phase 206 Plan 03: Gradle, sbt and Mill on Arrow Summary (2026-11-18)

PR: halotukozak-com/kettle#180 (open, non-draft). Written by the orchestrator from the executor's hand-back; the executor could not write into `.planning`.

## What shipped

- A recorder that writes one outcome line per tool and module to `kettle-gradle-plugin/build/arrow-build-tools/*.tsv`, and three tests (Gradle, Mill, sbt) that derive and run `arrow-core` and `arrow-fx-coroutines` at the census release (2.3.0).
- Consumer uses `Either.swap()` and the `ExitCase` subclasses; expected output `99;Failure,Cancelled`. The Gradle test also asserts both `-kettle-derived.jar` files carry TASTY.
- CI uploaded `**/build/arrow-build-tools/*.tsv` when this plan landed; the upload was removed later because the artifact quota was exhausted, so the outcome files are no longer kept (checked 2026-12-08).
- Test task passes `kettle.arrowRelease` from `kettleArrowRelease`.
- Test-first: RED commit e026589a5, then 253473b19, 164a6853a, dffbfe786.

## Measured (Arrow 2.3.0)

| Tool | arrow-core | arrow-fx-coroutines |
|---|---|---|
| Gradle (local, CI test-gradle-plugin) | ok | ok |
| Mill 1.0.6 (local, also in CI test-gradle-plugin) | ok | ok |
| sbt 1.10.7 (local, `-PexternalLaunchers=true`) | ok | ok |

No tool failed, so no failure cause was recorded and no `launcher-missing` case occurred. `ArrowTransformAcceptanceTest` passes unchanged.

## Deviations

- The Mill Arrow test is not tagged `external-launcher` (it self-bootstraps Mill), following the existing precedent; only the sbt test is tagged and listed in `ExternalLauncherTagGuardTest`.
- Fixture helpers gained optional parameters; the new tests pass no glue library because the glue jar is built against arrow-core 2.2.3.
- Two entries added to `config/ktlint/unparseable.txt` (collection literals).

## Not verified

- PR CI at hand-back: resolve matrix, build, lint and test-gradle-plugin passed; test-plugin, test-rest, showcase and the Kotlin-line jobs were still queued.
- The `external-tools.yml` run on the branch (sbt 1.11.7 on the runner) was still in progress, so the CI sbt result is unknown.
- `launcher-missing` was exercised only in a unit test.
