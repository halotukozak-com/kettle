# Phase 156 summary: dev.kettle -> halotukozak.kettle

- **Result:** package root `halotukozak.kettle`, Maven group `com.halotukozak`, Gradle plugin id `com.halotukozak.kettle`
  (compiler plugin id `com.halotukozak.kettle.kettle-compiler-plugin`, consumer plugin `com.halotukozak.kettle.consumer`).
  No alias or relocation for the old names.
- **Scope:** 780 files in the rename commit (665 `git mv`, 115 in-place rewrites); `git grep` for `dev.kettle`,
  `dev\\.kettle`, `dev/kettle`, `dev_kettle` outside `.planning/` returns 0.
- **Proof:** PR #33 CI green on first attempt (25/25 checks incl. `test-gradle-plugin` and `showcase` on 3.3.9, 3.9.0,
  3.10.1); per-module test counts identical to the baseline (`156-tools/after-counts.tsv` vs `baseline-counts.tsv`);
  javap parity over 428 main classes differs only by rename-bound items (`156-PARITY.md`).
- **Method:** classifier with positive rules and a reviewed prose-override table (`156-tools/`), `ktlintFormat` plus an
  import sorter for the 190 files ktlint cannot parse; no golden contained the package name.
- **Merge:** PR #33 merged by the user on 2026-11-13; the user's pending test edit (committed as 4d34bebd at the old
  path) was carried to the new path by git's rename detection in merge 519092cd, pushed to master.
- **Known leftovers (cosmetic/accepted):** 11 backtick test names with `dev-kettle`; `devKettle`/`m2DevKettle` variable
  names; `SbtScratchProject.PROBE_PLUGIN_ORG = "halotukozak.kettle.probe"`; 219 added lines over 120 chars in files
  ktlint skips (docs, 190 unparseable files); `~/.kettle/consumer-cache` not cleared (tests passed without it).
