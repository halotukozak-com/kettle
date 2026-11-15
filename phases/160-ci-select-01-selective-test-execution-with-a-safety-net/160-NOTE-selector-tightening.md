# Note: selector tightening for test-only changes

A follow-up to plans 160-01 and 160-02 was merged outside a plan: the test selector now narrows the job set for
pull requests that touch only tests, so those runs no longer select every job. It changes
`.github/scripts/select_tests.py` and `docs/contributing/ci.md`, with unit tests for the selector.

Decision (dashboard `pr105-no-plan`, answered 2026-11-15): record it as a note, no new plan.
Plan 160-03 (real-CI proof rows) is unaffected and stays open.
