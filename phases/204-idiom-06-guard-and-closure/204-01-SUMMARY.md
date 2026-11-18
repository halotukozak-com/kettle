---
phase: 204
plan: 01
subsystem: ci
tags: [idiom-guard, census, ci]
requirements: [IDIOM-06]
completed: 2026-11-18
status: superseded
---

# Phase 204 Plan 01: idiom guard Summary (2026-11-18)

PR: halotukozak-com/kettle#171 (branch `ci/idiom-guard`), CLOSED unmerged 2026-11-18 by user decision: the guard costs more upkeep (allowlist churn during 188/203/224, a census copy, one more CI step) than it protects against. The three rules are written in `.planning/CONVENTIONS.md` instead. Revisit the guard if the patterns return after 188/203. The notes below describe the closed branch.

## What shipped

- `.github/scripts/idiom_guard.py`: stdlib-only guard. Exit 1 on a regression, exit 2 on a usage error (unknown lens, malformed allowlist line), `--generate` mode.
- Lenses: `bang_bang`, `else_error` (from the census) and a new `string_internal_name_param` (raw `String` parameters named `internalName` or `descriptor`).
- `.github/scripts/kotlin_census.py` and its test copied from `.planning/tools`; the guard imports it by file path because `python3 -I` drops the script directory.
- `config/idiom-guard/allowlist.txt`: 11 lines `module:file:lens:count` generated from origin/main; counts may only shrink.
- `ci.yml`: "Kotlin idiom guard" step after ktlint, same primary-leg condition. Guard tests run in the existing helper-script step.
- 17 guard tests, written first and committed RED.

## Verified locally

- All `.github/scripts` Python tests pass (212).
- Guard passes on the current tree with the generated allowlist.
- Red cases (new `!!`, count above allowlist, raw `internalName`, unknown lens) covered by unit tests.

## Not verified / deviations

- No ktlint rules enabled: ktlint has no rule for `!!`, `else -> error/throw` or parameter types, so the guard does it; `.editorconfig` and `config/ktlint/baseline.xml` unchanged. Repo pins ktlint 1.8.0, not 2.0.0-ALPHA-4 as the plan says.
- `./gradlew ktlintCheck` not run (no Kotlin files changed).
- The failing path was not shown in CI (no throwaway `!!` commit pushed); unit tests only.
- PR CI not awaited.
- Allowlist should be regenerated after 188, 203 and 224 settle to avoid churn.
