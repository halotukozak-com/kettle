# 190-01 Summary: residue census script

Delivered in PR https://github.com/halotukozak-com/kettle/pull/126 (branch chore/residue-check-script): `scripts/check-residue.py`, `scripts/test_check_residue.py` (29 tests), `scripts/residue-allowlist.txt`. No CI step wired (Phase 191-03 does that); `scripts/**` maps to EVERYTHING in select_tests.py, so the PR runs full CI.

Census over main @ 11239a6ba: 202 rows in 190-RESIDUE.tsv across 64 files (last column = action, no empty cells).
- requirement-id 145 (in-code 114, in-doc 18, in-build 11, in-ci 2)
- milestone-v0 23, phase 17, planning-path 17 (1 allowed: .gitignore line)
- milestone-old-v1-v2 0 after EXCLUDEs; rule-id 0; gsd-word 0
- actions: reword 165, rename-test 35, keep-allowed 2 (.gitignore line, cats URL), delete 0
- docs/ rows marked waits-166-167: 3
- Biggest files: ARROW-COVERAGE-BASELINE.md 36, feature-showcase Main.scala 21, RuntimeBackingSpecTest.kt 17.

Named EXCLUDEs: SIP-NN, release tag examples in release_version tests, scala-cli tool version in ci.yml.
Open for later plans: functional `.planning` strings in select_tests.py, KettleScalafmt.kt and their tests are flagged (decide reword vs keep); CONTEXT counts (.gitignore 4, build.sbt, verify.sh, blanket-gate.sh) differ from main now.
Gaps: rule-id pattern is a guess (`Rule A3`); no bare "R-12"-style IDs; lowercase prose not caught; multi-line wrapped citations not joined.
