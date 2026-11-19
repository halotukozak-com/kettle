# 190-03 Summary: code comment residue

PR https://github.com/halotukozak-com/kettle/pull/215 (head 34be9e166071db6e65a0ab52eea54adc649e2f44, base 8fa5e5a08), four commits, 26 test/fixture files in 6 modules, comments, assertion messages and println labels only.

- Re-census on current main: 63 rows (same as the stale TSV); 56 in-code rows reworded or label-stripped, 1 rename-test (ArrowExtensionFunctionAcceptanceTest), rest non-code (190-02 domain) or functional.
- Proof: 67 testcases before and after, 0 fail, 0 skipped; identical except the one renamed test. No main source touched, so javap parity is vacuous. ktlintCheck, detektMain/Test/TestFixtures/RedPathCheck and the ratchet script pass.

Deviations / not done:
- `scripts/check-residue.py` is not on main (PR #126 closed); the census used the script from branch chore/residue-check-script, run from the scratchpad.
- Remaining checker hits in code: `.planning` in `buildSrc/.../KettleScalafmt.kt:27` and `KettleScalafmtTest.kt:35` are functional (directory excluded from formatting) and left; allow-list them.
- Remaining non-code hits left to 190-02: `.github/scripts/select_tests.py:37`, `.github/scripts/test_select_tests.py:111,125` (functional), `docs/guide/feature-parity.md:339`.
- Plan said 8 test renames; current main has 1.
- The item-B comment-volume trim of files above 500 lines was not done (no before/after comment counts); the sampled KDoc is mostly real structure documentation.
- `test-counts.py compare` does not exist; replaced by a JUnit XML testcase diff.
- Spike tests (external-launcher tag) were compiled, not executed; testkit/metadata-frontend only partly executed (metadata-frontend compile only).

## Orchestrator verification (2026-11-18/19)

PR #215 verified against GitHub: merged by the user, head 34be9e166, 26 files (+55/-55), none under `src/main`, no planning identifiers in the diff or PR body. The plan is PARTIAL: the comment-volume trim of files over 500 lines (item B) was not done, the residue checker script is not on main (its PR was closed), `test-counts.py` has no `compare` mode (a JUnit testcase diff was used instead: 67 testcases before and after, one rename). Remaining residue: the functional `.planning` exclusions in `KettleScalafmt` and the `select_tests.py` hits need an allow-list entry; `docs/guide/feature-parity.md:339` belongs to 190-02's area. CLEAN-02 stays open until item B is either done or dropped by the user.
