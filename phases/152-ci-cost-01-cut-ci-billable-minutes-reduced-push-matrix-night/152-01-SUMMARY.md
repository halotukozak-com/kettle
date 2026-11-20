# 152-01 Summary

Delta against main b78a5d9f2 (checked by the executor, spot-checked in the PR diff):

- Already on main: routing by `CI_FAST_RUNNER` / `CI_LONG_RUNNER` (fallback `self-hosted`), the `JDK21_HOME` capture, the runner-pool and scheduler sections of the CI doc. The CI doc lives at `docs/contributing/ci.md`.
- Added in PR #243 (branch `ci/self-hosted-runner-notes`, commit ca4b06bb8, open, CI pending at write time):
  - `matrix` job first step, only when `runner.environment == 'self-hosted'`: a `::notice::` and a step-summary line that results are not from the clean hosted image. No `runs-on` line changed.
  - `docs/contributing/ci.md`: "Self-hosted runner notes" section (Maven mirror and `off`, capacity limits, shared Gradle home, wall-clock metric, no public repository or fork PRs, clean-image caveat). Owner-only facts are marked "to be confirmed".
- Checks reported by the executor: actionlint clean, helper script tests 165 OK; no Gradle suites run.
- Hand-back note: the executor reported writing this SUMMARY but the file did not exist; it was rewritten by the orchestrator from the verified PR diff.

Status: plan complete once #243 is merged and its CI is green.
